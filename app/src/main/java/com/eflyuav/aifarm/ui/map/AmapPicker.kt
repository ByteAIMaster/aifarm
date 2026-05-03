package com.eflyuav.aifarm.ui.map

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.MapView
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.LatLng as AmapLatLng
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.PolygonOptions
import com.amap.api.maps.model.PolylineOptions
import com.eflyuav.aifarm.model.LatLng

@Composable
fun AmapPicker(
    points: List<LatLng>,
    modifier: Modifier = Modifier,
    track: List<LatLng> = emptyList(),
    selectable: Boolean = false,
    onPointAdded: (LatLng) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mapView = remember {
        MapView(context).apply {
            onCreate(Bundle())
            map.uiSettings.isZoomControlsEnabled = true
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { mapView },
        update = { view ->
            val amap = view.map
            amap.clear()
            amap.setOnMapClickListener { latLng ->
                if (selectable) {
                    onPointAdded(LatLng(latLng.latitude, latLng.longitude))
                }
            }

            if (points.isNotEmpty()) {
                val amapPoints = points.map { AmapLatLng(it.latitude, it.longitude) }
                amapPoints.forEachIndexed { index, point ->
                    amap.addMarker(
                        MarkerOptions()
                            .position(point)
                            .title("${index + 1}")
                            .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
                    )
                }
                if (points.size >= 3) {
                    amap.addPolygon(
                        PolygonOptions()
                            .addAll(amapPoints)
                            .strokeColor(0xFF1E88E5.toInt())
                            .fillColor(0x331E88E5)
                            .strokeWidth(4f)
                    )
                } else if (points.size == 2) {
                    amap.addPolyline(
                        PolylineOptions()
                            .addAll(amapPoints)
                            .color(0xFF1E88E5.toInt())
                            .width(5f)
                    )
                }
                amap.moveCamera(CameraUpdateFactory.newLatLngZoom(amapPoints.first(), 18f))
            }

            if (track.isNotEmpty()) {
                val trackPoints = track.map { AmapLatLng(it.latitude, it.longitude) }
                amap.addPolyline(
                    PolylineOptions()
                        .addAll(trackPoints)
                        .color(0xFFE53935.toInt())
                        .width(6f)
                )
                amap.addMarker(
                    MarkerOptions()
                        .position(trackPoints.last())
                        .title("当前位置")
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                )
                if (points.isEmpty()) {
                    amap.moveCamera(CameraUpdateFactory.newLatLngZoom(trackPoints.last(), 18f))
                }
            }
        }
    )
}
