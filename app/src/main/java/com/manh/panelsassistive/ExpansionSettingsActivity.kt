package com.manh.panelsassistive

import android.app.Activity
import android.content.ClipData
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class ExpansionSettingsActivity : Activity() {
    private var pageScrollY = 0
    /** Pencil mode of the shortcut grid: a tap edits the icon instead of launching. */
    private var iconEditMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = GlassUi.PAGE_COLOR
        window.navigationBarColor = GlassUi.PAGE_COLOR
    }

    override fun onResume() {
        super.onResume()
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
            "Bảng mở rộng",
            "Chọn thanh hiển thị, nút chế độ chuông, nút nhanh và lối tắt."
        ))
        root.addView(sliderCard())
        root.addView(ringerCard())
        root.addView(quickToggleCard())
        root.addView(shortcutCard())
        // render() runs on every toggle; a fresh ScrollView would jump to the
        // top, so keep the reader where they were.
        val savedY = pageScrollY
        val scroll = ScrollView(this).apply {
            addView(root)
            setOnScrollChangeListener { _, _, y, _, _ ->
                this@ExpansionSettingsActivity.pageScrollY = y
            }
        }
        setContentView(scroll)
        if (savedY > 0) scroll.post { scroll.scrollTo(0, savedY) }
    }

    private fun sliderCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("sliders-vertical", "Thanh điều khiển"))
        addView(hint("5 thanh dọc trong bảng mở rộng. Giữ nút ở dưới để đổi thứ tự, tắt công tắc để ẩn thanh."))
        val order = sliderOrder()
        val row = LinearLayout(this@ExpansionSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }
        order.forEach { key ->
            row.addView(
                sliderCell(key),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(4)
                }
            )
        }
        addView(row)
    }

    /**
     * All five slider keys in saved order, hidden ones included, so a bar keeps
     * its place while it is switched off.
     */
    private fun sliderOrder(): List<String> = AppPrefs.expansionSliderOrder(this)

    /** One vertical bar cell: icon, name (up to two lines), switch, drag handle. */
    private fun sliderCell(key: String): View {
        val shown = key in AppPrefs.expansionSliders(this)
        val restAlpha = if (shown) 1f else 0.55f
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), dp(8), dp(2), dp(4))
            background = GlassUi.glassSurface(this@ExpansionSettingsActivity, 14)
            alpha = restAlpha
            tag = key
            addView(
                LucideGlyphView(this@ExpansionSettingsActivity, sliderIcon(key), GlassUi.ACCENT),
                LinearLayout.LayoutParams(dp(20), dp(20))
            )
            addView(TextView(this@ExpansionSettingsActivity).apply {
                text = sliderLabel(key)
                textSize = 10f
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setTextColor(GlassUi.TEXT_PRIMARY)
                setPadding(0, dp(4), 0, dp(2))
            })
            addView(centeredSwitch(shown) { enabled ->
                val keys = AppPrefs.expansionSliders(this@ExpansionSettingsActivity).toMutableList()
                if (enabled) {
                    if (key !in keys) keys.add(key)
                } else if (keys.size > 1) {
                    keys.remove(key)
                } else {
                    Toast.makeText(this@ExpansionSettingsActivity, "Cần giữ ít nhất một thanh", Toast.LENGTH_SHORT).show()
                }
                AppPrefs.setExpansionSliders(this@ExpansionSettingsActivity, keys)
                render()
            })
            // A clear gap keeps a tap on the switch away from the drag handle.
            addView(View(this@ExpansionSettingsActivity), LinearLayout.LayoutParams(1, dp(12)))
            addView(
                LucideGlyphView(this@ExpansionSettingsActivity, "grip", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(24), dp(20))
            )
        }
        cell.setOnLongClickListener { startOrderDrag(cell, "slider:$key") }
        attachDrop(cell, "slider:$key", restAlpha) { from ->
            reorderSliders(from.removePrefix("slider:"), key)
        }
        return cell
    }

    /** Switch centred in the cell width, so the thumb never sits off to one side. */
    private fun centeredSwitch(checked: Boolean, onChanged: (Boolean) -> Unit): View =
        FrameLayout(this).apply {
            addView(
                GlassUi.switch(this@ExpansionSettingsActivity, checked, onChanged),
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
                )
            )
        }.also {
            it.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(40)
            )
        }

    /** Starts a drag that carries the cell id as plain text. */
    private fun startOrderDrag(view: View, id: String): Boolean {
        // Darken the cell that is being moved so the user sees the source.
        view.background = GlassUi.dragSurface(this)
        val clip = ClipData.newPlainText("order", id)
        val shadow = View.DragShadowBuilder(view)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            view.startDragAndDrop(clip, shadow, null, 0)
        } else {
            view.startDrag(clip, shadow, null, 0)
        }
    }

    /** Accepts a drop from another cell of the same group and passes the source id. */
    private fun attachDrop(cell: View, id: String, restAlpha: Float, onDrop: (String) -> Unit) {
        cell.setOnDragListener { target, event ->
            when (event.action) {
                android.view.DragEvent.ACTION_DRAG_ENTERED -> {
                    target.alpha = 0.65f
                    true
                }
                android.view.DragEvent.ACTION_DRAG_EXITED -> {
                    target.alpha = restAlpha
                    true
                }
                android.view.DragEvent.ACTION_DROP -> {
                    val from = event.clipData?.getItemAt(0)?.text?.toString()
                    if (from != null && from != id) onDrop(from)
                    true
                }
                android.view.DragEvent.ACTION_DRAG_ENDED -> {
                    target.alpha = restAlpha
                    target.background = GlassUi.glassSurface(this, 14)
                    true
                }
                else -> true
            }
        }
    }

    private fun reorderSliders(from: String, to: String) {
        val list = sliderOrder().toMutableList()
        val fromIndex = list.indexOf(from)
        val toIndex = list.indexOf(to)
        if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return
        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        AppPrefs.setExpansionSliderOrder(this, list)
        render()
    }

    private fun ringerCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("bell", "Cài đặt chuông"))
        addView(hint("Bật/tắt và đổi thứ tự ba nút chuông, rung, im lặng. Giữ ô để di chuyển, tắt hết sẽ ẩn cả thanh."))
        val modes = AppPrefs.expansionRingerModes(this@ExpansionSettingsActivity)
        val row = LinearLayout(this@ExpansionSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }
        modes.forEach { mode ->
            row.addView(
                ringerCell(mode),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(5)
                }
            )
        }
        addView(row)
    }

    /** One ringer mode cell: icon, name, switch, drag handle. */
    private fun ringerCell(mode: RingerModeChoice): View {
        val restAlpha = if (mode.enabled) 1f else 0.55f
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), dp(10), dp(2), dp(4))
            background = GlassUi.glassSurface(this@ExpansionSettingsActivity, 14)
            alpha = restAlpha
            addView(
                LucideGlyphView(this@ExpansionSettingsActivity, ringerIcon(mode.key), GlassUi.ACCENT),
                LinearLayout.LayoutParams(dp(20), dp(20))
            )
            addView(TextView(this@ExpansionSettingsActivity).apply {
                text = ringerLabel(mode.key)
                textSize = 10f
                maxLines = 2
                gravity = Gravity.CENTER
                setTextColor(GlassUi.TEXT_PRIMARY)
                setPadding(0, dp(4), 0, dp(2))
            })
            addView(centeredSwitch(mode.enabled) { enabled -> setRingerEnabled(mode.key, enabled) })
            addView(View(this@ExpansionSettingsActivity), LinearLayout.LayoutParams(1, dp(12)))
            addView(
                LucideGlyphView(this@ExpansionSettingsActivity, "grip", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(24), dp(20))
            )
        }
        val id = "ringer:" + mode.key
        cell.setOnLongClickListener { startOrderDrag(cell, id) }
        attachDrop(cell, id, restAlpha) { from ->
            reorderRinger(from.removePrefix("ringer:"), mode.key)
        }
        return cell
    }

    private fun reorderRinger(fromKey: String, toKey: String) {
        val choices = AppPrefs.expansionRingerModes(this).toMutableList()
        val fromIndex = choices.indexOfFirst { it.key == fromKey }
        val toIndex = choices.indexOfFirst { it.key == toKey }
        if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return
        val moved = choices.removeAt(fromIndex)
        choices.add(toIndex, moved)
        AppPrefs.setExpansionRingerModes(this, choices)
        render()
    }

    private fun shortcutCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(LinearLayout(this@ExpansionSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(cardHeader("grid-2x2", "Lối tắt bảng"), LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ))
            addView(iconEditToggle())
        })
        addView(hint(
            if (iconEditMode) {
                "Chạm vào một lối tắt để đổi icon và tên riêng. Chạm lại bút để xong."
            } else {
                "Lưới 8 ô (4 trên, 4 dưới). Nhấn ô trống để thêm. Nút x ở góc trên bên phải để xoá. " +
                    "Giữ ô để đổi chỗ. Bấm bút để sửa icon và tên từng ô."
            }
        ))
        addView(LinearLayout(this@ExpansionSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(8), dp(8))
            background = GlassUi.glassSurface(this@ExpansionSettingsActivity, 14)
            addView(
                LucideGlyphView(this@ExpansionSettingsActivity, "log-out", GlassUi.ACCENT),
                LinearLayout.LayoutParams(dp(20), dp(20))
            )
            addView(LinearLayout(this@ExpansionSettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), 0, dp(8), 0)
                addView(TextView(this@ExpansionSettingsActivity).apply {
                    text = "Tự đóng bảng sau khi nhấn lối tắt"
                    textSize = 14f
                    setTextColor(GlassUi.TEXT_PRIMARY)
                })
                addView(TextView(this@ExpansionSettingsActivity).apply {
                    text = "Khoanh vùng tìm kiếm, ghi âm nhanh, ẩn và bật/tắt bóng nổi luôn đóng bảng trước khi chạy."
                    textSize = 11f
                    setTextColor(GlassUi.TEXT_MUTED)
                    setPadding(0, dp(2), 0, 0)
                })
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(GlassUi.switch(
                this@ExpansionSettingsActivity,
                AppPrefs.expansionAutoCloseShortcut(this@ExpansionSettingsActivity)
            ) { enabled ->
                AppPrefs.setExpansionAutoCloseShortcut(this@ExpansionSettingsActivity, enabled)
            })
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) })
        val shortcuts = AppPrefs.expansionShortcuts(this@ExpansionSettingsActivity)
        for (gridRow in 0 until 2) {
            addView(LinearLayout(this@ExpansionSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(6), 0, 0)
                for (column in 0 until 4) {
                    val index = gridRow * 4 + column
                    addView(
                        shortcutCell(index, shortcuts.getOrNull(index)),
                        LinearLayout.LayoutParams(0, dp(96), 1f).apply {
                            marginEnd = dp(4)
                        }
                    )
                }
            })
        }
    }

    /** Pencil that turns the shortcut grid into an icon editor. */
    private fun iconEditToggle(): View = FrameLayout(this).apply {
        isClickable = true
        isFocusable = true
        contentDescription = if (iconEditMode) "Xong sửa icon" else "Sửa icon lối tắt"
        addView(
            LucideGlyphView(
                this@ExpansionSettingsActivity,
                if (iconEditMode) "pencil-off" else "pencil",
                if (iconEditMode) GlassUi.ACCENT else GlassUi.TEXT_MUTED
            ),
            FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
        )
        setOnClickListener {
            iconEditMode = !iconEditMode
            render()
        }
    }.also {
        it.layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
    }

    /** One shortcut cell: icon on top, name (up to three lines), X top-right, grip bottom-left. */
    private fun shortcutCell(index: Int, shortcut: ExpansionShortcut?): View {
        val cell = FrameLayout(this).apply {
            tag = index
            background = GlassUi.glassSurface(this@ExpansionSettingsActivity, 14)
            isClickable = true
            isFocusable = true
            contentDescription = shortcut?.let {
                AppPrefs.panelItemDisplayLabel(
                    this@ExpansionSettingsActivity,
                    PANEL_SCOPE_EXPANSION,
                    it.type,
                    it.value,
                    it.label,
                    it.labelOverride
                )
            } ?: "Ô lối tắt trống ${index + 1}"
            setOnClickListener {
                if (iconEditMode && shortcut != null) openItemIconDialog(index) else launchPicker(index)
            }
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), dp(22), dp(4), dp(18))
            if (shortcut != null) {
                addView(
                    shortcutIcon(shortcut),
                    LinearLayout.LayoutParams(dp(24), dp(24))
                )
                addView(TextView(this@ExpansionSettingsActivity).apply {
                    text = AppPrefs.panelItemDisplayLabel(
                        this@ExpansionSettingsActivity,
                        PANEL_SCOPE_EXPANSION,
                        shortcut.type,
                        shortcut.value,
                        shortcut.label,
                        shortcut.labelOverride
                    )
                    textSize = 10f
                    maxLines = 3
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    setTextColor(GlassUi.TEXT_PRIMARY)
                    setPadding(0, dp(3), 0, 0)
                })
            } else {
                addView(
                    LucideGlyphView(this@ExpansionSettingsActivity, "plus", GlassUi.TEXT_MUTED),
                    LinearLayout.LayoutParams(dp(20), dp(20))
                )
                addView(TextView(this@ExpansionSettingsActivity).apply {
                    text = "Thêm lối tắt"
                    textSize = 10f
                    gravity = Gravity.CENTER
                    setTextColor(GlassUi.TEXT_MUTED)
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
        if (shortcut != null) {
            cell.addView(
                LucideGlyphView(this, "x", GlassUi.TEXT_MUTED).apply {
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        AppPrefs.setExpansionShortcut(this@ExpansionSettingsActivity, index, null)
                        render()
                    }
                },
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP or Gravity.END).apply {
                    rightMargin = dp(2)
                    topMargin = dp(2)
                }
            )
            cell.addView(
                LucideGlyphView(this, "grip", GlassUi.TEXT_MUTED).apply {
                    isClickable = true
                    isFocusable = true
                    setOnLongClickListener { startOrderDrag(cell, "shortcut:$index") }
                },
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.BOTTOM or Gravity.START).apply {
                    leftMargin = dp(3)
                    bottomMargin = dp(2)
                }
            )
            // Hold anywhere on the cell except the X to move it.
            cell.setOnLongClickListener { startOrderDrag(cell, "shortcut:$index") }
        }
        attachDrop(cell, "shortcut:$index", 1f) { from ->
            val source = from.removePrefix("shortcut:").toIntOrNull()
            if (source != null) swapShortcuts(source, index)
        }
        return cell
    }

    /** Swaps two cells; an empty target takes the moved shortcut. */
    private fun swapShortcuts(from: Int, to: Int) {
        val items = AppPrefs.expansionShortcuts(this).toMutableList()
        if (from !in items.indices || to !in items.indices) return
        val moved = items[from]
        items[from] = items[to]
        items[to] = moved
        AppPrefs.setExpansionShortcut(this, from, items[from])
        AppPrefs.setExpansionShortcut(this, to, items[to])
        render()
    }

    /** Two quick buttons flanking the ringer pill, side by side like the ringer cells. */
    private fun quickToggleCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("zap", "Lối tắt cạnh nút chuông"))
        addView(hint("Hai nút nhanh hai bên nút chế độ chuông. Chạm ô để chọn, giữ ô để đổi chỗ, nút x để xoá."))
        val slots = AppPrefs.expansionQuickToggles(this@ExpansionSettingsActivity)
        val row = LinearLayout(this@ExpansionSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }
        for (index in 0 until 2) {
            row.addView(
                quickToggleCell(index, slots.getOrNull(index)),
                LinearLayout.LayoutParams(0, dp(92), 1f).apply { marginEnd = dp(5) }
            )
        }
        addView(row)
    }

    /** One quick button cell: icon, name, swap in the top-left, X in the top-right. */
    private fun quickToggleCell(index: Int, key: String?): View {
        val cell = FrameLayout(this).apply {
            background = GlassUi.glassSurface(this@ExpansionSettingsActivity, 14)
            isClickable = true
            isFocusable = true
            contentDescription = key?.let { quickLabel(it) } ?: "Nút nhanh bên ${quickSide(index)}"
            setOnClickListener { pickQuickToggle(index) }
        }
        cell.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(6), dp(26), dp(6), dp(6))
            addView(
                LucideGlyphView(
                    this@ExpansionSettingsActivity,
                    key?.let { quickGlyph(it) } ?: "plus",
                    if (key != null) GlassUi.ACCENT else GlassUi.TEXT_MUTED
                ),
                LinearLayout.LayoutParams(dp(22), dp(22))
            )
            addView(TextView(this@ExpansionSettingsActivity).apply {
                text = key?.let { quickLabel(it) } ?: "Thêm nút bên ${quickSide(index)}"
                textSize = 10f
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setTextColor(if (key != null) GlassUi.TEXT_PRIMARY else GlassUi.TEXT_MUTED)
                setPadding(0, dp(4), 0, 0)
            })
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        if (key != null) {
            cell.addView(
                LucideGlyphView(this, "arrow-left-right", GlassUi.TEXT_MUTED).apply {
                    isClickable = true
                    isFocusable = true
                    contentDescription = "Đổi chỗ hai bên"
                    setOnClickListener { swapQuickToggles() }
                },
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP or Gravity.START).apply {
                    leftMargin = dp(4)
                    topMargin = dp(4)
                }
            )
            cell.addView(
                LucideGlyphView(this, "x", GlassUi.TEXT_MUTED).apply {
                    isClickable = true
                    isFocusable = true
                    contentDescription = "Xoá nút nhanh"
                    setOnClickListener {
                        AppPrefs.setExpansionQuickToggle(this@ExpansionSettingsActivity, index, null)
                        render()
                    }
                },
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP or Gravity.END).apply {
                    rightMargin = dp(4)
                    topMargin = dp(4)
                }
            )
            cell.setOnLongClickListener { startOrderDrag(cell, "quick:$index") }
        }
        attachDrop(cell, "quick:$index", 1f) { from ->
            if (from.removePrefix("quick:").toIntOrNull() != null) swapQuickToggles()
        }
        return cell
    }

    private fun pickQuickToggle(slot: Int) {
        val current = AppPrefs.expansionQuickToggles(this).getOrNull(slot)
        val items = AppPrefs.QUICK_TOGGLE_KEYS.map { key ->
            GlassDialogs.Item(
                id = key,
                label = quickLabel(key),
                glyph = quickGlyph(key),
                selected = key == current
            )
        }
        GlassDialogs.show(
            this,
            "Chọn nút nhanh",
            items,
            subtitle = "Nút bên ${quickSide(slot)} cạnh chế độ chuông",
            searchable = false
        ) { item ->
            AppPrefs.setExpansionQuickToggle(this, slot, item.id)
            render()
        }
    }

    private fun swapQuickToggles() {
        val slots = AppPrefs.expansionQuickToggles(this)
        val left = slots.getOrNull(0)
        val right = slots.getOrNull(1)
        AppPrefs.setExpansionQuickToggle(this, 0, right)
        AppPrefs.setExpansionQuickToggle(this, 1, left)
        render()
    }

    private fun quickSide(index: Int) = if (index == 0) "trái" else "phải"

    private fun quickLabel(key: String) = when (key) {
        "auto_brightness" -> "Bật/tắt sáng tự động"
        "media_play_pause" -> "Tiếp tục/tạm dừng nhạc"
        "torch" -> "Bật/tắt đèn"
        "auto_rotate" -> "Bật/tắt xoay"
        "keep_screen_on" -> "Bật/tắt giữ màn hình luôn chạy"
        else -> "Bật/tắt ánh sáng đêm"
    }

    private fun quickGlyph(key: String) = when (key) {
        "auto_brightness" -> "sun-medium"
        "media_play_pause" -> "play"
        "torch" -> "flashlight"
        "auto_rotate" -> "rotate-cw"
        "keep_screen_on" -> "coffee"
        else -> "moon"
    }

    private fun launchPicker(slot: Int) {
        startActivity(Intent(this, WidgetPickerActivity::class.java).apply {
            putExtra(WidgetPickerActivity.EXTRA_EXPANSION_SLOT, slot)
            putExtra(WidgetPickerActivity.EXTRA_ITEM_TYPE, PanelItemType.ACTION)
        })
    }

    private fun moveSlider(key: String, delta: Int) {
        val keys = AppPrefs.expansionSliderOrder(this).toMutableList()
        val from = keys.indexOf(key)
        val to = from + delta
        if (from < 0 || to !in keys.indices) return
        val moved = keys.removeAt(from)
        keys.add(to, moved)
        AppPrefs.setExpansionSliderOrder(this, keys)
        render()
    }

    private fun moveRinger(index: Int, delta: Int) {
        val choices = AppPrefs.expansionRingerModes(this).toMutableList()
        val to = index + delta
        if (index !in choices.indices || to !in choices.indices) return
        val moved = choices.removeAt(index)
        choices.add(to, moved)
        AppPrefs.setExpansionRingerModes(this, choices)
        render()
    }

    /** Swaps with the nearest filled slot so empty slots never block a move. */
    private fun moveShortcut(index: Int, delta: Int) {
        val items = AppPrefs.expansionShortcuts(this).toMutableList()
        if (index !in items.indices || items[index] == null) return
        var target = index + delta
        while (target in items.indices && items[target] == null) target += delta
        if (target !in items.indices) return
        val moved = items[index]
        items[index] = items[target]
        items[target] = moved
        AppPrefs.setExpansionShortcut(this, index, items[index])
        AppPrefs.setExpansionShortcut(this, target, items[target])
        render()
    }

    private fun setRingerEnabled(key: String, enabled: Boolean) {
        val choices = AppPrefs.expansionRingerModes(this).map {
            if (it.key == key) it.copy(enabled = enabled) else it
        }
        AppPrefs.setExpansionRingerModes(this, choices)
        render()
    }

    private fun ringerLabel(key: String) = when (key) {
        "vibrate" -> "Rung"
        "silent" -> "Im lặng"
        else -> "Chuông"
    }

    private fun ringerIcon(key: String) = when (key) {
        "vibrate" -> "vibrate"
        "silent" -> "bell-off"
        else -> "bell"
    }

    private fun sliderLabel(key: String) = when (key) {
        "brightness" -> "Độ sáng"
        "ring" -> "Chuông"
        "notification" -> "Thông báo"
        "alarm" -> "Báo thức"
        else -> "Media"
    }

    private fun sliderIcon(key: String) = when (key) {
        "brightness" -> "sun"
        "ring" -> "phone"
        "notification" -> "bell"
        "alarm" -> "alarm-clock"
        else -> "music-2"
    }

    private fun shortcutIcon(shortcut: ExpansionShortcut): View {
        val artwork = shortcut.iconOverride?.let {
            it.startsWith("IMG|") || it.startsWith("PACK|")
        } == true
        if (shortcut.type == PanelItemType.ACTION && !artwork) {
            return ActionGlyphView(this, shortcut.value, GlassUi.ACCENT)
        }
        return ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            try {
                val icon = when (shortcut.type) {
                    PanelItemType.APP -> ComponentName.unflattenFromString(shortcut.value)
                        ?.let { packageManager.getActivityIcon(it) }
                    PanelItemType.SHORTCUT -> LauncherShortcut.shortcutIcon(
                        this@ExpansionSettingsActivity,
                        shortcut.value
                    )
                    else -> null
                }
                val fallback = icon ?: packageManager.getDefaultActivityIcon()
                setImageDrawable(
                    IconPacks.resolvePanel(
                        this@ExpansionSettingsActivity,
                        PANEL_SCOPE_EXPANSION,
                        shortcut.iconOverride,
                        shortcut.type,
                        shortcut.value,
                        fallback,
                        dp(24)
                    ) ?: fallback
                )
            } catch (error: Exception) {
                setImageResource(android.R.drawable.sym_def_app_icon)
            }
        }
    }

    /** Opens the small icon + name sheet for one shortcut slot. */
    private fun openItemIconDialog(slot: Int) {
        startActivity(Intent(this, ItemIconActivity::class.java).apply {
            putExtra(ItemIconActivity.EXTRA_SCOPE, PANEL_SCOPE_EXPANSION)
            putExtra(ItemIconActivity.EXTRA_EXPANSION_SLOT, slot)
        })
    }

    private fun glyphButton(icon: String, description: String, onClick: () -> Unit): FrameLayout =
        FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            contentDescription = description
            addView(LucideGlyphView(this@ExpansionSettingsActivity, icon, GlassUi.TEXT_MUTED),
                FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER))
            setOnClickListener { onClick() }
        }.also {
            it.layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
        }

    private fun cardHeader(icon: String, title: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(GlassUi.iconTile(this@ExpansionSettingsActivity, icon, sizeDp = 36, glyphDp = 20))
            addView(
                GlassUi.cardTitle(this@ExpansionSettingsActivity, title).apply {
                    setPadding(dp(12), 0, 0, 0)
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
        }

    private fun hint(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 12f
        setTextColor(GlassUi.TEXT_MUTED)
        gravity = Gravity.START
        includeFontPadding = false
        setPadding(0, dp(4), 0, dp(6))
    }

    private fun dp(value: Int): Int = GlassUi.dp(this, value)
}
