package app.anilovers.connections.anilist

import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import app.anilovers.logError
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName
import app.anilovers.startMainActivity
import app.anilovers.themes.ThemeManager

class Login : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ThemeManager(this).applyTheme()
        val data: Uri? = intent?.data
        try {
            val rawQuery = data?.encodedFragment ?: data?.encodedQuery
            val parsedToken = rawQuery
                ?.let { Uri.parse("https://localhost?$it").getQueryParameter("access_token") }
                ?.takeIf { it.isNotBlank() }
                ?: Regex("""(?<=access_token=)[^&]+""").find(data?.toString().orEmpty())?.value
            if (!parsedToken.isNullOrBlank()) {
                Anilist.saveToken(parsedToken)
            }
        } catch (e: Exception) {
            logError(e)
        }
        startMainActivity(this)
        finish()
    }
}
