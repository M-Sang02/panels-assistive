package com.manh.panelsassistive

import android.app.Activity
import android.app.Dialog
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Everything for the edge handle (thanh bên) in one file: its prefs, the
 * overlay component, the single-instance host and its settings screen.
 *
 * The handle builds no panel. A drag inward runs one action, saved with the
 * same action ids the gesture settings use.
 */
object EdgeSidebarPrefs {
    const val EDGE_LEFT = 0
    const val EDGE_RIGHT = 1

    /** The strip stays at most 1dp away from the screen edge. */
    const val STRIP_GAP_DP = 1

    private const val FILE_NAME = "panels_assistive"
    private const val KEY_ENABLED = "edge_sidebar_enabled"
    private const val KEY_EDGE = "edge_sidebar_edge"
    private const val KEY_STRIP_WIDTH = "edge_sidebar_strip_width"
    private const val KEY_HANDLE_LENGTH = "edge_sidebar_handle_length"
    private const val KEY_HANDLE_THICKNESS = "edge_sidebar_handle_thickness"
    private const val KEY_POSITION = "edge_sidebar_position"
    private const val KEY_ACTION = "edge_sidebar_action"
    private const val KEY_PANEL_ID = "edge_sidebar_panel_id"
    private const val KEY_COLOR = "edge_sidebar_color"
    private const val KEY_COLOR_OPACITY = "edge_sidebar_color_opacity"
    private const val KEY_BORDER = "edge_sidebar_border"
    private const val KEY_BORDER_COLOR = "edge_sidebar_border_color"
    private const val KEY_BORDER_OPACITY = "edge_sidebar_border_opacity"
    private const val KEY_LANDSCAPE = "edge_sidebar_landscape"
    private const val KEY_LAND_HEIGHT = "edge_sidebar_landscape_length"
    private const val KEY_LAND_STRIP = "edge_sidebar_landscape_strip"
    private const val KEY_REST_ENABLED = "edge_sidebar_rest_enabled"
    private const val KEY_REST_DELAY = "edge_sidebar_rest_delay"
    private const val KEY_REST_OPACITY = "edge_sidebar_rest_opacity"

    private fun store(context: Context) =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun enabled(context: Context) = store(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** [EDGE_LEFT] or [EDGE_RIGHT]. */
    fun edge(context: Context) = store(context).getInt(KEY_EDGE, EDGE_RIGHT).coerceIn(0, 1)

    fun setEdge(context: Context, edge: Int) {
        store(context).edit().putInt(KEY_EDGE, edge.coerceIn(0, 1)).apply()
    }

    /** Touch strip width in dp; kept narrow so it never fights a screen swipe. */
    fun stripWidthDp(context: Context) =
        store(context).getInt(KEY_STRIP_WIDTH, 16).coerceIn(10, 32)

    fun setStripWidthDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_STRIP_WIDTH, value.coerceIn(10, 32)).apply()
    }

    /** Length of the visible bar in dp; it grows from the centre both ways. */
    fun barLengthDp(context: Context) =
        store(context).getInt(KEY_HANDLE_LENGTH, 72).coerceIn(24, 240)

    fun setBarLengthDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_HANDLE_LENGTH, value.coerceIn(24, 240)).apply()
    }

    /** Thickness of the visible bar in dp; it grows left and right. */
    fun barThicknessDp(context: Context) =
        store(context).getInt(KEY_HANDLE_THICKNESS, 6).coerceIn(2, 16)

    fun setBarThicknessDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_HANDLE_THICKNESS, value.coerceIn(2, 16)).apply()
    }

    /** Centre of the bar as a share of the screen height. */
    fun positionPercent(context: Context) =
        store(context).getInt(KEY_POSITION, 50).coerceIn(0, 100)

    fun setPositionPercent(context: Context, value: Int) {
        store(context).edit().putInt(KEY_POSITION, value.coerceIn(0, 100)).apply()
    }

    /** Action id shared with the gesture settings (see [ActionDispatcher]). */
    fun action(context: Context): String =
        store(context).getString(KEY_ACTION, ActionDispatcher.NONE) ?: ActionDispatcher.NONE

    fun setAction(context: Context, action: String) {
        store(context).edit().putString(KEY_ACTION, action).apply()
    }

    /** Panel opened by the "Bảng thanh bên" action; empty means the current panel. */
    fun panelId(context: Context): String =
        store(context).getString(KEY_PANEL_ID, "") ?: ""

    fun setPanelId(context: Context, id: String) {
        store(context).edit().putString(KEY_PANEL_ID, id).apply()
    }

    fun color(context: Context) = store(context).getInt(KEY_COLOR, Color.rgb(24, 41, 61))

    fun setColor(context: Context, color: Int) {
        store(context).edit().putInt(KEY_COLOR, color).apply()
    }

    fun colorOpacity(context: Context) =
        store(context).getInt(KEY_COLOR_OPACITY, 80).coerceIn(0, 100)

    fun setColorOpacity(context: Context, value: Int) {
        store(context).edit().putInt(KEY_COLOR_OPACITY, value.coerceIn(0, 100)).apply()
    }

    fun borderEnabled(context: Context) = store(context).getBoolean(KEY_BORDER, false)

    fun setBorderEnabled(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(KEY_BORDER, enabled).apply()
    }

    fun borderColor(context: Context) = store(context).getInt(KEY_BORDER_COLOR, Color.WHITE)

    fun setBorderColor(context: Context, color: Int) {
        store(context).edit().putInt(KEY_BORDER_COLOR, color).apply()
    }

    fun borderOpacity(context: Context) =
        store(context).getInt(KEY_BORDER_OPACITY, 80).coerceIn(0, 100)

    fun setBorderOpacity(context: Context, value: Int) {
        store(context).edit().putInt(KEY_BORDER_OPACITY, value.coerceIn(0, 100)).apply()
    }

    // Landscape mode: its own length and touch width, bar centred on the edge.
    // It is on by default, so the handle always sits in the middle in landscape.
    fun landscapeEnabled(context: Context) = store(context).getBoolean(KEY_LANDSCAPE, true)

    fun setLandscapeEnabled(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(KEY_LANDSCAPE, enabled).apply()
    }

    fun landscapeBarLengthDp(context: Context) =
        store(context).getInt(KEY_LAND_HEIGHT, 56).coerceIn(24, 240)

    fun setLandscapeBarLengthDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_LAND_HEIGHT, value.coerceIn(24, 240)).apply()
    }

    fun landscapeStripWidthDp(context: Context) =
        store(context).getInt(KEY_LAND_STRIP, 10).coerceIn(10, 32)

    fun setLandscapeStripWidthDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_LAND_STRIP, value.coerceIn(10, 32)).apply()
    }

    // Fade mode (tự làm mờ): the handle turns quiet after a while.
    fun restEnabled(context: Context) = store(context).getBoolean(KEY_REST_ENABLED, false)

    fun setRestEnabled(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(KEY_REST_ENABLED, enabled).apply()
    }

    fun restDelaySeconds(context: Context) =
        store(context).getInt(KEY_REST_DELAY, 8).coerceIn(2, 60)

    fun setRestDelaySeconds(context: Context, value: Int) {
        store(context).edit().putInt(KEY_REST_DELAY, value.coerceIn(2, 60)).apply()
    }

    fun restOpacity(context: Context) =
        store(context).getInt(KEY_REST_OPACITY, 45).coerceIn(5, 100)

    fun setRestOpacity(context: Context, value: Int) {
        store(context).edit().putInt(KEY_REST_OPACITY, value.coerceIn(5, 100)).apply()
    }

    fun isLandscape(context: Context): Boolean =
        context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** Snapshot used by the overlay component; it follows the screen rotation. */
    fun config(context: Context): EdgeSidebarConfig {
        val prefs = store(context)
        val rotated = isLandscape(context) && prefs.getBoolean(KEY_LANDSCAPE, true)
        return EdgeSidebarConfig(
            edge = prefs.getInt(KEY_EDGE, EDGE_RIGHT).coerceIn(0, 1),
            landscape = rotated,
            stripWidthDp = if (rotated) {
                prefs.getInt(KEY_LAND_STRIP, 10).coerceIn(10, 32)
            } else {
                prefs.getInt(KEY_STRIP_WIDTH, 16).coerceIn(10, 32)
            },
            barLengthDp = if (rotated) {
                prefs.getInt(KEY_LAND_HEIGHT, 56).coerceIn(24, 240)
            } else {
                prefs.getInt(KEY_HANDLE_LENGTH, 72).coerceIn(24, 240)
            },
            barThicknessDp = prefs.getInt(KEY_HANDLE_THICKNESS, 6).coerceIn(2, 16),
            positionPercent = if (rotated) 50 else prefs.getInt(KEY_POSITION, 50).coerceIn(0, 100),
            color = prefs.getInt(KEY_COLOR, Color.rgb(24, 41, 61)),
            colorOpacity = prefs.getInt(KEY_COLOR_OPACITY, 80).coerceIn(0, 100),
            borderEnabled = prefs.getBoolean(KEY_BORDER, false),
            borderColor = prefs.getInt(KEY_BORDER_COLOR, Color.WHITE),
            borderOpacity = prefs.getInt(KEY_BORDER_OPACITY, 80).coerceIn(0, 100),
            restEnabled = prefs.getBoolean(KEY_REST_ENABLED, false),
            restDelaySeconds = prefs.getInt(KEY_REST_DELAY, 8).coerceIn(2, 60),
            restOpacity = prefs.getInt(KEY_REST_OPACITY, 45).coerceIn(5, 100)
        )
    }
}

/** Snapshot of the edge handle geometry and look. Change it through [EdgeSidebarPrefs]. */
data class EdgeSidebarConfig(
    val edge: Int = EdgeSidebarPrefs.EDGE_RIGHT,
    val landscape: Boolean = false,
    val stripWidthDp: Int = 16,
    val barLengthDp: Int = 72,
    val barThicknessDp: Int = 4,
    val positionPercent: Int = 50,
    val color: Int = Color.rgb(24, 41, 61),
    val colorOpacity: Int = 80,
    val borderEnabled: Boolean = false,
    val borderColor: Int = Color.WHITE,
    val borderOpacity: Int = 80,
    val restEnabled: Boolean = false,
    val restDelaySeconds: Int = 8,
    val restOpacity: Int = 45
)

/**
 * Small edge handle. A drag inward runs the action saved by
 * [EdgeSidebarPrefs.action]. It sits 1dp from the screen edge and never covers
 * the screen; while a float-ball panel is open it hides itself.
 */
class EdgeSidebar(context: Context) {
    private val appContext: Context = context.applicationContext
    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(appContext).scaledTouchSlop

    private var config: EdgeSidebarConfig = EdgeSidebarPrefs.config(appContext)

    private var stripView: View? = null
    private var stripHandle: View? = null
    private var stripParams: WindowManager.LayoutParams? = null
    private var stripAttached = false
    private var covered = false

    private var downRawX = 0f
    private var downRawY = 0f
    private var lockedHorizontal = false
    private var maxInward = 0f

    // Small round bubble that shows the action while the finger is dragged in.
    private var bubbleView: FrameLayout? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    // System bar insets, read from the handle window. They keep the bar out of
    // the status bar and the navigation bar, so a swipe is never blocked there.
    private var insetTop = 0
    private var insetBottom = 0
    private var insetLeft = 0
    private var insetRight = 0

    private val restRunnable = Runnable { paintHandle(rested = true) }

    /** Rebuilds the handle when the screen rotates, for the landscape mode. */
    private val rotationCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            refresh()
        }

        override fun onLowMemory() = Unit
    }

    private val screenHeight: Int
        get() = appContext.resources.displayMetrics.heightPixels
    private val isLeftEdge: Boolean
        get() = config.edge == EdgeSidebarPrefs.EDGE_LEFT

    private fun dp(value: Int): Int =
        (value * appContext.resources.displayMetrics.density).toInt()

    // ---------------------------------------------------------------- lifecycle

    /** Reads the prefs and shows the handle. Safe to call twice. */
    fun attach() {
        config = EdgeSidebarPrefs.config(appContext)
        if (!Settings.canDrawOverlays(appContext)) return
        appContext.registerComponentCallbacks(rotationCallbacks)
        attachStrip()
        scheduleRest()
    }

    fun detach() {
        runCatching { appContext.unregisterComponentCallbacks(rotationCallbacks) }
        handler.removeCallbacks(restRunnable)
        hideBubble(animated = false)
        removeStrip()
    }

    /** Re-reads prefs and rebuilds the handle, no animation. */
    fun refresh() {
        detach()
        attach()
    }

    /** Hides the whole handle while a float-ball panel needs the space. */
    fun setCovered(value: Boolean) {
        if (covered == value) return
        covered = value
        if (covered) removeStrip() else attach()
    }

    /** Moves the handle at once, used by the position panel while dragging. */
    fun applyPosition(percent: Int) {
        config = config.copy(positionPercent = percent.coerceIn(0, 100))
        val params = stripParams ?: return
        params.y = barTop(params.height)
        stripView?.let { runCatching { windowManager.updateViewLayout(it, params) } }
    }

    // ------------------------------------------------------------------ window

    private fun attachStrip() {
        if (stripAttached || covered) return
        val stripWidth = dp(config.stripWidthDp)
        val barLength = dp(config.barLengthDp)
        // The touch area is exactly the bar, so a swipe works only where the
        // bar is drawn and it grows when the bar grows.
        val stripHeight = barLength
        val handle = FrameLayout(appContext).apply {
            background = null
            contentDescription = "Kéo để chạy hành động thanh bên"
            setOnTouchListener { _, event -> onStripTouch(event) }
        }
        val bar = View(appContext)
        handle.addView(
            bar,
            FrameLayout.LayoutParams(
                dp(config.barThicknessDp),
                barLength,
                Gravity.CENTER_VERTICAL or if (isLeftEdge) Gravity.START else Gravity.END
            )
        )
        stripHandle = bar
        paintHandle()
        val params = WindowManager.LayoutParams(
            stripWidth,
            stripHeight,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or if (isLeftEdge) Gravity.START else Gravity.END
            x = stripGap() + edgeInset()
            y = barTop(stripHeight)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching { windowManager.addView(handle, params) }.onFailure { return }
        stripView = handle
        stripParams = params
        stripAttached = true
        // Keep the whole bar out of the system back gesture area.
        handle.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                view: View,
                left: Int, top: Int, right: Int, bottom: Int,
                oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && view.width > 0) {
                    view.systemGestureExclusionRects =
                        listOf(Rect(0, 0, view.width, view.height))
                }
            }
        })
        handle.post { syncInsets(handle) }
    }

    /** Reads the system bars and re-lays the bar inside the safe area. */
    private fun syncInsets(view: View) {
        if (stripView !== view) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            view.rootWindowInsets?.let { insets ->
                @Suppress("DEPRECATION")
                val bars = insets.systemWindowInsets
                insetTop = bars.top
                @Suppress("DEPRECATION")
                insetBottom = bars.bottom
                @Suppress("DEPRECATION")
                insetLeft = bars.left
                @Suppress("DEPRECATION")
                insetRight = bars.right
            }
        }
        val params = stripParams ?: return
        params.x = stripGap() + edgeInset()
        params.y = barTop(params.height)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun stripGap(): Int = dp(EdgeSidebarPrefs.STRIP_GAP_DP)

    /** Room taken by a side navigation bar in landscape, on the bar's edge. */
    private fun edgeInset(): Int = if (isLeftEdge) insetLeft else insetRight

    /**
     * Top of the bar inside the safe area. The percent is the bar centre, so 50%
     * is the middle of the screen; the bar never sits under a system bar.
     */
    private fun barTop(stripHeight: Int): Int {
        val margin = dp(EDGE_MARGIN_DP)
        val top = insetTop + margin
        val bottom = (screenHeight - insetBottom - margin).coerceAtLeast(top + stripHeight)
        val centre = top + (bottom - top) * config.positionPercent / 100f
        val highest = top
        val lowest = (bottom - stripHeight).coerceAtLeast(highest)
        return (centre - stripHeight / 2f).toInt().coerceIn(highest, lowest)
    }

    private fun removeStrip() {
        val view = stripView ?: return
        if (stripAttached) runCatching { windowManager.removeView(view) }
        stripView = null
        stripParams = null
        stripAttached = false
        // The insets belong to the removed window; read them again on attach.
        insetTop = 0
        insetBottom = 0
        insetLeft = 0
        insetRight = 0
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    // ------------------------------------------------------------------- drag

    /**
     * The bar itself never moves. A drag out shows a small round bubble with the
     * assigned action; a release runs it, a pull back to the edge cancels it.
     */
    private fun onStripTouch(event: MotionEvent): Boolean {
        val action = EdgeSidebarPrefs.action(appContext)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                lockedHorizontal = false
                maxInward = 0f
                handler.removeCallbacks(restRunnable)
                paintHandle()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val inward = if (isLeftEdge) event.rawX - downRawX else downRawX - event.rawX
                if (!lockedHorizontal) {
                    val dx = abs(event.rawX - downRawX)
                    val dy = abs(event.rawY - downRawY)
                    // A mostly vertical gesture belongs to the screen below.
                    if (dy > dx && dy > touchSlop) {
                        cancelDrag()
                        return false
                    }
                    if (dx <= touchSlop) return true
                    lockedHorizontal = true
                    showBubble(action)
                }
                maxInward = max(maxInward, inward)
                moveBubble(event.rawX, event.rawY)
                dimBubble(inward < dp(TRIGGER_DP) / 2f)
                return true
            }

            MotionEvent.ACTION_UP -> {
                val fired = lockedHorizontal && maxInward >= dp(TRIGGER_DP) &&
                    action != ActionDispatcher.NONE && action.isNotBlank()
                hideBubble(animated = true)
                scheduleRest()
                if (fired) runAction(action)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                cancelDrag()
                return true
            }
        }
        return false
    }

    private fun cancelDrag() {
        hideBubble(animated = true)
        scheduleRest()
    }

    /** Runs the assigned action; it is the same id the gesture settings store. */
    private fun runAction(action: String) {
        if (action == ActionDispatcher.NONE || action.isBlank()) return
        stripView?.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        runCatching { ActionDispatcher.dispatch(appContext, action) }
    }

    // ------------------------------------------------------------------ bubble

    private fun showBubble(action: String) {
        hideBubble(animated = false)
        if (action == ActionDispatcher.NONE || action.isBlank()) return
        val size = dp(BUBBLE_DP)
        val bubble = FrameLayout(appContext).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(config.color, (config.colorOpacity + 15).coerceIn(0, 100)))
                if (config.borderEnabled) {
                    setStroke(
                        dp(1).coerceAtLeast(1),
                        withAlpha(config.borderColor, config.borderOpacity)
                    )
                }
            }
            addView(
                ActionGlyphView(appContext, action, Color.WHITE),
                FrameLayout.LayoutParams(
                    dp(BUBBLE_GLYPH_DP),
                    dp(BUBBLE_GLYPH_DP),
                    Gravity.CENTER
                )
            )
            alpha = 0f
        }
        val params = WindowManager.LayoutParams(
            size,
            size,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (runCatching { windowManager.addView(bubble, params) }.isFailure) return
        bubbleView = bubble
        bubbleParams = params
        bubble.animate().alpha(1f).setDuration(90).start()
    }

    /** Keeps the bubble under the finger, a little above the touch point. */
    private fun moveBubble(rawX: Float, rawY: Float) {
        val params = bubbleParams ?: return
        val half = dp(BUBBLE_DP) / 2
        params.x = (rawX - half).toInt()
        params.y = (rawY - half).toInt()
        bubbleView?.let { runCatching { windowManager.updateViewLayout(it, params) } }
    }

    /** A dim bubble means a release here cancels the action. */
    private fun dimBubble(dim: Boolean) {
        val bubble = bubbleView ?: return
        bubble.animate().cancel()
        bubble.alpha = if (dim) 0.35f else 1f
    }

    private fun hideBubble(animated: Boolean) {
        val bubble = bubbleView
        bubbleView = null
        bubbleParams = null
        if (bubble == null) return
        if (!animated) {
            runCatching { windowManager.removeView(bubble) }
            return
        }
        bubble.animate()
            .alpha(0f)
            .scaleX(0.6f)
            .scaleY(0.6f)
            .setDuration(120L)
            .withEndAction { runCatching { windowManager.removeView(bubble) } }
            .start()
    }

    // ------------------------------------------------------------------- look

    private fun paintHandle(rested: Boolean = false) {
        val handle = stripHandle ?: return
        handle.background = GradientDrawable().apply {
            // Rounded ends, like the bar in the reference picture.
            cornerRadius = dp(config.barThicknessDp) / 2f
            setColor(withAlpha(config.color, config.colorOpacity))
            if (config.borderEnabled) {
                setStroke(dp(1).coerceAtLeast(1), withAlpha(config.borderColor, config.borderOpacity))
            }
        }
        handle.alpha = if (config.restEnabled && rested) config.restOpacity / 100f else 1f
    }

    private fun scheduleRest() {
        handler.removeCallbacks(restRunnable)
        if (!config.restEnabled) {
            paintHandle(rested = false)
            return
        }
        handler.postDelayed(restRunnable, config.restDelaySeconds * 1000L)
    }

    private fun withAlpha(color: Int, percent: Int): Int {
        val alpha = percent.coerceIn(0, 100) * 255 / 100
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    private companion object {
        /** Inward drag, in dp, that runs the assigned action. */
        const val TRIGGER_DP = 20

        /** Round action bubble size and its icon size, in dp. */
        const val BUBBLE_DP = 56
        const val BUBBLE_GLYPH_DP = 26

        /** Free space kept between the bar and a system bar, in dp. */
        const val EDGE_MARGIN_DP = 6
    }
}

/**
 * Keeps one edge handle attached to the app, and starts the overlay service
 * when only the handle is on, so it does not depend on the float ball.
 */
object EdgeSidebarHost {
    private var sidebar: EdgeSidebar? = null
    private val handler = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null

    /** Debounced so a slider drag in settings rebuilds the strip once. */
    fun sync(context: Context) {
        val app = context.applicationContext
        val wanted = EdgeSidebarPrefs.enabled(app) && AppPrefs.hasOverlayPermission(app)
        pending?.let { handler.removeCallbacks(it) }
        pending = null
        if (!wanted) {
            sidebar?.detach()
            sidebar = null
            // Let the service stop itself when the float ball is off too.
            if (FloatBallService.running) {
                runCatching {
                    FloatBallService.start(app, FloatBallService.ACTION_SYNC_OVERLAYS)
                }
            }
            return
        }
        if (!FloatBallService.running) {
            runCatching { FloatBallService.start(app, FloatBallService.ACTION_SYNC_OVERLAYS) }
        }
        val action = Runnable {
            val current = sidebar
            if (current == null) {
                sidebar = EdgeSidebar(app).also { it.attach() }
            } else {
                current.refresh()
            }
        }
        pending = action
        handler.postDelayed(action, 120L)
    }

    /** Moves the handle live while the position panel is dragged. */
    fun previewPosition(context: Context, percent: Int) {
        sidebar?.applyPosition(percent)
    }

    /** Hides the handle while a float-ball panel occupies the screen. */
    fun setCovered(context: Context, covered: Boolean) {
        sidebar?.setCovered(covered)
    }

    fun release() {
        pending?.let { handler.removeCallbacks(it) }
        pending = null
        sidebar?.detach()
        sidebar = null
    }
}

/**
 * One compact screen for the edge handle: on/off, assigned action, edge,
 * position, bar size, colour, border and the landscape mode.
 */
class EdgeSidebarSettingsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = GlassUi.PAGE_COLOR
        window.navigationBarColor = GlassUi.PAGE_COLOR
        render()
    }

    override fun onResume() {
        super.onResume()
        EdgeSidebarHost.sync(this)
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(28))
            background = GlassUi.pageBackground()
        }
        root.addView(GlassUi.backBar(this) { finish() })
        root.addView(GlassUi.pageHeader(
            this,
            "Thanh bên",
            "Kéo dải ở mép màn hình để chạy hành động đã gán."
        ))

        root.addView(GlassUi.glassCard(this).apply {
            addView(switchRow("Bật thanh bên", EdgeSidebarPrefs.enabled(this@EdgeSidebarSettingsActivity)) { enabled ->
                EdgeSidebarPrefs.setEnabled(this@EdgeSidebarSettingsActivity, enabled)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                render()
            })
            addView(label(
                "Dải nằm sát mép và tự tránh thanh trạng thái, nút điều hướng.",
                12,
                GlassUi.TEXT_MUTED
            ).apply { setPadding(0, dp(6), 0, 0) })
        })

        root.addView(settingRow("Hành động khi kéo", actionSummary()) {
            pickAction()
        })
        root.addView(panelCard(), cardParams())

        val look = GlassUi.glassCard(this).apply {
            addView(GlassUi.cardTitle(this@EdgeSidebarSettingsActivity, "Kích thước và vị trí"))
            addView(edgeTabs())
            addView(positionRow())
            addSlider(
                this,
                "Chiều dài nút",
                "%d dp",
                EdgeSidebarPrefs.barLengthDp(this@EdgeSidebarSettingsActivity),
                24,
                240
            ) {
                EdgeSidebarPrefs.setBarLengthDp(this@EdgeSidebarSettingsActivity, it)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
            }
            addSlider(
                this,
                "Độ dày nút",
                "%d dp",
                EdgeSidebarPrefs.barThicknessDp(this@EdgeSidebarSettingsActivity),
                2,
                16
            ) {
                EdgeSidebarPrefs.setBarThicknessDp(this@EdgeSidebarSettingsActivity, it)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
            }
            addSlider(
                this,
                "Độ dày vùng bắt chạm",
                "%d dp",
                EdgeSidebarPrefs.stripWidthDp(this@EdgeSidebarSettingsActivity),
                10,
                32
            ) {
                EdgeSidebarPrefs.setStripWidthDp(this@EdgeSidebarSettingsActivity, it)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
            }
        }
        root.addView(look, cardParams())

        val colour = GlassUi.glassCard(this).apply {
            addView(GlassUi.cardTitle(this@EdgeSidebarSettingsActivity, "Màu và viền"))
            addView(colorRow("Màu nút"))
            addView(switchRow("Viền", EdgeSidebarPrefs.borderEnabled(this@EdgeSidebarSettingsActivity)) { enabled ->
                EdgeSidebarPrefs.setBorderEnabled(this@EdgeSidebarSettingsActivity, enabled)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                render()
            })
            if (EdgeSidebarPrefs.borderEnabled(this@EdgeSidebarSettingsActivity)) {
                addView(borderColorRow("Màu viền"))
            }
        }
        root.addView(colour, cardParams())

        val landscape = GlassUi.glassCard(this).apply {
            addView(switchRow(
                "Chế độ ngang",
                EdgeSidebarPrefs.landscapeEnabled(this@EdgeSidebarSettingsActivity)
            ) { enabled ->
                EdgeSidebarPrefs.setLandscapeEnabled(this@EdgeSidebarSettingsActivity, enabled)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                render()
            })
            addView(label(
                "Khi máy nằm ngang, nút dùng kích thước riêng, nằm giữa mép và né thanh điều hướng bên.",
                12,
                GlassUi.TEXT_MUTED
            ).apply { setPadding(0, dp(6), 0, 0) })
            if (EdgeSidebarPrefs.landscapeEnabled(this@EdgeSidebarSettingsActivity)) {
                addSlider(
                    this,
                    "Chiều dài nút khi ngang",
                    "%d dp",
                    EdgeSidebarPrefs.landscapeBarLengthDp(this@EdgeSidebarSettingsActivity),
                    24,
                    240
                ) {
                    EdgeSidebarPrefs.setLandscapeBarLengthDp(this@EdgeSidebarSettingsActivity, it)
                    EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                }
                addSlider(
                    this,
                    "Vùng chạm khi ngang",
                    "%d dp",
                    EdgeSidebarPrefs.landscapeStripWidthDp(this@EdgeSidebarSettingsActivity),
                    10,
                    32
                ) {
                    EdgeSidebarPrefs.setLandscapeStripWidthDp(this@EdgeSidebarSettingsActivity, it)
                    EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                }
            }
        }
        root.addView(landscape, cardParams())

        GlassUi.setPageContent(this, ScrollView(this).apply { addView(root) })
    }

    private fun cardParams(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(10) }

    private fun edgeTabs(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(8), 0, dp(4))
        listOf("Mép trái", "Mép phải").forEachIndexed { index, text ->
            addView(TextView(this@EdgeSidebarSettingsActivity).apply {
                this.text = text
                textSize = 13f
                gravity = Gravity.CENTER
                val selected = (index == 0) ==
                    (EdgeSidebarPrefs.edge(this@EdgeSidebarSettingsActivity) ==
                        EdgeSidebarPrefs.EDGE_LEFT)
                setTextColor(if (selected) GlassUi.ACCENT else GlassUi.TEXT_SECONDARY)
                setTypeface(typeface, Typeface.BOLD)
                background = GlassUi.tabSurface(this@EdgeSidebarSettingsActivity, selected)
                isClickable = true
                isFocusable = true
                minimumHeight = dp(42)
                setOnClickListener {
                    EdgeSidebarPrefs.setEdge(this@EdgeSidebarSettingsActivity, index)
                    EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                    render()
                }
            }, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                if (index > 0) marginStart = dp(6)
            })
        }
    }

    /** Opens the small drag panel that moves the handle up and down. */
    private fun positionRow(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(8), 0, 0)
        isClickable = true
        isFocusable = true
        contentDescription = "Di chuyển vị trí cố định của thanh bên"
        addView(LinearLayout(this@EdgeSidebarSettingsActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(label("Di chuyển vị trí", 14, GlassUi.TEXT_PRIMARY, true))
            addView(label(
                "Đang ở ${EdgeSidebarPrefs.positionPercent(this@EdgeSidebarSettingsActivity)}% chiều cao",
                12,
                GlassUi.TEXT_MUTED
            ).apply { setPadding(0, dp(3), 0, 0) })
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(
            LucideGlyphView(this@EdgeSidebarSettingsActivity, "chevron-right", GlassUi.TEXT_MUTED),
            LinearLayout.LayoutParams(dp(18), dp(18))
        )
        setOnClickListener { showPositionPanel() }
    }

    private fun showPositionPanel() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val card = GlassUi.glassCard(this)
        var percent = EdgeSidebarPrefs.positionPercent(this)
        val value = label("$percent%", 13, GlassUi.ACCENT, true)
        card.addView(GlassUi.cardTitle(this, "Vị trí thanh bên"))
        card.addView(label(
            "Kéo lên xuống để ước lượng vị trí, nút ở mép chạy theo.",
            12,
            GlassUi.TEXT_MUTED
        ).apply { setPadding(0, dp(4), 0, dp(6)) })
        card.addView(value)
        val barHeight = (resources.displayMetrics.heightPixels * 0.32f).toInt().coerceAtLeast(dp(180))
        card.addView(VerticalPositionBar(this, percent) { next ->
            percent = next
            value.text = "$next%"
            EdgeSidebarPrefs.setPositionPercent(this, next)
            EdgeSidebarHost.previewPosition(this, next)
        }, LinearLayout.LayoutParams(dp(70), barHeight).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        dialog.setContentView(card)
        dialog.window?.let { win ->
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            win.setLayout(dp(240), WindowManager.LayoutParams.WRAP_CONTENT)
            win.setGravity(Gravity.CENTER)
        }
        dialog.setOnDismissListener { render() }
        dialog.show()
    }

    private fun settingRow(
        title: String,
        subtitle: String,
        onClick: () -> Unit
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(12), dp(12), dp(12))
        background = GlassUi.glassSurface(this@EdgeSidebarSettingsActivity, 20)
        isClickable = true
        isFocusable = true
        contentDescription = title
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) }
        addView(GlassUi.iconTile(this@EdgeSidebarSettingsActivity, "play", sizeDp = 40, glyphDp = 20))
        addView(LinearLayout(this@EdgeSidebarSettingsActivity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
            addView(label(title, 15, GlassUi.TEXT_PRIMARY, true))
            addView(label(subtitle, 12, GlassUi.TEXT_MUTED).apply { setPadding(0, dp(3), 0, 0) })
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(
            LucideGlyphView(this@EdgeSidebarSettingsActivity, "chevron-right", GlassUi.TEXT_MUTED),
            LinearLayout.LayoutParams(dp(18), dp(18))
        )
    }

    /** Picks the panel that the "Bảng thanh bên" action opens. */
    private fun panelCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(GlassUi.cardTitle(this@EdgeSidebarSettingsActivity, "Bảng thanh bên"))
        addView(label(
            "Gán hành động “Bảng thanh bên” để kéo mở bảng đã chọn. Bảng thanh bên là bản sao riêng của bảng tiện ích, mặc định bám vào một bên màn hình.",
            12,
            GlassUi.TEXT_MUTED
        ).apply { setPadding(0, dp(4), 0, dp(8)) })
        addView(LinearLayout(this@EdgeSidebarSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GlassUi.fieldBackground(this@EdgeSidebarSettingsActivity, 16)
            minimumHeight = dp(52)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isClickable = true
            isFocusable = true
            contentDescription = "Chọn bảng mở từ thanh bên"
            setOnClickListener { showPanelPicker() }
            addView(GlassUi.iconTile(this@EdgeSidebarSettingsActivity, "layout-grid", 38, 20))
            addView(LinearLayout(this@EdgeSidebarSettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(8), 0)
                addView(label("Bảng mở khi kéo", 14, GlassUi.TEXT_PRIMARY, true))
                addView(label(panelSummary(), 12, GlassUi.TEXT_MUTED).apply {
                    setPadding(0, dp(3), 0, 0)
                })
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                LucideGlyphView(this@EdgeSidebarSettingsActivity, "chevron-right", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(18), dp(18))
            )
        })
        addView(label("Bám vào", 14, GlassUi.TEXT_PRIMARY, true).apply {
            setPadding(0, dp(10), 0, 0)
        })
        addView(sideEdgeTabs())
        addView(GlassUi.actionButton(
            this@EdgeSidebarSettingsActivity,
            "Mở cài đặt bảng"
        ) { openPanelSettings() }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) })
    }

    /** Chooses the screen edge the side panel docks to. */
    private fun sideEdgeTabs(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(8), 0, dp(4))
        listOf("Bên trái", "Bên phải").forEachIndexed { index, text ->
            addView(TextView(this@EdgeSidebarSettingsActivity).apply {
                this.text = text
                textSize = 13f
                gravity = Gravity.CENTER
                val selected = AppPrefs.sidePanelEdge(this@EdgeSidebarSettingsActivity) == index
                setTextColor(if (selected) GlassUi.ACCENT else GlassUi.TEXT_SECONDARY)
                setTypeface(typeface, Typeface.BOLD)
                background = GlassUi.tabSurface(this@EdgeSidebarSettingsActivity, selected)
                isClickable = true
                isFocusable = true
                minimumHeight = dp(42)
                setOnClickListener {
                    AppPrefs.setSidePanelEdge(this@EdgeSidebarSettingsActivity, index)
                    render()
                }
            }, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                if (index > 0) marginStart = dp(6)
            })
        }
    }

    private fun panelSummary(): String {
        val pages = AppPrefs.panelPages(this, false, true)
        val chosen = EdgeSidebarPrefs.panelId(this)
        val page = pages.firstOrNull { it.id == chosen } ?: pages.firstOrNull()
        return page?.let { "${it.name} · ${it.areaColumns}×${it.areaRows}" } ?: "Chưa có bảng"
    }

    private fun showPanelPicker() {
        val pages = AppPrefs.panelPages(this, false, true)
        val chosen = EdgeSidebarPrefs.panelId(this)
        val current = chosen.ifBlank { AppPrefs.currentPanelId(this, false, true) }
        GlassDialogs.show(
            this,
            "Chọn bảng",
            pages.map {
                GlassDialogs.Item(
                    id = it.id,
                    label = it.name,
                    actionId = it.id,
                    selected = it.id == current
                )
            },
            "Bảng sẽ mở khi kéo thanh bên"
        ) { picked ->
            EdgeSidebarPrefs.setPanelId(this, picked.id)
            AppPrefs.setCurrentPanel(this, false, picked.id, true)
            render()
        }
    }

    private fun openPanelSettings() {
        val chosen = EdgeSidebarPrefs.panelId(this)
        if (chosen.isNotBlank()) AppPrefs.setCurrentPanel(this, false, chosen, true)
        startActivity(
            Intent(this, WidgetPanelSettingsActivity::class.java)
                .putExtra(WidgetPanelSettingsActivity.EXTRA_LANDSCAPE_LAYOUT, false)
                .putExtra(WidgetPanelSettingsActivity.EXTRA_SIDE_PANEL, true)
        )
    }

    private fun switchRow(
        title: String,
        checked: Boolean,
        onChanged: (Boolean) -> Unit
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(label(title, 14, GlassUi.TEXT_PRIMARY, true),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(GlassUi.switch(this@EdgeSidebarSettingsActivity, checked, onChanged))
    }

    private fun colorRow(title: String): LinearLayout {
        var current = EdgeSidebarPrefs.color(this)
        var opacity = EdgeSidebarPrefs.colorOpacity(this)
        val swatch = View(this).apply { background = swatchDrawable(current, opacity) }
        fun pushColor() {
            swatch.background = swatchDrawable(current, opacity)
            EdgeSidebarPrefs.setColor(this, current)
            EdgeSidebarPrefs.setColorOpacity(this, opacity)
            EdgeSidebarHost.sync(this)
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GlassUi.fieldBackground(this@EdgeSidebarSettingsActivity, 14)
            minimumHeight = dp(46)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                PanelColorPicker.show(
                    this@EdgeSidebarSettingsActivity,
                    current,
                    title,
                    AppPrefs.panelPalette,
                    opacity,
                    0,
                    "Độ trong suốt",
                    { value ->
                        opacity = value
                        pushColor()
                    }
                ) { color ->
                    current = color
                    pushColor()
                }
            }
            addView(label(title, 13, GlassUi.TEXT_SECONDARY),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(swatch, LinearLayout.LayoutParams(dp(42), dp(32)).apply {
                marginStart = dp(10)
            })
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
    }

    private fun borderColorRow(title: String): LinearLayout {
        var current = EdgeSidebarPrefs.borderColor(this)
        var opacity = EdgeSidebarPrefs.borderOpacity(this)
        val swatch = View(this).apply {
            background = swatchDrawable(current, opacity, strokeColor = Color.WHITE)
        }
        fun pushColor() {
            swatch.background = swatchDrawable(current, opacity, strokeColor = Color.WHITE)
            EdgeSidebarPrefs.setBorderColor(this, current)
            EdgeSidebarPrefs.setBorderOpacity(this, opacity)
            EdgeSidebarHost.sync(this)
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GlassUi.fieldBackground(this@EdgeSidebarSettingsActivity, 14)
            minimumHeight = dp(46)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                PanelColorPicker.show(
                    this@EdgeSidebarSettingsActivity,
                    current,
                    title,
                    AppPrefs.panelPalette,
                    opacity,
                    0,
                    "Độ trong suốt viền",
                    { value ->
                        opacity = value
                        pushColor()
                    }
                ) { color ->
                    current = color
                    pushColor()
                }
            }
            addView(label(title, 13, GlassUi.TEXT_SECONDARY),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(swatch, LinearLayout.LayoutParams(dp(42), dp(32)).apply {
                marginStart = dp(10)
            })
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
    }

    private fun swatchDrawable(
        color: Int,
        opacity: Int,
        strokeColor: Int = Color.argb(90, 235, 244, 255)
    ): GradientDrawable {
        val alpha = opacity.coerceIn(0, 100) * 255 / 100
        return GradientDrawable().apply {
            setColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)))
            cornerRadius = dp(9).toFloat()
            setStroke(dp(1), strokeColor)
        }
    }

    // ------------------------------------------------------------ action picker

    private fun actionId(): String {
        val action = EdgeSidebarPrefs.action(this)
        return if (action.isBlank()) ActionDispatcher.NONE else action
    }

    private fun actionSummary(): String {
        val action = actionId()
        if (action == ActionDispatcher.NONE) {
            return "Chưa gán · kéo sẽ không làm gì"
        }
        return ActionDispatcher.selectedActionLabel(action)
            ?: ActionDispatcher.navLabel(this, ActionDispatcher.selectedActionType(action))
            ?: ActionDispatcher.advancedLabel(this, action)
            ?: ActionDispatcher.hideBallLabel(this, action)
            ?: ActionDispatcher.rotationLabel(this, action)
            ?: ActionDispatcher.ringerPresetLabel(this, action)
            ?: ActionDispatcher.pickerActions(this).firstOrNull { it.id == action }?.label
            ?: action
    }

    /** Same list and same second steps the gesture rows use. */
    private fun pickAction() {
        val current = actionId()
        val actions = ActionDispatcher.pickerActions(this)
        val items = actions.map { choice ->
            GlassDialogs.Item(
                id = choice.id,
                label = choice.label,
                actionId = choice.id.takeIf { it != ActionDispatcher.NONE },
                glyph = if (choice.id == ActionDispatcher.NONE) "ban" else null,
                selected = choice.id == current.shortcutGroup()
            )
        }
        GlassDialogs.show(this, "Chọn hành động", items, "Gán hành động cho thanh bên") { picked ->
            val choice = actions.firstOrNull { it.id == picked.id } ?: return@show
            when {
                choice.id == ActionDispatcher.OPEN_SELECTED_APP ||
                    choice.id == ActionDispatcher.OPEN_SELECTED_SHORTCUT -> {
                    startActivity(
                        Intent(this, WidgetPickerActivity::class.java)
                            .putExtra(
                                WidgetPickerActivity.EXTRA_ITEM_TYPE,
                                if (choice.id == ActionDispatcher.OPEN_SELECTED_APP) {
                                    PanelItemType.APP
                                } else {
                                    PanelItemType.SHORTCUT
                                }
                            )
                            .putExtra(
                                WidgetPickerActivity.EXTRA_ACTION_PICKER_TARGET,
                                WidgetPickerActivity.ACTION_PICKER_EDGE_SIDEBAR
                            )
                            .putExtra(WidgetPickerActivity.EXTRA_INITIAL_ACTION, current)
                    )
                }
                choice.requiresAccessibility && !AccessibilityActionService.isConnected() -> {
                    Toast.makeText(
                        this,
                        R.string.enable_accessibility_for_action,
                        Toast.LENGTH_LONG
                    ).show()
                    ActionDispatcher.openAccessibilitySettings(this)
                }
                choice.id == ActionDispatcher.HIDE_FLOAT_BALL -> {
                    ActionDispatcher.pickHideBallDuration(this) { minutes ->
                        commit(ActionDispatcher.hideBallId(minutes))
                    }
                }
                choice.id == ActionDispatcher.NAV_GROUP -> {
                    val navs = ActionDispatcher.navChoices(this)
                    GlassDialogs.show(
                        this,
                        choice.label,
                        navs.map {
                            GlassDialogs.Item(
                                id = it.id,
                                label = it.label,
                                actionId = it.id,
                                selected = it.id == current
                            )
                        },
                        "Chọn một nút điều hướng"
                    ) { navPicked ->
                        navs.firstOrNull { it.id == navPicked.id }?.let { commit(it.id) }
                    }
                }
                choice.id == ActionDispatcher.ADVANCED_SHORTCUTS -> {
                    ActionDispatcher.pickAdvancedShortcut(this, current) { chosen ->
                        commit(chosen.id)
                    }
                }
                choice.id == ActionDispatcher.RINGER_PRESET -> {
                    RingerPresetDialog.choose(this, current) { encoded -> commit(encoded) }
                }
                choice.id == ActionDispatcher.ROTATION_360 -> {
                    ActionDispatcher.pickRotationMode(
                        this,
                        ActionDispatcher.rotationMode(current)
                    ) { mode -> commit(ActionDispatcher.rotationId(mode)) }
                }
                else -> commit(choice.id)
            }
        }
    }

    /** Group row that matches a saved concrete action, for the selected mark. */
    private fun String.shortcutGroup(): String {
        val type = ActionDispatcher.selectedActionType(this)
        return when {
            type in ActionDispatcher.NAV_IDS -> ActionDispatcher.NAV_GROUP
            type in ActionDispatcher.ADVANCED_ACTION_IDS -> ActionDispatcher.ADVANCED_SHORTCUTS
            startsWith("${ActionDispatcher.HIDE_FLOAT_BALL}:") -> ActionDispatcher.HIDE_FLOAT_BALL
            type == ActionDispatcher.ROTATION_360 -> ActionDispatcher.ROTATION_360
            else -> type
        }
    }

    private fun commit(action: String) {
        EdgeSidebarPrefs.setAction(this, action)
        EdgeSidebarHost.sync(this)
        render()
    }

    // ------------------------------------------------------------ helpers

    private fun addSlider(
        parent: LinearLayout,
        title: String,
        valueFormat: String,
        initial: Int,
        minimum: Int,
        maximum: Int,
        onChanged: (Int) -> Unit
    ) {
        val value = label(valueFormat.format(initial), 13, GlassUi.ACCENT, true)
        parent.addView(label(title, 13, GlassUi.TEXT_SECONDARY).apply {
            setPadding(0, dp(8), 0, 0)
        })
        parent.addView(value)
        parent.addView(GlassUi.slider(this).apply {
            max = maximum - minimum
            progress = (initial - minimum).coerceIn(0, max)
            GlassUi.setSliderValueRange(this, minimum.toDouble())
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val next = progress + minimum
                    value.text = valueFormat.format(next)
                    onChanged(next)
                }

                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        })
    }

    private fun label(
        text: String,
        sizeSp: Int,
        color: Int,
        bold: Boolean = false
    ): TextView = TextView(this).apply {
        this.text = text
        textSize = sizeSp.toFloat()
        setTextColor(color)
        gravity = Gravity.START
        includeFontPadding = false
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun dp(value: Int): Int = GlassUi.dp(this, value)
}

/**
 * Small vertical drag bar for the position panel. 0% is the top of the screen
 * and 100% the bottom, so the handle on the edge runs with the thumb.
 */
private class VerticalPositionBar(
    context: Context,
    initialPercent: Int,
    private val onChanged: (Int) -> Unit
) : FrameLayout(context) {
    private val density = resources.displayMetrics.density
    private val track = View(context)
    private val thumb = View(context)
    private val thumbSize = (26 * density).toInt()
    private val ticks = ArrayList<Pair<View, Int>>()
    private var percent = initialPercent.coerceIn(0, 100)

    init {
        isClickable = true
        track.background = GradientDrawable().apply {
            cornerRadius = 4 * density
            setColor(0x33FFFFFF)
        }
        thumb.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(GlassUi.ACCENT)
        }
        addView(track, LayoutParams((4 * density).toInt(), LayoutParams.MATCH_PARENT, Gravity.CENTER))
        // Notches every 10%, so the thumb holds on even steps around the middle.
        for (step in 0..TICK_STEPS) {
            val mark = View(context)
            mark.background = GradientDrawable().apply {
                cornerRadius = 2 * density
                setColor(if (step == TICK_STEPS / 2) GlassUi.ACCENT else 0x88FFFFFF.toInt())
            }
            val width = if (step == TICK_STEPS / 2) (16 * density).toInt() else (9 * density).toInt()
            addView(mark, LayoutParams(width, (2 * density).toInt().coerceAtLeast(2), Gravity.CENTER))
            ticks += mark to step * (100 / TICK_STEPS)
        }
        addView(thumb, LayoutParams(thumbSize, thumbSize, Gravity.CENTER))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        placeThumb()
    }

    private fun placeThumb() {
        val travel = (height - thumbSize).coerceAtLeast(1)
        thumb.translationY = travel * (percent / 100f) - travel / 2f
        ticks.forEach { (mark, value) ->
            mark.translationY = travel * (value / 100f) - travel / 2f
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                setPercent(event.y)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                setPercent(event.y)
                return true
            }
        }
        return true
    }

    private companion object {
        /** Notches on the position bar; 10 steps keep 50% in the middle. */
        const val TICK_STEPS = 10
    }

    private fun setPercent(y: Float) {
        val travel = (height - thumbSize).coerceAtLeast(1)
        val top = (y - thumbSize / 2f).coerceIn(0f, travel.toFloat())
        val raw = (top / travel * 100f).roundToInt().coerceIn(0, 100)
        // Hold on a notch: the steps divide the bar evenly around 50%.
        val step = 100 / TICK_STEPS
        val next = ((raw + step / 2) / step * step).coerceIn(0, 100)
        if (next == percent) return
        percent = next
        placeThumb()
        onChanged(next)
    }
}
