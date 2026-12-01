package app.anilovers.connections.anilovers

import com.google.gson.annotations.SerializedName
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

// Backend mengirim field snake_case (lihat AnimeSource di sqlcgen), jadi tiap
// field yang namanya berbeda wajib diberi @SerializedName.
data class SourceResponse(
    val id: String?,
    val name: String?,
    @SerializedName("display_name") val displayName: String?,
    @SerializedName("base_url") val baseUrl: String?,
    val language: String?,
    @SerializedName("stream_type") val streamType: String?,
    @SerializedName("content_type") val contentType: String?,
    val priority: Int?,
    @SerializedName("is_active") val isActive: Boolean?,
    val health: String?
)

data class AnimeSearchResponse(
    val id: String,
    val titleRomaji: String,
    val titleEnglish: String?,
    val posterUrl: String?,
    val status: String
)

data class EpisodeResponse(
    val id: String,
    val episodeNumber: Int,
    val title: String?,
    val thumbnailUrl: String?,
    val streamUrl: String?,
    val source: String
)

data class ApiResponse<T>(
    val success: Boolean,
    val data: T
)

interface AniloversBackendApi {
    @GET("v1/public/sources/anime")
    suspend fun getAnimeSources(): List<SourceResponse>

    /**
     * Pencarian katalog backend. Endpoint-nya `v1/search` (bukan `v1/anime`).
     * [source] adalah nama source di backend; backend memakainya untuk membatasi
     * hasil ke judul yang punya episode dari source tersebut.
     */
    @GET("v1/search")
    suspend fun searchAnime(
        @Query("q") query: String,
        @Query("source") source: String? = null,
        @Query("type") type: String = "anime",
        @Query("limit") limit: Int = 50
    ): ApiResponse<List<AnimeSearchResponse>>

    @GET("v1/anime/{id}/episodes")
    suspend fun getEpisodes(
        @Path("id") animeId: String
    ): ApiResponse<List<EpisodeResponse>>
}

object AniloversBackendClient {
    const val BASE_URL = "http://127.0.0.1:8080/" // Nanti disesuaikan dengan VPS / domain backend

    val api: AniloversBackendApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AniloversBackendApi::class.java)
    }
}
