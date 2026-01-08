package com.example.geoalert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent

class GeofenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {

        val geofencingEvent = GeofencingEvent.fromIntent(intent)
        if (geofencingEvent == null || geofencingEvent.hasError()) return

        val transition = geofencingEvent.geofenceTransition
        val prefs = context.getSharedPreferences("geo_prefs", Context.MODE_PRIVATE)

        when (transition) {

            Geofence.GEOFENCE_TRANSITION_ENTER -> {

                // ✅ SAVE STATUS
                prefs.edit()
                    .putString("live_status", "INSIDE")
                    .putLong("last_update", System.currentTimeMillis())
                    .apply()

                // ✅ SEND TO APP UI
                sendStatusToApp(context, "INSIDE")

                // ✅ NOTIFICATION
                sendNotification(
                    context,
                    "Safe Zone",
                    "Patient is INSIDE safe zone ✅"
                )

                vibrate(context)
            }

            Geofence.GEOFENCE_TRANSITION_EXIT -> {

                // ✅ SAVE STATUS
                prefs.edit()
                    .putString("live_status", "OUTSIDE")
                    .putLong("last_update", System.currentTimeMillis())
                    .apply()

                // ✅ SEND TO APP UI
                sendStatusToApp(context, "OUTSIDE")

                // ✅ NOTIFICATION
                sendNotification(
                    context,
                    "Alert!",
                    "Patient LEFT safe zone ❌"
                )

                vibrate(context)
            }
        }
    }

    // 🔥 APP KO LIVE STATUS BHEJNE KE LIYE
    private fun sendStatusToApp(context: Context, status: String) {
        val intent = Intent("GEOFENCE_STATUS")
        intent.putExtra("status", status)
        LocalBroadcastManager.getInstance(context).sendBroadcast(intent)
    }

    private fun sendNotification(
        context: Context,
        title: String,
        message: String
    ) {
        val channelId = "geo_alert_channel"
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Geo Alert",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun vibrate(context: Context) {
        val vibrator =
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    500,
                    VibrationEffect.DEFAULT_AMPLITUDE
                )
            )
        } else {
            vibrator.vibrate(500)
        }
    }
}
