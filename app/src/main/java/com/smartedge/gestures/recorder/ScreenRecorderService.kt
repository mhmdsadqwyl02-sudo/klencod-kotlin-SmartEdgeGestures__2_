package com.smartedge.gestures.recorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import java.io.File
import com.smartedge.gestures.Haptics
import com.smartedge.gestures.data.SettingsStore

/**
 * Foreground service that owns the MediaProjection session.
 * It is started ONLY after the user accepted the system consent dialog
 * (see RecordSetupActivity) - it never starts recording by itself.
 *
 * STATUS: starter code. Written to compile against API 21+ but NOT built or run
 * on a device by the author. Media (internal) audio needs AudioPlaybackCapture
 * + MediaCodec/MediaMuxer (API 29+) and is intentionally left as a TODO below.
 */
class ScreenRecorderService : Service() {

    companion object {
        const val ACTION_START = "com.smartedge.gestures.REC_START"
        const val ACTION_STOP = "com.smartedge.gestures.REC_STOP"
        const val ACTION_PAUSE = "com.smartedge.gestures.REC_PAUSE"
        const val ACTION_RESUME = "com.smartedge.gestures.REC_RESUME"

        const val EXTRA_RESULT_CODE = "resultCode"
        const val EXTRA_DATA = "data"
        const val EXTRA_AUDIO = "audio"       // none | mic | media | media_mic
        const val EXTRA_HEIGHT = "height"     // target height in px (0 = native)
        const val EXTRA_FPS = "fps"
        const val EXTRA_BITRATE = "bitrate"

        private const val CHANNEL = "recording"
        private const val NOTIF_ID = 4711
        private const val TAG = "ScreenRecorder"

        @Volatile var isRecording = false
            private set
    }

    private var projection: MediaProjection? = null
    private var recorder: MediaRecorder? = null
    private var display: VirtualDisplay? = null
    private var pfd: ParcelFileDescriptor? = null
    private var outUri: Uri? = null
    private var outFile: File? = null
    private var startedAt = 0L
    private var paused = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start(intent)
            ACTION_STOP -> stopAndSave()
            ACTION_PAUSE -> pause()
            ACTION_RESUME -> resume()
        }
        return START_NOT_STICKY
    }

    private fun start(i: Intent) {
        if (isRecording) return
        showNotification()
        try {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val data = i.getParcelableExtra<Intent>(EXTRA_DATA) ?: return fail("no consent data")
            projection = mpm.getMediaProjection(i.getIntExtra(EXTRA_RESULT_CODE, 0), data)
            // Android 14+ requires a callback before createVirtualDisplay
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopAndSave() }
            }, null)

            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            val targetH = i.getIntExtra(EXTRA_HEIGHT, 0).takeIf { it > 0 } ?: metrics.heightPixels
            val scale = targetH.toFloat() / metrics.heightPixels
            val w = ((metrics.widthPixels * scale).toInt() / 2) * 2
            val h = (targetH / 2) * 2

            val audio = i.getStringExtra(EXTRA_AUDIO) ?: "none"
            val useMic = audio == "mic" || audio == "media_mic"
            // NOT IMPLEMENTED (media audio): for audio == "media" / "media_mic" on API 29+ build an
            // AudioPlaybackCaptureConfiguration + AudioRecord and mux with MediaCodec/MediaMuxer.
            // MediaRecorder alone can only record the microphone.

            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
            if (useMic) r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (useMic) r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setVideoSize(w, h)
            r.setVideoFrameRate(i.getIntExtra(EXTRA_FPS, 30))
            r.setVideoEncodingBitRate(i.getIntExtra(EXTRA_BITRATE, 8_000_000))
            openOutput(r)
            r.prepare()

            display = projection!!.createVirtualDisplay(
                "SmartEdgeRec", w, h, metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null
            )
            r.start()
            recorder = r
            startedAt = SystemClock.elapsedRealtime()
            isRecording = true
            if (SettingsStore.load(this).rec.vibStart) Haptics.buzz(this, 40)
        } catch (t: Throwable) {          // never crash; also release everything
            Log.e(TAG, "start failed", t)
            fail(t.message ?: "error")
        }
    }

    /** API 29+: MediaStore (no permission). Older: app-specific external dir (no permission). */
    private fun openOutput(r: MediaRecorder) {
        val name = "SmartEdge_${System.currentTimeMillis()}.mp4"
        if (Build.VERSION.SDK_INT >= 29) {
            val v = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/SmartEdge")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            outUri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v)
            pfd = contentResolver.openFileDescriptor(outUri!!, "w")
            r.setOutputFile(pfd!!.fileDescriptor)
        } else {
            val dir = getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: filesDir
            dir.mkdirs()
            outFile = File(dir, name)
            r.setOutputFile(outFile!!.absolutePath)
        }
    }

    private fun pause() {
        if (Build.VERSION.SDK_INT >= 24 && isRecording && !paused) {
            recorder?.pause(); paused = true; showNotification()
        }
    }

    private fun resume() {
        if (Build.VERSION.SDK_INT >= 24 && isRecording && paused) {
            recorder?.resume(); paused = false; showNotification()
        }
    }

    private fun stopAndSave() {
        if (!isRecording && recorder == null) { stopSelf(); return }
        try { recorder?.stop() } catch (t: Throwable) { Log.w(TAG, "stop: ${t.message}") }
        cleanup()
        if (SettingsStore.load(this).rec.vibStop) Haptics.buzz(this, 40)
        if (Build.VERSION.SDK_INT >= 29 && outUri != null) {
            val v = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            contentResolver.update(outUri!!, v, null, null)
        }
        // Tell UI: saved (outUri / outFile) -> show Open / Share / Back buttons
        sendBroadcast(Intent("com.smartedge.gestures.REC_SAVED")
            .setPackage(packageName)
            .putExtra("uri", outUri?.toString() ?: outFile?.absolutePath))
        stopForeground(true)
        stopSelf()
    }

    private fun fail(msg: String) {
        Log.e(TAG, msg)
        cleanup()
        outUri?.let { try { contentResolver.delete(it, null, null) } catch (_: Throwable) {} }
        stopForeground(true)
        stopSelf()
    }

    private fun cleanup() {
        isRecording = false
        try { display?.release() } catch (_: Throwable) {}
        try { recorder?.release() } catch (_: Throwable) {}
        try { projection?.stop() } catch (_: Throwable) {}
        try { pfd?.close() } catch (_: Throwable) {}
        display = null; recorder = null; projection = null; pfd = null
    }

    override fun onDestroy() { cleanup(); super.onDestroy() }

    private fun showNotification() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Recording", NotificationManager.IMPORTANCE_LOW))
        }
        fun act(a: String, code: Int): PendingIntent {
            val f = if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
            return PendingIntent.getService(this, code, Intent(this, ScreenRecorderService::class.java).setAction(a), f)
        }
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(com.smartedge.gestures.R.drawable.ic_record_tile)
            .setContentTitle(getString(com.smartedge.gestures.R.string.notif_recording))
            .setOngoing(true)
            .setUsesChronometer(true)
            .setWhen(System.currentTimeMillis())
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(0, getString(com.smartedge.gestures.R.string.notif_stop), act(ACTION_STOP, 1))
        if (Build.VERSION.SDK_INT >= 24) {
            b.addAction(0,
                getString(if (paused) com.smartedge.gestures.R.string.notif_resume else com.smartedge.gestures.R.string.notif_pause),
                act(if (paused) ACTION_RESUME else ACTION_PAUSE, 2))
        }
        val n = b.build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }
}
