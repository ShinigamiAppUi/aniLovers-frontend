package app.anilovers.connections.anilovers

import android.content.Context
import android.content.Intent
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions

/**
 * Login khusus anilovers (backend), Google only.
 *
 * Flow: Google Sign-In -> ID token -> POST /v1/auth/google -> simpan session token
 * di [PrefName.BackendSessionToken]. Status premium (entitlements) memakai token ini.
 */
object AniloversAuth {

    fun webClientId(context: Context): String =
        PrefManager.getVal<String>(PrefName.BackendGoogleClientId).trim()

    fun getClient(context: Context): GoogleSignInClient? {
        val clientId = webClientId(context)
        if (clientId.isBlank()) return null
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(clientId)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    fun getSignInIntent(context: Context): Intent? = getClient(context)?.signInIntent

    suspend fun handleSignInResult(account: GoogleSignInAccount?): Boolean =
        loginWithIdToken(account?.idToken)

    suspend fun loginWithIdToken(idToken: String?): Boolean {
        if (idToken.isNullOrBlank()) return false
        return try {
            val resp = AniloversBackendClient.api.loginWithGoogle(
                AniloversGoogleLoginRequest(idToken = idToken)
            )
            // Backend membalas envelope `{success, data}`, token ada di `data`.
            val data = resp.data
            val token = data.resolvedToken
            if (token.isNullOrBlank()) false else {
                PrefManager.setVal(PrefName.BackendSessionToken, token)
                PrefManager.setVal(
                    PrefName.BackendUsername,
                    data.username?.trim().orEmpty().ifBlank { data.displayName?.trim().orEmpty() }
                )
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    fun isLoggedIn(): Boolean =
        PrefManager.getVal<String>(PrefName.BackendSessionToken).isNotBlank()

    /** Username tersimpan dari respons login, kosong bila belum login. */
    fun username(): String =
        PrefManager.getVal<String>(PrefName.BackendUsername).trim()

    /**
     * Logout: akhiri sesi di backend dulu (best-effort), baru bersihkan state lokal.
     *
     * Endpoint `POST /v1/auth/logout` membaca token dari header `Authorization` via
     * interceptor, jadi token lokal baru boleh dihapus setelah panggilan selesai —
     * kalau tidak, sesi di server tetap hidup sampai kedaluwarsa. Kegagalan jaringan
     * atau server lama diabaikan supaya pengguna tetap bisa logout saat offline.
     */
    suspend fun logout(context: Context) {
        if (isLoggedIn()) {
            try {
                AniloversBackendClient.api.logout()
            } catch (e: Exception) {
                // Best-effort: sesi lokal tetap harus berakhir.
            }
        }
        PrefManager.setVal(PrefName.BackendSessionToken, "")
        PrefManager.setVal(PrefName.BackendUsername, "")
        getClient(context)?.signOut()
    }
}