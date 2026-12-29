package com.wuwa.companion.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isClickThrough = false
    private var currentOverlayText: String = "WuWa Оверлей • Цель не задана"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, buildNotification())
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        attachOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SET_TEXT -> {
                val text = intent.getStringExtra(EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    currentOverlayText = text
                    overlayView?.findViewById<TextView>(ID_TEXT)?.text = text
                }
            }
            ACTION_TOGGLE_CLICK_THROUGH -> {
                setClickThrough(!isClickThrough)
            }
            ACTION_STOP -> {
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun attachOverlay() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 180
        }
        layoutParams = params

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 18, 24, 18)
            background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(Color.parseColor("#CC141821"))
                setStroke(2, Color.parseColor("#557CC4FF"))
            }
        }

        val infoText = TextView(this).apply {
            id = ID_TEXT
            text = currentOverlayText
            setTextColor(Color.WHITE)
            textSize = 13f
        }

        val buttonsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 0)
        }

        val passButton = Button(this).apply {
            text = "Click-through"
            textSize = 11f
            setOnClickListener { setClickThrough(!isClickThrough) }
        }

        val closeButton = Button(this).apply {
            text = "Скрыть"
            textSize = 11f
            setOnClickListener { stopSelf() }
        }

        buttonsRow.addView(passButton)
        buttonsRow.addView(closeButton)
        container.addView(infoText)
        container.addView(buttonsRow)

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f

        container.setOnTouchListener { _, event ->
            val p = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = p.x
                    startY = p.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    p.x = startX + (event.rawX - touchX).toInt()
                    p.y = startY + (event.rawY - touchY).toInt()
                    wm.updateViewLayout(container, p)
                    true
                }
                else -> false
            }
        }

        overlayView = container
        infoText.text = currentOverlayText
        wm.addView(container, params)
    }

    private fun setClickThrough(enabled: Boolean) {
        isClickThrough = enabled
        val p = layoutParams ?: return
        val view = overlayView ?: return
        val wm = windowManager ?: return

        p.flags = if (enabled) {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        view.alpha = if (enabled) 0.55f else 1.0f
        wm.updateViewLayout(view, p)
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Оверлей WuWa Компаньон",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("WuWa Компаньон")
            .setContentText("Оверлей активен")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        overlayView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        overlayView = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "wuwa_overlay_channel"
        private const val NOTIFICATION_ID = 1042
        private const val ID_TEXT = 0x7F0A0001

        const val ACTION_SET_TEXT = "com.wuwa.companion.overlay.SET_TEXT"
        const val ACTION_TOGGLE_CLICK_THROUGH = "com.wuwa.companion.overlay.TOGGLE_CLICK_THROUGH"
        const val ACTION_STOP = "com.wuwa.companion.overlay.STOP"
        const val EXTRA_TEXT = "extra_text"

        fun startOrUpdate(context: Context, text: String) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_SET_TEXT
                putExtra(EXTRA_TEXT, text)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun toggleClickThrough(context: Context) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_TOGGLE_CLICK_THROUGH
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
