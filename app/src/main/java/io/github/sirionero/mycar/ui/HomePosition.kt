package io.github.sirionero.mycar.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Where the phone is, for the Home's map alone: the blue dot, and how far a place is. Android's own
 * LocationManager, no Google service.
 *
 * Read only while the Home is on screen and only if myCar already may (the car's map needs the same
 * permission); the Home asks for the permission only at a tap on its "where am I" button. The
 * position stays on the phone: it is never sent with a search, and never written in the log.
 */
internal object HomePosition {

    private val PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    /** What the "where am I" button asks Android for. */
    val permissions: Array<String> get() = PERMISSIONS

    /** Whether myCar may know where the phone is, precisely or roughly. */
    fun allowed(context: Context): Boolean =
        PERMISSIONS.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    /** The providers that answer on this phone, the most useful first. */
    private fun providers(manager: LocationManager): List<String> =
        listOf(LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { name -> runCatching { manager.isProviderEnabled(name) }.getOrDefault(false) }

    /** The newest position Android already has, without asking for a new one; null with none or no permission. */
    @SuppressLint("MissingPermission")
    fun last(context: Context): Location? {
        if (!allowed(context)) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        return (providers(manager) + LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.elapsedRealtimeNanos }
    }

    /**
     * The phone's position as it changes, for as long as it is collected: every few seconds, and
     * nothing when myCar may not know it.
     */
    @SuppressLint("MissingPermission")
    fun updates(context: Context): Flow<Location> = callbackFlow {
        val manager = context.getSystemService(LocationManager::class.java)
        if (manager == null || !allowed(context)) {
            close()
            return@callbackFlow
        }
        val listener = LocationListener { location -> trySend(location) }
        for (provider in providers(manager)) {
            runCatching { manager.requestLocationUpdates(provider, EVERY_MS, MIN_METERS, listener, Looper.getMainLooper()) }
        }
        awaitClose { runCatching { manager.removeUpdates(listener) } }
    }

    /** A dot on a map to pick a place from, not a route being driven: no need for more. */
    private const val EVERY_MS = 5_000L
    private const val MIN_METERS = 5f
}
