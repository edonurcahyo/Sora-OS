package com.soraos.launcher.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.Editable
import android.text.SpannableString
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.soraos.launcher.R
import com.soraos.launcher.system.AppItem
import com.soraos.launcher.system.AppRepository
import com.soraos.launcher.system.SearchHit
import com.soraos.launcher.system.SoraSettingsData
import com.soraos.launcher.theme.SoraPalette
import com.soraos.launcher.theme.SoraTheme
import java.util.concurrent.Executors

/**
 * Full-screen frosted Sora OS App Drawer powered by Rust Core fuzzy search,
 * UTF-16 match highlighting, category filter chips, A-Z scrubber, and empty state.
 */
class AppDrawerOverlay(
    context: Context,
    private val repository: AppRepository,
    private val onLaunchApp: (AppItem) -> Unit,
    private val onLongPressApp: (AppItem, View) -> Unit,
    private val onOpenSettings: () -> Unit,
    private val onVisibilityChanged: (Boolean) -> Unit,
    private val onClose: () -> Unit
) : FrameLayout(context) {

    private val searchExecutor = Executors.newSingleThreadExecutor()
    private val categories = listOf("All", "Favorites", "Social", "Media", "Productivity", "Tools", "Games", "System", "Other")
    private var selectedCategory = "All"
    private var currentQuery = ""
    private var allApps: List<AppItem> = emptyList()
    private var appMap: Map<String, AppItem> = emptyMap()
    private var settings = SoraSettingsData()
    private var palette = SoraTheme.resolve(context, "dark")

    private val searchBar: LinearLayout
    private val searchInput: EditText
    private val clearBtn: ImageButton
    private val closeBtn: ImageButton
    private val settingsBtn: ImageButton
    private val chipsRow: LinearLayout
    private val recyclerView: RecyclerView
    private val rail: FastIndexRailView
    private val emptyState: LinearLayout
    private val emptyTitle: TextView
    private val emptySub: TextView
    private val emptyClearBtn: TextView
    private val adapter = DrawerAdapter()
    private val gridLayoutManager = GridLayoutManager(context, 4)

    init {
        isClickable = true
        isFocusable = true
        visibility = View.GONE

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }

        // Top handle + header row
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                SoraTheme.dp(context, 16f),
                SoraTheme.dp(context, 10f),
                SoraTheme.dp(context, 8f),
                SoraTheme.dp(context, 6f)
            )
        }

        searchBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = SoraTheme.dp(context, 48f)
            setPadding(SoraTheme.dp(context, 14f), 0, SoraTheme.dp(context, 4f), 0)
            layoutParams = LinearLayout.LayoutParams(0, SoraTheme.dp(context, 48f), 1f)
        }

        val searchIcon = ImageView(context).apply {
            setImageResource(R.drawable.ic_search)
            layoutParams = LinearLayout.LayoutParams(SoraTheme.dp(context, 20f), SoraTheme.dp(context, 20f))
        }

        clearBtn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_close)
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = context.getString(R.string.clear_search)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(SoraTheme.dp(context, 48f), SoraTheme.dp(context, 48f))
        }

        searchInput = EditText(context).apply {
            hint = context.getString(R.string.search_apps_hint)
            setBackgroundColor(Color.TRANSPARENT)
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            layoutParams = LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = SoraTheme.dp(context, 10f)
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    currentQuery = s?.toString().orEmpty()
                    clearBtn.visibility = if (currentQuery.isEmpty()) View.GONE else View.VISIBLE
                    runFilter()
                }
            })
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    val first = adapter.hits.firstOrNull()
                    if (first != null) {
                        appMap["${first.packageName}/${first.activityName}"]?.let { onLaunchApp(it) }
                    }
                    true
                } else false
            }
        }

        clearBtn.setOnClickListener {
            searchInput.setText("")
        }

        searchBar.addView(searchIcon)
        searchBar.addView(searchInput)
        searchBar.addView(clearBtn)

        settingsBtn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_settings)
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = context.getString(R.string.settings_title)
            layoutParams = LinearLayout.LayoutParams(SoraTheme.dp(context, 48f), SoraTheme.dp(context, 48f))
            setOnClickListener { onOpenSettings() }
        }

        closeBtn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_close)
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = context.getString(R.string.close_drawer_cd)
            layoutParams = LinearLayout.LayoutParams(SoraTheme.dp(context, 48f), SoraTheme.dp(context, 48f))
            setOnClickListener { onClose() }
        }

        header.addView(searchBar)
        header.addView(settingsBtn)
        header.addView(closeBtn)

        // Category chips bar (scrollable wrap-safe horizontal rail)
        val chipScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(SoraTheme.dp(context, 16f), SoraTheme.dp(context, 6f), SoraTheme.dp(context, 16f), SoraTheme.dp(context, 10f))
            clipToPadding = false
        }
        chipsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        chipScroll.addView(chipsRow)

        // Main list area + A-Z fast rail + Empty state
        val body = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
        }

        recyclerView = RecyclerView(context).apply {
            layoutManager = gridLayoutManager
            adapter = this@AppDrawerOverlay.adapter
            clipToPadding = false
            setPadding(
                SoraTheme.dp(context, 12f),
                SoraTheme.dp(context, 8f),
                SoraTheme.dp(context, 28f),
                SoraTheme.dp(context, 32f)
            )
            itemAnimator = null
            overScrollMode = View.OVER_SCROLL_NEVER
            setHasFixedSize(false)
        }

        rail = FastIndexRailView(context).apply {
            layoutParams = LayoutParams(SoraTheme.dp(context, 24f), LayoutParams.MATCH_PARENT, Gravity.END).apply {
                topMargin = SoraTheme.dp(context, 12f)
                bottomMargin = SoraTheme.dp(context, 28f)
                marginEnd = SoraTheme.dp(context, 2f)
            }
            onLetterSelected = { letter ->
                scrollToLetter(letter)
            }
        }

        emptyState = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(SoraTheme.dp(context, 32f), SoraTheme.dp(context, 32f), SoraTheme.dp(context, 32f), SoraTheme.dp(context, 32f))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }

        val emptyIcon = ImageView(context).apply {
            setImageResource(R.drawable.ic_search)
            alpha = 0.5f
            layoutParams = LinearLayout.LayoutParams(SoraTheme.dp(context, 44f), SoraTheme.dp(context, 44f))
        }
        emptyTitle = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = SoraTheme.dp(context, 12f)
            }
        }
        emptySub = TextView(context).apply {
            text = context.getString(R.string.no_results_subtitle)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = SoraTheme.dp(context, 6f)
            }
        }
        emptyClearBtn = TextView(context).apply {
            text = context.getString(R.string.clear_search)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minimumHeight = SoraTheme.dp(context, 48f)
            setPadding(SoraTheme.dp(context, 24f), 0, SoraTheme.dp(context, 24f), 0)
            layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, SoraTheme.dp(context, 48f)).apply {
                topMargin = SoraTheme.dp(context, 16f)
            }
            setOnClickListener {
                selectedCategory = "All"
                searchInput.setText("")
                rebuildChips()
                runFilter()
            }
        }
        emptyState.addView(emptyIcon)
        emptyState.addView(emptyTitle)
        emptyState.addView(emptySub)
        emptyState.addView(emptyClearBtn)

        body.addView(recyclerView)
        body.addView(rail)
        body.addView(emptyState)

        content.addView(header)
        content.addView(chipScroll)
        content.addView(body)
        addView(content)
    }

    fun applyInsets(topPx: Int, bottomPx: Int) {
        setPadding(0, topPx, 0, bottomPx)
    }

    fun applyData(apps: List<AppItem>, newSettings: SoraSettingsData, newPalette: SoraPalette) {
        allApps = apps
        appMap = apps.associateBy { it.uniqueKey }
        settings = newSettings
        palette = newPalette
        gridLayoutManager.spanCount = newSettings.gridColumns.coerceIn(3, 6)

        setBackgroundColor(newPalette.scrimDrawer)
        searchBar.background = SoraTheme.glassBackground(
            context,
            if (newPalette.isDark) Color.parseColor("#2EFFFFFF") else Color.parseColor("#CCFFFFFF"),
            newPalette.glassBorder,
            999f
        )
        searchInput.setTextColor(newPalette.textPrimary)
        searchInput.setHintTextColor(newPalette.textMuted)
        clearBtn.setColorFilter(newPalette.textSecondary)
        closeBtn.setColorFilter(newPalette.textPrimary)
        settingsBtn.setColorFilter(newPalette.textPrimary)
        (searchBar.getChildAt(0) as? ImageView)?.setColorFilter(newPalette.textSecondary)
        emptyTitle.setTextColor(newPalette.textPrimary)
        emptySub.setTextColor(newPalette.textSecondary)
        emptyClearBtn.setTextColor(newPalette.onPrimary)
        emptyClearBtn.background = SoraTheme.glassBackground(
            context,
            newPalette.primary,
            Color.TRANSPARENT,
            999f,
            0f
        )
        rail.applyPalette(newPalette)
        rebuildChips()
        runFilter()
    }

    fun openDrawer(focusSearch: Boolean) {
        onVisibilityChanged(true)
        visibility = View.VISIBLE
        val dur = SoraTheme.effectiveAnimDuration(context, 220L, settings.animationScale)
        if (dur == 0L) {
            alpha = 1f
            translationY = 0f
        } else {
            alpha = 0f
            translationY = SoraTheme.dpF(context, 48f)
            animate().alpha(1f).translationY(0f).setDuration(dur).start()
        }
        if (focusSearch) {
            searchInput.requestFocus()
            postDelayed({
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
            }, 80L)
        }
        runFilter()
    }

    fun closeDrawer(onDone: (() -> Unit)? = null) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(windowToken, 0)
        searchInput.clearFocus()
        onVisibilityChanged(false)
        val dur = SoraTheme.effectiveAnimDuration(context, 160L, settings.animationScale)
        if (dur == 0L) {
            visibility = View.GONE
            onDone?.invoke()
        } else {
            animate().alpha(0f).translationY(SoraTheme.dpF(context, 40f)).setDuration(dur)
                .withEndAction {
                    visibility = View.GONE
                    alpha = 1f
                    translationY = 0f
                    onDone?.invoke()
                }.start()
        }
    }

    private fun rebuildChips() {
        chipsRow.removeAllViews()
        categories.forEach { cat ->
            val selected = cat.equals(selectedCategory, ignoreCase = true)
            val chip = TextView(context).apply {
                text = cat
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                gravity = Gravity.CENTER
                minHeight = SoraTheme.dp(context, 40f)
                setPadding(SoraTheme.dp(context, 16f), 0, SoraTheme.dp(context, 16f), 0)
                setTextColor(if (selected) palette.onPrimary else palette.textSecondary)
                background = SoraTheme.glassBackground(
                    context,
                    if (selected) palette.primary else palette.bgCard,
                    if (selected) Color.TRANSPARENT else palette.glassBorder,
                    999f
                )
                layoutParams = LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT,
                    SoraTheme.dp(context, 40f)
                ).apply {
                    marginEnd = SoraTheme.dp(context, 8f)
                }
                setOnClickListener {
                    selectedCategory = cat
                    rebuildChips()
                    runFilter()
                }
            }
            chipsRow.addView(chip)
        }
    }

    private fun runFilter() {
        val snapshotApps = allApps
        val q = currentQuery
        val cat = selectedCategory
        searchExecutor.execute {
            val hits = repository.search(snapshotApps, q, cat)
            post {
                if (q == currentQuery && cat == selectedCategory) {
                    adapter.submit(hits)
                    val isEmpty = hits.isEmpty()
                    emptyState.visibility = if (isEmpty) View.VISIBLE else View.GONE
                    recyclerView.visibility = if (isEmpty) View.GONE else View.VISIBLE
                    rail.visibility = if (q.isEmpty() && !isEmpty) View.VISIBLE else View.GONE
                    if (isEmpty) {
                        emptyTitle.text = if (q.isBlank()) {
                            "No apps in $cat"
                        } else {
                            context.getString(R.string.no_results_title, q)
                        }
                    }
                }
            }
        }
    }

    private fun scrollToLetter(letter: String) {
        val idx = adapter.hits.indexOfFirst { hit ->
            val first = hit.label.firstOrNull()?.uppercaseChar() ?: '#'
            if (letter == "#") !first.isLetter() else first.toString() == letter
        }
        if (idx >= 0) {
            gridLayoutManager.scrollToPositionWithOffset(idx, 0)
        }
    }

    private inner class DrawerAdapter : RecyclerView.Adapter<DrawerAdapter.VH>() {
        var hits: List<SearchHit> = emptyList()
            private set

        fun submit(next: List<SearchHit>) {
            hits = next
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(SoraIconTile(parent.context))
        }

        override fun getItemCount(): Int = hits.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val hit = hits[position]
            val app = appMap["${hit.packageName}/${hit.activityName}"] ?: return
            val tile = holder.tile
            tile.layoutParams = RecyclerView.LayoutParams(
                RecyclerView.LayoutParams.MATCH_PARENT,
                RecyclerView.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = SoraTheme.dp(context, 10f)
            }
            tile.bind(
                app = app,
                iconSizeDp = settings.iconSizeDp.coerceAtMost(58),
                showLabel = true,
                textColor = palette.textPrimary,
                overWallpaper = false,
                animScale = settings.animationScale,
                onClick = onLaunchApp,
                onLongClick = onLongPressApp
            )

            // Apply Rust Core UTF-16 match highlighting
            if (hit.matchRanges.isNotEmpty() && currentQuery.isNotBlank()) {
                val span = SpannableString(hit.label)
                hit.matchRanges.forEach { range ->
                    val s = range.first.coerceIn(0, hit.label.length)
                    val e = (range.last + 1).coerceIn(s, hit.label.length)
                    if (s < e) {
                        span.setSpan(ForegroundColorSpan(palette.primary), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        span.setSpan(StyleSpan(Typeface.BOLD), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                tile.labelView.text = span
            }

            val iconPx = SoraTheme.dp(context, settings.iconSizeDp.coerceAtMost(58).toFloat())
            tile.iconView.tag = app.uniqueKey
            tile.iconView.setImageBitmap(repository.loadIcon(app, iconPx, settings.iconShape, settings.iconCornerPct))
        }

        private inner class VH(val tile: SoraIconTile) : RecyclerView.ViewHolder(tile)
    }
}
