package com.smartedge.gestures.ui

import androidx.compose.runtime.Composable
import com.smartedge.gestures.SettingsViewModel

private val SWATCHES = listOf(
    0xFF2F7BFF, 0xFFE3B341, 0xFF22C55E, 0xFFEF4444, 0xFFA855F7, 0xFF06B6D4, 0xFFF97316, 0xFFFFFFFF,
).map { it.toInt() }

@Composable
fun HandleScreen(vm: SettingsViewModel, left: Boolean, onBack: () -> Unit) {
    val s = vm.s
    val h = if (left) s.left else s.right
    Screen(if (left) tr("القبضة اليسرى", "Left handle") else tr("القبضة اليمنى", "Right handle"), onBack) {
        Panel {
            SwitchRow(tr("تفعيل القبضة", "Enable handle"), h.enabled) { v -> vm.handle(left) { it.copy(enabled = v) } }
            SwitchRow(tr("توحيد القبضتين", "Unify both handles"), s.unify,
                sub = tr("أي تعديل يطبّق على اليمين واليسار", "Changes apply to both left and right")) { v ->
                vm.update { it.copy(unify = v) }
            }
        }
        Panel(tr("منطقة السحب", "Swipe area")) {
            SliderRow(tr("العرض", "Zone width"), h.width, 8..40, " dp") { v -> vm.handle(left) { it.copy(width = v) } }
            SliderRow(tr("الطول", "Zone length"), h.length, 10..80, "%") { v -> vm.handle(left) { it.copy(length = v) } }
            SliderRow(tr("الموضع (الارتفاع)", "Position (height)"), h.position, 10..90, "%") { v -> vm.handle(left) { it.copy(position = v) } }
        }
        Panel(tr("الاستجابة", "Response")) {
            SliderRow(tr("الحساسية", "Sensitivity"), h.sensitivity, 0..100) { v -> vm.handle(left) { it.copy(sensitivity = v) } }
            SliderRow(tr("قوة الاهتزاز", "Haptic strength"), h.haptic, 0..3) { v -> vm.handle(left) { it.copy(haptic = v) } }
            SwitchRow(tr("السحب الطويل", "Long swipe"), h.longSwipe) { v -> vm.handle(left) { it.copy(longSwipe = v) } }
            SwitchRow(tr("السحب القطري", "Diagonal swipes"), h.diagonal) { v -> vm.handle(left) { it.copy(diagonal = v) } }
        }
        Panel(tr("المظهر", "Look")) {
            SwitchRow(tr("إظهار المؤشر", "Show indicator"), h.indicator,
                sub = tr("عند الإيقاف تبقى المنطقة تعمل لكنها شفافة", "When off the zone still works but is invisible")) { v ->
                vm.handle(left) { it.copy(indicator = v) }
            }
            SliderRow(tr("الشفافية", "Opacity"), h.opacity, 10..100, "%") { v -> vm.handle(left) { it.copy(opacity = v) } }
            ColorDots(SWATCHES, h.color) { c ->
                // colour is always per-handle, even when "unify" is on
                vm.update { st -> if (left) st.copy(left = st.left.copy(color = c)) else st.copy(right = st.right.copy(color = c)) }
            }
        }
        Muted(tr("تُحفظ التغييرات فوراً وتُطبّق على الخدمة خلال لحظات.", "Changes are saved immediately and applied to the service within a moment."))
    }
}
