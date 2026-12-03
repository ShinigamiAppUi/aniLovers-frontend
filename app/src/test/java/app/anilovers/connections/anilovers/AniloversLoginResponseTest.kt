package app.anilovers.connections.anilovers

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kontrak respons login backend: envelope `{success, data}` dan `expiresIn` dalam
 * detik. Nilai mentah harus sampai ke klien tanpa dikonversi diam-diam; konversi ke
 * epoch millis hanya terjadi sekali di [SessionRules.expiresAtFromSeconds].
 */
class AniloversLoginResponseTest {

    private val gson = Gson()
    private val type = object : TypeToken<ApiResponse<AniloversLoginResponse>>() {}.type

    @Test
    fun `expiresIn dari backend dibaca sebagai detik`() {
        val json = """
            {
              "success": true,
              "data": {
                "sessionToken": "tok-123",
                "userId": "6f1c1c1e-0000-4000-8000-000000000000",
                "username": "budi",
                "displayName": "Budi",
                "expiresIn": 2592000
              }
            }
        """.trimIndent()

        val response: ApiResponse<AniloversLoginResponse> = gson.fromJson(json, type)

        assertTrue(response.success)
        assertEquals("tok-123", response.data.resolvedToken)
        assertEquals("budi", response.data.username)
        assertEquals(2_592_000L, response.data.expiresIn)

        val now = 1_700_000_000_000L
        val expiresAt = SessionRules.expiresAtFromSeconds(response.data.expiresIn, now)
        assertEquals(now + 2_592_000_000L, expiresAt) // 30 hari, bukan 2.592.000 ms
    }

    @Test
    fun `expiresIn yang tidak dikirim berarti masa berlaku tidak diketahui`() {
        val json = """
            {"success": true, "data": {"sessionToken": "tok-123"}}
        """.trimIndent()

        val response: ApiResponse<AniloversLoginResponse> = gson.fromJson(json, type)

        assertNull(response.data.expiresIn)
        assertEquals(0L, SessionRules.expiresAtFromSeconds(response.data.expiresIn, 1_700_000_000_000L))
    }

    @Test
    fun `token lama field token tetap dipakai bila sessionToken kosong`() {
        val json = """{"success": true, "data": {"token": "legacy", "expiresIn": 60}}"""

        val response: ApiResponse<AniloversLoginResponse> = gson.fromJson(json, type)

        assertEquals("legacy", response.data.resolvedToken)
        assertEquals(60L, response.data.expiresIn)
    }
}
