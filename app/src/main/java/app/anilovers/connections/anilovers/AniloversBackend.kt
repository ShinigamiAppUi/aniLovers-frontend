package app.anilovers.connections.anilovers

import app.anilovers.BuildConfig
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName
import com.google.gson.annotations.SerializedName
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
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

/** Satu chapter pada `GET v1/manga/:id/chapters` (dipakai juga oleh novel). */
data class MangaChapterResponse(
    val id: String? = null,
    val chapterNumber: Double? = null,
    val title: String? = null,
    val translatorUrl: String? = null,
    val publishedAt: String? = null
)

/** Satu halaman manga pada payload chapter; [url] bisa relatif ke base URL backend. */
data class ChapterPageResponse(
    val url: String? = null,
    val order: Int? = null
)

/**
 * Payload `GET v1/chapters/:chapterId` (guarded, butuh sesi backend).
 *
 * [type] bernilai `manga` (isi [pages]) atau `novel` (isi [contentMarkdown]).
 */
data class ChapterViewResponse(
    val type: String? = null,
    val chapterNumber: Double? = null,
    val title: String? = null,
    val pages: List<ChapterPageResponse>? = null,
    val contentMarkdown: String? = null
)

/**
 * Status entitlement pengguna (premium). Field yang relevan untuk gate: [noAds]
 * dan [isVipActive]. Nama field mengikuti backend apa adanya (`isVipActive`, bukan
 * `isVIPActive`) karena Gson mencocokkan nama secara case-sensitive.
 * Endpoint guarded: butuh token sesi backend.
 */
data class UserEntitlements(
    @SerializedName("noAds") val noAds: Boolean? = null,
    @SerializedName("isVipActive") val isVipActive: Boolean? = null,
    @SerializedName("vipStatus") val vipStatus: Int? = null
)

/**
 * Konfigurasi gate (house ad) dari backend. Endpoint publik opsional; bila tidak
 * tersedia, frontend memakai fallback 90/5.
 */
data class GateConfigResponse(
    @SerializedName("house_ad_duration_seconds") val totalSeconds: Int? = null,
    @SerializedName("house_ad_skip_after_seconds") val skipAfterSeconds: Int? = null
)

/** Request body untuk login Google backend. */
data class AniloversGoogleLoginRequest(
    @SerializedName("idToken") val idToken: String,
    @SerializedName("deviceName") val deviceName: String? = null,
    @SerializedName("deviceId") val deviceId: String? = null
)

/** Response logout backend: sesi yang dipakai sudah dihapus di server. */
data class AniloversLogoutResponse(
    @SerializedName("loggedOut") val loggedOut: Boolean? = null
)

/**
 * Response login Google backend.
 *
 * [expiresIn] adalah sisa umur sesi dalam DETIK (backend: `int64(remaining.Seconds())`
 * dari `expires_at` sesi), mis. 2592000 untuk 30 hari. Konversi ke epoch millis
 * dilakukan [AniloversSession] lewat [SessionRules.expiresAtFromSeconds]; jangan
 * memperlakukannya sebagai milidetik.
 */
data class AniloversLoginResponse(
    @SerializedName("sessionToken") val sessionToken: String? = null,
    @SerializedName("token") val token: String? = null,
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("username") val username: String? = null,
    @SerializedName("displayName") val displayName: String? = null,
    @SerializedName("expiresIn") val expiresIn: Long? = null
) {
    val resolvedToken: String?
        get() = sessionToken ?: token
}

interface AniloversBackendApi {
    /**
     * Daftar source anime aktif. Backend membalas dengan envelope standar
     * (`{success, data}`), jadi tipenya `ApiResponse<List<SourceResponse>>` —
     * memakai `List<SourceResponse>` langsung membuat Gson gagal mem-parse
     * dan daftar source jadi kosong.
     */
    @GET("v1/public/sources/anime")
    suspend fun getAnimeSources(): ApiResponse<List<SourceResponse>>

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
        @Query("limit") limit: Int = 50,
        /** ID AniList: backend mencocokkan media lewat ID ini, bukan judul. */
        @Query("anilist_id") anilistId: Int? = null
    ): ApiResponse<List<AnimeSearchResponse>>

    /** Daftar source manga aktif (`v1/public/sources/manga`). */
    @GET("v1/public/sources/manga")
    suspend fun getMangaSources(): ApiResponse<List<SourceResponse>>

    /** Daftar source novel aktif (`v1/public/sources/novel`). */
    @GET("v1/public/sources/novel")
    suspend fun getNovelSources(): ApiResponse<List<SourceResponse>>

    /**
     * Daftar chapter satu manga/novel (publik). `id` adalah UUID media dari
     * hasil `v1/search`, bukan UUID source.
     */
    @GET("v1/manga/{id}/chapters")
    suspend fun getMangaChapters(
        @Path("id") mangaId: String
    ): ApiResponse<List<MangaChapterResponse>>

    /**
     * Isi satu chapter: `pages[]` untuk manga, `contentMarkdown` untuk novel.
     * Guarded — butuh `Authorization: Bearer <token>` dan potong Key Member.
     */
    @GET("v1/chapters/{chapterId}")
    suspend fun getChapter(
        @Path("chapterId") chapterId: String
    ): ApiResponse<ChapterViewResponse>

    /**
     * Episode satu anime. Bila [resolveEpisodeId] diisi, backend me-resolve URL
     * putar episode itu lewat jalur playback anonim dan mengisinya di
     * `episodes[].streamUrl`; tanpa parameter ini `streamUrl` hanya berisi nilai
     * lama dari database (migrasi 000022 membekukannya), sehingga player tidak
     * mendapat sumber yang bisa diputar.
     */
    @GET("v1/anime/{id}/episodes")
    suspend fun getEpisodes(
        @Path("id") animeId: String,
        @Query("resolve") resolveEpisodeId: String? = null,
        @Query("quality") quality: String? = null
    ): ApiResponse<List<EpisodeResponse>>

    /**
     * Entitlement pengguna yang sedang login (premium / no ads). Guarded: kirim
     * `Authorization: Bearer <token>` dari [authorization].
     *
     * Handler backend membalas lewat envelope standar (`{success, data}`), jadi
     * hasilnya dibungkus [ApiResponse] — memakai [UserEntitlements] langsung membuat
     * `noAds`/`isVipActive` selalu null dan bypass gate tidak pernah aktif.
     */
    @GET("v1/me/entitlements")
    suspend fun getMyEntitlements(
        @Header("Authorization") authorization: String? = null
    ): ApiResponse<UserEntitlements>

    /**
     * Konfigurasi gate (durasi house ad) dari backend. Best-effort: endpoint bisa
     * belum tersedia; pemanggil harus menangani kegagalan dan memakai fallback.
     */
    @GET("v1/public/config")
    suspend fun getGateConfig(): GateConfigResponse

    /**
     * Logout: backend menghapus sesi yang sedang dipakai. Token diambil dari header
     * `Authorization` oleh interceptor, jadi tidak ada body yang perlu dikirim.
     * Server membalas `{success, data:{loggedOut:true}}`.
     */
    @POST("v1/auth/logout")
    suspend fun logout(): ApiResponse<AniloversLogoutResponse>

    /**
     * Login Google: tukar Google ID token dengan session token anilovers.
     * Response backend juga memakai envelope (`{success, data}`), jadi token ada di
     * `data.sessionToken`.
     */
    @POST("v1/auth/google")
    suspend fun loginWithGoogle(
        @Body request: AniloversGoogleLoginRequest
    ): ApiResponse<AniloversLoginResponse>
}

object AniloversBackendClient {
    /**
     * Base URL bawaan dari build, diisi `BuildConfig.BACKEND_BASE_URL`.
     *
     * Nilai build-nya diatur lewat `aniloversBackendBaseUrl` di `gradle.properties`, flag
     * `-PaniloversBackendBaseUrl=...`, atau env `ANILOVERS_BACKEND_BASE_URL`.
     */
    val defaultBaseUrl: String = normalizeBaseUrl(BuildConfig.BACKEND_BASE_URL)

    /**
     * Base URL yang sedang dipakai.
     *
     * Bila pengguna mengisi Settings → Backend URL, nilai itu yang dipakai; kalau kosong
     * (atau hanya spasi) kembali ke [defaultBaseUrl]. Jadi server bisa diganti saat runtime
     * tanpa rebuild APK.
     */
    val baseUrl: String
        get() = PrefManager.getVal<String>(PrefName.BackendBaseUrl)
            .trim()
            .ifBlank { defaultBaseUrl }
            .let(::normalizeBaseUrl)

    private var cachedApi: Pair<String, AniloversBackendApi>? = null

    /**
     * Retrofit di-cache per base URL; kalau URL berubah (mis. baru disimpan dari Settings),
     * instance baru dibuat sehingga permintaan berikutnya memakai server yang baru.
     */
    val api: AniloversBackendApi
        get() = synchronized(this) {
            val url = baseUrl
            cachedApi?.takeIf { it.first == url }?.second
                ?: buildApi(url).also { cachedApi = url to it }
        }

    /**
     * Interceptor token sesi: menambahkan `Authorization: Bearer <token>` bila ada, lalu
     * mengakhiri sesi lokal saat endpoint guarded membalas 401.
     *
     * Dipisah dari [buildApi] agar jalur 401 (guarded vs `/v1/auth/...`) bisa diuji
     * dengan MockWebServer tanpa prefs Android.
     *
     * Endpoint `/v1/auth/...` dikecualikan karena 401 di sana adalah kegagalan login
     * atau logout itu sendiri, bukan sesi yang kedaluwarsa.
     */
    fun authInterceptor(
        tokenProvider: () -> String,
        onUnauthorized: () -> Unit
    ): Interceptor = Interceptor { chain ->
        val token = tokenProvider()
        val request = if (token.isNotBlank()) {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            chain.request()
        }
        val response = chain.proceed(request)
        // 401 dari endpoint guarded berarti token sudah mati: bersihkan sesi sekarang
        // supaya UI tidak terus menampilkan status login.
        if (SessionRules.endsSessionOnUnauthorized(response.code, request.url.encodedPath)) {
            onUnauthorized()
        }
        response
    }

    private fun buildApi(url: String): AniloversBackendApi {
        val client = OkHttpClient.Builder()
            .addInterceptor(
                authInterceptor(
                    tokenProvider = { PrefManager.getVal<String>(PrefName.BackendSessionToken) },
                    onUnauthorized = { AniloversSession.onUnauthorized() }
                )
            )
            .build()
        return Retrofit.Builder()
            .baseUrl(url)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AniloversBackendApi::class.java)
    }

    /**
     * Menjadikan URL dari backend absolut. Backend mengirim path relatif untuk
     * halaman chapter (`/v1/proxy/image?...`), sedangkan pemuat gambar butuh URL
     * lengkap.
     */
    fun absoluteUrl(path: String): String {
        val trimmed = path.trim()
        if (trimmed.isEmpty()) return trimmed
        if (trimmed.contains("://")) return trimmed
        return baseUrl.trimEnd('/') + "/" + trimmed.trimStart('/')
    }

    /**
     * Merapikan URL yang diketik pengguna: spasi dibuang, skema `http://` ditambahkan bila
     * belum ada, dan Retrofit mewajibkan URL berakhir dengan '/'.
     */
    fun normalizeBaseUrl(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        val withScheme = if (trimmed.contains("://")) trimmed else "http://$trimmed"
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }
}
