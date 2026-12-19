package com.origin.customlauncher

import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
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
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var rootFrame: FrameLayout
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
    private lateinit var homeGrid: GridLayout
    private lateinit var dockScroll: HorizontalScrollView
    private lateinit var dockLayout: LinearLayout

    private lateinit var drawerOverlay: LinearLayout
    private lateinit var drawerScroll: ScrollView
    private lateinit var drawerContentContainer: LinearLayout
    private lateinit var searchBarContainer: LinearLayout
    private lateinit var searchBox: EditText
    private lateinit var calcResultCard: TextView
    private lateinit var popupOverlay: FrameLayout

    // Edge Panel
    private lateinit var edgeHandle: View
    private lateinit var edgePanelOverlay: FrameLayout
    private lateinit var edgePanelCard: LinearLayout
    private var isEdgePanelOpen = false

    private var allApps: List<AppItem> = emptyList()
    private val pinnedPackages = mutableListOf<String>()
    private val hiddenPackages = mutableSetOf<String>()
    private val customLabels = mutableMapOf<String, String>()
    private val customIcons = mutableMapOf<String, BitmapDrawable>()
    private var pendingIconPkg: String? = null
    private val REQ_PICK_ICON = 9001

    private var isDrawerOpen = false
    private var isClockStackShowingStats = false
    private var isIslandExpanded = false
    private var isTorchOn = false
    private var isLaunchingApp = false
    private var lastBatteryPct = -1
    private var lastIsCharging = false

    private val PREFS_NAME = "origin_launcher_prefs"
    private val KEY_PINNED = "pinned_apps_csv"
    private val KEY_HIDDEN = "hidden_apps_csv"
    private val KEY_RENAME_PREFIX = "rename_"
    private val KEY_ICON_SHAPE = "icon_shape"
    private val KEY_ICON_THEME = "icon_theme"
    private val KEY_ICON_SIZE = "icon_size_dp"
    private val KEY_LABEL_SIZE = "label_size_sp"
    private val KEY_COLUMNS = "grid_columns"
    private val KEY_SHOW_LABELS = "show_labels"
    private val KEY_ANIM_MODE = "anim_mode"
    private val KEY_GLASS_THEME = "glass_theme"
    private val KEY_SHOW_SEARCH = "show_search_bar"
    private val KEY_SEARCH_POS = "search_bar_pos"
    private val KEY_DRAWER_STYLE = "drawer_style"
    private val KEY_FOLDER_STYLE = "folder_style"
    private val KEY_DRAWER_BG = "drawer_bg"
    private val KEY_DOCK_COUNT = "dock_count"
    private val KEY_DOCK_STYLE = "dock_style"

    private var iconShape = "squircle"   // squircle, circle, square, teardrop
    private var iconTheme = "liquid"     // liquid, dark, light, tinted
    private var iconSizeDp = 56
    private var labelSizeSp = 11f
    private var gridColumns = 4          // 3, 4, 5
    private var showLabels = true
    private var animMode = "bouncy"
    private var glassTheme = "obsidian"
    private var showSearchBar = true
    private var searchBarPosition = "bottom"
    private var drawerStyle = "cards"    // cards, grid, list
    private var folderStyle = "grid"     // grid, stack, fan
    private var drawerBgMode = "dark"    // dark, translucent, oled
    private var dockIconCount = 4
    private var dockStyle = "glass"      // glass, light, clear

    private val fluidOut = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    private val fluidIn = PathInterpolator(0.4f, 0f, 0.9f, 0.3f)
    private val springSettle = PathInterpolator(0.18f, 0.9f, 0.25f, 1.06f)

    data class AppItem(
        val label: String,
        val packageName: String,
        val icon: android.graphics.drawable.Drawable,
        val category: String
    )

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            lastIsCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            if (level != -1 && scale != -1) {
                lastBatteryPct = (level * 100) / scale
                batteryPercentText.text = "$lastBatteryPct%"
                batteryPercentText.setTextColor(when {
                    lastIsCharging -> Color.parseColor("#6BFFB8")
                    lastBatteryPct <= 20 -> Color.parseColor("#FF6B6B")
                    else -> Color.WHITE
                })
                batteryStatusText.text = if (lastIsCharging) "Charging" else "Battery"
                updateOriginIsland()
            }
        }
    }

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateStackedWidget(); updateOriginIsland()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadSettings()
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        // Swipe up = App Library | Swipe left from right = App Library / Edge | Swipe down = Notifications
        val homeGestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 != null && !isDrawerOpen && !isEdgePanelOpen) {
                    val diffY = e2.y - e1.y
                    val diffX = e2.x - e1.x
                    when {
                        diffY < -80 && kotlin.math.abs(velocityY) > 100 -> { openDrawer(); return true }
                        diffX < -100 && kotlin.math.abs(velocityX) > 120 -> { openDrawer(); return true }
                        diffY > 110 && kotlin.math.abs(velocityY) > 140 -> { expandNotificationShade(); return true }
                    }
                }
                return false
            }
        })

        rootFrame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setOnTouchListener { _, event -> homeGestureDetector.onTouchEvent(event); false }
        }

        // ==================== HOME SCREEN ====================
        homeContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getScrimColor())
            setPadding(dp(14), dp(40), dp(14), dp(16))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setOnTouchListener { _, event -> homeGestureDetector.onTouchEvent(event); false }
            setOnLongClickListener { showLauncherSettings(); true }
        }

        originIsland = TextView(this).apply {
            text = "●  Origin Launcher"
            setTextColor(Color.WHITE); textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); gravity = Gravity.CENTER
            background = createShapeBg("#D90E1117", 50f, "#33FFFFFF", false)
            setPadding(dp(18), dp(7), dp(18), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10)
            }
            attachPressSquish(this)
            setOnClickListener { v -> isIslandExpanded = !isIslandExpanded; animateIslandChange(v) }
        }
        homeContainer.addView(originIsland)

        widgetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        clockCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createShapeBg(getCardBgHex(), 26f, "#33FFFFFF", false)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.65f).apply { marginEnd = dp(10) }
            attachPressSquish(this); setOnClickListener { flipStackedWidget() }; setOnLongClickListener { showLauncherSettings(); true }
        }
        clockTitleText = TextView(this).apply { setTextColor(Color.WHITE); textSize = 36f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); includeFontPadding = false }
        clockSubText = TextView(this).apply { setTextColor(Color.parseColor("#B0B8C9")); textSize = 12f; setPadding(0, dp(4), 0, 0) }
        clockCard.addView(clockTitleText); clockCard.addView(clockSubText)

        batteryCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = createShapeBg(getCardAltBgHex(), 26f, "#33FFFFFF", false)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            attachPressSquish(this)
            setOnClickListener { v -> bounceView(v) { try { startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) } catch (_: Exception) {} } }
        }
        batteryPercentText = TextView(this).apply { text = "--%"; setTextColor(Color.WHITE); textSize = 24f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) }
        batteryStatusText = TextView(this).apply { text = "Battery"; setTextColor(Color.parseColor("#9AA3B5")); textSize = 12f }
        batteryCard.addView(batteryPercentText); batteryCard.addView(batteryStatusText)
        widgetRow.addView(clockCard); widgetRow.addView(batteryCard)
        homeContainer.addView(widgetRow)

        quickToggleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        }
        torchBtn = createQuickTogglePill("Flashlight") { toggleFlashlight() }
        soundBtn = createQuickTogglePill(getSoundModeLabel()) { cycleSoundMode() }
        quickToggleRow.addView(torchBtn); quickToggleRow.addView(soundBtn)
        quickToggleRow.addView(createQuickTogglePill("Settings") { showLauncherSettings() })
        homeContainer.addView(quickToggleRow)

        homeGrid = GridLayout(this).apply {
            columnCount = gridColumns
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            setOnTouchListener { _, event -> homeGestureDetector.onTouchEvent(event); false }
        }
        homeContainer.addView(homeGrid)

        val drawerHandle = TextView(this).apply {
            text = "▲  Swipe up or right for App Library"
            setTextColor(Color.parseColor("#CCFFFFFF")); textSize = 11f; gravity = Gravity.CENTER
            background = createShapeBg("#66151820", 50f, "#26FFFFFF", false)
            setPadding(dp(16), dp(6), dp(16), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(8)
            }
            attachPressSquish(this); setOnClickListener { v -> bounceView(v) { openDrawer() } }
        }
        homeContainer.addView(drawerHandle)

        // Glassmorphism Dock
        dockScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        dockLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        dockScroll.addView(dockLayout)
        homeContainer.addView(dockScroll)

        // ==================== EDGE PANEL HANDLE & OVERLAY ====================
        edgeHandle = View(this).apply {
            background = createShapeBg("#99FFFFFF", 50f, "#00000000", false)
            layoutParams = FrameLayout.LayoutParams(dp(5), dp(68), Gravity.END or Gravity.CENTER_VERTICAL).apply {
                marginEnd = dp(3)
            }
            setOnClickListener { openEdgePanel() }
        }

        edgePanelOverlay = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#80000000"))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            visibility = View.GONE; isClickable = true
            setOnClickListener { closeEdgePanel() }
        }
        edgePanelCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createShapeBg("#E6161922", 26f, "#33FFFFFF", false)
            setPadding(dp(12), dp(16), dp(12), dp(16))
            layoutParams = FrameLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.CENTER_VERTICAL).apply {
                marginEnd = dp(10)
            }
            isClickable = true
        }
        edgePanelOverlay.addView(edgePanelCard)

        // ==================== APP LIBRARY / DRAWER ====================
        drawerOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getDrawerBgColor())
            setPadding(dp(12), dp(40), dp(12), dp(14))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            visibility = View.GONE; isClickable = true
        }
        drawerScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isVerticalScrollBarEnabled = false
        }
        drawerContentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        drawerScroll.addView(drawerContentContainer)

        calcResultCard = TextView(this).apply {
            visibility = View.GONE; setTextColor(Color.parseColor("#6BFFB8")); textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = createShapeBg("#CC1A2420", 20f, "#4D6BFFB8", false)
            setPadding(dp(18), dp(10), dp(18), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8); topMargin = dp(6) }
        }

        searchBarContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = createShapeBg("#E61C1E24", 50f, "#26FFFFFF", false)
            setPadding(dp(16), dp(4), dp(8), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply { topMargin = dp(6); bottomMargin = dp(8) }
        }
        searchBox = EditText(this).apply {
            hint = "Search App Library"
            setHintTextColor(Color.parseColor("#8E939E"))
            setTextColor(Color.WHITE); textSize = 15f; isSingleLine = true; background = null
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString()?.trim().orEmpty()
                updateCalculatorCard(query); renderDrawerContent(query)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        searchBarContainer.addView(TextView(this).apply { text = "🔍"; textSize = 15f; setPadding(0, 0, dp(10), 0) })
        searchBarContainer.addView(searchBox)
        searchBarContainer.addView(TextView(this).apply {
            text = "⋮"; setTextColor(Color.parseColor("#B0B5C0")); textSize = 20f
            setPadding(dp(14), dp(6), dp(14), dp(6)); setOnClickListener { showLauncherSettings() }
        })

        popupOverlay = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#B3000000"))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            visibility = View.GONE; isClickable = true
            setOnClickListener { hideQuickPopup() }
        }

        layoutDrawerViews()
        rootFrame.addView(homeContainer)
        rootFrame.addView(edgeHandle)
        rootFrame.addView(drawerOverlay)
        rootFrame.addView(edgePanelOverlay)
        rootFrame.addView(popupOverlay)
        setContentView(rootFrame)

        updateStackedWidget(); updateOriginIsland()
        loadInstalledApps(); loadHiddenLabelsAndCustomIcons(); loadPinnedApps()
        renderDock(); renderHomeApps(); renderDrawerContent(""); renderEdgePanel()
        playEntranceAnimation()
    }
    private fun layoutDrawerViews() {
        drawerOverlay.setBackgroundColor(getDrawerBgColor())
        drawerOverlay.removeAllViews()
        if (showSearchBar && searchBarPosition == "top") {
            drawerOverlay.addView(searchBarContainer); drawerOverlay.addView(calcResultCard); drawerOverlay.addView(drawerScroll)
        } else if (showSearchBar && searchBarPosition == "bottom") {
            drawerOverlay.addView(drawerScroll); drawerOverlay.addView(calcResultCard); drawerOverlay.addView(searchBarContainer)
        } else {
            drawerOverlay.addView(drawerScroll)
            val bottomRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            }
            bottomRow.addView(TextView(this).apply {
                text = "⚙ Settings"; setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER
                background = createShapeBg("#E61C1E24", 50f, "#26FFFFFF", false)
                setPadding(dp(20), dp(12), dp(20), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                setOnClickListener { showLauncherSettings() }
            })
            bottomRow.addView(TextView(this).apply {
                text = "Close ▼"; setTextColor(Color.parseColor("#B0B5C0")); textSize = 13f; gravity = Gravity.CENTER
                background = createShapeBg("#E61C1E24", 50f, "#26FFFFFF", false)
                setPadding(dp(20), dp(12), dp(20), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { closeDrawer() }
            })
            drawerOverlay.addView(bottomRow)
        }
    }

    private fun openEdgePanel() {
        isEdgePanelOpen = true
        edgePanelOverlay.visibility = View.VISIBLE
        edgePanelCard.translationX = 180f; edgePanelCard.alpha = 0f
        edgePanelCard.animate().translationX(0f).alpha(1f).setDuration(260).setInterpolator(fluidOut).start()
    }

    private fun closeEdgePanel() {
        if (!isEdgePanelOpen) return
        isEdgePanelOpen = false
        edgePanelCard.animate().translationX(180f).alpha(0f).setDuration(200).setInterpolator(fluidIn)
            .withEndAction { edgePanelOverlay.visibility = View.GONE }.start()
    }

    private fun renderEdgePanel() {
        edgePanelCard.removeAllViews()
        edgePanelCard.addView(TextView(this).apply {
            text = "EDGE"; setTextColor(Color.parseColor("#8E939E")); textSize = 10f; gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(10))
        })
        allApps.filter { !hiddenPackages.contains(it.packageName) }.take(5).forEach { app ->
            val iconBox = createStyledIcon(app, 48)
            val lp = LinearLayout.LayoutParams(dp(48), dp(48)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(10) }
            iconBox.layoutParams = lp
            iconBox.setOnClickListener { v -> closeEdgePanel(); animateAndLaunch(v, app.packageName) }
            edgePanelCard.addView(iconBox)
        }
        edgePanelCard.addView(TextView(this).apply {
            text = "⚙"; setTextColor(Color.WHITE); textSize = 18f; gravity = Gravity.CENTER
            background = createShapeBg("#33FFFFFF", 24f, "#1AFFFFFF", false)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(4) }
            setOnClickListener { closeEdgePanel(); showLauncherSettings() }
        })
    }

    private fun renderDrawerContent(query: String) {
        drawerContentContainer.removeAllViews()
        val visible = allApps.filter { !hiddenPackages.contains(it.packageName) }
        val filtered = if (query.isEmpty()) visible else visible.filter {
            getDisplayLabel(it).lowercase(Locale.getDefault()).contains(query.lowercase(Locale.getDefault()))
        }

        if (query.isNotEmpty() || drawerStyle == "grid") {
            val grid = GridLayout(this).apply {
                columnCount = gridColumns
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            filtered.forEach { grid.addView(createAppIconView(it, isOnHome = false, sizeDp = iconSizeDp)) }
            drawerContentContainer.addView(grid)
            return
        }

        if (drawerStyle == "list") {
            filtered.forEach { app ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    attachPressSquish(this)
                    setOnClickListener { v -> animateAndLaunch(v, app.packageName) }
                    setOnLongClickListener { showFloatingActionPopup(app, isOnHome = false); true }
                }
                val iconWrap = createStyledIcon(app, 40)
                iconWrap.layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(14) }
                row.addView(iconWrap)
                row.addView(TextView(this).apply { text = getDisplayLabel(app); setTextColor(Color.WHITE); textSize = labelSizeSp + 4f })
                drawerContentContainer.addView(row)
            }
            return
        }

        val grouped = visible.groupBy { it.category }
        val order = listOf("Social", "Games", "Entertainment", "Productivity", "Utilities", "Shopping", "Travel", "Other")
        val categories = order.filter { !grouped[it].isNullOrEmpty() }
        var i = 0
        while (i < categories.size) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            }
            row.addView(createCategoryFolderCard(categories[i], grouped[categories[i]].orEmpty()))
            if (i + 1 < categories.size) row.addView(createCategoryFolderCard(categories[i + 1], grouped[categories[i + 1]].orEmpty()))
            else row.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp(5) } })
            drawerContentContainer.addView(row)
            i += 2
        }
    }

    private fun createCategoryFolderCard(title: String, apps: List<AppItem>): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createShapeBg("#E614161A", 24f, "#1AFFFFFF", false)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(5); marginEnd = dp(5) }
            setOnClickListener { showCategoryDialog(title, apps) }
            addView(TextView(context).apply {
                text = title; setTextColor(Color.parseColor("#8E939E")); textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); setPadding(dp(2), 0, 0, dp(12))
            })

            if (folderStyle == "stack" || folderStyle == "fan") {
                val frame = FrameLayout(context).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(96)) }
                apps.take(3).reversed().forEachIndexed { idx, app ->
                    val icon = createStyledIcon(app, 54)
                    val lp = FrameLayout.LayoutParams(dp(54), dp(54), Gravity.CENTER)
                    if (folderStyle == "stack") {
                        lp.marginEnd = dp((2 - idx) * 14)
                        icon.translationX = (idx - 1) * 26f
                        icon.scaleX = 0.85f + (idx * 0.08f); icon.scaleY = 0.85f + (idx * 0.08f)
                    } else {
                        icon.rotation = (idx - 1) * 18f
                        icon.translationX = (idx - 1) * 32f
                    }
                    icon.layoutParams = lp
                    frame.addView(icon)
                }
                addView(frame)
            } else {
                val grid2x2 = GridLayout(context).apply {
                    columnCount = 2; layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                for (idx in 0 until 3) {
                    val app = apps.getOrNull(idx)
                    val slot = FrameLayout(context).apply {
                        layoutParams = GridLayout.LayoutParams().apply { width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f); setMargins(dp(4), dp(4), dp(4), dp(4)) }
                    }
                    if (app != null) slot.addView(createStyledIcon(app, 52))
                    grid2x2.addView(slot)
                }
                val miniSlot = GridLayout(context).apply {
                    columnCount = 2; layoutParams = GridLayout.LayoutParams().apply { width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f); setMargins(dp(6), dp(6), dp(6), dp(6)) }
                }
                apps.drop(3).take(4).forEach { app ->
                    val iv = ImageView(context).apply {
                        setImageDrawable(getAppIcon(app)); background = createShapeBg("#33FFFFFF", 14f, "#00000000", false)
                        setPadding(dp(2), dp(2), dp(2), dp(2))
                        layoutParams = GridLayout.LayoutParams().apply { width = dp(24); height = dp(24); setMargins(dp(3), dp(3), dp(3), dp(3)) }
                        setOnClickListener { v -> animateAndLaunch(v, app.packageName) }
                    }
                    applyIconThemeFilter(iv)
                    miniSlot.addView(iv)
                }
                grid2x2.addView(miniSlot)
                addView(grid2x2)
            }
        }
    }

    private fun getAppIcon(app: AppItem): android.graphics.drawable.Drawable = customIcons[app.packageName] ?: app.icon

    private fun getIconBgHex(): String = when (iconTheme) {
        "light" -> "#E6F4F6FA"
        "dark" -> "#E612141A"
        "tinted" -> "#CC162436"
        else -> "#33FFFFFF" // liquid glass
    }

    private fun applyIconThemeFilter(iv: ImageView) {
        when (iconTheme) {
            "tinted" -> iv.setColorFilter(Color.parseColor("#88D4FF"), PorterDuff.Mode.MULTIPLY)
            "dark" -> iv.setColorFilter(Color.parseColor("#D0D4DC"), PorterDuff.Mode.MULTIPLY)
            else -> iv.clearColorFilter()
        }
    }

    private fun createStyledIcon(app: AppItem, sizeDp: Int): LinearLayout {
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = createShapeBg(getIconBgHex(), getShapeRadius(sizeDp), "#26FFFFFF", iconShape == "teardrop")
            layoutParams = FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp), Gravity.CENTER)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            attachPressSquish(this)
            setOnClickListener { v -> animateAndLaunch(v, app.packageName) }
            setOnLongClickListener { showFloatingActionPopup(app, isOnHome = false); true }
            val iv = ImageView(context).apply {
                setImageDrawable(getAppIcon(app))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            applyIconThemeFilter(iv)
            addView(iv)
        }
    }

    private fun showFloatingActionPopup(app: AppItem, isOnHome: Boolean) {
        popupOverlay.removeAllViews(); popupOverlay.visibility = View.VISIBLE
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = createShapeBg("#F21C1E24", 24f, "#26FFFFFF", false)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply { marginStart = dp(18); marginEnd = dp(18) }
            isClickable = true
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), 0, dp(4), dp(12)) }
        header.addView(ImageView(this).apply { setImageDrawable(getAppIcon(app)); layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) } })
        header.addView(TextView(this).apply { text = getDisplayLabel(app); setTextColor(Color.WHITE); textSize = 16f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) })
        card.addView(header)

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; background = createShapeBg("#CC272A32", 18f, "#1AFFFFFF", false); setPadding(dp(4), dp(10), dp(4), dp(10))
        }
        val isPinned = pinnedPackages.contains(app.packageName)
        actionRow.addView(createPopupActionIcon(if (isPinned) "−" else "＋", if (isPinned) "Remove" else "Home") {
            hideQuickPopup(); if (isPinned) pinnedPackages.remove(app.packageName) else pinnedPackages.add(app.packageName); savePinnedApps(); renderHomeApps()
        })
        actionRow.addView(createPopupActionIcon("ⓘ", "Info") { hideQuickPopup(); openAppInfo(app.packageName) })
        actionRow.addView(createPopupActionIcon("✎", "Rename") { hideQuickPopup(); showRenameDialog(app) })
        actionRow.addView(createPopupActionIcon("🖼", "Icon") { hideQuickPopup(); pickCustomIconFromGallery(app.packageName) })
        actionRow.addView(createPopupActionIcon("⊘", "Hide") {
            hideQuickPopup(); hiddenPackages.add(app.packageName); saveHiddenApps()
            renderHomeApps(); renderDrawerContent(searchBox.text.toString().trim()); renderEdgePanel()
            Toast.makeText(this, "${getDisplayLabel(app)} hidden", Toast.LENGTH_SHORT).show()
        })
        card.addView(actionRow)
        popupOverlay.addView(card)
        card.scaleX = 0.85f; card.scaleY = 0.85f; card.alpha = 0f
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220).setInterpolator(springSettle).start()
    }

    private fun pickCustomIconFromGallery(pkgName: String) {
        pendingIconPkg = pkgName
        val intent = Intent(Intent.ACTION_PICK).apply { type = "image/*" }
        startActivityForResult(intent, REQ_PICK_ICON)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_ICON && resultCode == RESULT_OK && data?.data != null && pendingIconPkg != null) {
            try {
                val pkg = pendingIconPkg!!
                val inputStream = contentResolver.openInputStream(data.data!!)
                val bmp = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()
                if (bmp != null) {
                    val scaled = Bitmap.createScaledBitmap(bmp, 144, 144, true)
                    val file = File(filesDir, "icon_$pkg.png")
                    FileOutputStream(file).use { scaled.compress(Bitmap.CompressFormat.PNG, 95, it) }
                    customIcons[pkg] = BitmapDrawable(resources, scaled)
                    renderHomeApps(); renderDrawerContent(searchBox.text.toString().trim()); renderDock(); renderEdgePanel()
                    Toast.makeText(this, "Custom icon saved!", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {
                Toast.makeText(this, "Could not set custom icon", Toast.LENGTH_SHORT).show()
            }
            pendingIconPkg = null
        }
    }

    private fun createPopupActionIcon(symbol: String, label: String, onClick: () -> Unit): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        setOnClickListener { onClick() }
        addView(TextView(context).apply { text = symbol; setTextColor(Color.WHITE); textSize = 17f })
        addView(TextView(context).apply { text = label; setTextColor(Color.parseColor("#B0B5C0")); textSize = 10f })
    }

    private fun hideQuickPopup() { popupOverlay.visibility = View.GONE }

    private fun showCategoryDialog(title: String, apps: List<AppItem>) {
        AlertDialog.Builder(this).setTitle(title)
            .setItems(apps.map { getDisplayLabel(it) }.toTypedArray()) { _, idx ->
                packageManager.getLaunchIntentForPackage(apps[idx].packageName)?.let { startActivity(it) }
            }.setNegativeButton("Close", null).show()
    }
    private fun animateAndLaunch(view: View, pkgName: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(pkgName) ?: return
        isLaunchingApp = true
        val activeLayer = if (isDrawerOpen) drawerOverlay else homeContainer
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) activeLayer.setRenderEffect(RenderEffect.createBlurEffect(18f, 18f, Shader.TileMode.CLAMP))
        activeLayer.animate().scaleX(0.91f).scaleY(0.91f).alpha(0.35f).setDuration(getAnimDuration(240)).setInterpolator(fluidOut).withLayer().start()
        view.animate().scaleX(0.84f).scaleY(0.84f).setDuration(60).setInterpolator(fluidIn)
            .withEndAction {
                view.animate().scaleX(1.12f).scaleY(1.12f).setDuration(100).setInterpolator(fluidOut)
                    .withEndAction { startActivity(launchIntent, ActivityOptions.makeScaleUpAnimation(view, 0, 0, view.width, view.height).toBundle()) }.start()
            }.start()
    }

    private fun restoreFromAppReturn() {
        if (!isLaunchingApp) return; isLaunchingApp = false
        val activeLayer = if (isDrawerOpen) drawerOverlay else homeContainer
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) activeLayer.setRenderEffect(null)
        activeLayer.scaleX = 0.91f; activeLayer.scaleY = 0.91f; activeLayer.alpha = 0.35f
        activeLayer.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(getAnimDuration(320)).setInterpolator(springSettle).withLayer().start()
    }

    private fun openDrawer() {
        if (isDrawerOpen) return; isDrawerOpen = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) homeContainer.setRenderEffect(RenderEffect.createBlurEffect(22f, 22f, Shader.TileMode.CLAMP))
        homeContainer.animate().scaleX(0.90f).scaleY(0.90f).alpha(0.30f).setDuration(getAnimDuration(300)).setInterpolator(fluidOut).withLayer().start()
        drawerOverlay.visibility = View.VISIBLE; drawerOverlay.translationY = 300f; drawerOverlay.alpha = 0f
        drawerOverlay.animate().translationY(0f).alpha(1f).setDuration(getAnimDuration(360)).setInterpolator(fluidOut).withLayer().start()
    }

    private fun closeDrawer() {
        if (!isDrawerOpen) return; isDrawerOpen = false
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(searchBox.windowToken, 0)
        searchBox.setText(""); calcResultCard.visibility = View.GONE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) homeContainer.setRenderEffect(null)
        homeContainer.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(getAnimDuration(320)).setInterpolator(springSettle).withLayer().start()
        drawerOverlay.animate().translationY(360f).alpha(0f).setDuration(getAnimDuration(220)).setInterpolator(fluidIn).withLayer()
            .withEndAction { drawerOverlay.visibility = View.GONE }.start()
    }

    private fun playEntranceAnimation() {
        listOf(originIsland, widgetRow, quickToggleRow, dockScroll).forEachIndexed { idx, v ->
            v.alpha = 0f; v.translationY = if (idx < 3) -24f else 32f
            v.animate().alpha(1f).translationY(0f).setDuration(getAnimDuration(420)).setStartDelay((idx * 40).toLong()).setInterpolator(fluidOut).withLayer().start()
        }
    }

    private fun attachPressSquish(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(85).setInterpolator(fluidOut).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(springSettle).start()
            }
            false
        }
    }

    private fun bounceView(view: View, onEnd: (() -> Unit)? = null) {
        view.animate().scaleX(0.91f).scaleY(0.91f).setDuration(70).setInterpolator(fluidIn)
            .withEndAction { view.animate().scaleX(1f).scaleY(1f).setDuration(getAnimDuration(240)).setInterpolator(springSettle).withEndAction { onEnd?.invoke() }.start() }.start()
    }

    private fun detectCategory(label: String, pkg: String): String {
        val s = (label + " " + pkg).lowercase(Locale.getDefault())
        return when {
            listOf("whatsapp", "instagram", "twitter", "x.", "facebook", "telegram", "snapchat", "messenger", "phone", "dial", "message", "sms", "contact", "discord").any { s.contains(it) } -> "Social"
            listOf("game", "freefire", "pubg", "bgmi", "chess", "cod", "clash", "ludo").any { s.contains(it) } -> "Games"
            listOf("youtube", "gallery", "photo", "camera", "video", "music", "spotify", "netflix", "mx", "kinemaster", "picsart", "snapseed", "remini").any { s.contains(it) } -> "Entertainment"
            listOf("docs", "sheet", "drive", "note", "keep", "pdf", "office", "word", "excel", "mail", "gmail", "calendar", "meet", "zoom").any { s.contains(it) } -> "Productivity"
            listOf("flipkart", "amazon", "meesho", "myntra", "shop", "pay", "gpay", "phonepe", "paytm", "bank").any { s.contains(it) } -> "Shopping"
            listOf("maps", "uber", "ola", "rapido", "irctc", "rail", "travel", "flight", "booking").any { s.contains(it) } -> "Travel"
            listOf("calc", "clock", "file", "setting", "chrome", "browser", "clean", "recorder", "torch", "compass", "weather").any { s.contains(it) } -> "Utilities"
            else -> "Other"
        }
    }

    private fun createQuickTogglePill(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label; setTextColor(Color.WHITE); textSize = 12f; gravity = Gravity.CENTER
        background = createShapeBg("#991A202C", 50f, "#26FFFFFF", false); setPadding(dp(8), dp(9), dp(8), dp(9))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(3); marginEnd = dp(3) }
        attachPressSquish(this); setOnClickListener { v -> bounceView(v) { onClick() } }
    }

    private fun toggleFlashlight() {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            if (id != null) {
                isTorchOn = !isTorchOn; cm.setTorchMode(id, isTorchOn)
                torchBtn.text = if (isTorchOn) "Torch: ON" else "Flashlight"
                torchBtn.setTextColor(if (isTorchOn) Color.parseColor("#6BFFB8") else Color.WHITE)
            }
        } catch (_: Exception) { Toast.makeText(this, "Could not toggle flashlight", Toast.LENGTH_SHORT).show() }
    }

    private fun getSoundModeLabel(): String = try {
        when ((getSystemService(Context.AUDIO_SERVICE) as AudioManager).ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "Silent"; AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"; else -> "Sound"
        }
    } catch (_: Exception) { "Sound" }

    private fun cycleSoundMode() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.ringerMode = when (am.ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            soundBtn.text = getSoundModeLabel()
        } catch (_: Exception) {}
    }

    private fun animateIslandChange(view: View) {
        view.animate().scaleX(0.92f).scaleY(0.92f).alpha(0.7f).setDuration(100).setInterpolator(fluidIn)
            .withEndAction { updateOriginIsland(); view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(240).setInterpolator(springSettle).start() }.start()
    }

    private fun updateOriginIsland() {
        val nowTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        val dot = if (lastIsCharging) "⚡" else "●"
        originIsland.text = if (isIslandExpanded) {
            val (ram, storage) = getSystemStatsPair(); "$dot $nowTime  •  RAM $ram  •  Free $storage"
        } else {
            if (lastBatteryPct >= 0) "$dot  $nowTime  •  $lastBatteryPct%" else "$dot  $nowTime"
        }
    }

    private fun flipStackedWidget() {
        clockCard.animate().scaleY(0.12f).alpha(0.35f).setDuration(110).setInterpolator(fluidIn)
            .withEndAction { isClockStackShowingStats = !isClockStackShowingStats; updateStackedWidget(); clockCard.animate().scaleY(1f).alpha(1f).setDuration(260).setInterpolator(springSettle).start() }.start()
    }

    private fun updateStackedWidget() {
        if (isClockStackShowingStats) {
            val (ram, storage) = getSystemStatsPair()
            clockTitleText.textSize = 24f; clockTitleText.text = "$ram Free"; clockSubText.text = "Storage Free: $storage  •  Tap for Clock"
        } else {
            val now = Date(); clockTitleText.textSize = 36f; clockTitleText.text = SimpleDateFormat("hh:mm", Locale.getDefault()).format(now)
            clockSubText.text = SimpleDateFormat("EEEE, dd MMM", Locale.getDefault()).format(now) + "  •  Tap for RAM"
        }
    }

    private fun getSystemStatsPair(): Pair<String, String> = try {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager; val mi = ActivityManager.MemoryInfo(); am.getMemoryInfo(mi)
        val stat = StatFs(Environment.getDataDirectory().path)
        Pair(String.format(Locale.getDefault(), "%.1f GB", mi.availMem / (1024.0 * 1024.0 * 1024.0)),
            String.format(Locale.getDefault(), "%.1f GB", (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)))
    } catch (_: Exception) { Pair("--", "--") }

    private fun updateCalculatorCard(query: String) {
        val match = Regex("^(-?\\d+(?:\\.\\d+)?)([+\\-*/])(-?\\d+(?:\\.\\d+)?)$").find(query.replace(" ", ""))
        if (match == null) { calcResultCard.visibility = View.GONE; return }
        val a = match.groupValues[1].toDoubleOrNull() ?: return; val b = match.groupValues[3].toDoubleOrNull() ?: return
        val res = when (match.groupValues[2]) { "+" -> a + b; "-" -> a - b; "*" -> a * b; "/" -> if (b != 0.0) a / b else return; else -> return }
        calcResultCard.text = "=  " + if (res % 1.0 == 0.0) res.toLong().toString() else String.format(Locale.getDefault(), "%.2f", res)
        calcResultCard.visibility = View.VISIBLE
    }

    private fun expandNotificationShade() {
        try { Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(getSystemService("statusbar")) } catch (_: Exception) {}
    }

    private fun getScrimColor(): Int = when (glassTheme) { "obsidian" -> Color.parseColor("#CC050608"); "midnight" -> Color.parseColor("#66081224"); else -> Color.parseColor("#330B0D12") }
    private fun getCardBgHex(): String = when (glassTheme) { "obsidian" -> "#D914161A"; "midnight" -> "#B3101D33"; else -> "#B3161A22" }
    private fun getCardAltBgHex(): String = when (glassTheme) { "obsidian" -> "#D91A1D24"; "midnight" -> "#B3162845"; else -> "#B31E2430" }
    private fun getDrawerBgColor(): Int = when (drawerBgMode) { "translucent" -> Color.parseColor("#B30B0D12"); "oled" -> Color.parseColor("#FF000000"); else -> Color.parseColor("#F5050608") }

    private fun loadSettings() {
        val p = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        iconShape = p.getString(KEY_ICON_SHAPE, "squircle") ?: "squircle"
        iconTheme = p.getString(KEY_ICON_THEME, "liquid") ?: "liquid"
        iconSizeDp = p.getInt(KEY_ICON_SIZE, 56); labelSizeSp = p.getFloat(KEY_LABEL_SIZE, 11f)
        gridColumns = p.getInt(KEY_COLUMNS, 4); showLabels = p.getBoolean(KEY_SHOW_LABELS, true)
        animMode = p.getString(KEY_ANIM_MODE, "bouncy") ?: "bouncy"
        glassTheme = p.getString(KEY_GLASS_THEME, "obsidian") ?: "obsidian"
        showSearchBar = p.getBoolean(KEY_SHOW_SEARCH, true); searchBarPosition = p.getString(KEY_SEARCH_POS, "bottom") ?: "bottom"
        drawerStyle = p.getString(KEY_DRAWER_STYLE, "cards") ?: "cards"
        folderStyle = p.getString(KEY_FOLDER_STYLE, "grid") ?: "grid"
        drawerBgMode = p.getString(KEY_DRAWER_BG, "dark") ?: "dark"
        dockIconCount = p.getInt(KEY_DOCK_COUNT, 4); dockStyle = p.getString(KEY_DOCK_STYLE, "glass") ?: "glass"
    }

    private fun saveSettings() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_ICON_SHAPE, iconShape).putString(KEY_ICON_THEME, iconTheme)
            .putInt(KEY_ICON_SIZE, iconSizeDp).putFloat(KEY_LABEL_SIZE, labelSizeSp)
            .putInt(KEY_COLUMNS, gridColumns).putBoolean(KEY_SHOW_LABELS, showLabels).putString(KEY_ANIM_MODE, animMode)
            .putString(KEY_GLASS_THEME, glassTheme).putBoolean(KEY_SHOW_SEARCH, showSearchBar).putString(KEY_SEARCH_POS, searchBarPosition)
            .putString(KEY_DRAWER_STYLE, drawerStyle).putString(KEY_FOLDER_STYLE, folderStyle)
            .putString(KEY_DRAWER_BG, drawerBgMode).putInt(KEY_DOCK_COUNT, dockIconCount).putString(KEY_DOCK_STYLE, dockStyle).apply()
    }

    private fun loadHiddenLabelsAndCustomIcons() {
        hiddenPackages.clear(); customLabels.clear(); customIcons.clear()
        val p = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        p.getString(KEY_HIDDEN, "").orEmpty().split(",").filter { it.isNotBlank() }.forEach { hiddenPackages.add(it) }
        p.all.forEach { (k, v) -> if (k.startsWith(KEY_RENAME_PREFIX) && v is String && v.isNotBlank()) customLabels[k.removePrefix(KEY_RENAME_PREFIX)] = v }
        filesDir.listFiles()?.forEach { f ->
            if (f.name.startsWith("icon_") && f.name.endsWith(".png")) {
                val pkg = f.name.removePrefix("icon_").removeSuffix(".png")
                BitmapFactory.decodeFile(f.absolutePath)?.let { customIcons[pkg] = BitmapDrawable(resources, it) }
            }
        }
    }

    private fun saveHiddenApps() { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_HIDDEN, hiddenPackages.joinToString(",")).apply() }
    private fun getDisplayLabel(app: AppItem): String = customLabels[app.packageName] ?: app.label

    private fun showLauncherSettings() {
        val opts = arrayOf(
            "Icon Theme: $iconTheme (Light/Dark/Tinted/Liquid)",
            "Icon Shape: $iconShape",
            "Icon Size: ${iconSizeDp}dp",
            "Folder Preview Style: $folderStyle (Grid/Stack/Fan)",
            "Grid Columns: $gridColumns (3 / 4 / 5)",
            "Dock Icons: $dockIconCount",
            "Dock Style: $dockStyle",
            "Drawer Style: $drawerStyle",
            "Search Bar: ${if (showSearchBar) "Shown" else "Hidden"}",
            "Search Position: $searchBarPosition",
            "Animation Style: $animMode",
            "Hidden Apps Vault (${hiddenPackages.size})"
        )
        AlertDialog.Builder(this).setTitle("Origin Launcher v9.0 Settings").setItems(opts) { _, w ->
            when (w) {
                0 -> { val t = arrayOf("Liquid", "Dark", "Light", "Tinted"); AlertDialog.Builder(this).setItems(t) { _, i -> iconTheme = t[i].lowercase(); applySettings() }.show() }
                1 -> { val s = arrayOf("Squircle", "Circle", "Square", "Teardrop"); AlertDialog.Builder(this).setItems(s) { _, i -> iconShape = s[i].lowercase(); applySettings() }.show() }
                2 -> { val sz = arrayOf("46dp", "56dp", "66dp"); val v = intArrayOf(46, 56, 66); AlertDialog.Builder(this).setItems(sz) { _, i -> iconSizeDp = v[i]; applySettings() }.show() }
                3 -> { val f = arrayOf("Grid", "Stack", "Fan"); AlertDialog.Builder(this).setItems(f) { _, i -> folderStyle = f[i].lowercase(); applySettings() }.show() }
                4 -> { val c = arrayOf("3x4", "4x4", "5x4"); val v = intArrayOf(3, 4, 5); AlertDialog.Builder(this).setItems(c) { _, i -> gridColumns = v[i]; applySettings() }.show() }
                5 -> { val dc = arrayOf("4 Apps", "5 Apps", "6 Apps"); val v = intArrayOf(4, 5, 6); AlertDialog.Builder(this).setItems(dc) { _, i -> dockIconCount = v[i]; applySettings() }.show() }
                6 -> { val ds = arrayOf("Glass", "Light", "Clear"); AlertDialog.Builder(this).setItems(ds) { _, i -> dockStyle = ds[i].lowercase(); applySettings() }.show() }
                7 -> { val dr = arrayOf("Cards", "Grid", "List"); AlertDialog.Builder(this).setItems(dr) { _, i -> drawerStyle = dr[i].lowercase(); applySettings() }.show() }
                8 -> { showSearchBar = !showSearchBar; if (!showSearchBar) searchBox.setText(""); applySettings() }
                9 -> { searchBarPosition = if (searchBarPosition == "bottom") "top" else "bottom"; applySettings() }
                10 -> { val a = arrayOf("Normal", "Bouncy", "Ultra"); AlertDialog.Builder(this).setItems(a) { _, i -> animMode = a[i].lowercase(); saveSettings() }.show() }
                11 -> showHiddenAppsVault()
            }
        }.setNegativeButton("Done", null).show()
    }

    private fun applySettings() {
        saveSettings(); homeContainer.setBackgroundColor(getScrimColor())
        homeGrid.columnCount = gridColumns
        layoutDrawerViews(); renderHomeApps(); renderDrawerContent(searchBox.text.toString().trim()); renderDock(); renderEdgePanel()
    }

    private fun showHiddenAppsVault() {
        val list = allApps.filter { hiddenPackages.contains(it.packageName) }
        if (list.isEmpty()) { Toast.makeText(this, "No hidden apps", Toast.LENGTH_SHORT).show(); return }
        AlertDialog.Builder(this).setTitle("Hidden Apps (Tap to Unhide)")
            .setItems(list.map { getDisplayLabel(it) }.toTypedArray()) { _, i ->
                hiddenPackages.remove(list[i].packageName); saveHiddenApps()
                renderHomeApps(); renderDrawerContent(searchBox.text.toString().trim()); renderEdgePanel()
            }.setNegativeButton("Close", null).show()
    }

    private fun showRenameDialog(app: AppItem) {
        val input = EditText(this).apply { setText(getDisplayLabel(app)); setSelection(text.length) }
        AlertDialog.Builder(this).setTitle("Rename ${app.label}").setView(input)
            .setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                val ed = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                if (name.isEmpty() || name == app.label) { customLabels.remove(app.packageName); ed.remove(KEY_RENAME_PREFIX + app.packageName) }
                else { customLabels[app.packageName] = name; ed.putString(KEY_RENAME_PREFIX + app.packageName, name) }
                ed.apply(); renderHomeApps(); renderDrawerContent(searchBox.text.toString().trim())
            }.setNegativeButton("Cancel", null).show()
    }

    private fun getShapeRadius(size: Int = iconSizeDp): Float = when (iconShape) { "circle", "teardrop" -> (size / 2).toFloat(); "square" -> 10f; else -> 16f }
    private fun createShapeBg(bgHex: String, radiusDp: Float, strokeHex: String, isTeardrop: Boolean): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE; setColor(Color.parseColor(bgHex))
        val r = dp(radiusDp.toInt()).toFloat()
        if (isTeardrop) cornerRadii = floatArrayOf(r, r, r, r, dp(6).toFloat(), dp(6).toFloat(), r, r) else cornerRadius = r
        setStroke(dp(1), Color.parseColor(strokeHex))
    }
    private fun getAnimDuration(baseMs: Long): Long = when (animMode) { "normal" -> (baseMs * 0.72f).toLong(); "ultra" -> (baseMs * 1.3f).toLong(); else -> baseMs }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            if (popupOverlay.visibility == View.VISIBLE) hideQuickPopup()
            if (isEdgePanelOpen) closeEdgePanel()
            if (isDrawerOpen) closeDrawer()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            popupOverlay.visibility == View.VISIBLE -> hideQuickPopup()
            isEdgePanelOpen -> closeEdgePanel()
            isDrawerOpen -> closeDrawer()
            else -> moveTaskToBack(false)
        }
    }

    private fun loadInstalledApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        allApps = pm.queryIntentActivities(intent, 0).filter { it.activityInfo.packageName != packageName }
            .map { val lbl = it.loadLabel(pm).toString(); val pkg = it.activityInfo.packageName; AppItem(lbl, pkg, it.loadIcon(pm), detectCategory(lbl, pkg)) }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun loadPinnedApps() {
        pinnedPackages.clear(); val p = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!p.contains(KEY_PINNED)) { allApps.take(4).forEach { pinnedPackages.add(it.packageName) }; savePinnedApps() }
        else p.getString(KEY_PINNED, "").orEmpty().split(",").forEach { pkg -> if (allApps.any { it.packageName == pkg }) pinnedPackages.add(pkg) }
    }

    private fun savePinnedApps() { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_PINNED, pinnedPackages.joinToString(",")).apply() }

    private fun renderHomeApps() {
        homeGrid.removeAllViews()
        pinnedPackages.filter { !hiddenPackages.contains(it) }.mapNotNull { pkg -> allApps.firstOrNull { it.packageName == pkg } }
            .forEach { homeGrid.addView(createAppIconView(it, isOnHome = true, sizeDp = iconSizeDp)) }
    }

    private fun createAppIconView(app: AppItem, isOnHome: Boolean, sizeDp: Int): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(2), dp(6), dp(2), dp(6))
        layoutParams = GridLayout.LayoutParams().apply { width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) }
        attachPressSquish(this); setOnClickListener { v -> animateAndLaunch(v, app.packageName) }; setOnLongClickListener { showFloatingActionPopup(app, isOnHome); true }
        val iconFrame = createStyledIcon(app, sizeDp)
        iconFrame.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        addView(iconFrame)
        if (showLabels) addView(TextView(context).apply {
            text = getDisplayLabel(app); setTextColor(Color.parseColor("#F2F4F8")); textSize = labelSizeSp
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER; setPadding(dp(2), dp(4), dp(2), 0)
        })
    }

    private fun renderDock() {
        dockLayout.removeAllViews()
        val dockBg = when (dockStyle) { "light" -> "#44FFFFFF"; "clear" -> "#00000000"; else -> "#CC151820" }
        dockScroll.background = createShapeBg(dockBg, 28f, if (dockStyle == "clear") "#00000000" else "#33FFFFFF", false)
        val keywords = listOf("phone", "dial", "message", "sms", "chrome", "browser", "camera", "whatsapp")
        val dockApps = mutableListOf<AppItem>()
        for (kw in keywords) {
            val match = allApps.firstOrNull { !dockApps.contains(it) && !hiddenPackages.contains(it.packageName) && (it.label.lowercase().contains(kw) || it.packageName.lowercase().contains(kw)) }
            if (match != null) dockApps.add(match); if (dockApps.size == dockIconCount) break
        }
        if (dockApps.size < dockIconCount) allApps.forEach { if (!dockApps.contains(it) && !hiddenPackages.contains(it.packageName) && dockApps.size < dockIconCount) dockApps.add(it) }
        dockApps.forEach { app ->
            val iconFrame = createStyledIcon(app, 50)
            iconFrame.layoutParams = LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginStart = dp(6); marginEnd = dp(6) }
            iconFrame.setOnLongClickListener { showFloatingActionPopup(app, isOnHome = true); true }
            dockLayout.addView(iconFrame)
        }
    }

    private fun openAppInfo(pkgName: String) { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { data = Uri.fromParts("package", pkgName, null) }) }
    override fun onResume() { super.onResume(); restoreFromAppReturn(); updateStackedWidget(); updateOriginIsland(); soundBtn.text = getSoundModeLabel(); registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)); registerReceiver(timeReceiver, IntentFilter(Intent.ACTION_TIME_TICK)) }
    override fun onPause() { super.onPause(); try { unregisterReceiver(batteryReceiver); unregisterReceiver(timeReceiver) } catch (_: Exception) {} }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
