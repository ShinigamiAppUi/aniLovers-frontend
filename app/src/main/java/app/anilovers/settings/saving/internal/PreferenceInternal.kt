package app.anilovers.settings.saving.internal

import kotlin.reflect.KClass

data class Pref(
    val prefLocation: Location,
    val type: KClass<*>,
    val default: Any
)

enum class Location(val location: String, val exportable: Boolean) {
    General("app.anilovers.general", true),
    UI("app.anilovers.ui", true),
    Player("app.anilovers.player", true),
    Reader("app.anilovers.reader", true),
    NovelReader("app.anilovers.novelReader", true),
    Irrelevant("app.anilovers.irrelevant", false),
    AnimeDownloads("animeDownloads", false),  //different for legacy reasons
    Protected("app.anilovers.protected", true),
    ExtensionSettings("app.anilovers.extensionSettings", true);
}
