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

    /** All five slider keys in saved order; missing keys go to the end. */
    private fun sliderOrder(): List<String> {
        val saved = AppPrefs.expansionSliders(this)
        return (saved + AppPrefs.EXPANSION_SLIDER_KEYS).distinct()
    }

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
            addView(GlassUi.switch(this@ExpansionSettingsActivity, shown) { enabled ->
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
            addView(
                LucideGlyphView(this@ExpansionSettingsActivity, "grip", GlassUi.TEXT_MUTED).apply {
                    isClickable = true
                    isFocusable = true
                    tag = key
                    contentDescription = "Giữ để di chuyển"
                    setOnLongClickListener { startOrderDrag(this) }
                },
                LinearLayout.LayoutParams(dp(20), dp(18))
            )
        }
        cell.setOnDragListener { target, event ->
            when (event.action) {
                android.view.DragEvent.ACTION_DRAG_ENTERED -> {
                    target.alpha = 0.7f
                    true
                }
                android.view.DragEvent.ACTION_DRAG_EXITED -> {
                    target.alpha = restAlpha
                    true
                }
                android.view.DragEvent.ACTION_DROP -> {
                    val from = (event.localState as? View)?.tag as? String
                    val to = (target as? View)?.tag as? String
                    if (from != null && to != null && from != to) reorderSliders(from, to)
                    true
                }
                android.view.DragEvent.ACTION_DRAG_ENDED -> {
                    target.alpha = restAlpha
                    true
                }
                else -> true
            }
        }
        return cell
    }

    /** Starts a drag that carries the view tag (slider key or shortcut index). */
    private fun startOrderDrag(view: View): Boolean {
        val clip = ClipData.newPlainText("order", view.tag?.toString().orEmpty())
        val shadow = View.DragShadowBuilder(view)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            view.startDragAndDrop(clip, shadow, view, 0)
        } else {
            view.startDrag(clip, shadow, view, 0)
        }
    }

    private fun reorderSliders(from: String, to: String) {
        val list = sliderOrder().toMutableList()
        val fromIndex = list.indexOf(from)
        val toIndex = list.indexOf(to)
        if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return
        val moved = list.removeAt(fromIndex)
        list.add(toIndex, moved)
        AppPrefs.setExpansionSliders(this, list)
        render()
    }

    private fun ringerCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("bell", "Cài đặt chuông"))
        addView(hint("Bật/tắt từng nút chuông, rung, im lặng và đổi thứ tự của chúng dưới các thanh âm lượng. Tắt hết sẽ ẩn cả thanh."))
        addView(LinearLayout(this@ExpansionSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(8), dp(8))
            background = GlassUi.glassSurface(this@ExpansionSettingsActivity, 14)
            isClickable = true
            isFocusable = true
            addView(
                LucideGlyphView(this@ExpansionSettingsActivity, "sliders-vertical", GlassUi.ACCENT),
                LinearLayout.LayoutParams(dp(20), dp(20))
            )
            addView(TextView(this@ExpansionSettingsActivity).apply {
                text = "Cài đặt lẻ cố định âm lượng và chuông"
                textSize = 14f
                setTextColor(GlassUi.TEXT_PRIMARY)
                setPadding(dp(10), 0, dp(8), 0)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(LucideGlyphView(this@ExpansionSettingsActivity, "chevron-right", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(18), dp(18)))
            setOnClickListener {
                startActivity(RingerPresetActivity.intent(this@ExpansionSettingsActivity, null))
            }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) })
        AppPrefs.expansionRingerModes(this@ExpansionSettingsActivity).forEachIndexed { index, choice ->
            val row = LinearLayout(this@ExpansionSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(8), dp(8))
                background = GlassUi.glassSurface(this@ExpansionSettingsActivity, 14)
                alpha = if (choice.enabled) 1f else 0.55f
                addView(LucideGlyphView(this@ExpansionSettingsActivity, ringerIcon(choice.key), GlassUi.ACCENT),
                    LinearLayout.LayoutParams(dp(20), dp(20)))
                addView(TextView(this@ExpansionSettingsActivity).apply {
                    text = ringerLabel(choice.key)
                    textSize = 14f
                    setTextColor(GlassUi.TEXT_PRIMARY)
                    setPadding(dp(10), 0, 0, 0)
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                addView(glyphButton("chevron-up", "Đưa lên") { moveRinger(index, -1) })
                addView(glyphButton("chevron-down", "Đưa xuống") { moveRinger(index, 1) })
                addView(GlassUi.switch(this@ExpansionSettingsActivity, choice.enabled) { on ->
                    setRingerEnabled(choice.key, on)
                }.apply { setPadding(0, 0, dp(4), 0) })
            }
            row.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
            addView(row)
        }
    }

    private fun shortcutCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("grid-2x2", "Lối tắt bảng"))
        addView(hint("Lưới 8 ô (4 trên, 4 dưới). Nhấn ô trống để thêm. Nút x ở góc trên bên phải để xoá. Giữ nút ở góc dưới bên trái để đổi chỗ."))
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

    /** One shortcut cell: icon on top, name (up to three lines), X top-right, grip bottom-left. */
    private fun shortcutCell(index: Int, shortcut: ExpansionShortcut?): View {
        val cell = FrameLayout(this).apply {
            tag = index
            background = GlassUi.glassSurface(this@ExpansionSettingsActivity, 14)
            isClickable = true
            isFocusable = true
            contentDescription = shortcut?.label ?: "Ô lối tắt trống ${index + 1}"
            setOnClickListener { launchPicker(index) }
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
                    text = shortcut.label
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
                    tag = index
                    setOnLongClickListener { startOrderDrag(this) }
                },
                FrameLayout.LayoutParams(dp(18), dp(18), Gravity.BOTTOM or Gravity.START).apply {
                    leftMargin = dp(3)
                    bottomMargin = dp(2)
                }
            )
        }
        cell.setOnDragListener { target, event ->
            when (event.action) {
                android.view.DragEvent.ACTION_DRAG_ENTERED -> {
                    target.alpha = 0.7f
                    true
                }
                android.view.DragEvent.ACTION_DRAG_EXITED -> {
                    target.alpha = 1f
                    true
                }
                android.view.DragEvent.ACTION_DROP -> {
                    val from = (event.localState as? View)?.tag as? Int
                    val to = (target as? View)?.tag as? Int
                    if (from != null && to != null && from != to) swapShortcuts(from, to)
                    true
                }
                android.view.DragEvent.ACTION_DRAG_ENDED -> {
                    target.alpha = 1f
                    true
                }
                else -> true
            }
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

    /** Two quick buttons flanking the ringer pill; sits right below the ringer settings. */
    private fun quickToggleCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("zap", "Lối tắt cạnh nút chuông"))
        addView(hint("Mỗi bên nút chế độ chuông có một nút nhanh. Nhấn để chọn, dùng nút mũi tên để đổi chỗ hai bên hoặc thùng rác để xoá."))
        val slots = AppPrefs.expansionQuickToggles(this@ExpansionSettingsActivity)
        slots.forEachIndexed { index, key ->
            val row = LinearLayout(this@ExpansionSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(6), dp(6), dp(6))
                background = GlassUi.glassSurface(this@ExpansionSettingsActivity, 14)
                contentDescription = key?.let { quickLabel(it) } ?: "Nút nhanh bên ${quickSide(index)}"
                isClickable = true
                isFocusable = true
                setOnClickListener { pickQuickToggle(index) }
                addView(
                    LucideGlyphView(
                        this@ExpansionSettingsActivity,
                        key?.let { quickGlyph(it) } ?: "plus",
                        if (key != null) GlassUi.ACCENT else GlassUi.TEXT_MUTED
                    ),
                    LinearLayout.LayoutParams(dp(20), dp(20))
                )
                addView(TextView(this@ExpansionSettingsActivity).apply {
                    text = key?.let { quickLabel(it) } ?: "Thêm nút bên ${quickSide(index)}"
                    textSize = 14f
                    setTextColor(if (key != null) GlassUi.TEXT_PRIMARY else GlassUi.TEXT_MUTED)
                    setPadding(dp(10), 0, 0, 0)
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                if (key != null) {
                    addView(glyphButton("arrow-left-right", "Đổi chỗ hai bên") { swapQuickToggles() })
                    addView(glyphButton("trash-2", "Xoá nút nhanh") {
                        AppPrefs.setExpansionQuickToggle(this@ExpansionSettingsActivity, index, null)
                        render()
                    })
                }
            }
            row.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)
            ).apply { topMargin = dp(6) }
            addView(row)
        }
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
        val keys = AppPrefs.expansionSliders(this).toMutableList()
        val from = keys.indexOf(key)
        val to = from + delta
        if (from < 0 || to !in keys.indices) return
        val moved = keys.removeAt(from)
        keys.add(to, moved)
        AppPrefs.setExpansionSliders(this, keys)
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
        if (shortcut.type == PanelItemType.ACTION) {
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
                setImageDrawable(icon ?: packageManager.getDefaultActivityIcon())
            } catch (error: Exception) {
                setImageResource(android.R.drawable.sym_def_app_icon)
            }
        }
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
