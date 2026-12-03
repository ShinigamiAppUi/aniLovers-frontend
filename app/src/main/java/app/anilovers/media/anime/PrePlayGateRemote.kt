package app.anilovers.media.anime

import app.anilovers.connections.anilovers.AniloversBackendClient
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName

/**
 * Pengambil status premium dan konfigurasi gate dari backend.
 *
 * Semua panggilan bersifat best-effort: bila gagal (offline, 401, endpoint belum
 * tersedia), nilai fallback (non-premium, 90/5) tetap dipakai sehingga gate tetap
 * berfungsi. Status premium hanya bisa terdeteksi bila token sesi backend tersimpan
 * di [PrefName.BackendSessionToken].
 */
object PrePlayGateRemote {

    @Volatile
    var isPremium: Boolean = false

    suspend fun refresh() {
        val token = runCatching { PrefManager.getVal<String>(PrefName.BackendSessionToken) }
            .getOrDefault("")
            .trim()
        val authHeader = if (token.isNotBlank()) "Bearer $token" else null

        // 1. Status premium via entitlements backend.
        if (authHeader != null) {
            runCatching {
                val ent = AniloversBackendClient.api.getMyEntitlements(authHeader).data
                isPremium = ent.noAds == true || ent.isVipActive == true
            }
            // gagal -> tetap non-premium
        } else {
            isPremium = false
        }

        // 2. Durasi gate dari config backend (fallback 90/5 jika gagal).
        runCatching {
            val cfg = AniloversBackendClient.api.getGateConfig()
            val total = cfg.totalSeconds
            if (total != null && total > 0) PrePlayGateConfig.totalSeconds = total
            val skip = cfg.skipAfterSeconds
            if (skip != null && skip >= 0) PrePlayGateConfig.skipAfterSeconds = skip
        }
    }
}