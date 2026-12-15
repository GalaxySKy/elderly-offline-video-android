package org.elder.video

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.widget.ImageView
import java.util.concurrent.Executors

/** Small memory-only cache. A recycled card cannot receive an older request's bitmap. */
class Covers(private val context: Context) {
    private val workers = Executors.newFixedThreadPool(2)
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    fun load(view: ImageView, clip: Clip, large: Boolean = false) {
        val key = clip.key + large
        view.tag = key
        val hit = cache.get(key)
        view.setImageBitmap(hit)
        if (hit != null || workers.isShutdown) return
        workers.execute {
            val bitmap = runCatching {
                if (Build.VERSION.SDK_INT >= 29) {
                    val size = if (large) Size(1280,720) else Size(480,270)
                    context.contentResolver.loadThumbnail(clip.uri,size,null)
                } else {
                    MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver,clip.id,
                        MediaStore.Video.Thumbnails.MINI_KIND,null)
                }
            }.getOrNull() ?: return@execute
            cache.put(key,bitmap)
            view.post { if (view.tag == key) view.setImageBitmap(bitmap) }
        }
    }
    fun close() {
        workers.shutdownNow()
        cache.evictAll()
    }
}
