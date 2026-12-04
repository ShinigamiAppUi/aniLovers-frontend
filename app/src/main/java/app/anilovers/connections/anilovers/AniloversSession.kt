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
 *
 * Logika state-nya ada di [AniloversSessionState] (tanpa Android, diuji di JVM);
 * object ini hanya menyambungkannya ke prefs dan snackbar.
 */
object AniloversSession {

    private object PrefSessionStore : AniloversSessionStore {
        override var token: String
            get() = PrefManager.getVal<String>(PrefName.BackendSessionToken)
            set(value) = PrefManager.setVal(PrefName.BackendSessionToken, value)

        override var username: String
            get() = PrefManager.getVal<String>(PrefName.BackendUsername)
            set(value) = PrefManager.setVal(PrefName.BackendUsername, value)

        override var expiresAt: Long
            get() = PrefManager.getVal<Long>(PrefName.BackendSessionExpiresAt)
            set(value) = PrefManager.setVal(PrefName.BackendSessionExpiresAt, value)

        override var expiredNoticePending: Boolean
            get() = PrefManager.getVal<Boolean>(PrefName.BackendSessionExpiredNotice)
            set(value) = PrefManager.setVal(PrefName.BackendSessionExpiredNotice, value)
    }

    private val state = AniloversSessionState(PrefSessionStore)

    /**
     * Menyimpan hasil login. [expiresInSeconds] diambil dari respons backend
     * (`expiresIn`, dalam DETIK). Bila backend tidak mengirimkannya, masa berlaku
     * dibiarkan tidak diketahui (0) dan token baru dianggap mati saat backend
     * membalas 401.
     */
    fun save(token: String, username: String, expiresInSeconds: Long?) =
        state.save(token, username, expiresInSeconds)

    fun token(): String = state.token()

    /** Username tersimpan dari respons login; kosong bila belum login. */
    fun username(): String = state.username()

    /** Epoch millis masa berlaku token; 0 berarti tidak diketahui. */
    fun expiresAt(): Long = state.expiresAt()

    /** Token ada dan, bila masa berlakunya diketahui, belum lewat. Tidak mengubah state. */
    fun isActive(now: Long = System.currentTimeMillis()): Boolean =
        SessionRules.isAlive(token(), expiresAt(), now)

    /**
     * Cek sesi tanpa memanggil backend. Token yang sudah lewat masa berlakunya
     * dibersihkan di sini supaya UI tidak lagi menampilkan status login.
     */
    fun validate(): Boolean {
        if (!state.hasToken()) return false
        if (state.isActive()) return true
        state.endExpired()
        notifyExpiredOnce()
        return false
    }

    /**
     * Dipanggil saat backend membalas 401: token sudah tidak berlaku, jadi sesi lokal
     * dibersihkan dan pengguna ditandai perlu login lagi.
     *
     * @return true bila memang ada sesi yang diakhiri.
     */
    fun onUnauthorized(): Boolean {
        if (!state.hasToken()) return false
        state.endExpired()
        notifyExpiredOnce()
        return true
    }

    /**
     * Menampilkan pemberitahuan "perlu login lagi" satu kali saja. Penanda baru
     * dihapus setelah snackbar benar-benar ditampilkan, jadi bila saat itu tidak ada
     * Activity (mis. refresh di background), pemberitahuan tetap menunggu dan muncul
     * di layar berikutnya.
     */
    fun notifyExpiredOnce() {
        if (!state.hasPendingExpiredNotice()) return
        if (App.currentActivity() == null) return
        if (state.consumeExpiredNotice()) {
            snackString(R.string.backend_session_expired)
        }
    }

    /** Logout lokal: bersihkan token, username, masa berlaku, dan pemberitahuan. */
    fun logoutLocally() = state.logoutLocally()
}
