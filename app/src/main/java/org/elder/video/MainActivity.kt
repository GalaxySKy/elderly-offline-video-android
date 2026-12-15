package org.elder.video

import android.Manifest.permission.*
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.text.format.Formatter
import android.view.*
import android.widget.*
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors

class MainActivity : Screen() {
    private val scanner = Executors.newSingleThreadExecutor()
    private val covers by lazy { Covers(applicationContext) }
    private val date = SimpleDateFormat("yyyy.MM.dd", Locale.CHINA)
    private var generation = 0
    private var selected: Long? = null
    private var activeFolder: String? = null
    private var defaultFolder: String? = null
    private var folders = emptyMap<String,String>()
    private var libraryView: RecyclerView? = null
    private val permission get() = if (Build.VERSION.SDK_INT >= 33) READ_MEDIA_VIDEO else READ_EXTERNAL_STORAGE
    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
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
        val partial = !granted(permission) && Build.VERSION.SDK_INT >= 34 && granted(READ_MEDIA_VISUAL_USER_SELECTED)
        if (!granted(permission) && !partial) {
            libraryView = null
            message("打开本机视频","允许读取视频后，就能在这里观看。视频只留在本机。",
                action("允许读取视频") { ask() },
                action("系统设置") {
                    startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:$packageName")))
                })
            return
        }
        if (libraryView == null) page(label("正在查找视频…",22).apply { gravity = Gravity.CENTER })
        val dir = prefs.getString("folder","").orEmpty()
        scanner.execute {
            val result = runCatching { readClips() }
            runOnUiThread {
                if (version != generation || isFinishing) return@runOnUiThread
                val all = result.getOrNull()
                if (all.isNullOrEmpty()) {
                    libraryView = null
                    val extra = if (dir.isNotEmpty()) action("显示全部") {
                        prefs.edit().remove("folder").apply()
                        show()
                    } else if (partial) action("选择视频") { ask() } else null
                    message(if (all == null) "暂时读不到视频" else "还没有视频",
                        if (all == null) "请检查视频权限，然后重试。" else "请把视频放入手机的 Movies 文件夹，然后刷新。",
                        action("刷新视频") { show() },extra)
                    return@runOnUiThread
                }
                if (defaultFolder != dir) activeFolder = dir
                defaultFolder = dir
                folders = folderNames(all.map { it.folder }.distinct())
                if (activeFolder !in folders) activeFolder = ""
                display(all,partial)
            }
        }
    }
    private fun display(all:List<Clip>, partial:Boolean) {
        val items = if (activeFolder.isNullOrEmpty()) all else all.filter { it.folder == activeFolder }
        val groups = items.groupBy { it.folder }.values.toList()
        val featured = featuredClip(items, history.getLong("recent",-1),
            { history.getLong("time:"+it.key,0) }) { history.getLong(it.key,0) }
        val restore = selected
        selected = null
        val row = groups.indexOfFirst { group -> group.any { it.id == restore } }
        val feed = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(context)
            adapter = Shelves(featured,groups,partial,restore,all)
            if (row >= 0) scrollToPosition(row+1)
        }
        libraryView = feed
        page(feed)
    }
    private fun bar(all:List<Clip>? = null, partial:Boolean = false) = line(false).apply {
        setPadding(gutter,dp(2),gutter,dp(2))
        addView(ImageView(context).apply { setImageResource(R.drawable.icon) },dp(30),dp(30))
        if (all == null) cell(label("ABplayer",22))
        else {
            if (resources.configuration.screenWidthDp >= 840) addView(label("ABplayer",22))
            val tabs = line(false)
            val scroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                addView(tabs)
            }
            cell(scroll)
            for ((path,name) in mapOf("" to "全部") + folders) {
                val tab = action(name) {
                    if (activeFolder != path) {
                        activeFolder = path
                        display(all,partial)
                    }
                }.apply {
                    maxLines = 1
                    maxWidth = dp(206)
                    ellipsize = TextUtils.TruncateAt.MIDDLE
                    isSelected = path == activeFolder
                    if (isSelected) primary() else background = surface(0xb0202836.toInt(),28)
                }
                tabs.addView(tab,LinearLayout.LayoutParams(-2,-2).apply { marginStart = dp(7) })
                if (tab.isSelected) scroll.post { scroll.scrollTo((tab.right-scroll.width).coerceAtLeast(0),0) }
            }
        }
        fun nav(name:String, click:()->Unit) {
            addView(action(name, click).apply { background = surface(Color.TRANSPARENT) })
        }
        if (all != null) nav("刷新") { show() }
        nav("设置") { startActivity(Intent(context, SettingsActivity::class.java)) }
        nav("退出") { onBackPressed() }
    }
    private fun message(title:String, detail:String, main:Button, other:Button?) {
        val body = line().apply {
            background = GradientDrawable(GradientDrawable.Orientation.TR_BL,
                intArrayOf(0xff193e66.toInt(),night,night))
            addView(bar())
            val pad = gutter
            addView(line().apply {
                setPadding(pad,dp(25),pad,dp(28))
                addView(label(title,32))
                addView(label(detail,18,muted))
                addView(Space(context),1,dp(18))
                addView(line(false).apply {
                    main.primary()
                    addView(main)
                    if (other != null) {
                        addView(Space(context),dp(12),1)
                        addView(other)
                    }
                })
            })
        }
        page(ScrollView(this).apply { isFillViewport = true; addView(body) })
    }
    private fun watch(item:Clip, fromShelf:Boolean = false) {
        selected = if (fromShelf) item.id else null
        startActivity(Intent(this,WatchActivity::class.java)
            .putExtra("id",item.id).putExtra("folder",item.folder))
    }
    private fun metadata(item:Clip) = listOf(
        if (item.duration > 0) clock(item.duration) else "时长未知",
        Formatter.formatFileSize(this,item.bytes), date.format(Date(item.modified*1000))
    ).joinToString("  ·  ")

    private fun hero(item:Clip, partial:Boolean, all:List<Clip>): View {
        val pos = history.getLong(item.key,0)
        val frame = FrameLayout(this)
        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xff244870.toInt())
        }
        covers.load(image,item,true)
        frame.addView(image,FrameLayout.LayoutParams(-1,-1).apply { leftMargin = resources.displayMetrics.widthPixels/4 })
        fun shade(direction:GradientDrawable.Orientation, vararg colors:Int) {
            frame.addView(View(this).apply { background = GradientDrawable(direction,colors) },-1,-1)
        }
        shade(GradientDrawable.Orientation.LEFT_RIGHT,night,night,0xb0090d15.toInt(),0x22090d15)
        shade(GradientDrawable.Orientation.TOP_BOTTOM,0xe5090d15.toInt(),0,0,night)
        val compact = resources.configuration.screenHeightDp <= 410 && size(18) * resources.configuration.fontScale < 22
        frame.addView(line().apply {
            minimumHeight = if (compact) dp(148) else
                dp((resources.configuration.screenHeightDp * .53f).toInt().coerceIn(196,420))
            addView(bar(all,partial))
            addView(Space(context),LinearLayout.LayoutParams(-1,0,1f))
            addView(line().apply {
                setPadding(gutter,0,gutter,dp(6))
                val heading = label(item.name.substringBeforeLast('.'),if (compact) 24 else 30).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
                val info = label(metadata(item),18,muted).apply { maxLines = 2 }
                if (compact) addView(line(false).apply {
                    cell(heading,1.1f)
                    cell(info,1.4f)
                }) else {
                    addView(heading)
                    addView(info)
                }
                addView(line(false).apply {
                    addView(action(if (pos>0) "▶  继续播放  "+clock(pos) else "▶  立即播放") {
                        watch(item)
                    }.apply {
                        primary()
                        setPadding(dp(20),dp(4),dp(20),dp(4))
                        setOnFocusChangeListener { _, focused ->
                            if (focused) libraryView?.smoothScrollToPosition(0)
                        }
                        post { if (!isInTouchMode && libraryView?.hasFocus() == false) requestFocus() }
                    })
                    if (partial) addView(action("选择更多视频") { ask() })
                })
            })
        },-1,-2)
        return frame
    }
    private class Holder(view:View) : RecyclerView.ViewHolder(view)
    private inner class Shelves(val feature:Clip, val groups:List<List<Clip>>, val partial:Boolean,
                                val restore:Long?, val all:List<Clip>) : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = groups.size+1
        override fun getItemViewType(position:Int) = if (position == 0) 0 else 1
        override fun onCreateViewHolder(parent:ViewGroup,type:Int):Holder {
            val view = if (type==0) hero(feature,partial,all) else line().apply {
                addView(label("",22).apply {
                    setPadding(gutter,dp(7),gutter,dp(6))
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.START
                })
                addView(RecyclerView(context).apply {
                    layoutManager = LinearLayoutManager(context,RecyclerView.HORIZONTAL,false)
                    clipToPadding = false
                    setPadding(gutter-dp(4),0,gutter,dp(8))
                    isNestedScrollingEnabled = false
                },-1,-2)
            }
            view.layoutParams = RecyclerView.LayoutParams(-1,-2)
            return Holder(view)
        }
        override fun onBindViewHolder(holder:Holder,position:Int) {
            if (position==0) return
            val group = groups[position-1]
            val box = holder.itemView as LinearLayout
            (box.getChildAt(0) as TextView).text = "${folders[group.first().folder]}  ·  ${group.size} 部"
            val rail = box.getChildAt(1) as RecyclerView
            rail.adapter = Cards(group)
            val index = group.indexOfFirst { it.id == restore }
            (rail.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(index.coerceAtLeast(0),0)
            if (index >= 0) rail.post {
                if (!rail.isInTouchMode) rail.findViewHolderForAdapterPosition(index)?.itemView?.requestFocus()
            }
        }
    }
    private inner class Cards(val items:List<Clip>) : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = items.size
        override fun onCreateViewHolder(parent:ViewGroup,type:Int):Holder {
            val width = dp((resources.configuration.screenWidthDp * .31f).toInt().coerceIn(186,340))
            return Holder(line().apply {
                layoutParams = RecyclerView.LayoutParams(width,-2).apply { marginEnd = dp(8) }
                setPadding(dp(4),dp(4),dp(4),dp(4))
                isFocusable = true
                background = surface(Color.TRANSPARENT,16)
                addView(FrameLayout(context).apply {
                    background = shape(panelColor,12)
                    clipToOutline = true
                    addView(ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP },-1,-1)
                    addView(label("").apply {
                        background = shape(0xd9000000.toInt(),6)
                    },FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM or Gravity.END).apply {
                        setMargins(0,0,dp(6),dp(8))
                    })
                    addView(ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal).apply {
                        max = 1000
                        progressTintList = android.content.res.ColorStateList.valueOf(accent)
                    },FrameLayout.LayoutParams(-1,dp(8),Gravity.BOTTOM))
                },-1,(width-dp(8))*9/16)
                addView(label("",22).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                addView(label("",18,muted).apply { maxLines = 2 })
            })
        }
        override fun onBindViewHolder(holder:Holder,position:Int) {
            val item = items[position]
            val card = holder.itemView as LinearLayout
            val frame = card.getChildAt(0) as FrameLayout
            covers.load(frame.getChildAt(0) as ImageView,item)
            val pos = history.getLong(item.key,0)
            (frame.getChildAt(1) as TextView).text = when {
                pos > 0 -> "看到 "+clock(pos)
                item.duration > 0 -> clock(item.duration)
                else -> "时长未知"
            }
            (frame.getChildAt(2) as ProgressBar).apply {
                visibility = if (pos>0 && item.duration>0) View.VISIBLE else View.GONE
                progress = (pos*1000/item.duration.coerceAtLeast(1)).toInt()
            }
            (card.getChildAt(1) as TextView).text = item.name
            (card.getChildAt(2) as TextView).text = metadata(item).substringAfter("  ·  ")
            card.contentDescription = item.name+"，"+metadata(item)+if (pos>0) "，继续播放 "+clock(pos) else "，播放"
            card.setOnClickListener { watch(item,true) }
        }
    }
    override fun onBackPressed() = confirm("要退出 $title 吗？","退出") { finish() }
    override fun onDestroy() {
        generation++
        scanner.shutdownNow()
        covers.close()
        super.onDestroy()
    }
}
