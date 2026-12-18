package com.tvpro.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import kotlin.math.min

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var urlBar: EditText
    private lateinit var topBar: LinearLayout
    private lateinit var cursorView: CursorOverlay
    private lateinit var fullscreenBox: FrameLayout
    private lateinit var mainLayout: LinearLayout
    private lateinit var btnCursor: Button
    private lateinit var btnAdBlock: Button

    private var customView: View? = null
    private var customCallback: WebChromeClient.CustomViewCallback? = null
    private var adBlockEnabled = true

    private val adHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "popads.net",
        "popcash.net"
    )

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

        mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#0B1120"))
            setPadding(16, 10, 16, 10)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val btnBack = makeButton("◀") { if (webView.canGoBack()) webView.goBack() }
        val btnFwd = makeButton("▶") { if (webView.canGoForward()) webView.goForward() }
        val btnReload = makeButton("↻") { webView.reload() }
        val btnHome = makeButton("⌂") { loadUrl("https://www.google.com") }

        urlBar = EditText(this).apply {
            hint = "URL veya arama..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(20, 12, 20, 12)
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(12, 0, 12, 0)
            }
            setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_GO ||
                    (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                ) {
                    loadUrl(text.toString())
                    webView.requestFocus()
                    true
                } else {
                    false
                }
            }
        }

        btnCursor = makeButton("İmleç: AÇIK") {
            cursorView.enabled = !cursorView.enabled
            btnCursor.text = if (cursorView.enabled) "İmleç: AÇIK" else "İmleç: D-PAD"
            btnCursor.setTextColor(
                if (cursorView.enabled) Color.parseColor("#38BDF8") else Color.parseColor("#94A3B8")
            )
        }

        btnAdBlock = makeButton("AdBlock: ON") {
            adBlockEnabled = !adBlockEnabled
            btnAdBlock.text = if (adBlockEnabled) "AdBlock: ON" else "AdBlock: OFF"
            btnAdBlock.setTextColor(
                if (adBlockEnabled) Color.parseColor("#22C55E") else Color.parseColor("#94A3B8")
            )
            webView.reload()
        }

        topBar.addView(btnBack)
        topBar.addView(btnFwd)
        topBar.addView(btnReload)
        topBar.addView(btnHome)
        topBar.addView(urlBar)
        topBar.addView(btnCursor)
        topBar.addView(btnAdBlock)

        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.userAgentString =
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                if (!url.isNullOrBlank() && !urlBar.hasFocus()) {
                    urlBar.setText(url)
                }
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (!adBlockEnabled) return super.shouldInterceptRequest(view, request)
                val host = request?.url?.host?.lowercase() ?: return super.shouldInterceptRequest(view, request)
                return if (adHosts.any { host == it || host.endsWith(".$it") }) {
                    WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                } else {
                    super.shouldInterceptRequest(view, request)
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customView = view
                customCallback = callback
                mainLayout.visibility = View.GONE
                cursorView.visibility = View.GONE
                fullscreenBox.visibility = View.VISIBLE
                fullscreenBox.addView(view)
            }

            override fun onHideCustomView() {
                fullscreenBox.removeAllViews()
                fullscreenBox.visibility = View.GONE
                mainLayout.visibility = View.VISIBLE
                if (cursorView.enabled) cursorView.visibility = View.VISIBLE
                customView = null
                customCallback?.onCustomViewHidden()
            }
        }

        mainLayout.addView(topBar)
        mainLayout.addView(webView)

        cursorView = CursorOverlay(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        fullscreenBox = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        root.addView(mainLayout)
        root.addView(cursorView)
        root.addView(fullscreenBox)
        setContentView(root)

        loadUrl("https://www.google.com")
    }

    private fun makeButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            isFocusable = true
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(18, 8, 18, 8)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(6, 0, 6, 0)
            }
            setOnFocusChangeListener { v, hasFocus ->
                v.setBackgroundColor(
                    Color.parseColor(if (hasFocus) "#0284C7" else "#1E293B")
                )
            }
            setOnClickListener { onClick() }
        }
    }

    private fun loadUrl(raw: String) {
        val t = raw.trim()
        if (t.isEmpty()) return
        val url = when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            t.contains(".") && !t.contains(" ") -> "https://$t"
            else -> "https://www.google.com/search?q=${URLEncoder.encode(t, "UTF-8")}"
        }
        urlBar.setText(url)
        webView.loadUrl(url)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (customView != null && event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN) {
            webView.webChromeClient?.onHideCustomView()
            return true
        }

        val inTopBar = isFocusInside(topBar)
        if (cursorView.enabled && !inTopBar && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (cursorView.cy <= topBar.height + 12f) {
                        urlBar.requestFocus()
                        return true
                    }
                    cursorView.move(0, -1, webView)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    cursorView.move(0, 1, webView)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    cursorView.move(-1, 0, webView)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    cursorView.move(1, 0, webView)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    cursorView.clickOn(webView)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun isFocusInside(container: View): Boolean {
        var v: View? = currentFocus ?: return false
        while (v != null) {
            if (v === container) return true
            v = v.parent as? View
        }
        return false
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            customView != null -> webView.webChromeClient?.onHideCustomView()
            webView.canGoBack() -> webView.goBack()
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }

    private class CursorOverlay(context: Context) : View(context) {
        var enabled: Boolean = true
            set(value) {
                field = value
                visibility = if (value) VISIBLE else GONE
                invalidate()
            }

        var cx: Float = 640f
        var cy: Float = 360f
        private var lastMove = 0L
        private var step = 18f

        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            style = Paint.Style.FILL
        }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0 && h > 0) {
                cx = w / 2f
                cy = h / 2f
            }
        }

        fun move(dx: Int, dy: Int, target: WebView) {
            val now = SystemClock.uptimeMillis()
            step = if (now - lastMove < 140L) min(step + 6f, 52f) else 18f
            lastMove = now

            cx = (cx + dx * step).coerceIn(10f, width - 10f)
            cy = (cy + dy * step).coerceIn(60f, height - 10f)

            if (cy >= height - 45f && dy > 0) target.scrollBy(0, 140)
            if (cy <= 90f && dy < 0) target.scrollBy(0, -140)
            invalidate()
        }

        fun clickOn(target: WebView) {
            val loc = IntArray(2)
            target.getLocationOnScreen(loc)
            val lx = cx - loc[0]
            val ly = cy - loc[1]
            if (lx < 0 || ly < 0) return

            val t = SystemClock.uptimeMillis()
            val down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, lx, ly, 0)
            val up = MotionEvent.obtain(t, t + 45L, MotionEvent.ACTION_UP, lx, ly, 0)
            target.dispatchTouchEvent(down)
            target.dispatchTouchEvent(up)
            down.recycle()
            up.recycle()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!enabled) return
            val path = Path().apply {
                moveTo(cx, cy)
                lineTo(cx, cy + 28f)
                lineTo(cx + 8f, cy + 21f)
                lineTo(cx + 15f, cy + 33f)
                lineTo(cx + 20f, cy + 30f)
                lineTo(cx + 13f, cy + 18f)
                lineTo(cx + 23f, cy + 18f)
                close()
            }
            canvas.drawPath(path, fill)
            canvas.drawPath(path, stroke)
        }
    }
}
