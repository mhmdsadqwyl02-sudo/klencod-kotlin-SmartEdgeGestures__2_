package com.smartedge.gestures.recorder

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import com.smartedge.gestures.R
import com.smartedge.gestures.data.RecCfg
import com.smartedge.gestures.data.SettingsStore

/**
 * Small dialog-style Activity: "Screen recording setup".
 * Flow: [Record] -> (permissions) -> system MediaProjection consent -> optional countdown (with Cancel)
 *       -> ScreenRecorderService (foreground notification shows "recording").
 * Plain Views so it opens instantly from the Quick Settings tile / edge gesture.
 */
class RecordSetupActivity : Activity() {

    private val REQ_CAPTURE = 100
    private val REQ_PERMS = 101
    private lateinit var audioGroup: RadioGroup
    private lateinit var countdownCb: CheckBox
    private lateinit var secs: Spinner
    private var timer: CountDownTimer? = null
    private var askedPermissions = false
    private val secOptions = listOf(3, 5, 10)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val cfg = SettingsStore.load(this).rec
        val d = resources.displayMetrics.density
        val pad = (20 * d).toInt()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, (12 * d).toInt()) }
        root.addView(TextView(this).apply { setText(R.string.setup_title); textSize = 20f })

        audioGroup = RadioGroup(this)
        val media29 = Build.VERSION.SDK_INT >= 29
        listOf(
            Triple(R.string.audio_media, "media", media29),
            Triple(R.string.audio_media_mic, "media_mic", media29),
            Triple(R.string.audio_mic, "mic", true),
            Triple(R.string.audio_none, "none", true)
        ).forEach { (label, tag, enabled) ->
            audioGroup.addView(RadioButton(this).apply {
                setText(label); this.tag = tag; isEnabled = enabled; id = View.generateViewId()
                isChecked = tag == cfg.audio
            })
        }
        if (audioGroup.checkedRadioButtonId == -1) (audioGroup.getChildAt(3) as RadioButton).isChecked = true
        root.addView(audioGroup)
        root.addView(TextView(this).apply { setText(R.string.audio_note); textSize = 12f })

        countdownCb = CheckBox(this).apply { setText(R.string.countdown_enable); isChecked = cfg.countdown }
        secs = Spinner(this).apply {
            adapter = ArrayAdapter(this@RecordSetupActivity, android.R.layout.simple_spinner_dropdown_item, secOptions.map { it.toString() })
            setSelection(secOptions.indexOf(cfg.secs).coerceAtLeast(0))
        }
        root.addView(countdownCb); root.addView(secs)

        val row = LinearLayout(this).apply { gravity = Gravity.END }
        row.addView(Button(this).apply { setText(R.string.cancel); setOnClickListener { finish() } })
        row.addView(Button(this).apply { setText(R.string.record); setOnClickListener { onRecord() } })
        root.addView(row)
        setContentView(root)
    }

    private fun selectedAudio(): String =
        findViewById<RadioButton>(audioGroup.checkedRadioButtonId)?.tag as? String ?: "none"

    private fun has(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun onRecord() {
        val a = selectedAudio()
        val s = SettingsStore.load(this)
        SettingsStore.save(this, s.copy(rec = s.rec.copy(
            audio = a, countdown = countdownCb.isChecked, secs = secOptions[secs.selectedItemPosition]
        )))

        if (!askedPermissions) {
            val need = mutableListOf<String>()
            if ((a == "mic" || a == "media_mic") && !has(Manifest.permission.RECORD_AUDIO)) need += Manifest.permission.RECORD_AUDIO
            if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) need += Manifest.permission.POST_NOTIFICATIONS
            if (need.isNotEmpty()) {
                askedPermissions = true            // ask once; continue even if denied
                requestPermissions(need.toTypedArray(), REQ_PERMS); return
            }
        }
        // system consent - shown for every session
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_CAPTURE)
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        if (code == REQ_PERMS) onRecord()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        if (req != REQ_CAPTURE) return
        if (res != RESULT_OK || data == null) { finish(); return }     // user declined -> nothing starts
        val n = if (countdownCb.isChecked) secOptions[secs.selectedItemPosition] else 0
        if (n == 0) return begin(res, data)

        val label = TextView(this).apply { textSize = 64f; gravity = Gravity.CENTER }
        val cancel = Button(this).apply { setText(R.string.cancel); setOnClickListener { timer?.cancel(); finish() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(60, 60, 60, 60)
            addView(label); addView(cancel)
        })
        timer = object : CountDownTimer(n * 1000L, 1000L) {
            override fun onTick(ms: Long) { label.text = ((ms + 999) / 1000).toString() }
            override fun onFinish() { begin(res, data) }
        }.start()
    }

    private fun begin(res: Int, data: Intent) {
        val cfg: RecCfg = SettingsStore.load(this).rec
        var audio = cfg.audio
        // Media (internal) audio is not implemented yet -> degrade gracefully
        audio = when (audio) { "media" -> "none"; "media_mic" -> "mic"; else -> audio }
        if (audio == "mic" && !has(Manifest.permission.RECORD_AUDIO)) audio = "none"
        val i = Intent(this, ScreenRecorderService::class.java)
            .setAction(ScreenRecorderService.ACTION_START)
            .putExtra(ScreenRecorderService.EXTRA_RESULT_CODE, res)
            .putExtra(ScreenRecorderService.EXTRA_DATA, data)
            .putExtra(ScreenRecorderService.EXTRA_AUDIO, audio)
            .putExtra(ScreenRecorderService.EXTRA_HEIGHT, cfg.height)
            .putExtra(ScreenRecorderService.EXTRA_FPS, cfg.fps)
            .putExtra(ScreenRecorderService.EXTRA_BITRATE, cfg.bitrate)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        finish()
    }

    override fun onDestroy() { timer?.cancel(); super.onDestroy() }
}
