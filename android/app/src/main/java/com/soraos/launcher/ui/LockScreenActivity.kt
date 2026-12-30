package com.soraos.launcher.ui

import android.os.Bundle
import android.text.format.DateFormat
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.soraos.launcher.R
import com.soraos.launcher.system.SettingsStore
import com.soraos.launcher.theme.SoraTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LockScreenActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemBars()
        val settings = SettingsStore(this).load()
        val palette = SoraTheme.resolve(this, settings.themeMode, settings.accentColor)
        setContentView(buildUi(palette.primary))
    }

    private fun buildUi(accentColor: Int): FrameLayout {
        var downY = 0f
        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF07111F.toInt())
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> downY = event.y
                    MotionEvent.ACTION_UP -> {
                        if (downY - event.y > SoraTheme.dp(this@LockScreenActivity, 48f)) {
                            unlockPreview()
                        }
                    }
                }
                true
            }
        }

        val glow = View(this).apply {
            setBackgroundResource(R.drawable.ic_sora_logo)
            backgroundTintList = ColorStateList.valueOf(accentColor)
            alpha = 0.12f
            scaleX = 3.5f
            scaleY = 3.5f
        }
        root.addView(
            glow,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        )

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(
                SoraTheme.dp(context, 24f),
                SoraTheme.dp(context, 72f),
                SoraTheme.dp(context, 24f),
                SoraTheme.dp(context, 48f)
            )
        }

        val time = TextView(this).apply {
            text = if (DateFormat.is24HourFormat(context)) {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            } else {
                SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())
            }
            textSize = 64f
            setTextColor(0xFFF8FAFC.toInt())
            setShadowLayer(18f, 0f, 4f, 0x99000000.toInt())
            gravity = Gravity.CENTER
        }
        val date = TextView(this).apply {
            text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
            textSize = 17f
            setTextColor(0xCCFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        content.addView(time)
        content.addView(date)

        val unlock = TextView(this).apply {
            text = "Swipe up to unlock"
            textSize = 14f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(
                SoraTheme.dp(context, 24f),
                SoraTheme.dp(context, 14f),
                SoraTheme.dp(context, 24f),
                SoraTheme.dp(context, 14f)
            )
            background = SoraTheme.glassBackground(
                context,
                0x660F172A,
                0x55FFFFFF,
                999f
            )
            gravity = Gravity.CENTER
            minHeight = SoraTheme.dp(context, 48f)
            isClickable = true
            isFocusable = true
            contentDescription = "Unlock preview"
            setOnClickListener {
                unlockPreview()
            }
        }

        val hintWrap = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                bottomMargin = SoraTheme.dp(context, 48f)
                marginStart = SoraTheme.dp(context, 32f)
                marginEnd = SoraTheme.dp(context, 32f)
            }
        }
        hintWrap.addView(unlock)
        root.addView(
            content,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        root.addView(hintWrap)
        return root
    }

    private fun unlockPreview() {
        window.decorView.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        finish()
    }

    private fun hideSystemBars() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.insetsController?.apply {
                hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
    }
}
