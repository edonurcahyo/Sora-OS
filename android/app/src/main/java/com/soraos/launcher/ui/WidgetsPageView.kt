package com.soraos.launcher.ui

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.VideoView
import com.soraos.launcher.R
import com.soraos.launcher.system.MediaWidgetPlacement
import com.soraos.launcher.system.WidgetPlacement
import com.soraos.launcher.theme.SoraPalette
import com.soraos.launcher.theme.SoraTheme

/**
 * Native Android AppWidgetHost page inside Sora OS Home ViewPager2.
 * Supports adding, hosting, resizing, and removing real Android app widgets.
 */
class WidgetsPageView(
    context: Context,
    private val appWidgetHost: AppWidgetHost,
    private val appWidgetManager: AppWidgetManager,
    private val onAddWidget: () -> Unit,
    private val onAddPhotoWidget: () -> Unit,
    private val onAddVideoWidget: () -> Unit,
    private val onRemoveWidget: (Int) -> Unit,
    private val onRemoveMediaWidget: (String) -> Unit,
    private val onResizeWidget: (Int, Int) -> Unit
) : ScrollView(context) {

    private val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(
            SoraTheme.dp(context, 16f),
            SoraTheme.dp(context, 16f),
            SoraTheme.dp(context, 16f),
            SoraTheme.dp(context, 128f)
        )
    }

    init {
        isVerticalScrollBarEnabled = false
        clipToPadding = false
        addView(container)
    }

    fun render(
        widgets: List<WidgetPlacement>,
        mediaWidgets: List<MediaWidgetPlacement>,
        palette: SoraPalette,
        topInsetPx: Int
    ) {
        container.setPadding(
            SoraTheme.dp(context, 16f),
            topInsetPx + SoraTheme.dp(context, 16f),
            SoraTheme.dp(context, 16f),
            SoraTheme.dp(context, 132f)
        )
        container.removeAllViews()

        // Header row
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = SoraTheme.dp(context, 14f)
            }
        }
        val title = TextView(context).apply {
            text = context.getString(R.string.widget_panel_title)
            setTextColor(Color.WHITE)
            setShadowLayer(6f, 0f, 1.5f, palette.homeShadow)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        val addBtn = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = SoraTheme.dp(context, 48f)
            setPadding(SoraTheme.dp(context, 16f), 0, SoraTheme.dp(context, 18f), 0)
            background = SoraTheme.glassBackground(context, palette.glassDock, palette.glassBorder, 999f)
            setOnClickListener { onAddWidget() }

            val plus = ImageView(context).apply {
                setImageResource(R.drawable.ic_plus)
                setColorFilter(if (palette.isDark) Color.WHITE else palette.textPrimary)
                layoutParams = LinearLayout.LayoutParams(SoraTheme.dp(context, 18f), SoraTheme.dp(context, 18f))
            }
            val label = TextView(context).apply {
                text = "Add"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (palette.isDark) Color.WHITE else palette.textPrimary)
                layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    marginStart = SoraTheme.dp(context, 6f)
                }
            }
            addView(plus)
            addView(label)
        }
        header.addView(title)
        header.addView(addBtn)
        container.addView(header)

        val mediaActions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = SoraTheme.dp(context, 14f)
            }
        }
        mediaActions.addView(createMediaAction("Photo", onAddPhotoWidget, palette))
        mediaActions.addView(createMediaAction("Video", onAddVideoWidget, palette))
        container.addView(mediaActions)

        if (widgets.isEmpty() && mediaWidgets.isEmpty()) {
            val emptyCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(SoraTheme.dp(context, 24f), SoraTheme.dp(context, 36f), SoraTheme.dp(context, 24f), SoraTheme.dp(context, 36f))
                background = SoraTheme.glassBackground(context, palette.glassDock, palette.glassBorder, 24f)
            }
            val icon = ImageView(context).apply {
                setImageResource(R.drawable.ic_widget)
                setColorFilter(if (palette.isDark) Color.WHITE else palette.textPrimary)
                alpha = 0.85f
                layoutParams = LinearLayout.LayoutParams(SoraTheme.dp(context, 40f), SoraTheme.dp(context, 40f))
            }
            val msg = TextView(context).apply {
                text = context.getString(R.string.widget_empty_hint)
                setTextColor(if (palette.isDark) Color.WHITE else palette.textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    topMargin = SoraTheme.dp(context, 12f)
                }
            }
            val cta = TextView(context).apply {
                text = context.getString(R.string.widget_add_button)
                setTextColor(palette.onPrimary)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                minimumHeight = SoraTheme.dp(context, 48f)
                setPadding(SoraTheme.dp(context, 24f), 0, SoraTheme.dp(context, 24f), 0)
                background = SoraTheme.glassBackground(context, palette.primary, Color.TRANSPARENT, 999f, 0f)
                layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, SoraTheme.dp(context, 48f)).apply {
                    topMargin = SoraTheme.dp(context, 18f)
                }
                setOnClickListener { onAddWidget() }
            }
            emptyCard.addView(icon)
            emptyCard.addView(msg)
            emptyCard.addView(cta)
            container.addView(emptyCard)
            return
        }

        widgets.forEach { wp ->
            val info = appWidgetManager.getAppWidgetInfo(wp.appWidgetId) ?: return@forEach
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = SoraTheme.glassBackground(context, palette.glassDock, palette.glassBorder, 24f)
                setPadding(SoraTheme.dp(context, 10f), SoraTheme.dp(context, 6f), SoraTheme.dp(context, 10f), SoraTheme.dp(context, 10f))
                layoutParams = LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = SoraTheme.dp(context, 14f)
                }
            }

            // Card toolbar (resize + remove)
            val bar = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val wLabel = TextView(context).apply {
                text = info.loadLabel(context.packageManager)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(if (palette.isDark) palette.textSecondary else palette.textPrimary)
                layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = SoraTheme.dp(context, 6f)
                }
            }
            val sizeToggle = TextView(context).apply {
                text = "${wp.heightDp}dp"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(palette.primary)
                gravity = Gravity.CENTER
                minHeight = SoraTheme.dp(context, 36f)
                setPadding(SoraTheme.dp(context, 10f), 0, SoraTheme.dp(context, 10f), 0)
                setOnClickListener {
                    val nextH = when {
                        wp.heightDp < 160 -> 180
                        wp.heightDp < 240 -> 260
                        wp.heightDp < 340 -> 360
                        else -> 120
                    }
                    onResizeWidget(wp.appWidgetId, nextH)
                }
            }
            val removeBtn = ImageButton(context).apply {
                setImageResource(R.drawable.ic_trash)
                setBackgroundColor(Color.TRANSPARENT)
                setColorFilter(palette.destructive)
                contentDescription = context.getString(R.string.widget_remove)
                layoutParams = LinearLayout.LayoutParams(SoraTheme.dp(context, 48f), SoraTheme.dp(context, 48f))
                setOnClickListener { onRemoveWidget(wp.appWidgetId) }
            }
            bar.addView(wLabel)
            bar.addView(sizeToggle)
            bar.addView(removeBtn)

            val hostHolder = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    SoraTheme.dp(context, wp.heightDp.toFloat())
                )
            }
            val hostView = runCatching {
                appWidgetHost.createView(context, wp.appWidgetId, info)
            }.getOrNull()
            if (hostView != null) {
                hostView.setAppWidget(wp.appWidgetId, info)
                hostHolder.addView(hostView, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            }

            card.addView(bar)
            card.addView(hostHolder)
            container.addView(card)
        }

        mediaWidgets.forEach { media ->
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = SoraTheme.glassBackground(context, palette.glassDock, palette.glassBorder, 24f)
                setPadding(SoraTheme.dp(context, 10f), SoraTheme.dp(context, 8f), SoraTheme.dp(context, 10f), SoraTheme.dp(context, 10f))
                layoutParams = LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = SoraTheme.dp(context, 14f)
                }
            }
            val bar = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = SoraTheme.dp(context, 48f)
            }
            val label = TextView(context).apply {
                text = media.type.replaceFirstChar { it.uppercase() }
                setTextColor(if (palette.isDark) palette.textPrimary else palette.textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
            }
            val remove = ImageButton(context).apply {
                setImageResource(R.drawable.ic_close)
                setBackgroundColor(Color.TRANSPARENT)
                setColorFilter(palette.destructive)
                contentDescription = "Remove ${media.type} widget"
                layoutParams = LinearLayout.LayoutParams(SoraTheme.dp(context, 48f), SoraTheme.dp(context, 48f))
                setOnClickListener { onRemoveMediaWidget(media.id) }
            }
            bar.addView(label)
            bar.addView(remove)
            card.addView(bar)

            val holder = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LayoutParams.MATCH_PARENT,
                    SoraTheme.dp(context, media.heightDp.toFloat())
                )
            }
            if (media.type == "photo") {
                holder.addView(ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageURI(Uri.parse(media.uri))
                    layoutParams = FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
                })
            } else {
                holder.addView(VideoView(context).apply {
                    setVideoURI(Uri.parse(media.uri))
                    layoutParams = FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
                    setOnPreparedListener { it.isLooping = true; it.start() }
                })
            }
            card.addView(holder)
            container.addView(card)
        }
    }

    private fun createMediaAction(
        label: String,
        onClick: () -> Unit,
        palette: SoraPalette
    ): TextView = TextView(context).apply {
        text = label
        gravity = Gravity.CENTER
        minHeight = SoraTheme.dp(context, 48f)
        setPadding(SoraTheme.dp(context, 18f), 0, SoraTheme.dp(context, 18f), 0)
        setTextColor(if (palette.isDark) palette.textPrimary else palette.textPrimary)
        typeface = Typeface.DEFAULT_BOLD
        background = SoraTheme.glassBackground(context, palette.glassDock, palette.glassBorder, 999f)
        layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = SoraTheme.dp(context, 8f)
        }
        setOnClickListener { onClick() }
    }
}
