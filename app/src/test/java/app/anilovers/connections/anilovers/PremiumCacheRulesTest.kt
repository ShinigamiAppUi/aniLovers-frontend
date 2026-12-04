package app.anilovers.connections.anilovers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cache premium hanya boleh menutup gangguan jaringan, bukan membuat premium abadi:
 * hasil sukses terakhir dipakai sampai [PremiumCacheRules.TTL_MILLIS], lewat itu
 * gate kembali tampil sampai backend membalas.
 */
class PremiumCacheRulesTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `cache premium berlaku sampai tujuh hari`() {
        val until = PremiumCacheRules.validUntil(now)

        assertEquals(7L * 24 * 60 * 60 * 1000, until - now)
        assertTrue(PremiumCacheRules.isUsable(true, until, now))
    }

    @Test
    fun `cache yang belum lewat batas masih dipakai`() {
        val until = PremiumCacheRules.validUntil(now)

        assertTrue(PremiumCacheRules.isUsable(true, until, until - 1))
    }

    @Test
    fun `cache kedaluwarsa tidak dipakai`() {
        val until = PremiumCacheRules.validUntil(now)

        assertFalse(PremiumCacheRules.isUsable(true, until, until))
        assertFalse(PremiumCacheRules.isUsable(true, until, until + 1))
    }

    @Test
    fun `cache non-premium atau kosong tidak pernah membuat bypass`() {
        assertFalse(PremiumCacheRules.isUsable(false, PremiumCacheRules.validUntil(now), now))
        assertFalse(PremiumCacheRules.isUsable(true, 0L, now))
        assertFalse(PremiumCacheRules.isUsable(false, 0L, now))
    }

    @Test
    fun `cache akun lain diabaikan meski masih berlaku`() {
        val until = PremiumCacheRules.validUntil(now)

        assertFalse(
            PremiumCacheRules.isUsable(true, until, now, "alice", "bob")
        )
        assertFalse(
            PremiumCacheRules.isUsable(true, until, now, "", "bob")
        )
        assertFalse(
            PremiumCacheRules.isUsable(true, until, now, "alice", "")
        )
    }

    @Test
    fun `cache akun yang sama masih dipakai`() {
        val until = PremiumCacheRules.validUntil(now)

        assertTrue(
            PremiumCacheRules.isUsable(true, until, now, "alice", "alice")
        )
    }

    @Test
    fun `ttl nol atau negatif tidak menghasilkan cache yang hidup`() {
        assertEquals(now, PremiumCacheRules.validUntil(now, ttlMillis = 0L))
        assertEquals(now, PremiumCacheRules.validUntil(now, ttlMillis = -1000L))
        assertFalse(
            PremiumCacheRules.isUsable(true, PremiumCacheRules.validUntil(now, 0L), now)
        )
    }
}
