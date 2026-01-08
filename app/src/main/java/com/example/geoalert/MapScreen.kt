package com.example.geoalert

import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.events.MapEventsReceiver

@Composable
fun MapScreen(
    selectedPoint: GeoPoint?,
    radius: Float,
    liveLocation: GeoPoint?,
    onMapTap: (GeoPoint) -> Unit
) {
    AndroidView(
        factory = { context ->

            Configuration.getInstance().userAgentValue = context.packageName

            val mapView = MapView(context).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(17.0)
                controller.setCenter(
                    selectedPoint ?: GeoPoint(28.6139, 77.2090)
                )

                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            // 🟢 Tap listener
            val receiver = object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(point: GeoPoint): Boolean {
                    onMapTap(point)
                    return true
                }

                override fun longPressHelper(point: GeoPoint): Boolean = false
            }

            mapView.overlays.add(MapEventsOverlay(receiver))
            mapView
        },

        update = { mapView ->

            // 🔴 REMOVE ONLY OLD MARKERS (safe way)
            mapView.overlays.removeAll { overlay ->
                overlay is Marker || overlay is Polygon
            }

            // 🔴 Geofence marker + circle
            selectedPoint?.let { point ->
                val marker = Marker(mapView).apply {
                    position = point
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    title = "Geofence Center"
                }
                mapView.overlays.add(marker)

                val circle = Polygon().apply {
                    points = Polygon.pointsAsCircle(point, radius.toDouble())
                    fillColor = 0x331296F3
                    strokeColor = 0xFF2196F3.toInt()
                    strokeWidth = 3f
                }
                mapView.overlays.add(circle)
            }

            // 🔵 LIVE LOCATION DOT
            liveLocation?.let { loc ->
                val liveMarker = Marker(mapView).apply {
                    position = loc
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = mapView.context.getDrawable(R.drawable.ic_live_dot)
                    title = "Live Location"
                }
                mapView.overlays.add(liveMarker)
            }

            mapView.invalidate()
        }
    )
}
