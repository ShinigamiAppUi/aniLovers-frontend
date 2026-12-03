package app.anilovers.connections.anilovers

/**
 * Aturan murni sesi backend anilovers: masa berlaku token dan kapan 401 berarti
 * sesi mati. Dipisah dari [AniloversSession] (yang menyentuh prefs, Activity, dan
 * snackbar) supaya bisa diuji di JVM biasa tanpa emulator.
 *
 * Satuan `expiresIn` dari backend adalah DETIK, bukan milidetik. Handler login
 * backend menghitungnya seperti ini (internal/handler/auth.go):
 *
 *     ExpiresIn: expiresInSeconds(result.Session, h.svc.TTL(), time.Now())
 *     ...
 *     remaining := time.UnixMilli(s.ExpiresAt).Sub(now)
 *     return int64(remaining.Seconds())
 *
 * Jadi `expiresIn = 2592000` berarti 30 hari. [expiresAtFromSeconds] yang
 * mengalikannya dengan 1000 untuk mendapat epoch millis; memakai nilai mentah
 * sebagai millis akan membuat sesi dianggap hidup hanya 43 menit, sedangkan
 * menganggapnya milidetik lalu dikali 1000 lagi membuat sesi hidup ~137 tahun.
 */
object SessionRules {

    /** Epoch millis masa berlaku, atau 0 bila backend tidak memberi masa berlaku. */
    fun expiresAtFromSeconds(expiresInSeconds: Long?, nowMillis: Long): Long =
        if (expiresInSeconds != null && expiresInSeconds > 0) {
            nowMillis + expiresInSeconds * 1000L
        } else {
            0L
        }

    fun hasToken(token: CharSequence): Boolean = token.isNotBlank()

    /** Token ada dan, bila masa berlakunya diketahui, belum lewat. */
    fun isAlive(token: String, expiresAtMillis: Long, nowMillis: Long): Boolean =
        hasToken(token) && (expiresAtMillis <= 0L || nowMillis < expiresAtMillis)

    fun isExpired(expiresAtMillis: Long, nowMillis: Long): Boolean =
        expiresAtMillis > 0L && nowMillis >= expiresAtMillis

    /**
     * 401 pada endpoint guarded berarti token sudah mati. Endpoint auth
     * (`/v1/auth/...`) dikecualikan karena 401 di sana adalah kegagalan
     * login/logout itu sendiri,
     * bukan sesi yang kedaluwarsa.
     */
    fun endsSessionOnUnauthorized(statusCode: Int, requestPath: String): Boolean =
        statusCode == 401 && !requestPath.contains("/v1/auth/")
}
