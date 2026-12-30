package com.soraos.launcher.ui

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.soraos.launcher.R
import com.soraos.launcher.bridge.SoraBridge
import com.soraos.launcher.system.AppRepository
import com.soraos.launcher.system.SettingsStore
import com.soraos.launcher.system.SoraSettingsData
import com.soraos.launcher.theme.SoraPalette
import com.soraos.launcher.theme.SoraTheme

class SettingsActivity : AppCompatActivity() {

    private lateinit var store: SettingsStore
    private lateinit var repository: AppRepository
    private lateinit var settings: SoraSettingsData
    private lateinit var palette: SoraPalette
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        store = SettingsStore(this)
        repository = AppRepository(this)
        settings = store.load()

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                SoraTheme.dp(this@SettingsActivity, 16f),
                SoraTheme.dp(this@SettingsActivity, 8f),
                SoraTheme.dp(this@SettingsActivity, 16f),
                SoraTheme.dp(this@SettingsActivity, 32f)
            )
        }
        scroll.addView(content)
        root.addView(scroll)
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }

        render()
    }

    private fun update(transform: (SoraSettingsData) -> SoraSettingsData) {
        settings = store.save(transform(settings))
        render()
    }

    private fun render() {
        palette = SoraTheme.resolve(this, settings.themeMode, settings.accentColor)
        root.setBackgroundColor(if (palette.isDark) Color.parseColor("#050505") else palette.bgSurface)
        WindowCompat.getInsetsController(window, root).apply {
            isAppearanceLightStatusBars = !palette.isDark
            isAppearanceLightNavigationBars = !palette.isDark
        }

        // Remove old header if re-rendering
        if (root.childCount > 1) {
            root.removeViewAt(0)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                SoraTheme.dp(this@SettingsActivity, 8f),
                SoraTheme.dp(this@SettingsActivity, 8f),
                SoraTheme.dp(this@SettingsActivity, 16f),
                SoraTheme.dp(this@SettingsActivity, 8f)
            )
        }
        val backBtn = ImageButton(this).apply {
            setImageResource(R.drawable.ic_back)
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(palette.textPrimary)
            contentDescription = "Back"
            layoutParams = LinearLayout.LayoutParams(
                SoraTheme.dp(this@SettingsActivity, 48f),
                SoraTheme.dp(this@SettingsActivity, 48f)
            )
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = getString(R.string.settings_title)
            setTextColor(palette.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = SoraTheme.dp(this@SettingsActivity, 4f)
            }
        }
        header.addView(backBtn)
        header.addView(title)
        root.addView(header, 0)

        content.removeAllViews()

        addCometStyleOverview()

        // Appearance Section
        addSectionTitle("Appearance")
        addCard { card ->
            addChoiceRow(
                card,
                "Theme",
                settings.themeMode.replaceFirstChar { it.uppercase() },
                listOf("dark" to "Dark Glass", "oled" to "OLED Pure", "light" to "Light Sky", "system" to "Follow System"),
                settings.themeMode
            ) { v -> update { it.copy(themeMode = v) } }
            addDivider(card)
            addChoiceRow(
                card,
                "Accent Color",
                settings.accentColor,
                listOf(
                    "#0A84FF" to "Comet Sky Blue (#0A84FF)",
                    "#6366F1" to "Sora Indigo (#6366F1)",
                    "#0284C7" to "Ocean Blue (#0284C7)",
                    "#7C3AED" to "Dream Violet (#7C3AED)"
                ),
                settings.accentColor
            ) { v -> update { it.copy(accentColor = v) } }
            addDivider(card)
            addChoiceRow(
                card,
                "Icon Shape",
                if (settings.iconShape == "circle") "Circular" else "Squircle (${settings.iconCornerPct}%)",
                listOf("squircle:26" to "Comet Squircle (26%)", "squircle:22" to "Soft Squircle (22%)", "circle:50" to "Circular (50%)"),
                "${settings.iconShape}:${settings.iconCornerPct}"
            ) { v ->
                val (shape, pct) = v.split(":")
                update { it.copy(iconShape = shape, iconCornerPct = pct.toInt()) }
            }
            addDivider(card)
            addSliderRow(card, "Icon Size", "${settings.iconSizeDp} dp", settings.iconSizeDp - 44, 24) { prog ->
                update { it.copy(iconSizeDp = 44 + prog) }
            }
            addDivider(card)
            addSliderRow(card, "Clock Size", "${settings.clockSizeSp} sp", settings.clockSizeSp - 40, 44, 40, "sp") { prog ->
                update { it.copy(clockSizeSp = 40 + prog) }
            }
            addDivider(card)
            addSwitchRow(card, "Show Home Labels", "Display app names under Home icons", settings.showLabels) { checked ->
                update { it.copy(showLabels = checked) }
            }
            addDivider(card)
            addSwitchRow(card, "Show Search Pill", "Display floating Search button above dock", settings.showSearchPill) { checked ->
                update { it.copy(showSearchPill = checked) }
            }
            addDivider(card)
            val blurNote = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                "Hardware frosted blur (API 31+)"
            } else {
                "Translucent glass fallback (API 26-30)"
            }
            addSwitchRow(card, "Frosted Glass Blur", blurNote, settings.blurEnabled) { checked ->
                update { it.copy(blurEnabled = checked) }
            }
            addDivider(card)
            addActionRow(card, "Wallpaper", "Open system wallpaper picker") {
                runCatching {
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Choose Wallpaper"))
                }
            }
            addDivider(card)
            addActionRow(card, "Lock Screen Preview", "Open the Comet-style in-launcher lock screen") {
                startActivity(Intent(this, LockScreenActivity::class.java))
            }
            addDivider(card)
            addActionRow(
                card,
                "Icon Pack",
                if (settings.iconPackPackage.isBlank()) "System Default" else settings.iconPackPackage
            ) {
                showIconPackPicker()
            }
        }

        // Home Grid & Dock
        addSectionTitle("Home Screen & Dock")
        addCard { card ->
            addChoiceRow(
                card,
                "Grid Columns",
                "${settings.gridColumns}",
                listOf("3" to "3", "4" to "4", "5" to "5", "6" to "6"),
                settings.gridColumns.toString()
            ) { v -> update { it.copy(gridColumns = v.toInt()) } }
            addDivider(card)
            addChoiceRow(
                card,
                "Grid Rows",
                "${settings.gridRows}",
                listOf("4" to "4", "5" to "5", "6" to "6"),
                settings.gridRows.toString()
            ) { v -> update { it.copy(gridRows = v.toInt()) } }
            addDivider(card)
            addChoiceRow(
                card,
                "Dock Icons",
                "${settings.dockSize}",
                listOf("4" to "4 icons", "5" to "5 icons"),
                settings.dockSize.toString()
            ) { v -> update { it.copy(dockSize = v.toInt()) } }
            addDivider(card)
            addSliderRow(card, "Dock Glass Opacity", "${settings.dockGlassOpacityPct}%", settings.dockGlassOpacityPct - 10, 75, 10, "%") { prog ->
                update { it.copy(dockGlassOpacityPct = 10 + prog) }
            }
            addDivider(card)
            addSliderRow(card, "Dock Corner Radius", "${settings.dockCornerDp} dp", settings.dockCornerDp - 16, 30, 16, "dp") { prog ->
                update { it.copy(dockCornerDp = 16 + prog) }
            }
        }

        // Gestures & Motion
        addSectionTitle("Gestures & Motion")
        addCard { card ->
            addChoiceRow(
                card,
                "Swipe Down Action",
                if (settings.swipeDownAction == "notifications") "Notifications" else "Search",
                listOf("search" to "Open App Search", "notifications" to "Notification Shade"),
                settings.swipeDownAction
            ) { v -> update { it.copy(swipeDownAction = v) } }
            addDivider(card)
            val animLabel = when {
                settings.animationScale <= 0f -> "Instant (0x)"
                settings.animationScale <= 0.6f -> "Snappy (0.5x)"
                settings.animationScale <= 1.2f -> "Smooth (1.0x)"
                else -> "Relaxed (1.5x)"
            }
            addChoiceRow(
                card,
                "Animation Speed",
                animLabel,
                listOf("0.0" to "Instant (0x)", "0.5" to "Snappy (0.5x)", "1.0" to "Smooth (1.0x)", "1.5" to "Relaxed (1.5x)"),
                settings.animationScale.toString()
            ) { v -> update { it.copy(animationScale = v.toFloat()) } }
        }

        // Privacy & Data
        addSectionTitle("Comet OS & Backup")
        addCard { card ->
            addActionRow(card, "Import Comet OS Backup", "Parse comet_backup JSON from clipboard via Rust Core") {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val text = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                if (text.contains("\"comet_backup\"")) {
                    val imported = store.importCometBackupJson(text)
                    if (imported != null) {
                        settings = imported
                        render()
                        Toast.makeText(
                            this,
                            "Imported Comet OS (${imported.homeFolders.size} folders, ${imported.dockPackages.size} dock apps)",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        Toast.makeText(this, "Failed to parse Comet OS backup JSON", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this, "Copy a Comet OS backup JSON to clipboard first", Toast.LENGTH_SHORT).show()
                }
            }
            addDivider(card)
            addActionRow(card, "Apply Bundled Comet Preset", "Restore your Games, Music, Reading, Useful folders & dock") {
                val preset = store.importBundledCometPreset()
                if (preset != null) {
                    settings = preset
                    render()
                    Toast.makeText(this, "Comet OS preset applied!", Toast.LENGTH_SHORT).show()
                }
            }
            addDivider(card)
            addActionRow(
                card,
                "Hidden Apps",
                if (settings.hiddenPackages.isEmpty()) "None hidden" else "${settings.hiddenPackages.size} hidden (tap to manage)"
            ) {
                showHiddenAppsDialog()
            }
            addDivider(card)
            addActionRow(card, "Backup Settings", "Copy validated JSON config to clipboard") {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Sora OS Settings", settings.toJsonString()))
                Toast.makeText(this, R.string.settings_backup_copied, Toast.LENGTH_SHORT).show()
            }
            addDivider(card)
            addActionRow(card, "Restore Settings", "Import JSON config from clipboard") {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val text = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                if (text.trimStart().startsWith("{")) {
                    settings = store.save(SoraSettingsData.fromJsonString(text))
                    render()
                    Toast.makeText(this, R.string.settings_restore_ok, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, R.string.settings_restore_fail, Toast.LENGTH_SHORT).show()
                }
            }
            addDivider(card)
            addActionRow(card, "Reset to Defaults", "Restore original Sora OS settings", destructive = true) {
                AlertDialog.Builder(this)
                    .setTitle("Reset Sora OS Settings?")
                    .setMessage("All customization preferences, pinned dock apps, and hidden apps will be reset.")
                    .setPositiveButton("Reset") { _, _ ->
                        settings = store.reset()
                        render()
                        Toast.makeText(this, R.string.settings_reset_done, Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }

        // Runtime Info Footer
        val footer = TextView(this).apply {
            text = "Sora OS v0.1.0 · ${SoraBridge.safeCoreVersion()} · Native Views"
            setTextColor(palette.textMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(0, SoraTheme.dp(this@SettingsActivity, 20f), 0, SoraTheme.dp(this@SettingsActivity, 8f))
        }
        content.addView(footer)
    }

    private fun showIconPackPicker() {
        val packs = repository.discoverIconPacks()
        val labels = mutableListOf("System Default")
        val pkgs = mutableListOf("")
        packs.forEach {
            labels.add(it.label)
            pkgs.add(it.packageName)
        }
        val checked = pkgs.indexOf(settings.iconPackPackage).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Select Icon Pack")
            .setSingleChoiceItems(labels.toTypedArray(), checked) { d, which ->
                update { it.copy(iconPackPackage = pkgs[which]) }
                d.dismiss()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showHiddenAppsDialog() {
        if (settings.hiddenPackages.isEmpty()) {
            Toast.makeText(this, "No hidden apps", Toast.LENGTH_SHORT).show()
            return
        }
        val pkgs = settings.hiddenPackages.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Tap to Unhide App")
            .setItems(pkgs) { _, which ->
                val target = pkgs[which]
                update { it.copy(hiddenPackages = it.hiddenPackages.filterNot { p -> p == target }) }
            }
            .setPositiveButton("Unhide All") { _, _ ->
                update { it.copy(hiddenPackages = emptyList()) }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun addSectionTitle(text: String) {
        val tv = TextView(this).apply {
            this.text = text.uppercase()
            setTextColor(palette.primary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            setPadding(
                SoraTheme.dp(this@SettingsActivity, 6f),
                SoraTheme.dp(this@SettingsActivity, 18f),
                0,
                SoraTheme.dp(this@SettingsActivity, 8f)
            )
        }
        content.addView(tv)
    }

    private fun addCometStyleOverview() {
        val accountCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = SoraTheme.dp(this@SettingsActivity, 88f)
            setPadding(
                SoraTheme.dp(this@SettingsActivity, 18f),
                SoraTheme.dp(this@SettingsActivity, 14f),
                SoraTheme.dp(this@SettingsActivity, 18f),
                SoraTheme.dp(this@SettingsActivity, 14f)
            )
            background = SoraTheme.glassBackground(
                this@SettingsActivity,
                Color.parseColor("#171717"),
                Color.parseColor("#30FFFFFF"),
                28f
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = SoraTheme.dp(this@SettingsActivity, 18f)
            }
        }
        val accountIcon = TextView(this).apply {
            text = "S"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            background = SoraTheme.glassBackground(
                this@SettingsActivity,
                Color.parseColor("#6D5CE7"),
                Color.TRANSPARENT,
                999f,
                0f
            )
            layoutParams = LinearLayout.LayoutParams(
                SoraTheme.dp(this@SettingsActivity, 56f),
                SoraTheme.dp(this@SettingsActivity, 56f)
            )
        }
        val accountCopy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = SoraTheme.dp(this@SettingsActivity, 18f)
            }
        }
        accountCopy.addView(TextView(this).apply {
            text = "Sign in with Comet ID"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.DEFAULT_BOLD
        })
        accountCopy.addView(TextView(this).apply {
            text = "Connect your account and sync preferences"
            setTextColor(Color.parseColor("#A7A7A7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        })
        accountCard.addView(accountIcon)
        accountCard.addView(accountCopy)
        accountCard.addView(TextView(this).apply {
            text = "›"
            setTextColor(Color.parseColor("#A7A7A7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
        })
        content.addView(accountCard)

        val deviceCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(
                SoraTheme.dp(this@SettingsActivity, 20f),
                SoraTheme.dp(this@SettingsActivity, 24f),
                SoraTheme.dp(this@SettingsActivity, 20f),
                SoraTheme.dp(this@SettingsActivity, 24f)
            )
            background = SoraTheme.glassBackground(
                this@SettingsActivity,
                Color.parseColor("#101010"),
                Color.parseColor("#26FFFFFF"),
                28f
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = SoraTheme.dp(this@SettingsActivity, 18f)
            }
        }
        deviceCard.addView(TextView(this).apply {
            text = Build.MODEL
            setTextColor(Color.parseColor("#A7A7A7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        })
        deviceCard.addView(TextView(this).apply {
            text = "Sora OS"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 42f)
            typeface = Typeface.DEFAULT_BOLD
        })
        deviceCard.addView(TextView(this).apply {
            text = "Version ${packageManager.getPackageInfo(packageName, 0).versionName}"
            setTextColor(Color.parseColor("#A7A7A7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        })
        val status = TextView(this).apply {
            text = "Version is up to date"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            minHeight = SoraTheme.dp(this@SettingsActivity, 48f)
            setPadding(SoraTheme.dp(this@SettingsActivity, 22f), 0, SoraTheme.dp(this@SettingsActivity, 22f), 0)
            background = SoraTheme.glassBackground(
                this@SettingsActivity,
                Color.parseColor("#2A2A2A"),
                Color.parseColor("#40FFFFFF"),
                999f
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = SoraTheme.dp(this@SettingsActivity, 18f)
            }
        }
        deviceCard.addView(status)
        content.addView(deviceCard)
    }

    private fun addCard(builder: (LinearLayout) -> Unit) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val fill = if (palette.isDark) Color.parseColor("#161616") else palette.bgCard
            val border = if (palette.isDark) Color.parseColor("#26FFFFFF") else palette.glassBorder
            background = SoraTheme.glassBackground(this@SettingsActivity, fill, border, 24f)
        }
        builder(card)
        content.addView(card)
    }

    private fun addDivider(parent: LinearLayout) {
        val v = View(this).apply {
            setBackgroundColor(palette.divider)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                SoraTheme.dp(this@SettingsActivity, 1f).coerceAtLeast(1)
            ).apply {
                marginStart = SoraTheme.dp(this@SettingsActivity, 16f)
                marginEnd = SoraTheme.dp(this@SettingsActivity, 16f)
            }
        }
        parent.addView(v)
    }

    private fun addActionRow(
        parent: LinearLayout,
        title: String,
        subtitle: String,
        destructive: Boolean = false,
        onClick: () -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            minimumHeight = SoraTheme.dp(this@SettingsActivity, 58f)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                SoraTheme.dp(this@SettingsActivity, 16f),
                SoraTheme.dp(this@SettingsActivity, 12f),
                SoraTheme.dp(this@SettingsActivity, 16f),
                SoraTheme.dp(this@SettingsActivity, 12f)
            )
            setOnClickListener { onClick() }
        }
        val t = TextView(this).apply {
            text = title
            setTextColor(if (destructive) palette.destructive else palette.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
        }
        val s = TextView(this).apply {
            text = subtitle
            setTextColor(palette.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        row.addView(t)
        row.addView(s)
        parent.addView(row)
    }

    private fun addChoiceRow(
        parent: LinearLayout,
        title: String,
        currentLabel: String,
        options: List<Pair<String, String>>,
        currentValue: String,
        onPick: (String) -> Unit
    ) {
        addActionRow(parent, title, currentLabel) {
            val labels = options.map { it.second }.toTypedArray()
            val idx = options.indexOfFirst { it.first.equals(currentValue, true) }.coerceAtLeast(0)
            AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(labels, idx) { d, which ->
                    onPick(options[which].first)
                    d.dismiss()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun addSwitchRow(
        parent: LinearLayout,
        title: String,
        subtitle: String,
        checked: Boolean,
        onChange: (Boolean) -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = SoraTheme.dp(this@SettingsActivity, 60f)
            setPadding(
                SoraTheme.dp(this@SettingsActivity, 16f),
                SoraTheme.dp(this@SettingsActivity, 10f),
                SoraTheme.dp(this@SettingsActivity, 12f),
                SoraTheme.dp(this@SettingsActivity, 10f)
            )
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        textCol.addView(TextView(this).apply {
            text = title
            setTextColor(palette.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
        })
        textCol.addView(TextView(this).apply {
            text = subtitle
            setTextColor(palette.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        })
        val sw = Switch(this).apply {
            isChecked = checked
            minimumWidth = SoraTheme.dp(this@SettingsActivity, 48f)
            minimumHeight = SoraTheme.dp(this@SettingsActivity, 48f)
            setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        }
        row.setOnClickListener { sw.toggle() }
        row.addView(textCol)
        row.addView(sw)
        parent.addView(row)
    }

    private fun addSliderRow(
        parent: LinearLayout,
        title: String,
        valueText: String,
        progress: Int,
        max: Int,
        baseOffset: Int = 44,
        unit: String = "dp",
        onFinished: (Int) -> Unit
    ) {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                SoraTheme.dp(this@SettingsActivity, 16f),
                SoraTheme.dp(this@SettingsActivity, 12f),
                SoraTheme.dp(this@SettingsActivity, 16f),
                SoraTheme.dp(this@SettingsActivity, 10f)
            )
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = TextView(this).apply {
            text = title
            setTextColor(palette.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val valView = TextView(this).apply {
            text = valueText
            setTextColor(palette.primary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
        }
        top.addView(label)
        top.addView(valView)

        val seek = SeekBar(this).apply {
            this.max = max
            this.progress = progress.coerceIn(0, max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) valView.text = "${baseOffset + p} $unit"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    onFinished(sb?.progress ?: progress)
                }
            })
        }
        wrap.addView(top)
        wrap.addView(seek)
        parent.addView(wrap)
    }
}
