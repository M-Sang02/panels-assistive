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
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.EditText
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
 * The handle has one job: a drag inward slides the side panel out of the
 * edge, and a drag back into the edge closes it.
 */
object EdgeSidebarPrefs {
    const val EDGE_LEFT = 0
    const val EDGE_RIGHT = 1

    /** The strip stays at most 1dp away from the screen edge. */
    const val STRIP_GAP_DP = 1

    /** Base free space between the open side panel and the screen edge. */
    const val PANEL_GAP_DP = 10

    private const val FILE_NAME = "panels_assistive"
    private const val KEY_ENABLED = "edge_sidebar_enabled"
    private const val KEY_EDGE = "edge_sidebar_edge"
    private const val KEY_STRIP_WIDTH = "edge_sidebar_strip_width"
    private const val KEY_HANDLE_LENGTH = "edge_sidebar_handle_length"
    private const val KEY_HANDLE_THICKNESS = "edge_sidebar_handle_thickness"
    private const val KEY_POSITION = "edge_sidebar_position"
    private const val KEY_PANEL_ID = "edge_sidebar_panel_id"
    private const val KEY_COLOR = "edge_sidebar_color"
    private const val KEY_COLOR_OPACITY = "edge_sidebar_color_opacity"
    private const val KEY_BORDER = "edge_sidebar_border"
    private const val KEY_BORDER_COLOR = "edge_sidebar_border_color"
    private const val KEY_BORDER_OPACITY = "edge_sidebar_border_opacity"
    private const val KEY_LANDSCAPE = "edge_sidebar_landscape"
    private const val KEY_LAND_HEIGHT = "edge_sidebar_landscape_length"
    private const val KEY_LAND_STRIP = "edge_sidebar_landscape_strip"
    private const val KEY_LAND_THICKNESS = "edge_sidebar_landscape_thickness"
    private const val KEY_LAND_POSITION = "edge_sidebar_landscape_position"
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
        store(context).getInt(KEY_STRIP_WIDTH, 15).coerceIn(10, 32)

    fun setStripWidthDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_STRIP_WIDTH, value.coerceIn(10, 32)).apply()
    }

    /** Length of the visible bar in dp; it grows from the centre both ways. */
    fun barLengthDp(context: Context) =
        store(context).getInt(KEY_HANDLE_LENGTH, 55).coerceIn(24, 240)

    fun setBarLengthDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_HANDLE_LENGTH, value.coerceIn(24, 240)).apply()
    }

    /** Thickness of the visible bar in dp; it grows left and right. */
    fun barThicknessDp(context: Context) =
        store(context).getInt(KEY_HANDLE_THICKNESS, 5).coerceIn(2, 16)

    fun setBarThicknessDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_HANDLE_THICKNESS, value.coerceIn(2, 16)).apply()
    }

    /**
     * Gap between the open side panel and the screen edge, in dp. The panel
     * keeps [PANEL_GAP_DP]; from a 9dp thick bar it also leaves 2dp of free
     * space past the bar, so the panel never covers the handle.
     */
    fun panelGapDp(context: Context): Int {
        val rotated = isLandscape(context) && landscapeEnabled(context)
        val thickness = if (rotated) {
            landscapeBarThicknessDp(context)
        } else {
            barThicknessDp(context)
        }
        if (thickness < 9) return PANEL_GAP_DP
        return STRIP_GAP_DP + thickness + 2
    }

    /** Centre of the bar as a share of the screen height. */
    fun positionPercent(context: Context) =
        store(context).getInt(KEY_POSITION, 50).coerceIn(0, 100)

    fun setPositionPercent(context: Context, value: Int) {
        store(context).edit().putInt(KEY_POSITION, value.coerceIn(0, 100)).apply()
    }

    /** Panel the edge drag slides out; empty means the current panel. */
    fun panelId(context: Context): String =
        store(context).getString(KEY_PANEL_ID, "") ?: ""

    fun setPanelId(context: Context, id: String) {
        store(context).edit().putString(KEY_PANEL_ID, id).apply()
    }

    fun color(context: Context) = store(context).getInt(KEY_COLOR, Color.rgb(21, 36, 56))

    fun setColor(context: Context, color: Int) {
        store(context).edit().putInt(KEY_COLOR, color).apply()
    }

    fun colorOpacity(context: Context) =
        store(context).getInt(KEY_COLOR_OPACITY, 80).coerceIn(0, 100)

    fun setColorOpacity(context: Context, value: Int) {
        store(context).edit().putInt(KEY_COLOR_OPACITY, value.coerceIn(0, 100)).apply()
    }

    fun borderEnabled(context: Context) = store(context).getBoolean(KEY_BORDER, true)

    fun setBorderEnabled(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(KEY_BORDER, enabled).apply()
    }

    fun borderColor(context: Context) = store(context).getInt(
        KEY_BORDER_COLOR,
        Color.rgb(124, 190, 255)
    )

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
        store(context).getInt(KEY_LAND_HEIGHT, 50).coerceIn(24, 240)

    fun setLandscapeBarLengthDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_LAND_HEIGHT, value.coerceIn(24, 240)).apply()
    }

    fun landscapeStripWidthDp(context: Context) =
        store(context).getInt(KEY_LAND_STRIP, 15).coerceIn(10, 32)

    fun setLandscapeStripWidthDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_LAND_STRIP, value.coerceIn(10, 32)).apply()
    }

    fun landscapeBarThicknessDp(context: Context) =
        store(context).getInt(KEY_LAND_THICKNESS, 5).coerceIn(2, 16)

    fun setLandscapeBarThicknessDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_LAND_THICKNESS, value.coerceIn(2, 16)).apply()
    }

    /** Centre of the bar as a share of the screen height in landscape. */
    fun landscapePositionPercent(context: Context) =
        store(context).getInt(KEY_LAND_POSITION, 30).coerceIn(0, 100)

    fun setLandscapePositionPercent(context: Context, value: Int) {
        store(context).edit().putInt(KEY_LAND_POSITION, value.coerceIn(0, 100)).apply()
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
                prefs.getInt(KEY_LAND_STRIP, 15).coerceIn(10, 32)
            } else {
                prefs.getInt(KEY_STRIP_WIDTH, 15).coerceIn(10, 32)
            },
            barLengthDp = if (rotated) {
                prefs.getInt(KEY_LAND_HEIGHT, 50).coerceIn(24, 240)
            } else {
                prefs.getInt(KEY_HANDLE_LENGTH, 55).coerceIn(24, 240)
            },
            barThicknessDp = if (rotated) {
                prefs.getInt(KEY_LAND_THICKNESS, 5).coerceIn(2, 16)
            } else {
                prefs.getInt(KEY_HANDLE_THICKNESS, 5).coerceIn(2, 16)
            },
            positionPercent = if (rotated) {
                prefs.getInt(KEY_LAND_POSITION, 30).coerceIn(0, 100)
            } else {
                prefs.getInt(KEY_POSITION, 50).coerceIn(0, 100)
            },
            color = prefs.getInt(KEY_COLOR, Color.rgb(21, 36, 56)),
            colorOpacity = prefs.getInt(KEY_COLOR_OPACITY, 80).coerceIn(0, 100),
            borderEnabled = prefs.getBoolean(KEY_BORDER, true),
            borderColor = prefs.getInt(KEY_BORDER_COLOR, Color.rgb(124, 190, 255)),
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
 * Small edge handle. A drag inward slides the side panel out of the edge, in
 * step with the finger. It sits 1dp from the screen edge and never covers the
 * screen.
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
    private var lastInward = 0f
    private var slidingPanel = false
    /** True while the side panel waits off screen, built on this touch down. */
    private var panelPrepared = false
    /** Finger speed tracker for the strip drag, so a flick opens or closes. */
    private var dragVelocity: android.view.VelocityTracker? = null
    /** True once a long press on the outer edge has switched the panel tools. */
    private var longPressFired = false

    private val longPressRunnable = Runnable {
        longPressFired = true
        val handled = FloatBallService.toggleSidePanelEditMode()
        if (handled) {
            stripView?.performHapticFeedback(
                android.view.HapticFeedbackConstants.LONG_PRESS
            )
        }
    }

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

    /**
     * Raises the handle above an open panel. The panel window is created later,
     * so without this the handle stays behind it and a second edge drag never
     * reaches the strip.
     */
    fun bringToFront() {
        val view = stripView ?: return
        val params = stripParams ?: return
        if (!stripAttached) return
        runCatching {
            windowManager.removeView(view)
            windowManager.addView(view, params)
        }.onFailure {
            // Never leave the handle half removed: rebuild it from the prefs.
            stripView = null
            stripParams = null
            stripAttached = false
            attachStrip()
        }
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

    /** True for a touch on the drawn bar, the outer band of the handle window. */
    private fun isOuterEdge(touchX: Float): Boolean {
        val view = stripView ?: return false
        if (view.width <= 0) return false
        val band = dp(config.barThicknessDp) + dp(4)
        return if (isLeftEdge) touchX <= band else touchX >= view.width - band
    }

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
        handler.removeCallbacks(longPressRunnable)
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
     * The bar itself never moves. A drag away from the edge slides the side
     * panel out of that edge, following the finger; a release past the halfway
     * point keeps it open, otherwise it slides back in. The finger speed at the
     * release is handed to the panel, so a quick flick opens or closes it.
     */
    private fun onStripTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                lockedHorizontal = false
                lastInward = 0f
                slidingPanel = false
                panelPrepared = false
                longPressFired = false
                dragVelocity?.recycle()
                dragVelocity = android.view.VelocityTracker.obtain().also {
                    it.addMovement(event)
                }
                handler.removeCallbacks(restRunnable)
                handler.removeCallbacks(longPressRunnable)
                // Only the outer band of the handle opens the panel tools.
                if (isOuterEdge(event.x)) {
                    handler.postDelayed(
                        longPressRunnable,
                        ViewConfiguration.getLongPressTimeout().toLong()
                    )
                } else {
                    // Build the panel while the finger is down, so the first move
                    // already slides a ready panel instead of waiting for it.
                    panelPrepared = FloatBallService.prepareEdgePanel()
                }
                paintHandle()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                dragVelocity?.addMovement(event)
                if (longPressFired) return true
                val inward = if (isLeftEdge) event.rawX - downRawX else downRawX - event.rawX
                if (!lockedHorizontal) {
                    if (abs(event.rawX - downRawX) > touchSlop ||
                        abs(event.rawY - downRawY) > touchSlop
                    ) {
                        handler.removeCallbacks(longPressRunnable)
                    }
                    val dx = abs(event.rawX - downRawX)
                    val dy = abs(event.rawY - downRawY)
                    // A mostly vertical gesture belongs to the screen below.
                    if (dy > dx && dy > touchSlop) {
                        dragVelocity?.recycle()
                        dragVelocity = null
                        if (panelPrepared) {
                            FloatBallService.cancelEdgePanelDrag()
                            panelPrepared = false
                        }
                        releaseStrip()
                        scheduleRest()
                        return false
                    }
                    if (dx <= touchSlop) return true
                    lockedHorizontal = true
                    slidingPanel = FloatBallService.beginEdgePanelDrag()
                    panelPrepared = false
                    if (slidingPanel) {
                        stripView?.performHapticFeedback(
                            android.view.HapticFeedbackConstants.VIRTUAL_KEY
                        )
                    }
                }
                if (slidingPanel) {
                    lastInward = inward.coerceAtLeast(0f)
                    FloatBallService.dragEdgePanel(lastInward)
                    nudgeStrip(lastInward)
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                val inwardVelocity = inwardVelocity(event)
                if (slidingPanel) {
                    FloatBallService.endEdgePanelDrag(lastInward, inwardVelocity)
                    slidingPanel = false
                } else if (panelPrepared) {
                    // The touch never became a drag: drop the prepared panel.
                    FloatBallService.cancelEdgePanelDrag()
                }
                panelPrepared = false
                longPressFired = false
                releaseStrip()
                scheduleRest()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                dragVelocity?.recycle()
                dragVelocity = null
                if (slidingPanel) {
                    FloatBallService.cancelEdgePanelDrag()
                    slidingPanel = false
                } else if (panelPrepared) {
                    FloatBallService.cancelEdgePanelDrag()
                }
                panelPrepared = false
                longPressFired = false
                releaseStrip()
                scheduleRest()
                return true
            }
        }
        return false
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

    /**
     * Moves the bar a short way inward while the finger pulls the panel out, so
     * the handle follows the gesture and springs back on release.
     */
    private fun nudgeStrip(inwardPx: Float) {
        val view = stripView ?: return
        val limit = dp(NUDGE_MAX_DP).toFloat()
        val shift = (inwardPx * 0.3f).coerceIn(0f, limit)
        // A render translation keeps the bar glued to the finger: moving the
        // window itself cost a full window relayout on every touch move. No
        // animator is started here either, so a move only writes one property.
        view.translationX = if (isLeftEdge) shift else -shift
    }

    /** Finger speed inward, in pixels per second, from the tracked gesture. */
    private fun inwardVelocity(event: MotionEvent): Float {
        val tracker = dragVelocity ?: return 0f
        tracker.addMovement(event)
        tracker.computeCurrentVelocity(1000)
        val speed = if (isLeftEdge) tracker.xVelocity else -tracker.xVelocity
        tracker.recycle()
        dragVelocity = null
        return speed
    }

    /** Eases the bar back to the edge after the drag ended. */
    private fun releaseStrip() {
        val view = stripView ?: return
        if (view.translationX == 0f) return
        view.animate().translationX(0f)
            .setDuration(180L)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .start()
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
        /** Free space kept between the bar and a system bar, in dp. */
        const val EDGE_MARGIN_DP = 6

        /** How far the bar may follow an edge drag, in dp. */
        const val NUDGE_MAX_DP = 18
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

    /** Puts the handle above an open side panel so a second drag can reach it. */
    fun bringToFront(context: Context) {
        sidebar?.bringToFront()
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
            "Kéo dải ở mép màn hình để mở bảng thanh bên. Kéo bảng vào mép để đóng."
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

        root.addView(panelCard(), cardParams())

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

        val landscapeOn = EdgeSidebarPrefs.landscapeEnabled(this)
        val landscape = GlassUi.glassCard(this).apply {
            addView(GlassUi.cardTitle(this@EdgeSidebarSettingsActivity, "Chế độ ngang"))
            addView(switchRow(
                "Bật chế độ ngang",
                landscapeOn
            ) { enabled ->
                EdgeSidebarPrefs.setLandscapeEnabled(this@EdgeSidebarSettingsActivity, enabled)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                render()
            })
            addView(label(
                "Các mục ở trên áp dụng cho màn hình dọc. Khi bật, máy nằm ngang dùng kích thước và vị trí riêng bên dưới. " +
                    "Bảng vẫn dùng chung với màn hình dọc, trừ khi bạn bật “Bố cục riêng cho chế độ ngang” trong cài đặt bảng.",
                12,
                GlassUi.TEXT_MUTED
            ).apply { setPadding(0, dp(6), 0, 0) })
            if (landscapeOn) {
                addView(positionRow(landscape = true))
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
                    "Độ dày nút khi ngang",
                    "%d dp",
                    EdgeSidebarPrefs.landscapeBarThicknessDp(this@EdgeSidebarSettingsActivity),
                    2,
                    16
                ) {
                    EdgeSidebarPrefs.setLandscapeBarThicknessDp(this@EdgeSidebarSettingsActivity, it)
                    EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                }
                addSlider(
                    this,
                    "Độ dày vùng bắt chạm khi ngang",
                    "%d dp",
                    EdgeSidebarPrefs.landscapeStripWidthDp(this@EdgeSidebarSettingsActivity),
                    10,
                    32
                ) {
                    EdgeSidebarPrefs.setLandscapeStripWidthDp(this@EdgeSidebarSettingsActivity, it)
                    EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                }
                addView(GlassUi.actionButton(
                    this@EdgeSidebarSettingsActivity,
                    "Mở cài đặt bảng khi ngang"
                ) { openPanelSettings(landscape = true) }, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) })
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
    private fun positionRow(landscape: Boolean = false): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(8), 0, 0)
        isClickable = true
        isFocusable = true
        contentDescription = "Di chuyển vị trí cố định của thanh bên"
        val percent = if (landscape) {
            EdgeSidebarPrefs.landscapePositionPercent(this@EdgeSidebarSettingsActivity)
        } else {
            EdgeSidebarPrefs.positionPercent(this@EdgeSidebarSettingsActivity)
        }
        addView(LinearLayout(this@EdgeSidebarSettingsActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(label("Di chuyển vị trí", 14, GlassUi.TEXT_PRIMARY, true))
            addView(label(
                "Đang ở $percent% chiều cao",
                12,
                GlassUi.TEXT_MUTED
            ).apply { setPadding(0, dp(3), 0, 0) })
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(
            LucideGlyphView(this@EdgeSidebarSettingsActivity, "chevron-right", GlassUi.TEXT_MUTED),
            LinearLayout.LayoutParams(dp(18), dp(18))
        )
        setOnClickListener { showPositionPanel(landscape) }
    }

    private fun showPositionPanel(landscape: Boolean = false) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        var percent = if (landscape) {
            EdgeSidebarPrefs.landscapePositionPercent(this)
        } else {
            EdgeSidebarPrefs.positionPercent(this)
        }
        // Opaque, darker card so the percent box and the slider stay readable.
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                setColor(Color.rgb(15, 23, 35))
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.argb(150, 124, 190, 255))
            }
        }
        card.addView(label(
            if (landscape) "Vị trí thanh bên khi ngang" else "Vị trí thanh bên",
            16,
            GlassUi.TEXT_PRIMARY,
            true
        ))
        card.addView(label(
            "Kéo thanh trượt hoặc gõ số phần trăm. Nút ở mép chạy theo.",
            12,
            GlassUi.TEXT_MUTED
        ).apply { setPadding(0, dp(4), 0, dp(14)) })

        var syncingInput = false
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(percent.toString())
            setSelection(text.length)
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(GlassUi.ACCENT)
            setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.rgb(28, 41, 58))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.argb(140, 124, 190, 255))
            }
            setPadding(dp(8), dp(8), dp(8), dp(8))
            filters = arrayOf<InputFilter>(InputFilter.LengthFilter(3))
            isSingleLine = true
        }
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(label("Vị trí hiện tại", 13, GlassUi.TEXT_SECONDARY))
            addView(LinearLayout(this@EdgeSidebarSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, 0)
                addView(input, LinearLayout.LayoutParams(
                    dp(76),
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ))
                addView(label("%", 20, GlassUi.TEXT_SECONDARY, true).apply {
                    setPadding(dp(8), 0, 0, 0)
                })
            })
            addView(label("Phần trăm chiều cao màn hình", 12, GlassUi.TEXT_MUTED).apply {
                setPadding(0, dp(8), 0, 0)
            })
            addView(label(
                if (landscape) "Vị trí riêng cho màn ngang" else "Vị trí dùng cho màn dọc",
                11,
                GlassUi.TEXT_MUTED
            ).apply { setPadding(0, dp(6), 0, 0) })
        }
        val barHeight = (resources.displayMetrics.heightPixels * 0.3f).toInt()
            .coerceIn(dp(180), dp(260))
        lateinit var bar: VerticalPositionBar
        val applyPercent = { next: Int, fromInput: Boolean ->
            percent = next.coerceIn(0, 100)
            if (fromInput) {
                bar.setPercentOutside(percent)
            } else if (!syncingInput) {
                syncingInput = true
                input.setText(percent.toString())
                input.setSelection(input.text.length)
                syncingInput = false
            }
            if (landscape) {
                EdgeSidebarPrefs.setLandscapePositionPercent(
                    this@EdgeSidebarSettingsActivity,
                    percent
                )
            } else {
                EdgeSidebarPrefs.setPositionPercent(this@EdgeSidebarSettingsActivity, percent)
            }
            EdgeSidebarHost.previewPosition(this@EdgeSidebarSettingsActivity, percent)
        }
        bar = VerticalPositionBar(this, percent) { next -> applyPercent(next, false) }
        card.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(left, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginEnd = dp(16) })
            addView(bar, LinearLayout.LayoutParams(dp(54), barHeight).apply {
                gravity = Gravity.CENTER_VERTICAL
            })
        })
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (syncingInput) return
                val typed = s?.toString()?.toIntOrNull() ?: return
                applyPercent(typed, true)
            }
        })
        val confirm = FrameLayout(this).apply {
            contentDescription = "Xác nhận vị trí"
            isClickable = true
            isFocusable = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(GlassUi.ACCENT)
            }
            addView(
                LucideGlyphView(this@EdgeSidebarSettingsActivity, "check", Color.WHITE),
                FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
            )
            setOnClickListener { dialog.dismiss() }
        }
        card.addView(confirm, LinearLayout.LayoutParams(dp(46), dp(46)).apply {
            gravity = Gravity.END
            topMargin = dp(14)
        })
        dialog.setContentView(card)
        dialog.window?.let { win ->
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val width = minOf(dp(330), resources.displayMetrics.widthPixels - dp(40))
            win.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
            win.setGravity(Gravity.CENTER)
        }
        dialog.setOnDismissListener { render() }
        dialog.show()
    }

    /** Picks the panel the edge drag slides out. */
    private fun panelCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(GlassUi.cardTitle(this@EdgeSidebarSettingsActivity, "Bảng thanh bên"))
        addView(label(
            "Kéo dải ở mép để bảng trượt ra, kéo bảng vào mép để đóng. Bảng thanh bên có cài đặt riêng, mặc định bám vào một bên màn hình.",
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
        addView(label(
            "Bảng bám theo mép của dải thanh bên ở trên.",
            12,
            GlassUi.TEXT_MUTED
        ).apply { setPadding(0, dp(8), 0, 0) })
        addView(GlassUi.actionButton(
            this@EdgeSidebarSettingsActivity,
            "Mở cài đặt bảng"
        ) { openPanelSettings() }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) })
    }

    private fun panelSummary(): String {
        // The bar size setting does not switch the panel set; only the panel
        // settings' separate landscape layout does.
        val landscape = AppPrefs.panelUsesLandscape(this)
        val pages = AppPrefs.panelPages(this, landscape, true)
        val chosen = EdgeSidebarPrefs.panelId(this)
        val page = pages.firstOrNull { it.id == chosen } ?: pages.firstOrNull()
        return page?.let { "${it.name} · ${it.areaColumns}×${it.areaRows}" } ?: "Chưa có bảng"
    }

    private fun showPanelPicker() {
        val landscape = AppPrefs.panelUsesLandscape(this)
        val pages = AppPrefs.panelPages(this, landscape, true)
        val chosen = EdgeSidebarPrefs.panelId(this)
        val current = chosen.ifBlank { AppPrefs.currentPanelId(this, landscape, true) }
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
            AppPrefs.setCurrentPanel(this, landscape, picked.id, true)
            render()
        }
    }

    private fun openPanelSettings(
        landscape: Boolean = AppPrefs.panelUsesLandscape(this)
    ) {
        val chosen = EdgeSidebarPrefs.panelId(this)
        if (chosen.isNotBlank()) {
            AppPrefs.setCurrentPanel(this, AppPrefs.panelUsesLandscape(this), chosen, true)
            if (landscape) {
                val pages = AppPrefs.panelPages(this, true, true)
                val page = pages.firstOrNull { it.id == chosen } ?: pages.firstOrNull()
                page?.let { AppPrefs.setCurrentPanel(this, true, it.id, true) }
            }
        }
        startActivity(
            Intent(this, WidgetPanelSettingsActivity::class.java)
                .putExtra(WidgetPanelSettingsActivity.EXTRA_LANDSCAPE_LAYOUT, landscape)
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
    private var percent = initialPercent.coerceIn(0, 100)

    init {
        isClickable = true
        // Bright track: it sits on the solid dark dialog background.
        track.background = GradientDrawable().apply {
            cornerRadius = 5 * density
            setColor(0xE6FFFFFF.toInt())
        }
        thumb.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(GlassUi.ACCENT)
            setStroke((2 * density).toInt(), Color.WHITE)
        }
        addView(track, LayoutParams((6 * density).toInt(), LayoutParams.MATCH_PARENT, Gravity.CENTER))
        addView(thumb, LayoutParams(thumbSize, thumbSize, Gravity.CENTER))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        placeThumb()
    }

    private fun placeThumb() {
        val travel = (height - thumbSize).coerceAtLeast(1)
        thumb.translationY = travel * (percent / 100f) - travel / 2f
    }

    /** Moves the thumb from the percent box; no notch holds the value. */
    fun setPercentOutside(value: Int) {
        val next = value.coerceIn(0, 100)
        if (next == percent) return
        percent = next
        placeThumb()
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

    private fun setPercent(y: Float) {
        val travel = (height - thumbSize).coerceAtLeast(1)
        val top = (y - thumbSize / 2f).coerceIn(0f, travel.toFloat())
        val next = (top / travel * 100f).roundToInt().coerceIn(0, 100)
        if (next == percent) return
        percent = next
        placeThumb()
        onChanged(next)
    }
}
