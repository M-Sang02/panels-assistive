package com.manh.panelsassistive

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.ClipData
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class GestureSettingsActivity : Activity() {
    /** Set when the user leaves for accessibility settings; applied on return. */
    private var pendingAccessibilityCommit: (() -> Unit)? = null
    /** Receives the encoded "Cài đặt chuông" action after the setup screen returns. */
    /** Shortcut creator state: chosen action, icon source and mask switch. */
    private var pendingShortcutAction: String? = null
    private var pendingShortcutBase: Bitmap? = null
    private var pendingShortcutSource = SHORTCUT_ICON_DEFAULT
    private var pendingShortcutRadius = SHORTCUT_DEFAULT_RADIUS
    private var pendingShortcutPackStyled = false
    private var pendingShortcutPackPkg: String? = null
    private var pendingShortcutPackName: String? = null
    private var pendingShortcutName: String? = null
    private var shortcutPreview: ImageView? = null
    private var shortcutSource: TextView? = null
    private var shortcutSheet: GlassDialogs.Sheet? = null
    private var shortcutNameField: EditText? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = GlassUi.PAGE_COLOR
        window.navigationBarColor = GlassUi.PAGE_COLOR
        render()
    }

    @Deprecated("Use the system back callback")
    override fun onBackPressed() {
        if (intent.getBooleanExtra(EXTRA_RADIAL_SETTINGS_FROM_GESTURES, false) &&
            intent.getBooleanExtra(EXTRA_RADIAL_MENU_SETTINGS, false)
        ) {
            returnToGestureSettings()
        } else {
            super.onBackPressed()
        }
    }

    override fun onResume() {
        super.onResume()
        val pending = pendingAccessibilityCommit
        if (pending != null) {
            pendingAccessibilityCommit = null
            // Apply on return only when the permission was actually granted;
            // a cancelled trip must not fire later on an unrelated resume.
            if (AccessibilityActionService.isEnabled(this)) pending()
        }
        render()
    }

    private fun render() {
        if (intent.getBooleanExtra(EXTRA_RADIAL_MENU_SETTINGS, false)) {
            renderRadialMenuSettings()
            return
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(28))
            background = GlassUi.pageBackground()
        }
        root.addView(GlassUi.backBar(this) {
            if (intent.getBooleanExtra(EXTRA_RADIAL_SETTINGS_FROM_GESTURES, false)) {
                returnToGestureSettings()
            } else {
                finish()
            }
        })
        root.addView(GlassUi.pageHeader(
            this,
            "Thao tác và cử chỉ",
            "Gán hành động cho chạm bóng nổi và nút trợ lý."
        ))
        root.addView(gestureCard())
        root.addView(quickTileCard())
        root.addView(shortcutCard())
        root.addView(assistantCard())
        root.addView(freeformActionCard())
        GlassUi.setPageContent(this, ScrollView(this).apply { addView(root) })
    }

    private fun renderRadialMenuSettings() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(28))
            background = GlassUi.pageBackground()
        }
        root.addView(GlassUi.backBar(this) {
            if (intent.getBooleanExtra(EXTRA_RADIAL_SETTINGS_FROM_GESTURES, false)) {
                returnToGestureSettings()
            } else {
                finish()
            }
        })
        root.addView(GlassUi.pageHeader(
            this,
            getString(R.string.radial_menu_title),
            getString(R.string.radial_menu_description)
        ))

        // 1. Action names.
        root.addView(GlassUi.switch(this, AppPrefs.radialMenuShowLabels(this)) { enabled ->
            AppPrefs.setRadialMenuShowLabels(this, enabled)
        }.apply {
            text = getString(R.string.radial_menu_show_labels)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })

        // 2. Background blur: switch first, then area, then intensity.
        root.addView(GlassUi.glassCard(this).apply {
            addView(GlassUi.switch(
                this@GestureSettingsActivity,
                AppPrefs.radialMenuBlurEnabled(this@GestureSettingsActivity)
            ) { enabled ->
                AppPrefs.setRadialMenuBlurEnabled(this@GestureSettingsActivity, enabled)
                renderRadialMenuSettings()
            }.apply {
                text = getString(R.string.radial_menu_blur)
                setTextColor(GlassUi.TEXT_PRIMARY)
            })
            if (AppPrefs.radialMenuBlurEnabled(this@GestureSettingsActivity)) {
                addView(hint(getString(R.string.radial_menu_blur_hint)))
                addView(label(
                    getString(R.string.radial_menu_blur_scope),
                    13,
                    GlassUi.TEXT_SECONDARY
                ).apply { setPadding(0, dp(8), 0, dp(2)) })
                val blurScope = AppPrefs.radialMenuBlurScope(this@GestureSettingsActivity)
                addView(LinearLayout(this@GestureSettingsActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    addView(GlassUi.actionButton(
                        this@GestureSettingsActivity,
                        getString(R.string.radial_menu_blur_scope_buttons),
                        prominent = blurScope == AppPrefs.BLUR_SCOPE_PANEL
                    ) {
                        AppPrefs.setRadialMenuBlurScope(
                            this@GestureSettingsActivity,
                            AppPrefs.BLUR_SCOPE_PANEL
                        )
                        renderRadialMenuSettings()
                    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(5)
                    })
                    addView(GlassUi.actionButton(
                        this@GestureSettingsActivity,
                        getString(R.string.radial_menu_blur_scope_screen),
                        prominent = blurScope == AppPrefs.BLUR_SCOPE_SCREEN
                    ) {
                        AppPrefs.setRadialMenuBlurScope(
                            this@GestureSettingsActivity,
                            AppPrefs.BLUR_SCOPE_SCREEN
                        )
                        renderRadialMenuSettings()
                    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(5)
                    })
                })
                sliderBlock(
                    this@GestureSettingsActivity,
                    this,
                    getString(R.string.blur_intensity),
                    1,
                    80,
                    AppPrefs.radialMenuBlurRadius(this@GestureSettingsActivity),
                    "px"
                ) {
                    AppPrefs.setRadialMenuBlurRadius(this@GestureSettingsActivity, it)
                    FloatBallService.refreshPopupAppearance(this@GestureSettingsActivity)
                }
            }
        })

        // 3. Button grid and button area.
        val slots = AppPrefs.radialMenuSlots(this)
        root.addView(GlassUi.glassCard(this).apply {
            addView(GlassUi.switch(
                this@GestureSettingsActivity,
                AppPrefs.radialMenuLongPressSettings(this@GestureSettingsActivity)
            ) { enabled ->
                AppPrefs.setRadialMenuLongPressSettings(this@GestureSettingsActivity, enabled)
                renderRadialMenuSettings()
            }.apply {
                text = "Nhấn giữ khi menu đang mở để vào cài đặt"
                setTextColor(GlassUi.TEXT_PRIMARY)
            })
            addView(label(
                getString(R.string.radial_menu_layout),
                15,
                GlassUi.TEXT_PRIMARY,
                true
            ))
            addView(hint(getString(R.string.radial_menu_layout_hint)))
            for (row in 0 until AppPrefs.RADIAL_MENU_OUTER_SLOTS) {
                addView(LinearLayout(this@GestureSettingsActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    addView(
                        radialSlotCell(row, slots.getOrNull(row)),
                        LinearLayout.LayoutParams(0, dp(92), 1f).apply {
                            marginEnd = dp(4)
                            bottomMargin = dp(6)
                        }
                    )
                    val innerIndex = if (row in 1..AppPrefs.RADIAL_MENU_INNER_SLOTS) {
                        AppPrefs.RADIAL_MENU_OUTER_SLOTS + row - 1
                    } else {
                        -1
                    }
                    if (innerIndex >= 0) {
                        addView(
                            radialSlotCell(innerIndex, slots.getOrNull(innerIndex)),
                            LinearLayout.LayoutParams(0, dp(92), 1f).apply {
                                marginStart = dp(4)
                                bottomMargin = dp(6)
                            }
                        )
                    } else {
                        addView(View(this@GestureSettingsActivity),
                            LinearLayout.LayoutParams(0, dp(92), 1f).apply { marginStart = dp(4) })
                    }
                })
            }
            addView(GlassUi.divider(this@GestureSettingsActivity))
            addView(label(
                getString(R.string.radial_menu_button_area),
                15,
                GlassUi.TEXT_PRIMARY,
                true
            ).apply { setPadding(0, dp(10), 0, dp(2)) })
            sliderBlock(
                this@GestureSettingsActivity,
                this,
                getString(R.string.radial_menu_action_distance),
                70,
                220,
                AppPrefs.radialMenuActionDistance(this@GestureSettingsActivity),
                "dp"
            ) { AppPrefs.setRadialMenuActionDistance(this@GestureSettingsActivity, it) }
            sliderBlock(
                this@GestureSettingsActivity,
                this,
                getString(R.string.radial_menu_item_size),
                40,
                80,
                AppPrefs.radialMenuItemSize(this@GestureSettingsActivity),
                "dp"
            ) { AppPrefs.setRadialMenuItemSize(this@GestureSettingsActivity, it) }
            sliderBlock(
                this@GestureSettingsActivity,
                this,
                getString(R.string.radial_menu_corner),
                0,
                100,
                AppPrefs.radialMenuCornerPercent(this@GestureSettingsActivity),
                "%"
            ) { AppPrefs.setRadialMenuCornerPercent(this@GestureSettingsActivity, it) }
        })

        // 4. Panel background.
        root.addView(GlassUi.glassCard(this).apply {
            addView(GlassUi.switch(
                this@GestureSettingsActivity,
                AppPrefs.radialMenuShowPills(this@GestureSettingsActivity)
            ) { enabled ->
                AppPrefs.setRadialMenuShowPills(this@GestureSettingsActivity, enabled)
                renderRadialMenuSettings()
            }.apply {
                text = getString(R.string.radial_menu_background_toggle)
                setTextColor(GlassUi.TEXT_PRIMARY)
            })
            if (AppPrefs.radialMenuShowPills(this@GestureSettingsActivity)) {
                addView(GlassUi.paletteRow(
                    this@GestureSettingsActivity,
                    AppPrefs.panelPalette,
                    AppPrefs.radialMenuBackgroundColor(this@GestureSettingsActivity),
                    getString(R.string.radial_menu_background_color),
                    opacityPercent = AppPrefs.radialMenuBackgroundOpacity(this@GestureSettingsActivity),
                    opacityTitle = getString(R.string.radial_menu_background_opacity),
                    onOpacityChanged = { opacity ->
                        AppPrefs.setRadialMenuBackgroundOpacity(this@GestureSettingsActivity, opacity)
                        FloatBallService.refreshPopupAppearance(this@GestureSettingsActivity)
                    }
                ) { color ->
                    AppPrefs.setRadialMenuBackgroundColor(this@GestureSettingsActivity, color)
                    renderRadialMenuSettings()
                })
            }
        })
        GlassUi.setPageContent(this, ScrollView(this).apply { addView(root) })
    }

    /** Real app or shortcut icon in a cell, like the expansion panel does. */
    private fun radialSlotIcon(item: RadialMenuItem): View {
        val panelType = when (item.type) {
            ActionDispatcher.OPEN_SELECTED_APP -> PanelItemType.APP
            ActionDispatcher.OPEN_SELECTED_SHORTCUT -> PanelItemType.SHORTCUT
            else -> null
        }
        if (panelType == null) {
            return ActionGlyphView(this, item.type, GlassUi.TEXT_PRIMARY)
        }
        return ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            try {
                val icon = when (panelType) {
                    PanelItemType.APP -> ComponentName.unflattenFromString(item.value)
                        ?.let { packageManager.getActivityIcon(it) }
                    else -> LauncherShortcut.shortcutIcon(
                        this@GestureSettingsActivity,
                        item.value
                    )
                }
                val fallback = icon ?: packageManager.getDefaultActivityIcon()
                setImageDrawable(
                    IconPacks.resolve(
                        this@GestureSettingsActivity,
                        panelType,
                        item.value,
                        fallback,
                        dp(24)
                    ) ?: fallback
                )
            } catch (error: Exception) {
                setImageResource(android.R.drawable.sym_def_app_icon)
            }
        }
    }

    /** One square grid cell: icon on top, name below, grip and X in the top corners. */
    private fun radialSlotCell(slot: Int, item: RadialMenuItem?): View {
        val cell = FrameLayout(this).apply {
            tag = slot
            background = GlassUi.glassSurface(this@GestureSettingsActivity, 14)
            isClickable = true
            isFocusable = true
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), dp(20), dp(4), dp(4))
            if (item == null) {
                addView(
                    LucideGlyphView(this@GestureSettingsActivity, "plus", GlassUi.ACCENT),
                    LinearLayout.LayoutParams(dp(22), dp(22))
                )
                addView(TextView(this@GestureSettingsActivity).apply {
                    text = getString(R.string.radial_menu_add_cell)
                    textSize = 10f
                    setTextColor(GlassUi.TEXT_MUTED)
                    gravity = Gravity.CENTER
                    setPadding(0, dp(3), 0, 0)
                })
            } else {
                addView(
                    radialSlotIcon(item),
                    LinearLayout.LayoutParams(dp(24), dp(24))
                )
                addView(TextView(this@GestureSettingsActivity).apply {
                    text = item.label
                    textSize = 10f
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    setTextColor(GlassUi.TEXT_SECONDARY)
                    setPadding(0, dp(3), 0, 0)
                })
            }
        }
        cell.addView(
            body,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        if (item != null) {
            cell.addView(
                LucideGlyphView(this, "grip", GlassUi.TEXT_MUTED).apply {
                    isClickable = true
                    isFocusable = true
                    setOnLongClickListener { startRadialItemDrag(cell, slot) }
                },
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP or Gravity.START).apply {
                    leftMargin = dp(2)
                    topMargin = dp(2)
                }
            )
            cell.addView(
                LucideGlyphView(this, "x", GlassUi.TEXT_MUTED).apply {
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        AppPrefs.setRadialMenuSlot(this@GestureSettingsActivity, slot, null)
                        renderRadialMenuSettings()
                    }
                },
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP or Gravity.END).apply {
                    rightMargin = dp(2)
                    topMargin = dp(2)
                }
            )
        }
        if (item != null) {
            // Hold anywhere on the cell except the X to move it.
            cell.setOnLongClickListener { startRadialItemDrag(cell, slot) }
        }
        cell.setOnClickListener {
            startActivity(Intent(this, WidgetPickerActivity::class.java).apply {
                putExtra(WidgetPickerActivity.EXTRA_ITEM_TYPE, PanelItemType.ACTION)
                putExtra(
                    WidgetPickerActivity.EXTRA_ACTION_PICKER_TARGET,
                    ACTION_PICKER_RADIAL
                )
                putExtra(WidgetPickerActivity.EXTRA_RADIAL_SLOT, slot)
            })
        }
        cell.setOnDragListener { target, event ->
            when (event.action) {
                android.view.DragEvent.ACTION_DRAG_ENTERED -> {
                    target.alpha = 0.65f
                    true
                }
                android.view.DragEvent.ACTION_DRAG_EXITED -> {
                    target.alpha = 1f
                    true
                }
                android.view.DragEvent.ACTION_DROP -> {
                    val from = event.clipData?.getItemAt(0)?.text?.toString()?.toIntOrNull()
                    if (from != null && from != slot) {
                        AppPrefs.moveRadialMenuSlot(this@GestureSettingsActivity, from, slot)
                        renderRadialMenuSettings()
                    }
                    true
                }
                android.view.DragEvent.ACTION_DRAG_ENDED -> {
                    target.alpha = 1f
                    target.background = GlassUi.glassSurface(this@GestureSettingsActivity, 14)
                    true
                }
                else -> true
            }
        }
        return cell
    }

    /** Small titled slider used by the ring menu card. */
    private fun sliderBlock(
        activity: Activity,
        parent: LinearLayout,
        title: String,
        minimum: Int,
        maximum: Int,
        initial: Int,
        unit: String,
        onChanged: (Int) -> Unit
    ) {
        parent.addView(TextView(activity).apply {
            text = title
            textSize = 13f
            setTextColor(GlassUi.TEXT_SECONDARY)
            includeFontPadding = false
            setPadding(0, dp(8), 0, 0)
        })
        val valueLabel = TextView(activity).apply {
            text = "$initial$unit"
            textSize = 13f
            setTextColor(GlassUi.ACCENT)
            includeFontPadding = false
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        parent.addView(valueLabel)
        parent.addView(GlassUi.slider(activity).apply {
            max = maximum - minimum
            progress = (initial - minimum).coerceIn(0, max)
            GlassUi.setSliderValueRange(this, minimum.toDouble(), 1.0, unit)
            setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: android.widget.SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    if (!fromUser) return
                    val value = minimum + progress
                    valueLabel.text = "$value$unit"
                    onChanged(value)
                }

                override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) = Unit
            })
        })
    }

    private fun returnToGestureSettings() {
        intent.removeExtra(EXTRA_RADIAL_MENU_SETTINGS)
        intent.removeExtra(EXTRA_RADIAL_SETTINGS_FROM_GESTURES)
        render()
    }

    @Suppress("DEPRECATION")
    private fun startRadialItemDrag(view: View, index: Int): Boolean {
        // Darken the cell that is being moved so the user sees the source.
        view.background = GlassUi.dragSurface(this)
        val clip = ClipData.newPlainText("radial-menu-index", index.toString())
        val shadow = View.DragShadowBuilder(view)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            view.startDragAndDrop(clip, shadow, view, 0)
        } else {
            view.startDrag(clip, shadow, view, 0)
        }
    }

    /** Remembered open/closed state per section so a re-render alone never collapses it. */
    private val expandedSections = mutableMapOf<String, Boolean>()

    /**
     * Glass card whose content sits behind an icon + title header; tapping the
     * header expands or hides it again. Sections start open unless [collapsed].
     */
    private fun collapsibleCard(
        icon: String,
        title: String,
        collapsed: Boolean = false,
        build: LinearLayout.() -> Unit
    ): LinearLayout = GlassUi.glassCard(this).apply {
        val activity = this@GestureSettingsActivity
        val expanded = expandedSections[title] ?: !collapsed
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (expanded) View.VISIBLE else View.GONE
            build()
        }
        val arrow = LucideGlyphView(activity, "chevron-down", GlassUi.TEXT_MUTED).apply {
            rotation = if (expanded) 180f else 0f
        }
        addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            addView(GlassUi.iconTile(activity, icon, sizeDp = 34, glyphDp = 18))
            addView(
                label(title, 16, GlassUi.TEXT_PRIMARY, true).apply {
                    setPadding(dp(10), 0, 0, 0)
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            addView(arrow, LinearLayout.LayoutParams(dp(18), dp(18)))
            setOnClickListener {
                val show = body.visibility != View.VISIBLE
                body.visibility = if (show) View.VISIBLE else View.GONE
                arrow.rotation = if (show) 180f else 0f
                expandedSections[title] = show
            }
        })
        addView(body)
    }

    private fun gestureCard(): LinearLayout = collapsibleCard("hand", getString(R.string.gestures_section)) {
        addView(hint("Chạm, chạm đôi, chạm ba và nhấn giữ trên bóng nổi."))
        addGestureSelector(Gesture.SINGLE_TAP, R.string.single_tap)
        addGestureSelector(Gesture.DOUBLE_TAP, R.string.double_tap)
        addGestureSelector(Gesture.TRIPLE_TAP, R.string.triple_tap)
        addGestureSelector(Gesture.LONG_PRESS, R.string.long_press)
        addView(label("Cử chỉ chạm tuỳ chỉnh", 15, GlassUi.TEXT_PRIMARY, true).apply {
            setPadding(0, dp(16), 0, dp(2))
        })
        addCustomTapSection()
    }

    private fun LinearLayout.addGestureSelector(gesture: Gesture, title: Int) {
        addView(label(getString(title), 14, GlassUi.TEXT_PRIMARY, true).apply {
            setPadding(0, dp(10), 0, dp(5))
        })
        val defaultAction = when (gesture) {
            Gesture.SINGLE_TAP -> ActionDispatcher.EXPANSION_PANEL
            Gesture.DOUBLE_TAP -> ActionDispatcher.WIDGET_POPUP
            Gesture.TRIPLE_TAP -> ActionDispatcher.RADIAL_MENU
            Gesture.LONG_PRESS -> ActionDispatcher.FLASHLIGHT
            Gesture.SWIPE_UP -> ActionDispatcher.WIDGET_POPUP
        }
        val savedAction = AppPrefs.action(this@GestureSettingsActivity, gesture, defaultAction)
        addView(actionSpinner(savedAction, pickerTarget = gesture.preferenceKey) { action ->
            AppPrefs.setAction(this@GestureSettingsActivity, gesture, action)
            if (action == ActionDispatcher.BACKGROUND_RECORDING) requestRecordingPermission()
        })
    }

    /**
     * Action-only freeform. Kept apart from the panel switches in the freeform
     * settings so changing it here never alters the widget/expansion panels.
     */
    private fun freeformActionCard(): LinearLayout = collapsibleCard(
        "app-window",
        "Cửa sổ tự do cho hành động",
        collapsed = true
    ) {
        addView(hint(
            "Chỉ áp dụng cho app được chọn cho thao tác bóng nổi hoặc thay trợ lý. " +
                "Độc lập với cửa sổ tự do của bảng tiện ích/bảng mở rộng/menu vòng cung."
        ))
        addView(actionFreeformSwitch(
            "App mở bằng thao tác",
            AppPrefs.freeformActionApps(this@GestureSettingsActivity)
        ) { enabled ->
            AppPrefs.setFreeformActionApps(this@GestureSettingsActivity, enabled)
            if (enabled) prepareFreeformSupport()
        })
    }

    private fun actionFreeformSwitch(
        title: String,
        checked: Boolean,
        onChanged: (Boolean) -> Unit
    ): View = GlassUi.switch(this, checked) { onChanged(it) }.apply {
        text = title
        setTextColor(GlassUi.TEXT_PRIMARY)
        setPadding(0, dp(10), 0, dp(6))
    }

    private fun prepareFreeformSupport() {
        FloatingApps.enableFreeformSupport()
        if (FloatingApps.shizukuInstalled(this) && !FloatingApps.shizukuReady()) {
            FloatingApps.requestShizukuPermission(this)
        }
    }

    private fun LinearLayout.addCustomTapSection() {
        addView(hint(
            "Thêm cử chỉ theo số lần chạm bóng nổi (từ 4 lần trở lên). Mỗi số lần chạm " +
                "chỉ tạo được một cử chỉ; bấm X để xoá."
        ))
        val gestures = AppPrefs.tapGestures(this@GestureSettingsActivity)
        if (gestures.isEmpty()) {
            addView(label("Chưa có cử chỉ tuỳ chỉnh.", 13, GlassUi.TEXT_MUTED).apply {
                setPadding(0, dp(6), 0, dp(6))
            })
        }
        gestures.forEach { gesture ->
            addView(LinearLayout(this@GestureSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, 0)
                addView(
                    label("Chạm ${gesture.count} lần", 14, GlassUi.TEXT_PRIMARY, true),
                    LinearLayout.LayoutParams(dp(104), LinearLayout.LayoutParams.WRAP_CONTENT)
                )
                addView(
                    actionSpinner(
                        gesture.action,
                        pickerTarget = WidgetPickerActivity.ACTION_PICKER_TAP_PREFIX + gesture.count
                    ) { action ->
                        AppPrefs.setTapGesture(this@GestureSettingsActivity, gesture.count, action)
                        if (action == ActionDispatcher.BACKGROUND_RECORDING) requestRecordingPermission()
                    },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                )
                addView(
                    deleteTapButton(gesture.count),
                    LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginStart = dp(6) }
                )
            })
        }
        addView(GlassUi.actionButton(
            this@GestureSettingsActivity,
            "Thêm cử chỉ",
            prominent = true
        ) { addTapGesture() })
    }

    private fun deleteTapButton(count: Int): View = FrameLayout(this).apply {
        contentDescription = "Xoá cử chỉ chạm $count lần"
        isClickable = true
        isFocusable = true
        addView(
            LucideGlyphView(this@GestureSettingsActivity, "x", GlassUi.ACCENT),
            FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
        )
        setOnClickListener {
            AppPrefs.removeTapGesture(this@GestureSettingsActivity, count)
            render()
        }
    }

    private fun addTapGesture() {
        val existing = AppPrefs.tapGestures(this).map { it.count }.toSet()
        val sheet = GlassDialogs.sheet(
            this,
            "Cử chỉ chạm tuỳ chỉnh",
            "Nhập số lần chạm (từ 4 đến 9) rồi xác nhận để chọn thao tác.",
            cancelLabel = null
        )
        val countField = EditText(this).apply {
            background = GlassUi.fieldBackground(this@GestureSettingsActivity, 14)
            hint = "Số lần chạm"
            setHintTextColor(GlassUi.TEXT_MUTED)
            setTextColor(GlassUi.TEXT_PRIMARY)
            textSize = 16f
            inputType = InputType.TYPE_CLASS_NUMBER
            gravity = Gravity.CENTER
            setSingleLine()
            setPadding(0, dp(10), 0, dp(10))
        }
        sheet.content.addView(countField, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) })
        fun confirm() {
            val count = countField.text.toString().toIntOrNull()
            when {
                count == null || count !in 4..9 -> Toast.makeText(
                    this,
                    "Nhập số lần chạm từ 4 đến 9",
                    Toast.LENGTH_SHORT
                ).show()
                count in existing -> Toast.makeText(
                    this,
                    "Cử chỉ này đã tồn tại",
                    Toast.LENGTH_SHORT
                ).show()
                else -> {
                    sheet.dismiss()
                    pickTapGestureAction(count)
                }
            }
        }
        sheet.content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(10))
            addView(
                GlassDialogs.roundButton(this@GestureSettingsActivity, "x", prominent = false) {
                    sheet.dismiss()
                },
                LinearLayout.LayoutParams(0, dp(52), 1f)
            )
            addView(
                GlassDialogs.roundButton(this@GestureSettingsActivity, "check", prominent = true) {
                    confirm()
                },
                LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(10) }
            )
        })
        sheet.show()
    }

    private fun pickTapGestureAction(count: Int) {
        showActionPicker(
            ActionDispatcher.NONE,
            includeAssistant = true,
            pickerTarget = WidgetPickerActivity.ACTION_PICKER_TAP_PREFIX + count
        ) { choice ->
            if (choice.id == ActionDispatcher.NONE) {
                AppPrefs.removeTapGesture(this, count)
                render()
                return@showActionPicker
            }
            AppPrefs.setTapGesture(this, count, choice.id)
            if (choice.id == ActionDispatcher.BACKGROUND_RECORDING) requestRecordingPermission()
            render()
        }
    }

    private fun quickTileCard(): LinearLayout = collapsibleCard("grid-2x2", "Cài đặt nhanh") {
        addView(hint(
            "Tạo một ô trong bảng cài đặt nhanh. Icon của ô lấy theo hành động 1; " +
                "chạm để chạy hành động 1, nhấn giữ để chạy hành động 2."
        ))
        addView(label("Hành động 1 · Chạm trên ô", 14, GlassUi.TEXT_PRIMARY, true).apply {
            setPadding(0, dp(10), 0, dp(5))
        })
        addView(actionSpinner(
            AppPrefs.quickTilePrimaryAction(this@GestureSettingsActivity),
            pickerTarget = WidgetPickerActivity.ACTION_PICKER_QUICK_TILE_PRIMARY
        ) { action ->
            AppPrefs.setQuickTilePrimaryAction(this@GestureSettingsActivity, action)
            if (action == ActionDispatcher.BACKGROUND_RECORDING) requestRecordingPermission()
            QuickSettingsTiles.updateListeningServices(this@GestureSettingsActivity)
        })
        addView(label("Hành động 2 · Nhấn giữ trên ô", 14, GlassUi.TEXT_PRIMARY, true).apply {
            setPadding(0, dp(12), 0, dp(5))
        })
        addView(actionSpinner(
            AppPrefs.quickTileSecondaryAction(this@GestureSettingsActivity),
            pickerTarget = WidgetPickerActivity.ACTION_PICKER_QUICK_TILE_SECONDARY
        ) { action ->
            AppPrefs.setQuickTileSecondaryAction(this@GestureSettingsActivity, action)
            if (action == ActionDispatcher.BACKGROUND_RECORDING) requestRecordingPermission()
        })
        addView(GlassUi.actionButton(
            this@GestureSettingsActivity,
            "Thêm ô vào cài đặt nhanh",
            prominent = true
        ) { QuickSettingsTiles.requestAddQuickAction(this@GestureSettingsActivity) })
        addView(hint(
            "Android không cho ô cài đặt nhanh nhận nhấn giữ trực tiếp; " +
                "nhấn giữ ô sẽ mở màn hình ẩn chạy hành động 2 (một số ROM có thể mở cài đặt ô thay thế)."
        ))
    }

    private fun shortcutCard(): LinearLayout = collapsibleCard("star", "Lối tắt màn hình chính") {
        addView(hint(
            "Chọn một tính năng như khi gán thao tác bóng nổi, rồi đặt tên và chọn icon " +
                "(mặc định, gói icon hoặc ảnh cắt 1:1) trước khi ghim ra màn hình chính — " +
                "launcher sẽ hỏi xác nhận trước khi thêm. Nhấn giữ icon ứng dụng trên " +
                "launcher để thấy sẵn lối tắt Bật/tắt bóng nổi."
        ))
        addView(GlassUi.actionButton(
            this@GestureSettingsActivity,
            "Tạo lối tắt tính năng",
            prominent = true
        ) { chooseShortcutAction() })
    }

    private fun chooseShortcutAction() {
        val actions = ActionDispatcher.selectableActions(this)
            .filter { it.id != ActionDispatcher.NONE }
        val items = actions.map { choice ->
            GlassDialogs.Item(
                id = choice.id,
                label = choice.label,
                actionId = choice.id
            )
        }
        GlassDialogs.show(
            this,
            "Chọn tính năng cho lối tắt",
            items,
            "Tính năng chạy khi chạm lối tắt"
        ) { picked ->
            val choice = actions.firstOrNull { it.id == picked.id } ?: return@show
            if (choice.id == ActionDispatcher.RINGER_PRESET) {
                pickRingerPreset(null) { openShortcutCreator(it) }
            } else if (choice.id == ActionDispatcher.ROTATION_360) {
                // The rotation entry is a group: finish choosing the direction
                // before the shortcut is pinned.
                ActionDispatcher.pickRotationMode(this, null) { mode ->
                    val id = ActionDispatcher.rotationId(mode)
                    openShortcutCreator(
                        ActionChoice(
                            id,
                            ActionDispatcher.rotationLabel(this, id) ?: choice.label
                        )
                    )
                }
            } else if (choice.id == ActionDispatcher.ADVANCED_SHORTCUTS) {
                ActionDispatcher.pickAdvancedShortcut(this, null) { chosen ->
                    openShortcutCreator(chosen)
                }
            } else {
                openShortcutCreator(choice)
            }
        }
    }

    /**
     * Creation sheet shown before pinning: the name and the icon are chosen
     * here, and the icon can come from the generated default, a square 1:1
     * crop of a gallery picture or a straight copy of an icon pack entry.
     * The corner slider (default 25%, max 100%) shapes the default icon and the
     * photo; the pack-frame switch appears only when the chosen pack ships a
     * frame. A pack icon hides both, because it is used as it comes.
     */
    private fun openShortcutCreator(choice: ActionChoice) {
        pendingShortcutAction = choice.id
        pendingShortcutBase = null
        pendingShortcutSource = SHORTCUT_ICON_DEFAULT
        pendingShortcutRadius = SHORTCUT_DEFAULT_RADIUS
        pendingShortcutPackStyled = false
        pendingShortcutPackPkg = null
        pendingShortcutPackName = null
        pendingShortcutName = choice.label
        showShortcutSheet()
    }

    /** Rebuilds the creation sheet when the icon source changes, keeping the typed name. */
    private fun rebuildShortcutSheet() {
        pendingShortcutName = shortcutNameField?.text?.toString() ?: pendingShortcutName
        shortcutSheet?.dismiss()
        showShortcutSheet()
    }

    private fun showShortcutSheet() {
        val sheet = GlassDialogs.sheet(
            this,
            "Tạo lối tắt",
            "Đặt tên và chọn icon trước khi ghim ra màn hình chính."
        )
        shortcutSheet = sheet
        val preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Icon lối tắt"
        }
        val source = TextView(this).apply {
            textSize = 11f
            setTextColor(GlassUi.TEXT_MUTED)
            setPadding(0, dp(2), 0, 0)
        }
        shortcutPreview = preview
        shortcutSource = source
        sheet.content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GlassUi.glassSurface(this@GestureSettingsActivity, 14)
            isClickable = true
            isFocusable = true
            addView(preview, LinearLayout.LayoutParams(dp(58), dp(58)))
            addView(LinearLayout(this@GestureSettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(8), 0)
                addView(TextView(this@GestureSettingsActivity).apply {
                    text = "Icon"
                    textSize = 14f
                    setTextColor(GlassUi.TEXT_PRIMARY)
                })
                addView(source)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                LucideGlyphView(this@GestureSettingsActivity, "chevron-right", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(16), dp(16))
            )
            setOnClickListener { chooseShortcutIcon() }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) })

        sheet.content.addView(TextView(this).apply {
            text = "Tên lối tắt"
            textSize = 14f
            setTextColor(GlassUi.TEXT_PRIMARY)
            setPadding(0, dp(14), 0, dp(6))
        })
        val nameField = EditText(this).apply {
            setText(pendingShortcutName.orEmpty())
            setSelection(text.length)
            setSingleLine(true)
            textSize = 14f
            setTextColor(GlassUi.TEXT_PRIMARY)
            setHintTextColor(GlassUi.TEXT_MUTED)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GlassUi.fieldBackground(this@GestureSettingsActivity, 14)
            filters = arrayOf<android.text.InputFilter>(
                android.text.InputFilter.LengthFilter(40)
            )
        }
        shortcutNameField = nameField
        sheet.content.addView(nameField, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        // Corner slider and the pack-frame switch only apply to the default
        // icon and to gallery photos. A pack icon is taken straight from the
        // pack, so both controls stay hidden.
        if (pendingShortcutSource != SHORTCUT_ICON_PACK) {
            sheet.content.addView(TextView(this).apply {
                text = "Độ bo góc"
                textSize = 13f
                setTextColor(GlassUi.TEXT_SECONDARY)
                includeFontPadding = false
                setPadding(0, dp(12), 0, 0)
            })
            val radiusValue = TextView(this).apply {
                text = "${pendingShortcutRadius}%"
                textSize = 13f
                setTextColor(GlassUi.ACCENT)
                includeFontPadding = false
                setTypeface(typeface, Typeface.BOLD)
            }
            sheet.content.addView(radiusValue)
            sheet.content.addView(GlassUi.slider(this).apply {
                max = 100
                progress = pendingShortcutRadius.coerceIn(0, 100)
                GlassUi.setSliderValueRange(this, 0.0, 1.0, "%")
                setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                        seekBar: android.widget.SeekBar?,
                        progress: Int,
                        fromUser: Boolean
                    ) {
                        if (!fromUser) return
                        pendingShortcutRadius = progress
                        radiusValue.text = "$progress%"
                        refreshShortcutPreview()
                    }

                    override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) = Unit
                    override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) = Unit
                })
            })
            if (IconPacks.packHasStyle(this)) {
                sheet.content.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(8), dp(4), dp(8))
                    addView(LinearLayout(this@GestureSettingsActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(TextView(this@GestureSettingsActivity).apply {
                            text = "Áp dụng kiểu của gói icon"
                            textSize = 14f
                            setTextColor(GlassUi.TEXT_PRIMARY)
                        })
                        addView(TextView(this@GestureSettingsActivity).apply {
                            text = "Dùng khung của gói cho icon chưa có trong gói."
                            textSize = 11f
                            setTextColor(GlassUi.TEXT_MUTED)
                            setPadding(0, dp(2), 0, 0)
                        })
                    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                    addView(GlassUi.switch(this@GestureSettingsActivity, pendingShortcutPackStyled) { enabled ->
                        pendingShortcutPackStyled = enabled
                        refreshShortcutPreview()
                    })
                }, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) })
            }
        }

        sheet.content.addView(GlassUi.actionButton(
            this,
            "Ghim ra màn hình chính",
            prominent = true
        ) {
            val actionId = pendingShortcutAction ?: return@actionButton
            val label = nameField.text.toString().trim().ifBlank {
                pendingShortcutName.orEmpty()
            }
            val icon = buildShortcutIcon(
                pendingShortcutBase,
                actionId,
                pendingShortcutRadius,
                pendingShortcutPackStyled,
                pendingShortcutSource == SHORTCUT_ICON_PACK
            )
            pendingShortcutName = label
            sheet.dismiss()
            pinShortcut(actionId, label, icon)
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })

        refreshShortcutPreview()
        sheet.show()
    }

    private fun refreshShortcutPreview() {
        val actionId = pendingShortcutAction ?: return
        shortcutPreview?.setImageBitmap(
            buildShortcutIcon(
                pendingShortcutBase,
                actionId,
                pendingShortcutRadius,
                pendingShortcutPackStyled,
                pendingShortcutSource == SHORTCUT_ICON_PACK
            )
        )
        shortcutSource?.text = when (pendingShortcutSource) {
            SHORTCUT_ICON_PACK -> "Icon từ gói"
            SHORTCUT_ICON_IMAGE -> "Ảnh từ thư viện · bo $pendingShortcutRadius%"
            else -> if (pendingShortcutPackStyled && IconPacks.packHasStyle(this)) {
                "Icon mặc định + kiểu gói"
            } else {
                "Icon mặc định · bo $pendingShortcutRadius%"
            }
        }
    }

    private fun chooseShortcutIcon() {
        val items = listOf(
            GlassDialogs.Item(
                id = SHORTCUT_ICON_DEFAULT,
                label = "Icon mặc định",
                caption = "Icon hành động theo màu Giao diện",
                glyph = "sparkles",
                selected = pendingShortcutSource == SHORTCUT_ICON_DEFAULT
            ),
            GlassDialogs.Item(
                id = SHORTCUT_ICON_IMAGE,
                label = "Thư viện ảnh",
                caption = "Ảnh được cắt vuông 1:1",
                glyph = "image",
                selected = pendingShortcutSource == SHORTCUT_ICON_IMAGE
            ),
            GlassDialogs.Item(
                id = SHORTCUT_ICON_PACK,
                label = "Lấy từ gói icon",
                caption = "Dùng icon trong gói đã cài",
                glyph = "layout-grid",
                selected = pendingShortcutSource == SHORTCUT_ICON_PACK
            )
        )
        GlassDialogs.show(this, "Chọn icon lối tắt", items) { item ->
            when (item.id) {
                SHORTCUT_ICON_DEFAULT -> {
                    pendingShortcutSource = SHORTCUT_ICON_DEFAULT
                    pendingShortcutBase = null
                    pendingShortcutPackPkg = null
                    pendingShortcutPackName = null
                    rebuildShortcutSheet()
                }
                SHORTCUT_ICON_PACK -> chooseShortcutPackIcon()
                else -> pickShortcutImage()
            }
        }
    }

    private fun pickShortcutImage() {
        val started = try {
            ImagePicker.start(this, REQUEST_SHORTCUT_ICON)
        } catch (error: Exception) {
            false
        }
        if (!started) {
            Toast.makeText(this, "Không mở được trình chọn ảnh", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_SHORTCUT_ICON || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val bitmap = decodeShortcutImage(uri)
        if (bitmap == null) {
            Toast.makeText(this, "Không đọc được ảnh", Toast.LENGTH_SHORT).show()
            return
        }
        pendingShortcutBase = bitmap
        pendingShortcutSource = SHORTCUT_ICON_IMAGE
        rebuildShortcutSheet()
    }

    /** Decoded with a sample size and centre-cropped to a square. */
    private fun decodeShortcutImage(uri: android.net.Uri): Bitmap? = runCatching {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / sample > 1080) sample *= 2
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, options)
        } ?: return@runCatching null
        squareBitmap(decoded, 512)
    }.getOrNull()

    private fun squareBitmap(source: Bitmap, size: Int): Bitmap {
        val side = minOf(source.width, source.height).coerceAtLeast(1)
        val x = (source.width - side) / 2
        val y = (source.height - side) / 2
        val cropped = Bitmap.createBitmap(source, x, y, side, side)
        return Bitmap.createScaledBitmap(cropped, size, size, true)
    }

    /**
     * Renders the pinned icon: the action glyph on an accent plate, a photo or
     * a pack icon. The corner slider rounds it, or the pack frame styles it
     * when the pack switch is on. A pack icon is used exactly as it comes.
     */
    private fun buildShortcutIcon(
        base: Bitmap?,
        actionId: String,
        radiusPercent: Int,
        packStyled: Boolean,
        plainPack: Boolean
    ): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val bounds = android.graphics.RectF(0f, 0f, size.toFloat(), size.toFloat())
        if (base != null) {
            val square = squareBitmap(base, size)
            canvas.drawBitmap(
                square,
                null,
                bounds,
                android.graphics.Paint(
                    android.graphics.Paint.FILTER_BITMAP_FLAG or
                        android.graphics.Paint.ANTI_ALIAS_FLAG
                )
            )
        } else {
            val plate = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.LinearGradient(
                    0f, 0f, 0f, size.toFloat(),
                    GlassUi.ACCENT_STRONG,
                    GlassUi.ACCENT,
                    android.graphics.Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(bounds, plate)
            val glyph = LucideGlyphs.glyph(this, ActionGlyphView.iconFor(actionId))
            if (glyph.isNotEmpty()) {
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = LucideGlyphs.typeface(this@GestureSettingsActivity)
                    textAlign = android.graphics.Paint.Align.CENTER
                    textSize = size * 0.54f
                    color = android.graphics.Color.WHITE
                }
                val metrics = paint.fontMetrics
                canvas.drawText(
                    glyph,
                    size / 2f,
                    size / 2f - (metrics.ascent + metrics.descent) / 2f,
                    paint
                )
            }
        }
        if (plainPack) return bitmap
        return IconPacks.styleBitmap(this, bitmap, radiusPercent, packStyled, size)
    }

    private fun chooseShortcutPackIcon() {
        val current = AppPrefs.iconPackPackage(this)
        if (current.isNotEmpty()) {
            showShortcutPackIcons(current)
            return
        }
        val packs = IconPacks.installedPacks(this)
        if (packs.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy gói icon nào được cài", Toast.LENGTH_SHORT).show()
            return
        }
        GlassDialogs.show(
            this,
            "Chọn gói icon",
            packs.map { pack ->
                GlassDialogs.Item(
                    id = pack.packageName,
                    label = pack.label,
                    caption = pack.packageName,
                    iconPackage = pack.packageName
                )
            },
            "Gói icon chứa biểu tượng bạn muốn dùng"
        ) { item ->
            AppPrefs.setIconPackPackage(this, item.id)
            showShortcutPackIcons(item.id)
        }
    }

    private fun showShortcutPackIcons(packageName: String) {
        val all = IconPacks.packIconEntries(this, packageName)
        if (all.isEmpty()) {
            Toast.makeText(this, "Gói này không có danh sách icon", Toast.LENGTH_SHORT).show()
            return
        }
        val sheet = GlassDialogs.sheet(this, "Chọn icon", "Gói $packageName")
        val search = GlassDialogs.searchField(this, sheet.content)
        val listView = android.widget.ListView(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            divider = null
            dividerHeight = 0
            clipToPadding = false
        }
        sheet.content.addView(listView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(360)
        ).apply { topMargin = dp(6) })
        val rows = ArrayList(all.filter { it.first.contains(search.text, ignoreCase = true) })
        val adapter = PackIconAdapter(packageName, rows) { name ->
            val picked = IconPacks.packIconBitmap(this, packageName, name, 512)
            if (picked == null) {
                Toast.makeText(this, "Không đọc được icon trong gói", Toast.LENGTH_SHORT).show()
            } else {
                pendingShortcutBase = picked
                pendingShortcutSource = SHORTCUT_ICON_PACK
                pendingShortcutPackPkg = packageName
                pendingShortcutPackName = name
                sheet.dismiss()
                rebuildShortcutSheet()
            }
        }
        listView.adapter = adapter
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: android.text.Editable?) {
                rows.clear()
                val query = s?.toString().orEmpty()
                rows.addAll(all.filter { it.first.contains(query, ignoreCase = true) })
                adapter.notifyDataSetChanged()
            }
        })
        sheet.show()
    }

    private inner class PackIconAdapter(
        private val packageName: String,
        private val items: List<Pair<String, String>>,
        private val onPick: (String) -> Unit
    ) : android.widget.BaseAdapter() {
        private val icons = HashMap<String, Bitmap?>()

        override fun getCount(): Int = items.size

        override fun getItem(position: Int): Any = items[position]

        override fun getItemId(position: Int): Long = items[position].second.hashCode().toLong()

        override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup?): View {
            val row = convertView as? LinearLayout ?: LinearLayout(this@GestureSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(6), dp(6), dp(6), dp(6))
                addView(ImageView(this@GestureSettingsActivity), LinearLayout.LayoutParams(dp(40), dp(40)))
                addView(TextView(this@GestureSettingsActivity).apply {
                    textSize = 14f
                    setTextColor(GlassUi.TEXT_PRIMARY)
                    setPadding(dp(12), 0, 0, 0)
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            }
            val (label, drawableName) = items[position]
            val image = row.getChildAt(0) as ImageView
            if (icons.size > 96) icons.clear()
            val icon = icons.getOrPut(drawableName) {
                IconPacks.packIconBitmap(this@GestureSettingsActivity, packageName, drawableName, dp(40))
            }
            if (icon != null) image.setImageBitmap(icon)
            else image.setImageDrawable(packageManager.defaultActivityIcon)
            (row.getChildAt(1) as TextView).text = label
            row.setOnClickListener { onPick(drawableName) }
            return row
        }
    }

    /** Dynamic launcher shortcut that runs one action, pinned on confirmation. */
    private fun pinShortcut(actionId: String, label: String, icon: Bitmap) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(this, "Lối tắt cần Android 8 trở lên.", Toast.LENGTH_SHORT).show()
            return
        }
        HideFromRecents.beginExternalResult()
        val manager = getSystemService(ShortcutManager::class.java)
        if (manager == null || !manager.isRequestPinShortcutSupported) {
            Toast.makeText(
                this,
                "Launcher này không hỗ trợ ghim lối tắt trực tiếp.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val shortcut = ShortcutInfo.Builder(
            this,
            "action_" + actionId + "_" + System.currentTimeMillis()
        )
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(Icon.createWithBitmap(icon))
            .setIntent(Intent(this, QuickTileActionsActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                putExtra(MainActivity.EXTRA_SHORTCUT_ACTION, actionId)
            })
            .build()
        val requested = runCatching {
            manager.requestPinShortcut(shortcut, null)
        }.getOrDefault(false)
        Toast.makeText(
            this,
            if (requested) "Xác nhận thêm lối tắt trên màn hình chính."
            else "Không tạo được lối tắt lúc này.",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun assistantCard(): LinearLayout = collapsibleCard("sparkles", getString(R.string.assistant_replacement_section)) {
        addView(hint(getString(R.string.assistant_replacement_description)))
        val held = isAssistantRoleHeld()
        val replacementEnabled = AppPrefs.assistantReplacementEnabled(this@GestureSettingsActivity)
        addView(label(
            getString(
                if (held) R.string.assistant_is_default
                else R.string.assistant_not_default
            ),
            12,
            GlassUi.ACCENT
        ).apply { setPadding(0, dp(4), 0, dp(2)) })
        if (replacementEnabled && !held) {
            addView(hint(
                "Hệ thống đang trả cử chỉ trợ lý về Google dù cài đặt vẫn hiện Panels. " +
                    "Thường gặp sau khi khởi động lại, cập nhật ứng dụng hoặc khi ROM tối ưu " +
                    "pin. Bấm Khôi phục để gán lại Panels làm trợ lý mặc định."
            ))
            addView(GlassUi.actionButton(
                this@GestureSettingsActivity,
                "Khôi phục trợ lý",
                prominent = true
            ) { requestAssistantRole() })
        }
        addView(GlassUi.actionButton(
            this@GestureSettingsActivity,
            getString(R.string.open_default_assistant_settings)
        ) { ActionDispatcher.openAssistantSettings(this@GestureSettingsActivity) })
        val assistantControls = LinearLayout(this@GestureSettingsActivity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (replacementEnabled) View.VISIBLE else View.GONE
        }
        assistantControls.addView(label(getString(R.string.assistant_replacement_action), 14, GlassUi.TEXT_PRIMARY, true).apply {
            setPadding(0, dp(10), 0, dp(4))
        })
        assistantControls.addView(actionSpinner(
            AppPrefs.assistantReplacementAction(this@GestureSettingsActivity),
            includeAssistant = false,
            pickerTarget = WidgetPickerActivity.ACTION_PICKER_ASSISTANT
        ) { action ->
            AppPrefs.setAssistantReplacementAction(this@GestureSettingsActivity, action)
            if (action == ActionDispatcher.BACKGROUND_RECORDING) requestRecordingPermission()
        })
        addView(GlassUi.switch(
            this@GestureSettingsActivity,
            replacementEnabled
        ) { enabled ->
            AppPrefs.setAssistantReplacementEnabled(this@GestureSettingsActivity, enabled)
            assistantControls.visibility = if (enabled) View.VISIBLE else View.GONE
            if (enabled) requestAssistantRole()
        }.apply {
            text = getString(R.string.assistant_replacement_title)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addView(hint(getString(R.string.assistant_replacement_hint)))
        addView(assistantControls)
    }

    private fun actionSpinner(
        selectedAction: String,
        includeAssistant: Boolean = true,
        pickerTarget: String? = null,
        onSelected: (String) -> Unit
    ): View {
        val actions = actionChoices(includeAssistant)
        val selectedType = ActionDispatcher.selectedActionType(selectedAction)
        val selected = actions.firstOrNull { it.id == selectedType }
            ?: actions.firstOrNull {
                it.id == ActionDispatcher.NAV_GROUP && selectedType in ActionDispatcher.NAV_IDS
            }
            ?: actions.firstOrNull {
                it.id == ActionDispatcher.ADVANCED_SHORTCUTS &&
                    selectedType in ActionDispatcher.ADVANCED_ACTION_IDS
            }
            ?: actions.first()
        val selectedName = ActionDispatcher.selectedActionLabel(selectedAction)
            ?: ActionDispatcher.navLabel(this, selectedType)
            ?: ActionDispatcher.advancedLabel(this, selectedAction)
            ?: ActionDispatcher.hideBallLabel(this, selectedAction)
            ?: ActionDispatcher.rotationLabel(this, selectedAction)
            ?: ActionDispatcher.ringerPresetLabel(this, selectedAction)
            ?: selected.label
        val selectedLabel = TextView(this).apply {
            text = selectedName
            textSize = 14f
            setTextColor(GlassUi.TEXT_PRIMARY)
            setPadding(dp(10), 0, 0, 0)
        }
        var currentSelection = selectedAction
        lateinit var button: LinearLayout
        button = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GlassUi.glassSurface(this@GestureSettingsActivity, 14)
            isClickable = true
            isFocusable = true
            addView(
                selectedActionIconView(selectedAction),
                LinearLayout.LayoutParams(dp(24), dp(24))
            )
            addView(selectedLabel, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            setOnClickListener {
                showActionPicker(currentSelection, includeAssistant, pickerTarget) { choice ->
                    currentSelection = choice.id
                    onSelected(choice.id)
                    button.removeViewAt(0)
                    button.addView(
                        selectedActionIconView(choice.id),
                        0,
                        LinearLayout.LayoutParams(dp(24), dp(24))
                    )
                    selectedLabel.text = choice.label
                }
            }
        }
        return button
    }

    private fun selectedActionIconView(action: String): View {
        val selectedApp = ActionDispatcher.selectedAppAction(action)
            ?: return ActionGlyphView(this, ActionDispatcher.selectedActionType(action), GlassUi.ACCENT)
        val component = ComponentName.unflattenFromString(selectedApp.componentName)
            ?: return ActionGlyphView(this, ActionDispatcher.selectedActionType(action), GlassUi.ACCENT)
        val appIcon = runCatching { packageManager.getActivityIcon(component) }.getOrNull()
            ?: return ActionGlyphView(this, action, GlassUi.ACCENT)
        val resolvedIcon = IconPacks.resolve(
            this,
            PanelItemType.APP,
            component.flattenToString(),
            appIcon,
            dp(36)
        ) ?: appIcon
        return FrameLayout(this).apply {
            contentDescription = selectedApp.label +
                if (selectedApp.pauseAccessibilityBeforeLaunch) {
                    ", ${getString(R.string.pause_accessibility_badge_description)}"
                } else {
                    ""
                }
            addView(ImageView(this@GestureSettingsActivity).apply {
                setImageDrawable(resolvedIcon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
            if (selectedApp.pauseAccessibilityBeforeLaunch) {
                val badge = FrameLayout(this@GestureSettingsActivity).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(GlassUi.ACCENT)
                    }
                    addView(
                        LucideGlyphView(
                            this@GestureSettingsActivity,
                            "accessibility",
                            android.graphics.Color.WHITE
                        ),
                        FrameLayout.LayoutParams(dp(9), dp(9), Gravity.CENTER)
                    )
                }
                addView(
                    badge,
                    FrameLayout.LayoutParams(dp(13), dp(13), Gravity.TOP or Gravity.END)
                )
            }
        }
    }

    /** Shared picker used by every action row, including custom tap gestures. */
    private fun showActionPicker(
        selectedAction: String,
        includeAssistant: Boolean,
        pickerTarget: String?,
        onCommit: (ActionChoice) -> Unit
    ) {
        val actions = actionChoices(includeAssistant).filterNot {
            pickerTarget == ACTION_PICKER_RADIAL &&
                it.id in setOf(ActionDispatcher.NONE, ActionDispatcher.RADIAL_MENU)
        }
        val currentId = ActionDispatcher.selectedActionType(selectedAction)
        fun commit(choice: ActionChoice) {
            when {
                choice.id == ActionDispatcher.OPEN_SELECTED_APP ||
                    choice.id == ActionDispatcher.OPEN_SELECTED_SHORTCUT -> {
                    val target = pickerTarget ?: return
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
                            .putExtra(WidgetPickerActivity.EXTRA_ACTION_PICKER_TARGET, target)
                            .putExtra(WidgetPickerActivity.EXTRA_INITIAL_ACTION, selectedAction)
                    )
                }
                choice.requiresAccessibility &&
                    !AccessibilityActionService.isConnected() -> {
                    Toast.makeText(
                        this,
                        R.string.enable_accessibility_for_action,
                        Toast.LENGTH_LONG
                    ).show()
                    pendingAccessibilityCommit = { onCommit(choice) }
                    ActionDispatcher.openAccessibilitySettings(this)
                }
                else -> onCommit(choice)
            }
        }
        val items = actions.map { choice ->
            GlassDialogs.Item(
                id = choice.id,
                label = choice.label,
                actionId = choice.id.takeIf { it != ActionDispatcher.NONE },
                glyph = if (choice.id == ActionDispatcher.NONE) "ban" else null,
                selected = choice.id == currentId ||
                    (choice.id == ActionDispatcher.NAV_GROUP && currentId in ActionDispatcher.NAV_IDS) ||
                    (choice.id == ActionDispatcher.HIDE_FLOAT_BALL &&
                        currentId.startsWith("${ActionDispatcher.HIDE_FLOAT_BALL}:")) ||
                    (choice.id == ActionDispatcher.ADVANCED_SHORTCUTS &&
                        currentId in ActionDispatcher.ADVANCED_ACTION_IDS) ||
                    (choice.id == ActionDispatcher.ROTATION_360 &&
                        ActionDispatcher.rotationMode(selectedAction) != null)
            )
        }
        GlassDialogs.show(
            this,
            getString(R.string.select_action),
            items,
            "Gán hành động cho thao tác này"
        ) { picked ->
            val choice = actions.firstOrNull { it.id == picked.id } ?: return@show
            if (choice.id == ActionDispatcher.HIDE_FLOAT_BALL) {
                ActionDispatcher.pickHideBallDuration(this) { minutes ->
                    commit(
                        ActionChoice(
                            ActionDispatcher.hideBallId(minutes),
                            ActionDispatcher.hideBallLabel(this, minutes)
                        )
                    )
                }
            } else if (choice.id == ActionDispatcher.NAV_GROUP) {
                val navs = ActionDispatcher.navChoices(this)
                GlassDialogs.show(
                    this,
                    choice.label,
                    navs.map {
                        GlassDialogs.Item(
                            id = it.id,
                            label = it.label,
                            actionId = it.id,
                            selected = it.id == currentId
                        )
                    },
                    "Chọn một nút điều hướng"
                ) { navPicked ->
                    navs.firstOrNull { it.id == navPicked.id }?.let { commit(it) }
                }
            } else if (choice.id == ActionDispatcher.ADVANCED_SHORTCUTS) {
                ActionDispatcher.pickAdvancedShortcut(this, currentId) { chosen ->
                    commit(chosen)
                }
            } else if (choice.id == ActionDispatcher.RINGER_PRESET) {
                pickRingerPreset(selectedAction) { commit(it) }
            } else if (choice.id == ActionDispatcher.ROTATION_360) {
                ActionDispatcher.pickRotationMode(
                    this,
                    ActionDispatcher.rotationMode(selectedAction)
                ) { mode ->
                    val id = ActionDispatcher.rotationId(mode)
                    commit(
                        ActionChoice(
                            id,
                            ActionDispatcher.rotationLabel(this, id) ?: choice.label
                        )
                    )
                }
            } else {
                commit(choice)
            }
        }
    }

    /** "Cài đặt chuông" picker: the same mode chips as Bảng mở rộng, plus the volume layout sheet. */
    private fun pickRingerPreset(current: String?, onChosen: (ActionChoice) -> Unit) {
        RingerPresetDialog.choose(this, current) { encoded ->
            onChosen(
                ActionChoice(
                    encoded,
                    ActionDispatcher.ringerPresetLabel(this, encoded)
                        ?: getString(R.string.action_ringer_preset)
                )
            )
        }
    }

    private fun actionChoices(includeAssistant: Boolean = true): List<ActionChoice> =
        ActionDispatcher.pickerActions(this@GestureSettingsActivity, includeAssistant)

    private fun requestRecordingPermission() {
        val missing = mutableListOf<String>()
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            missing.add(android.Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            missing.add(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), REQUEST_RECORDING_PERMISSION)
    }

    private fun requestAssistantRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager?.isRoleAvailable(RoleManager.ROLE_ASSISTANT) == true) {
                try {
                    startActivityForResult(
                        roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),
                        REQUEST_ASSISTANT_ROLE
                    )
                    return
                } catch (error: android.content.ActivityNotFoundException) {
                    android.util.Log.w("GestureSettings", "Assistant role picker could not be opened", error)
                } catch (error: SecurityException) {
                    android.util.Log.w("GestureSettings", "Assistant role picker is not accessible", error)
                }
            }
        }
        ActionDispatcher.openAssistantSettings(this)
    }

    private fun isAssistantRoleHeld(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return getSystemService(RoleManager::class.java)
                ?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
        }
        val selectedService = Settings.Secure.getString(
            contentResolver,
            "voice_interaction_service"
        )
        return android.content.ComponentName.unflattenFromString(selectedService)
            ?.packageName == packageName
    }

    private fun hint(text: String): TextView = label(text, 12, GlassUi.TEXT_MUTED).apply {
        setPadding(0, dp(4), 0, dp(6))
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

    companion object {
        const val EXTRA_RADIAL_MENU_SETTINGS = "com.manh.panelsassistive.extra.RADIAL_MENU_SETTINGS"
        private const val EXTRA_RADIAL_SETTINGS_FROM_GESTURES =
            "com.manh.panelsassistive.extra.RADIAL_SETTINGS_FROM_GESTURES"
        const val ACTION_PICKER_RADIAL = "radial_menu_items"
        private const val REQUEST_ASSISTANT_ROLE = 201
        private const val REQUEST_RECORDING_PERMISSION = 202
        private const val REQUEST_SHORTCUT_ICON = 203
        private const val SHORTCUT_DEFAULT_RADIUS = 25
        private const val SHORTCUT_ICON_DEFAULT = "default"
        private const val SHORTCUT_ICON_PACK = "pack"
        private const val SHORTCUT_ICON_IMAGE = "image"
    }
}
