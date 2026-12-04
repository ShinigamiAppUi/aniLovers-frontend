package app.anilovers.connections.anilovers

import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName

/**
 * Aturan cache entitlement premium terakhir.
 *
 * Status premium hanya diketahui dari `GET /v1/me/entitlements`, jadi tanpa cache
 * gangguan jaringan sesaat membuat pengguna premium tiba-tiba melihat gate. Cache
 * ini menyimpan hasil sukses terakhir selama [TTL_MILLIS]; backend tetap otoritatif:
 * respons sukses non-premium dan sesi yang berakhir (401/kedaluwarsa) menghapusnya.
 *
 * Murni (tanpa Android) agar bisa diuji di JVM; adapter prefs-nya [PremiumCache].
 */
object PremiumCacheRules {

    /** Umur cache premium: 7 hari sejak respons sukses terakhir. */
    const val TTL_MILLIS: Long = 7L * 24 * 60 * 60 * 1000

    /** Epoch millis kapan cache berhenti dipakai. */
    fun validUntil(nowMillis: Long, ttlMillis: Long = TTL_MILLIS): Long =
        nowMillis + ttlMillis.coerceAtLeast(0L)

    /**
     * Cache hanya berguna bila memang berisi premium dan belum lewat batasnya.
     * Batas yang sama dianggap kedaluwarsa supaya cache tidak hidup lebih lama dari
     * yang dijanjikan.
     */
    fun isUsable(cachedPremium: Boolean, validUntilMillis: Long, nowMillis: Long): Boolean =
        cachedPremium && validUntilMillis > nowMillis
}

/** Adapter prefs untuk [PremiumCacheRules]. */
object PremiumCache {

    fun save(isPremium: Boolean, nowMillis: Long = System.currentTimeMillis()) {
        PrefManager.setVal(PrefName.BackendPremiumCached, isPremium)
        PrefManager.setVal(
            PrefName.BackendPremiumCachedUntil,
            if (isPremium) PremiumCacheRules.validUntil(nowMillis) else 0L
        )
    }

    fun isUsable(nowMillis: Long = System.currentTimeMillis()): Boolean =
        PremiumCacheRules.isUsable(
            cachedPremium = PrefManager.getVal<Boolean>(PrefName.BackendPremiumCached),
            validUntilMillis = PrefManager.getVal<Long>(PrefName.BackendPremiumCachedUntil),
            nowMillis = nowMillis
        )

    fun clear() = save(isPremium = false)
}
