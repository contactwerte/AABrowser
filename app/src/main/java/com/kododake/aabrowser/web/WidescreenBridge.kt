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
    private fun cursorScript(command: String): String = """
        (function(){
          var d=document, id='aab-wide-cursor', c=d.getElementById(id);
          if ('$command'==='toggle') {
            if(c){c.remove();return;}
            c=d.createElement('div');c.id=id;
            c.style.cssText='position:fixed;left:50%;top:50%;width:18px;height:18px;border:2px solid #00e5ff;border-radius:50%;background:rgba(0,0,0,.25);z-index:2147483647;pointer-events:none;transform:translate(-50%,-50%)';
            d.documentElement.appendChild(c);return;
          }
          if(!c)return;
          var x=parseFloat(c.style.left)||50,y=parseFloat(c.style.top)||50;
          if('$command'==='left')x=Math.max(0,x-5);
          if('$command'==='right')x=Math.min(100,x+5);
          if('$command'==='up')y=Math.max(0,y-5);
          if('$command'==='down')y=Math.min(100,y+5);
          c.style.left=x+'%';c.style.top=y+'%';
          if('$command'==='click'){
            var e=d.elementFromPoint(innerWidth*x/100,innerHeight*y/100);
            if(e&&e!==c)e.click();
          }
        })();
    """
    fun activePage(): BrowserPage? = pageRef.get()
    fun pageBack() { pageRef.get()?.let { if (it.canGoBack()) it.goBack() } }
    fun pageForward() { pageRef.get()?.let { if (it.canGoForward()) it.goForward() } }
    fun pageReload() { pageRef.get()?.reload() }
    fun pageHome(url: String?) { pageRef.get()?.loadUrl(url?.takeIf { it.isNotBlank() } ?: "about:blank") }
    fun cursorToggle() = run(cursorScript("toggle"))
    fun cursorLeft() = run(cursorScript("left"))
    fun cursorRight() = run(cursorScript("right"))
    fun cursorUp() = run(cursorScript("up"))
    fun cursorDown() = run(cursorScript("down"))
    fun cursorClick() = run(cursorScript("click"))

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