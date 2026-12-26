package com.kododake.aabrowser.ui

import android.app.Activity
import android.graphics.Color
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.kododake.aabrowser.web.WidescreenBridge

/** Only injects touch into the active browser page belonging to this activity. */
class NativeInputMonitor(private val activity: Activity) {
    private var marker: TextView? = null
    private var x = 0.5f
    private var y = 0.5f
    fun toggle() {
        if (marker != null) { hide(); return }
        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val cross = TextView(activity).apply {
            text = "+"
            textSize = 28f
            setTextColor(Color.CYAN)
            setShadowLayer(3f, 1f, 1f, Color.BLACK)
            gravity = Gravity.CENTER
            isClickable = false
        }
        root.addView(cross, FrameLayout.LayoutParams(56, 56, Gravity.TOP or Gravity.LEFT))
        marker = cross
        root.post { position() }
    }
    fun move(dx: Float, dy: Float) {
        if (marker == null) return
        x = (x + dx).coerceIn(0.05f, 0.95f)
        y = (y + dy).coerceIn(0.05f, 0.95f)
        position()
    }
    private fun position() {
        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        marker?.apply {
            translationX = x * root.width - width / 2f
            translationY = y * root.height - height / 2f
        }
    }
    fun tap() {
        if (marker == null) return
        val page = WidescreenBridge.activePage() ?: return
        val view = page.view
        if (!view.isAttachedToWindow || view.width <= 0 || view.height <= 0) return
        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val rootXY = IntArray(2); val pageXY = IntArray(2)
        root.getLocationOnScreen(rootXY); view.getLocationOnScreen(pageXY)
        val px = rootXY[0] + root.width * x - pageXY[0]
        val py = rootXY[1] + root.height * y - pageXY[1]
        if (px < 0 || py < 0 || px >= view.width || py >= view.height) return
        val now = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, px, py, 0)
        val up = MotionEvent.obtain(now, now + 70, MotionEvent.ACTION_UP, px, py, 0)
        try { view.dispatchTouchEvent(down); view.dispatchTouchEvent(up) }
        finally { down.recycle(); up.recycle() }
    }
    fun hide() { (marker?.parent as? ViewGroup)?.removeView(marker); marker = null }
}
