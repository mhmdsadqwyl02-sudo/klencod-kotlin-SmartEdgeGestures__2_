package com.smartedge.gestures.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.smartedge.gestures.GestureAccessibilityService
import com.smartedge.gestures.SettingsViewModel
import com.smartedge.gestures.data.TILE_LABEL
import androidx.compose.material3.MaterialTheme

@Composable
fun LauncherScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val l = vm.s.launcher
    val ar = vm.s.ar
    val visible = l.order.count { it in l.enabled }
    Screen(tr("المشغّل السريع", "Quick launcher"), onBack) {
        Panel(tr("الحجم والتخطيط", "Size & layout")) {
            SliderRow(tr("الأعمدة", "Columns"), l.cols, 2..5) { v -> vm.update { it.copy(launcher = it.launcher.copy(cols = v)) } }
            SliderRow(tr("الصفوف", "Rows"), l.rows, 1..5) { v -> vm.update { it.copy(launcher = it.launcher.copy(rows = v)) } }
            SliderRow(tr("الحجم", "Scale"), l.scale, 70..130, "%") { v -> vm.update { it.copy(launcher = it.launcher.copy(scale = v)) } }
            SliderRow(tr("الشفافية", "Opacity"), l.opacity, 40..100, "%") { v -> vm.update { it.copy(launcher = it.launcher.copy(opacity = v)) } }
            if (visible > l.cols * l.rows) {
                Text(tr("بعض الأزرار المفعّلة مخفية: زد الصفوف أو الأعمدة.", "Some enabled buttons are hidden: add rows or columns."),
                    color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp)
            }
            Button(onClick = { GestureAccessibilityService.instance?.showPanel() }) {
                Text(tr("معاينة المشغّل الآن", "Preview launcher now"))
            }
            if (GestureAccessibilityService.instance == null) {
                Muted(tr("فعّل الخدمة أولاً من الشاشة الرئيسية لتظهر المعاينة.", "Enable the service from the home screen first to see the preview."))
            }
        }
        Panel(tr("الأزرار وترتيبها", "Buttons & order")) {
            l.order.forEachIndexed { idx, id ->
                val label = TILE_LABEL[id]?.let { if (ar) it.first else it.second } ?: id
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f), fontSize = 15.sp)
                    IconButton(enabled = idx > 0, onClick = { vm.update { it.copy(launcher = it.launcher.copy(order = swap(it.launcher.order, idx, idx - 1))) } }) {
                        Icon(Icons.Filled.KeyboardArrowUp, null)
                    }
                    IconButton(enabled = idx < l.order.lastIndex, onClick = { vm.update { it.copy(launcher = it.launcher.copy(order = swap(it.launcher.order, idx, idx + 1))) } }) {
                        Icon(Icons.Filled.KeyboardArrowDown, null)
                    }
                    Switch(checked = id in l.enabled, onCheckedChange = { on ->
                        vm.update { st ->
                            val e = if (on) st.launcher.enabled + id else st.launcher.enabled - id
                            st.copy(launcher = st.launcher.copy(enabled = e.distinct()))
                        }
                    })
                }
            }
        }
        Muted(tr(
            "ملاحظة: يفتح Wi-Fi وبيانات الجوال والبلوتوث لوحات إعدادات النظام، فأندرويد لا يسمح للتطبيقات بتبديلها مباشرة.",
            "Note: Wi-Fi, mobile data and Bluetooth open the system settings panels; Android does not let apps toggle them directly."))
    }
}

private fun swap(l: List<String>, a: Int, b: Int): List<String> = l.toMutableList().also {
    val t = it[a]; it[a] = it[b]; it[b] = t
}
