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

/** A full-width swipe covers at most two minutes. The time bar covers the whole file. */
fun swipeTime(start: Long, duration: Long, fraction: Double): Long {
    if (duration <= 0) return start
    return (start + (duration.coerceAtMost(120_000L) * fraction).toLong()).coerceIn(0,duration)
}

fun folderNames(paths: List<String>): Map<String,String> {
    val counts = paths.groupingBy { it.substringAfterLast('/') }.eachCount()
    return paths.associateWith { path ->
        val short = path.substringAfterLast('/')
        if (counts[short] == 1) short else path
    }
}

fun featuredClip(items: List<Clip>, recent: Long, updated: (Clip) -> Long = { 0 }, progress: (Clip) -> Long): Clip =
    items.firstOrNull { it.id == recent && progress(it) > 0 }
        ?: items.asSequence().filter { progress(it) > 0 }.maxByOrNull(updated)
        ?: items.first()

fun library(items: List<Clip>, folder: String) = items
    .filter { (folder.isEmpty() || folder == it.folder) && visible(it.folder,it.name) }
    .sortedWith(compareBy<Clip> { it.folder }.thenBy { it.name.lowercase() })
