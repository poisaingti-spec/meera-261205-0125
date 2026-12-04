package com.aibuilt.meera.services

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView

/**
 * The one place the phone talks to the 3D page and the page talks back.
 * All page calls are posted to the main thread so nothing touches the WebView off-thread.
 *
 * The page calls back through window.MeeraAndroid, which is THIS object, so the
 * @JavascriptInterface methods live here (the Bridge inner class is kept for reuse).
 */
class WebBridge {

    private val main = Handler(Looper.getMainLooper())

    @Volatile
    var view: WebView? = null
        private set

    var onPageReady: (() -> Unit)? = null
    var onBodyReady: (() -> Unit)? = null
    var onBodyFailed: ((String) -> Unit)? = null
    var onSaid: ((String) -> Unit)? = null
    var onToast: ((String) -> Unit)? = null
    var onAskAi: ((String) -> Unit)? = null

    fun attach(web: WebView) {
        main.post { view = web }
    }

    fun detach(web: WebView) {
        main.post { if (view === web) view = null }
    }

    fun call(js: String) {
        main.post { runCatching { view?.evaluateJavascript(js, null) } }
    }

    private fun quote(text: String): String =
        "'" + text.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ") + "'"

    fun load(file: String) = call("window.meera && window.meera.load(${quote(file)})")
    fun loadOwn(url: String) = call("window.meera && window.meera.loadOwn(${quote(url)})")
    fun undress() = call("window.meera && window.meera.undress()")
    fun seduce() = call("window.meera && window.meera.seduce()")
    fun dress() = call("window.meera && window.meera.dress()")
    fun motion(name: String) = call("window.meera && window.meera.motion(${quote(name)})")
    fun look(json: String) = call("window.meera && window.meera.look(${quote(json)})")
    fun figure(json: String) = call("window.meera && window.meera.figure(${quote(json)})")
    fun speaking(on: Boolean) = call("window.meera && window.meera.speaking($on)")
    fun reset() = call("window.meera && window.meera.reset()")

    // ---- The page calls these back through window.MeeraAndroid ----

    @JavascriptInterface
    fun pageReady() {
        main.post { onPageReady?.invoke() }
    }

    @JavascriptInterface
    fun ready() {
        main.post { onBodyReady?.invoke() }
    }

    @JavascriptInterface
    fun failed(message: String) {
        main.post { onBodyFailed?.invoke(message) }
    }

    @JavascriptInterface
    fun say(text: String) {
        main.post { onSaid?.invoke(text) }
    }

    @JavascriptInterface
    fun toast(text: String) {
        main.post { onToast?.invoke(text) }
    }

    @JavascriptInterface
    fun ask(text: String) {
        main.post { onAskAi?.invoke(text) }
    }

    /** Same callbacks, kept as a small helper for anything that wants a named handle. */
    inner class Bridge {

        @JavascriptInterface
        fun pageReady() {
            main.post { onPageReady?.invoke() }
        }

        @JavascriptInterface
        fun ready() {
            main.post { onBodyReady?.invoke() }
        }

        @JavascriptInterface
        fun failed(message: String) {
            main.post { onBodyFailed?.invoke(message) }
        }

        @JavascriptInterface
        fun say(text: String) {
            main.post { onSaid?.invoke(text) }
        }

        @JavascriptInterface
        fun toast(text: String) {
            main.post { onToast?.invoke(text) }
        }

        @JavascriptInterface
        fun ask(text: String) {
            main.post { onAskAi?.invoke(text) }
        }
    }
}
