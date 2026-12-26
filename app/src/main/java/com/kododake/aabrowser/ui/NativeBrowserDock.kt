package com.kododake.aabrowser.ui

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.view.MotionEvent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.FrameLayout
import com.kododake.aabrowser.data.BrowserPreferences
import com.kododake.aabrowser.web.WidescreenBridge

/** In-app floating controls. No permission to draw over other applications. */
class NativeBrowserDock(private val activity: Activity) {
    private val prefs = activity.getSharedPreferences("aabrowser_wide_dock", 0)
    private val input = NativeInputMonitor(activity)
    private var dock: View? = null
    private var zoomRail: View? = null
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "enabled") activity.runOnUiThread { refresh() }
    }
    init { prefs.registerOnSharedPreferenceChangeListener(listener) }
    fun refresh() {
        if (!prefs.getBoolean("enabled", false)) { hide(); return }
        if (dock != null) { if (zoomRail == null) showZoomRail(); return }
        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.argb(220, 20, 25, 35))
            setPadding(2, 2, 2, 2)
        }
        fun button(label: String, action: () -> Unit) {
            row.addView(Button(activity).apply {
                text = label
                textSize = 10f
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                setPadding(0, 0, 0, 0)
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        button("Back") { WidescreenBridge.pageBack() }
        button("Next") { WidescreenBridge.pageForward() }
        button("Reload") { WidescreenBridge.pageReload() }
        button("Home") { WidescreenBridge.pageHome(BrowserPreferences.getHomePageUrl(activity)) }
        button("Cursor") { input.toggle() }
        button("Left") { input.move(-0.05f, 0f) }
        button("Up") { input.move(0f, -0.05f) }
        button("Down") { input.move(0f, 0.05f) }
        button("Right") { input.move(0.05f, 0f) }
        button("Tap") { input.tap() }
        root.addView(row, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        dock = row
        showZoomRail()
    }
    private fun showZoomRail() {
        if (zoomRail != null) return
        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val density = activity.resources.displayMetrics.density
        val width = (58 * density).toInt()
        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.argb(210, 25, 30, 45))
            elevation = 6 * density
        }
        val handle = Button(activity).apply {
            text = "Move"
            textSize = 9f
            isAllCaps = false
            setPadding(0, 0, 0, 0)
        }
        column.addView(handle, LinearLayout.LayoutParams(width, (42 * density).toInt()))
        fun control(label: String, action: () -> Unit) {
            column.addView(Button(activity).apply {
                text = label
                textSize = 11f
                isAllCaps = false
                setPadding(0, 0, 0, 0)
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(width, (48 * density).toInt()))
        }
        control("Zoom +") { WidescreenBridge.zoomIn() }
        control("Zoom -") { WidescreenBridge.zoomOut() }
        control("Fill") { WidescreenBridge.crop() }
        control("Reset") { WidescreenBridge.reset() }
        val params = FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.LEFT)
        root.addView(column, params)
        zoomRail = column
        root.post {
            column.translationX = 4 * density
            column.translationY = (root.height * 0.53f).coerceAtMost((root.height - column.height).coerceAtLeast(0).toFloat())
        }
        var lastRawY = 0f
        handle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { lastRawY = event.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - lastRawY
                    column.translationY = (column.translationY + dy).coerceIn(0f, (root.height - column.height).coerceAtLeast(0).toFloat())
                    lastRawY = event.rawY
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }
    }
    fun hide() { (zoomRail?.parent as? ViewGroup)?.removeView(zoomRail); zoomRail = null; input.hide(); (dock?.parent as? ViewGroup)?.removeView(dock); dock = null }
    fun destroy() { hide(); prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}
