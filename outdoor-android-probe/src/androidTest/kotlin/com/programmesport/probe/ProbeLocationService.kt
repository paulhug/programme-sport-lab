package com.programmesport.probe

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Service de la sonde uniquement. Il ne fait partie d'aucune application produit.
 * Il existe pour que l'émulateur traite le processus de test comme autorisé à recevoir une position.
 */
class ProbeLocationService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channelId = "probe-location"
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(channelId) == null) {
            manager.createNotificationChannel(NotificationChannel(channelId, "Sonde de position", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("Sonde de position")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .build()
        startForeground(7, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        started.set(true)
        return START_NOT_STICKY
    }

    companion object {
        private val started = AtomicBoolean(false)
        fun arm() { started.set(false) }
        fun awaitStarted(timeoutMs: Long): Boolean {
            val deadline = android.os.SystemClock.elapsedRealtime() + timeoutMs
            while (android.os.SystemClock.elapsedRealtime() < deadline) {
                if (started.get()) return true
                Thread.sleep(50)
            }
            return started.get()
        }
    }
}
