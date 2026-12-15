package org.elder.video

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.*
import android.view.Gravity
import android.view.View
import android.widget.*

open class Screen : Activity() {
    val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    val history by lazy { getSharedPreferences("progress", MODE_PRIVATE) }
    val night = Color.rgb(9,13,21)
    val panelColor = Color.rgb(38,46,61)
    val accent = Color.rgb(126,202,255)
    val muted = Color.rgb(208,218,234)
    val gutter get() = dp((resources.configuration.screenWidthDp / 24).coerceIn(16,56))
    fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    fun size(n: Int) = n * prefs.getFloat("scale",1f)
    fun line(vertical: Boolean = true) = LinearLayout(this).apply {
        orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        gravity = if (vertical) Gravity.TOP else Gravity.CENTER_VERTICAL
    }
    fun page(root: View) {
        root.setBackgroundColor(night)
        root.fitsSystemWindows = true
        setContentView(root)
    }
    fun label(value: String, sp: Int = 18, color: Int = Color.WHITE) = TextView(this).apply {
        text = value
        textSize = size(sp)
        setTextColor(color)
        includeFontPadding = false
        if (sp >= 22) setTypeface(null, Typeface.BOLD)
        setPadding(dp(6),dp(4),dp(6),dp(4))
    }
    fun shape(color:Int, radius:Int = 16, stroke:Int? = null) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(color)
        if (stroke != null) setStroke(dp(3),stroke)
    }
    fun surface(color:Int, radius:Int = 18) = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed),shape(0xff145caa.toInt(),radius))
        addState(intArrayOf(android.R.attr.state_focused),shape(0xff1255a1.toInt(),radius,Color.WHITE))
        addState(intArrayOf(),shape(color,radius))
    }
    fun Button.primary() {
        background = surface(Color.WHITE,30)
        setTextColor(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_pressed),
            intArrayOf(android.R.attr.state_focused),intArrayOf()),intArrayOf(Color.WHITE,Color.WHITE,night)))
    }
    fun action(value: String, click: () -> Unit) = Button(this).apply {
        text = value
        textSize = size(18)
        isAllCaps = false
        isFocusable = true
        minimumHeight = dp(56)
        minHeight = dp(56)
        minWidth = dp(56)
        minimumWidth = dp(56)
        setPadding(dp(10),dp(5),dp(10),dp(5))
        setTextColor(Color.WHITE)
        background = surface(panelColor,28)
        setOnClickListener { click() }
    }
    fun LinearLayout.cell(view: View, weight: Float = 1f) {
        addView(view,LinearLayout.LayoutParams(0,-2,weight).apply { setMargins(dp(3),dp(3),dp(3),dp(3)) })
    }
    fun confirm(question: String, yes: String, run: () -> Unit) {
        val box = line()
        box.background = shape(night)
        box.setPadding(dp(16),dp(16),dp(16),dp(16))
        val dialog = AlertDialog.Builder(this).setView(box).create()
        box.addView(label(question,22))
        box.addView(line(false).apply {
            cell(action("取消") { dialog.dismiss() })
            cell(action(yes) { dialog.dismiss(); run() })
        })
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
    }
}
