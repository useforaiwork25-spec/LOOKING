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
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var clockText: TextView
    private lateinit var dateText: TextView
    private lateinit var batteryPercentText: TextView
    private lateinit var batteryStatusText: TextView

    private lateinit var homeGrid: GridLayout
    private lateinit var dockLayout: LinearLayout

    private lateinit var drawerOverlay: LinearLayout
    private lateinit var drawerGrid: GridLayout
    private lateinit var searchBox: EditText

    private var allApps: List<AppItem> = emptyList()
    private val pinnedPackages = mutableListOf<String>()
    private var isDrawerOpen = false

    private val PREFS_NAME = "origin_launcher_prefs"
    private val KEY_PINNED = "pinned_apps_csv"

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

        // Show phone's real wallpaper behind launcher
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        // Swipe up gesture detector for Home Screen
        val swipeDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 != null && !isDrawerOpen) {
                    val diffY = e2.y - e1.y
                    if (diffY < -120 && kotlin.math.abs(velocityY) > 200) {
                        openDrawer()
                        return true
                    }
                }
                return false
            }
        })

        // Root FrameLayout holds Home Screen + sliding App Drawer overlay
        val rootFrame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setOnTouchListener { _, event ->
                swipeDetector.onTouchEvent(event)
                false
            }
        }

        // ==================== HOME SCREEN ====================
        val homeContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#330B0D12"))
            setPadding(dp(16), dp(46), dp(16), dp(18))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setOnTouchListener { _, event ->
                swipeDetector.onTouchEvent(event)
                false
            }
        }

        // 1. OriginOS Nano Widget Row
        val widgetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(20) }
        }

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
            textSize = 40f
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
        homeContainer.addView(widgetRow)

        // 2. Pinned Apps Grid (Clean Home Screen area)
        homeGrid = GridLayout(this).apply {
            columnCount = 4
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setOnTouchListener { _, event ->
                swipeDetector.onTouchEvent(event)
                false
            }
        }
        homeContainer.addView(homeGrid)

        // 3. Swipe-up Drawer Hint Pill
        val drawerHandle = TextView(this).apply {
            text = "▲  Swipe up for All Apps"
            setTextColor(Color.parseColor("#CCFFFFFF"))
            textSize = 12f
            gravity = Gravity.CENTER
            background = createGlassCard("#66151820", 50f, "#26FFFFFF")
            setPadding(dp(18), dp(8), dp(18), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(10)
            }
            setOnClickListener { openDrawer() }
        }
        homeContainer.addView(drawerHandle)

        // 4. Floating Glass Dock
        dockLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = createGlassCard("#CC151820", 30f, "#33FFFFFF")
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        homeContainer.addView(dockLayout)

        // ==================== APP DRAWER OVERLAY ====================
        drawerOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#EB0E1117"))
            setPadding(dp(16), dp(46), dp(16), dp(18))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
            isClickable = true
        }

        // Top Bar inside Drawer (Close Button + Title)
        val drawerHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val drawerTitle = TextView(this).apply {
            text = "All Apps"
            setTextColor(Color.WHITE)
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(this).apply {
            text = "Close ▼"
            setTextColor(Color.parseColor("#E0E4EC"))
            textSize = 13f
            background = createGlassCard("#991E2430", 50f, "#33FFFFFF")
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setOnClickListener { closeDrawer() }
        }
        drawerHeader.addView(drawerTitle)
        drawerHeader.addView(closeBtn)
        drawerOverlay.addView(drawerHeader)

        // Search Box inside Drawer
        searchBox = EditText(this).apply {
            hint = "Search apps..."
            setHintTextColor(Color.parseColor("#8E97AA"))
            setTextColor(Color.WHITE)
            textSize = 14f
            isSingleLine = true
            background = createGlassCard("#B3161A22", 50f, "#26FFFFFF")
            setPadding(dp(20), dp(12), dp(20), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderDrawerApps(s?.toString()?.trim().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        drawerOverlay.addView(searchBox)

        // Scrollable All Apps Grid
        val drawerScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isVerticalScrollBarEnabled = false
        }
        drawerGrid = GridLayout(this).apply {
            columnCount = 4
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        drawerScroll.addView(drawerGrid)
        drawerOverlay.addView(drawerScroll)

        rootFrame.addView(homeContainer)
        rootFrame.addView(drawerOverlay)
        setContentView(rootFrame)

        updateClock()
        loadInstalledApps()
        loadPinnedApps()
        renderDock()
        renderHomeApps()
        renderDrawerApps("")
    }

    private fun openDrawer() {
        if (isDrawerOpen) return
        isDrawerOpen = true
        drawerOverlay.visibility = View.VISIBLE
        drawerOverlay.translationY = 400f
        drawerOverlay.alpha = 0f
        drawerOverlay.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(220)
            .start()
    }

    private fun closeDrawer() {
        if (!isDrawerOpen) return
        isDrawerOpen = false
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(searchBox.windowToken, 0)
        searchBox.setText("")
        drawerOverlay.animate()
            .translationY(400f)
            .alpha(0f)
            .setDuration(180)
            .withEndAction {
                drawerOverlay.visibility = View.GONE
            }
            .start()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (isDrawerOpen) {
            closeDrawer()
        }
        // Launcher stays on Home Screen on back press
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

    private fun loadPinnedApps() {
        pinnedPackages.clear()
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_PINNED)) {
            // Default: pin first 4 apps so Home Screen starts clean & ready
            allApps.take(4).forEach { pinnedPackages.add(it.packageName) }
            savePinnedApps()
        } else {
            val csv = prefs.getString(KEY_PINNED, "").orEmpty()
            if (csv.isNotEmpty()) {
                csv.split(",").forEach { pkg ->
                    if (allApps.any { it.packageName == pkg }) {
                        pinnedPackages.add(pkg)
                    }
                }
            }
        }
    }

    private fun savePinnedApps() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PINNED, pinnedPackages.joinToString(","))
            .apply()
    }

    private fun renderHomeApps() {
        homeGrid.removeAllViews()
        val homeApps = pinnedPackages.mapNotNull { pkg -> allApps.firstOrNull { it.packageName == pkg } }

        for (app in homeApps) {
            homeGrid.addView(createAppIconView(app, isOnHome = true))
        }
    }

    private fun renderDrawerApps(query: String) {
        drawerGrid.removeAllViews()
        val filtered = if (query.isEmpty()) {
            allApps
        } else {
            allApps.filter { it.label.lowercase(Locale.getDefault()).contains(query.lowercase(Locale.getDefault())) }
        }

        for (app in filtered) {
            drawerGrid.addView(createAppIconView(app, isOnHome = false))
        }
    }

    private fun createAppIconView(app: AppItem, isOnHome: Boolean): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(10), dp(4), dp(10))
            layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            }
            setOnClickListener { view ->
                animateAndLaunch(view, app.packageName)
            }
            setOnLongClickListener {
                showAppOptionsDialog(app, isOnHome)
                true
            }

            val iconFrame = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                background = createGlassCard("#B3181C24", 20f, "#24FFFFFF")
                layoutParams = LinearLayout.LayoutParams(dp(60), dp(60))
                setPadding(dp(10), dp(10), dp(10), dp(10))
            }

            val iconView = ImageView(context).apply {
                setImageDrawable(app.icon)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            iconFrame.addView(iconView)

            val labelView = TextView(context).apply {
                text = app.label
                setTextColor(Color.parseColor("#F2F4F8"))
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(6), dp(2), 0)
            }

            addView(iconFrame)
            addView(labelView)
        }
    }

    private fun showAppOptionsDialog(app: AppItem, isOnHome: Boolean) {
        val options = if (isOnHome) {
            arrayOf("Remove from Home Screen", "App Info")
        } else {
            val alreadyPinned = pinnedPackages.contains(app.packageName)
            if (alreadyPinned) {
                arrayOf("Remove from Home Screen", "App Info")
            } else {
                arrayOf("Add to Home Screen", "App Info")
            }
        }

        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(options) { _, which ->
                when (options[which]) {
                    "Add to Home Screen" -> {
                        if (!pinnedPackages.contains(app.packageName)) {
                            pinnedPackages.add(app.packageName)
                            savePinnedApps()
                            renderHomeApps()
                            Toast.makeText(this, "${app.label} added to Home", Toast.LENGTH_SHORT).show()
                        }
                    }
                    "Remove from Home Screen" -> {
                        pinnedPackages.remove(app.packageName)
                        savePinnedApps()
                        renderHomeApps()
                        Toast.makeText(this, "${app.label} removed from Home", Toast.LENGTH_SHORT).show()
                    }
                    "App Info" -> openAppInfo(app.packageName)
                }
            }
            .show()
    }

    private fun renderDock() {
            private fun bounceView(view: View, onEnd: (() -> Unit)? = null) {
        view.animate()
            .scaleX(0.92f)
            .scaleY(0.92f)
            .setDuration(80)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(180)
                    .setInterpolator(springInterpolator)
                    .withEndAction { onEnd?.invoke() }
                    .start()
            }
            .start()
    }

    private fun animateAndLaunch(view: View, pkgName: String) {
        view.animate()
            .scaleX(0.84f)
            .scaleY(0.84f)
            .setDuration(75)
            .withEndAction {
                view.animate()
                    .scaleX(1.04f)
                    .scaleY(1.04f)
                    .setDuration(120)
                    .setInterpolator(springInterpolator)
                    .withEndAction {
                        view.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                        packageManager.getLaunchIntentForPackage(pkgName)?.let { startActivity(it) }
                    }
                    .start()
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

