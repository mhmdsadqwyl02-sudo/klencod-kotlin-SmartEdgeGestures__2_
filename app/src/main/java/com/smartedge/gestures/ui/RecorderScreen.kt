package com.smartedge.gestures.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.smartedge.gestures.SettingsViewModel
import com.smartedge.gestures.recorder.RecordSetupActivity
import com.smartedge.gestures.recorder.Rec
import com.smartedge.gestures.recorder.Recordings
import com.smartedge.gestures.recorder.ScreenRecorderService

@Composable
fun RecorderScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val r = vm.s.rec
    var recs by remember { mutableStateOf(Recordings.list(ctx)) }
    var recording by remember { mutableStateOf(ScreenRecorderService.isRecording) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        recs = Recordings.list(ctx); recording = ScreenRecorderService.isRecording
    }
    DisposableEffect(Unit) {
        val rcv = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { recs = Recordings.list(ctx); recording = false }
        }
        ContextCompat.registerReceiver(ctx, rcv, IntentFilter(Recordings.ACTION_SAVED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { try { ctx.unregisterReceiver(rcv) } catch (_: Throwable) {} }
    }

    fun upd(f: (com.smartedge.gestures.data.RecCfg) -> com.smartedge.gestures.data.RecCfg) = vm.update { it.copy(rec = f(it.rec)) }

    Screen(tr("مسجل الشاشة", "Screen recorder"), onBack) {
        Panel {
            if (recording) {
                Button(
                    onClick = { ctx.startService(Intent(ctx, ScreenRecorderService::class.java).setAction(ScreenRecorderService.ACTION_STOP)) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                ) { Text(tr("إيقاف التسجيل", "Stop recording")) }
            } else {
                Button(
                    onClick = { ctx.startActivity(Intent(ctx, RecordSetupActivity::class.java)) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                ) {
                    Icon(Icons.Filled.Videocam, null)
                    Text(tr("  بدء التسجيل", "  Start recording"))
                }
            }
            Muted(tr("يظهر طلب إذن النظام عند كل تسجيل — هذا مطلوب من أندرويد.", "The system consent dialog appears for every recording — Android requires it."))
        }

        Panel(tr("إعدادات التسجيل", "Recording settings")) {
            Text(tr("الجودة", "Quality"), fontWeight = FontWeight.SemiBold)
            ChipRow(listOf("low" to tr("منخفضة", "Low"), "medium" to tr("متوسطة", "Medium"),
                "high" to tr("عالية", "High"), "ultra" to tr("فائقة", "Ultra")), r.quality) { v -> upd { it.copy(quality = v) } }
            Text(tr("الدقة", "Resolution"), fontWeight = FontWeight.SemiBold)
            ChipRow(listOf("480" to "480p", "720" to "720p", "1080" to "1080p", "native" to tr("الأصلية", "Native")), r.res) { v -> upd { it.copy(res = v) } }
            Text(tr("معدل الإطارات", "Frame rate"), fontWeight = FontWeight.SemiBold)
            ChipRow(listOf(15, 24, 30, 60).map { it.toString() to "$it fps" }, r.fps.toString()) { v -> upd { it.copy(fps = v.toInt()) } }
            Text(tr("الصوت", "Audio"), fontWeight = FontWeight.SemiBold)
            ChipRow(listOf("none" to tr("بدون", "None"), "mic" to tr("الميكروفون", "Microphone")), if (r.audio == "mic") "mic" else "none") { v -> upd { it.copy(audio = v) } }
            Muted(tr("تسجيل صوت الوسائط (الداخلي) غير مدعوم بعد في هذه النسخة.", "Recording media (internal) audio is not supported yet in this version."))
        }

        Panel(tr("قبل وبعد التسجيل", "Before & after")) {
            SwitchRow(tr("عدّ تنازلي قبل البدء", "Countdown before start"), r.countdown) { v -> upd { it.copy(countdown = v) } }
            if (r.countdown) ChipRow(listOf(3, 5, 10).map { it.toString() to "$it s" }, r.secs.toString()) { v -> upd { it.copy(secs = v.toInt()) } }
            SwitchRow(tr("اهتزاز عند البدء", "Vibrate on start"), r.vibStart) { v -> upd { it.copy(vibStart = v) } }
            SwitchRow(tr("اهتزاز عند الإيقاف", "Vibrate on stop"), r.vibStop) { v -> upd { it.copy(vibStop = v) } }
        }

        Panel(tr("بلاطة الإعدادات السريعة", "Quick Settings tile")) {
            Muted(tr(
                "لا يسمح أندرويد للتطبيق بإضافتها تلقائياً: اسحب لوحة الإعدادات السريعة مرتين، اضغط أيقونة التعديل (القلم)، ثم اسحب «مسجل الشاشة» إلى الأعلى.",
                "Android cannot add it for you: pull down Quick Settings twice, tap the edit (pencil) icon, then drag “Screen Recorder” up into the active tiles."))
        }

        Panel(tr("آخر التسجيلات", "Latest recordings")) {
            if (recs.isEmpty()) Muted(tr("لا توجد تسجيلات بعد", "No recordings yet"))
            recs.take(30).forEach { rec -> RecRow(rec, ctx) { recs = Recordings.list(ctx) } }
        }
    }
}

@Composable
private fun RecRow(rec: Rec, ctx: Context, refresh: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Column(Modifier.weight(1f)) {
            Text(rec.name, fontSize = 13.sp, maxLines = 1)
            Muted(DateFormat.format("yyyy-MM-dd HH:mm", rec.dateSec * 1000).toString() + "  •  " + Formatter.formatShortFileSize(ctx, rec.size))
        }
        IconButton(onClick = { Recordings.open(ctx, rec) }) { Icon(Icons.Filled.PlayArrow, null) }
        IconButton(onClick = { Recordings.share(ctx, rec) }) { Icon(Icons.Filled.Share, null) }
        IconButton(onClick = { Recordings.delete(ctx, rec); refresh() }) { Icon(Icons.Filled.Delete, null) }
    }
}
