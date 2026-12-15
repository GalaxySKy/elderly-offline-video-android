package org.elder.video

import android.graphics.Color
import android.os.*
import android.view.*
import android.widget.*
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class WatchActivity : Screen(), Player.Listener {
    private lateinit var video: PlayerView
    private lateinit var play: Button
    private lateinit var title: TextView
    private lateinit var time: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var clips = emptyList<Clip>()
    private var index = -1
    private var full = false
    private var resume = true
    private val tick = object : Runnable {
        override fun run() {
            val p = player ?: return
            time.text = clock(p.currentPosition)+" / "+clock(p.duration)
            handler.postDelayed(this,1000)
        }
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val root = line()
        val top = line(false)
        top.cell(action("返回") { finish() })
        title = label("正在打开…",22).apply { maxLines = 2 }
        top.cell(title,2f)
        root.addView(top)
        video = PlayerView(this).apply { useController = false }
        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.BLACK)
        frame.addView(video)
        root.addView(frame, LinearLayout.LayoutParams(-1,0,1f))
        val panel = line()
        time = label("",18)
        panel.addView(time)
        play = action("播放") {
            val p = player ?: return@action
            if (p.playerError != null) open()
            else if (p.playWhenReady && p.playbackState != Player.STATE_ENDED) p.pause()
            else {
                if (p.playbackState == Player.STATE_ENDED) p.seekTo(0)
                p.play()
            }
        }
        panel.addView(line(false).apply {
            cell(action("快退10秒") { player?.seekBack() })
            cell(play)
            cell(action("快进10秒") { player?.seekForward() })
        })
        val controls = ScrollView(this).apply { addView(panel) }
        val leave = action("退出全屏") { setFull(false) }
        frame.addView(leave,FrameLayout.LayoutParams(-2,-2,Gravity.END or Gravity.BOTTOM))
        fun toggle(value:Boolean) {
            full = value
            top.visibility = if (value) View.GONE else View.VISIBLE
            controls.visibility = top.visibility
            leave.visibility = if (value) View.VISIBLE else View.GONE
            window.decorView.systemUiVisibility = if (value) View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY else 0
        }
        fullscreen = ::toggle
        toggle(false)
        panel.addView(line(false).apply {
            cell(action("上一集") { change(-1) })
            cell(action("全屏") { toggle(true) })
            cell(action("下一集") { change(1) })
        })
        root.addView(controls,LinearLayout.LayoutParams(-1,-2))
        root.addOnLayoutChangeListener { _,_,_,_,_,_,_,_,_ ->
            val limit = root.height * 42 / 100
            val h = if (panel.height > limit && limit > 0) limit else -2
            if (controls.layoutParams.height != h) controls.layoutParams = controls.layoutParams.apply { height = h }
        }
        page(root)
        val light = prefs.getInt("light",0)
        if (light > 0) window.attributes = window.attributes.apply { screenBrightness = light.coerceAtLeast(5)/100f }
        val id = state?.getLong("current") ?: intent.getLongExtra("id",-1)
        Thread {
            val items = runCatching { library(readClips(),intent.getStringExtra("folder").orEmpty()) }
                .getOrDefault(emptyList())
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                clips = items
                index = clips.indexOfFirst { it.id == id }
                if (index < 0) title.text = "找不到视频，请返回刷新"
                else open()
            }
        }.start()
    }
    private lateinit var fullscreen:(Boolean)->Unit
    private fun setFull(value:Boolean) = fullscreen(value)
    override fun onBackPressed() { if (full) setFull(false) else finish() }
    override fun onSaveInstanceState(out:Bundle) {
        super.onSaveInstanceState(out)
        out.putLong("current",clips.getOrNull(index)?.id ?: intent.getLongExtra("id",-1))
    }
    override fun onStart() {
        super.onStart()
        player = ExoPlayer.Builder(this).setSeekBackIncrementMs(10000).setSeekForwardIncrementMs(10000)
            .build().apply {
                setAudioAttributes(AudioAttributes.DEFAULT,true)
                setHandleAudioBecomingNoisy(true)
                volume = prefs.getInt("sound",100)/100f
                setPlaybackSpeed(prefs.getFloat("speed",1f))
                addListener(this@WatchActivity)
            }
        video.player = player
        open()
        tick.run()
    }
    private fun open() {
        val item = clips.getOrNull(index) ?: return
        val p = player ?: return
        title.text = item.name
        p.setMediaItem(MediaItem.fromUri(item.uri),history.getLong(item.key,0))
        p.prepare()
        p.playWhenReady = resume
    }
    private fun save() {
        val item = clips.getOrNull(index) ?: return
        val p = player ?: return
        if (p.playerError == null && p.currentMediaItem != null) {
            val pos = if (p.playbackState == Player.STATE_ENDED) 0 else bookmark(p.currentPosition,p.duration)
            history.edit().putLong(item.key,pos).apply()
        }
    }
    private fun change(step:Int) {
        if (index+step !in clips.indices) {
            Toast.makeText(this,if (step<0) "已经是第一集" else "已经是最后一集",Toast.LENGTH_SHORT).show()
            return
        }
        save()
        index += step
        resume = true
        open()
    }
    override fun onEvents(p:Player,events:Player.Events) {
        video.keepScreenOn = p.isPlaying
        play.text = when {
            p.playerError != null -> "重试"
            p.playbackState == Player.STATE_ENDED -> "重播"
            p.playWhenReady -> "暂停"
            else -> "播放"
        }
        if (p.playbackState == Player.STATE_ENDED || !p.playWhenReady) save()
    }
    override fun onPlayerError(error: PlaybackException) {
        setFull(false)
        title.text = "无法播放，请换一个视频"
    }
    override fun onStop() {
        save()
        resume = player?.playWhenReady == true
        handler.removeCallbacks(tick)
        video.player = null
        player?.removeListener(this)
        player?.release()
        player = null
        super.onStop()
    }
}
