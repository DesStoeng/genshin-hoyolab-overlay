package com.desstoeng.hoyolaboverlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlin.math.abs

class OverlayService : Service() {

    companion object {
        const val ACTION_START = "com.desstoeng.hoyolaboverlay.START"
        const val ACTION_STOP = "com.desstoeng.hoyolaboverlay.STOP"
        private const val CHANNEL_ID = "hoyolab_overlay_channel"
        private const val NOTIF_ID = 1001
    }

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var mapContainer: LinearLayout? = null
    private var mapParams: WindowManager.LayoutParams? = null
    private var webView: WebView? = null
    private var opacityBtn: TextView? = null
    private var lockBtn: TextView? = null

    private var isMapExpanded = true
    private var isTouchThrough = false
    private val opacitySteps = floatArrayOf(1.0f, 0.75f, 0.50f, 0.25f, 0.0f)
    private var opacityIndex = 0
    private var sizeIndex = 0 // 0 = Medium, 1 = Large, 2 = Compact

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        setupMapWindow()
        setupBubbleWindow()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        webView?.destroy()
        mapContainer?.let { runCatching { windowManager.removeView(it) } }
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun setupMapWindow() {
        val dm = resources.displayMetrics
        val initW = (dm.widthPixels * 0.72f).toInt()
        val initH = (dm.heightPixels * 0.65f).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
        }

        // Top control bar (draggable)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC141B24"))
                cornerRadii = floatArrayOf(
                    dp(12).toFloat(), dp(12).toFloat(),
                    dp(12).toFloat(), dp(12).toFloat(),
                    0f, 0f, 0f, 0f
                )
            }
        }

        val dragHandle = TextView(this).apply {
            text = "≡ HoYoLAB Map"
            textSize = 12f
            setTextColor(Color.parseColor("#E8D8B4"))
            setPadding(dp(6), dp(4), dp(10), dp(4))
        }

        opacityBtn = makeChip("100%") {
            opacityIndex = (opacityIndex + 1) % opacitySteps.size
            val op = opacitySteps[opacityIndex]
            opacityBtn?.text = "${(op * 100).toInt()}%"
            webView?.evaluateJavascript(OverlayScripts.setTileOpacityJs(op), null)
        }

        val sizeBtn = makeChip("Size") {
            cycleWindowSize()
        }

        lockBtn = makeChip("Lock") {
            setTouchThrough(!isTouchThrough)
        }

        val minBtn = makeChip("—") {
            setMapExpanded(false)
        }

        val closeBtn = makeChip("✕", "#99B84040") {
            stopSelf()
        }

        topBar.addView(dragHandle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        topBar.addView(opacityBtn)
        topBar.addView(sizeBtn)
        topBar.addView(lockBtn)
        topBar.addView(minBtn)
        topBar.addView(closeBtn)

        // Transparent WebView for HoYoLAB Interactive Map
        val wv = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString =
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(OverlayScripts.INJECT_JS, null)
                    view?.evaluateJavascript(
                        OverlayScripts.setTileOpacityJs(opacitySteps[opacityIndex]),
                        null
                    )
                }
            }
            loadUrl(OverlayScripts.HOYOLAB_MAP_URL)
        }
        webView = wv

        container.addView(
            topBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        container.addView(
            wv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val params = WindowManager.LayoutParams(
            initW,
            initH,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (dm.widthPixels - initW) / 2
            y = dp(48)
        }

        // Drag topBar to move map window
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        topBar.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()
                    windowManager.updateViewLayout(container, params)
                    true
                }
                else -> false
            }
        }

        mapContainer = container
        mapParams = params
        windowManager.addView(container, params)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupBubbleWindow() {
        val bubble = TextView(this).apply {
            text = "🗺️"
            textSize = 20f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E61A2330"))
                setStroke(dp(2), Color.parseColor("#E8D8B4"))
            }
        }

        val size = dp(48)
        val params = WindowManager.LayoutParams(
            size,
            size,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(120)
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = startX + dx
                    params.y = startY + dy
                    windowManager.updateViewLayout(bubble, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        if (isTouchThrough) {
                            setTouchThrough(false)
                        } else {
                            setMapExpanded(!isMapExpanded)
                        }
                    }
                    true
                }
                else -> false
            }
        }

        bubbleView = bubble
        bubbleParams = params
        windowManager.addView(bubble, params)
    }

    private fun setMapExpanded(expanded: Boolean) {
        isMapExpanded = expanded
        mapContainer?.visibility = if (expanded) View.VISIBLE else View.GONE
    }

    private fun setTouchThrough(enabled: Boolean) {
        isTouchThrough = enabled
        val params = mapParams ?: return
        val container = mapContainer ?: return
        if (enabled) {
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            lockBtn?.text = "Locked"
            (bubbleView as? TextView)?.text = "🔓"
        } else {
            params.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            lockBtn?.text = "Lock"
            (bubbleView as? TextView)?.text = "🗺️"
        }
        windowManager.updateViewLayout(container, params)
    }

    private fun cycleWindowSize() {
        val params = mapParams ?: return
        val container = mapContainer ?: return
        val dm = resources.displayMetrics
        sizeIndex = (sizeIndex + 1) % 3
        val (wRatio, hRatio) = when (sizeIndex) {
            0 -> 0.72f to 0.65f // Medium
            1 -> 0.92f to 0.85f // Large
            else -> 0.48f to 0.45f // Compact
        }
        params.width = (dm.widthPixels * wRatio).toInt()
        params.height = (dm.heightPixels * hRatio).toInt()
        windowManager.updateViewLayout(container, params)
    }

    private fun makeChip(label: String, bgHex: String = "#992A3748", onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11f
            setTextColor(Color.WHITE)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = dp(6).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(5)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "HoYoLAB Map Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("HoYoLAB Map Overlay Active")
            .setContentText("Tap the floating bubble to show/hide or unlock touch-through.")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
