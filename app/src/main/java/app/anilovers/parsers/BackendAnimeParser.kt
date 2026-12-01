package app.anilovers.parsers

import app.anilovers.FileUrl
import app.anilovers.connections.anilovers.AniloversBackendApi
import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.connections.anilovers.SourceResponse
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
        source.baseUrl?.takeIf { it.isNotBlank() } ?: AniloversBackendClient.BASE_URL

    override val language: String = source.language?.takeIf { it.isNotBlank() } ?: "English"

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
                    val streamUrl = episode.streamUrl?.takeIf { it.isNotBlank() }
                    Episode(
                        number = episode.episodeNumber.toString(),
                        link = episode.id,
                        title = episode.title,
                        thumbnail = FileUrl.get(episode.thumbnailUrl),
                        extra = streamUrl?.let { mapOf(KEY_STREAM_URL to it) }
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
        // Endpoint episodes belum mengirim streamUrl; resolve stream masih P1.
        val streamUrl = extra?.get(KEY_STREAM_URL)?.takeIf { it.isNotBlank() } ?: return emptyList()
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

    override suspend fun getVideoExtractor(server: VideoServer): VideoExtractor =
        VideoServerPassthrough(server)

    companion object {
        /** Key `Episode.extra` yang menyimpan URL stream dari backend. */
        const val KEY_STREAM_URL = "backend_stream_url"
        private const val STREAM_NAME = "AniLovers Backend"
    }
}
