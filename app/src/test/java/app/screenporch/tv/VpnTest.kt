package app.screenporch.tv

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import androidx.test.core.app.ApplicationProvider
import app.screenporch.tv.data.Vpn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val cm = ctx.getSystemService(ConnectivityManager::class.java)

    @Test fun onlyAVpnNetworkCounts() {
        val net = cm.activeNetwork!!
        val caps = ShadowNetworkCapabilities.newInstance()
        shadowOf(caps).addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        shadowOf(cm).setNetworkCapabilities(net, caps)
        assertFalse(Vpn(ctx).connected())
        shadowOf(caps).addTransportType(NetworkCapabilities.TRANSPORT_VPN)
        assertTrue(Vpn(ctx).connected())
    }

    private fun install(pkg: String) = shadowOf(ctx.packageManager).addResolveInfoForIntent(
        Intent(VpnService.SERVICE_INTERFACE),
        ResolveInfo().apply { serviceInfo = ServiceInfo().apply { packageName = pkg; name = "Vpn" } },
    )

    @Test fun nothingToShowWithoutAVpnApp() = assertEquals(emptySet<String>(), Vpn(ctx).apps(setOf("org.pbskids.video")))

    @Test fun findsEveryVpnAppThatCanBeOpened() {
        listOf("vpn.one", "vpn.two", "vpn.hidden").forEach(::install)
        assertEquals(setOf("vpn.one", "vpn.two"), Vpn(ctx).apps(setOf("vpn.one", "vpn.two", "org.pbskids.video")))
    }
}
