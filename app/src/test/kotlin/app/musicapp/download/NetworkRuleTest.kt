package app.musicapp.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import app.musicapp.library.Settings
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class NetworkRuleTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val settings = Settings(context.getSharedPreferences("settings", Context.MODE_PRIVATE))
    private val rule = NetworkRule(connectivity, settings)
    private val server = MockWebServer()

    @BeforeTest
    fun start() = server.start()

    @AfterTest
    fun stop() = server.close()

    @Test
    fun `only Wi-Fi is allowed at first`() {
        useNetwork(isMetered = true)
        assertFalse(rule.isAllowedNow())

        useNetwork(isMetered = false)
        assertTrue(rule.isAllowedNow())
    }

    @Test
    fun `the user can allow mobile data`() {
        useNetwork(isMetered = true)
        settings.setWifiOnly(false)

        assertTrue(rule.isAllowedNow())
    }

    @Test
    fun `nothing is asked over mobile data`() {
        val http = OkHttpClient.Builder().addNetworkInterceptor(rule).build()
        val request = Request.Builder().url(server.url("/")).build()

        useNetwork(isMetered = true)
        assertFailsWith<NetworkNotAllowedException> { http.newCall(request).execute() }
        assertEquals(0, server.requestCount)

        useNetwork(isMetered = false)
        server.enqueue(MockResponse(body = "ok"))
        assertEquals("ok", http.newCall(request).execute().use { it.body.string() })
    }

    private fun useNetwork(isMetered: Boolean) {
        val capabilities = ShadowNetworkCapabilities.newInstance()
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)

        if (!isMetered) {
            shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }

        shadowOf(connectivity).setNetworkCapabilities(connectivity.activeNetwork, capabilities)
    }
}
