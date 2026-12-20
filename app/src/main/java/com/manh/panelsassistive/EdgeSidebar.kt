package com.manh.panelsassistive

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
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
    private const val KEY_STRIP_LENGTH = "edge_sidebar_strip_length"
    private const val KEY_ACTION = "edge_sidebar_action"
    private const val KEY_COLOR = "edge_sidebar_color"
    private const val KEY_COLOR_OPACITY = "edge_sidebar_color_opacity"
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

    /** Share of the screen height the strip covers, centred vertically. */
    fun stripLengthPercent(context: Context) =
        store(context).getInt(KEY_STRIP_LENGTH, 50).coerceIn(20, 100)

    fun setStripLengthPercent(context: Context, value: Int) {
        store(context).edit().putInt(KEY_STRIP_LENGTH, value.coerceIn(20, 100)).apply()
    }

    /** Action id shared with the gesture settings (see [ActionDispatcher]). */
    fun action(context: Context): String =
        store(context).getString(KEY_ACTION, ActionDispatcher.NONE) ?: ActionDispatcher.NONE

    fun setAction(context: Context, action: String) {
        store(context).edit().putString(KEY_ACTION, action).apply()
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

    /** Snapshot used by the overlay component. */
    fun config(context: Context): EdgeSidebarConfig = EdgeSidebarConfig(
        edge = edge(context),
        stripWidthDp = stripWidthDp(context),
        stripLengthPercent = stripLengthPercent(context),
        color = color(context),
        colorOpacity = colorOpacity(context),
        restEnabled = restEnabled(context),
        restDelaySeconds = restDelaySeconds(context),
        restOpacity = restOpacity(context)
    )
}

/** Snapshot of the edge handle geometry and look. Change it through [EdgeSidebarPrefs]. */
data class EdgeSidebarConfig(
    val edge: Int = EdgeSidebarPrefs.EDGE_RIGHT,
    val stripWidthDp: Int = 16,
    val stripLengthPercent: Int = 50,
    val color: Int = Color.rgb(24, 41, 61),
    val colorOpacity: Int = 80,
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

    private val restRunnable = Runnable { paintHandle(rested = true) }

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
        attachStrip()
        scheduleRest()
    }

    fun detach() {
        removeStrip()
        handler.removeCallbacks(restRunnable)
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

    // ------------------------------------------------------------------ window

    private fun attachStrip() {
        if (stripAttached || covered) return
        val stripWidth = dp(config.stripWidthDp)
        val stripHeight = (screenHeight * config.stripLengthPercent / 100f).toInt()
            .coerceAtLeast(dp(80))
        val handle = FrameLayout(appContext).apply {
            background = null
            contentDescription = "Kéo để chạy hành động thanh bên"
            setOnTouchListener { _, event -> onStripTouch(event) }
        }
        val bar = View(appContext)
        handle.addView(bar, FrameLayout.LayoutParams(dp(4), dp(72), Gravity.CENTER))
        stripHandle = bar
        paintHandle()
        val gap = dp(EdgeSidebarPrefs.STRIP_GAP_DP)
        val params = WindowManager.LayoutParams(
            stripWidth,
            stripHeight,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or if (isLeftEdge) Gravity.START else Gravity.END
            x = gap
            y = 0
        }
        runCatching { windowManager.addView(handle, params) }.onFailure { return }
        stripView = handle
        stripParams = params
        stripAttached = true
    }

    private fun removeStrip() {
        val view = stripView ?: return
        if (stripAttached) runCatching { windowManager.removeView(view) }
        stripView = null
        stripParams = null
        stripAttached = false
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    // ------------------------------------------------------------------- drag

    private fun onStripTouch(event: MotionEvent): Boolean {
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
                        scheduleRest()
                        return false
                    }
                    if (dx <= touchSlop) return true
                    lockedHorizontal = true
                }
                maxInward = max(maxInward, inward)
                if (inward <= 0f) return true
                // Small inward pull so the drag reads as a real gesture.
                stripParams?.let { params ->
                    params.x = dp(EdgeSidebarPrefs.STRIP_GAP_DP) + inward.toInt()
                        .coerceIn(0, dp(6))
                    stripView?.let { runCatching { windowManager.updateViewLayout(it, params) } }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                val fired = lockedHorizontal && maxInward >= dp(TRIGGER_DP)
                resetStripPosition()
                scheduleRest()
                if (fired) runAction()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                resetStripPosition()
                scheduleRest()
                return true
            }
        }
        return false
    }

    private fun resetStripPosition() {
        val params = stripParams ?: return
        params.x = dp(EdgeSidebarPrefs.STRIP_GAP_DP)
        stripView?.let { runCatching { windowManager.updateViewLayout(it, params) } }
    }

    /** Runs the assigned action; it is the same id the gesture settings store. */
    private fun runAction() {
        val action = EdgeSidebarPrefs.action(appContext)
        if (action == ActionDispatcher.NONE || action.isBlank()) return
        runCatching { ActionDispatcher.dispatch(appContext, action) }
    }

    // ------------------------------------------------------------------- look

    private fun paintHandle(rested: Boolean = false) {
        val handle = stripHandle ?: return
        val fill = withAlpha(config.color, config.colorOpacity)
        val stripe = withAlpha(Color.WHITE, 85)
        handle.background = LayerDrawable(arrayOf(
            GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setColor(fill)
                setStroke(dp(1).coerceAtLeast(1), withAlpha(Color.WHITE, 40))
            },
            GradientDrawable().apply {
                cornerRadius = dp(1).toFloat()
                setColor(stripe)
            }
        )).apply {
            setLayerInset(1, dp(1), dp(10), dp(1), dp(10))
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
        const val TRIGGER_DP = 24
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
 * One compact screen for the edge handle: on/off, assigned action, position,
 * size, colour and fade time.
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
                "Dải nằm sát mép, cách mép ${EdgeSidebarPrefs.STRIP_GAP_DP}dp để không kéo trượt.",
                12,
                GlassUi.TEXT_MUTED
            ).apply { setPadding(0, dp(6), 0, 0) })
        })

        root.addView(settingRow("Hành động khi kéo", actionSummary()) { pickAction() })

        val look = GlassUi.glassCard(this).apply {
            addView(GlassUi.cardTitle(this@EdgeSidebarSettingsActivity, "Kích thước và vị trí"))
            addView(LinearLayout(this@EdgeSidebarSettingsActivity).apply {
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
                        background = GlassUi.tabSurface(
                            this@EdgeSidebarSettingsActivity,
                            selected
                        )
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
            })
            addSlider(
                this,
                "Chiều dài dải",
                "%d%%",
                EdgeSidebarPrefs.stripLengthPercent(this@EdgeSidebarSettingsActivity),
                20,
                100
            ) {
                EdgeSidebarPrefs.setStripLengthPercent(this@EdgeSidebarSettingsActivity, it)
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
            addView(colorRow("Màu dải"))
        }
        root.addView(look, cardParams())

        val fade = GlassUi.glassCard(this).apply {
            addView(switchRow(
                "Tự làm mờ",
                EdgeSidebarPrefs.restEnabled(this@EdgeSidebarSettingsActivity)
            ) { enabled ->
                EdgeSidebarPrefs.setRestEnabled(this@EdgeSidebarSettingsActivity, enabled)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                render()
            })
            addSlider(
                this,
                "Làm mờ sau",
                "%d giây",
                EdgeSidebarPrefs.restDelaySeconds(this@EdgeSidebarSettingsActivity),
                2,
                60
            ) {
                EdgeSidebarPrefs.setRestDelaySeconds(this@EdgeSidebarSettingsActivity, it)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
            }
            addSlider(
                this,
                "Độ mờ khi nghỉ",
                "%d%%",
                EdgeSidebarPrefs.restOpacity(this@EdgeSidebarSettingsActivity),
                5,
                100
            ) {
                EdgeSidebarPrefs.setRestOpacity(this@EdgeSidebarSettingsActivity, it)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
            }
        }
        root.addView(fade, cardParams())

        GlassUi.setPageContent(this, ScrollView(this).apply { addView(root) })
    }

    private fun cardParams(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(10) }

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

    private fun swatchDrawable(color: Int, opacity: Int): GradientDrawable {
        val alpha = opacity.coerceIn(0, 100) * 255 / 100
        return GradientDrawable().apply {
            setColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)))
            cornerRadius = dp(9).toFloat()
            setStroke(dp(1), Color.argb(90, 235, 244, 255))
        }
    }

    // ------------------------------------------------------------ action picker

    private fun actionId(): String {
        val action = EdgeSidebarPrefs.action(this)
        return if (action.isBlank()) ActionDispatcher.NONE else action
    }

    private fun actionSummary(): String {
        val action = actionId()
        if (action == ActionDispatcher.NONE) return "Chưa gán · kéo sẽ không làm gì"
        return ActionDispatcher.selectedActionLabel(action)
            ?: ActionDispatcher.navLabel(this, ActionDispatcher.selectedActionType(action))
            ?: ActionDispatcher.advancedLabel(this, action)
            ?: ActionDispatcher.hideBallLabel(this, action)
            ?: ActionDispatcher.rotationLabel(this, action)
            ?: ActionDispatcher.ringerPresetLabel(this, action)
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
                            .putExtra(WidgetPickerActivity.EXTRA_INITIAL_ACTION, actionId())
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
