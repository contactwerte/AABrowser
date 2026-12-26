package com.kododake.aabrowser.web

import java.lang.ref.WeakReference

/** Page-scoped Widescreen actions; no changes to Motion media/Car services. */
object WidescreenBridge {
    private var pageRef = WeakReference<BrowserPage>(null)
    private var scale = 1.0
    fun bind(page: BrowserPage?) {
        if (pageRef.get() !== page) scale = 1.0
        pageRef = WeakReference(page)
    }
    private fun run(script: String) { pageRef.get()?.evaluateJavascript(script, null) }
    fun crop() = run(WidescreenScripts.CROP_TO_FILL_JS)
    fun reset() {
        scale = 1.0
        run(WidescreenScripts.CALL_RESTORE_UI_JS)
        run(WidescreenScripts.zoomVideoJs(scale))
    }
    fun zoomIn() {
        scale = (scale + 0.1).coerceAtMost(3.0)
        run(WidescreenScripts.zoomVideoJs(scale))
    }
    fun zoomOut() {
        scale = (scale - 0.1).coerceAtLeast(0.5)
        run(WidescreenScripts.zoomVideoJs(scale))
    }
}
