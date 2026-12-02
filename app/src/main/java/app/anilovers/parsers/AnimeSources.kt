package app.anilovers.parsers

import app.anilovers.Lazier
import app.anilovers.connections.anilovers.AniloversBackendApi
import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.util.Logger

/**
 * AnimeSources bridge ke AniLovers Backend API publik.
 *
 * Daftar source diambil dari [AniloversBackendApi.getAnimeSources] (sudah terurut
 * prioritas oleh backend), dan setiap source diwakili satu [BackendAnimeParser].
 * Source lokal ("Local" & "Downloaded") tetap ditambahkan di akhir daftar seperti
 * pada [MangaSources].
 */
object AnimeSources : WatchSources() {

    override var list: List<Lazier<BaseParser>> = emptyList()
    var pinnedAnimeSources: List<String> = emptyList()

    /** Menunjukkan apakah AnimeSources sudah terinisialisasi */
    var isInitialized = false
        private set

    suspend fun initFromBackend(
        client: AniloversBackendApi = AniloversBackendClient.api
    ) {
        val backendSources = try {
            // Envelope `{success, data}`: yang dipakai adalah daftar di `data`.
            client.getAnimeSources().data
        } catch (e: Exception) {
            Logger.log("Gagal init AnimeSources dari backend: ${e.message}")
            emptyList()
        }

        val backendParsers: List<Lazier<BaseParser>> = backendSources.map { source ->
            Lazier({ BackendAnimeParser(source) }, source.parserDisplayName())
        }

        list = backendParsers + offlineSources()
        isInitialized = true
    }

    private fun offlineSources(): List<Lazier<BaseParser>> = listOf(
        Lazier({ LocalAnimeParser() }, "Local"),
        Lazier({ OfflineAnimeParser() }, "Downloaded")
    )

    fun performReorderAnimeSources() {
        val backendSources = list.filter { it.name != "Local" && it.name != "Downloaded" }
        list = sortPinnedAnimeSources(backendSources, pinnedAnimeSources) + offlineSources()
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

object HAnimeSources : WatchSources() {
    override val list: List<Lazier<BaseParser>>
        get() = AnimeSources.list
}
