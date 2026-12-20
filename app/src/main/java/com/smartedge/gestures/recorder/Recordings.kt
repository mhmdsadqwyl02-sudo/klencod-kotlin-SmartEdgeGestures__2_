package com.smartedge.gestures.recorder

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

data class Rec(val name: String, val uri: Uri, val path: String?, val size: Long, val dateSec: Long)

object Recordings {
    const val ACTION_SAVED = "com.smartedge.gestures.REC_SAVED"

    fun list(c: Context): List<Rec> = try {
        if (Build.VERSION.SDK_INT >= 29) listMediaStore(c) else listFiles(c)
    } catch (_: Throwable) { emptyList() }

    private fun listMediaStore(c: Context): List<Rec> {
        val out = mutableListOf<Rec>()
        val proj = arrayOf(
            MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.SIZE, MediaStore.Video.Media.DATE_ADDED
        )
        c.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, proj,
            "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?", arrayOf("Movies/SmartEdge%"),
            "${MediaStore.Video.Media.DATE_ADDED} DESC"
        )?.use { cur ->
            while (cur.moveToNext()) {
                val id = cur.getLong(0)
                out += Rec(cur.getString(1) ?: "video.mp4",
                    ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id),
                    null, cur.getLong(2), cur.getLong(3))
            }
        }
        return out
    }

    private fun listFiles(c: Context): List<Rec> {
        val dir = c.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: return emptyList()
        return (dir.listFiles { f -> f.extension.equals("mp4", true) } ?: emptyArray())
            .sortedByDescending { it.lastModified() }
            .map { Rec(it.name, fileUri(c, it), it.absolutePath, it.length(), it.lastModified() / 1000) }
    }

    private fun fileUri(c: Context, f: File): Uri = FileProvider.getUriForFile(c, "${c.packageName}.files", f)

    fun open(c: Context, r: Rec) {
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(r.uri, "video/mp4")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try { c.startActivity(i) } catch (_: Throwable) {}
    }

    fun share(c: Context, r: Rec) {
        val i = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, r.uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { c.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
    }

    fun delete(c: Context, r: Rec): Boolean = try {
        if (r.path != null) File(r.path).delete() else c.contentResolver.delete(r.uri, null, null) > 0
    } catch (_: Throwable) { false }
}
