package app.anilovers.parsers

import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.media.Media
import app.anilovers.media.anime.Episode
import app.anilovers.util.Logger
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Concrete implementation of BackendAnimeParser that fetches content directly 
 * from the AniLovers Backend REST API (replacing Tachiyomi extensions).
 */
class ConcreteBackendAnimeParser(
    override val name: String = "AniLovers Backend",
    override val saveName: String = "anilovers_backend",
    override val hostUrl: String = "http://127.0.0.1:8080"
) : BackendAnimeParser() {

    private val api = AniloversBackendClient.api

    override suspend fun search(query: String): List<ShowResponse> = withContext(Dispatchers.IO) {
        try {
            val response = api.searchAnime(query)
            if (response.success && response.data != null) {
                response.data.map { anime ->
                    ShowResponse(
                        name = anime.titleRomaji,
                        link = anime.id,
                        coverUrl = anime.posterUrl ?: defaultImage,
                        total = null
                    )
                }
            } else {
                emptyList()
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
            if (response.success && response.data != null) {
                response.data.map { ep ->
                    Episode(
                        number = ep.episodeNumber.toString(),
                        link = ep.id,
                        title = ep.title,
                        thumbnail = ep.thumbnailUrl,
                        description = null,
                        isFiller = false
                    )
                }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Logger.log("BackendAnimeParser loadEpisodes error: ${e.message}")
            emptyList()
        }
    }

    override suspend fun getLatestEpisode(
        animeLink: String,
        extra: Map<String, String>?,
        sAnime: SAnime,
        latest: Float
    ): Episode? {
        val episodes = loadEpisodes(animeLink, extra, sAnime)
        return episodes.maxByOrNull { it.number.toFloatOrNull() ?: 0f }
            ?.takeIf { latest < (it.number.toFloatOrNull() ?: 0.001f) }
    }

    override suspend fun loadVideoServers(
        episodeLink: String,
        extra: Map<String, String>?,
        sEpisode: SEpisode
    ): List<VideoServer> = withContext(Dispatchers.IO) {
        // Menggunakan backend stream resolve / race result
        listOf(VideoServer("Backend Stream", episodeLink))
    }

    override suspend fun autoSearch(mediaObj: Media): ShowResponse? {
        val results = search(mediaObj.mainName())
        return results.firstOrNull()
    }
}
