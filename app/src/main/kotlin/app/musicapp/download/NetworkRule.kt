package app.musicapp.download

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import app.musicapp.library.Settings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** The phone has no internet, or only mobile data while downloads are set to Wi-Fi only. */
class NetworkNotAllowedException : IOException("The network is missing or not allowed")

/**
 * Stops requests over mobile data when the user allows only Wi-Fi.
 *
 * WorkManager also stops the work, but a few seconds later. In that time the phone has already
 * switched to mobile data. Add this as a network interceptor, so that repeated requests and
 * redirects are checked too.
 */
class NetworkRule(
    private val connectivity: ConnectivityManager,
    private val settings: Settings,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (!isAllowedNow()) {
            throw NetworkNotAllowedException()
        }

        return chain.proceed(chain.request())
    }

    fun isAllowedNow(): Boolean {
        val network = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        return isAllowed(network, settings.wifiOnly.value)
    }

    fun watchAllowed(): Flow<Boolean> =
        combine(watchNetwork(), settings.wifiOnly, ::isAllowed).distinctUntilChanged()

    private fun isAllowed(network: NetworkCapabilities?, wifiOnly: Boolean): Boolean {
        if (network == null || !network.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return false
        }

        return !wifiOnly || network.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun watchNetwork(): Flow<NetworkCapabilities?> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(capabilities)
            }

            override fun onLost(network: Network) {
                trySend(null)
            }
        }

        trySend(connectivity.getNetworkCapabilities(connectivity.activeNetwork))
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }
}
