package app.anilovers.connections.anilovers

import android.content.Context
import android.content.Intent
import app.anilovers.BuildConfig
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

    /**
     * Client ID default dari build (gradle.properties / -P / env). Kosong bila build
     * tidak mengisinya; Settings bisa menimpanya saat runtime.
     */
    val buildClientId: String = BuildConfig.BACKEND_GOOGLE_CLIENT_ID.trim()

    /** Client ID efektif: isian Settings bila ada, kalau tidak default build. */
    fun webClientId(): String =
        PrefManager.getVal<String>(PrefName.BackendGoogleClientId).trim().ifBlank { buildClientId }

    fun getClient(context: Context): GoogleSignInClient? {
        val clientId = webClientId()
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
                // Masa berlaku ikut disimpan supaya sesi mati bisa dideteksi lokal,
                // tidak hanya menunggu 401 dari backend.
                AniloversSession.save(
                    token = token,
                    username = data.username?.trim().orEmpty()
                        .ifBlank { data.displayName?.trim().orEmpty() },
                    expiresInSeconds = data.expiresIn
                )
                true
            }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Login hanya dianggap aktif bila token ada dan belum lewat masa berlakunya;
     * token yang sudah mati dibersihkan di sini (lihat [AniloversSession.validate]).
     */
    fun isLoggedIn(): Boolean = AniloversSession.validate()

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
        AniloversLogout.run(
            hasSession = isLoggedIn(),
            logoutRemote = { AniloversBackendClient.api.logout() },
            clearLocal = {
                AniloversSession.logoutLocally()
                // Premium cache milik sesi ini; jangan sampai dipakai sesi berikutnya.
                PremiumCache.clear()
            }
        )
        getClient(context)?.signOut()
    }
}