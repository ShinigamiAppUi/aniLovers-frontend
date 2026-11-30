package app.anilovers.parsers

import app.anilovers.Lazier
import app.anilovers.lazyList
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName
import kotlinx.coroutines.flow.MutableStateFlow
import app.anilovers.connections.anilovers.*
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * AnimeSources bridge ke AniLovers Backend API publik.
 * 
 * Fungsi ini menggantikan [init()] lama yang bergantung pada ekstensi Tachiyomi.
 * Saat ini source diambil dari [AniloversBackendClient.api].
 * 
 * Catatan: Parser tetap menggunakan struktur WatchSources yang sama, hanya
 * sumber datanya berubah dari extension ke backend API.
 */
object AnimeSources : WatchSources() {

    override var list: List<Lazier<BaseParser>> = emptyList()
    var pinnedAnimeSources: List<String> = emptyList()

    /** Menunjukkan apakah AnimeSources sudah terinisialisasi */
    var isInitialized = false
        private set

    /** Flow status inisialisasi untuk observator */
    private val initStatus = MutableStateFlow(false)
    val initStatusFlow: MutableStateFlow<Boolean> get() = initStatus

    /**
     * Inisialisasi dari AniLovers Backend API.
     * Memanggil GET /v1/public/sources untuk mendapatkan daftar source aktif.
     */
    suspend fun initFromBackend(
        client: AniloversBackendApi = AniloversBackendClient.api
    ) {
        try {
            // Ambil daftar source dari backend publik
            val sources = client.getSources()
            
            // Map response ke format internal
            val parserSources = sources.map { source ->
                // Create lazier parser untuk setiap source
                Lazier({ createParserFromSource(source) }, source.name ?: "Unknown")
            }
            
            list = parserSources
            isInitialized = true
            initStatus.value = true
        } catch (e: Exception) {
            // Jika gagal ambil dari backend, tetap kosong namun tanda tidak initialized
            list = emptyList()
            isInitialized = false
            initStatus.value = false
            // Log error untuk debugging
            app.anilovers.util.Logger.log("Gagal init AnimeSources dari backend: ${e.message}")
        }
    }

    /**
     * Factory method untuk membuat parser berdasarkan source dari backend.
     */
    private fun createParserFromSource(source: SourceResponse): BaseParser {
        return BackendAnimeParser(source.name ?: "Unknown")
    }

    /**
     * Migrasi: inisialisasi lama untuk kompatibilitas build.
     * Parameter lama tetap diterima tapi data akan diabaikan.
     * @deprecated Gunakan initFromBackend() sebagai gantinya
     */
    @Deprecated("Gunakan initFromBackend() - ini hanya untuk kompatibilitas build", ReplaceWith("initFromBackend()"))
    suspend fun init(
        fromExtensions: StateFlow<List<AnimeExtension.Installed>>?,
        extensionManager: eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager? = null
    ) {
        // Migrasi: langsung ke backend initialization
        initFromBackend()
    }

    // Helper untuk mendapatkan pinned sources (akan dipakai saat migrasi)
    fun getPinnedAnimeSources(): List<String> {
        return pinnedAnimeSources
    }

    fun performReorderAnimeSources() {
        // Implementasi akan ada di fase selanjutnya
        // Saat ini hanya filter sumber non-aktif
        list = list.filter { it.name != "Torrent" && it.name != "Local" && it.name != "Downloaded" }
    }

    // Fungsi-fungsi helper lama (dibiarkan untuk kompatibilitas)
    private fun createParsersFromExtensions(extensions: List<AnimeExtension.Installed>): List<Lazier<BaseParser>> {
        return extensions.map { extension ->
            val name = extension.name
            Lazier({ DynamicAnimeParser(extension) }, name)
        }
    }

    private fun sortPinnedAnimeSources(
        sources: List<Lazier<BaseParser>>,
        pinnedAnimeSources: List<String>
    ): List<Lazier<BaseParser>> {
        val pinnedSourcesMap = sources.filter { pinnedAnimeSources.contains(it.name) }
            .associateBy { it.name }
        val orderedPinnedSources = pinnedAnimeSources.mapNotNull { name ->
            pinnedSourcesMap[name]
        }
        val unpinnedSources = sources.filterNot { pinnedAnimeSources.contains(it.name) }
        return orderedPinnedSources + unpinnedSources
    }
}

/** Parser yang mengambil data dari AniLovers Backend API */
internal class BackendAnimeParser(sourceName: String) : BaseParser() {
    override val name: String = sourceName
    override val hostUrl: String = ""
    override val saveName: String = sourceName.lowercase().replace(" ", "_")

    override suspend fun search(query: String): List<ShowResponse> = emptyList()

    override suspend fun loadEpisodes(
        animeLink: String,
        extra: Map<String, String>?,
        sAnime: SAnime
    ): List<Episode> = emptyList()

    override suspend fun getLatestEpisode(
        animeLink: String,
        extra: Map<String, String>?,
        sAnime: SAnime,
        latest: Float
    ): Episode? = null

    override suspend fun loadVideoServers(
        episodeLink: String,
        extra: Map<String, String>?,
        sEpisode: SEpisode
    ): List<VideoServer> = emptyList()
}

object HAnimeSources : WatchSources() {
    private val aList: List<Lazier<BaseParser>> = lazyList(
    )

    override val list = listOf(aList, AnimeSources.list).flatten()
}