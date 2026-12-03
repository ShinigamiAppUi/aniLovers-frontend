package app.anilovers.connections.anilovers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Satuan `expiresIn` backend adalah detik (lihat internal/handler/auth.go:
 * `int64(remaining.Seconds())`). Tes ini mengunci konversinya supaya sesi tidak
 * dianggap mati 43 menit setelah login (nilai detik dipakai sebagai millis) atau
 * hidup ~137 tahun (detik dikali 1000 dua kali).
 */
class SessionRulesTest {

    private val now = 1_700_000_000_000L // 2023-11-14T22:13:20Z

    @Test
    fun `expiresIn detik dikonversi ke epoch millis`() {
        val thirtyDaysInSeconds = 2_592_000L

        val expiresAt = SessionRules.expiresAtFromSeconds(thirtyDaysInSeconds, now)

        assertEquals(now + 2_592_000_000L, expiresAt)
        // Bukan 2.592.000 ms (43 menit) dan bukan 2.592.000.000.000 ms (~82 tahun).
        assertEquals(30L * 24 * 60 * 60 * 1000, expiresAt - now)
    }

    @Test
    fun `expiresIn nol, negatif, atau null berarti masa berlaku tidak diketahui`() {
        assertEquals(0L, SessionRules.expiresAtFromSeconds(null, now))
        assertEquals(0L, SessionRules.expiresAtFromSeconds(0L, now))
        assertEquals(0L, SessionRules.expiresAtFromSeconds(-60L, now))
    }

    @Test
    fun `token tanpa masa berlaku tetap dianggap hidup sampai backend menolak`() {
        assertTrue(SessionRules.isAlive("token", expiresAtMillis = 0L, nowMillis = now))
    }

    @Test
    fun `token tanpa isi selalu mati`() {
        assertFalse(SessionRules.isAlive("", expiresAtMillis = now + 60_000, nowMillis = now))
        assertFalse(SessionRules.isAlive("   ", expiresAtMillis = 0L, nowMillis = now))
    }

    @Test
    fun `token hidup sebelum expiresAt dan mati tepat saat expiresAt`() {
        val expiresAt = SessionRules.expiresAtFromSeconds(3600, now)

        assertTrue(SessionRules.isAlive("token", expiresAt, now))
        assertTrue(SessionRules.isAlive("token", expiresAt, expiresAt - 1))
        assertFalse(SessionRules.isAlive("token", expiresAt, expiresAt))
        assertFalse(SessionRules.isAlive("token", expiresAt, expiresAt + 1))
    }

    @Test
    fun `isExpired hanya untuk masa berlaku yang diketahui`() {
        assertFalse(SessionRules.isExpired(expiresAtMillis = 0L, nowMillis = now))
        assertTrue(SessionRules.isExpired(expiresAtMillis = now, nowMillis = now))
        assertFalse(SessionRules.isExpired(expiresAtMillis = now + 1, nowMillis = now))
    }

    @Test
    fun `401 pada endpoint guarded mengakhiri sesi`() {
        assertTrue(SessionRules.endsSessionOnUnauthorized(401, "/v1/me/entitlements"))
        assertTrue(SessionRules.endsSessionOnUnauthorized(401, "/v1/public/sources/anime"))
    }

    @Test
    fun `401 pada alur auth bukan sesi kedaluwarsa`() {
        assertFalse(SessionRules.endsSessionOnUnauthorized(401, "/v1/auth/google"))
        assertFalse(SessionRules.endsSessionOnUnauthorized(401, "/v1/auth/logout"))
        assertFalse(SessionRules.endsSessionOnUnauthorized(401, "/v1/auth/sessions"))
    }

    @Test
    fun `status selain 401 tidak mengakhiri sesi`() {
        assertFalse(SessionRules.endsSessionOnUnauthorized(200, "/v1/me/entitlements"))
        assertFalse(SessionRules.endsSessionOnUnauthorized(403, "/v1/me/entitlements"))
        assertFalse(SessionRules.endsSessionOnUnauthorized(500, "/v1/me/entitlements"))
    }
}
