package app.anilovers.parsers

import app.anilovers.FileUrl
import app.anilovers.connections.anilovers.AniloversBackendApi
import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.connections.anilovers.SourceResponse
import app.anilovers.media.Media
import app.anilovers.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Parser novel yang membaca katalog AniLovers Backend.
 *
 * Novel di aplikasi ini dibaca sebagai EPUB, bukan sebagai teks live: alur
 * `BookDialog` hanya menampilkan daftar chapter, lalu
 * [app.anilovers.download.novel.NovelDownloaderService] mengubah satu chapter
 * menjadi `0.epub`. Karena itu tiap link chapter di [loadBook] memakai URL
 * `v1/chapters/:id` milik backend dan [chapterHtml] mengubah `contentMarkdown`
 * dari endpoint itu menjadi HTML yang siap dipaketkan.
 *
 * Endpoint chapter bersifat guarded (butuh sesi backend) dan memotong satu Key
 * Member, jadi kegagalan otorisasi menghasilkan `null`/daftar kosong.
 */
class BackendNovelParser(
    private val source: SourceResponse,
    private val api: AniloversBackendApi = AniloversBackendClient.api
) : NovelParser() {

    private val sourceKey: String? =
        source.name?.takeIf { it.isNotBlank() } ?: source.id?.takeIf { it.isNotBlank() }

    override val name: String = source.parserDisplayName()

    override val saveName: String =
        "backend_novel_" + (sourceKey ?: name).lowercase().replace(" ", "_")

    override val hostUrl: String =
        source.baseUrl?.takeIf { it.isNotBlank() } ?: AniloversBackendClient.baseUrl

    override val language: String = source.language?.takeIf { it.isNotBlank() } ?: "English"

    override val volumeRegex: Regex = Regex("""\b(?:volume|vol)\s*(\d+)""", RegexOption.IGNORE_CASE)

    /**
     * Cari novel lewat ID AniList lebih dulu supaya tidak menebak judul.
     * Kalau ID tidak ada atau novel tidak ada di backend, jatuh ke pencarian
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
                    type = "novel",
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
                Logger.log("BackendNovelParser autoSearch anilist error: ${e.message}")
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
                response.data.map { novel ->
                    ShowResponse(
                        name = novel.titleRomaji,
                        link = novel.id,
                        coverUrl = FileUrl.get(novel.posterUrl) ?: FileUrl(defaultImage)
                    )
                }
            }
        } catch (e: Exception) {
            Logger.log("BackendNovelParser search error: ${e.message}")
            emptyList()
        }
    }

    override suspend fun loadBook(link: String, extra: Map<String, String>?): Book =
        withContext(Dispatchers.IO) {
            val fallback = Book("", "", null, emptyList())
            try {
                val chapters = api.getMangaChapters(link)
                if (!chapters.success) return@withContext fallback

                // Tiap link berisi URL endpoint chapter; labelnya dibawa lewat
                // header karena daftar chapter di UI dibangun dari Book.links.
                val links = chapters.data.mapNotNull { chapter ->
                    val chapterId = chapter.id?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val label = chapter.title?.trim()?.takeIf { it.isNotBlank() }
                        ?: "Chapter ${formatChapterNumber(chapter.chapterNumber)}"
                    FileUrl(
                        url = chapterUrl(chapterId),
                        headers = mapOf(CHAPTER_NAME_HEADER to label)
                    )
                }

                Book(
                    name = name,
                    img = FileUrl(defaultImage),
                    description = null,
                    links = links
                )
            } catch (e: Exception) {
                Logger.log("BackendNovelParser loadBook error: ${e.message}")
                fallback
            }
        }

    /**
     * Mengambil satu chapter dari backend lalu mengubahnya menjadi HTML.
     *
     * @param link URL `v1/chapters/:id` dari [loadBook] (atau id chapter mentah).
     * @return HTML siap dipaketkan jadi EPUB, atau null bila chapter tidak bisa
     * diambil (belum login, Key habis, atau isinya kosong).
     */
    suspend fun chapterHtml(link: String): String? = withContext(Dispatchers.IO) {
        val chapterId = chapterIdFrom(link) ?: return@withContext null
        try {
            val response = api.getChapter(chapterId)
            if (!response.success) return@withContext null
            val markdown = response.data.contentMarkdown?.trim()
            if (markdown.isNullOrBlank()) return@withContext null
            markdownToHtml(markdown)
        } catch (e: Exception) {
            Logger.log("BackendNovelParser chapterHtml error: ${e.message}")
            null
        }
    }

    private fun chapterUrl(chapterId: String): String =
        AniloversBackendClient.absoluteUrl("v1/chapters/$chapterId")

    /** Menerima URL penuh dari [loadBook] maupun id chapter mentah. */
    private fun chapterIdFrom(link: String): String? {
        val trimmed = link.trim()
        if (trimmed.isEmpty()) return null
        val last = trimmed.trimEnd('/').substringAfterLast('/')
        return last.takeIf { it.isNotBlank() }
    }

    companion object {
        private const val MEDIA_TYPE = "novel"
        private const val SEARCH_LIMIT = 50

        /** Header yang dibaca `MediaDetailsViewModel.postNovelChapters` sebagai label chapter. */
        private const val CHAPTER_NAME_HEADER = "X-Chapter-Name"

        /**
         * Markdown sederhana → HTML. Backend mengirim `contentMarkdown`; reader
         * hanya butuh paragraf, jadi baris kosong dipakai sebagai pemisah dan
         * karakter khusus di-escape agar teks tetap utuh.
         */
        fun markdownToHtml(markdown: String): String {
            val body = markdown
                .replace("\r\n", "\n")
                .split(Regex("""\n\s*\n"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n") { paragraph ->
                    "<p>" + paragraph
                        .replace("&", "&amp;")
                        .replace("<", "&lt;")
                        .replace(">", "&gt;")
                        .replace("\n", "<br/>") + "</p>"
                }
            return "<html><body>$body</body></html>"
        }
    }
}
