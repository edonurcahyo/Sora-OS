package com.soraos.launcher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.soraos.launcher.system.AppItem
import com.soraos.launcher.system.HomeFolderData
import com.soraos.launcher.theme.SoraPalette
import com.soraos.launcher.theme.SoraTheme

/**
 * Frosted glass 2x2 Home Screen Folder tile matching the Comet OS / iOS aesthetic.
 */
class SoraFolderTile(context: Context) : LinearLayout(context) {
    private val box: LinearLayout
    private val labelView: TextView

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        isClickable = true
        isFocusable = true
        val padH = SoraTheme.dp(context, 4f)
        val padV = SoraTheme.dp(context, 6f)
        setPadding(padH, padV, padH, padV)
        minimumWidth = SoraTheme.dp(context, 48f)
        minimumHeight = SoraTheme.dp(context, 48f)

        box = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            val p = SoraTheme.dp(context, 6f)
            setPadding(p, p, p, p)
        }
        labelView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER_HORIZONTAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = SoraTheme.dp(context, 5f)
            }
        }
        addView(box)
        addView(labelView)
    }

    fun bind(
        folder: HomeFolderData,
        iconSizeDp: Int,
        iconCornerPct: Int,
        glassOpacityPct: Int,
        showLabel: Boolean,
        palette: SoraPalette,
        animScale: Float,
        loadIcon: (AppItem, Int) -> android.graphics.Bitmap?,
        onOpenFolder: (HomeFolderData) -> Unit
    ) {
        val boxPx = SoraTheme.dp(context, iconSizeDp.toFloat())
        box.layoutParams = LayoutParams(boxPx, boxPx)
        val glassFill = SoraTheme.applyAlpha(
            if (palette.isDark) Color.parseColor("#CBD5E1") else Color.WHITE,
            (glassOpacityPct + 12).coerceIn(18, 48)
        )
        box.background = SoraTheme.glassBackground(
            context,
            glassFill,
            palette.glassBorder,
            (iconSizeDp * (iconCornerPct / 100f)).coerceIn(12f, 28f),
            1f
        )
        box.removeAllViews()

        val preview = folder.apps.take(4)
        val miniSizePx = ((boxPx - SoraTheme.dp(context, 16f)) / 2).coerceAtLeast(18)
        val gap = SoraTheme.dp(context, 2f)

        for (r in 0..1) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (c in 0..1) {
                val idx = r * 2 + c
                val iv = ImageView(context).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    layoutParams = LayoutParams(miniSizePx, miniSizePx).apply {
                        setMargins(gap, gap, gap, gap)
                    }
                }
                if (idx < preview.size) {
                    iv.setImageBitmap(loadIcon(preview[idx], miniSizePx))
                }
                row.addView(iv)
            }
            box.addView(row)
        }

        contentDescription = "${folder.name} folder"
        labelView.text = folder.name
        labelView.visibility = if (showLabel) View.VISIBLE else View.GONE
        labelView.setTextColor(Color.WHITE)
        labelView.setShadowLayer(6f, 0f, 1.5f, Color.parseColor("#B8000000"))

        setOnClickListener { onOpenFolder(folder) }
        setOnTouchListener { v, event ->
            val durDown = SoraTheme.effectiveAnimDuration(context, 90L, animScale)
            val durUp = SoraTheme.effectiveAnimDuration(context, 140L, animScale)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (durDown == 0L) { v.scaleX = 0.94f; v.scaleY = 0.94f }
                    else v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(durDown).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (durUp == 0L) { v.scaleX = 1f; v.scaleY = 1f }
                    else v.animate().scaleX(1f).scaleY(1f).setDuration(durUp).start()
                }
            }
            false
        }
    }
}

/**
 * Reusable app icon tile with subtle 90ms tactile press feedback (no layout shift),
 * minimum 48dp touch area, and crisp shadow readability on dynamic wallpapers.
 */
class SoraIconTile(context: Context) : LinearLayout(context) {
    val iconView: ImageView
    val labelView: TextView

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        isClickable = true
        isFocusable = true
        isLongClickable = true
        val padH = SoraTheme.dp(context, 4f)
        val padV = SoraTheme.dp(context, 6f)
        setPadding(padH, padV, padH, padV)
        minimumWidth = SoraTheme.dp(context, 48f)
        minimumHeight = SoraTheme.dp(context, 48f)

        iconView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        labelView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER_HORIZONTAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
            val lp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = SoraTheme.dp(context, 5f)
            }
            layoutParams = lp
        }
        addView(iconView)
        addView(labelView)
    }

    fun bind(
        app: AppItem,
        iconSizeDp: Int,
        showLabel: Boolean,
        textColor: Int,
        overWallpaper: Boolean,
        animScale: Float,
        onClick: (AppItem) -> Unit,
        onLongClick: (AppItem, View) -> Unit
    ) {
        val sizePx = SoraTheme.dp(context, iconSizeDp.toFloat())
        iconView.layoutParams = LayoutParams(sizePx, sizePx)
        iconView.contentDescription = app.label
        contentDescription = app.label

        labelView.visibility = if (showLabel) View.VISIBLE else View.GONE
        labelView.text = app.label
        labelView.setTextColor(textColor)
        if (overWallpaper) {
            labelView.setShadowLayer(6f, 0f, 1.5f, Color.parseColor("#B8000000"))
        } else {
            labelView.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }

        setOnClickListener { onClick(app) }
        setOnLongClickListener {
            onLongClick(app, this)
            true
        }

        setOnTouchListener { v, event ->
            val durDown = SoraTheme.effectiveAnimDuration(context, 90L, animScale)
            val durUp = SoraTheme.effectiveAnimDuration(context, 140L, animScale)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (durDown == 0L) {
                        v.scaleX = 0.94f; v.scaleY = 0.94f; v.alpha = 0.88f
                    } else {
                        v.animate().scaleX(0.94f).scaleY(0.94f).alpha(0.88f)
                            .setDuration(durDown).setInterpolator(DecelerateInterpolator()).start()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (durUp == 0L) {
                        v.scaleX = 1f; v.scaleY = 1f; v.alpha = 1f
                    } else {
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f)
                            .setDuration(durUp).setInterpolator(DecelerateInterpolator()).start()
                    }
                }
            }
            false
        }
    }
}

/**
 * Animated pill-dot page indicator for the Home Screen.
 * Supports tap-to-switch-page so navigation never depends solely on swipe gestures.
 */
class PageIndicatorView(context: Context) : View(context) {
    private var pageCount = 1
    private var currentIndex = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var activeColor = Color.WHITE
    private var inactiveColor = Color.parseColor("#66FFFFFF")
    private val rect = RectF()
    var onDotClick: ((Int) -> Unit)? = null

    init {
        minimumHeight = SoraTheme.dp(context, 28f)
        contentDescription = "Home screen pages"
    }

    fun configure(count: Int, index: Int) {
        pageCount = count.coerceAtLeast(1)
        currentIndex = index.coerceIn(0, pageCount - 1)
        activeColor = Color.WHITE
        inactiveColor = Color.parseColor("#59FFFFFF")
        invalidate()
    }

    fun setCurrent(index: Int) {
        val next = index.coerceIn(0, pageCount - 1)
        if (next != currentIndex) {
            currentIndex = next
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (pageCount <= 1) return
        val dotH = SoraTheme.dpF(context, 6f)
        val dotW = dotH
        val activeW = SoraTheme.dpF(context, 18f)
        val gap = SoraTheme.dpF(context, 6f)
        val totalW = activeW + (pageCount - 1) * dotW + (pageCount - 1) * gap
        var x = (width - totalW) / 2f
        val y = (height - dotH) / 2f

        for (i in 0 until pageCount) {
            val isActive = i == currentIndex
            val w = if (isActive) activeW else dotW
            paint.color = if (isActive) activeColor else inactiveColor
            rect.set(x, y, x + w, y + dotH)
            canvas.drawRoundRect(rect, dotH / 2f, dotH / 2f, paint)
            x += w + gap
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (pageCount <= 1) return false
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            val ratio = (event.x / width.coerceAtLeast(1)).coerceIn(0f, 0.999f)
            val target = (ratio * pageCount).toInt().coerceIn(0, pageCount - 1)
            onDotClick?.invoke(target)
            return true
        }
        return event.actionMasked == MotionEvent.ACTION_DOWN
    }
}

/**
 * Compact A-Z vertical scrubber rail for fast scrolling inside the App Drawer.
 */
class FastIndexRailView(context: Context) : View(context) {
    private val letters = listOf("#") + ('A'..'Z').map { it.toString() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = SoraTheme.dpF(context, 9.5f)
    }
    var onLetterSelected: ((String) -> Unit)? = null
    private var lastLetter = ""

    fun applyPalette(palette: SoraPalette) {
        paint.color = palette.textMuted
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (letters.isEmpty()) return
        val step = height.toFloat() / letters.size
        val fm = paint.fontMetrics
        val textOffset = -(fm.ascent + fm.descent) / 2f
        letters.forEachIndexed { idx, ch ->
            val cy = step * idx + step / 2f + textOffset
            canvas.drawText(ch, width / 2f, cy, paint)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val idx = ((event.y / height.coerceAtLeast(1)) * letters.size).toInt()
            .coerceIn(0, letters.size - 1)
        val letter = letters[idx]
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (letter != lastLetter) {
                    lastLetter = letter
                    onLetterSelected?.invoke(letter)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                lastLetter = ""
                return true
            }
        }
        return false
    }
}
