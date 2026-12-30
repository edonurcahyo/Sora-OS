package com.soraos.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.soraos.launcher.system.AppItem
import com.soraos.launcher.system.AppRepository
import com.soraos.launcher.system.HomeEntryData
import com.soraos.launcher.system.HomeFolderData
import com.soraos.launcher.system.HomeLayoutData
import com.soraos.launcher.system.MediaWidgetPlacement
import com.soraos.launcher.system.SettingsStore
import com.soraos.launcher.system.SoraSettingsData
import com.soraos.launcher.system.WidgetPlacement
import com.soraos.launcher.theme.SoraPalette
import com.soraos.launcher.theme.SoraTheme
import com.soraos.launcher.ui.AppDrawerOverlay
import com.soraos.launcher.ui.HomeEditOverlay
import com.soraos.launcher.ui.PageIndicatorView
import com.soraos.launcher.ui.SettingsActivity
import com.soraos.launcher.ui.SoraFolderTile
import com.soraos.launcher.ui.SoraIconTile
import com.soraos.launcher.ui.WidgetsPageView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var store: SettingsStore
    private lateinit var repository: AppRepository
    private lateinit var settings: SoraSettingsData
    private lateinit var palette: SoraPalette

    private lateinit var appWidgetHost: AppWidgetHost
    private lateinit var appWidgetManager: AppWidgetManager
    private var widgets: MutableList<WidgetPlacement> = mutableListOf()
    private var mediaWidgets: MutableList<MediaWidgetPlacement> = mutableListOf()

    private lateinit var rootFrame: FrameLayout
    private lateinit var homeScrim: View
    private lateinit var pager: ViewPager2
    private lateinit var bottomArea: LinearLayout
    private lateinit var pageIndicator: PageIndicatorView
    private lateinit var searchPill: LinearLayout
    private lateinit var dockContainer: LinearLayout
    private lateinit var folderOverlay: FrameLayout
    private lateinit var drawerOverlay: AppDrawerOverlay
    private lateinit var homeEditOverlay: HomeEditOverlay
    private lateinit var gestureDetector: GestureDetector

    private val pagerAdapter = HomePagerAdapter()
    private val bgExecutor = Executors.newSingleThreadExecutor()

    private var allApps: List<AppItem> = emptyList()
    private var homeLayout: HomeLayoutData = HomeLayoutData(emptyList(), listOf(emptyList()))
    private var topInsetPx = 0
    private var bottomInsetPx = 0

    private var clockTextRef: TextView? = null
    private var dateTextRef: TextView? = null
    private var pkgReceiver: BroadcastReceiver? = null
    private var timeReceiver: BroadcastReceiver? = null

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEEE, d MMM", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        store = SettingsStore(this)
        repository = AppRepository(this)
        settings = store.load()
        palette = SoraTheme.resolve(this, settings.themeMode, settings.accentColor)
        widgets = store.loadWidgets().toMutableList()
        mediaWidgets = store.loadMediaWidgets().toMutableList()

        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = AppWidgetHost(this, APPWIDGET_HOST_ID)

        buildUi()
        setupBackNavigation()
        setupGestures()

        pkgReceiver = repository.registerPackageReceiver { reloadAllApps() }
        registerTimeReceiver()

        reloadAllApps()
    }

    private fun buildUi() {
        rootFrame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Subtle atmospheric gradient scrim for readable Home Screen text over any wallpaper
        homeScrim = View(this).apply {
            setBackgroundColor(Color.parseColor("#24000000"))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        pager = ViewPager2(this).apply {
            adapter = pagerAdapter
            offscreenPageLimit = 1
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    pageIndicator.setCurrent(position)
                }
            })
        }

        bottomArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(
                SoraTheme.dp(this@MainActivity, 16f),
                SoraTheme.dp(this@MainActivity, 4f),
                SoraTheme.dp(this@MainActivity, 16f),
                SoraTheme.dp(this@MainActivity, 12f)
            )
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }

        pageIndicator = PageIndicatorView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                SoraTheme.dp(this@MainActivity, 24f)
            )
            onDotClick = { idx -> pager.setCurrentItem(idx, true) }
        }

        // Visible Search Pill affordance (ensures drawer/search never rely purely on gestures)
        searchPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = SoraTheme.dp(this@MainActivity, 36f)
            setPadding(
                SoraTheme.dp(this@MainActivity, 16f),
                SoraTheme.dp(this@MainActivity, 6f),
                SoraTheme.dp(this@MainActivity, 16f),
                SoraTheme.dp(this@MainActivity, 6f)
            )
            contentDescription = getString(R.string.open_drawer_cd)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                SoraTheme.dp(this@MainActivity, 36f)
            ).apply {
                topMargin = SoraTheme.dp(this@MainActivity, 4f)
                bottomMargin = SoraTheme.dp(this@MainActivity, 12f)
            }
            setOnClickListener { drawerOverlay.openDrawer(focusSearch = true) }

            val icon = ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.ic_search)
                setColorFilter(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(
                    SoraTheme.dp(this@MainActivity, 14f),
                    SoraTheme.dp(this@MainActivity, 14f)
                )
            }
            val label = TextView(this@MainActivity).apply {
                text = getString(R.string.search_pill_label)
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = SoraTheme.dp(this@MainActivity, 6f)
                }
            }
            addView(icon)
            addView(label)
        }

        // Frosted Glass Bottom Dock
        dockContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(
                SoraTheme.dp(this@MainActivity, 10f),
                SoraTheme.dp(this@MainActivity, 8f),
                SoraTheme.dp(this@MainActivity, 10f),
                SoraTheme.dp(this@MainActivity, 8f)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                SoraTheme.dp(this@MainActivity, 80f)
            )
        }

        bottomArea.addView(pageIndicator)
        bottomArea.addView(searchPill)
        bottomArea.addView(dockContainer)

        drawerOverlay = AppDrawerOverlay(
            context = this,
            repository = repository,
            onLaunchApp = { app ->
                launchAndFeedback(app)
                drawerOverlay.closeDrawer()
            },
            onLongPressApp = { app, _ -> showAppActionDialog(app) },
            onOpenSettings = {
                drawerOverlay.closeDrawer {
                    startActivity(Intent(this, SettingsActivity::class.java))
                }
            },
            onVisibilityChanged = { isOpen ->
                val dur = SoraTheme.effectiveAnimDuration(this, if (isOpen) 180L else 160L, settings.animationScale)
                val targetAlpha = if (isOpen) 0f else 1f
                if (dur == 0L) {
                    pager.alpha = targetAlpha
                    bottomArea.alpha = targetAlpha
                    pager.visibility = if (isOpen) View.INVISIBLE else View.VISIBLE
                    bottomArea.visibility = if (isOpen) View.INVISIBLE else View.VISIBLE
                } else {
                    if (!isOpen) {
                        pager.visibility = View.VISIBLE
                        bottomArea.visibility = View.VISIBLE
                    }
                    pager.animate().alpha(targetAlpha).setDuration(dur)
                        .withEndAction { if (isOpen) pager.visibility = View.INVISIBLE }.start()
                    bottomArea.animate().alpha(targetAlpha).setDuration(dur)
                        .withEndAction { if (isOpen) bottomArea.visibility = View.INVISIBLE }.start()
                }
            },
            onClose = { drawerOverlay.closeDrawer() }
        ).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        folderOverlay = FrameLayout(this).apply {
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setBackgroundColor(Color.parseColor("#88020617"))
            setOnClickListener { closeFolderOverlay() }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        homeEditOverlay = HomeEditOverlay(
            context = this,
            onWallpaper = {
                runCatching {
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Choose Wallpaper"))
                }
            },
            onHome = { homeEditOverlay.hide() },
            onWidgets = {
                homeEditOverlay.hide()
                pager.setCurrentItem(homeLayout.pages.size, true)
            },
            onSettings = {
                homeEditOverlay.hide()
                startActivity(Intent(this, SettingsActivity::class.java))
            },
            onDone = { homeEditOverlay.hide() }
        ).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        rootFrame.addView(homeScrim)
        rootFrame.addView(pager)
        rootFrame.addView(bottomArea)
        rootFrame.addView(folderOverlay)
        rootFrame.addView(drawerOverlay)
        rootFrame.addView(homeEditOverlay)
        setContentView(rootFrame)

        ViewCompat.setOnApplyWindowInsetsListener(rootFrame) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            topInsetPx = bars.top
            bottomInsetPx = bars.bottom
            bottomArea.setPadding(
                SoraTheme.dp(this, 16f),
                SoraTheme.dp(this, 4f),
                SoraTheme.dp(this, 16f),
                bottomInsetPx + SoraTheme.dp(this, 12f)
            )
            drawerOverlay.applyInsets(topInsetPx, bottomInsetPx)
            pagerAdapter.notifyDataSetChanged()
            insets
        }

        applyThemeStyles()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    drawerOverlay.visibility == View.VISIBLE -> drawerOverlay.closeDrawer()
                    folderOverlay.visibility == View.VISIBLE -> closeFolderOverlay()
                    pager.currentItem != 0 -> pager.setCurrentItem(0, true)
                    // Home launchers do not exit on back press.
                }
            }
        })
    }

    @SuppressLint("ClickableViewAccessibility")
    private var isPagerDragging = false
    private var lastTapAt = 0L
    private var lastTapX = 0f
    private var lastTapY = 0f

    private fun setupGestures() {
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrollStateChanged(state: Int) {
                isPagerDragging = state != ViewPager2.SCROLL_STATE_IDLE
            }
        })
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onLongPress(e: MotionEvent) {
                if (!isPagerDragging && drawerOverlay.visibility != View.VISIBLE && e.y > topInsetPx + SoraTheme.dpF(this@MainActivity, 40f)) {
                    homeEditOverlay.show()
                }
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null || drawerOverlay.visibility == View.VISIBLE) return false
                val dy = e2.y - e1.y
                val dx = e2.x - e1.x
                // Avoid conflicting with Android 13 horizontal edge back gesture
                val edgeGuard = SoraTheme.dpF(this@MainActivity, 28f)
                if (e1.x < edgeGuard || e1.x > rootFrame.width - edgeGuard) return false

                if (abs(dy) > abs(dx) * 1.3f && abs(dy) > SoraTheme.dpF(this@MainActivity, 56f)) {
                    if (dy < 0 && velocityY < -350f) {
                        drawerOverlay.openDrawer(focusSearch = false)
                        return true
                    } else if (dy > 0 && velocityY > 350f) {
                        if (settings.swipeDownAction == "notifications") {
                            expandNotifications()
                        } else {
                            drawerOverlay.openDrawer(focusSearch = true)
                        }
                        return true
                    }
                }
                return false
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (drawerOverlay.visibility != View.VISIBLE && folderOverlay.visibility != View.VISIBLE) {
            gestureDetector.onTouchEvent(ev)
        }
        if (ev.actionMasked == MotionEvent.ACTION_DOWN &&
            homeEditOverlay.visibility != View.VISIBLE
        ) {
            val now = System.currentTimeMillis()
            val isDoubleTap = now - lastTapAt in 1..320 &&
                abs(ev.x - lastTapX) < SoraTheme.dpF(this, 72f) &&
                abs(ev.y - lastTapY) < SoraTheme.dpF(this, 72f)
            if (isDoubleTap) {
                lastTapAt = 0L
                startActivity(Intent(this, com.soraos.launcher.ui.LockScreenActivity::class.java))
            } else {
                lastTapAt = now
                lastTapX = ev.x
                lastTapY = ev.y
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onStop() {
        super.onStop()
        runCatching { appWidgetHost.stopListening() }
    }

    override fun onResume() {
        super.onResume()
        val latest = store.load()
        val changed = latest != settings
        settings = latest
        if (changed) {
            applyThemeStyles()
            reloadAllApps()
        }
        updateClockDisplay()
    }

    override fun onDestroy() {
        super.onDestroy()
        pkgReceiver?.let { runCatching { unregisterReceiver(it) } }
        timeReceiver?.let { runCatching { unregisterReceiver(it) } }
        bgExecutor.shutdownNow()
    }

    private fun applyThemeStyles() {
        palette = SoraTheme.resolve(this, settings.themeMode, settings.accentColor)
        repository.prepareIconPack(settings.iconPackPackage)

        WindowCompat.getInsetsController(window, rootFrame).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        val dockFill = SoraTheme.applyAlpha(
            if (palette.isDark) Color.parseColor("#0F172A") else Color.WHITE,
            settings.dockGlassOpacityPct
        )
        val dockBorder = SoraTheme.applyAlpha(
            if (palette.isDark) Color.WHITE else Color.parseColor("#0F172A"),
            if (palette.isDark) 24 else 16
        )
        dockContainer.background = SoraTheme.glassBackground(
            this,
            dockFill,
            dockBorder,
            999f
        )
        searchPill.visibility = if (settings.showSearchPill) View.VISIBLE else View.GONE
        searchPill.background = SoraTheme.glassBackground(
            this,
            dockFill,
            dockBorder,
            999f
        )
        // Bounded blur on the scrim when drawer/dock renders; safe on Realme C25s
        SoraTheme.applyOptionalBlur(homeScrim, false, 0f)
        renderDock()
        drawerOverlay.applyData(allApps, settings, palette)
        pagerAdapter.notifyDataSetChanged()
    }

    private fun reloadAllApps() {
        val currentSettings = settings
        bgExecutor.execute {
            val apps = repository.discoverApps(currentSettings)
            val layout = repository.computeLayout(apps, currentSettings)
            runOnUiThread {
                allApps = apps
                homeLayout = layout
                renderDock()
                val totalPages = layout.pages.size + 1 // +1 for native Widgets page
                pageIndicator.configure(totalPages, pager.currentItem)
                pagerAdapter.notifyDataSetChanged()
                drawerOverlay.applyData(allApps, settings, palette)
            }
        }
    }

    private fun renderDock() {
        dockContainer.removeAllViews()
        val dockApps = homeLayout.dock
        val dockIconDp = settings.iconSizeDp.coerceIn(44, 58)
        val iconPx = SoraTheme.dp(this, dockIconDp.toFloat())
        dockApps.forEach { app ->
            val tile = SoraIconTile(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                gravity = Gravity.CENTER
            }
            tile.bind(
                app = app,
                iconSizeDp = dockIconDp,
                showLabel = false,
                textColor = Color.WHITE,
                overWallpaper = false,
                animScale = settings.animationScale,
                onClick = { launchAndFeedback(it) },
                onLongClick = { a, _ -> showAppActionDialog(a) }
            )
            tile.iconView.setImageBitmap(repository.loadIcon(app, iconPx, settings.iconShape, settings.iconCornerPct))
            dockContainer.addView(tile)
        }
    }

    private fun openFolderOverlay(folder: HomeFolderData) {
        folderOverlay.removeAllViews()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            setPadding(
                SoraTheme.dp(this@MainActivity, 18f),
                SoraTheme.dp(this@MainActivity, 20f),
                SoraTheme.dp(this@MainActivity, 18f),
                SoraTheme.dp(this@MainActivity, 20f)
            )
            background = SoraTheme.glassBackground(
                this@MainActivity,
                SoraTheme.applyAlpha(if (palette.isDark) Color.parseColor("#111827") else Color.WHITE, 90),
                palette.glassBorder,
                28f
            )
            layoutParams = FrameLayout.LayoutParams(
                (resources.displayMetrics.widthPixels - SoraTheme.dp(this@MainActivity, 44f)),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }
        val title = TextView(this).apply {
            text = folder.name
            setTextColor(palette.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = SoraTheme.dp(this@MainActivity, 16f)
            }
        }
        val cols = if (folder.apps.size <= 4) 2 else 3
        val grid = GridLayout(this).apply {
            columnCount = cols
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val iconPx = SoraTheme.dp(this, 56f)
        folder.apps.forEachIndexed { idx, app ->
            val tile = SoraIconTile(this)
            tile.layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(idx % cols, 1f)
                rowSpec = GridLayout.spec(idx / cols)
                bottomMargin = SoraTheme.dp(this@MainActivity, 12f)
            }
            tile.bind(
                app = app,
                iconSizeDp = 56,
                showLabel = true,
                textColor = palette.textPrimary,
                overWallpaper = false,
                animScale = settings.animationScale,
                onClick = {
                    closeFolderOverlay()
                    launchAndFeedback(it)
                },
                onLongClick = { a, _ -> showAppActionDialog(a) }
            )
            tile.iconView.setImageBitmap(repository.loadIcon(app, iconPx, settings.iconShape, settings.iconCornerPct))
            grid.addView(tile)
        }
        card.addView(title)
        card.addView(grid)
        folderOverlay.addView(card)

        folderOverlay.visibility = View.VISIBLE
        val dur = SoraTheme.effectiveAnimDuration(this, 200L, settings.animationScale)
        if (dur == 0L) {
            folderOverlay.alpha = 1f
            card.scaleX = 1f; card.scaleY = 1f
        } else {
            folderOverlay.alpha = 0f
            card.scaleX = 0.88f; card.scaleY = 0.88f
            folderOverlay.animate().alpha(1f).setDuration(dur).start()
            card.animate().scaleX(1f).scaleY(1f).setDuration(dur).start()
        }
    }

    private fun closeFolderOverlay() {
        val dur = SoraTheme.effectiveAnimDuration(this, 140L, settings.animationScale)
        if (dur == 0L) {
            folderOverlay.visibility = View.GONE
        } else {
            folderOverlay.animate().alpha(0f).setDuration(dur)
                .withEndAction {
                    folderOverlay.visibility = View.GONE
                    folderOverlay.alpha = 1f
                }.start()
        }
    }

    private fun launchAndFeedback(app: AppItem) {
        if (!repository.launchApp(app)) {
            Toast.makeText(this, getString(R.string.launch_error, app.label), Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAppActionDialog(app: AppItem) {
        val inDock = settings.dockPackages.contains(app.packageName) ||
            homeLayout.dock.any { it.packageName == app.packageName }
        val isFav = settings.favoritePackages.contains(app.packageName)

        val actions = mutableListOf(
            if (inDock) getString(R.string.action_remove_dock) else getString(R.string.action_add_dock),
            if (isFav) getString(R.string.action_unfavorite) else getString(R.string.action_favorite),
            getString(R.string.action_hide),
            getString(R.string.action_app_info)
        )
        if (!app.isSystem) actions.add(getString(R.string.action_uninstall))

        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(actions.toTypedArray()) { _, which ->
                when (actions[which]) {
                    getString(R.string.action_add_dock) -> {
                        val next = (settings.dockPackages + app.packageName).distinct().take(settings.dockSize)
                        settings = store.save(settings.copy(dockPackages = next))
                        reloadAllApps()
                    }
                    getString(R.string.action_remove_dock) -> {
                        val next = settings.dockPackages.filterNot { it == app.packageName }
                        settings = store.save(settings.copy(dockPackages = next))
                        reloadAllApps()
                    }
                    getString(R.string.action_favorite) -> {
                        val next = (settings.favoritePackages + app.packageName).distinct()
                        settings = store.save(settings.copy(favoritePackages = next))
                        reloadAllApps()
                    }
                    getString(R.string.action_unfavorite) -> {
                        val next = settings.favoritePackages.filterNot { it == app.packageName }
                        settings = store.save(settings.copy(favoritePackages = next))
                        reloadAllApps()
                    }
                    getString(R.string.action_hide) -> {
                        val next = (settings.hiddenPackages + app.packageName).distinct()
                        settings = store.save(settings.copy(hiddenPackages = next))
                        reloadAllApps()
                    }
                    getString(R.string.action_app_info) -> repository.openAppInfo(app.packageName)
                    getString(R.string.action_uninstall) -> repository.uninstallApp(app.packageName)
                }
            }
            .show()
    }

    private fun showHomeMenuDialog() {
        val items = arrayOf(
            getString(R.string.home_menu_wallpaper),
            getString(R.string.home_menu_widgets),
            getString(R.string.home_menu_settings),
            getString(R.string.home_menu_default),
            getString(R.string.home_menu_reset_layout)
        )
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.app_name))
            .setItems(items) { _, which ->
                when (which) {
                    0 -> runCatching {
                        startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Choose Wallpaper"))
                    }
                    1 -> {
                        pager.setCurrentItem(homeLayout.pages.size, true)
                        startWidgetPicker()
                    }
                    2 -> startActivity(Intent(this, SettingsActivity::class.java))
                    3 -> runCatching {
                        startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                    }
                    4 -> {
                        settings = store.save(settings.copy(dockPackages = emptyList(), hiddenPackages = emptyList()))
                        reloadAllApps()
                    }
                }
            }
            .show()
    }

    private fun startWidgetPicker() {
        val widgetId = appWidgetHost.allocateAppWidgetId()
        val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        @Suppress("DEPRECATION")
        startActivityForResult(pickIntent, REQ_PICK_WIDGET)
    }

    private fun startMediaPicker(type: String) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            this.type = if (type == "photo") "image/*" else "video/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(if (type == "photo") "image/*" else "video/*"))
        }
        val requestCode = if (type == "photo") REQ_PICK_PHOTO else REQ_PICK_VIDEO
        @Suppress("DEPRECATION")
        startActivityForResult(intent, requestCode)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_PHOTO || requestCode == REQ_PICK_VIDEO) {
            if (resultCode == Activity.RESULT_OK) {
                val uri = data?.data
                if (uri != null) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    val type = if (requestCode == REQ_PICK_PHOTO) "photo" else "video"
                    mediaWidgets.add(
                        MediaWidgetPlacement(
                            id = UUID.randomUUID().toString(),
                            type = type,
                            uri = uri.toString()
                        )
                    )
                    store.saveMediaWidgets(mediaWidgets)
                    pagerAdapter.notifyItemChanged(homeLayout.pages.size)
                    pager.setCurrentItem(homeLayout.pages.size, true)
                }
            }
            return
        }
        val widgetId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        if (resultCode == Activity.RESULT_OK && widgetId != -1) {
            when (requestCode) {
                REQ_PICK_WIDGET -> {
                    val info = appWidgetManager.getAppWidgetInfo(widgetId)
                    if (info?.configure != null) {
                        val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                            component = info.configure
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        }
                        startActivityForResult(cfgIntent, REQ_CONFIGURE_WIDGET)
                    } else {
                        saveNewWidget(widgetId)
                    }
                }
                REQ_CONFIGURE_WIDGET -> saveNewWidget(widgetId)
            }
        } else if (widgetId != -1 && (requestCode == REQ_PICK_WIDGET || requestCode == REQ_CONFIGURE_WIDGET)) {
            appWidgetHost.deleteAppWidgetId(widgetId)
        }
    }

    private fun saveNewWidget(widgetId: Int) {
        if (widgets.none { it.appWidgetId == widgetId }) {
            widgets.add(WidgetPlacement(widgetId, 180))
            store.saveWidgets(widgets)
            pagerAdapter.notifyItemChanged(homeLayout.pages.size)
            pager.setCurrentItem(homeLayout.pages.size, true)
        }
    }

    @SuppressLint("WrongConstant")
    private fun expandNotifications() {
        runCatching {
            val sb = getSystemService("statusbar")
            val cls = Class.forName("android.app.StatusBarManager")
            cls.getMethod("expandNotificationsPanel").invoke(sb)
        }.onFailure {
            drawerOverlay.openDrawer(focusSearch = true)
        }
    }

    private fun registerTimeReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                updateClockDisplay()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
        timeReceiver = receiver
    }

    private fun updateClockDisplay() {
        val now = Date()
        clockTextRef?.text = timeFormat.format(now)
        dateTextRef?.text = dateFormat.format(now)
    }

    private inner class HomePagerAdapter : RecyclerView.Adapter<HomePagerAdapter.PageVH>() {

        override fun getItemViewType(position: Int): Int =
            if (position == homeLayout.pages.size) VIEW_WIDGETS else VIEW_APP_PAGE

        override fun getItemCount(): Int = homeLayout.pages.size + 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageVH {
            val container = FrameLayout(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            return PageVH(container)
        }

        override fun onBindViewHolder(holder: PageVH, position: Int) {
            val root = holder.container
            root.removeAllViews()

            if (getItemViewType(position) == VIEW_WIDGETS) {
                val widgetPage = WidgetsPageView(
                    context = root.context,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    onAddWidget = { startWidgetPicker() },
                    onAddPhotoWidget = { startMediaPicker("photo") },
                    onAddVideoWidget = { startMediaPicker("video") },
                    onRemoveWidget = { id ->
                        widgets.removeAll { it.appWidgetId == id }
                        store.saveWidgets(widgets)
                        runCatching { appWidgetHost.deleteAppWidgetId(id) }
                        notifyItemChanged(position)
                    },
                    onRemoveMediaWidget = { id ->
                        mediaWidgets.removeAll { it.id == id }
                        store.saveMediaWidgets(mediaWidgets)
                        notifyItemChanged(position)
                    },
                    onResizeWidget = { id, newH ->
                        val idx = widgets.indexOfFirst { it.appWidgetId == id }
                        if (idx >= 0) {
                            widgets[idx] = widgets[idx].copy(heightDp = newH)
                            store.saveWidgets(widgets)
                            notifyItemChanged(position)
                        }
                    }
                )
                widgetPage.render(widgets, mediaWidgets, palette, topInsetPx)
                root.addView(widgetPage, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ))
                return
            }

            val pageEntries = homeLayout.pages.getOrElse(position) { emptyList() }
            val cols = settings.gridColumns.coerceIn(3, 6)
            val iconPx = SoraTheme.dp(root.context, settings.iconSizeDp.toFloat())
            val dockOffsetDp = if (settings.showSearchPill) 152f else 120f

            val wrapper = LinearLayout(root.context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(
                    SoraTheme.dp(root.context, 12f),
                    topInsetPx + SoraTheme.dp(root.context, 14f),
                    SoraTheme.dp(root.context, 12f),
                    bottomInsetPx + SoraTheme.dp(root.context, dockOffsetDp)
                )
            }

            // Tabular-numeral Clock & Date header on main Home Page (Page 0)
            if (position == 0) {
                val clockWrap = LinearLayout(root.context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(0, SoraTheme.dp(root.context, 8f), 0, SoraTheme.dp(root.context, 20f))
                    var dragStartY = 0f
                    var dragStartTranslationY = 0f
                    var dragged = false
                    setOnTouchListener { view, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                dragStartY = event.rawY
                                dragStartTranslationY = view.translationY
                                dragged = false
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val delta = event.rawY - dragStartY
                                if (abs(delta) > SoraTheme.dpF(root.context, 8f)) {
                                    dragged = true
                                    view.translationY = (dragStartTranslationY + delta)
                                        .coerceIn(0f, SoraTheme.dpF(root.context, 260f))
                                }
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                if (dragged) view.performClick()
                            }
                        }
                        true
                    }
                }
                val clock = TextView(root.context).apply {
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, (settings.clockSizeSp * 2.35f).coerceAtMost(160f))
                    typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
                    fontFeatureSettings = "tnum"
                    letterSpacing = -0.03f
                    includeFontPadding = false
                    setShadowLayer(12f, 0f, 2f, Color.parseColor("#8C000000"))
                    gravity = Gravity.CENTER
                }
                val date = TextView(root.context).apply {
                    setTextColor(Color.parseColor("#F1F5F9"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setShadowLayer(6f, 0f, 1.5f, Color.parseColor("#99000000"))
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = SoraTheme.dp(root.context, 2f)
                    }
                }
                clockTextRef = clock
                dateTextRef = date
                updateClockDisplay()
                clockWrap.addView(clock)
                clockWrap.addView(date)
                wrapper.addView(clockWrap)
            }

            val grid = GridLayout(root.context).apply {
                columnCount = cols
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }

            pageEntries.forEachIndexed { idx, entry ->
                val lp = GridLayout.LayoutParams().apply {
                    width = 0
                    height = ViewGroup.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(idx % cols, 1f)
                    rowSpec = GridLayout.spec(idx / cols)
                    bottomMargin = SoraTheme.dp(root.context, settings.verticalSpacingDp.toFloat())
                }
                when (entry) {
                    is HomeEntryData.Folder -> {
                        val fTile = SoraFolderTile(root.context)
                        fTile.layoutParams = lp
                        fTile.bind(
                            folder = entry.folder,
                            iconSizeDp = settings.iconSizeDp,
                            iconCornerPct = settings.iconCornerPct,
                            glassOpacityPct = settings.dockGlassOpacityPct,
                            showLabel = settings.showLabels,
                            palette = palette,
                            animScale = settings.animationScale,
                            loadIcon = { a, sz -> repository.loadIcon(a, sz, settings.iconShape, settings.iconCornerPct) },
                            onOpenFolder = { openFolderOverlay(it) }
                        )
                        grid.addView(fTile)
                    }
                    is HomeEntryData.App -> {
                        val tile = SoraIconTile(root.context)
                        tile.layoutParams = lp
                        tile.bind(
                            app = entry.app,
                            iconSizeDp = settings.iconSizeDp,
                            showLabel = settings.showLabels,
                            textColor = Color.WHITE,
                            overWallpaper = true,
                            animScale = settings.animationScale,
                            onClick = { launchAndFeedback(it) },
                            onLongClick = { a, _ -> showAppActionDialog(a) }
                        )
                        tile.iconView.setImageBitmap(
                            repository.loadIcon(entry.app, iconPx, settings.iconShape, settings.iconCornerPct)
                        )
                        grid.addView(tile)
                    }
                }
            }

            wrapper.addView(grid)
            root.addView(wrapper, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }

        private inner class PageVH(val container: FrameLayout) : RecyclerView.ViewHolder(container)
    }

    companion object {
        private const val VIEW_APP_PAGE = 0
        private const val VIEW_WIDGETS = 1
        private const val APPWIDGET_HOST_ID = 1042
        private const val REQ_PICK_WIDGET = 2001
        private const val REQ_CONFIGURE_WIDGET = 2002
        private const val REQ_PICK_PHOTO = 2003
        private const val REQ_PICK_VIDEO = 2004
    }
}
