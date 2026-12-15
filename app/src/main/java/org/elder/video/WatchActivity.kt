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
    private lateinit var seeking: Seeking
    private var lastSaved = 0L
    private val handler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var clips = emptyList<Clip>()
    private var index = -1
    private var full = false
    private var resume = true
    private val tick = object : Runnable {
        override fun run() {
            val p = player ?: return
            seeking.update()
            if (p.isPlaying && SystemClock.elapsedRealtime() - lastSaved >= 5000) save()
            handler.postDelayed(this,500)
        }
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val root = FrameLayout(this)
        video = PlayerView(this).apply {
            useController = false
            isFocusable = false
            setBackgroundColor(Color.BLACK)
        }
        root.addView(video,-1,-1)
        val top = line(false).apply {
            setPadding(gutter,dp(7),gutter,dp(16))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xf2090d15.toInt(),0xbb090d15.toInt(),0))
        }
        top.addView(action("返回") { finish() })
        title = label("正在打开…",22).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        top.cell(title)
        top.addView(action("全屏") { setFull(true) })
        root.addView(top,-1,-2)

        play = action("播放") {
            val p = player ?: return@action
            if (p.playerError != null) open()
            else if (p.playWhenReady && p.playbackState != Player.STATE_ENDED) p.pause()
            else {
                if (p.playbackState == Player.STATE_ENDED) p.seekTo(0)
                p.play()
            }
        }.apply { primary() }
        val panel = line().apply {
            setPadding(gutter,dp(4),gutter,dp(8))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(0xff090d15.toInt(),0xe5090d15.toInt(),0))
        }
        time = label("")
        val timeline = SeekBar(this).apply {
            minimumHeight = dp(56)
            contentDescription = "播放进度，左右拖动调整时间"
            progressTintList = android.content.res.ColorStateList.valueOf(accent)
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            isEnabled = false
        }
        val hint = label("",24).apply {
            background = shape(0xed09111d.toInt())
            setPadding(dp(22),dp(10),dp(22),dp(10))
            visibility = View.GONE
        }
        root.addView(hint,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
        seeking = Seeking(video,timeline,time,hint,{ player },::save)
        panel.addView(line(false).apply {
            cell(timeline)
            addView(time)
        })
        val buttons = line(false)
        val compact = resources.configuration.screenWidthDp < 570
        val actions = listOf(
            action("上一集") { change(-1) },
            action(if (compact) "快退" else "快退10秒") { player?.seekBack() },
            play,
            action(if (compact) "快进" else "快进10秒") { player?.seekForward() },
            action("下一集") { change(1) }
        )
        actions.forEach { button ->
            button.setPadding(dp(3),dp(4),dp(3),dp(4))
            buttons.cell(button)
        }
        panel.addView(buttons)
        root.addView(panel,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
        val leave = action("退出全屏") { setFull(false) }.apply {
            background = surface(0xb3090d15.toInt())
        }
        root.addView(leave,FrameLayout.LayoutParams(-2,-2,Gravity.END or Gravity.TOP).apply {
            setMargins(gutter,dp(8),gutter,0)
        })
        fullscreen = { value ->
            full = value
            top.visibility = if (value) View.GONE else View.VISIBLE
            panel.visibility = top.visibility
            leave.visibility = if (value) View.VISIBLE else View.GONE
            window.decorView.systemUiVisibility = if (value) View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY else 0
            if (value) leave.requestFocus() else play.requestFocus()
        }
        video.setOnClickListener { setFull(!full) }
        page(root)
        setFull(false)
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
    override fun onKeyDown(keyCode:Int, event:KeyEvent):Boolean {
        val p = player ?: return super.onKeyDown(keyCode,event)
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> play.performClick()
            KeyEvent.KEYCODE_MEDIA_PAUSE -> p.pause()
            KeyEvent.KEYCODE_MEDIA_PLAY -> p.play()
            KeyEvent.KEYCODE_MEDIA_REWIND -> p.seekBack()
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> p.seekForward()
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> change(-1)
            KeyEvent.KEYCODE_MEDIA_NEXT -> change(1)
            else -> return super.onKeyDown(keyCode,event)
        }
        return true
    }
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
        seeking.cancel()
        title.text = item.name
        p.setMediaItem(MediaItem.fromUri(item.uri),history.getLong(item.key,0))
        history.edit().putLong("recent",item.id).apply()
        p.prepare()
        p.playWhenReady = resume
    }
    private fun save() {
        val item = clips.getOrNull(index) ?: return
        val p = player ?: return
        if (p.playerError == null && p.currentMediaItem != null) {
            val pos = if (p.playbackState == Player.STATE_ENDED) 0 else bookmark(p.currentPosition,p.duration)
            lastSaved = SystemClock.elapsedRealtime()
            history.edit().putLong(item.key,pos).putLong("time:"+item.key,System.currentTimeMillis()).apply()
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
        seeking.update()
        video.keepScreenOn = p.isPlaying
        play.text = when {
            p.playerError != null -> "重试"
            p.playbackState == Player.STATE_ENDED -> "重播"
            p.playWhenReady -> "暂停"
            else -> "播放"
        }
        if (p.playbackState == Player.STATE_ENDED || !p.playWhenReady ||
            events.contains(Player.EVENT_POSITION_DISCONTINUITY)) save()
    }
    override fun onPlayerError(error: PlaybackException) {
        setFull(false)
        title.text = "无法播放，请换一个视频"
    }
    override fun onStop() {
        seeking.cancel()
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
