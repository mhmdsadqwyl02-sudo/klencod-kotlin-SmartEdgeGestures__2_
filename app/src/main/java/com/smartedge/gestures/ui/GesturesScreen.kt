package com.smartedge.gestures.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartedge.gestures.SettingsViewModel
import com.smartedge.gestures.data.ACTION_IDS
import com.smartedge.gestures.data.ACTION_LABEL
import com.smartedge.gestures.data.GESTURE_KEYS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val GESTURE_LABEL = mapOf(
    "short" to ("سحب قصير" to "Short swipe"),
    "long" to ("سحب طويل" to "Long swipe"),
    "up" to ("سحب للأعلى" to "Swipe up"),
    "down" to ("سحب للأسفل" to "Swipe down"),
    "diagUp" to ("قطري للأعلى" to "Diagonal up"),
    "diagDown" to ("قطري للأسفل" to "Diagonal down"),
)

private data class AppInfo(val pkg: String, val label: String)

private fun launchableApps(c: Context): List<AppInfo> {
    val pm = c.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(i, 0)
        .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

@Composable
fun GesturesScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val ar = vm.s.ar
    var left by remember { mutableStateOf(false) }
    var pickFor by remember { mutableStateOf<String?>(null) }
    val h = if (left) vm.s.left else vm.s.right
    val ctx = LocalContext.current

    val options = ACTION_IDS
        .filter { !(it == "screenshot" || it == "lock") || Build.VERSION.SDK_INT >= 28 }
        .map { id -> id to ACTION_LABEL.getValue(id).let { if (ar) it.first else it.second } }

    Screen(tr("تخصيص الإيماءات", "Customize gestures"), onBack) {
        ChipRow(
            listOf("right" to tr("القبضة اليمنى", "Right handle"), "left" to tr("القبضة اليسرى", "Left handle")),
            if (left) "left" else "right",
        ) { left = it == "left" }

        Panel(tr("إجراء لكل إيماءة", "Action per gesture")) {
            GESTURE_KEYS.forEach { key ->
                val label = GESTURE_LABEL.getValue(key).let { if (ar) it.first else it.second }
                val action = h.actions[key] ?: "none"
                Column {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), fontSize = 15.sp)
                        Dropdown(options, action, { v -> vm.handle(left) { it.copy(actions = it.actions + (key to v)) } })
                    }
                    if (action == "openApp") {
                        val pkg = h.apps[key]
                        val name = pkg?.let { p ->
                            try { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(p, 0)).toString() }
                            catch (_: Throwable) { p }
                        }
                        TextButton(onClick = { pickFor = key }) {
                            Text(name ?: tr("اختر التطبيق…", "Choose app…"))
                        }
                    }
                }
            }
        }
        Muted(tr(
            "«لقطة الشاشة» و«قفل الشاشة» تتطلبان Android 9 أو أحدث.",
            "“Screenshot” and “Lock screen” need Android 9 or newer."))
    }

    pickFor?.let { key ->
        var apps by remember { mutableStateOf<List<AppInfo>?>(null) }
        LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { launchableApps(ctx) } }
        AlertDialog(
            onDismissRequest = { pickFor = null },
            confirmButton = { TextButton(onClick = { pickFor = null }) { Text(tr("إغلاق", "Close")) } },
            title = { Text(tr("اختر التطبيق", "Choose app")) },
            text = {
                val list = apps
                if (list == null) Text(tr("جارٍ التحميل…", "Loading…"))
                else LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(list, key = { it.pkg }) { a ->
                        Text(a.label, Modifier.fillMaxWidth().clickable {
                            vm.handle(left) { it.copy(apps = it.apps + (key to a.pkg)) }
                            pickFor = null
                        }.padding(vertical = 12.dp), fontSize = 15.sp)
                    }
                }
            },
        )
    }
}
