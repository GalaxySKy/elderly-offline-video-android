package org.elder.video

import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.SeekBar
import android.widget.TextView
import androidx.media3.common.Player
import kotlin.math.abs

/** Preview against a fixed start position. Only seek when the user lets go. */
class Seeking(
    surface: View,
    private val bar: SeekBar,
    private val time: TextView,
    private val hint: TextView,
    private val player: () -> Player?,
    private val save: () -> Unit
) : SeekBar.OnSeekBarChangeListener, View.OnTouchListener {
    private val slop = ViewConfiguration.get(surface.context).scaledTouchSlop
    private var x = 0f
    private var y = 0f
    private var origin = 0L
    private var target: Long? = null
    private var tracking = false
    private var ignore = false
    private var duration = 0L

    init {
        surface.setOnTouchListener(this)
        bar.setOnSeekBarChangeListener(this)
        bar.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_CANCEL) cancel()
            false
        }
    }

    fun update() {
        if (target != null || tracking) return
        val p = player() ?: return
        duration = p.duration
        bar.isEnabled = duration > 0 && p.isCurrentMediaItemSeekable
        bar.max = duration.coerceIn(1,Int.MAX_VALUE.toLong()).toInt()
        bar.keyProgressIncrement = 10_000
        bar.progress = p.currentPosition.coerceIn(0,bar.max.toLong()).toInt()
        time.text = clock(p.currentPosition)+" / "+clock(duration)
    }

    private fun preview(ms: Long) {
        target = ms
        bar.progress = ms.toInt()
        time.text = clock(ms)+" / "+clock(duration)
        hint.text = (if (ms >= origin) "快进  " else "快退  ") + clock(ms)
        hint.visibility = View.VISIBLE
    }

    fun cancel() {
        target = null
        tracking = false
        ignore = true
        hint.visibility = View.GONE
        update()
    }

    private fun finish() {
        val ms = target
        if (ms != null && bar.isEnabled) {
            player()?.seekTo(ms)
            save()
        }
        cancel()
    }

    override fun onStartTrackingTouch(view:SeekBar) {
        origin = player()?.currentPosition ?: 0L
        tracking = true
    }
    override fun onProgressChanged(view:SeekBar, progress:Int, user:Boolean) {
        if (!user || !bar.isEnabled) return
        preview(progress.toLong())
        if (!tracking) finish()
    }
    override fun onStopTrackingTouch(view:SeekBar) = finish()

    override fun onTouch(view:View, event:MotionEvent):Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                x = event.x
                y = event.y
                origin = player()?.currentPosition ?: 0L
                ignore = tracking
            }
            MotionEvent.ACTION_MOVE -> if (!ignore) {
                val dx = event.x - x
                val dy = event.y - y
                if (target == null && abs(dy) > slop && abs(dy) >= abs(dx)) ignore = true
                else if (target != null || abs(dx) > slop) {
                    if (bar.isEnabled) preview(swipeTime(origin,duration,dx.toDouble()/view.width.coerceAtLeast(1)))
                    else ignore = true
                }
            }
            MotionEvent.ACTION_UP -> if (!ignore) {
                if (target == null) view.performClick() else finish()
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> cancel()
        }
        return true
    }
}
