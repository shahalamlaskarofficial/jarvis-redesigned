package com.jarvis.redesigned.core.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jarvis.redesigned.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

object OverlayStateStore {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }
}

class JarvisOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var quickMenuLayout: LinearLayout? = null
    private var menuExpanded = false
    private var accentColorInt: Int = Color.parseColor("#E5A93B")

    companion object {
        private const val CHANNEL_ID = "jarvis_overlay_channel"
        private const val NOTIFICATION_ID = 3001
        const val ACTION_START = "com.jarvis.redesigned.action.OVERLAY_START"
        const val ACTION_STOP = "com.jarvis.redesigned.action.OVERLAY_STOP"
        const val EXTRA_QUICK_COMMAND = "extra_overlay_quick_command"
        const val EXTRA_ACCENT_HEX = "extra_accent_hex"

        fun start(context: Context, accentHex: String = "#E5A93B"): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            val intent = Intent(context, JarvisOverlayService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ACCENT_HEX, accentHex)
            }
            ContextCompat.startForegroundService(context, intent)
            return true
        }

        fun stop(context: Context) {
            val intent = Intent(context, JarvisOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            teardown()
            return START_NOT_STICKY
        }

        intent?.getStringExtra(EXTRA_ACCENT_HEX)?.let { hex ->
            runCatching { accentColorInt = Color.parseColor(hex) }
        }

        createChannel()
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }

        if (rootContainer == null) {
            attachBubble()
        }
        OverlayStateStore.setRunning(true)
        return START_STICKY
    }

    private fun attachBubble() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val density = resources.displayMetrics.density
        val orbSizePx = (56 * density).toInt()
        val padPx = (8 * density).toInt()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (16 * density).toInt()
            y = (220 * density).toInt()
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val orbBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#EB121215"))
            setStroke((2 * density).toInt(), accentColorInt)
        }

        val orb = TextView(this).apply {
            text = "J"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColorInt)
            gravity = Gravity.CENTER
            background = orbBg
            layoutParams = LinearLayout.LayoutParams(orbSizePx, orbSizePx)
        }

        val menuBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 18 * density
            setColor(Color.parseColor("#F0141418"))
            setStroke((1.4f * density).toInt(), Color.argb(120, Color.red(accentColorInt), Color.green(accentColorInt), Color.blue(accentColorInt)))
        }

        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = menuBg
            setPadding(padPx, padPx, padPx, padPx)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = (8 * density).toInt()
            }
        }

        fun addPill(label: String, command: String?, onDirectClick: (() -> Unit)? = null) {
            val tv = TextView(this).apply {
                text = label
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#ECECEE"))
                setPadding((10 * density).toInt(), (6 * density).toInt(), (10 * density).toInt(), (6 * density).toInt())
                setOnClickListener {
                    menuExpanded = false
                    menu.visibility = View.GONE
                    if (onDirectClick != null) {
                        onDirectClick()
                    } else {
                        launchMainWithCommand(command)
                    }
                }
            }
            menu.addView(tv)
        }

        addPill("Open", null)
        addPill("Briefing", "daily briefing")
        addPill("Screen", "analyze screen")
        addPill("Torch", "flashlight")
        addPill("Hide", null) { teardown() }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        orb.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { wm.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        menuExpanded = !menuExpanded
                        menu.visibility = if (menuExpanded) View.VISIBLE else View.GONE
                    }
                    true
                }
                else -> false
            }
        }

        container.addView(orb)
        container.addView(menu)
        wm.addView(container, params)
        rootContainer = container
        quickMenuLayout = menu
    }

    private fun launchMainWithCommand(command: String?) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (!command.isNullOrBlank()) {
                putExtra(EXTRA_QUICK_COMMAND, command)
            }
        }
        startActivity(intent)
    }

    private fun teardown() {
        OverlayStateStore.setRunning(false)
        rootContainer?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootContainer = null
        quickMenuLayout = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        OverlayStateStore.setRunning(false)
        rootContainer?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootContainer = null
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "JARVIS Floating Bubble",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Visible indicator when the floating JARVIS overlay orb is active."
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, JarvisOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("JARVIS Floating Bubble Active")
            .setContentText("Tap the floating J orb for instant commands or tap Hide.")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Hide Bubble", stopIntent)
            .build()
    }
}
