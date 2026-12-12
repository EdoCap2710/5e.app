package io.github.edocap2710.fiveeapp.core.data.image

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import io.github.edocap2710.fiveeapp.core.model.image.Connection
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/** The [Connection] of [capabilities] of the default network; `null` capabilities mean offline. */
internal fun connectionOf(capabilities: NetworkCapabilities?): Connection =
    connectionOf(
        connected = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true,
        unmetered = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true,
    )

/** "Wi-Fi only" means unmetered, as Android's own download settings do (Ethernet counts too). */
internal fun connectionOf(
    connected: Boolean,
    unmetered: Boolean,
): Connection =
    when {
        !connected -> Connection.Offline
        unmetered -> Connection.Unmetered
        else -> Connection.Metered
    }

/** The [Connection] of the default network, now and on every change. */
internal fun connectionFlow(context: Context): Flow<Connection> =
    callbackFlow {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        trySend(connectionOf(manager.getNetworkCapabilities(manager.activeNetwork)))
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) {
                    trySend(connectionOf(networkCapabilities))
                }

                override fun onLost(network: Network) {
                    trySend(Connection.Offline)
                }
            }
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.conflate().distinctUntilChanged()
