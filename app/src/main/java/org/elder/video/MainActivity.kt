package org.elder.video

import android.Manifest.permission.*
import android.content.Intent
import android.content.pm.PackageManager
import android.os.*
import android.provider.MediaStore
import android.text.format.Formatter
import android.util.Size
import android.view.*
import android.widget.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors

class MainActivity : Screen() {
    private val scanner = Executors.newSingleThreadExecutor()
    private val covers = Executors.newFixedThreadPool(2)
    private var generation = 0
    private var list: ListView? = null
    private val permission get() = if (Build.VERSION.SDK_INT >= 33) READ_MEDIA_VIDEO else READ_EXTERNAL_STORAGE
    private fun granted(p:String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun ask() {
        requestPermissions(if (Build.VERSION.SDK_INT >= 34)
            arrayOf(permission, READ_MEDIA_VISUAL_USER_SELECTED) else arrayOf(permission),1)
    }
    override fun onResume() {
        super.onResume()
        show()
    }
    override fun onRequestPermissionsResult(code:Int, names:Array<out String>, results:IntArray) {
        super.onRequestPermissionsResult(code,names,results)
        show()
    }
    private fun show() {
        val version = ++generation
        val old = list?.firstVisiblePosition ?: 0
        val root = line()
        page(root)
        root.addView(label("我的视频",28))
        root.addView(line(false).apply {
            cell(action("刷新") { show() })
            cell(action("设置") { startActivity(Intent(context, SettingsActivity::class.java)) })
            cell(action("退出") { onBackPressed() })
        })
        if (!granted(permission)) {
            val partial = Build.VERSION.SDK_INT >= 34 && granted(READ_MEDIA_VISUAL_USER_SELECTED)
            root.addView(action(if (partial) "选择更多视频" else "允许读取本机视频") { ask() })
            if (!partial) {
                root.addView(label("只在手机上播放，不会上传。若没有出现授权提示，请在系统设置里允许读取视频。"))
                root.addView(action("打开系统设置") {
                    startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:$packageName")))
                })
                return
            }
        }
        val status = label("正在查找视频…")
        root.addView(status)
        val folder = prefs.getString("folder","").orEmpty()
        scanner.execute {
            val result = runCatching { library(readClips(),folder) }
            runOnUiThread {
                if (version != generation) return@runOnUiThread
                val clips = result.getOrNull()
                when {
                    clips == null -> status.text = "读不到视频，请检查权限后刷新。"
                    clips.isEmpty() -> {
                        status.text = "没有找到视频。请把视频放到手机的 Movies 文件夹，稍后刷新。"
                        if (folder.isNotEmpty()) root.addView(action("查看全部文件夹") {
                            prefs.edit().remove("folder").apply()
                            show()
                        })
                    }
                    else -> {
                        root.removeView(status)
                        list = ListView(this).apply {
                            divider = null
                            dividerHeight = dp(10)
                            setPadding(dp(10),dp(8),dp(10),dp(12))
                            adapter = Cards(clips,version)
                            setSelection(old.coerceAtMost(clips.lastIndex))
                            setOnItemClickListener { _,_,pos,_ ->
                                startActivity(Intent(context,WatchActivity::class.java)
                                    .putExtra("id",clips[pos].id).putExtra("folder",clips[pos].folder))
                            }
                        }
                        root.addView(list)
                    }
                }
            }
        }
    }
    inner class Cards(val items:List<Clip>, val version:Int) : BaseAdapter() {
        val date = SimpleDateFormat("yyyy年M月d日", Locale.CHINA)
        override fun getCount() = items.size
        override fun getItem(position:Int) = items[position]
        override fun getItemId(position:Int) = items[position].id
        override fun getView(position:Int, recycled:View?, parent:ViewGroup):View {
            val item = items[position]
            val row = line()
            if (items.getOrNull(position-1)?.folder != item.folder) row.addView(label(item.folder,22))
            val card = line().apply {
                background = surface(android.graphics.Color.WHITE)
                setPadding(dp(6),dp(8),dp(6),dp(8))
            }
            row.addView(card)
            val picture = ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            card.addView(line(false).apply {
                addView(picture,dp(if (resources.configuration.screenWidthDp >= 600) 172 else 88),dp(86))
                cell(label(item.name,22))
            })
            val length = if (item.duration > 0) clock(item.duration) else "时长未知"
            card.addView(label("$length　${Formatter.formatFileSize(this@MainActivity,item.bytes)}　${date.format(Date(item.modified*1000))}"))
            val time = history.getLong(item.key,0)
            card.addView(label(if (time>0) "继续播放　${clock(time)}" else "点击播放",20,green))
            row.addOnAttachStateChangeListener(object: View.OnAttachStateChangeListener {
                override fun onViewDetachedFromWindow(v:View) {}
                override fun onViewAttachedToWindow(v:View) {
                    covers.execute {
                        if (!v.isAttachedToWindow) return@execute
                        val image = runCatching {
                            if (Build.VERSION.SDK_INT >= 29) contentResolver.loadThumbnail(item.uri,Size(360,200),null)
                            else MediaStore.Video.Thumbnails.getThumbnail(contentResolver,item.id,
                                MediaStore.Video.Thumbnails.MINI_KIND,null)
                        }.getOrNull()
                        if (image != null) picture.post {
                            if (version == generation) picture.setImageBitmap(image)
                        }
                    }
                }
            })
            return row
        }
    }
    override fun onBackPressed() = confirm("要退出 $title 吗？","退出") { finish() }
    override fun onDestroy() {
        generation++
        scanner.shutdownNow()
        covers.shutdownNow()
        super.onDestroy()
    }
}
