package com.smartedge.gestures.recorder

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * "Screen Recorder" tile for the native Quick Settings panel (API 24+).
 * Android never lets an app add a tile automatically: the user must add it
 * manually from the panel's edit (pencil) menu. See README.
 *
 * Tapping the tile opens the setup dialog (audio + countdown). Recording only
 * starts after the user taps Record AND accepts the system consent dialog.
 */
class RecorderTileService : TileService() {

    override fun onStartListening() {
        qsTile?.apply {
            state = if (ScreenRecorderService.isRecording) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        if (ScreenRecorderService.isRecording) {
            startService(Intent(this, ScreenRecorderService::class.java).setAction(ScreenRecorderService.ACTION_STOP))
            return
        }
        val i = Intent(this, RecordSetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val pi = PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE)
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(i)
        }
    }
}
