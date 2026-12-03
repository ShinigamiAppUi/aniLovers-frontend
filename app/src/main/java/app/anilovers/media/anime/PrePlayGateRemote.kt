package app.anilovers.media.anime

import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.connections.anilovers.AniloversSession

/**
 * Pengambil status premium dan konfigurasi gate dari backend.
 *
 * Semua panggilan bersifat best-effort: bila gagal (offline, 401, endpoint belum
 * tersedia), nilai fallback (non-premium, 90/5) tetap dipakai sehingga gate tetap
 * berfungsi. Status premium hanya bisa terdeteksi bila ada sesi backend yang masih
 * berlaku (lihat [AniloversSession]).
 */
object PrePlayGateRemote {

    @Volatile
    var isPremium: Boolean = false

    suspend fun refresh() {
        // 1. Status premium via entitlements backend, hanya bila sesi masih berlaku.
        //    validate() membersihkan token yang sudah kedaluwarsa secara lokal.
        if (!AniloversSession.validate()) {
            isPremium = false
        } else {
            runCatching {
                val ent = AniloversBackendClient.api
                    .getMyEntitlements("Bearer ${AniloversSession.token()}").data
                isPremium = ent.noAds == true || ent.isVipActive == true
            }.onFailure {
                // Bisa jadi backend menolak token (401): interceptor sudah menghapus
                // sesi, jadi premium tidak boleh tertinggal true dari refresh sebelumnya.
                if (!AniloversSession.isActive()) isPremium = false
            }
        }

        // 2. Durasi gate dari config backend (fallback 90/5 jika gagal).
        runCatching {
            val cfg = AniloversBackendClient.api.getGateConfig()
            val total = cfg.totalSeconds
            if (total != null && total > 0) PrePlayGateConfig.totalSeconds = total
            val skip = cfg.skipAfterSeconds
            if (skip != null && skip >= 0) PrePlayGateConfig.skipAfterSeconds = skip
        }

        // Bila sesi berakhir saat aplikasi di background, pemberitahuannya menunggu
        // sampai ada Activity — momen ini cocok untuk menampilkannya.
        AniloversSession.notifyExpiredOnce()
    }
}