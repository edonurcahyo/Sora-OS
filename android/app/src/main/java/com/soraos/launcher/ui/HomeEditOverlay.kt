package com.soraos.launcher.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.soraos.launcher.R
import com.soraos.launcher.theme.SoraTheme

class HomeEditOverlay(
    context: Context,
    private val onWallpaper: () -> Unit,
    private val onHome: () -> Unit,
    private val onWidgets: () -> Unit,
    private val onSettings: () -> Unit,
    private val onDone: () -> Unit
) : FrameLayout(context) {

    init {
        visibility = View.GONE
        isClickable = true
        isFocusable = true
        setBackgroundColor(Color.parseColor("#66020617"))

        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP)
            setPadding(
                SoraTheme.dp(context, 16f),
                SoraTheme.dp(context, 20f),
                SoraTheme.dp(context, 16f),
                SoraTheme.dp(context, 16f)
            )
        }
        top.addView(createTopAction("Cancel", false) { onDone() })
        top.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })
        top.addView(createTopAction("Done", true) { onDone() })

        val bottom = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
            setPadding(
                SoraTheme.dp(context, 16f),
                SoraTheme.dp(context, 12f),
                SoraTheme.dp(context, 16f),
                SoraTheme.dp(context, 32f)
            )
            (layoutParams as FrameLayout.LayoutParams).bottomMargin =
                SoraTheme.dp(context, 128f)
        }
        bottom.addView(createEditAction("Wallpaper", R.drawable.ic_wallpaper, intArrayOf(0xFF34D399.toInt(), 0xFF0F766E.toInt()), onWallpaper))
        bottom.addView(createEditAction("Home", R.drawable.ic_grid, intArrayOf(0xFFC084FC.toInt(), 0xFF7C3AED.toInt()), onHome))
        bottom.addView(createEditAction("Widget", R.drawable.ic_widget, intArrayOf(0xFF60A5FA.toInt(), 0xFF2563EB.toInt()), onWidgets))
        bottom.addView(createEditAction("Settings", R.drawable.ic_settings, intArrayOf(0xFFFBBF24.toInt(), 0xFFEA580C.toInt()), onSettings))

        addView(top)
        addView(bottom)
    }

    fun show() {
        visibility = View.VISIBLE
        alpha = 0f
        animate().alpha(1f).setDuration(180L).start()
    }

    fun hide() {
        animate().alpha(0f).setDuration(140L).withEndAction {
            visibility = View.GONE
            alpha = 1f
        }.start()
    }

    private fun createTopAction(label: String, primary: Boolean, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (primary) Color.WHITE else Color.WHITE)
            minHeight = SoraTheme.dp(context, 48f)
            setPadding(SoraTheme.dp(context, 22f), 0, SoraTheme.dp(context, 22f), 0)
            background = SoraTheme.glassBackground(
                context,
                if (primary) Color.parseColor("#2463EB") else Color.parseColor("#6652A9A4"),
                if (primary) Color.TRANSPARENT else Color.parseColor("#55FFFFFF"),
                999f,
                if (primary) 0f else 1f
            )
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT,
                SoraTheme.dp(context, 48f)
            )
            setOnClickListener { onClick() }
        }

    private fun createEditAction(
        label: String,
        iconRes: Int,
        colors: IntArray,
        onClick: () -> Unit
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            minimumHeight = SoraTheme.dp(context, 88f)
            setPadding(
                SoraTheme.dp(context, 8f),
                SoraTheme.dp(context, 10f),
                SoraTheme.dp(context, 8f),
                SoraTheme.dp(context, 10f)
            )
            layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = SoraTheme.dp(context, 8f)
            }
            setOnClickListener { onClick() }

            val iconTile = FrameLayout(context).apply {
                val radius = SoraTheme.dpF(context, 22f)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    colors
                ).apply {
                    cornerRadius = radius
                    setStroke(SoraTheme.dp(context, 1f), Color.parseColor("#55FFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    SoraTheme.dp(context, 64f),
                    SoraTheme.dp(context, 64f)
                )
                val icon = ImageView(context).apply {
                    setImageResource(iconRes)
                    setColorFilter(Color.WHITE)
                    layoutParams = FrameLayout.LayoutParams(
                        SoraTheme.dp(context, 30f),
                        SoraTheme.dp(context, 30f),
                        Gravity.CENTER
                    )
                }
                addView(icon)
            }
            val text = TextView(context).apply {
                this.text = label
                setTextColor(Color.WHITE)
                textSize = 12f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = SoraTheme.dp(context, 6f)
                }
            }
            addView(iconTile)
            addView(text)
        }
}
