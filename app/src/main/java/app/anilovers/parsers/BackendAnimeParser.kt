package app.anilovers.parsers

import android.content.Context
import android.graphics.drawable.Drawable
import app.anilovers.FileUrl
import app.anilovers.R
import app.anilovers.tryWithSuspend
import app.anilovers.util.Logger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CancellationException
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.network.NetworkHelper
import me.xdrop.fuzzywuzzy.FuzzySearch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.Serializable
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.Dispatchers

/**
 * BackendAnimeParser adalah implementasi BaseParser yang mengambil data
 * dari AniLovers Backend API publik (GET /v1/public/*).
 * 
 * Parser ini menggantikan dependensi ekstensi Tachiyomi dan mengambil
 * data anime dari backend Go yang sudah diexpose sebagai publik endpoint.
 */
abstract class BackendAnimeParser : BaseParser() {

    /** Client HTTP untuk request ke backend */
    private val httpClient = OkHttpClient()

    /** State flow untuk status pencarian */
    private val searchFlow = MutableStateFlow<Boolean>(false)

    /** Flow status pencarian */
    val searchStatus: StateFlow<Boolean> get() = searchFlow

    /**
     * Search anime dari backend API.
     * Memanggil GET /v1/public/anime/search?q={query}
     */
    abstract suspend fun search(query: String): List<ShowResponse>

    /**
     * Load episodes dari backend API.
     * Memanggil GET /v1/public/anime/{id}/episodes
     */
    abstract suspend fun loadEpisodes(
        animeLink: String,
        extra: Map<String, String>?,
        sAnime: SAnime
    ): List<Episode>

    /**
     * Dapatkan episode terakhir.
     */
    abstract suspend fun getLatestEpisode(
        animeLink: String,
        extra: Map<String, String>?,
        sAnime: SAnime,
        latest: Float
    ): Episode?

    /**
     * Load video servers dari backend API.
     * Memanggil GET /v1/public/stream/resolve dengan source id dan episode link.
     * Menggunakan sistem race untuk memilih source terbaik.
     */
    abstract suspend fun loadVideoServers(
        episodeLink: String,
        extra: Map<String, String>?,
        sEpisode: SEpisode
    ): List<VideoServer>

    /**
     * Auto search menggunakan data media dari Anilist.
     * @param mediaObj Objek media dari Anilist
     * @return ShowResponse? atau null jika tidak ditemukan
     */
    abstract suspend fun autoSearch(mediaObj: Media): ShowResponse?

    /**
     * Encode query untuk request ke backend.
     */
    override fun encode(input: String): String {
        try {
            return URLEncoder.encode(input, "utf-8").replace("+", "%20")
        } catch (e: Exception) {
            Logger.log("Gagal encode query: ${e.message}")
            return input
        }
    }

    /**
     * Decode response dari backend.
     */
    override fun decode(input: String): String {
        try {
            return URLDecoder.decode(input, "utf-8")
        } catch (e: Exception) {
            Logger.log("Gagal decode response: ${e.message}")
            return input
        }
    }
}
