package app.anilovers.parsers

import app.anilovers.Lazier
import app.anilovers.connections.anilovers.AniloversBackendApi
import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.lazyList
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName
import app.anilovers.util.Logger
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

object MangaSources : MangaReadSources() {
    override var list: List<Lazier<BaseParser>> = emptyList()
    var pinnedMangaSources: List<String> = emptyList()
    var isInitialized = false
        private set

    /**
     * Parser dari source manga backend AniLovers. Diisi [initFromBackend] dan
     * ikut disertakan setiap kali daftar dibangun ulang dari extension, supaya
     * pembaruan extension tidak menghapus source backend.
     */
    private var backendParsers: List<Lazier<BaseParser>> = emptyList()

    /** Parser extension terakhir, dipakai untuk membangun ulang daftar setelah init. */
    private var extensionParsers: List<Lazier<BaseParser>> = emptyList()

    /**
     * Mengambil daftar source manga aktif dari backend (`v1/public/sources/manga`).
     * Panggil sebelum [init] agar daftar pertama sudah memuat source backend.
     * Bila backend gagal dihubungi, daftar yang sudah ada dibiarkan apa adanya.
     */
    suspend fun initFromBackend(
        client: AniloversBackendApi = AniloversBackendClient.api
    ) {
        val sources = try {
            client.getMangaSources().data
        } catch (e: Exception) {
            Logger.log("Gagal init MangaSources dari backend: ${e.message}")
            return
        }
        val previousNames = backendParsers.map { it.name }.toSet()
        backendParsers = sources.map { source ->
            Lazier({ BackendMangaParser(source) }, source.parserDisplayName())
        }
        if (isInitialized) {
            // Source backend lama dibuang agar daftar tidak berisi duplikat saat
            // URL backend diganti dari Settings.
            list = composeList(extensionParsers.filterNot { it.name in previousNames })
        }
    }

    private fun composeList(
        extensionParsers: List<Lazier<BaseParser>>
    ): List<Lazier<BaseParser>> =
        sortPinnedMangaSources(
            backendParsers + extensionParsers,
            pinnedMangaSources
        ) + offlineSources()

    private fun offlineSources(): List<Lazier<BaseParser>> = listOf(
        Lazier({ LocalMangaParser() }, "Local"),
        Lazier({ OfflineMangaParser() }, "Downloaded")
    )

    suspend fun init(
        fromExtensions: StateFlow<List<MangaExtension.Installed>>,
        extensionManager: eu.kanade.tachiyomi.extension.manga.MangaExtensionManager? = null
    ) {
        extensionManager?.awaitInitialized()
        pinnedMangaSources =
            PrefManager.getNullableVal<List<String>>(PrefName.MangaSourcesOrder, null)
                ?: emptyList()

        val initialExtensions = fromExtensions.value
        extensionParsers = createParsersFromExtensions(initialExtensions)
        list = composeList(extensionParsers)
        isInitialized = true

        // Update as StateFlow emits new values
        fromExtensions.collect { extensions ->
            extensionParsers = createParsersFromExtensions(extensions)
            list = composeList(extensionParsers)
        }
    }

    fun performReorderMangaSources() {
        //remove the downloaded source from the list to avoid duplicates
        list = list.filter { it.name != "Downloaded" && it.name != "Local" }
        list = sortPinnedMangaSources(list, pinnedMangaSources) + offlineSources()
    }

    private fun createParsersFromExtensions(extensions: List<MangaExtension.Installed>): List<Lazier<BaseParser>> {
        return extensions.map { extension ->
            val name = extension.name
            Lazier({ DynamicMangaParser(extension) }, name)
        }
    }

    private fun sortPinnedMangaSources(
        sources: List<Lazier<BaseParser>>,
        pinnedMangaSources: List<String>
    ): List<Lazier<BaseParser>> {
        val pinnedSourcesMap = sources.filter { pinnedMangaSources.contains(it.name) }
            .associateBy { it.name }
        val orderedPinnedSources = pinnedMangaSources.mapNotNull { name ->
            pinnedSourcesMap[name]
        }
        val unpinnedSources = sources.filterNot { pinnedMangaSources.contains(it.name) }
        return orderedPinnedSources + unpinnedSources
    }
}

object HMangaSources : MangaReadSources() {
    private val aList: List<Lazier<BaseParser>> = lazyList()
    override val list = listOf(aList, MangaSources.list).flatten()
}
