package app.anilovers.connections.anilovers

/**
 * Penyimpanan minimal yang dibutuhkan [AniloversSessionState]. Implementasi
 * produksinya memakai [app.anilovers.settings.saving.PrefManager]; tes JVM memakai
 * map sederhana.
 */
interface AniloversSessionStore {
    var token: String
    var username: String

    /** Epoch millis masa berlaku; 0 berarti tidak diketahui. */
    var expiresAt: Long

    /** Pemberitahuan "perlu login lagi" yang belum ditampilkan. */
    var expiredNoticePending: Boolean
}

/**
 * State machine sesi backend tanpa ketergantungan Android: menyimpan token dan
 * masa berlakunya, mengakhiri sesi yang kedaluwarsa atau kena 401, dan menandai
 * pemberitahuan login ulang. [AniloversSession] menambahkan prefs, Activity, dan
 * snackbar di atasnya.
 */
class AniloversSessionState(
    private val store: AniloversSessionStore,
    private val now: () -> Long = System::currentTimeMillis
) {

    /** Menyimpan hasil login; [expiresInSeconds] dalam detik (satuan backend). */
    fun save(token: String, username: String, expiresInSeconds: Long?) {
        store.token = token
        store.username = username
        store.expiresAt = SessionRules.expiresAtFromSeconds(expiresInSeconds, now())
        // Login baru membatalkan pemberitahuan sesi berakhir yang belum tampil.
        store.expiredNoticePending = false
    }

    fun token(): String = store.token.trim()

    fun username(): String = store.username.trim()

    fun expiresAt(): Long = store.expiresAt

    fun isActive(): Boolean = SessionRules.isAlive(token(), store.expiresAt, now())

    fun hasToken(): Boolean = SessionRules.hasToken(token())

    /**
     * Akhiri sesi karena masa berlaku lewat atau backend membalas 401. Penanda
     * pemberitahuan dipasang sekali; [consumeExpiredNotice] yang menghapusnya
     * setelah snackbar ditampilkan.
     */
    fun endExpired() {
        store.token = ""
        store.username = ""
        store.expiresAt = 0L
        store.expiredNoticePending = true
    }

    /** Logout biasa: bersihkan semuanya tanpa pemberitahuan sesi berakhir. */
    fun logoutLocally() {
        store.token = ""
        store.username = ""
        store.expiresAt = 0L
        store.expiredNoticePending = false
    }

    fun hasPendingExpiredNotice(): Boolean = store.expiredNoticePending

    /** @return true bila pemberitahuan belum tampil dan sekarang boleh ditampilkan. */
    fun consumeExpiredNotice(): Boolean {
        if (!store.expiredNoticePending) return false
        store.expiredNoticePending = false
        return true
    }
}
