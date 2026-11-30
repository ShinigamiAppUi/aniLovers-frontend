package app.anilovers.settings.screens

import app.anilovers.settings.rows.SettingsScreen

/** Every settings group drawn from rows, in the order of the settings home list. Search reads this. */
object SettingsScreens {
    val all: List<SettingsScreen> get() = listOf(
        app.anilovers.settings.AccountsScreen,
        app.anilovers.settings.NotificationScreen,
        app.anilovers.settings.AnimeScreen,
        app.anilovers.settings.MangaScreen,
        app.anilovers.settings.ExtensionsScreen,
        app.anilovers.settings.TorrentScreen,
        app.anilovers.settings.ThemeScreen,
        app.anilovers.settings.CommonScreen,
        app.anilovers.settings.data.DataScreen,
        app.anilovers.settings.AboutScreen,
        app.anilovers.settings.PlayerHubScreen,
        app.anilovers.settings.PlayerInternalScreen,
        app.anilovers.settings.PlayerGesturesScreen,
        app.anilovers.settings.PlayerDecoderScreen,
        app.anilovers.settings.PlayerSubtitlesScreen,
        app.anilovers.settings.PlayerAudioScreen,
        app.anilovers.settings.PlayerCustomButtonsScreen,
        app.anilovers.settings.PlayerScriptEditorScreen,
        app.anilovers.settings.PlayerAdvancedScreen,
    )
}
