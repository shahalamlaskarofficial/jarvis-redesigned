package com.jarvis.redesigned.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.jarvis.redesigned.MainActivity
import com.jarvis.redesigned.core.overlay.JarvisOverlayService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JarvisPersistentNotification @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val CHANNEL_ID = "jarvis_persistent_assistant"
        private const val NOTIF_ID = 5001
    }

    fun setVisible(show: Boolean) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (!show) { nm.cancel(NOTIF_ID); return }
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "JARVIS Quick Assistant", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Persistent lock-screen & shade shortcuts for JARVIS."
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS Ready")
            .setContentText("Tap to open Command Center or trigger quick actions.")
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(commandPi(501, null))
            .addAction(android.R.drawable.ic_menu_compass, "Briefing", commandPi(502, "daily briefing"))
            .addAction(android.R.drawable.ic_menu_view, "Torch", commandPi(503, "flashlight"))
            .build()
        runCatching { nm.notify(NOTIF_ID, notif) }
    }

    private fun commandPi(code: Int, command: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (!command.isNullOrBlank()) putExtra(JarvisOverlayService.EXTRA_QUICK_COMMAND, command)
        }
        return PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
