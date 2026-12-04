package app.anilovers.media.anime

import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.connections.anilovers.AniloversSession
import app.anilovers.connections.anilovers.PremiumCache

/**
 * Pengambil status premium dan konfigurasi gate dari backend.
 *
 * Semua panggilan bersifat best-effort: bila gagal (offline, 401, endpoint belum
 * tersedia), nilai fallback (non-premium, 90/5) tetap dipakai sehingga gate tetap
 * berfungsi. Status premium hanya bisa terdeteksi bila ada sesi backend yang masih
 * berlaku (lihat [AniloversSession]).
 *
 * Hasil entitlement yang sukses disimpan [PremiumCache] selama beberapa hari, jadi
 * gangguan jaringan sesaat tidak membuat pengguna premium melihat gate. Cache tetap
 * dibuang saat backend menyatakan sesi mati (401) atau pengguna logout.
 */
object PrePlayGateRemote {

    @Volatile
    var isPremium: Boolean = false

    suspend fun refresh() {
        // 1. Status premium via entitlements backend, hanya bila sesi masih berlaku.
        //    validate() membersihkan token yang sudah kedaluwarsa secara lokal.
        if (!AniloversSession.validate()) {
            // Tanpa sesi, cache premium lama tidak boleh dipakai (mis. setelah logout
            // atau token kedaluwarsa).
            isPremium = false
            PremiumCache.clear()
        } else {
            runCatching {
                val ent = AniloversBackendClient.api
                    .getMyEntitlements("Bearer ${AniloversSession.token()}").data
                val premium = ent.noAds == true || ent.isVipActive == true
                isPremium = premium
                // Backend otoritatif: simpan hasilnya, diikat ke sesi yang sedang
                // aktif, atau buang cache bila premium sudah tidak aktif.
                PremiumCache.save(premium, AniloversSession.username())
            }.onFailure {
                // Bisa jadi backend menolak token (401): interceptor sudah menghapus
                // sesi. Hanya gangguan jaringan dengan sesi yang masih hidup yang boleh
                // memakai cache terakhir.
                if (AniloversSession.isActive()) {
                    isPremium = PremiumCache.isUsable(AniloversSession.username())
                } else {
                    isPremium = false
                    PremiumCache.clear()
                }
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
