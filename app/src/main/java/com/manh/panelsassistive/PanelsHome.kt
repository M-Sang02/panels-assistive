package com.manh.panelsassistive

import android.app.Activity
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Minimal temporary home screen for exposing app and board shortcuts. */
class PanelsHomeActivity : Activity() {
    private lateinit var root: FrameLayout
    private var clockView: TextView? = null
    private var dateView: TextView? = null
    private var menuOverlay: FrameLayout? = null
    private var quickOverlay: FrameLayout? = null
    private var appGrid: GridLayout? = null
    private var appScroller: ScrollView? = null
    private var appSearch: EditText? = null
    private var searchContainer: View? = null
    private var cachedApps: List<HomeApp> = emptyList()
    private var searchExpanded = false
    private var defaultHomeChooserOpened = false
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L

    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClock()
            clockHandler.postDelayed(this, 30_000L)
        }
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        buildHome()
        registerPackageReceiver()
        loadApps()
    }

    override fun onResume() {
        super.onResume()
        if (defaultHomeChooserOpened) {
            defaultHomeChooserOpened = false
            if (!isDefaultHome()) {
                finish()
                return
            }
        }
        updateClock()
        clockHandler.removeCallbacks(clockRunnable)
        clockHandler.post(clockRunnable)
        loadApps()
    }

    override fun onPause() {
        super.onPause()
        clockHandler.removeCallbacks(clockRunnable)
        if (searchExpanded) collapseSearch()
        hideMenu()
        hideQuickActions()
    }

    override fun onDestroy() {
        super.onDestroy()
        clockHandler.removeCallbacks(clockRunnable)
        runCatching { unregisterReceiver(packageReceiver) }
    }

    override fun onBackPressed() {
        when {
            searchExpanded -> collapseSearch()
            menuOverlay != null -> hideMenu()
            quickOverlay != null -> hideQuickActions()
            !isDefaultHome() -> super.onBackPressed()
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                downTime = event.eventTime
            }
            MotionEvent.ACTION_UP -> {
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                if (!searchExpanded && menuOverlay == null &&
                    quickOverlay == null && downY < dp(180) &&
                    event.eventTime - downTime > 30 &&
                    dy > dp(70) && kotlin.math.abs(dx) < dp(64)
                ) {
                    showQuickActions()
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun buildHome() {
        root = FrameLayout(this)
        val wallpaper = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageDrawable(runCatching { WallpaperManager.getInstance(this@PanelsHomeActivity).drawable }
                .getOrNull())
        }
        root.addView(wallpaper, match())
        root.addView(View(this).apply {
            setBackgroundColor(0x66040A12)
        }, match())

        val clock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(12), dp(12), dp(10))
        }
        clockView = TextView(this).apply {
            text = "--:--"
            textSize = 42f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            includeFontPadding = false
            setShadowLayer(8f, 0f, 2f, 0xB3000000.toInt())
        }
        dateView = TextView(this).apply {
            textSize = 13f
            setTextColor(0xDDEEF4FA.toInt())
            includeFontPadding = false
            setPadding(1, dp(4), 0, 0)
        }
        clock.addView(clockView)
        clock.addView(dateView)
        root.addView(
            clock,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            ).apply { topMargin = statusBarHeight() }
        )

        val actionBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
        }
        val searchField = EditText(this).apply {
            hint = "Tìm ứng dụng"
            setSingleLine()
            textSize = 14f
            setTextColor(GlassUi.TEXT_PRIMARY)
            setHintTextColor(GlassUi.TEXT_MUTED)
            background = GlassUi.fieldBackground(this@PanelsHomeActivity, 18)
            setPadding(dp(14), 0, dp(14), 0)
            visibility = View.GONE
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    renderApps(s?.toString().orEmpty())
                }
            })
        }
        appSearch = searchField
        val searchButton = actionButton("search", "Tìm ứng dụng") { toggleSearch() }
        actionBox.addView(searchButton, LinearLayout.LayoutParams(dp(44), dp(44)).apply {
            marginEnd = dp(2)
        })
        val overflow = actionButton("ellipsis", "Tuỳ chọn") { showMenu() }
        actionBox.addView(overflow, LinearLayout.LayoutParams(dp(44), dp(44)))
        root.addView(
            actionBox,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                topMargin = statusBarHeight() + dp(12)
                marginEnd = dp(14)
            }
        )

        val searchRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            addView(searchField, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44)
            ))
        }
        searchContainer = searchRow
        root.addView(
            searchRow,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44),
                Gravity.TOP
            ).apply {
                topMargin = statusBarHeight() + dp(92)
                marginStart = dp(14)
                marginEnd = dp(14)
            }
        )

        val scroller = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        appScroller = scroller
        appGrid = GridLayout(this).apply {
            columnCount = drawerColumns()
            useDefaultMargins = false
            setPadding(dp(10), dp(4), dp(10), navigationBarHeight() + dp(16))
        }
        scroller.addView(appGrid)
        root.addView(
            scroller,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            ).apply {
                topMargin = statusBarHeight() + dp(68)
            }
        )
        setContentView(root)
        renderApps("")
    }

    private fun updateClock() {
        val now = Date()
        clockView?.text = clockFormat.format(now)
        val formatted = dateFormat.format(now)
        dateView?.text = formatted.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
    }

    private fun loadApps() {
        Thread {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            val apps = packageManager.queryIntentActivities(intent, 0)
                .mapNotNull { resolved ->
                    val info = resolved.activityInfo ?: return@mapNotNull null
                    val component = ComponentName(info.packageName, info.name)
                    val label = runCatching { resolved.loadLabel(packageManager).toString() }
                        .getOrDefault(info.packageName)
                    if (label.isBlank()) return@mapNotNull null
                    val original = runCatching { packageManager.getActivityIcon(component) }
                        .getOrNull()
                    HomeApp(
                        component,
                        label,
                        IconPacks.resolve(this, PanelItemType.APP, component.flattenToString(), original, dp(48))
                            ?: original
                    )
                }
                .distinctBy { it.component.flattenToString() }
                .sortedBy { it.label.lowercase(Locale.getDefault()) }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                cachedApps = apps
                renderApps(appSearch?.text?.toString().orEmpty())
            }
        }.start()
    }

    private fun expandSearch() {
        val search = appSearch ?: return
        searchExpanded = true
        searchContainer?.visibility = View.VISIBLE
        updateAppScrollerTop()
        search.visibility = View.VISIBLE
        search.alpha = 0f
        search.animate().alpha(1f).setDuration(140L).start()
        search.post {
            search.requestFocus()
            getSystemService(InputMethodManager::class.java)
                ?.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun collapseSearch() {
        val search = appSearch ?: return
        searchExpanded = false
        getSystemService(InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(search.windowToken, 0)
        search.setText("")
        search.clearFocus()
        search.visibility = View.GONE
        searchContainer?.visibility = View.GONE
        updateAppScrollerTop()
    }

    private fun toggleSearch() {
        if (searchExpanded) collapseSearch() else expandSearch()
    }

    private fun updateAppScrollerTop() {
        val scroller = appScroller ?: return
        val params = scroller.layoutParams as? FrameLayout.LayoutParams ?: return
        params.topMargin = statusBarHeight() + dp(if (searchExpanded) 144 else 68)
        scroller.layoutParams = params
    }

    private fun renderApps(query: String) {
        val grid = appGrid ?: return
        grid.removeAllViews()
        val apps = cachedApps.filter {
            query.isBlank() || it.label.contains(query.trim(), ignoreCase = true)
        }
        val columns = drawerColumns()
        if (apps.isEmpty()) {
            grid.addView(TextView(this).apply {
                text = if (cachedApps.isEmpty()) "Đang tải ứng dụng…" else "Không tìm thấy ứng dụng"
                textSize = 14f
                setTextColor(GlassUi.TEXT_SECONDARY)
                gravity = Gravity.CENTER
                setPadding(0, dp(24), 0, dp(24))
            }, GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(0, columns)
                rowSpec = GridLayout.spec(0)
            })
        } else {
            apps.forEachIndexed { index, app ->
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                    isClickable = true
                    isFocusable = true
                    foreground = ripple()
                    setOnClickListener {
                        collapseSearch()
                        val launch = if (app.component.packageName == packageName) {
                            Intent(this@PanelsHomeActivity, MainActivity::class.java)
                        } else {
                            Intent(Intent.ACTION_MAIN)
                                .addCategory(Intent.CATEGORY_LAUNCHER)
                                .setComponent(app.component)
                        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                        runCatching { startActivity(launch) }
                            .onFailure { toast("Không mở được ${app.label}") }
                    }
                }
                cell.addView(ImageView(this).apply {
                    setImageDrawable(app.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = app.label
                }, LinearLayout.LayoutParams(dp(48), dp(48)))
                cell.addView(TextView(this).apply {
                    text = app.label
                    textSize = 11f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    setTextColor(GlassUi.TEXT_PRIMARY)
                    setPadding(0, dp(5), 0, 0)
                }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                grid.addView(cell, GridLayout.LayoutParams(
                    GridLayout.spec(index / columns),
                    GridLayout.spec(index % columns, 1f)
                ).apply {
                    width = 0
                    height = dp(86)
                })
            }
        }

        val menuRow = FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            contentDescription = "Tuỳ chọn"
            foreground = ripple()
            setOnClickListener { showMenu() }
            addView(
                LucideGlyphView(this@PanelsHomeActivity, "ellipsis", GlassUi.TEXT_PRIMARY),
                FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
            )
        }
        val menuRowIndex = if (apps.isEmpty()) 1 else (apps.size + columns - 1) / columns
        grid.addView(menuRow, GridLayout.LayoutParams(
            GridLayout.spec(menuRowIndex),
            GridLayout.spec(0, columns)
        ).apply {
            width = 0
            height = dp(64)
        })
    }

    private fun showQuickActions() {
        if (quickOverlay != null) return
        val overlay = FrameLayout(this).apply {
            isClickable = true
            setOnClickListener { hideQuickActions() }
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN && event.y > dp(28)) {
                    hideQuickActions()
                    true
                } else {
                    false
                }
            }
        }
        overlay.addView(View(this).apply {
            setBackgroundColor(0x55000000)
        }, match())
        val tray = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = roundedSurface(dp(24), 0xF0172636.toInt())
            isClickable = true
        }
        tray.addView(quickAction("settings-2", "Cài đặt Panels") {
            hideQuickActions()
            openPanelsSettings()
        }, equalWeight())
        tray.addView(quickAction("house", "Launcher mặc định") {
            hideQuickActions()
            openDefaultHomeChooser()
        }, equalWeight())
        tray.addView(quickAction("ellipsis", "Tuỳ chọn") {
            hideQuickActions()
            showMenu()
        }, equalWeight())
        overlay.addView(tray, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        ).apply {
            setMargins(dp(14), 0, dp(14), navigationBarHeight() + dp(18))
        })
        root.addView(overlay, match())
        quickOverlay = overlay
        tray.alpha = 0f
        tray.translationY = dp(20).toFloat()
        tray.animate().alpha(1f).translationY(0f).setDuration(180L).start()
    }

    private fun hideQuickActions() {
        quickOverlay?.let(root::removeView)
        quickOverlay = null
    }

    private fun quickAction(glyph: String, description: String, action: () -> Unit): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            minimumHeight = dp(70)
            isClickable = true
            isFocusable = true
            foreground = ripple()
            contentDescription = description
            addView(LucideGlyphView(this@PanelsHomeActivity, glyph, GlassUi.TEXT_PRIMARY),
                LinearLayout.LayoutParams(dp(22), dp(22)))
            addView(TextView(this@PanelsHomeActivity).apply {
                text = description
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(GlassUi.TEXT_SECONDARY)
                setPadding(0, dp(6), 0, 0)
            })
            setOnClickListener { action() }
        }

    private fun showMenu() {
        if (menuOverlay != null) return
        hideQuickActions()
        val overlay = FrameLayout(this).apply {
            isClickable = true
            setOnClickListener { hideMenu() }
        }
        overlay.addView(View(this).apply {
            setBackgroundColor(0x99000000.toInt())
        }, match())
        var dismissDownY = 0f
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(10))
            background = roundedSurface(dp(26), 0xF0182738.toInt())
            isClickable = true
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        dismissDownY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        val dismissed = event.rawY - dismissDownY > dp(60)
                        if (dismissed) hideMenu()
                        dismissed
                    }
                    MotionEvent.ACTION_CANCEL -> true
                    else -> true
                }
            }
        }
        val canAddExpanded = AppPrefs.expansionShortcuts(this).any { it == null }
        menuRow(sheet, "house", "Chọn launcher mặc định") {
            hideMenu()
            openDefaultHomeChooser()
        }
        menuRow(sheet, "settings-2", "Cài đặt Panels") {
            hideMenu()
            openPanelsSettings()
        }
        menuRow(
            sheet,
            "arrow-up-right",
            "Thêm shortcut vào bảng mở rộng",
            enabled = canAddExpanded
        ) {
            hideMenu()
            addShortcutToExpansion()
        }
        menuRow(sheet, "layout-grid", "Thêm shortcut vào bảng tiện ích") {
            hideMenu()
            chooseUtilityPanel()
        }
        overlay.addView(sheet, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        ).apply {
            setMargins(dp(12), 0, dp(12), navigationBarHeight() + dp(14))
        })
        root.addView(overlay, match())
        menuOverlay = overlay
        sheet.translationY = dp(20).toFloat()
        sheet.animate().translationY(0f).setDuration(180L).start()
    }

    private fun hideMenu() {
        menuOverlay?.let(root::removeView)
        menuOverlay = null
    }

    private fun menuRow(
        parent: LinearLayout,
        glyph: String,
        label: String,
        enabled: Boolean = true,
        action: () -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(50)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            isClickable = enabled
            isFocusable = enabled
            alpha = if (enabled) 1f else 0.38f
            if (enabled) foreground = ripple()
            setOnClickListener { if (enabled) action() }
        }
        row.addView(LucideGlyphView(this, glyph, if (enabled) GlassUi.ACCENT else GlassUi.TEXT_MUTED),
            LinearLayout.LayoutParams(dp(20), dp(20)))
        row.addView(TextView(this).apply {
            text = label
            textSize = 14f
            setTextColor(if (enabled) GlassUi.TEXT_PRIMARY else GlassUi.TEXT_MUTED)
            setPadding(dp(14), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        parent.addView(row)
    }

    private fun addShortcutToExpansion() {
        val free = AppPrefs.expansionShortcuts(this).indexOfFirst { it == null }
        if (free < 0) {
            toast("Bảng mở rộng đã đủ lối tắt")
            return
        }
        val existing = AppPrefs.expansionShortcuts(this).filterNotNull()
            .map { it.value }.toSet()
        showShortcutPicker(
            "Chọn shortcut cho bảng mở rộng",
            excludedValues = existing
        ) { shortcut ->
            val slot = AppPrefs.expansionShortcuts(this).indexOfFirst { it == null }
            if (slot < 0) {
                toast("Bảng mở rộng vừa hết chỗ")
                return@showShortcutPicker
            }
            AppPrefs.setExpansionShortcut(
                this,
                slot,
                ExpansionShortcut(PanelItemType.SHORTCUT, shortcut.value, shortcut.label)
            )
            toast("Đã thêm shortcut vào bảng mở rộng")
        }
    }

    private fun chooseUtilityPanel() {
        val targets = ArrayList<Pair<Boolean, WidgetPanelPage>>()
        listOf(false, true).forEach { landscape ->
            AppPrefs.panelPages(this, landscape).forEach { page ->
                targets.add(landscape to page)
            }
        }
        val items = targets.mapIndexed { index, (landscape, page) ->
            GlassDialogs.Item(
                id = index.toString(),
                label = page.name,
                caption = if (landscape) "Bảng ngang" else "Bảng dọc",
                glyph = "layout-grid"
            )
        }
        GlassDialogs.show(this, "Chọn bảng tiện ích", items) { selected ->
            val target = targets.getOrNull(selected.id.toIntOrNull() ?: -1)
                ?: return@show
            showShortcutPicker("Chọn shortcut để thêm") { shortcut ->
                val alreadyAdded = target.second.items.any {
                    it.type == PanelItemType.SHORTCUT && it.value == shortcut.value
                }
                if (alreadyAdded) {
                    toast("Shortcut đã có trong bảng này")
                    return@showShortcutPicker
                }
                AppPrefs.addPanelItem(
                    this,
                    target.first,
                    target.second.id,
                    PanelItem(
                        type = PanelItemType.SHORTCUT,
                        value = shortcut.value,
                        label = shortcut.label
                    )
                )
                toast("Đã thêm shortcut vào bảng tiện ích")
            }
        }
    }

    private fun showShortcutPicker(
        title: String,
        excludedValues: Set<String> = emptySet(),
        onSelected: (AvailableShortcut) -> Unit
    ) {
        if (!LauncherShortcut.hasAccess(this)) {
            toast("Chọn Panels làm launcher mặc định để đọc shortcut đặc biệt")
            openDefaultHomeChooser()
            return
        }
        toast("Đang tải shortcut…")
        Thread {
            val result = runCatching { LauncherShortcut.queryAll(this) }
            val shortcuts = result.getOrNull().orEmpty()
                .mapNotNull { info ->
                    val packageName = info.`package` ?: return@mapNotNull null
                    if (packageName == this.packageName) return@mapNotNull null
                    val shortcutId = info.id ?: return@mapNotNull null
                    val label = (info.shortLabel ?: info.longLabel)?.toString()?.trim().orEmpty()
                    if (label.isBlank()) return@mapNotNull null
                    AvailableShortcut(
                        LauncherShortcut.encode(packageName, shortcutId, info.intent?.toUri(0)),
                        label,
                        packageName,
                        LauncherShortcut.shortcutIcon(this, LauncherShortcut.encode(packageName, shortcutId), dp(36))
                    )
                }
                .filterNot { it.value in excludedValues }
                .distinctBy { it.value }
                .sortedBy { it.label.lowercase(Locale.getDefault()) }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (result.isFailure) {
                    toast("Không thể tải shortcut")
                    return@runOnUiThread
                }
                if (shortcuts.isEmpty()) {
                    toast("Không tìm thấy shortcut nào")
                    return@runOnUiThread
                }
                GlassDialogs.show(
                    this,
                    title,
                    shortcuts.map {
                        GlassDialogs.Item(
                            id = it.value,
                            label = it.label,
                            caption = it.packageName,
                            iconDrawable = it.icon
                        )
                    },
                    subtitle = "Shortcut chỉ được thêm vào vị trí đã chọn",
                    searchable = true
                ) { picked ->
                    shortcuts.firstOrNull { it.value == picked.id }?.let(onSelected)
                }
            }
        }.start()
    }

    private fun openPanelsSettings() {
        startActivity(Intent(this, MainActivity::class.java))
    }

    private fun openDefaultHomeChooser() {
        defaultHomeChooserOpened = openDefaultHomeSettings(this)
    }

    private fun actionButton(glyph: String, description: String, action: () -> Unit): View =
        FrameLayout(this).apply {
            background = roundedSurface(dp(24), 0xAA172536.toInt())
            isClickable = true
            isFocusable = true
            foreground = ripple()
            contentDescription = description
            addView(LucideGlyphView(this@PanelsHomeActivity, glyph, GlassUi.TEXT_PRIMARY),
                FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
            setOnClickListener { action() }
        }

    private fun roundedSurface(radius: Int, color: Int) = GradientDrawable().apply {
        cornerRadius = radius.toFloat()
        setColor(color)
        setStroke(dp(1), 0x33FFFFFF)
    }

    private fun ripple() = RippleDrawable(
        android.content.res.ColorStateList.valueOf(0x44FFFFFF),
        null,
        roundedSurface(dp(18), Color.WHITE)
    )

    private fun equalWeight() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

    private fun drawerColumns(): Int =
        ((resources.displayMetrics.widthPixels / resources.displayMetrics.density) / 88f)
            .toInt().coerceIn(3, 6)

    private fun registerPackageReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(packageReceiver, filter)
        }
    }

    private fun isDefaultHome(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = runCatching {
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull()
        return resolved?.activityInfo?.packageName == packageName
    }

    private fun statusBarHeight(): Int = systemBarHeight("status_bar_height", dp(24))
    private fun navigationBarHeight(): Int = systemBarHeight("navigation_bar_height", dp(24))

    private fun systemBarHeight(name: String, fallback: Int): Int {
        val id = resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else fallback
    }

    private fun match() = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
    )

    private fun dp(value: Int): Int = GlassUi.dp(this, value)

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        /** Opens the ROM's default-home picker, degrading to app settings. */
        fun openDefaultHomeSettings(context: Context): Boolean {
            val intents = listOf(
                Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            intents.forEach { intent ->
                if (runCatching { context.startActivity(intent) }.isSuccess) return true
            }
            return false
        }
    }

    private data class HomeApp(
        val component: ComponentName,
        val label: String,
        val icon: android.graphics.drawable.Drawable?
    )

    private data class AvailableShortcut(
        val value: String,
        val label: String,
        val packageName: String,
        val icon: android.graphics.drawable.Drawable?
    )
}
