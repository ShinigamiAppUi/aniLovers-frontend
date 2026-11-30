package app.anilovers.notifications.subscription

import app.anilovers.R
import app.anilovers.currContext
import app.anilovers.media.Media
import app.anilovers.media.MediaNameAdapter
import app.anilovers.media.Selected
import app.anilovers.parsers.AnimeParser
import app.anilovers.parsers.AnimeSources
import app.anilovers.parsers.BaseParser
import app.anilovers.parsers.Episode
import app.anilovers.parsers.MangaChapter
import app.anilovers.parsers.MangaParser
import app.anilovers.parsers.MangaSources
import app.anilovers.parsers.ShowResponse
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName
import app.anilovers.toast
import app.anilovers.tryWithSuspend
import app.anilovers.util.Logger
import kotlinx.coroutines.withTimeoutOrNull

class SubscriptionHelper {
    companion object {
        private fun loadSelected(
            mediaId: Int
        ): Selected {
            val data =
                PrefManager.getNullableCustomVal("Selected-${mediaId}", null, Selected::class.java)
                    ?: Selected().let {
                        it.sourceIndex = 0
                        it.preferDub = PrefManager.getVal(PrefName.SettingsPreferDub)
                        it
                    }
            return data
        }

        private fun saveSelected(mediaId: Int, data: Selected) {
            PrefManager.setCustomVal("Selected-${mediaId}", data)
        }

        fun getAnimeParser(id: Int): AnimeParser {
            val sources = AnimeSources
            Logger.log("getAnimeParser size: ${sources.list.size}")
            val selected = loadSelected(id)
            if (selected.sourceIndex >= sources.list.size) {
                selected.sourceIndex = 0
                saveSelected(id, selected)
            }
            val parser = sources[selected.sourceIndex]
            parser.selectDub = selected.preferDub
            return parser
        }

        suspend fun getEpisode(
            parser: AnimeParser,
            subscribeMedia: SubscribeMedia
        ): Episode? {

            val selected = loadSelected(subscribeMedia.id)
            val ep = withTimeoutOrNull(10 * 1000) {
                tryWithSuspend {
                    val show = parser.loadSavedShowResponse(subscribeMedia.id)
                        ?: forceLoadShowResponse(subscribeMedia, selected, parser)
                        ?: throw Exception(
                            currContext()?.getString(
                                R.string.failed_to_load_data,
                                subscribeMedia.id
                            )
                        )
                    show.sAnime?.let {
                        parser.getLatestEpisode(
                            show.link, show.extra,
                            it, selected.latest
                        )
                    }
                }
            }

            return ep?.apply {
                selected.latest = number.toFloat()
                saveSelected(subscribeMedia.id, selected)
            }
        }

        fun getMangaParser(id: Int): MangaParser {
            val sources = MangaSources
            Logger.log("getMangaParser size: ${sources.list.size}")
            val selected = loadSelected(id)
            if (selected.sourceIndex >= sources.list.size) {
                selected.sourceIndex = 0
                saveSelected(id, selected)
            }
            return sources[selected.sourceIndex]
        }

        suspend fun getChapter(
            parser: MangaParser,
            subscribeMedia: SubscribeMedia
        ): MangaChapter? {
            val selected = loadSelected(subscribeMedia.id)
            val chp = withTimeoutOrNull(10 * 1000) {
                tryWithSuspend {
                    val show = parser.loadSavedShowResponse(subscribeMedia.id)
                        ?: forceLoadShowResponse(subscribeMedia, selected, parser)
                        ?: throw Exception(
                            currContext()?.getString(
                                R.string.failed_to_load_data,
                                subscribeMedia.id
                            )
                        )
                    show.sManga?.let {
                        parser.getLatestChapter(
                            show.link, show.extra,
                            it, selected.latest
                        )
                    }
                }
            }

            return chp?.apply {
                selected.latest = MediaNameAdapter.findChapterNumber(number) ?: 0f
                saveSelected(subscribeMedia.id, selected)
            }
        }

        private suspend fun forceLoadShowResponse(
            subscribeMedia: SubscribeMedia,
            selected: Selected,
            parser: BaseParser
        ): ShowResponse? {
            val tempMedia = Media(
                id = subscribeMedia.id,
                name = null,
                nameRomaji = subscribeMedia.name,
                userPreferredName = subscribeMedia.name,
                isAdult = subscribeMedia.isAdult,
                isFav = false,
                isListPrivate = false,
                userScore = 0,
                userRepeat = 0,
                format = null,
                selected = selected
            )
            parser.autoSearch(tempMedia)
            return parser.loadSavedShowResponse(subscribeMedia.id)
        }

        data class SubscribeMedia(
            val isAnime: Boolean,
            val isAdult: Boolean,
            val id: Int,
            val name: String,
            val image: String?,
            val banner: String? = null
        ) : java.io.Serializable {
            companion object {
                private const val serialVersionUID = 1L
            }
        }

        private const val SUBSCRIPTIONS = "subscriptions"

        @Suppress("UNCHECKED_CAST")
        fun getSubscriptions(): Map<Int, SubscribeMedia> =
            PrefManager.getNullableCustomVal(
                SUBSCRIPTIONS,
                null,
                Map::class.java
            ) as? Map<Int, SubscribeMedia>
                ?: mapOf<Int, SubscribeMedia>().also { PrefManager.setCustomVal(SUBSCRIPTIONS, it) }

        @Suppress("UNCHECKED_CAST")
        fun deleteSubscription(id: Int, showSnack: Boolean = false) {
            val data = PrefManager.getNullableCustomVal(
                SUBSCRIPTIONS,
                null,
                Map::class.java
            ) as? MutableMap<Int, SubscribeMedia>
                ?: mutableMapOf()
            data.remove(id)
            PrefManager.setCustomVal(SUBSCRIPTIONS, data)
            if (showSnack) toast(R.string.subscription_deleted)
        }

        @Suppress("UNCHECKED_CAST")
        fun saveSubscription(media: Media, subscribed: Boolean) {
            val data = PrefManager.getNullableCustomVal(
                SUBSCRIPTIONS,
                null,
                Map::class.java
            ) as? MutableMap<Int, SubscribeMedia>
                ?: mutableMapOf()
            if (subscribed) {
                if (!data.containsKey(media.id)) {
                    val new = SubscribeMedia(
                        media.anime != null,
                        media.isAdult,
                        media.id,
                        media.userPreferredName,
                        media.cover,
                        media.banner
                    )
                    data[media.id] = new
                    val current = PrefManager.getNullableCustomVal(
                        "Selected-${media.id}", null, Selected::class.java
                    )
                    if (current == null) {
                        val selected = Selected().apply {
                            sourceIndex = media.selected?.sourceIndex ?: 0
                            preferDub = media.selected?.preferDub
                                ?: PrefManager.getVal(PrefName.SettingsPreferDub)
                            latest = media.selected?.latest ?: 0f
                        }
                        saveSelected(media.id, selected)
                    }
                }
            } else {
                data.remove(media.id)
            }
            PrefManager.setCustomVal(SUBSCRIPTIONS, data)
        }
    }
}
