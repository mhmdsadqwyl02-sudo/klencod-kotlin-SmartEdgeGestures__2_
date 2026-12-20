package com.smartedge.gestures.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.smartedge.gestures.GestureAccessibilityService
import com.smartedge.gestures.SettingsViewModel

private data class Item(val route: String, val icon: ImageVector, val label: String, val sub: String)

@Composable
fun HomeScreen(vm: SettingsViewModel, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val s = vm.s
    var running by remember { mutableStateOf(GestureAccessibilityService.isEnabled(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { running = GestureAccessibilityService.isEnabled(ctx) }

    val on = tr("مفعّلة", "On"); val off = tr("متوقفة", "Off")
    val items = listOf(
        Item("right", Icons.Filled.FirstPage, tr("القبضة اليمنى", "Right handle"), if (s.right.enabled) on else off),
        Item("left", Icons.Filled.LastPage, tr("القبضة اليسرى", "Left handle"), if (s.left.enabled) on else off),
        Item("launcher", Icons.Filled.GridView, tr("المشغّل السريع", "Quick launcher"), "${s.launcher.cols}×${s.launcher.rows}"),
        Item("recorder", Icons.Filled.Videocam, tr("مسجل الشاشة", "Screen recorder"), tr("جاهز", "Ready")),
        Item("gestures", Icons.Filled.Fingerprint, tr("تخصيص الإيماءات", "Customize gestures"), tr("6 لكل قبضة", "6 per handle")),
        Item("general", Icons.Filled.Settings, tr("إعدادات التطبيق", "App settings"), tr("عام", "General")),
        Item("backup", Icons.Filled.Archive, tr("النسخ الاحتياطي", "Backup"), "JSON"),
        Item("help", Icons.Filled.Help, tr("المساعدة", "Help"), tr("دليل الاستخدام", "User guide")),
    )

    Screen(title = "Smart Edge Gestures", onBack = null) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(12.dp).background(if (running) Color(0xFF22C55E) else Color(0xFFEF4444), CircleShape))
                    Text(if (running) tr("الخدمة تعمل", "Service running") else tr("الخدمة متوقفة", "Service stopped"),
                        fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
                Muted(tr(
                    "تعمل القبضتان عبر خدمة إمكانية الوصول. لا تقرأ الخدمة أي محتوى ولا ترسل أي بيانات.",
                    "The handles run through the Accessibility service. It reads no content and sends no data."))
                if (!running) {
                    Button(onClick = {
                        ctx.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }) { Text(tr("تفعيل من إعدادات إمكانية الوصول", "Enable in Accessibility settings")) }
                }
            }
        }

        items.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { it -> Tile(it, Modifier.weight(1f)) { go(it.route) } }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mini(Icons.Filled.Security, tr("الأذونات", "Permissions"), Modifier.weight(1f)) { go("permissions") }
            Mini(Icons.Filled.Palette, tr("المظهر", "Appearance"), Modifier.weight(1f)) { go("general") }
        }
    }
}

@Composable
private fun Tile(it: Item, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(it.icon, null, tint = MaterialTheme.colorScheme.secondary)
            Text(it.label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Muted(it.sub)
        }
    }
}

@Composable
private fun Mini(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
