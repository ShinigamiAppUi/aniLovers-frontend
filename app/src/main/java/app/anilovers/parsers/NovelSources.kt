package app.anilovers.parsers

import app.anilovers.Lazier
import app.anilovers.connections.anilovers.AniloversBackendApi
import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.parsers.novel.DynamicNovelParser
import app.anilovers.parsers.novel.LnReaderNovelParser
import app.anilovers.parsers.novel.NovelExtension
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName
import app.anilovers.util.Logger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

object NovelSources : NovelReadSources() {
    override var list: List<Lazier<BaseParser>> = emptyList()
    var pinnedNovelSources: List<String> = emptyList()
    var isInitialized = false
        private set

    /**
     * Parser dari source novel backend AniLovers. Diisi [initFromBackend] dan
     * ikut disertakan setiap kali daftar dibangun ulang dari extension.
     */
    private var backendParsers: List<Lazier<BaseParser>> = emptyList()

    /** Parser extension terakhir, dipakai untuk membangun ulang daftar setelah init. */
    private var extensionParsers: List<Lazier<BaseParser>> = emptyList()

    /**
     * Mengambil daftar source novel aktif dari backend (`v1/public/sources/novel`).
     * Panggil sebelum [init] agar daftar pertama sudah memuat source backend.
     * Bila backend gagal dihubungi, daftar yang sudah ada dibiarkan apa adanya.
     */
    suspend fun initFromBackend(
        client: AniloversBackendApi = AniloversBackendClient.api
    ) {
        val sources = try {
            client.getNovelSources().data
        } catch (e: Exception) {
            Logger.log("Gagal init NovelSources dari backend: ${e.message}")
            return
        }
        val previousNames = backendParsers.map { it.name }.toSet()
        backendParsers = sources.map { source ->
            Lazier({ BackendNovelParser(source) }, source.parserDisplayName())
        }
        if (isInitialized) {
            list = composeList(extensionParsers.filterNot { it.name in previousNames })
        }
    }

    private fun composeList(
        extensionParsers: List<Lazier<BaseParser>>
    ): List<Lazier<BaseParser>> =
        sortPinnedNovelSources(
            backendParsers + extensionParsers,
            pinnedNovelSources
        ) + offlineSources()

    private fun offlineSources(): List<Lazier<BaseParser>> = listOf(
        Lazier({ LocalNovelParser() }, "Local"),
        Lazier({ OfflineNovelParser() }, "Downloaded")
    )

    suspend fun init(fromExtensions: Flow<List<NovelExtension>>) {
        pinnedNovelSources =
            PrefManager.getNullableVal<List<String>>(PrefName.NovelSourcesOrder, null)
                ?: emptyList()

        val initialExtensions = fromExtensions.first()
        extensionParsers = createParsersFromExtensions(initialExtensions)
        list = composeList(extensionParsers)
        isInitialized = true

        fromExtensions.collect { extensions ->
            extensionParsers = createParsersFromExtensions(extensions)
            list = composeList(extensionParsers)
        }
    }

    fun performReorderNovelSources() {
        //remove the downloaded source from the list to avoid duplicates
        list = list.filter { it.name != "Downloaded" && it.name != "Local" }
        list = sortPinnedNovelSources(list, pinnedNovelSources) + offlineSources()
    }

    private fun createParsersFromExtensions(
        extensions: List<NovelExtension>
    ): List<Lazier<BaseParser>> {
        Logger.log("NovelSources.createParsersFromExtensions: ${extensions.size} extensions")
        return extensions.mapNotNull { ext ->
            when (ext) {
                is NovelExtension.Installed -> {
                    val name = ext.name
                    Lazier({ DynamicNovelParser(ext) }, name)
                }
                is NovelExtension.JsPlugin -> {
                    val plugin = ext.plugin
                    Lazier({ LnReaderNovelParser(plugin) }, plugin.name)
                }
                is NovelExtension.Available -> null
            }
        }
    }

    private fun sortPinnedNovelSources(
        parsers: List<Lazier<BaseParser>>,
        pinnedSources: List<String>
    ): List<Lazier<BaseParser>> {
        val pinnedMap = parsers.filter { pinnedSources.contains(it.name) }
            .associateBy { it.name }
        val ordered  = pinnedSources.mapNotNull { pinnedMap[it] }
        val unpinned = parsers.filterNot { pinnedSources.contains(it.name) }
        return ordered + unpinned
    }
}
