package org.elder.video

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

open class Screen : Activity() {
    val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    val history by lazy { getSharedPreferences("progress", MODE_PRIVATE) }
    val ink = Color.rgb(14,48,44)
    val green = Color.rgb(0,93,79)
    fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    fun size(n: Int) = n * prefs.getFloat("scale",1f)
    fun line(vertical: Boolean = true) = LinearLayout(this).apply {
        orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        gravity = if (vertical) Gravity.TOP else Gravity.CENTER_VERTICAL
    }
    fun page(root: View) {
        root.setBackgroundColor(Color.rgb(245,246,239))
        root.fitsSystemWindows = true
        setContentView(root)
    }
    fun label(value: String, sp: Int = 18, color: Int = ink) = TextView(this).apply {
        text = value
        textSize = size(sp)
        setTextColor(color)
        if (sp >= 22) setTypeface(null, Typeface.BOLD)
        setPadding(dp(8),dp(5),dp(8),dp(5))
    }
    fun surface(color: Int) = RippleDrawable(ColorStateList.valueOf(0x44000000),
        GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(color) }, null)
    fun action(value: String, click: () -> Unit) = Button(this).apply {
        text = value
        textSize = size(20)
        minimumHeight = dp(60)
        minHeight = dp(60)
        minWidth = dp(56)
        minimumWidth = dp(56)
        setPadding(dp(4),dp(6),dp(4),dp(6))
        setTextColor(Color.WHITE)
        background = surface(green)
        setOnClickListener { click() }
    }
    fun LinearLayout.cell(view: View, weight: Float = 1f) {
        addView(view,LinearLayout.LayoutParams(0,-2,weight).apply { setMargins(dp(3),dp(3),dp(3),dp(3)) })
    }
    fun confirm(question: String, yes: String, run: () -> Unit) {
        val box = line()
        box.setBackgroundColor(Color.WHITE)
        box.setPadding(dp(12),dp(16),dp(12),dp(16))
        val dialog = AlertDialog.Builder(this).setView(box).create()
        box.addView(label(question,22))
        box.addView(line(false).apply {
            cell(action("取消") { dialog.dismiss() })
            cell(action(yes) { dialog.dismiss(); run() })
        })
        dialog.show()
    }
}
