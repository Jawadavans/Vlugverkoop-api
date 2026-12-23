package nl.vlugverkoop.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.LocationRequest
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** A place on earth. */
data class GeoPoint(val latitude: Double, val longitude: Double)

private const val TIMEOUT_MILLIS = 10_000L

/**
 * Where the phone is now, asked once. Uses Android itself, so no Google Play services.
 *
 * @return null when there is no permission, location is switched off or nothing is found in
 *   time. The user then picks a district instead.
 */
// The permission is checked right here, which lint does not see through the list of providers
@SuppressLint("MissingPermission")
suspend fun currentLocation(context: Context): GeoPoint? {
    fun allowed(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    // Android lets the user give an approximate place only; that is enough here
    val precise = allowed(Manifest.permission.ACCESS_FINE_LOCATION)
    if (!precise && !allowed(Manifest.permission.ACCESS_COARSE_LOCATION)) return null

    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    val wanted = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        if (precise) add(LocationManager.GPS_PROVIDER)
    }
    val provider = wanted.firstOrNull { it in manager.allProviders && manager.isProviderEnabled(it) }
        ?: return null

    return withTimeoutOrNull(TIMEOUT_MILLIS) {
        suspendCancellableCoroutine { waiting ->
            val cancel = CancellationSignal()
            waiting.invokeOnCancellation { cancel.cancel() }
            val executor = ContextCompat.getMainExecutor(context)
            val found = { location: Location? ->
                waiting.resume(location?.let { GeoPoint(it.latitude, it.longitude) })
            }
            try {
                if (precise && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    // Without asking for high accuracy Android leaves the GPS off
                    val request = LocationRequest.Builder(0)
                        .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY)
                        .build()
                    manager.getCurrentLocation(provider, request, cancel, executor) { found(it) }
                } else {
                    LocationManagerCompat.getCurrentLocation(manager, provider, cancel, executor) { found(it) }
                }
            } catch (e: SecurityException) {
                // The permission was taken away in the meantime
                waiting.resume(null)
            }
        }
    }
}
