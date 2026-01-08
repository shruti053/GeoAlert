package com.example.geoalert

import android.Manifest
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.example.geoalert.ui.theme.GeoAlertTheme
import com.google.android.gms.location.*
import org.osmdroid.util.GeoPoint

class MainActivity : ComponentActivity() {

    // ===== Location =====
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var liveLocation by mutableStateOf<GeoPoint?>(null)

    // ===== Geofence =====
    private lateinit var geofencingClient: GeofencingClient
    private var selectedPoint by mutableStateOf<GeoPoint?>(null)
    private var radius by mutableStateOf(200f)

    // ===== UI =====
    private var fenceStatus by mutableStateOf("Tap on map to select location")
    private var liveStatus by mutableStateOf("UNKNOWN")

    private val LOCATION_PERMISSION_REQUEST_CODE = 1001

    // ===== Prefs =====
    private val prefs by lazy {
        getSharedPreferences("geo_prefs", MODE_PRIVATE)
    }

    // ===== Receiver =====
    private val fenceStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            fenceStatus = intent?.getStringExtra("status") ?: fenceStatus
            liveStatus = prefs.getString("live_status", "UNKNOWN") ?: "UNKNOWN"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        geofencingClient = LocationServices.getGeofencingClient(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        LocalBroadcastManager.getInstance(this).registerReceiver(
            fenceStatusReceiver,
            IntentFilter("GEOFENCE_STATUS")
        )

        checkLocationPermission()
        startLiveLocationUpdates()

        setContent {
            GeoAlertTheme {
                Scaffold { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {

                        // 🗺 MAP
                        Box(modifier = Modifier.weight(1f)) {
                            MapScreen(
                                selectedPoint = selectedPoint,
                                radius = radius,
                                liveLocation = liveLocation,
                                onMapTap = { point ->
                                    selectedPoint = point
                                    fenceStatus =
                                        "Location selected: ${point.latitude}, ${point.longitude}"
                                }
                            )
                        }

                        // 📍 UI
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {

                            Text("📍 GeoFence Status", style = MaterialTheme.typography.titleMedium)

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = when (liveStatus) {
                                    "INSIDE" -> "🟢 Patient is INSIDE Safe Zone"
                                    "OUTSIDE" -> "🔴 Patient is OUTSIDE Safe Zone"
                                    else -> "⚪ Status unknown"
                                }
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(fenceStatus)

                            Spacer(modifier = Modifier.height(12.dp))

                            Text("Radius: ${radius.toInt()} meters")
                            Slider(
                                value = radius,
                                onValueChange = { radius = it },
                                valueRange = 100f..1000f
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (selectedPoint == null) {
                                        fenceStatus = "❌ Tap on map first"
                                        return@Button
                                    }

                                    addGeofence(
                                        selectedPoint!!.latitude,
                                        selectedPoint!!.longitude,
                                        radius
                                    )

                                    fenceStatus = "✅ Geofence activated"
                                }
                            ) {
                                Text("Save / Activate Geofence")
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    geofencingClient.removeGeofences(listOf("USER_GEOFENCE"))
                                    fenceStatus = "🗑 Geofence cleared"
                                }
                            ) {
                                Text("Clear Geofence")
                            }
                        }
                    }
                }
            }
        }
    }

    // ===== Live Location =====
    private fun startLiveLocationUpdates() {
        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            3000
        ).build()

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        fusedLocationClient.requestLocationUpdates(
            request,
            object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    liveLocation = GeoPoint(loc.latitude, loc.longitude)
                }
            },
            Looper.getMainLooper()
        )
    }

    // ===== Permissions =====
    private fun checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                LOCATION_PERMISSION_REQUEST_CODE
            )
        }
    }

    // ===== Geofence =====
    private fun addGeofence(lat: Double, lng: Double, radius: Float) {
        val geofence = Geofence.Builder()
            .setRequestId("USER_GEOFENCE")
            .setCircularRegion(lat, lng, radius)
            .setTransitionTypes(
                Geofence.GEOFENCE_TRANSITION_ENTER or
                        Geofence.GEOFENCE_TRANSITION_EXIT
            )
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofence(geofence)
            .build()

        val intent = Intent(this, GeofenceReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            geofencingClient.addGeofences(request, pendingIntent)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        LocalBroadcastManager.getInstance(this)
            .unregisterReceiver(fenceStatusReceiver)
    }
}
