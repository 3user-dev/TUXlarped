package id.tuxlarped

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager

class OverlayService : Service() {
    private var windowManager: WindowManager? = null
    private var controls: ControlsView? = null
    private var bridge: InputBridge? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundSafe()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        val b = InputBridge()
        b.start()
        bridge = b

        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        params = lp

        val prefs = getSharedPreferences("tuxlarped_controls", MODE_PRIVATE)
        val view = ControlsView(this, b, prefs) { compact -> applyCompact(compact) }
        controls = view
        wm.addView(view, lp)
    }

    private fun applyCompact(compact: Boolean) {
        val lp = params ?: return
        val d = resources.displayMetrics.density
        if (compact) {
            lp.width = (76 * d).toInt()
            lp.height = (40 * d).toInt()
            lp.gravity = Gravity.TOP or Gravity.END
            lp.x = (8 * d).toInt()
            lp.y = (8 * d).toInt()
        } else {
            lp.width = WindowManager.LayoutParams.MATCH_PARENT
            lp.height = WindowManager.LayoutParams.MATCH_PARENT
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = 0
            lp.y = 0
        }
        try {
            windowManager?.updateViewLayout(controls, lp)
        } catch (_: Exception) {
        }
    }

    private fun startForegroundSafe() {
        try {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel("tux_controls", "TUXlarped controls", NotificationManager.IMPORTANCE_LOW)
            )
            val n = Notification.Builder(this, "tux_controls")
                .setContentTitle("TUXlarped controls active")
                .setContentText("Touch overlay is running")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true)
                .build()
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(1, n)
            }
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        try {
            controls?.releaseAll()
            if (controls != null) windowManager?.removeView(controls)
        } catch (_: Exception) {
        }
        controls = null
        bridge?.stop()
        bridge = null
        super.onDestroy()
    }
}
