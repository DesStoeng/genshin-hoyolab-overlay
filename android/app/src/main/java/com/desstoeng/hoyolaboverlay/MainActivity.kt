package com.desstoeng.hoyolaboverlay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var permBtn: Button
    private lateinit var startBtn: Button
    private lateinit var stopBtn: Button

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val root = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0F141B"))
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(40), dp(24), dp(32))
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val title = TextView(this).apply {
            text = "Genshin HoYoLAB Overlay"
            textSize = 24f
            setTextColor(Color.parseColor("#E8D8B4"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(6))
        }

        val subtitle = TextView(this).apply {
            text = "Android Edition • Dark Ocean Filter & Official Cloud Sync"
            textSize = 13f
            setTextColor(Color.parseColor("#9BA7B4"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(24))
        }

        statusText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = roundedBg("#1A2330", 14)
        }

        permBtn = makeButton("1. Grant 'Display over other apps' Permission", "#2D6CDF") {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        startBtn = makeButton("2. Launch Floating Map Overlay", "#2E9E6B") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Please grant overlay permission first!", Toast.LENGTH_SHORT).show()
                return@makeButton
            }
            val intent = Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_START
            }
            ContextCompat.startForegroundService(this, intent)
            Toast.makeText(this, "Overlay started! Open Genshin Impact now.", Toast.LENGTH_SHORT).show()
            moveTaskToBack(true)
        }

        stopBtn = makeButton("Stop Overlay", "#B84040") {
            stopService(Intent(this, OverlayService::class.java))
            Toast.makeText(this, "Overlay stopped", Toast.LENGTH_SHORT).show()
        }

        val tips = TextView(this).apply {
            text = """
                How to use in-game:
                • Tap the floating map bubble to expand / minimize the map.
                • Drag the top bar to move the overlay anywhere on screen.
                • Tap 'Opacity' to cycle map transparency (0% – 100%).
                • Tap 'Lock' (Touch-Through) to play Genshin right through the map; tap the floating bubble to unlock.
                • Log in with your HoYoverse account inside the map to sync pins automatically.
            """.trimIndent()
            textSize = 13f
            setLineSpacing(dp(4).toFloat(), 1f)
            setTextColor(Color.parseColor("#B8C4D0"))
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = roundedBg("#151C26", 14)
        }

        container.addView(title)
        container.addView(subtitle)
        container.addView(statusText, lpMarginBottom(18))
        container.addView(permBtn, lpMarginBottom(12))
        container.addView(startBtn, lpMarginBottom(12))
        container.addView(stopBtn, lpMarginBottom(24))
        container.addView(tips, lpMarginBottom(16))

        root.addView(container)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        val granted = Settings.canDrawOverlays(this)
        statusText.text = if (granted) {
            "Overlay Permission: GRANTED — Ready to launch!"
        } else {
            "Overlay Permission: NOT GRANTED — Tap step 1 below."
        }
        permBtn.isEnabled = !granted
        permBtn.alpha = if (granted) 0.5f else 1.0f
    }

    private fun makeButton(label: String, colorHex: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = roundedBg(colorHex, 12)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnClickListener { onClick() }
        }
    }

    private fun roundedBg(hex: String, radiusDp: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(hex))
            cornerRadius = dp(radiusDp).toFloat()
        }
    }

    private fun lpMarginBottom(marginDp: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(marginDp)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
