/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.R

/** Owns the user-visible lifetime of an established local multiplayer connection. */
internal class NearbySessionService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_LEAVE) {
            NearbyMultiplayerSession.get(this).close()
            stopSelf()
            return START_NOT_STICKY
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.mp_connection_channel),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        val open =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val leave =
            PendingIntent.getService(
                this,
                1,
                Intent(this, NearbySessionService::class.java).setAction(ACTION_LEAVE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification =
            Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_local_multiplayer)
                .setContentTitle(getString(R.string.mp_connection_notification_title))
                .setContentText(getString(R.string.mp_connection_notification_body))
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(Notification.Action.Builder(null, getString(R.string.mp_connection_leave), leave).build())
                .build()
        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL_ID = "local_multiplayer"
        private const val NOTIFICATION_ID = 42
        private const val ACTION_LEAVE = "de.koehlerspeyer.games.kritzelguess.LEAVE_MULTIPLAYER"

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, NearbySessionService::class.java))
            } catch (_: IllegalStateException) {
                NearbyMultiplayerSession.get(context).notice(R.string.mp_connection_service_failed)
            } catch (_: SecurityException) {
                NearbyMultiplayerSession.get(context).notice(R.string.mp_connection_permissions)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, NearbySessionService::class.java))
        }
    }
}
