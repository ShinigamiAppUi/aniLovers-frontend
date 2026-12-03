package app.anilovers.connections.anilovers

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Urutan token saat logout: header `Authorization` harus masih terisi ketika
 * `POST /v1/auth/logout` dikirim, dan token lokal baru dibersihkan setelahnya.
 *
 * Bila urutannya terbalik, interceptor tidak mengirim header, backend membalas 401,
 * dan sesi di server tetap hidup sampai kedaluwarsa walau pengguna sudah logout.
 */
class AniloversLogoutTest {

    private lateinit var server: MockWebServer
    private lateinit var api: AniloversBackendApi
    private var token = "session-1"
    private var unauthorizedCount = 0
    private val events = mutableListOf<String>()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        token = "session-1"
        unauthorizedCount = 0
        events.clear()
        val client = OkHttpClient.Builder()
            .addInterceptor(
                AniloversBackendClient.authInterceptor(
                    tokenProvider = { token },
                    onUnauthorized = { unauthorizedCount++ }
                )
            )
            .build()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AniloversBackendApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun logout(hasSession: Boolean = true) = runBlocking {
        AniloversLogout.run(
            hasSession = hasSession,
            logoutRemote = {
                api.logout()
                events += "remote"
            },
            clearLocal = {
                token = ""
                events += "clear"
            }
        )
    }

    @Test
    fun `token terkirim ke backend sebelum token lokal dihapus`() {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"success":true,"data":{"loggedOut":true}}""")
        )

        logout()

        val request = server.takeRequest()
        assertEquals("/v1/auth/logout", request.path)
        assertEquals("Bearer session-1", request.getHeader("Authorization"))
        assertEquals(listOf("remote", "clear"), events)
        assertEquals("", token)
        // 401 bukan penyebabnya; pembersihan murni karena logout.
        assertEquals(0, unauthorizedCount)
    }

    @Test
    fun `401 dari logout tidak dianggap sesi kedaluwarsa tapi tetap menghapus token lokal`() {
        server.enqueue(MockResponse().setResponseCode(401).setBody("{}"))

        logout()

        assertEquals("Bearer session-1", server.takeRequest().getHeader("Authorization"))
        assertEquals(0, unauthorizedCount)
        assertEquals(listOf("clear"), events)
        assertEquals("", token)
    }

    @Test
    fun `kegagalan server tetap membersihkan sesi lokal`() {
        server.enqueue(MockResponse().setResponseCode(500).setBody("boom"))

        logout()

        assertEquals(listOf("clear"), events)
        assertEquals("", token)
    }

    @Test
    fun `tanpa sesi backend tidak dipanggil dan state lokal tetap bersih`() {
        logout(hasSession = false)

        assertEquals(0, server.requestCount)
        assertEquals(listOf("clear"), events)
        assertEquals("", token)
    }

    @Test
    fun `tanpa token request logout tetap dikirim tanpa header Authorization`() {
        token = ""
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"success":true,"data":{"loggedOut":true}}""")
        )

        logout()

        // Request benar-benar sampai ke server; yang diuji adalah header-nya.
        val request = server.takeRequest()
        assertEquals("/v1/auth/logout", request.path)
        assertNull(request.getHeader("Authorization"))
        assertEquals(listOf("remote", "clear"), events)
        assertEquals("", token)
    }
}
