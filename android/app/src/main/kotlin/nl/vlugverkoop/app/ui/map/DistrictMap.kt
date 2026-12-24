package nl.vlugverkoop.app.ui.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import nl.vlugverkoop.app.R
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val SOURCE = "districts"
private const val CIRCLES = "district-circles"
private const val COUNTS = "district-counts"
private const val INDEX = "index"
private const val COUNT = "count"

/** A map with one circle per district, with the number of listings in it. */
@Composable
fun DistrictMap(pins: List<DistrictPin>, onSelect: (DistrictPin) -> Unit, modifier: Modifier = Modifier) {
    val mapView = rememberMapView()
    var source by remember { mutableStateOf<GeoJsonSource?>(null) }
    var failed by remember { mutableStateOf(false) }
    // The click listener is added once, but must see the newest list
    val currentPins by rememberUpdatedState(pins)
    val select by rememberUpdatedState(onSelect)

    LaunchedEffect(mapView) {
        mapView.addOnDidFailLoadingMapListener { failed = true }
        mapView.getMapAsync { map ->
            val start = currentPins.firstOrNull()
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(start?.latitude ?: 52.1, start?.longitude ?: 5.3))
                .zoom(if (start == null) 6.5 else 8.5)
                .build()
            map.setStyle(STYLE_URL) { style ->
                val districts = GeoJsonSource(SOURCE)
                style.addSource(districts)
                style.addLayer(
                    CircleLayer(CIRCLES, SOURCE).withProperties(
                        PropertyFactory.circleRadius(20f),
                        PropertyFactory.circleColor("#1B5E9C"),
                        PropertyFactory.circleStrokeWidth(2f),
                        PropertyFactory.circleStrokeColor("#FFFFFF")
                    )
                )
                style.addLayer(
                    SymbolLayer(COUNTS, SOURCE).withProperties(
                        PropertyFactory.textField(Expression.get(COUNT)),
                        // A font that the map style has
                        PropertyFactory.textFont(arrayOf("Noto Sans Regular")),
                        PropertyFactory.textColor("#FFFFFF"),
                        PropertyFactory.textAllowOverlap(true),
                        PropertyFactory.textIgnorePlacement(true)
                    )
                )
                source = districts
            }
            map.addOnMapClickListener { position ->
                val hit = map.queryRenderedFeatures(map.projection.toScreenLocation(position), CIRCLES).firstOrNull()
                val pin = hit?.getNumberProperty(INDEX)?.let { currentPins.getOrNull(it.toInt()) }
                if (pin != null) select(pin)
                pin != null
            }
        }
    }

    LaunchedEffect(source, pins) {
        val features = pins.mapIndexed { index, pin ->
            Feature.fromGeometry(Point.fromLngLat(pin.longitude, pin.latitude)).apply {
                addNumberProperty(INDEX, index)
                addStringProperty(COUNT, pin.listings.size.toString())
            }
        }
        source?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        if (failed) {
            Surface(Modifier.align(Alignment.Center).padding(32.dp), shape = MaterialTheme.shapes.medium) {
                Text(stringResource(R.string.map_failed), Modifier.padding(16.dp))
            }
        }
    }
}
