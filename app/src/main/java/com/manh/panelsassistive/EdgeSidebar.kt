package com.manh.panelsassistive

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Snapshot of the edge sidebar geometry and look. Change it through
 * [EdgeSidebarPrefs], or pass your own instance to [EdgeSidebar] to reuse the
 * component with another width, edge or palette.
 */
data class EdgeSidebarConfig(
    val edge: Int = EdgeSidebarPrefs.EDGE_RIGHT,
    val stripWidthDp: Int = 24,
    val stripGapDp: Int = 3,
    val stripLengthPercent: Int = 55,
    val panelWidthPercent: Int = 78,
    val panelColor: Int = Color.rgb(24, 41, 61),
    val panelOpacity: Int = 78,
    val panelRadiusDp: Int = 26,
    val blurEnabled: Boolean = false,
    val blurRadius: Int = 20,
    val showLabels: Boolean = true,
    val showShortcuts: Boolean = true,
    val scalePercent: Int = 100,
    val restEnabled: Boolean = false,
    val restDelaySeconds: Int = 8,
    val restOpacity: Int = 45,
    val restStripeOpacity: Int = 100,
    val restBorderOpacity: Int = 100,
    val restBackgroundOpacity: Int = 100
)

/** One tile of a page: a launchable app or an in-panel shortcut. */
data class EdgeSidebarItem(
    val component: String,
    val label: String,
    val icon: Drawable?,
    /** Set for a shortcut page entry; the panel handles it without a package. */
    val action: String? = null
)

/**
 * Drag state only: no views, no WindowManager. Keeping it separate means the
 * gesture can be unit-checked and the UI just reads [progress].
 */
class EdgeSidebarState {
    /** 0 = closed, 1 = fully open. Never animated by the caller. */
    var progress: Float = 0f
        internal set
    var page: Int = 0
        internal set
    var editing: Boolean = false
        internal set
    val isOpen: Boolean get() = progress > 0.99f
}

/**
 * Reusable edge drawer. One file, no dependency except the Android SDK and a
 * few glass helpers of this app.
 *
 * Usage from a service that already holds the overlay permission:
 * ```
 * val sidebar = EdgeSidebar(context)
 * sidebar.attach()      // show the strip
 * sidebar.open()        // slide the panel in
 * sidebar.close()
 * sidebar.detach()      // remove every window
 * ```
 * Wide / edge of the panel: change `EdgeSidebarPrefs` (prefs-driven) or build
 * your own `EdgeSidebarConfig` and read it in `attach()`.
 *
 * Built on three lightweight overlay windows:
 *
 * 1. a thin touch strip at the screen edge (never bigger than 40dp),
 * 2. the panel itself, moved with `WindowManager.LayoutParams.x`,
 * 3. a small edit toolbar on the opposite edge, shown only in edit mode.
 *
 * There is no screenshot, no per-frame bitmap work and no Compose runtime, so
 * drag cost is one window-layout update per touch move. The vertical scroll of
 * the panel is never locked; only a clearly horizontal drag on the strip is
 * consumed, which is how it avoids fighting the scroll below it.
 */
class EdgeSidebar(context: Context) {
    private val appContext: Context = context.applicationContext
    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(appContext).scaledTouchSlop

    val state = EdgeSidebarState()

    private var config: EdgeSidebarConfig = EdgeSidebarPrefs.config(appContext)

    private var stripView: View? = null
    private var stripHandle: View? = null
    private var stripParams: WindowManager.LayoutParams? = null
    private var stripAttached = false

    private var panelView: FrameLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var panelAttached = false

    private var grid: GridLayout? = null
    private var pageDots: TextView? = null
    private var toolbarView: LinearLayout? = null
    private var toolbarParams: WindowManager.LayoutParams? = null
    private var toolbarAttached = false

    private var pages: MutableList<MutableList<EdgeSidebarItem>> = mutableListOf()
    private var selected: EdgeSidebarItem? = null
    private var animator: ValueAnimator? = null
    private var rested = false

    private var downRawX = 0f
    private var downRawY = 0f
    private var downTime = 0L
    private var lockedHorizontal = false
    private var openedAtDown = false
    private var maxInward = 0f

    private val restRunnable = Runnable {
        rested = true
        paintHandle()
    }

    private val screenWidth: Int
        get() = appContext.resources.displayMetrics.widthPixels
    private val screenHeight: Int
        get() = appContext.resources.displayMetrics.heightPixels
    private val panelWidthPx: Int
        get() = (screenWidth * config.panelWidthPercent / 100f).roundToInt()
    private val isLeftEdge: Boolean
        get() = config.edge == EdgeSidebarPrefs.EDGE_LEFT

    private fun dp(value: Int): Int = (value * appContext.resources.displayMetrics.density).toInt()

    // ---------------------------------------------------------------- lifecycle

    /** Reads the prefs, loads the pages, then shows the strip. Safe to call twice. */
    fun attach() {
        config = EdgeSidebarPrefs.config(appContext)
        if (!Settings.canDrawOverlays(appContext)) return
        loadPages()
        attachPanel()
        attachStrip()
        applyProgress(0f, animate = false)
        scheduleRest()
    }

    fun detach() {
        stopAnimation()
        removeToolbar()
        removeStrip()
        removePanel()
        handler.removeCallbacks(restRunnable)
    }

    /** Re-reads prefs and rebuilds the strip; keeps the panel state, no animation. */
    fun refresh() {
        val previous = state.progress
        detach()
        attach()
        if (previous > 0f) applyProgress(previous)
    }

    fun open() {
        if (!stripAttached) attach()
        animateTo(1f)
    }

    fun close() = animateTo(0f)

    // ------------------------------------------------------------------ windows

    private fun attachStrip() {
        if (stripAttached) return
        val stripWidth = dp(config.stripWidthDp)
        val stripHeight = (screenHeight * config.stripLengthPercent / 100f).roundToInt()
            .coerceAtLeast(dp(80))
        val gap = dp(config.stripGapDp)
        val handle = FrameLayout(appContext).apply {
            background = null
            contentDescription = "Kéo để mở thanh bên"
            setOnTouchListener { _, event ->
                onStripTouch(event)
            }
        }
        val bar = View(appContext)
        handle.addView(bar, FrameLayout.LayoutParams(dp(6), dp(96), Gravity.CENTER))
        stripHandle = bar
        paintHandle()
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
            x = if (isLeftEdge) gap else -gap
            y = 0
        }
        runCatching { windowManager.addView(handle, params) }
            .onFailure { return }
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

    private fun attachPanel() {
        if (panelAttached) return
        val root = FrameLayout(appContext).apply {
            background = panelBackground()
            setPadding(dp(12), dp(14), dp(12), dp(12))
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) close()
                false
            }
        }
        val column = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(column, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        // Header: title, page dots and the edit toggle.
        val header = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(2), dp(8))
        }
        header.addView(TextView(appContext).apply {
            text = "Thanh bên"
            textSize = 15f
            setTextColor(GlassUi.TEXT_PRIMARY)
            includeFontPadding = false
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        pageDots = TextView(appContext).apply {
            textSize = 11f
            setTextColor(GlassUi.TEXT_MUTED)
            includeFontPadding = false
        }
        header.addView(pageDots)
        header.addView(roundIcon("move", GlassUi.TEXT_SECONDARY) {
            setEditing(!state.editing)
        }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginStart = dp(8) })
        header.addView(roundIcon("x", GlassUi.TEXT_SECONDARY) { close() },
            LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginStart = dp(6) })
        column.addView(header)

        val scroller = ScrollView(appContext).apply {
            isFillViewport = true
            clipToPadding = false
        }
        grid = GridLayout(appContext).apply {
            columnCount = COLUMNS
            setPadding(dp(2), dp(2), dp(2), dp(24))
        }
        scroller.addView(grid, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ))
        column.addView(scroller, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))

        val params = WindowManager.LayoutParams(
            panelWidthPx,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (isLeftEdge) -panelWidthPx else screenWidth
            y = 0
            dimAmount = 0f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && config.blurEnabled) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                setBlurBehindRadius(dp(config.blurRadius))
            }
        }
        runCatching { windowManager.addView(root, params) }
            .onFailure { return }
        panelView = root
        panelParams = params
        panelAttached = true
        renderPage()
    }

    private fun removePanel() {
        val view = panelView ?: return
        if (panelAttached) runCatching { windowManager.removeView(view) }
        panelView = null
        panelParams = null
        panelAttached = false
        grid = null
        pageDots = null
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    // ------------------------------------------------------------------- drag

    private fun inwardFrom(rawX: Float): Float =
        if (isLeftEdge) rawX - downRawX else downRawX - rawX

    private fun onStripTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stopAnimation()
                downRawX = event.rawX
                downRawY = event.rawY
                downTime = System.currentTimeMillis()
                lockedHorizontal = false
                openedAtDown = state.isOpen
                maxInward = 0f
                rested = false
                handler.removeCallbacks(restRunnable)
                paintHandle()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val inward = inwardFrom(event.rawX)
                if (!lockedHorizontal) {
                    val dx = abs(event.rawX - downRawX)
                    val dy = abs(event.rawY - downRawY)
                    // A mostly vertical gesture belongs to the screen below:
                    // give it back instead of swallowing the scroll.
                    if (dy > dx && dy > touchSlop) {
                        openedAtDown = false
                        scheduleRest()
                        return false
                    }
                    if (dx <= touchSlop) return true
                    lockedHorizontal = true
                }
                maxInward = max(maxInward, inward)
                if (openedAtDown) return true
                applyProgress((inward / panelWidthPx).coerceIn(0f, 1f))
                return true
            }

            MotionEvent.ACTION_UP -> {
                val elapsed = (System.currentTimeMillis() - downTime).coerceAtLeast(1L)
                scheduleRest()
                if (!lockedHorizontal) {
                    // Plain tap on the handle toggles the panel.
                    if (openedAtDown) close() else open()
                    return true
                }
                val fast = elapsed < 260L && maxInward > panelWidthPx * 0.12f
                if (openedAtDown) {
                    if (maxInward > panelWidthPx * 0.16f) {
                        when {
                            state.editing -> setEditing(false)
                            pages.size > 1 -> nextPage()
                            else -> setEditing(true)
                        }
                    }
                    return true
                }
                val shouldOpen = state.progress >= 0.5f || (fast && maxInward > 0f)
                animateTo(if (shouldOpen) 1f else 0f)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                scheduleRest()
                if (!openedAtDown) animateTo(if (state.progress >= 0.5f) 1f else 0f)
                return true
            }
        }
        return false
    }

    private fun applyProgress(value: Float, animate: Boolean = false) {
        state.progress = value.coerceIn(0f, 1f)
        val params = panelParams ?: return
        val view = panelView ?: return
        params.x = if (isLeftEdge) {
            (-panelWidthPx + (panelWidthPx * state.progress)).roundToInt()
        } else {
            (screenWidth - (panelWidthPx * state.progress)).roundToInt()
        }
        params.dimAmount = state.progress * DIM_MAX
        val touchable = state.progress > 0.01f
        params.flags = if (touchable) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { params.setBlurBehindRadius(if (touchable) dp(config.blurRadius) else 0) }
        }
        runCatching { windowManager.updateViewLayout(view, params) }
        if (state.progress <= 0f) removeToolbar()
    }

    private fun animateTo(target: Float) {
        stopAnimation()
        val start = state.progress
        if (abs(target - start) < 0.001f) {
            applyProgress(target)
            return
        }
        val animator = ValueAnimator.ofFloat(start, target).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { applyProgress(it.animatedValue as Float) }
            start()
        }
        this.animator = animator
    }

    private fun stopAnimation() {
        animator?.cancel()
        animator = null
    }

    // ------------------------------------------------------------------ pages

    private fun loadPages() {
        val apps = launchableApps()
        val custom = EdgeSidebarPrefs.pages(appContext)
        val built: MutableList<MutableList<EdgeSidebarItem>> = mutableListOf()
        if (custom == null) {
            apps.chunked(PAGE_SIZE).forEach { chunk -> built.add(chunk.toMutableList()) }
        } else {
            val byComponent = apps.associateBy { it.component }
            custom.forEach { page ->
                val resolved = page.mapNotNull { byComponent[it] }.toMutableList()
                if (resolved.isNotEmpty()) built.add(resolved)
            }
        }
        if (built.isEmpty()) built.add(mutableListOf())
        pages = built
        if (state.page >= pages.size) state.page = 0
    }

    private fun launchableApps(): List<EdgeSidebarItem> {
        val pm = appContext.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return runCatching {
            pm.queryIntentActivities(intent, 0).mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val cls = info.activityInfo.name ?: return@mapNotNull null
                EdgeSidebarItem(
                    component = "$pkg/$cls",
                    label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg),
                    icon = runCatching { info.loadIcon(pm) }.getOrNull()
                )
            }.sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    private fun renderPage() {
        val grid = grid ?: return
        grid.removeAllViews()
        val page = pages.getOrNull(state.page).orEmpty()
        val cellWidth = (panelWidthPx - dp(24)) / COLUMNS
        page.forEach { item ->
            grid.addView(tile(item, cellWidth), GridLayout.LayoutParams().apply {
                width = cellWidth
                height = dp(if (config.showLabels) 84 else 70)
            })
        }
        if (config.showShortcuts) {
            val shortcut = EdgeSidebarItem(
                component = "shortcut:settings",
                label = "Cài đặt",
                icon = null,
                action = "settings"
            )
            grid.addView(tile(shortcut, cellWidth), GridLayout.LayoutParams().apply {
                width = cellWidth
                height = dp(if (config.showLabels) 84 else 70)
            })
        }
        val dots = pageDots ?: return
        dots.text = if (pages.size > 1) "${state.page + 1}/${pages.size}" else ""
    }

    private fun tile(item: EdgeSidebarItem, cellWidth: Int): View {
        val cell = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), dp(6), dp(2), dp(6))
            isClickable = true
            isFocusable = true
            contentDescription = item.label
            background = if (selected?.component == item.component) {
                GlassUi.fieldBackground(appContext, 14)
            } else {
                null
            }
            setOnClickListener {
                if (state.editing) {
                    selected = item
                    renderPage()
                } else {
                    launch(item)
                }
            }
        }
        val iconSize = (dp(44) * config.scalePercent / 100f).roundToInt()
        val iconHolder = FrameLayout(appContext)
        if (item.icon != null) {
            iconHolder.addView(ImageView(appContext).apply {
                setImageDrawable(item.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER))
        } else {
            iconHolder.addView(LucideGlyphView(appContext, "settings", GlassUi.ACCENT),
                FrameLayout.LayoutParams(iconSize / 2, iconSize / 2, Gravity.CENTER))
        }
        cell.addView(iconHolder, LinearLayout.LayoutParams(cellWidth, iconSize + dp(6)))
        if (config.showLabels) {
            cell.addView(TextView(appContext).apply {
                text = item.label
                textSize = 10f
                setTextColor(GlassUi.TEXT_SECONDARY)
                includeFontPadding = false
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(1), dp(3), dp(1), 0)
            }, LinearLayout.LayoutParams(cellWidth, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        return cell
    }

    private fun launch(item: EdgeSidebarItem) {
        if (item.action == "settings") {
            runCatching {
                appContext.startActivity(
                    Intent(appContext, EdgeSidebarSettingsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            close()
            return
        }
        val parts = item.component.split("/")
        if (parts.size == 2) {
            runCatching {
                appContext.startActivity(
                    Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER)
                        .setClassName(parts[0], parts[1])
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                )
            }
        }
        close()
    }

    private fun nextPage() {
        if (pages.isEmpty()) return
        state.page = (state.page + 1) % pages.size
        selected = null
        renderPage()
    }

    // ------------------------------------------------------------- edit mode

    private fun setEditing(enabled: Boolean) {
        state.editing = enabled
        selected = null
        renderPage()
        if (enabled) attachToolbar() else removeToolbar()
    }

    private fun attachToolbar() {
        if (toolbarAttached) return
        val bar = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            background = GlassUi.glassSurface(appContext, 22)
            setPadding(dp(5), dp(6), dp(5), dp(6))
            addView(roundIcon("plus", GlassUi.TEXT_SECONDARY) { addItem() },
                LinearLayout.LayoutParams(dp(40), dp(40)))
            addView(roundIcon("trash-2", GlassUi.TEXT_SECONDARY) { removeItem() },
                LinearLayout.LayoutParams(dp(40), dp(40)).apply { topMargin = dp(4) })
            addView(roundIcon("arrow-up", GlassUi.TEXT_SECONDARY) { moveItem(-1) },
                LinearLayout.LayoutParams(dp(40), dp(40)).apply { topMargin = dp(4) })
            addView(roundIcon("arrow-down", GlassUi.TEXT_SECONDARY) { moveItem(1) },
                LinearLayout.LayoutParams(dp(40), dp(40)).apply { topMargin = dp(4) })
            addView(roundIcon("check", GlassUi.ACCENT) { setEditing(false) },
                LinearLayout.LayoutParams(dp(40), dp(40)).apply { topMargin = dp(6) })
        }
        val params = WindowManager.LayoutParams(
            dp(50),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            // The tools sit opposite the handle so the drag strip stays usable.
            gravity = Gravity.CENTER_VERTICAL or if (isLeftEdge) Gravity.END else Gravity.START
            x = dp(6)
            y = 0
        }
        runCatching { windowManager.addView(bar, params) }.onFailure { return }
        toolbarView = bar
        toolbarParams = params
        toolbarAttached = true
    }

    private fun removeToolbar() {
        val view = toolbarView ?: return
        if (toolbarAttached) runCatching { windowManager.removeView(view) }
        toolbarView = null
        toolbarParams = null
        toolbarAttached = false
    }

    private fun addItem() {
        val page = pages.getOrNull(state.page) ?: return
        val used = page.map { it.component }.toSet()
        val candidate = launchableApps().firstOrNull { it.component !in used } ?: return
        page.add(candidate)
        selected = candidate
        persistPages()
        renderPage()
    }

    private fun removeItem() {
        val item = selected ?: return
        val page = pages.getOrNull(state.page) ?: return
        page.removeAll { it.component == item.component }
        selected = null
        persistPages()
        renderPage()
    }

    private fun moveItem(direction: Int) {
        val item = selected ?: return
        val page = pages.getOrNull(state.page) ?: return
        val index = page.indexOfFirst { it.component == item.component }
        val target = index + direction
        if (index < 0 || target !in page.indices) return
        val moved = page.removeAt(index)
        page.add(target, moved)
        persistPages()
        renderPage()
    }

    private fun persistPages() {
        val apps = launchableApps().map { it.component }.toSet()
        EdgeSidebarPrefs.setPages(
            appContext,
            pages.map { page -> page.map { it.component }.filter { it in apps } }
                .filter { it.isNotEmpty() }
        )
    }

    // ------------------------------------------------------------------ look

    private fun panelBackground(): GradientDrawable {
        val radius = dp(config.panelRadiusDp).toFloat()
        return GradientDrawable().apply {
            setColor(withAlpha(config.panelColor, config.panelOpacity))
            // Only the screen-facing corners are rounded, so the panel reads as
            // a sheet sliding out of the edge.
            cornerRadii = if (isLeftEdge) {
                floatArrayOf(0f, 0f, radius, radius, radius, radius, 0f, 0f)
            } else {
                floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, radius, radius)
            }
        }
    }

    /**
     * The strip is a quiet bar: its fill, rim and stripe each keep their own
     * opacity, and rest mode fades the whole handle on top of that.
     */
    private fun paintHandle() {
        val handle = stripHandle ?: return
        val fill = withAlpha(AppPrefs.idleBarBackgroundColor(appContext), config.restBackgroundOpacity)
        val rim = withAlpha(AppPrefs.idleBarBorderColor(appContext), config.restBorderOpacity)
        val stripe = withAlpha(AppPrefs.idleBarStripeColor(appContext), config.restStripeOpacity)
        handle.background = android.graphics.drawable.LayerDrawable(arrayOf(
            GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setColor(fill)
                setStroke(dp(1).coerceAtLeast(1), rim)
            },
            GradientDrawable().apply {
                cornerRadius = dp(1).toFloat()
                setColor(stripe)
            }
        )).apply {
            // Inset the stripe so the rim stays visible around it.
            setLayerInset(1, dp(1), dp(10), dp(1), dp(10))
        }
        handle.alpha = when {
            config.restEnabled && rested -> config.restOpacity / 100f
            else -> 1f
        }
    }

    private fun scheduleRest() {
        handler.removeCallbacks(restRunnable)
        if (!config.restEnabled) {
            if (rested) {
                rested = false
                paintHandle()
            }
            return
        }
        handler.postDelayed(restRunnable, config.restDelaySeconds * 1000L)
    }

    private fun roundIcon(glyph: String, color: Int, onClick: () -> Unit): FrameLayout =
        FrameLayout(appContext).apply {
            background = GlassUi.glassSurface(appContext, 17)
            isClickable = true
            isFocusable = true
            addView(
                LucideGlyphView(appContext, glyph, color),
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
            )
            setOnClickListener { onClick() }
        }

    private fun withAlpha(color: Int, percent: Int): Int {
        val alpha = (percent.coerceIn(0, 100) * 255 / 100)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    private companion object {
        const val COLUMNS = 4
        const val PAGE_SIZE = 16
        const val DIM_MAX = 0.42f
    }
}

/**
 * Keeps one sidebar attached to the app so settings and the float-ball service
 * never create two copies.
 */
object EdgeSidebarHost {
    private var sidebar: EdgeSidebar? = null
    private val handler = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null

    /**
     * Debounced so a slider drag in settings repaints the strip once, not on
     * every progress tick.
     */
    fun sync(context: Context) {
        val app = context.applicationContext
        val wanted = EdgeSidebarPrefs.enabled(app) && AppPrefs.hasOverlayPermission(app)
        pending?.let { handler.removeCallbacks(it) }
        pending = null
        if (!wanted) {
            sidebar?.detach()
            sidebar = null
            return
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
        handler.postDelayed(action, 140L)
    }

    fun release() {
        pending?.let { handler.removeCallbacks(it) }
        pending = null
        sidebar?.detach()
        sidebar = null
    }
}
