package com.ramjilive.app.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import com.ramjilive.app.data.StreamPhase
import com.ramjilive.app.data.StreamTelemetry
import kotlin.math.abs

class FloatingBubbleController(
    private val context: Context,
    private val onToggleMute: () -> Unit,
    private val onTogglePrivacyPause: () -> Unit,
    private val onStopStream: () -> Unit,
    private val onReopenApp: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var rootView: LinearLayout? = null
    private var statusPill: TextView? = null
    private var actionRow: LinearLayout? = null
    private var muteButton: TextView? = null
    private var pauseButton: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isExpanded = false
    private var isShown = false

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (isShown || !Settings.canDrawOverlays(context)) return

        val screenWidth = context.resources.displayMetrics.widthPixels
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedDrawable(Color.parseColor("#EE1C1C21"), Color.parseColor("#FF9933"), dp(18))
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }

        val pill = TextView(context).apply {
            text = "● LIVE 00:00"
            setTextColor(Color.parseColor("#FFF5F5F7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(4), dp(2), dp(4), dp(2))
        }

        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding(0, dp(6), 0, dp(2))
        }

        val btnMute = createActionChip("Mute") { onToggleMute() }
        val btnPause = createActionChip("Pause") { onTogglePrivacyPause() }
        val btnReopen = createActionChip("App") { onReopenApp() }
        val btnStop = createActionChip("Stop", bgHex = "#C62828") { onStopStream() }

        actions.addView(btnMute)
        actions.addView(btnPause)
        actions.addView(btnReopen)
        actions.addView(btnStop)

        container.addView(pill)
        container.addView(actions)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(96)
        }

        var initialX = 0
        var initialY = 0
        var downRawX = 0f
        var downRawY = 0f
        var dragging = false

        pill.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        dragging = true
                    }
                    if (dragging) {
                        params.x = initialX + dx
                        params.y = (initialY + dy).coerceAtLeast(dp(24))
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) {
                        isExpanded = !isExpanded
                        actions.visibility = if (isExpanded) View.VISIBLE else View.GONE
                    } else {
                        val center = params.x + (container.width / 2)
                        val targetX = if (center < screenWidth / 2) {
                            dp(8)
                        } else {
                            (screenWidth - container.width - dp(8)).coerceAtLeast(dp(8))
                        }
                        snapToEdge(container, params, targetX)
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(container, params)
            rootView = container
            statusPill = pill
            actionRow = actions
            muteButton = btnMute
            pauseButton = btnPause
            layoutParams = params
            isShown = true
        }
    }

    fun update(telemetry: StreamTelemetry) {
        if (!isShown) return
        val pill = statusPill ?: return
        val elapsed = formatElapsed(telemetry.elapsedSeconds)
        val mbps = if (telemetry.currentBitrateBps > 0L) {
            String.format("%.1f Mbps", telemetry.currentBitrateBps / 1_000_000.0)
        } else {
            "—"
        }
        val prefix = when (telemetry.phase) {
            StreamPhase.LIVE -> "● LIVE"
            StreamPhase.PRIVACY_PAUSED -> "⏸ PAUSED"
            StreamPhase.RECONNECTING -> "↻ RETRY ${telemetry.reconnectAttempt}/${telemetry.maxReconnectAttempts}"
            StreamPhase.CONNECTING, StreamPhase.PREPARING -> "◌ SYNC"
            else -> "■ IDLE"
        }
        pill.text = "$prefix $elapsed • $mbps"
        muteButton?.text = if (telemetry.isAudioMuted) "Unmute" else "Mute"
        pauseButton?.text = if (telemetry.isPrivacyPaused) "Resume" else "Pause"
    }

    fun hide() {
        if (!isShown) return
        rootView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        rootView = null
        statusPill = null
        actionRow = null
        muteButton = null
        pauseButton = null
        layoutParams = null
        isExpanded = false
        isShown = false
    }

    private fun snapToEdge(view: View, params: WindowManager.LayoutParams, targetX: Int) {
        ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                params.x = animator.animatedValue as Int
                if (isShown) {
                    runCatching { windowManager.updateViewLayout(view, params) }
                }
            }
            start()
        }
    }

    private fun createActionChip(
        label: String,
        bgHex: String = "#2A2A32",
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            background = roundedDrawable(Color.parseColor(bgHex), Color.parseColor("#FFB300"), dp(10))
            setPadding(dp(9), dp(5), dp(9), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun roundedDrawable(fillColor: Int, strokeColor: Int, radiusPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fillColor)
            setStroke(dp(1), strokeColor)
            cornerRadius = radiusPx.toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    private fun formatElapsed(totalSeconds: Long): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) String.format("%02d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }
}
