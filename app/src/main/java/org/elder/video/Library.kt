package org.elder.video

import java.util.Locale

data class Clip(val id: Long, val folder: String, val name: String, val duration: Long,
                val bytes: Long, val modified: Long) {
    val key get() = "$id:$bytes:$modified"
}

private val ignored = setOf("android","system","cache","caches","temp","tmp","lost.dir","thumbnails")
fun visible(folder: String, name: String): Boolean =
    !name.startsWith('.') && name.substringAfterLast('.', "").lowercase() in
        setOf("mp4","mkv","avi","mov","webm","m4v","3gp","ts","mpeg","mpg") &&
        folder.lowercase().split('/').none { it.startsWith('.') || it in ignored }

fun clock(ms: Long): String {
    if (ms < 0) return "未知"
    val seconds = ms / 1000
    return String.format(Locale.ROOT, "%d:%02d:%02d", seconds/3600, seconds/60%60, seconds%60)
}

fun bookmark(position: Long, duration: Long): Long =
    if (position <= 0 || duration > 0 && position >= duration) 0 else position

fun featuredClip(items: List<Clip>, recent: Long, progress: (Clip) -> Long): Clip =
    items.firstOrNull { it.id == recent && progress(it) > 0 }
        ?: items.firstOrNull { progress(it) > 0 }
        ?: items.first()

fun library(items: List<Clip>, folder: String) = items
    .filter { (folder.isEmpty() || folder == it.folder) && visible(it.folder,it.name) }
    .sortedWith(compareBy<Clip> { it.folder }.thenBy { it.name.lowercase() })
