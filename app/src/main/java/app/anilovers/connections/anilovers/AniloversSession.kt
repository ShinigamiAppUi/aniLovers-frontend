package app.anilovers.connections.anilovers

import app.anilovers.App
import app.anilovers.R
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName
import app.anilovers.snackString

/**
 * Status sesi backend anilovers: masa berlaku token, deteksi sesi mati (401), dan
 * pemberitahuan sekali ke pengguna bahwa mereka perlu login lagi.
 *
 * Sebelumnya token yang sudah ditolak backend tetap dianggap login: Settings masih
 * menampilkan Logout padahal entitlements gagal, jadi premium hilang diam-diam.
 * Semua jalur yang memakai sesi sekarang lewat object ini.
 */
object AniloversSession {

    /**
     * Menyimpan hasil login. [expiresInSeconds] diambil dari respons backend
     * (`expiresIn`, dalam detik). Bila backend tidak mengirimkannya, masa berlaku
     * dibiarkan tidak diketahui (0) dan token baru dianggap mati saat backend
     * membalas 401.
     */
    fun save(token: String, username: String, expiresInSeconds: Long?) {
        PrefManager.setVal(PrefName.BackendSessionToken, token)
        PrefManager.setVal(PrefName.BackendUsername, username)
        PrefManager.setVal(PrefName.BackendSessionExpiresAt, expiresAtFrom(expiresInSeconds))
        // Login baru membatalkan pemberitahuan sesi berakhir yang belum sempat tampil.
        PrefManager.setVal(PrefName.BackendSessionExpiredNotice, false)
    }

    private fun expiresAtFrom(expiresInSeconds: Long?): Long =
        if (expiresInSeconds != null && expiresInSeconds > 0) {
            System.currentTimeMillis() + expiresInSeconds * 1000L
        } else {
            0L
        }

    fun token(): String =
        PrefManager.getVal<String>(PrefName.BackendSessionToken).trim()

    /** Epoch millis masa berlaku token; 0 berarti tidak diketahui. */
    fun expiresAt(): Long =
        PrefManager.getVal<Long>(PrefName.BackendSessionExpiresAt)

    /** Token ada dan, bila masa berlakunya diketahui, belum lewat. Tidak mengubah state. */
    fun isActive(now: Long = System.currentTimeMillis()): Boolean {
        if (token().isBlank()) return false
        val expiresAt = expiresAt()
        return expiresAt <= 0L || now < expiresAt
    }

    /**
     * Cek sesi tanpa memanggil backend. Token yang sudah lewat masa berlakunya
     * dibersihkan di sini supaya UI tidak lagi menampilkan status login.
     */
    fun validate(): Boolean {
        if (token().isBlank()) return false
        if (isActive()) return true
        endSession()
        return false
    }

    /**
     * Dipanggil saat backend membalas 401: token sudah tidak berlaku, jadi sesi lokal
     * dibersihkan dan pengguna ditandai perlu login lagi.
     *
     * @return true bila memang ada sesi yang diakhiri.
     */
    fun onUnauthorized(): Boolean {
        if (token().isBlank()) return false
        endSession()
        return true
    }

    private fun endSession() {
        PrefManager.setVal(PrefName.BackendSessionToken, "")
        PrefManager.setVal(PrefName.BackendUsername, "")
        PrefManager.setVal(PrefName.BackendSessionExpiresAt, 0L)
        PrefManager.setVal(PrefName.BackendSessionExpiredNotice, true)
        notifyExpiredOnce()
    }

    /**
     * Menampilkan pemberitahuan "perlu login lagi" satu kali saja. Penanda baru
     * dihapus setelah snackbar benar-benar ditampilkan, jadi bila saat itu tidak ada
     * Activity (mis. refresh di background), pemberitahuan tetap menunggu dan muncul
     * di layar berikutnya.
     */
    fun notifyExpiredOnce() {
        if (!PrefManager.getVal<Boolean>(PrefName.BackendSessionExpiredNotice)) return
        if (App.currentActivity() == null) return
        PrefManager.setVal(PrefName.BackendSessionExpiredNotice, false)
        snackString(R.string.backend_session_expired)
    }

    /** Logout lokal: bersihkan token, username, masa berlaku, dan pemberitahuan. */
    fun logoutLocally() {
        PrefManager.setVal(PrefName.BackendSessionToken, "")
        PrefManager.setVal(PrefName.BackendUsername, "")
        PrefManager.setVal(PrefName.BackendSessionExpiresAt, 0L)
        PrefManager.setVal(PrefName.BackendSessionExpiredNotice, false)
    }
}
