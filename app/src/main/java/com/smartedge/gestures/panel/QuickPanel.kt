package com.smartedge.gestures.panel

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.smartedge.gestures.GestureAccessibilityService
import com.smartedge.gestures.data.LauncherCfg
import com.smartedge.gestures.data.TILE_IDS
import com.smartedge.gestures.data.TILE_LABEL

/**
 * The "quick launcher": a bottom sheet drawn with an accessibility overlay window.
 * Plain Views (no Compose) because a Service has no lifecycle owner for Compose.
 */
class QuickPanel(private val svc: GestureAccessibilityService, private val wm: WindowManager) {

    private var root: FrameLayout? = null
    val isShown: Boolean get() = root != null

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, svc.resources.displayMetrics).toInt()

    fun dismiss() {
        root?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        root = null
    }

    fun show(cfg: LauncherCfg, ar: Boolean, active: Set<String>) {
        if (root != null) return
        val tiles = cfg.order.filter { it in cfg.enabled && it in TILE_IDS }.take(cfg.cols * cfg.rows)
        val scale = cfg.scale / 100f
        val screenW = svc.resources.displayMetrics.widthPixels
        val cardW = (dp(340f) * scale).toInt().coerceAtMost(screenW - dp(16f))

        val card = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14f), dp(12f), dp(14f), dp(16f))
            background = GradientDrawable().apply {
                setColor(0xFF10162B.toInt()); cornerRadius = dp(28f).toFloat(); setStroke(dp(1f), 0x33FFFFFF)
            }
            alpha = cfg.opacity / 100f
            layoutDirection = if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            isClickable = true // swallow taps so the card does not dismiss itself
        }
        card.addView(View(svc).apply {
            background = GradientDrawable().apply { setColor(0x55FFFFFF); cornerRadius = dp(2f).toFloat() }
        }, LinearLayout.LayoutParams(dp(40f), dp(4f)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10f) })

        // grid
        var i = 0
        while (i < tiles.size) {
            val row = LinearLayout(svc).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in 0 until cfg.cols) {
                val id = tiles.getOrNull(i + c)
                row.addView(if (id != null) tile(id, ar, id in active) else View(svc),
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            }
            card.addView(row)
            i += cfg.cols
        }

        // volume slider
        val am = svc.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        card.addView(slider(
            max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
            now = am.getStreamVolume(AudioManager.STREAM_MUSIC),
        ) { am.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0) })

        // brightness slider only if the user granted "modify system settings"
        if (Settings.System.canWrite(svc)) {
            val cur = try { Settings.System.getInt(svc.contentResolver, Settings.System.SCREEN_BRIGHTNESS) } catch (_: Throwable) { 128 }
            card.addView(slider(max = 255, now = cur) { v ->
                try {
                    Settings.System.putInt(svc.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                    Settings.System.putInt(svc.contentResolver, Settings.System.SCREEN_BRIGHTNESS, v.coerceAtLeast(1))
                } catch (_: Throwable) {}
            })
        }

        val r = FrameLayout(svc).apply {
            setBackgroundColor(0x88000000.toInt())
            setOnClickListener { dismiss() }
            addView(card, FrameLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = dp(24f)
            })
        }
        val lp = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        try { wm.addView(r, lp); root = r } catch (_: Throwable) { root = null }
    }

    private fun tile(id: String, ar: Boolean, active: Boolean): View {
        val label = TILE_LABEL[id]?.let { if (ar) it.first else it.second } ?: id
        val col = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2f), dp(6f), dp(2f), dp(6f))
            setOnClickListener { svc.runTile(id) }
        }
        val iconRes = svc.resources.getIdentifier("ic_tile_$id", "drawable", svc.packageName)
        val iv = ImageView(svc).apply {
            if (iconRes != 0) setImageResource(iconRes)
            setColorFilter(Color.WHITE)
            setPadding(dp(13f), dp(13f), dp(13f), dp(13f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (active) 0xFF2F7BFF.toInt() else 0x26FFFFFF)
            }
        }
        col.addView(iv, LinearLayout.LayoutParams(dp(52f), dp(52f)))
        col.addView(TextView(svc).apply {
            text = label; setTextColor(0xCCFFFFFF.toInt()); setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER; maxLines = 1
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4f) })
        return col
    }

    private fun slider(max: Int, now: Int, onChange: (Int) -> Unit): View =
        SeekBar(svc).apply {
            this.max = max; progress = now
            setPadding(dp(8f), dp(14f), dp(8f), dp(6f))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) onChange(p) }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
}
