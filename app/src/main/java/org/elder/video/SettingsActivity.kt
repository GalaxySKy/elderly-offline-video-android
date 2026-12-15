package org.elder.video

import android.os.Bundle
import android.view.Gravity
import android.widget.*

class SettingsActivity : Screen() {
    private var folders = listOf("")
    private var choosing = false
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        render()
        Thread {
            val found = runCatching { readClips().map { it.folder }.distinct() }.getOrDefault(emptyList())
            runOnUiThread {
                folders = listOf("") + found
                if (choosing && !isDestroyed) choose()
            }
        }.start()
    }

    override fun onBackPressed() {
        if (choosing) render() else finish()
    }

    private fun header(name:String) = line(false).apply {
        setPadding(gutter,dp(4),gutter,dp(4))
        cell(label(name,26))
        addView(action("返回") { onBackPressed() })
    }

    private fun choose() {
        choosing = true
        val root = line()
        root.addView(header("默认视频目录"))
        val choices = line().apply { setPadding(gutter,0,gutter,dp(12)) }
        folders.forEach { folder ->
            choices.addView(action(folder.ifBlank { "全部文件夹" }) {
                prefs.edit().putString("folder",folder).apply()
                render()
            }.apply { if (folder == prefs.getString("folder","")) primary() })
            choices.addView(Space(this),1,dp(8))
        }
        root.addView(ScrollView(this).apply { addView(choices) })
        page(root)
    }

    private fun render() {
        choosing = false
        val root = line()
        root.addView(header("设置"))
        val box = line().apply { setPadding(gutter,dp(3),gutter,dp(14)) }
        val wide = resources.configuration.screenWidthDp >= 620
        val left = line()
        val right = line()
        if (wide) box.addView(line(false).apply {
            gravity = Gravity.TOP
            cell(left)
            addView(Space(context),dp(14),1)
            cell(right)
        }) else {
            box.addView(left)
            box.addView(right)
        }
        fun options(key:String,title:String,values:List<Float>,names:List<String>) {
            val current = prefs.getFloat(key,1f)
            left.addView(label(title,22))
            left.addView(line(false).apply {
                values.forEachIndexed { index,value ->
                    cell(action(names[index]) {
                        prefs.edit().putFloat(key,value).apply()
                        render()
                    }.apply {
                        isSelected = value == current
                        if (isSelected) primary()
                    })
                }
            })
        }
        options("scale","字体大小",listOf(1f,1.2f,1.4f),listOf("标准","大字","特大"))
        options("speed","播放速度",listOf(.75f,1f,1.25f),listOf("慢速","正常","快速"))
        fun slider(key:String,title:String,default:Int) {
            val caption = label(title,22)
            right.addView(caption)
            right.addView(SeekBar(this).apply {
                contentDescription = title
                max = 100
                progress = prefs.getInt(key,default)
                fun display() { caption.text = title+"  "+if (key=="light" && progress==0) "自动" else "$progress%" }
                display()
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar:SeekBar,n:Int,user:Boolean) {
                        if (user) prefs.edit().putInt(key,n).apply()
                        display()
                    }
                    override fun onStartTrackingTouch(bar:SeekBar) {}
                    override fun onStopTrackingTouch(bar:SeekBar) {}
                })
            },-1,dp(62))
        }
        slider("light","播放亮度",0)
        slider("sound","播放音量",100)
        val dir = prefs.getString("folder","").orEmpty().ifBlank { "全部文件夹" }
        box.addView(Space(this),1,dp(10))
        box.addView(line(false).apply {
            cell(action("默认视频目录　$dir") { choose() },1.6f)
            cell(action("清空观看记录") {
                confirm("清空全部观看记录？视频会保留。","清空") {
                    history.edit().clear().apply()
                    Toast.makeText(this@SettingsActivity,"观看记录已清空",Toast.LENGTH_SHORT).show()
                }
            })
        })
        root.addView(ScrollView(this).apply { addView(box) })
        page(root)
    }
}
