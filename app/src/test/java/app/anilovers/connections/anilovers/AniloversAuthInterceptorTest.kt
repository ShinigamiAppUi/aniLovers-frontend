package app.anilovers.connections.anilovers

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Jalur 401 pada interceptor [AniloversBackendClient.authInterceptor].
 *
 * 401 dari endpoint guarded harus mengakhiri sesi lokal, sedangkan 401 dari
 * `/v1/auth/...` bukan sesi kedaluwarsa melainkan kegagalan login/logout itu sendiri,
 * jadi tidak boleh menghapus token.
 */
class AniloversAuthInterceptorTest {

    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient
    private var token = "session-abc"
    private var unauthorizedCount = 0

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        token = "session-abc"
        unauthorizedCount = 0
        client = OkHttpClient.Builder()
            .addInterceptor(
                AniloversBackendClient.authInterceptor(
                    tokenProvider = { token },
                    onUnauthorized = { unauthorizedCount++ }
                )
            )
            .build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun call(path: String, statusCode: Int) {
        server.enqueue(MockResponse().setResponseCode(statusCode).setBody("{}"))
        client.newCall(Request.Builder().url(server.url(path)).build()).execute().use { response ->
            assertEquals(statusCode, response.code)
        }
    }

    @Test
    fun `401 endpoint guarded mengakhiri sesi`() {
        call("v1/me/entitlements", 401)

        assertEquals(1, unauthorizedCount)
    }

    @Test
    fun `401 login google tidak mengakhiri sesi`() {
        call("v1/auth/google", 401)

        assertEquals(0, unauthorizedCount)
    }

    @Test
    fun `401 logout tidak mengakhiri sesi`() {
        call("v1/auth/logout", 401)

        assertEquals(0, unauthorizedCount)
    }

    @Test
    fun `401 endpoint auth bersarang juga dikecualikan`() {
        call("v1/auth/sessions", 401)

        assertEquals(0, unauthorizedCount)
    }

    @Test
    fun `respons sukses dan 403 pada endpoint guarded tidak mengakhiri sesi`() {
        call("v1/me/entitlements", 200)
        call("v1/me/entitlements", 403)

        assertEquals(0, unauthorizedCount)
    }

    @Test
    fun `token dikirim sebagai Bearer pada endpoint guarded`() {
        call("v1/me/entitlements", 200)

        assertEquals("Bearer session-abc", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `tanpa token tidak ada header Authorization`() {
        token = ""
        call("v1/public/sources/anime", 200)

        assertNull(server.takeRequest().getHeader("Authorization"))
    }
}
