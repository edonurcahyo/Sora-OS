package com.soraos.launcher.theme

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import kotlin.math.min

data class SoraPalette(
    val isDark: Boolean,
    val primary: Int,
    val onPrimary: Int,
    val accent: Int,
    val bgSurface: Int,
    val bgCard: Int,
    val glassDock: Int,
    val glassBorder: Int,
    val scrimDrawer: Int,
    val divider: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textMuted: Int,
    val destructive: Int,
    val onDestructive: Int,
    val homeText: Int,
    val homeShadow: Int
)

object SoraTheme {
    private val DARK = SoraPalette(
        isDark = true,
        primary = Color.parseColor("#6366F1"),
        onPrimary = Color.WHITE,
        accent = Color.parseColor("#7C3AED"),
        bgSurface = Color.parseColor("#0F172A"),
        bgCard = Color.parseColor("#192134"),
        glassDock = Color.parseColor("#960F172A"),
        glassBorder = Color.parseColor("#30FFFFFF"),
        scrimDrawer = Color.parseColor("#EA0B1220"),
        divider = Color.parseColor("#22FFFFFF"),
        textPrimary = Color.parseColor("#F8FAFC"),
        textSecondary = Color.parseColor("#CBD5E1"),
        textMuted = Color.parseColor("#94A3B8"),
        destructive = Color.parseColor("#EF4444"),
        onDestructive = Color.WHITE,
        homeText = Color.WHITE,
        homeShadow = Color.parseColor("#B3000000")
    )

    private val OLED = DARK.copy(
        bgSurface = Color.parseColor("#000000"),
        bgCard = Color.parseColor("#121212"),
        glassDock = Color.parseColor("#A6000000"),
        glassBorder = Color.parseColor("#2AFFFFFF"),
        scrimDrawer = Color.parseColor("#F2000000"),
        primary = Color.parseColor("#818CF8"),
        onPrimary = Color.parseColor("#0F172A")
    )

    private val LIGHT = SoraPalette(
        isDark = false,
        primary = Color.parseColor("#0284C7"),
        onPrimary = Color.WHITE,
        accent = Color.parseColor("#4338CA"),
        bgSurface = Color.parseColor("#F0F9FF"),
        bgCard = Color.WHITE,
        glassDock = Color.parseColor("#B8FFFFFF"),
        glassBorder = Color.parseColor("#200F172A"),
        scrimDrawer = Color.parseColor("#F0F0F9FF"),
        divider = Color.parseColor("#1A0F172A"),
        textPrimary = Color.parseColor("#0F172A"),
        textSecondary = Color.parseColor("#475569"),
        textMuted = Color.parseColor("#64748B"),
        destructive = Color.parseColor("#DC2626"),
        onDestructive = Color.WHITE,
        homeText = Color.WHITE,
        homeShadow = Color.parseColor("#B3000000")
    )

    fun resolve(context: Context, mode: String, accentHex: String = "#0A84FF"): SoraPalette {
        val base = when (mode.lowercase()) {
            "light" -> LIGHT
            "oled" -> OLED
            "system" -> {
                val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
                if (night) DARK else LIGHT
            }
            else -> DARK
        }
        val parsedAccent = runCatching { Color.parseColor(accentHex) }.getOrNull()
        return if (parsedAccent != null) base.copy(primary = parsedAccent) else base
    }

    fun applyAlpha(color: Int, opacityPct: Int): Int {
        val alpha = ((opacityPct.coerceIn(0, 100) / 100f) * 255f).toInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun dp(context: Context, value: Float): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.resources.displayMetrics
        ).toInt()

    fun dpF(context: Context, value: Float): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.resources.displayMetrics
        )

    fun glassBackground(
        context: Context,
        fillColor: Int,
        borderColor: Int,
        radiusDp: Float,
        borderDp: Float = 1f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dpF(context, radiusDp)
        setColor(fillColor)
        setStroke(dp(context, borderDp).coerceAtLeast(1), borderColor)
    }

    /** Respects OS "Remove animations" accessibility setting. */
    fun effectiveAnimDuration(context: Context, baseMs: Long, userScale: Float): Long {
        val sysScale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        if (sysScale <= 0f || userScale <= 0f) return 0L
        return (baseMs * sysScale * userScale).toLong().coerceIn(0L, 600L)
    }

    /**
     * Bounded RenderEffect blur for API 31+ (Android 12/13, Realme C25s).
     * Applied only to focused surfaces (backdrop/sheet), never per RecyclerView item.
     */
    fun applyOptionalBlur(view: View, enabled: Boolean, radiusPx: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (enabled && radiusPx > 0f && !isReducedMotion(view.context)) {
                view.setRenderEffect(
                    RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                )
            } else {
                view.setRenderEffect(null)
            }
        }
    }

    fun isReducedMotion(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) <= 0f
    }.getOrDefault(false)

    /** Renders a Drawable into a masked crisp squircle or circular Bitmap. */
    fun renderMaskedIcon(drawable: Drawable, sizePx: Int, shape: String, cornerPct: Int = 26): Bitmap {
        val safeSize = sizePx.coerceAtLeast(48)
        val raw = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val rawCanvas = Canvas(raw)
        drawable.setBounds(0, 0, safeSize, safeSize)
        drawable.draw(rawCanvas)

        val output = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF(0f, 0f, safeSize.toFloat(), safeSize.toFloat())
        val path = Path()
        val radius = if (shape == "circle" || cornerPct >= 50) {
            min(rect.width(), rect.height()) / 2f
        } else {
            min(rect.width(), rect.height()) * (cornerPct.coerceIn(16, 50) / 100f)
        }
        path.addRoundRect(rect, radius, radius, Path.Direction.CW)
        canvas.drawPath(path, paint)

        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(raw, 0f, 0f, paint)
        paint.xfermode = null
        raw.recycle()
        return output
    }
}
