package com.origin.customlauncher

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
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
import android.view.animation.PathInterpolator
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

    private lateinit var homeContainer: LinearLayout
    private lateinit var originIsland: TextView
    private lateinit var widgetRow: LinearLayout
    private lateinit var clockCard: LinearLayout
    private lateinit var clockTitleText: TextView
    private lateinit var clockSubText: TextView
    private lateinit var batteryCard: LinearLayout
    private lateinit var batteryPercentText: TextView
    private lateinit var batteryStatusText: TextView
    private lateinit var quickToggleRow: LinearLayout
    private lateinit var torchBtn: TextView
    private lateinit var soundBtn: TextView
    private lateinit var bigFolderCard: LinearLayout

    private lateinit var homeGrid: GridLayout
    private lateinit var drawerHandle: TextView
    private lateinit var dockLayout: LinearLayout

    private lateinit var drawerOverlay: LinearLayout
    private lateinit var drawerHeader: LinearLayout
    private lateinit var drawerGrid: GridLayout
    private lateinit var searchBox: EditText
    private lateinit var calcResultCard: TextView

    private var allApps: List<AppItem> = emptyList()
    private val pinnedPackages = mutableListOf<String>()
    private val hiddenPackages = mutableSetOf<String>()
    private val customLabels = mutableMapOf<String, String>()
    private var isDrawerOpen = false
    private var isClockStackShowingStats = false
    private var isIslandExpanded = false
    private var isTorchOn = false
    private var lastBatteryPct = -1
    private var lastIsCharging = false

    private val PREFS_NAME = "origin_launcher_prefs"
    private val KEY_PINNED = "pinned_apps_csv"
    private val KEY_HIDDEN = "hidden_apps_csv"
    private val KEY_RENAME_PREFIX = "rename_"
    private val KEY_ICON_SHAPE = "icon_shape"
    private val KEY_ICON_SIZE = "icon_size_dp"
    private val KEY_COLUMNS = "grid_columns"
    private val KEY_SHOW_LABELS = "show_labels"
    private val KEY_ANIM_MODE = "anim_mode"
    private val KEY_GLASS_THEME = "glass_theme"
    private val KEY_FOCUS_MODE = "focus_mode"

    private var iconShape = "squircle"
    private var iconSizeDp = 60
    private var gridColumns = 4
    private var showLabels = true
    private var animMode = "bouncy"
    private var glassTheme = "liquid"
    private var focusMode = false

    private val fluidOut = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    private val fluidIn = PathInterpolator(0.4f, 0f, 0.9f, 0.3f)
    private val springSettle = PathInterpolator(0.18f, 0.9f, 0.25f, 1.06f)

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
            lastIsCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

            if (level != -1 && scale != -1) {
                lastBatteryPct = (level * 100) / scale
                batteryPercentText.text = "$lastBatteryPct%"
                batteryPercentText.setTextColor(
                    when {
                        lastIsCharging -> Color.parseColor("#6BFFB8")
                        lastBatteryPct <= 20 -> Color.parseColor("#FF6B6B")
                        else -> Color.parseColor("#FFFFFF")
                    }
                )
                batteryStatusText.text = if (lastIsCharging) "Charging" else "Battery"
                updateOriginIsland()
            }
        }
    }

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateStackedWidget()
            updateOriginIsland()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadSettings()

        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        val homeGestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 != null && !isDrawerOpen) {
                    val diffY = e2.y - e1.y
                    if (diffY < -80 && kotlin.math.abs(velocityY) > 100) {
                        openDrawer()
                        return true
                    } else if (diffY > 110 && kotlin.math.abs(velocityY) > 140) {
                        expandNotificationShade()
                        return true
                    }
                }
                return false
            }
        })

        val swipeDownDrawerDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 != null && isDrawerOpen) {
                    val diffY = e2.y - e1.y
                    if (diffY > 75 && kotlin.math.abs(velocityY) > 100) {
                        closeDrawer()
                        return true
                    }
                }
                return false
            }
        })

        val rootFrame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setOnTouchListener { _, event ->
                homeGestureDetector.onTouchEvent(event)
                false
            }
        }

        homeContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getScrimColor())
            setPadding(dp(16), dp(42), dp(16), dp(18))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setOnTouchListener { _, event ->
                homeGestureDetector.onTouchEvent(event)
                false
            }
            setOnLongClickListener {
                showLauncherSettings()
                true
            }
        }

        originIsland = TextView(this).apply {
            text = "●  Origin Launcher"
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            background = createGlassCard("#D90E1117", 50f, "#33FFFFFF")
            setPadding(dp(18), dp(7), dp(18), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
            attachPressSquish(this)
            setOnClickListener { view ->
                isIslandExpanded = !isIslandExpanded
                animateIslandChange(view)
            }
        }
        homeContainer.addView(originIsland)

        widgetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }

        clockCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createGlassCard(getCardBgHex(), 26f, "#33FFFFFF")
            setPadding(dp(20), dp(14), dp(20), dp(14))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.65f).apply { marginEnd = dp(10) }
            attachPressSquish(this)
            setOnClickListener { flipStackedWidget() }
            setOnLongClickListener { showLauncherSettings(); true }
        }
        clockTitleText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 36f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
        }
        clockSubText = TextView(this).apply {
            setTextColor(Color.parseColor("#B0B8C9"))
            textSize = 12f
            setPadding(0, dp(4), 0, 0)
        }
        clockCard.addView(clockTitleText)
        clockCard.addView(clockSubText)

        batteryCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = createGlassCard(getCardAltBgHex(), 26f, "#33FFFFFF")
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            attachPressSquish(this)
            setOnClickListener { view ->
                bounceView(view) {
                    try { startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) } catch (_: Exception) {}
                }
            }
        }
        batteryPercentText = TextView(this).apply {
            text = "--%"
            setTextColor(Color.WHITE)
            textSize = 24f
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

        quickToggleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        torchBtn = createQuickTogglePill("Flashlight", "#991A202C") { toggleFlashlight() }
        soundBtn = createQuickTogglePill(getSoundModeLabel(), "#991A202C") { cycleSoundMode() }
        val sysSettingsBtn = createQuickTogglePill("Settings", "#991A202C") { showLauncherSettings() }
        quickToggleRow.addView(torchBtn)
        quickToggleRow.addView(soundBtn)
        quickToggleRow.addView(sysSettingsBtn)
        homeContainer.addView(quickToggleRow)

        bigFolderCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createGlassCard(getCardBgHex(), 26f, "#33FFFFFF")
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        homeContainer.addView(bigFolderCard)

        homeGrid = GridLayout(this).apply {
            columnCount = if (focusMode) 1 else gridColumns
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            setOnTouchListener { _, event ->
                homeGestureDetector.onTouchEvent(event)
                false
            }
        }
        homeContainer.addView(homeGrid)

        drawerHandle = TextView(this).apply {
            text = "▲  Swipe up for All Apps"
            setTextColor(Color.parseColor("#DDFFFFFF"))
            textSize = 12f
            gravity = Gravity.CENTER
            background = createGlassCard("#66151820", 50f, "#26FFFFFF")
            setPadding(dp(18), dp(8), dp(18), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(10)
            }
            attachPressSquish(this)
            setOnClickListener { view -> bounceView(view) { openDrawer() } }
        }
        homeContainer.addView(drawerHandle)

        dockLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = createGlassCard("#CC151820", 30f, "#33FFFFFF")
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        homeContainer.addView(dockLayout)

        drawerOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#E60D1016"))
            setPadding(dp(16), dp(46), dp(16), dp(18))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
            isClickable = true
        }

        drawerHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
            setOnTouchListener { _, event ->
                swipeDownDrawerDetector.onTouchEvent(event)
                false
            }
        }
        val drawerTitle = TextView(this).apply {
            text = "All Apps"
            setTextColor(Color.WHITE)
            textSize = 21f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val settingsBtn = TextView(this).apply {
            text = "⚙"
            setTextColor(Color.WHITE)
            textSize = 15f
            background = createGlassCard("#991E2430", 50f, "#33FFFFFF")
            setPadding(dp(13), dp(7), dp(13), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            }
            attachPressSquish(this)
            setOnClickListener { view -> bounceView(view) { showLauncherSettings() } }
        }
        val closeBtn = TextView(this).apply {
            text = "Close ▼"
            setTextColor(Color.parseColor("#E0E4EC"))
            textSize = 13f
            background = createGlassCard("#991E2430", 50f, "#33FFFFFF")
            setPadding(dp(16), dp(8), dp(16), dp(8))
            attachPressSquish(this)
            setOnClickListener { view -> bounceView(view) { closeDrawer() } }
        }
        drawerHeader.addView(drawerTitle)
        drawerHeader.addView(settingsBtn)
        drawerHeader.addView(closeBtn)
        drawerOverlay.addView(drawerHeader)

        searchBox = EditText(this).apply {
            hint = "Search apps or type math (e.g. 25*4)..."
            setHintTextColor(Color.parseColor("#8E97AA"))
            setTextColor(Color.WHITE)
            textSize = 14f
            isSingleLine = true
            background = createGlassCard("#B3161A22", 50f, "#26FFFFFF")
            setPadding(dp(20), dp(12), dp(20), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString()?.trim().orEmpty()
                updateCalculatorCard(query)
                renderDrawerApps(query)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        drawerOverlay.addView(searchBox)

        calcResultCard = TextView(this).apply {
            visibility = View.GONE
            setTextColor(Color.parseColor("#6BFFB8"))
            textSize = 18f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            background = createGlassCard("#CC1A2420", 18f, "#4D6BFFB8")
            setPadding(dp(18), dp(12), dp(18), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        drawerOverlay.addView(calcResultCard)

        val drawerScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false
        }
        drawerGrid = GridLayout(this).apply {
            columnCount = if (focusMode) 1 else gridColumns
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        drawerScroll.addView(drawerGrid)
        drawerOverlay.addView(drawerScroll)

        rootFrame.addView(homeContainer)
        rootFrame.addView(drawerOverlay)
        setContentView(rootFrame)

        updateStackedWidget()
        updateOriginIsland()
        loadInstalledApps()
        loadHiddenAndCustomLabels()
        loadPinnedApps()
        renderBigFolder()
        renderDock()
        renderHomeApps()
        renderDrawerApps("")
        playEntranceAnimation()
    }
    private fun animateIslandChange(view: View) {
        view.animate().scaleX(0.92f).scaleY(0.92f).alpha(0.7f).setDuration(100).setInterpolator(fluidIn)
            .withEndAction {
                updateOriginIsland()
                view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(getAnimDuration(260)).setInterpolator(springSettle).start()
            }.start()
    }

    private fun playEntranceAnimation() {
        val views = listOf(originIsland, widgetRow, quickToggleRow, bigFolderCard, drawerHandle, dockLayout)
        views.forEachIndexed { index, v ->
            v.alpha = 0f
            v.translationY = if (index < 3) -28f else 36f
            v.scaleX = 0.96f
            v.scaleY = 0.96f
            v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(getAnimDuration(460)).setStartDelay((index * 45).toLong())
                .setInterpolator(fluidOut).withLayer().start()
        }
    }

    private fun openDrawer() {
        if (isDrawerOpen) return
        isDrawerOpen = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            homeContainer.setRenderEffect(RenderEffect.createBlurEffect(24f, 24f, Shader.TileMode.CLAMP))
        }
        homeContainer.animate().scaleX(0.90f).scaleY(0.90f).alpha(0.28f)
            .setDuration(getAnimDuration(320)).setInterpolator(fluidOut).withLayer().start()
        drawerOverlay.visibility = View.VISIBLE
        drawerOverlay.translationY = 320f
        drawerOverlay.alpha = 0f
        drawerOverlay.animate().translationY(0f).alpha(1f)
            .setDuration(getAnimDuration(380)).setInterpolator(fluidOut).withLayer().start()
        drawerHeader.translationY = -18f
        drawerHeader.alpha = 0f
        drawerHeader.animate().translationY(0f).alpha(1f)
            .setDuration(getAnimDuration(300)).setStartDelay(50).setInterpolator(fluidOut).start()
        animateGridChildren(drawerGrid, maxAnimated = 28, stepDelay = 12L)
    }

    private fun closeDrawer() {
        if (!isDrawerOpen) return
        isDrawerOpen = false
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(searchBox.windowToken, 0)
        searchBox.setText("")
        calcResultCard.visibility = View.GONE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            homeContainer.setRenderEffect(null)
        }
        homeContainer.animate().scaleX(1f).scaleY(1f).alpha(1f)
            .setDuration(getAnimDuration(340)).setInterpolator(springSettle).withLayer().start()
        drawerOverlay.animate().translationY(380f).alpha(0f)
            .setDuration(getAnimDuration(240)).setInterpolator(fluidIn).withLayer()
            .withEndAction { drawerOverlay.visibility = View.GONE }.start()
    }

    private fun animateGridChildren(grid: GridLayout, maxAnimated: Int = 20, stepDelay: Long = 16L) {
        val count = grid.childCount.coerceAtMost(maxAnimated)
        for (i in 0 until count) {
            val child = grid.getChildAt(i)
            child.alpha = 0f
            child.scaleX = 0.86f
            child.scaleY = 0.86f
            child.translationY = 26f
            child.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(getAnimDuration(360)).setStartDelay(i * stepDelay)
                .setInterpolator(fluidOut).withLayer().start()
        }
    }

    private fun attachPressSquish(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).setInterpolator(fluidOut).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(springSettle).start()
            }
            false
        }
    }

    private fun bounceView(view: View, onEnd: (() -> Unit)? = null) {
        view.animate().scaleX(0.91f).scaleY(0.91f).setDuration(75).setInterpolator(fluidIn)
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(getAnimDuration(260)).setInterpolator(springSettle)
                    .withEndAction { onEnd?.invoke() }.start()
            }.start()
    }

    private fun animateAndLaunch(view: View, pkgName: String) {
        view.animate().scaleX(0.86f).scaleY(0.86f).setDuration(70).setInterpolator(fluidIn)
            .withEndAction {
                view.animate().scaleX(1.04f).scaleY(1.04f).setDuration(getAnimDuration(130)).setInterpolator(springSettle)
                    .withEndAction {
                        view.animate().scaleX(1f).scaleY(1f).setDuration(90).setInterpolator(fluidOut).start()
                        packageManager.getLaunchIntentForPackage(pkgName)?.let { startActivity(it) }
                    }.start()
            }.start()
    }

    private fun createQuickTogglePill(label: String, bgHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            background = createGlassCard(bgHex, 50f, "#26FFFFFF")
            setPadding(dp(8), dp(9), dp(8), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            }
            attachPressSquish(this)
            setOnClickListener { view -> bounceView(view) { onClick() } }
        }
    }

    private fun toggleFlashlight() {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                isTorchOn = !isTorchOn
                cm.setTorchMode(cameraId, isTorchOn)
                torchBtn.text = if (isTorchOn) "Torch: ON" else "Flashlight"
                torchBtn.setTextColor(if (isTorchOn) Color.parseColor("#6BFFB8") else Color.WHITE)
                torchBtn.background = createGlassCard(
                    if (isTorchOn) "#CC1E352B" else "#991A202C", 50f,
                    if (isTorchOn) "#666BFFB8" else "#26FFFFFF"
                )
            } else {
                Toast.makeText(this, "Flashlight not available", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Could not toggle flashlight", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getSoundModeLabel(): String {
        return try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            when (am.ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> "Silent"
                AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                else -> "Sound"
            }
        } catch (_: Exception) { "Sound" }
    }

    private fun cycleSoundMode() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.ringerMode = when (am.ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            soundBtn.text = getSoundModeLabel()
        } catch (_: Exception) {
            Toast.makeText(this, "Grant Do Not Disturb access for Silent mode", Toast.LENGTH_SHORT).show()
        }
    }

    private fun renderBigFolder() {
        bigFolderCard.removeAllViews()
        if (focusMode) {
            bigFolderCard.visibility = View.GONE
            return
        }
        bigFolderCard.visibility = View.VISIBLE
        bigFolderCard.addView(TextView(this).apply {
            text = "Quick Folder"
            setTextColor(Color.parseColor("#B0B8C9"))
            textSize = 11f
            setPadding(dp(4), 0, 0, dp(8))
        })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        for (app in allApps.filter { !hiddenPackages.contains(it.packageName) }.take(4)) {
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(4)
                    marginEnd = dp(4)
                }
                attachPressSquish(this)
                setOnClickListener { view -> animateAndLaunch(view, app.packageName) }
            }
            val iconFrame = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                background = createGlassCard("#99101319", getIconRadius() - 2f, "#24FFFFFF")
                layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
                setPadding(dp(8), dp(8), dp(8), dp(8))
            }
            iconFrame.addView(ImageView(this).apply {
                setImageDrawable(app.icon)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            })
            tile.addView(iconFrame)
            if (showLabels) {
                tile.addView(TextView(this).apply {
                    text = getDisplayLabel(app)
                    setTextColor(Color.parseColor("#DDE3EE"))
                    textSize = 10f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    setPadding(0, dp(4), 0, 0)
                })
            }
            row.addView(tile)
        }
        bigFolderCard.addView(row)
    }

    private fun updateOriginIsland() {
        val nowTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        val dot = if (lastIsCharging) "⚡" else "●"
        originIsland.text = if (isIslandExpanded) {
            val (ram, storage) = getSystemStatsPair()
            "$dot $nowTime  •  RAM $ram  •  Free $storage"
        } else {
            if (lastBatteryPct >= 0) "$dot  $nowTime  •  $lastBatteryPct%" else "$dot  $nowTime"
        }
    }

    private fun flipStackedWidget() {
        clockCard.animate().scaleY(0.12f).alpha(0.35f).setDuration(110).setInterpolator(fluidIn)
            .withEndAction {
                isClockStackShowingStats = !isClockStackShowingStats
                updateStackedWidget()
                clockCard.animate().scaleY(1f).alpha(1f).setDuration(260).setInterpolator(springSettle).start()
            }.start()
    }

    private fun updateStackedWidget() {
        if (isClockStackShowingStats) {
            val (ram, storage) = getSystemStatsPair()
            clockTitleText.textSize = 24f
            clockTitleText.text = "$ram Free"
            clockSubText.text = "Storage Free: $storage  •  Tap for Clock"
        } else {
            val now = Date()
            clockTitleText.textSize = 36f
            clockTitleText.text = SimpleDateFormat("hh:mm", Locale.getDefault()).format(now)
            clockSubText.text = SimpleDateFormat("EEEE, dd MMM", Locale.getDefault()).format(now) + "  •  Tap for RAM"
        }
    }

    private fun getSystemStatsPair(): Pair<String, String> {
        return try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val freeRamGb = mi.availMem / (1024.0 * 1024.0 * 1024.0)
            val stat = StatFs(Environment.getDataDirectory().path)
            val freeStorageGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
            Pair(String.format(Locale.getDefault(), "%.1f GB", freeRamGb), String.format(Locale.getDefault(), "%.1f GB", freeStorageGb))
        } catch (_: Exception) { Pair("--", "--") }
    }
    private fun updateCalculatorCard(query: String) {
        val result = evalSimpleMath(query)
        if (result != null) {
            calcResultCard.text = "=  $result"
            calcResultCard.visibility = View.VISIBLE
        } else {
            calcResultCard.visibility = View.GONE
        }
    }

    private fun evalSimpleMath(input: String): String? {
        val clean = input.replace(" ", "")
        val match = Regex("^(-?\\d+(?:\\.\\d+)?)([+\\-*/])(-?\\d+(?:\\.\\d+)?)$").find(clean) ?: return null
        val a = match.groupValues[1].toDoubleOrNull() ?: return null
        val op = match.groupValues[2]
        val b = match.groupValues[3].toDoubleOrNull() ?: return null
        val res = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b != 0.0) a / b else return null
            else -> return null
        }
        return if (res % 1.0 == 0.0) res.toLong().toString() else String.format(Locale.getDefault(), "%.2f", res)
    }

    private fun expandNotificationShade() {
        try {
            val service = getSystemService("statusbar")
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            statusBarManager.getMethod("expandNotificationsPanel").invoke(service)
        } catch (_: Exception) {}
    }

    private fun getScrimColor(): Int = when (glassTheme) {
        "obsidian" -> Color.parseColor("#CC050608")
        "midnight" -> Color.parseColor("#66081224")
        else -> Color.parseColor("#330B0D12")
    }

    private fun getCardBgHex(): String = when (glassTheme) {
        "obsidian" -> "#D90D0F14"
        "midnight" -> "#B3101D33"
        else -> "#B3161A22"
    }

    private fun getCardAltBgHex(): String = when (glassTheme) {
        "obsidian" -> "#D913161D"
        "midnight" -> "#B3162845"
        else -> "#B31E2430"
    }

    private fun loadSettings() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        iconShape = prefs.getString(KEY_ICON_SHAPE, "squircle") ?: "squircle"
        iconSizeDp = prefs.getInt(KEY_ICON_SIZE, 60)
        gridColumns = prefs.getInt(KEY_COLUMNS, 4)
        showLabels = prefs.getBoolean(KEY_SHOW_LABELS, true)
        animMode = prefs.getString(KEY_ANIM_MODE, "bouncy") ?: "bouncy"
        glassTheme = prefs.getString(KEY_GLASS_THEME, "liquid") ?: "liquid"
        focusMode = prefs.getBoolean(KEY_FOCUS_MODE, false)
    }

    private fun saveSettings() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_ICON_SHAPE, iconShape)
            .putInt(KEY_ICON_SIZE, iconSizeDp)
            .putInt(KEY_COLUMNS, gridColumns)
            .putBoolean(KEY_SHOW_LABELS, showLabels)
            .putString(KEY_ANIM_MODE, animMode)
            .putString(KEY_GLASS_THEME, glassTheme)
            .putBoolean(KEY_FOCUS_MODE, focusMode)
            .apply()
    }

    private fun loadHiddenAndCustomLabels() {
        hiddenPackages.clear()
        customLabels.clear()
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hiddenCsv = prefs.getString(KEY_HIDDEN, "").orEmpty()
        if (hiddenCsv.isNotEmpty()) {
            hiddenCsv.split(",").filter { it.isNotBlank() }.forEach { hiddenPackages.add(it) }
        }
        prefs.all.forEach { (k, v) ->
            if (k.startsWith(KEY_RENAME_PREFIX) && v is String && v.isNotBlank()) {
                customLabels[k.removePrefix(KEY_RENAME_PREFIX)] = v
            }
        }
    }

    private fun saveHiddenApps() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_HIDDEN, hiddenPackages.joinToString(","))
            .apply()
    }

    private fun getDisplayLabel(app: AppItem): String = customLabels[app.packageName] ?: app.label

    private fun showLauncherSettings() {
        val options = arrayOf(
            "Focus / Minimal Mode: ${if (focusMode) "ON" else "OFF"}",
            "Glass Theme: ${glassTheme.replaceFirstChar { it.uppercase() }}",
            "Icon Shape: ${iconShape.replaceFirstChar { it.uppercase() }}",
            "Icon Size: ${iconSizeDp}dp",
            "Grid Columns: $gridColumns",
            "App Labels: ${if (showLabels) "Shown" else "Hidden"}",
            "Animation Style: ${animMode.replaceFirstChar { it.uppercase() }}",
            "Hidden Apps Vault (${hiddenPackages.size})"
        )
        AlertDialog.Builder(this)
            .setTitle("Origin Launcher v6.1 Settings")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> { focusMode = !focusMode; applySettingsAndRefresh() }
                    1 -> {
                        val themes = arrayOf("Liquid", "Midnight", "Obsidian")
                        AlertDialog.Builder(this).setTitle("Choose Glass Theme")
                            .setItems(themes) { _, t -> glassTheme = themes[t].lowercase(); applySettingsAndRefresh() }.show()
                    }
                    2 -> {
                        val shapes = arrayOf("Squircle", "Circle", "Square")
                        AlertDialog.Builder(this).setTitle("Choose Icon Shape")
                            .setItems(shapes) { _, s -> iconShape = shapes[s].lowercase(); applySettingsAndRefresh() }.show()
                    }
                    3 -> {
                        val sizes = arrayOf("Compact (50dp)", "Normal (60dp)", "Large (70dp)")
                        val vals = intArrayOf(50, 60, 70)
                        AlertDialog.Builder(this).setTitle("Choose Icon Size")
                            .setItems(sizes) { _, s -> iconSizeDp = vals[s]; applySettingsAndRefresh() }.show()
                    }
                    4 -> {
                        val cols = arrayOf("3 Columns", "4 Columns", "5 Columns")
                        val vals = intArrayOf(3, 4, 5)
                        AlertDialog.Builder(this).setTitle("Choose Grid Columns")
                            .setItems(cols) { _, c -> gridColumns = vals[c]; applySettingsAndRefresh() }.show()
                    }
                    5 -> { showLabels = !showLabels; applySettingsAndRefresh() }
                    6 -> {
                        val modes = arrayOf("Normal", "Bouncy", "Ultra")
                        AlertDialog.Builder(this).setTitle("Choose Animation Style")
                            .setItems(modes) { _, m ->
                                animMode = modes[m].lowercase()
                                saveSettings()
                                Toast.makeText(this, "Animation: ${modes[m]}", Toast.LENGTH_SHORT).show()
                            }.show()
                    }
                    7 -> showHiddenAppsVault()
                }
            }
            .setNegativeButton("Done", null).show()
    }

    private fun showHiddenAppsVault() {
        val hiddenList = allApps.filter { hiddenPackages.contains(it.packageName) }
        if (hiddenList.isEmpty()) {
            Toast.makeText(this, "No hidden apps yet", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Hidden Apps Vault (Tap to Unhide)")
            .setItems(hiddenList.map { getDisplayLabel(it) }.toTypedArray()) { _, idx ->
                val app = hiddenList[idx]
                hiddenPackages.remove(app.packageName)
                saveHiddenApps()
                renderBigFolder()
                renderHomeApps()
                renderDrawerApps(searchBox.text.toString().trim())
                Toast.makeText(this, "${getDisplayLabel(app)} unhidden", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Close", null).show()
    }

    private fun showRenameDialog(app: AppItem) {
        val input = EditText(this).apply { setText(getDisplayLabel(app)); setSelection(text.length) }
        AlertDialog.Builder(this)
            .setTitle("Rename ${app.label}")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val newName = input.text.toString().trim()
                val editor = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                if (newName.isEmpty() || newName == app.label) {
                    customLabels.remove(app.packageName)
                    editor.remove(KEY_RENAME_PREFIX + app.packageName)
                } else {
                    customLabels[app.packageName] = newName
                    editor.putString(KEY_RENAME_PREFIX + app.packageName, newName)
                }
                editor.apply()
                renderBigFolder()
                renderHomeApps()
                renderDrawerApps(searchBox.text.toString().trim())
            }.setNegativeButton("Cancel", null).show()
    }

    private fun applySettingsAndRefresh() {
        saveSettings()
        homeContainer.setBackgroundColor(getScrimColor())
        clockCard.background = createGlassCard(getCardBgHex(), 26f, "#33FFFFFF")
        batteryCard.background = createGlassCard(getCardAltBgHex(), 26f, "#33FFFFFF")
        bigFolderCard.background = createGlassCard(getCardBgHex(), 26f, "#33FFFFFF")
        homeGrid.columnCount = if (focusMode) 1 else gridColumns
        drawerGrid.columnCount = if (focusMode) 1 else gridColumns
        renderBigFolder()
        renderHomeApps()
        renderDrawerApps(searchBox.text.toString().trim())
        renderDock()
        Toast.makeText(this, "Settings updated!", Toast.LENGTH_SHORT).show()
    }

    private fun getIconRadius(): Float = when (iconShape) {
        "circle" -> (iconSizeDp / 2).toFloat()
        "square" -> 12f
        else -> 20f
    }

    private fun getAnimDuration(baseMs: Long): Long = when (animMode) {
        "normal" -> (baseMs * 0.72f).toLong()
        "ultra" -> (baseMs * 1.3f).toLong()
        else -> baseMs
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (isDrawerOpen) closeDrawer()
    }

    private fun loadInstalledApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        allApps = pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.loadIcon(pm)) }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun loadPinnedApps() {
        pinnedPackages.clear()
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_PINNED)) {
            allApps.take(4).forEach { pinnedPackages.add(it.packageName) }
            savePinnedApps()
        } else {
            val csv = prefs.getString(KEY_PINNED, "").orEmpty()
            if (csv.isNotEmpty()) {
                csv.split(",").forEach { pkg -> if (allApps.any { it.packageName == pkg }) pinnedPackages.add(pkg) }
            }
        }
    }

    private fun savePinnedApps() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PINNED, pinnedPackages.joinToString(",")).apply()
    }

    private fun renderHomeApps() {
        homeGrid.removeAllViews()
        pinnedPackages.filter { !hiddenPackages.contains(it) }
            .mapNotNull { pkg -> allApps.firstOrNull { it.packageName == pkg } }
            .forEach { homeGrid.addView(createAppIconView(it, isOnHome = true)) }
        animateGridChildren(homeGrid, maxAnimated = 16, stepDelay = 24L)
    }

    private fun renderDrawerApps(query: String) {
        drawerGrid.removeAllViews()
        val visible = allApps.filter { !hiddenPackages.contains(it.packageName) }
        val filtered = if (query.isEmpty()) visible
        else visible.filter { getDisplayLabel(it).lowercase(Locale.getDefault()).contains(query.lowercase(Locale.getDefault())) }
        filtered.forEach { drawerGrid.addView(createAppIconView(it, isOnHome = false)) }
    }

    private fun createAppIconView(app: AppItem, isOnHome: Boolean): LinearLayout {
        if (focusMode) {
            return LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(14), dp(12), dp(14))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = ViewGroup.LayoutParams.MATCH_PARENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                }
                attachPressSquish(this)
                setOnClickListener { view -> animateAndLaunch(view, app.packageName) }
                setOnLongClickListener { showAppOptionsDialog(app, isOnHome); true }
                addView(TextView(context).apply {
                    text = getDisplayLabel(app)
                    setTextColor(Color.WHITE)
                    textSize = 18f
                    typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                })
            }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(10), dp(4), dp(10))
            layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            }
            attachPressSquish(this)
            setOnClickListener { view -> animateAndLaunch(view, app.packageName) }
            setOnLongClickListener { showAppOptionsDialog(app, isOnHome); true }
            val iconFrame = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                background = createGlassCard("#B3181C24", getIconRadius(), "#24FFFFFF")
                layoutParams = LinearLayout.LayoutParams(dp(iconSizeDp), dp(iconSizeDp))
                setPadding(dp(10), dp(10), dp(10), dp(10))
            }
            iconFrame.addView(ImageView(context).apply {
                setImageDrawable(app.icon)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            })
            addView(iconFrame)
            if (showLabels) {
                addView(TextView(context).apply {
                    text = getDisplayLabel(app)
                    setTextColor(Color.parseColor("#F2F4F8"))
                    textSize = 11f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    setPadding(dp(2), dp(6), dp(2), 0)
                })
            }
        }
    }

    private fun showAppOptionsDialog(app: AppItem, isOnHome: Boolean) {
        val options = if (isOnHome) arrayOf("Remove from Home Screen", "Rename App", "Hide App", "App Info", "Launcher Settings")
        else if (pinnedPackages.contains(app.packageName)) arrayOf("Remove from Home Screen", "Rename App", "Hide App", "App Info")
        else arrayOf("Add to Home Screen", "Rename App", "Hide App", "App Info")

        AlertDialog.Builder(this).setTitle(getDisplayLabel(app)).setItems(options) { _, which ->
            when (options[which]) {
                "Add to Home Screen" -> {
                    if (!pinnedPackages.contains(app.packageName)) {
                        pinnedPackages.add(app.packageName); savePinnedApps(); renderHomeApps()
                        Toast.makeText(this, "${getDisplayLabel(app)} added to Home", Toast.LENGTH_SHORT).show()
                    }
                }
                "Remove from Home Screen" -> {
                    pinnedPackages.remove(app.packageName); savePinnedApps(); renderHomeApps()
                    Toast.makeText(this, "${getDisplayLabel(app)} removed from Home", Toast.LENGTH_SHORT).show()
                }
                "Rename App" -> showRenameDialog(app)
                "Hide App" -> {
                    hiddenPackages.add(app.packageName); saveHiddenApps(); renderBigFolder(); renderHomeApps()
                    renderDrawerApps(searchBox.text.toString().trim())
                    Toast.makeText(this, "${getDisplayLabel(app)} hidden", Toast.LENGTH_SHORT).show()
                }
                "App Info" -> openAppInfo(app.packageName)
                "Launcher Settings" -> showLauncherSettings()
            }
        }.show()
    }

    private fun renderDock() {
        dockLayout.removeAllViews()
        val keywords = listOf("phone", "dial", "message", "sms", "chrome", "browser", "camera")
        val dockApps = mutableListOf<AppItem>()
        for (kw in keywords) {
            val match = allApps.firstOrNull { !dockApps.contains(it) && !hiddenPackages.contains(it.packageName) && (it.label.lowercase().contains(kw) || it.packageName.lowercase().contains(kw)) }
            if (match != null) dockApps.add(match)
            if (dockApps.size == 4) break
        }
        if (dockApps.size < 4) {
            for (app in allApps) {
                if (!dockApps.contains(app) && !hiddenPackages.contains(app.packageName)) dockApps.add(app)
                if (dockApps.size == 4) break
            }
        }
        for (app in dockApps) {
            val iconFrame = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                background = createGlassCard("#80222733", getIconRadius() - 2f, "#26FFFFFF")
                layoutParams = LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginStart = dp(6); marginEnd = dp(6) }
                setPadding(dp(9), dp(9), dp(9), dp(9))
                attachPressSquish(this)
                setOnClickListener { view -> animateAndLaunch(view, app.packageName) }
                setOnLongClickListener { openAppInfo(app.packageName); true }
            }
            iconFrame.addView(ImageView(this).apply {
                setImageDrawable(app.icon)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            })
            dockLayout.addView(iconFrame)
        }
    }

    private fun openAppInfo(pkgName: String) {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", pkgName, null)
        })
    }

    override fun onResume() {
        super.onResume()
        updateStackedWidget()
        updateOriginIsland()
        soundBtn.text = getSoundModeLabel()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        registerReceiver(timeReceiver, IntentFilter(Intent.ACTION_TIME_TICK))
    }

    override fun onPause() {
        super.onPause()
        try { unregisterReceiver(batteryReceiver); unregisterReceiver(timeReceiver) } catch (_: Exception) {}
    }

    private fun createGlassCard(bgHex: String, radiusDp: Float, strokeHex: String): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor(bgHex))
            cornerRadius = dp(radiusDp.toInt()).toFloat()
            setStroke(dp(1), Color.parseColor(strokeHex))
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
