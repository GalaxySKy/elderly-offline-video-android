package org.elder.video

import android.os.Bundle
import android.widget.*

class SettingsActivity : Screen() {
    private var folders = listOf("")
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        render()
        Thread {
            val found = runCatching { readClips().map { it.folder }.distinct() }.getOrDefault(emptyList())
            runOnUiThread { folders = listOf("") + found }
        }.start()
    }
    private fun render() {
        val box = line()
        box.addView(line(false).apply {
            cell(label("设置",26))
            cell(action("返回") { finish() })
        })
        fun options(key:String,title:String,values:List<Float>,names:List<String>) {
            val current = prefs.getFloat(key,1f)
            box.addView(label(title+"　"+names[values.indexOf(current).coerceAtLeast(0)],22))
            box.addView(line(false).apply {
                values.forEachIndexed { index,value ->
                    cell(action(names[index]) {
                        prefs.edit().putFloat(key,value).apply()
                        render()
                    }.apply { isSelected = value == current
                        if (isSelected) background = surface(ink) })
                }
            })
        }
        options("scale","字体大小",listOf(1f,1.2f,1.4f),listOf("标准","大字","特大"))
        options("speed","播放速度",listOf(.75f,1f,1.25f),listOf("慢一点","正常","快一点"))
        fun slider(key:String,title:String,default:Int) {
            val caption = label(title,22)
            box.addView(caption)
            box.addView(SeekBar(this).apply {
                contentDescription = title
                minimumHeight = dp(56)
                max = 100
                progress = prefs.getInt(key,default)
                fun display() { caption.text = title+"　"+if (key=="light" && progress==0) "跟随手机" else "$progress%" }
                display()
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar:SeekBar,n:Int,user:Boolean) {
                        if (user) prefs.edit().putInt(key,n).apply()
                        display()
                    }
                    override fun onStartTrackingTouch(bar:SeekBar) {}
                    override fun onStopTrackingTouch(bar:SeekBar) {}
                })
            },-1,dp(60))
        }
        slider("light","播放亮度",0)
        slider("sound","播放音量",100)
        val dir = prefs.getString("folder","").orEmpty().ifBlank { "全部文件夹" }
        box.addView(action("默认视频目录　$dir") {
            val choices = line()
            choices.addView(action("返回设置") { render() })
            folders.forEach { folder ->
                choices.addView(action(folder.ifBlank { "全部文件夹" }) {
                    prefs.edit().putString("folder",folder).apply()
                    render()
                })
            }
            page(ScrollView(this).apply { addView(choices) })
        })
        box.addView(Space(this),-1,dp(12))
        box.addView(action("清空观看记录") {
            confirm("清空全部观看记录？视频会保留。","清空") {
                history.edit().clear().apply()
                Toast.makeText(this,"观看记录已清空",Toast.LENGTH_SHORT).show()
            }
        })
        page(ScrollView(this).apply { addView(box) })
    }
}
