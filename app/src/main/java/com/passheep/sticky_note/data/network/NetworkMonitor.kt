package com.passheep.sticky_note.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 系统层面的联网状态，只用来做「断网瞬间切只读」的即时触发。
 *
 * 注意它不代表服务器能连上：平台地址可能是内网 IP 或 HTTP，
 * NET_CAPABILITY_VALIDATED（能上公网）跟「能连上你的服务器」是两件事。
 * 所以在线判定以「最近一次拉取是否成功」为主，这个监听只是让状态切得更快。
 */
@Singleton
class NetworkMonitor @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val connectivityManager =
        context.getSystemService(ConnectivityManager::class.java)

    private val mutableOnline = MutableStateFlow(currentlyOnline())
    val isOnline: StateFlow<Boolean> = mutableOnline.asStateFlow()

    init {
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        Log.d(TAG, "onAvailable network=$network")
                        mutableOnline.value = true
                    }

                    override fun onLost(network: Network) {
                        // 换网时 onLost 会先来一发，这里现查一次实际状态，别跟着它误报断网
                        val online = currentlyOnline()
                        Log.d(TAG, "onLost network=$network online=$online")
                        mutableOnline.value = online
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) {
                        mutableOnline.value = networkCapabilities.hasCapability(INTERNET)
                    }
                },
            )
        }.onFailure { error ->
            Log.w(TAG, "registerDefaultNetworkCallback failed", error)
        }
    }

    private fun currentlyOnline(): Boolean {
        val capabilities = connectivityManager
            .getNetworkCapabilities(connectivityManager.activeNetwork)
            ?: return false
        return capabilities.hasCapability(INTERNET)
    }

    private companion object {
        const val TAG = "StickyNoteNetwork"
        const val INTERNET = NetworkCapabilities.NET_CAPABILITY_INTERNET
    }
}
