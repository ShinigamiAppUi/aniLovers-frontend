package app.anilovers.parsers

import app.anilovers.FileUrl
import app.anilovers.connections.anilovers.AniloversBackendApi
import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.connections.anilovers.SourceResponse
import app.anilovers.media.Media
import app.anilovers.util.Logger
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video as AniVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Nama tampilan satu source backend, dipakai juga sebagai label di daftar source. */
internal fun SourceResponse.parserDisplayName(): String =
    displayName?.takeIf { it.isNotBlank() }
        ?: name?.takeIf { it.isNotBlank() }
        ?: "AniLovers"

/**
 * Satu-satunya parser anime yang mengambil data langsung dari AniLovers Backend API.
 *
 * Setiap source backend diwakili satu instance kelas ini, sehingga pencarian dan
 * penyimpanan ShowResponse selalu terikat ke source miliknya (`sourceKey`).
 */
class BackendAnimeParser(
    private val source: SourceResponse,
    private val api: AniloversBackendApi = AniloversBackendClient.api
) : AnimeParser() {

    /** Identitas source di backend (kolom `anime_sources.name`). */
    private val sourceKey: String? =
        source.name?.takeIf { it.isNotBlank() } ?: source.id?.takeIf { it.isNotBlank() }

    override val name: String = source.parserDisplayName()

    override val saveName: String =
        "backend_" + (sourceKey ?: name).lowercase().replace(" ", "_")

    // hostUrl tidak boleh kosong: BaseParser.checkIfVariablesAreEmpty() memakainya.
    override val hostUrl: String =
        source.baseUrl?.takeIf { it.isNotBlank() } ?: AniloversBackendClient.baseUrl

    override val language: String = source.language?.takeIf { it.isNotBlank() } ?: "English"

    /**
     * Cari media lewat ID AniList lebih dulu supaya tidak menebak judul.
     * Kalau ID tidak ada atau media tidak ada di backend, jatuh ke pencarian
     * judul biasa.
     */
    override suspend fun autoSearch(mediaObj: Media): ShowResponse? {
        if (loadSavedShowResponse(mediaObj.id) != null) return super.autoSearch(mediaObj)
        val anilistId = mediaObj.id.takeIf { it > 0 }
        if (anilistId != null) {
            try {
                val response = api.searchAnime(
                    query = "",
                    anilistId = anilistId,
                    type = "anime",
                    limit = 1
                )
                val match = response.data.firstOrNull()
                if (response.success && match != null) {
                    val found = ShowResponse(
                        name = match.titleRomaji,
                        link = match.id,
                        coverUrl = FileUrl.get(match.posterUrl) ?: FileUrl(defaultImage)
                    )
                    saveShowResponse(mediaObj.id, found, true)
                    return found
                }
            } catch (e: Exception) {
                Logger.log("BackendAnimeParser autoSearch anilist error: ${e.message}")
            }
        }
        return super.autoSearch(mediaObj)
    }

    override suspend fun search(query: String): List<ShowResponse> = withContext(Dispatchers.IO) {
        try {
            val response = api.searchAnime(query = query, source = sourceKey)
            if (!response.success) {
                emptyList()
            } else {
                response.data.map { anime ->
                    ShowResponse(
                        name = anime.titleRomaji,
                        link = anime.id,
                        coverUrl = FileUrl.get(anime.posterUrl) ?: FileUrl(defaultImage)
                    )
                }
            }
        } catch (e: Exception) {
            Logger.log("BackendAnimeParser search error: ${e.message}")
            emptyList()
        }
    }

    override suspend fun loadEpisodes(
        animeLink: String,
        extra: Map<String, String>?,
        sAnime: SAnime
    ): List<Episode> = withContext(Dispatchers.IO) {
        try {
            val response = api.getEpisodes(animeLink)
            if (!response.success) {
                emptyList()
            } else {
                response.data.map { episode ->
                    // URL sudah di-resolve backend (episodes.stream_url); isinya langsung
                    // dipakai loadVideoServers tanpa extractor tambahan.
                    val streamUrl = episode.streamUrl?.trim()?.takeIf { it.isNotBlank() }
                    Episode(
                        number = episode.episodeNumber.toString(),
                        link = episode.id,
                        title = episode.title,
                        thumbnail = FileUrl.get(episode.thumbnailUrl),
                        // MediaDetailsViewModel.loadEpisodeVideos() hanya memanggil
                        // loadVideoServers() bila sEpisode tidak null. Tanpa objek ini
                        // daftar server selalu kosong ("No streams available").
                        sEpisode = SEpisode.create().apply {
                            url = episode.id
                            name = episode.title?.trim()
                                ?.takeIf { it.isNotBlank() }
                                ?: "Episode ${episode.episodeNumber}"
                            episode_number = episode.episodeNumber.toFloat()
                            preview_url = episode.thumbnailUrl
                        },
                        // animeLink disimpan supaya loadVideoServers bisa minta
                        // resolve per episode tanpa memuat ulang seluruh daftar.
                        extra = buildMap {
                            streamUrl?.let { put(KEY_STREAM_URL, it) }
                            put(KEY_ANIME_ID, animeLink)
                        }
                    )
                }
            }
        } catch (e: Exception) {
            Logger.log("BackendAnimeParser loadEpisodes error: ${e.message}")
            emptyList()
        }
    }

    override suspend fun loadVideoServers(
        episodeLink: String,
        extra: Map<String, String>?,
        sEpisode: SEpisode
    ): List<VideoServer> {
        // streamUrl berasal dari field v1/anime/:id/episodes dan disimpan di Episode.extra.
        // Kalau belum ada (episodes.stream_url dibekukan sejak migrasi 000022), minta
        // backend me-resolve episode ini lewat jalur playback anonim.
        val streamUrl = extra?.get(KEY_STREAM_URL)?.trim()?.takeIf { it.isNotBlank() }
            ?: resolveStreamUrl(extra?.get(KEY_ANIME_ID), episodeLink)
            ?: return emptyList()
        return listOf(
            VideoServer(
                name = STREAM_NAME,
                embed = FileUrl(streamUrl),
                video = AniVideo(
                    videoUrl = streamUrl,
                    videoTitle = STREAM_NAME,
                    initialized = true
                )
            )
        )
    }

    /**
     * Meminta backend me-resolve URL putar satu episode
     * (`GET v1/anime/:id/episodes?resolve=<episodeId>`). Backend mengembalikan
     * `streamError` bila tidak ada sumber yang bisa dipakai, sehingga hasilnya
     * null dan daftar server tetap kosong — sama seperti perilaku sebelumnya.
     */
    private suspend fun resolveStreamUrl(animeId: String?, episodeId: String): String? {
        if (animeId.isNullOrBlank()) return null
        return try {
            val response = api.getEpisodes(animeId, resolveEpisodeId = episodeId)
            if (!response.success) return null
            response.data
                .firstOrNull { it.id == episodeId }
                ?.streamUrl?.trim()?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            Logger.log("BackendAnimeParser resolve error: ${e.message}")
            null
        }
    }

    override suspend fun getVideoExtractor(server: VideoServer): VideoExtractor =
        VideoServerPassthrough(server)

    companion object {
        /** Key `Episode.extra` yang menyimpan URL stream dari backend. */
        const val KEY_STREAM_URL = "backend_stream_url"

        /** Key `Episode.extra` yang menyimpan UUID anime untuk resolve per episode. */
        const val KEY_ANIME_ID = "backend_anime_id"
        private const val STREAM_NAME = "AniLovers Backend"
    }
}
