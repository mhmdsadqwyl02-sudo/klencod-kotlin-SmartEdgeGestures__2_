package com.smartedge.gestures

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.smartedge.gestures.data.HandleCfg
import com.smartedge.gestures.data.Settings
import com.smartedge.gestures.data.SettingsStore

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    var s by mutableStateOf(SettingsStore.load(app))
        private set

    fun update(f: (Settings) -> Settings) {
        s = f(s)
        SettingsStore.save(getApplication(), s)
    }

    fun replace(n: Settings) = update { n }

    /** Edits one handle; when "unify" is on the same edit is applied to the other one (colour stays separate). */
    fun handle(left: Boolean, f: (HandleCfg) -> HandleCfg) = update { st ->
        val me = f(if (left) st.left else st.right)
        if (st.unify) {
            val other = if (left) st.right else st.left
            val synced = me.copy(color = other.color)
            if (left) st.copy(left = me, right = synced) else st.copy(right = me, left = synced)
        } else {
            if (left) st.copy(left = me) else st.copy(right = me)
        }
    }
}
