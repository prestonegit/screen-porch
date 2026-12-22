package app.screenporch.tv.data

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService

/** The TV's VPN, as Android reports it. Only a VPN's own app can switch it, so Screen Porch shows it and opens that app. */
class Vpn(private val ctx: Context) {
    /** The installed VPN apps that can be opened from the TV. With none, nothing about VPNs is shown. */
    fun apps(launchable: Set<String>): Set<String> =
        ctx.packageManager.queryIntentServices(Intent(VpnService.SERVICE_INTERFACE), 0)
            .map { it.serviceInfo.packageName }.filter { it in launchable }.toSet()

    /**
     * A VPN is connected. Looks through every network rather than asking for the active one: a VPN set to
     * cover only some apps may leave Screen Porch out, and is still on.
     */
    @Suppress("DEPRECATION")
    fun connected(): Boolean = runCatching {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
    }.onFailure { Diag.fail("vpn.state", it) }.getOrDefault(false)
}
