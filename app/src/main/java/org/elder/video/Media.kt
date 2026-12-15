package org.elder.video

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore.Video.Media as Video

val Clip.uri get() = ContentUris.withAppendedId(Video.EXTERNAL_CONTENT_URI, id)

fun Context.readClips(): List<Clip> {
    val modern = Build.VERSION.SDK_INT >= 29
    val fields = arrayOf(Video._ID, if (modern) Video.RELATIVE_PATH else Video.DATA,
        Video.DISPLAY_NAME, Video.DURATION, Video.SIZE, Video.DATE_MODIFIED)
    val items = mutableListOf<Clip>()
    val cursor = contentResolver.query(Video.EXTERNAL_CONTENT_URI, fields, null, null, null)
        ?: error("媒体库不可用")
    cursor.use {
        while (it.moveToNext()) {
            runCatching {
                val path = it.getString(1).orEmpty()
                val folder = if (modern) path.trim('/') else path.substringBeforeLast('/')
                    .removePrefix("/storage/emulated/0/").trim('/')
                Clip(it.getLong(0), folder.ifBlank { "根目录" }, it.getString(2),
                    it.getLong(3), it.getLong(4), it.getLong(5))
            }.getOrNull()?.let(items::add)
        }
    }
    return library(items, "")
}
