package app.anilovers.connections.comick

import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import app.anilovers.R
import app.anilovers.client
import app.anilovers.logError
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName
import app.anilovers.snackString
import app.anilovers.startMainActivity
import app.anilovers.themes.ThemeManager
import app.anilovers.tryWithSuspend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class Login : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ThemeManager(this).applyTheme()
        try {
            val data: Uri = intent?.data
                ?: throw Exception(getString(R.string.comick_login_uri_not_found))
            val codeVerifier = PrefManager.getVal(PrefName.ComickCodeChallenge, null as String?)
                ?: throw Exception(getString(R.string.comick_login_code_challenge_not_found))
            val code = data.getQueryParameter("code")
                ?: throw Exception(getString(R.string.comick_login_code_not_present))

            snackString(getString(R.string.logging_in_comick))
            lifecycleScope.launch(Dispatchers.IO) {
                tryWithSuspend(true) {
                    val res = client.post(
                        "${Comick.oauthHost}/token",
                        data = mapOf(
                            "client_id" to Comick.clientId,
                            "code" to code,
                            "code_verifier" to codeVerifier,
                            "grant_type" to "authorization_code",
                            "redirect_uri" to Comick.redirectUri,
                            "resource" to Comick.resource
                        ),
                        headers = mapOf("Accept" to "application/json")
                    ).parsed<ComickToken>()
                    Comick.saveResponse(res)
                    Comick.token = res.accessToken
                    snackString(getString(R.string.getting_user_data))
                    Comick.query.getUserData()
                    launch(Dispatchers.Main) {
                        startMainActivity(this@Login)
                    }
                }
            }
        } catch (e: Exception) {
            logError(e, snackbar = false)
            startMainActivity(this)
        }
    }
}
