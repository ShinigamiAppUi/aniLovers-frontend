package app.anilovers.parsers

import app.anilovers.FileUrl
import app.anilovers.connections.anilovers.AniloversBackendApi
import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.connections.anilovers.ReadAccess
import app.anilovers.connections.anilovers.ReadAccessReason
import app.anilovers.connections.anilovers.SourceResponse
import app.anilovers.media.Media
import app.anilovers.util.Logger
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException

/** Nomor chapter dari backend (float) menjadi teks tanpa desimal yang tidak perlu. */
internal fun formatChapterNumber(value: Double?): String {
    if (value == null) return ""
    return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}

/**
 * Parser manga yang membaca katalog AniLovers Backend.
 *
 * Bedanya dengan [BackendAnimeParser] hanya di endpoint: daftar chapter diambil
 * dari `GET v1/manga/:id/chapters` dan isi halaman dari `GET v1/chapters/:id`.
 * Endpoint chapter bersifat guarded (butuh sesi backend) dan memotong satu Key
 * Member per chapter, jadi kegagalan otorisasi dilaporkan sebagai daftar kosong
 * alih-alih membuat aplikasi crash.
 *
 * `mangaLink` selalu UUID media hasil `v1/search` milik backend, sehingga
 * ShowResponse tersimpan per source lewat [saveName].
 */
class BackendMangaParser(
    private val source: SourceResponse,
    private val api: AniloversBackendApi = AniloversBackendClient.api
) : MangaParser() {

    private val sourceKey: String? =
        source.name?.takeIf { it.isNotBlank() } ?: source.id?.takeIf { it.isNotBlank() }

    override val name: String = source.parserDisplayName()

    override val saveName: String =
        "backend_manga_" + (sourceKey ?: name).lowercase().replace(" ", "_")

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
                    type = MEDIA_TYPE,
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
                Logger.log("BackendMangaParser autoSearch anilist error: ${e.message}")
            }
        }
        return super.autoSearch(mediaObj)
    }

    override suspend fun search(query: String): List<ShowResponse> = withContext(Dispatchers.IO) {
        try {
            val response = api.searchAnime(
                query = query,
                source = sourceKey,
                type = MEDIA_TYPE,
                limit = SEARCH_LIMIT
            )
            if (!response.success) {
                emptyList()
            } else {
                response.data.map { manga ->
                    ShowResponse(
                        name = manga.titleRomaji,
                        link = manga.id,
                        coverUrl = FileUrl.get(manga.posterUrl) ?: FileUrl(defaultImage)
                    )
                }
            }
        } catch (e: Exception) {
            Logger.log("BackendMangaParser search error: ${e.message}")
            emptyList()
        }
    }

    override suspend fun loadChapters(
        mangaLink: String,
        extra: Map<String, String>?,
        sManga: SManga
    ): List<MangaChapter> = withContext(Dispatchers.IO) {
        try {
            val response = api.getMangaChapters(mangaLink)
            if (!response.success) {
                emptyList()
            } else {
                response.data.mapNotNull { chapter ->
                    val chapterId = chapter.id?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val number = formatChapterNumber(chapter.chapterNumber)
                    val chapterName = chapter.title?.trim()?.takeIf { it.isNotBlank() }
                        ?: "Chapter $number"
                    MangaChapter(
                        number = number,
                        link = chapterId,
                        title = chapter.title,
                        scanlator = name,
                        sChapter = SChapter.create().apply {
                            url = chapterId
                            this.name = chapterName
                            chapter_number = chapter.chapterNumber?.toFloat() ?: -1f
                        }
                    )
                }
            }
        } catch (e: Exception) {
            Logger.log("BackendMangaParser loadChapters error: ${e.message}")
            emptyList()
        }
    }

    override suspend fun loadImages(
        chapterLink: String,
        sChapter: SChapter
    ): List<MangaImage> = withContext(Dispatchers.IO) {
        try {
            val response = api.getChapter(chapterLink)
            // Chapter novel tidak punya halaman gambar; jangan kirim halaman kosong
            // sebagai gambar rusak ke reader.
            if (!response.success) {
                // Endpoint membalas 200 dengan success=false tanpa kode HTTP yang
                // bisa dipetakan; laporkan sebagai kegagalan umum.
                ReadAccess.fail(ReadAccessReason.UNKNOWN)
                emptyList()
            } else if (response.data.type == TYPE_NOVEL) {
                emptyList()
            } else {
                ReadAccess.clear()
                response.data.pages.orEmpty().mapNotNull { page ->
                    val url = page.url?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    // Backend mengirim path proxy relatif (`/v1/proxy/image?...`).
                    MangaImage(AniloversBackendClient.absoluteUrl(url))
                }
            }
        } catch (e: HttpException) {
            // 401 = belum login, 403 = Key Member habis. Sebabnya disimpan supaya
            // pembaca bisa menampilkan pesan, bukan halaman kosong.
            ReadAccess.fail(ReadAccessReason.of(e.code()))
            Logger.log("BackendMangaParser loadImages HTTP ${e.code()}")
            emptyList()
        } catch (e: Exception) {
            Logger.log("BackendMangaParser loadImages error: ${e.message}")
            emptyList()
        }
    }

    companion object {
        private const val MEDIA_TYPE = "manga"
        private const val TYPE_NOVEL = "novel"
        private const val SEARCH_LIMIT = 50
    }
}
