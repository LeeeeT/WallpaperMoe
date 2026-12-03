package dev.leeeet.wallpapermoe.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.PowerManager

class AndroidDevice(context: Context) : Device {
    private val power = context.getSystemService(PowerManager::class.java)
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    override val interactive: Boolean get() = power.isInteractive

    override val unmetered: Boolean
        get() = connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true

    override fun keepAwake(): AutoCloseable {
        val wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WallpaperMoe:change")
        wakeLock.setReferenceCounted(false)
        wakeLock.acquire(WAKE_LIMIT_MS)
        return AutoCloseable(wakeLock::release)
    }

    private companion object {
        const val WAKE_LIMIT_MS = 3 * 60_000L
    }
}
