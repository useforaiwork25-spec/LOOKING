package com.origin.customlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var clockText: TextView
    private lateinit var dateText: TextView
    private lateinit var batteryPercentText: TextView
    private lateinit var batteryStatusText: TextView
    private lateinit var appGrid: GridLayout
    private lateinit var dockLayout: LinearLayout

    private var allApps: List<AppItem> = emptyList()

    data class AppItem(
        val label: String,
        val packageName: String,
        val icon: android.graphics.drawable.Drawable
    )

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

            if (level != -1 && scale != -1) {
                val pct = (level * 100) / scale
                batteryPercentText.text = "$pct%"
                batteryPercentText.setTextColor(
                    when {
                        isCharging -> Color.parseColor("#6BFFB8")
                        pct <= 20 -> Color.parseColor("#FF6B6B")
                        else -> Color.parseColor("#FFFFFF")
                    }
                )
                batteryStatusText.text = if (isCharging) "Charging" else "Battery"
            }
        }
    }

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateClock()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Show phone's real wallpaper behind the launcher
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Subtle dark scrim so glass widgets & white text stay readable on any wallpaper
            setBackgroundColor(Color.parseColor("#660B0D12"))
            setPadding(dp(16), dp(46), dp(16), dp(18))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // --- 1. ORIGINOS NANO WIDGET ROW ---
        val widgetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        // Atomic Clock Nano Card (2x1)
        val clockCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createGlassCard("#B3161A22", 26f, "#33FFFFFF")
            setPadding(dp(20), dp(16), dp(20), dp(16))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.6f).apply {
                marginEnd = dp(10)
            }
        }
        clockText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 38f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
        }
        dateText = TextView(this).apply {
            setTextColor(Color.parseColor("#B0B8C9"))
            textSize = 13f
            setPadding(0, dp(4), 0, 0)
        }
        clockCard.addView(clockText)
        clockCard.addView(dateText)

        // Live Battery Nano Card (1x1)
        val batteryCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = createGlassCard("#B31E2430", 26f, "#33FFFFFF")
            setPadding(dp(14), dp(16), dp(14), dp(16))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
                } catch (_: Exception) {}
            }
        }
        batteryPercentText = TextView(this).apply {
            text = "--%"
            setTextColor(Color.WHITE)
            textSize = 26f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        batteryStatusText = TextView(this).apply {
            text = "Battery"
            setTextColor(Color.parseColor("#9AA3B5"))
            textSize = 12f
        }
        batteryCard.addView(batteryPercentText)
        batteryCard.addView(batteryStatusText)

        widgetRow.addView(clockCard)
        widgetRow.addView(batteryCard)
        root.addView(widgetRow)

        // --- 2. SLEEK SEARCH PILL ---
        val searchBox = EditText(this).apply {
            hint = "Search apps..."
            setHintTextColor(Color.parseColor("#8E97AA"))
            setTextColor(Color.WHITE)
            textSize = 14f
            isSingleLine = true
            background = createGlassCard("#99161A22", 50f, "#26FFFFFF")
            setPadding(dp(20), dp(12), dp(20), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
        }
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderApps(s?.toString()?.trim().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        root.addView(searchBox)

        // --- 3. SCROLLABLE SQUIRCLE APP GRID ---
        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isVerticalScrollBarEnabled = false
        }
        appGrid = GridLayout(this).apply {
            columnCount = 4
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        scrollView.addView(appGrid)
        root.addView(scrollView)

        // --- 4. FLOATING GLASS DOCK (Bottom) ---
        dockLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = createGlassCard("#CC151820", 30f, "#33FFFFFF")
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        root.addView(dockLayout)

        setContentView(root)
        updateClock()
        loadInstalledApps()
        renderDock()
        renderApps("")
    }

    private fun loadInstalledApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos: List<ResolveInfo> = pm.queryIntentActivities(intent, 0)
        allApps = resolveInfos
            .filter { it.activityInfo.packageName != packageName }
            .map {
                AppItem(
                    label = it.loadLabel(pm).toString(),
                    packageName = it.activityInfo.packageName,
                    icon = it.loadIcon(pm)
                )
            }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun renderDock() {
        dockLayout.removeAllViews()
        val keywords = listOf("phone", "dial", "message", "sms", "chrome", "browser", "camera")
        val dockApps = mutableListOf<AppItem>()

        for (kw in keywords) {
            val match = allApps.firstOrNull {
                !dockApps.contains(it) &&
                        (it.label.lowercase().contains(kw) || it.packageName.lowercase().contains(kw))
            }
            if (match != null) dockApps.add(match)
            if (dockApps.size == 4) break
        }
        if (dockApps.size < 4) {
            for (app in allApps) {
                if (!dockApps.contains(app)) dockApps.add(app)
                if (dockApps.size == 4) break
            }
        }

        for (app in dockApps) {
            val iconFrame = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                background = createGlassCard("#80222733", 18f, "#26FFFFFF")
                layoutParams = LinearLayout.LayoutParams(0, dp(56), 1f).apply {
                    marginStart = dp(6)
                    marginEnd = dp(6)
                }
                setPadding(dp(9), dp(9), dp(9), dp(9))
                setOnClickListener { view -> animateAndLaunch(view, app.packageName) }
                setOnLongClickListener {
                    openAppInfo(app.packageName)
                    true
                }
            }
            val iconView = ImageView(this).apply {
                setImageDrawable(app.icon)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            iconFrame.addView(iconView)
            dockLayout.addView(iconFrame)
        }
    }

    private fun renderApps(query: String) {
        appGrid.removeAllViews()
        val filtered = if (query.isEmpty()) {
            allApps
        } else {
            allApps.filter { it.label.lowercase(Locale.getDefault()).contains(query.lowercase(Locale.getDefault())) }
        }

        for (app in filtered) {
            val itemLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(10), dp(4), dp(10))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                }
                setOnClickListener { view -> animateAndLaunch(view, app.packageName) }
                setOnLongClickListener {
                    openAppInfo(app.packageName)
                    true
                }
            }

            // OriginOS Squircle Glass Container
            val iconFrame = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                background = createGlassCard("#B3181C24", 20f, "#24FFFFFF")
                layoutParams = LinearLayout.LayoutParams(dp(60), dp(60))
                setPadding(dp(10), dp(10), dp(10), dp(10))
            }

            val iconView = ImageView(this).apply {
                setImageDrawable(app.icon)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            iconFrame.addView(iconView)

            val labelView = TextView(this).apply {
                text = app.label
                setTextColor(Color.parseColor("#F2F4F8"))
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(6), dp(2), 0)
            }

            itemLayout.addView(iconFrame)
            itemLayout.addView(labelView)
            appGrid.addView(itemLayout)
        }
    }

    private fun animateAndLaunch(view: View, pkgName: String) {
        view.animate()
            .scaleX(0.90f)
            .scaleY(0.90f)
            .setDuration(75)
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                packageManager.getLaunchIntentForPackage(pkgName)?.let { startActivity(it) }
            }
            .start()
    }

    private fun openAppInfo(pkgName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", pkgName, null)
        }
        startActivity(intent)
    }

    private fun updateClock() {
        val now = Date()
        clockText.text = SimpleDateFormat("hh:mm", Locale.getDefault()).format(now)
        dateText.text = SimpleDateFormat("EEEE, dd MMM", Locale.getDefault()).format(now)
    }

    override fun onResume() {
        super.onResume()
        updateClock()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        registerReceiver(timeReceiver, IntentFilter(Intent.ACTION_TIME_TICK))
    }

    override fun onPause() {
        super.onPause()
        try {
            unregisterReceiver(batteryReceiver)
            unregisterReceiver(timeReceiver)
        } catch (_: Exception) {}
    }

    private fun createGlassCard(bgHex: String, radiusDp: Float, strokeHex: String): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor(bgHex))
            cornerRadius = dp(radiusDp.toInt()).toFloat()
            setStroke(dp(1), Color.parseColor(strokeHex))
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
