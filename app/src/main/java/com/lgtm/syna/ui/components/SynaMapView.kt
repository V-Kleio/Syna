package com.lgtm.syna.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lgtm.core.model.GeoFix
import com.lgtm.syna.ui.theme.SynaBg
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import kotlinx.coroutines.delay

/**
 * A MapLibre base map with an OpenStreetMap raster style.
 *
 * MapLibre writes every tile it renders into its on-disk ambient cache, so
 * anywhere the user has already looked at stays available when the device goes
 * offline — "online first, cached after". Attribution stays on per OSM's tile
 * usage policy; the app identifies itself with the standard MapLibre UA.
 */
@Composable
fun SynaMapView(
    myLocation: GeoFix?,
    modifier: Modifier = Modifier,
    onMapReady: (MapLibreMap) -> Unit = {},
    onCameraChanged: () -> Unit = {},
    onTapEmpty: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        MapView(context).apply {
            // MapLibre's GL surface is white until the first frame. Matching the app
            // canvas here avoids a light flash between the Compose tab and the map.
            setBackgroundColor(SynaBg.toArgb())
        }
    }

    var styleReady by remember(mapView) { mutableStateOf(false) }

    // A missing tile server must not leave a permanent dark lid over the map.
    LaunchedEffect(styleReady) {
        if (!styleReady) {
            delay(2_000)
            styleReady = true
        }
    }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var centredOnce by remember { mutableStateOf(false) }

    Box(modifier) {
        AndroidView(
            factory = {
                mapView.apply {
                    onCreate(null)
                    getMapAsync { libremap ->
                        libremap.setStyle(Style.Builder().fromJson(OSM_STYLE_JSON)) {
                            styleReady = true
                        }
                        libremap.uiSettings.setCompassEnabled(false)
                        libremap.uiSettings.setAttributionEnabled(true)
                        libremap.uiSettings.setLogoEnabled(false)
                        libremap.setCameraPosition(
                            CameraPosition.Builder()
                                .target(myLocation.toLatLngOrNull() ?: DEFAULT_TARGET)
                                .zoom(DEFAULT_ZOOM)
                                .build(),
                        )
                        libremap.addOnCameraMoveListener { onCameraChanged() }
                        libremap.addOnCameraIdleListener { onCameraChanged() }
                        libremap.addOnMapClickListener {
                            onTapEmpty()
                            false
                        }
                        map = libremap
                        onMapReady(libremap)
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // The dark lid covers MapLibre's blank GL surface while the style and the
        // first tiles load, then fades away. Without it the map briefly looks like
        // a light gray page between the dark Compose screens.
        AnimatedVisibility(
            visible = !styleReady,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(180)),
        ) {
            Box(Modifier.fillMaxSize().background(SynaBg))
        }
    }

    // Centre on the real fix the first time one arrives; afterwards the user owns the camera.
    LaunchedEffect(myLocation, map) {
        val current = map ?: return@LaunchedEffect
        val target = myLocation.toLatLngOrNull()
        if (target != null && !centredOnce) {
            centredOnce = true
            current.animateCamera(CameraUpdateFactory.newLatLngZoom(target, DEFAULT_ZOOM), 600)
        }
    }
}

private fun GeoFix?.toLatLngOrNull(): LatLng? = this?.let { LatLng(it.lat, it.lon) }

private val DEFAULT_TARGET = LatLng(-6.2088, 106.8456) // Jakarta, until the first fix
private const val DEFAULT_ZOOM = 15.0

private const val OSM_STYLE_JSON = """
{
  "version": 8,
  "name": "Syna OSM",
  "sources": {
    "osm": {
      "type": "raster",
      "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
      "tileSize": 256,
      "minzoom": 0,
      "maxzoom": 19,
      "attribution": "© OpenStreetMap contributors"
    }
  },
  "layers": [
    { "id": "bg", "type": "background", "paint": { "background-color": "#0f131c" } },
    {
      "id": "osm",
      "type": "raster",
      "source": "osm",
      "paint": {
        "raster-saturation": -0.85,
        "raster-brightness-max": 0.55,
        "raster-contrast": 0.1
      }
    }
  ]
}
"""
