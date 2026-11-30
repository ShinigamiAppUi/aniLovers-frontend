package app.anilovers.connections.anilovers

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

data class SourceResponse(
    val id: String?,
    val name: String?,
    val displayName: String?,
    val baseUrl: String?,
    val language: String?,
    val streamType: String?,
    val contentType: String?,
    val priority: Int?,
    val isActive: Boolean?,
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

    @GET("v1/anime")
    suspend fun searchAnime(
        @Query("search") query: String
    ): ApiResponse<List<AnimeSearchResponse>>

    @GET("v1/anime/{id}/episodes")
    suspend fun getEpisodes(
        @Path("id") animeId: String
    ): ApiResponse<List<EpisodeResponse>>
}

object AniloversBackendClient {
    private const val BASE_URL = "https://api.ani lovers.app/" // Nanti disesuaikan dengan VPS / domain backend

    val api: AniloversBackendApi by lazy {
        Retrofit.Builder()
            .baseUrl("http://127.0.0.1:8080/") // Default lokal VPS atau production
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AniloversBackendApi::class.java)
    }
}
