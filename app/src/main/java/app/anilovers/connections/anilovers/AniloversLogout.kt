package app.anilovers.connections.anilovers

/**
 * Urutan logout backend anilovers.
 *
 * Endpoint `POST /v1/auth/logout` membaca token dari header `Authorization`, jadi
 * token lokal harus masih ada saat panggilan berjalan; baru setelah itu state lokal
 * dibersihkan. Kalau token dihapus lebih dulu, interceptor tidak mengirim header dan
 * sesi di server tetap hidup sampai kedaluwarsa.
 *
 * Kegagalan jaringan/server diabaikan supaya pengguna tetap bisa logout saat offline.
 * Dipisah dari [AniloversAuth] (yang butuh Context) agar urutannya bisa diuji dengan
 * MockWebServer di JVM.
 */
object AniloversLogout {

    /**
     * @param hasSession dicek sebelum memanggil server; tanpa sesi tidak ada yang perlu
     *   diakhiri di server, jadi [logoutRemote] dilewati.
     * @param logoutRemote panggilan ke backend; berjalan selama token masih tersimpan.
     * @param clearLocal pembersihan token/username lokal; selalu dijalankan sekali.
     */
    suspend fun run(
        hasSession: Boolean,
        logoutRemote: suspend () -> Unit,
        clearLocal: () -> Unit
    ) {
        if (hasSession) {
            try {
                logoutRemote()
            } catch (e: Exception) {
                // Best-effort: sesi lokal tetap harus berakhir.
            }
        }
        clearLocal()
    }
}
