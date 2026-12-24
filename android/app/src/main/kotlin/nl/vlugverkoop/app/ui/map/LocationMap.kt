package nl.vlugverkoop.app.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point

private const val SOURCE = "position"

/** A map with one dot that moves along: where the other person in the chat is now. */
@Composable
fun LocationMap(latitude: Double, longitude: Double, modifier: Modifier = Modifier) {
    val mapView = rememberMapView()
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var source by remember { mutableStateOf<GeoJsonSource?>(null) }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { ready ->
            ready.cameraPosition = CameraPosition.Builder().target(LatLng(latitude, longitude)).zoom(14.0).build()
            ready.setStyle(STYLE_URL) { style ->
                val position = GeoJsonSource(SOURCE)
                style.addSource(position)
                style.addLayer(
                    CircleLayer(SOURCE, SOURCE).withProperties(
                        PropertyFactory.circleRadius(9f),
                        PropertyFactory.circleColor("#C2410C"),
                        PropertyFactory.circleStrokeWidth(3f),
                        PropertyFactory.circleStrokeColor("#FFFFFF")
                    )
                )
                source = position
                map = ready
            }
        }
    }

    LaunchedEffect(source, latitude, longitude) {
        source?.setGeoJson(Point.fromLngLat(longitude, latitude))
        map?.animateCamera(CameraUpdateFactory.newLatLng(LatLng(latitude, longitude)))
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}
