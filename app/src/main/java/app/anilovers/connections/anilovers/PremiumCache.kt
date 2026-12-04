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
 * Cache diikat ke identitas sesi ([cachedIdentity] vs [currentIdentity]) supaya
 * pergantian akun tanpa logout tidak mewarisi bypass premium akun lama. Identitas
 * yang tidak cocok (atau kosong) membuat cache diabaikan.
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
     * Cache hanya berguna bila memang berisi premium, belum lewat batasnya, dan
     * identitas pemiliknya cocok dengan sesi yang sedang aktif. Batas yang sama
     * dianggap kedaluwarsa supaya cache tidak hidup lebih lama dari yang dijanjikan.
     */
    fun isUsable(
        cachedPremium: Boolean,
        validUntilMillis: Long,
        nowMillis: Long
    ): Boolean =
        cachedPremium && validUntilMillis > nowMillis

    fun isUsable(
        cachedPremium: Boolean,
        validUntilMillis: Long,
        nowMillis: Long,
        cachedIdentity: String,
        currentIdentity: String
    ): Boolean =
        isUsable(cachedPremium, validUntilMillis, nowMillis) &&
            cachedIdentity.trim().isNotEmpty() &&
            cachedIdentity.trim() == currentIdentity.trim()
}

/** Adapter prefs untuk [PremiumCacheRules]. */
object PremiumCache {

    fun save(
        isPremium: Boolean,
        identity: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ) {
        PrefManager.setVal(PrefName.BackendPremiumCached, isPremium)
        PrefManager.setVal(
            PrefName.BackendPremiumCachedIdentity,
            if (isPremium) identity.trim() else ""
        )
        PrefManager.setVal(
            PrefName.BackendPremiumCachedUntil,
            if (isPremium) PremiumCacheRules.validUntil(nowMillis) else 0L
        )
    }

    fun isUsable(
        identity: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean =
        PremiumCacheRules.isUsable(
            cachedPremium = PrefManager.getVal<Boolean>(PrefName.BackendPremiumCached),
            validUntilMillis = PrefManager.getVal<Long>(PrefName.BackendPremiumCachedUntil),
            nowMillis = nowMillis,
            cachedIdentity = PrefManager.getVal<String>(PrefName.BackendPremiumCachedIdentity),
            currentIdentity = identity
        )

    fun clear() = save(isPremium = false, identity = "")
}