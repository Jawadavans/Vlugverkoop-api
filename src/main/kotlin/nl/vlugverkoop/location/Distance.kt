package nl.vlugverkoop.location

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_KM = 6371.0

/** The distance over the earth between two points, with the haversine formula. */
fun distanceKm(fromLatitude: Double, fromLongitude: Double, toLatitude: Double, toLongitude: Double): Double {
    val latitude = Math.toRadians(toLatitude - fromLatitude)
    val longitude = Math.toRadians(toLongitude - fromLongitude)
    val a = sin(latitude / 2).pow(2) +
        cos(Math.toRadians(fromLatitude)) * cos(Math.toRadians(toLatitude)) * sin(longitude / 2).pow(2)
    return 2 * EARTH_RADIUS_KM * asin(sqrt(a))
}
