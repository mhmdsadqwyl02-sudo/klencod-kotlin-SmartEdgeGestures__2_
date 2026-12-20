package com.smartedge.gestures

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.smartedge.gestures.data.HandleCfg
import com.smartedge.gestures.data.SettingsStore
import com.smartedge.gestures.panel.QuickPanel
import com.smartedge.gestures.recorder.RecordSetupActivity
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Draws two thin touch zones (left / right screen edge) as accessibility overlays and maps
 * swipes to actions. Nothing is read from the screen and nothing leaves the device.
 */
class GestureAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instance: GestureAccessibilityService? = null

        fun isEnabled(ctx: Context): Boolean {
            val me = ComponentName(ctx, GestureAccessibilityService::class.java).flattenToString()
            val list = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return list.split(':').any { it.equals(me, ignoreCase = true) }
        }
    }

    private lateinit var wm: WindowManager
    private val zones = mutableListOf<View>()
    private val handler = Handler(Looper.getMainLooper())
    private var panel: QuickPanel? = null

    private var cameraId: String? = null
    private var torchOn = false
    private val torchCb = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) { if (id == cameraId) torchOn = enabled }
    }

    private val rebuild = Runnable { buildZones() }
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        handler.removeCallbacks(rebuild); handler.postDelayed(rebuild, 150)
    }

    override fun onServiceConnected() {
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        panel = QuickPanel(this, wm)
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            cameraId = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            cm.registerTorchCallback(torchCb, handler)
        } catch (_: Throwable) { /* device without flash */ }
        SettingsStore.prefs(this).registerOnSharedPreferenceChangeListener(prefsListener)
        buildZones()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        panel?.dismiss()
        handler.removeCallbacks(rebuild); handler.postDelayed(rebuild, 200)
    }

    override fun onDestroy() {
        instance = null
        handler.removeCallbacksAndMessages(null)
        try { SettingsStore.prefs(this).unregisterOnSharedPreferenceChangeListener(prefsListener) } catch (_: Throwable) {}
        try { (getSystemService(Context.CAMERA_SERVICE) as CameraManager).unregisterTorchCallback(torchCb) } catch (_: Throwable) {}
        panel?.dismiss()
        clearZones()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ zones

    private fun clearZones() {
        zones.forEach { try { wm.removeView(it) } catch (_: Throwable) {} }
        zones.clear()
    }

    private fun buildZones() {
        clearZones()
        val s = SettingsStore.load(this)
        if (s.right.enabled) addZone(left = false, cfg = s.right)
        if (s.left.enabled) addZone(left = true, cfg = s.left)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun addZone(left: Boolean, cfg: HandleCfg) {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
        val screenH = dm.heightPixels
        val h = screenH * cfg.length / 100
        val y = (screenH * cfg.position / 100 - h / 2).coerceIn(0, (screenH - h).coerceAtLeast(0))

        val v = View(this).apply {
            background = GradientDrawable().apply {
                setColor(cfg.color); cornerRadius = dp(8).toFloat()
                setAlpha(if (cfg.indicator) cfg.opacity * 255 / 100 else 0)
            }
        }
        val lp = WindowManager.LayoutParams(
            dp(cfg.width), h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or (if (left) Gravity.LEFT else Gravity.RIGHT)
            this.y = y
        }

        var sx = 0f; var sy = 0f
        v.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = ev.rawX; sy = ev.rawY }
                MotionEvent.ACTION_UP -> classify(ev.rawX - sx, ev.rawY - sy, left, cfg)
            }
            true
        }
        try { wm.addView(v, lp); zones += v } catch (_: Throwable) { /* never crash */ }
    }

    // ------------------------------------------------------------------ gestures

    private fun classify(rawDx: Float, dy: Float, left: Boolean, cfg: HandleCfg) {
        val dx = if (left) rawDx else -rawDx                      // "inward" is positive on both edges
        val min = dp(60 - cfg.sensitivity / 2)                    // higher sensitivity = shorter swipe
        val dist = hypot(dx, dy)
        if (dist < min) return
        val horizontal = abs(dx) > abs(dy) * 2
        val vertical = abs(dy) > abs(dx) * 2
        val key = when {
            horizontal -> if (dist >= min * 3 && cfg.longSwipe) "long" else "short"
            vertical -> if (dy < 0) "up" else "down"
            cfg.diagonal -> if (dy < 0) "diagUp" else "diagDown"
            else -> return
        }
        if (SettingsStore.load(this).general.haptics) Haptics.buzz(this, 10L * cfg.haptic)
        perform(cfg.actions[key] ?: "none", cfg.apps[key])
    }

    private fun perform(action: String, pkg: String?) {
        when (action) {
            "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "recents" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "notifications" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            "quickSettings" -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            "lock" -> if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            "screenshot" -> if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            "launcher" -> showPanel()
            "recorder" -> startActivity(Intent(this, RecordSetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "settings" -> launch(Intent(Settings.ACTION_SETTINGS))
            "flashlight" -> toggleTorch()
            "volume" -> (getSystemService(Context.AUDIO_SERVICE) as AudioManager)
                .adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
            "openApp" -> pkg?.let { p ->
                packageManager.getLaunchIntentForPackage(p)?.let { launch(it) }
            }
            else -> {}
        }
    }

    private fun launch(i: Intent) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
    }

    private fun toggleTorch() {
        val id = cameraId ?: return
        try { (getSystemService(Context.CAMERA_SERVICE) as CameraManager).setTorchMode(id, !torchOn) } catch (_: Throwable) {}
    }

    // ------------------------------------------------------------------ quick panel

    fun showPanel() {
        val s = SettingsStore.load(this)
        val active = mutableSetOf<String>()
        if (torchOn) active += "flashlight"
        try {
            if ((applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled) active += "wifi"
        } catch (_: Throwable) {}
        try {
            if (Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION) == 1) active += "rotate"
        } catch (_: Throwable) {}
        panel?.show(s.launcher, s.ar, active)
    }

    /** Called by [QuickPanel] when a tile is tapped. */
    fun runTile(id: String) {
        when (id) {
            "flashlight" -> { toggleTorch(); panel?.dismiss(); return }
            "sound" -> {
                panel?.dismiss()
                (getSystemService(Context.AUDIO_SERVICE) as AudioManager)
                    .adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
                return
            }
            "close" -> { panel?.dismiss(); return }
        }
        panel?.dismiss()
        // let the overlay disappear before the global action / activity starts
        handler.postDelayed({
            when (id) {
                "wifi", "data" ->
                    launch(Intent(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIRELESS_SETTINGS))
                "bluetooth" -> launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                "brightness", "night" -> launch(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                "rotate" -> toggleRotation()
                "screenshot" -> if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                "lock" -> if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                "settings" -> launch(Intent(Settings.ACTION_SETTINGS))
                "recorder" -> launch(Intent(this, RecordSetupActivity::class.java))
                else -> {}
            }
        }, 250)
    }

    private fun toggleRotation() {
        if (!Settings.System.canWrite(this)) {
            launch(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:$packageName")))
            return
        }
        try {
            val cur = Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
            Settings.System.putInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (cur == 1) 0 else 1)
        } catch (_: Throwable) {}
    }
}
