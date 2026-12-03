package app.anilovers.connections.anilovers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Perilaku state sesi: masa berlaku token dan pembersihan sesi saat 401, termasuk
 * pemberitahuan "perlu login lagi" yang hanya sekali.
 */
class AniloversSessionStateTest {

    private class FakeStore : AniloversSessionStore {
        override var token: String = ""
        override var username: String = ""
        override var expiresAt: Long = 0L
        override var expiredNoticePending: Boolean = false
    }

    private val now = 1_700_000_000_000L
    private val store = FakeStore()
    private val state = AniloversSessionState(store) { now }

    @Test
    fun `save menyimpan token username dan masa berlaku dalam millis`() {
        state.save("tok", "budi", expiresInSeconds = 3600)

        assertEquals("tok", state.token())
        assertEquals("budi", state.username())
        assertEquals(now + 3_600_000L, state.expiresAt())
        assertTrue(state.isActive())
    }

    @Test
    fun `save tanpa expiresIn membuat masa berlaku tidak diketahui dan sesi hidup`() {
        state.save("tok", "budi", expiresInSeconds = null)

        assertEquals(0L, state.expiresAt())
        assertTrue(state.isActive())
    }

    @Test
    fun `sesi mati tepat setelah masa berlaku lewat`() {
        state.save("tok", "budi", expiresInSeconds = 60)
        val atExpiry = AniloversSessionState(store) { now + 60_000L }

        assertTrue(AniloversSessionState(store) { now + 59_999L }.isActive())
        assertFalse(atExpiry.isActive())
    }

    @Test
    fun `endExpired membersihkan sesi dan memasang pemberitahuan sekali`() {
        state.save("tok", "budi", expiresInSeconds = 60)

        state.endExpired()

        assertEquals("", state.token())
        assertEquals("", state.username())
        assertEquals(0L, state.expiresAt())
        assertFalse(state.isActive())
        assertTrue(state.hasPendingExpiredNotice())
        assertTrue(state.consumeExpiredNotice())
        assertFalse(state.hasPendingExpiredNotice())
        // Endpoint guarded lain juga membalas 401: pemberitahuan tidak diulang.
        state.endExpired()
        assertTrue(state.consumeExpiredNotice())
        assertFalse(state.consumeExpiredNotice())
    }

    @Test
    fun `endExpired pada sesi tanpa token tetap tidak memunculkan pemberitahuan berlebih`() {
        assertFalse(state.hasToken())

        state.endExpired()
        assertTrue(state.consumeExpiredNotice())
        assertFalse(state.consumeExpiredNotice())
    }

    @Test
    fun `save baru membatalkan pemberitahuan yang belum tampil`() {
        state.save("tok", "budi", expiresInSeconds = 60)
        state.endExpired()
        assertTrue(state.hasPendingExpiredNotice())

        state.save("tok2", "budi", expiresInSeconds = 60)

        assertFalse(state.hasPendingExpiredNotice())
        assertTrue(state.isActive())
    }

    @Test
    fun `logoutLocally membersihkan sesi tanpa pemberitahuan`() {
        state.save("tok", "budi", expiresInSeconds = 60)

        state.logoutLocally()

        assertEquals("", state.token())
        assertEquals("", state.username())
        assertEquals(0L, state.expiresAt())
        assertFalse(state.hasPendingExpiredNotice())
    }

    @Test
    fun `logoutLocally menghapus pemberitahuan sesi berakhir yang tertunda`() {
        state.save("tok", "budi", expiresInSeconds = 60)
        state.endExpired()

        state.logoutLocally()

        assertFalse(state.hasPendingExpiredNotice())
    }
}
