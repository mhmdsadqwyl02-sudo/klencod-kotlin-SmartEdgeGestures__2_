package com.smartedge.gestures

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.smartedge.gestures.ui.BackupScreen
import com.smartedge.gestures.ui.GeneralScreen
import com.smartedge.gestures.ui.GesturesScreen
import com.smartedge.gestures.ui.HandleScreen
import com.smartedge.gestures.ui.HelpScreen
import com.smartedge.gestures.ui.HomeScreen
import com.smartedge.gestures.ui.LauncherScreen
import com.smartedge.gestures.ui.PermissionsScreen
import com.smartedge.gestures.ui.RecorderScreen
import com.smartedge.gestures.ui.SmartEdgeTheme
import com.smartedge.gestures.ui.applyHideFromRecents
import com.smartedge.gestures.ui.isDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppRoot() }
    }
}

@Composable
private fun AppRoot(vm: SettingsViewModel = viewModel()) {
    val s = vm.s
    val ctx = LocalContext.current
    val view = LocalView.current
    val dark = isDark(s.theme, isSystemInDarkTheme())

    SideEffect {
        (ctx as? android.app.Activity)?.window?.let {
            val c = WindowCompat.getInsetsController(it, view)
            c.isAppearanceLightStatusBars = !dark
            c.isAppearanceLightNavigationBars = !dark
        }
    }
    LaunchedEffect(s.general.hideFromRecents) { applyHideFromRecents(ctx, s.general.hideFromRecents) }

    var stack by rememberSaveable { mutableStateOf(arrayListOf("home")) }
    fun go(r: String) { stack = ArrayList(stack).apply { add(r) } }
    fun back() { if (stack.size > 1) stack = ArrayList(stack).apply { removeAt(lastIndex) } }
    BackHandler(enabled = stack.size > 1) { back() }

    SmartEdgeTheme(theme = s.theme, ar = s.ar) {
        when (stack.last()) {
            "left" -> HandleScreen(vm, left = true, onBack = ::back)
            "right" -> HandleScreen(vm, left = false, onBack = ::back)
            "launcher" -> LauncherScreen(vm, ::back)
            "gestures" -> GesturesScreen(vm, ::back)
            "recorder" -> RecorderScreen(vm, ::back)
            "general" -> GeneralScreen(vm, ::back)
            "backup" -> BackupScreen(vm, ::back)
            "permissions" -> PermissionsScreen(::back)
            "help" -> HelpScreen(::back)
            else -> HomeScreen(vm, ::go)
        }
    }
}