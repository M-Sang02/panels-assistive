package com.manh.panelsassistive

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * Three-line home for the edge sidebar:
 * 1. where the handle sits and how it looks,
 * 2. rest mode (moved here from the Float Ball's idle edge bar),
 * 3. the panel it opens, mirrored after the widget panel settings.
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
            "Kéo từ mép màn hình để mở bảng ứng dụng."
        ))

        root.addView(GlassUi.glassCard(this).apply {
            addView(LinearLayout(this@EdgeSidebarSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(label("Bật thanh bên", 14, GlassUi.TEXT_PRIMARY, true),
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                addView(GlassUi.switch(
                    this@EdgeSidebarSettingsActivity,
                    EdgeSidebarPrefs.enabled(this@EdgeSidebarSettingsActivity)
                ) { enabled ->
                    EdgeSidebarPrefs.setEnabled(this@EdgeSidebarSettingsActivity, enabled)
                    EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                    render()
                })
            })
            addView(hint("Khi bật, một dải mỏng 20–24dp nằm ở giữa mép màn hình. Kéo vào để mở, kéo ra để đóng."))
        })

        root.addView(settingRow(
            "panel-right",
            "Vị trí nút",
            "${edgeLabel()} · dày ${EdgeSidebarPrefs.stripWidthDp(this)}dp · dài ${EdgeSidebarPrefs.stripLengthPercent(this)}%"
        ) { showPositionSheet() })

        root.addView(settingRow(
            "moon",
            "Chế độ nghỉ",
            if (EdgeSidebarPrefs.restEnabled(this)) {
                "Đang bật · mờ sau ${EdgeSidebarPrefs.restDelaySeconds(this)} giây"
            } else {
                "Đang tắt · thanh bên luôn hiện rõ"
            }
        ) { showRestSheet() })

        root.addView(settingRow(
            "layout-grid",
            "Khu vực bảng thanh bên",
            "Rộng ${EdgeSidebarPrefs.panelWidthPercent(this)}% · ${if (EdgeSidebarPrefs.blurEnabled(this)) "có làm mờ" else "không làm mờ"} · tỉ lệ ${EdgeSidebarPrefs.scalePercent(this)}%"
        ) { showPanelSheet() })

        GlassUi.setPageContent(this, ScrollView(this).apply { addView(root) })
    }

    private fun settingRow(
        glyph: String,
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
        ).apply { bottomMargin = dp(10) }
        addView(GlassUi.iconTile(this@EdgeSidebarSettingsActivity, glyph, sizeDp = 40, glyphDp = 22))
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

    private fun edgeLabel() =
        if (EdgeSidebarPrefs.edge(this) == EdgeSidebarPrefs.EDGE_LEFT) "mép trái" else "mép phải"

    // ------------------------------------------------------------- row 1

    private fun showPositionSheet() {
        val sheet = GlassDialogs.sheet(this, "Vị trí nút", "Mép mở, kích thước và màu của dải kéo.", closeButton = true)
        val content = sheet.content
        content.addView(choiceRow(
            listOf("Mép trái", "Mép phải"),
            if (EdgeSidebarPrefs.edge(this) == EdgeSidebarPrefs.EDGE_LEFT) 0 else 1
        ) { index ->
            EdgeSidebarPrefs.setEdge(this, index)
            EdgeSidebarHost.sync(this)
            sheet.dismiss()
            render()
        })
        sheetSlider(content, "Kích thước (chiều dài dải)", "%d%%",
            EdgeSidebarPrefs.stripLengthPercent(this), 20, 100) {
            EdgeSidebarPrefs.setStripLengthPercent(this, it)
            EdgeSidebarHost.sync(this)
        }
        sheetSlider(content, "Độ dày vùng bắt chạm", "%d dp",
            EdgeSidebarPrefs.stripWidthDp(this), 16, 40) {
            EdgeSidebarPrefs.setStripWidthDp(this, it)
            EdgeSidebarHost.sync(this)
        }
        sheetSlider(content, "Khoảng cách ra khỏi mép", "%d dp",
            EdgeSidebarPrefs.stripGapDp(this), 0, 12) {
            EdgeSidebarPrefs.setStripGapDp(this, it)
            EdgeSidebarHost.sync(this)
        }
        colorRow(
            content,
            "Màu nền dải",
            AppPrefs.idleBarBackgroundColor(this),
            EdgeSidebarPrefs.restBackgroundOpacity(this)
        ) { updated, opacity ->
            AppPrefs.setIdleBarBackgroundColor(this, updated)
            EdgeSidebarPrefs.setRestBackgroundOpacity(this, opacity)
            EdgeSidebarHost.sync(this)
        }
        sheet.show()
    }

    // ------------------------------------------------------------- row 2

    private fun showRestSheet() {
        val sheet = GlassDialogs.sheet(
            this,
            "Chế độ nghỉ",
            "Sau một lúc không dùng, dải kéo mờ đi để không che màn hình.",
            closeButton = true
        )
        val content = sheet.content
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(label("Bật chế độ nghỉ", 14, GlassUi.TEXT_PRIMARY, true),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(GlassUi.switch(this@EdgeSidebarSettingsActivity, EdgeSidebarPrefs.restEnabled(this@EdgeSidebarSettingsActivity)) { enabled ->
                EdgeSidebarPrefs.setRestEnabled(this@EdgeSidebarSettingsActivity, enabled)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
                sheet.dismiss()
                render()
            })
        })
        sheetSlider(content, "Thời gian trước khi nghỉ", "%d giây",
            EdgeSidebarPrefs.restDelaySeconds(this), 2, 60) {
            EdgeSidebarPrefs.setRestDelaySeconds(this, it)
            EdgeSidebarHost.sync(this)
        }
        sheetSlider(content, "Độ mờ tổng của dải khi nghỉ", "%d%%",
            EdgeSidebarPrefs.restOpacity(this), 5, 100) {
            EdgeSidebarPrefs.setRestOpacity(this, it)
            EdgeSidebarHost.sync(this)
        }
        content.addView(sectionLabel("Độ trong suốt riêng"))
        sheetSlider(content, "Màu đường vạch", "%d%%",
            EdgeSidebarPrefs.restStripeOpacity(this), 0, 100) {
            EdgeSidebarPrefs.setRestStripeOpacity(this, it)
            EdgeSidebarHost.sync(this)
        }
        colorRow(content, "Màu đường vạch", AppPrefs.idleBarStripeColor(this), null) { updated, _ ->
            AppPrefs.setIdleBarStripeColor(this, updated)
            EdgeSidebarHost.sync(this)
        }
        sheetSlider(content, "Màu viền", "%d%%",
            EdgeSidebarPrefs.restBorderOpacity(this), 0, 100) {
            EdgeSidebarPrefs.setRestBorderOpacity(this, it)
            EdgeSidebarHost.sync(this)
        }
        colorRow(content, "Màu viền", AppPrefs.idleBarBorderColor(this), null) { updated, _ ->
            AppPrefs.setIdleBarBorderColor(this, updated)
            EdgeSidebarHost.sync(this)
        }
        sheetSlider(content, "Màu nền", "%d%%",
            EdgeSidebarPrefs.restBackgroundOpacity(this), 0, 100) {
            EdgeSidebarPrefs.setRestBackgroundOpacity(this, it)
            EdgeSidebarHost.sync(this)
        }
        sheet.show()
    }

    // ------------------------------------------------------------- row 3

    private fun showPanelSheet() {
        val sheet = GlassDialogs.sheet(
            this,
            "Khu vực bảng thanh bên",
            "Cùng kiểu với bảng tiện ích, gọn hơn cho một bảng kéo từ mép.",
            closeButton = true
        )
        val content = sheet.content
        sheetSlider(content, "Phạm vi bảng hiển thị (chiều rộng)", "%d%%",
            EdgeSidebarPrefs.panelWidthPercent(this), 45, 95) {
            EdgeSidebarPrefs.setPanelWidthPercent(this, it)
            EdgeSidebarHost.sync(this)
        }
        sheetSlider(content, "Bo góc bảng", "%d dp",
            EdgeSidebarPrefs.panelRadiusDp(this), 0, 40) {
            EdgeSidebarPrefs.setPanelRadiusDp(this, it)
            EdgeSidebarHost.sync(this)
        }
        colorRow(
            content,
            "Màu nền bảng",
            EdgeSidebarPrefs.panelColor(this),
            EdgeSidebarPrefs.panelOpacity(this)
        ) { updated, opacity ->
            EdgeSidebarPrefs.setPanelColor(this, updated)
            EdgeSidebarPrefs.setPanelOpacity(this, opacity)
            EdgeSidebarHost.sync(this)
        }
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
            addView(label("Hiệu ứng mờ", 14, GlassUi.TEXT_PRIMARY, true),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(GlassUi.switch(this@EdgeSidebarSettingsActivity, EdgeSidebarPrefs.blurEnabled(this@EdgeSidebarSettingsActivity)) { enabled ->
                EdgeSidebarPrefs.setBlurEnabled(this@EdgeSidebarSettingsActivity, enabled)
                EdgeSidebarHost.sync(this@EdgeSidebarSettingsActivity)
            })
        })
        addHint(content, "Làm mờ chỉ dùng hiệu ứng của hệ thống, không chụp màn hình, nên rất nhẹ pin.")
        sheetSlider(content, "Phạm vi mờ", "%d",
            EdgeSidebarPrefs.blurRadius(this), 0, 40) {
            EdgeSidebarPrefs.setBlurRadius(this, it)
            EdgeSidebarHost.sync(this)
        }
        addSwitchRow(content, "Hiện tên ứng dụng", EdgeSidebarPrefs.showLabels(this)) { enabled ->
            EdgeSidebarPrefs.setShowLabels(this, enabled)
            EdgeSidebarHost.sync(this)
        }
        addSwitchRow(content, "Hiện ô lối tắt (mở cài đặt thanh bên)", EdgeSidebarPrefs.showShortcuts(this)) { enabled ->
            EdgeSidebarPrefs.setShowShortcuts(this, enabled)
            EdgeSidebarHost.sync(this)
        }
        sheetSlider(content, "Tỉ lệ bảng", "%d%%",
            EdgeSidebarPrefs.scalePercent(this), 70, 140) {
            EdgeSidebarPrefs.setScalePercent(this, it)
            EdgeSidebarHost.sync(this)
        }
        content.addView(GlassUi.actionButton(this, "Mở cài đặt bảng tiện ích") {
            startActivity(
                Intent(this, WidgetPanelSettingsActivity::class.java)
                    .putExtra(WidgetPanelSettingsActivity.EXTRA_LANDSCAPE_LAYOUT, false)
            )
        })
        content.addView(GlassUi.actionButton(this, "Xoá bố cục tùy chỉnh của thanh bên") {
            EdgeSidebarPrefs.resetPages(this)
            EdgeSidebarHost.sync(this)
            sheet.dismiss()
        })
        sheet.show()
    }

    // ------------------------------------------------------------ helpers

    private fun choiceRow(
        labels: List<String>,
        selectedIndex: Int,
        onPick: (Int) -> Unit
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(8), 0, dp(6))
        labels.forEachIndexed { index, text ->
            addView(TextView(this@EdgeSidebarSettingsActivity).apply {
                this.text = text
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(if (index == selectedIndex) GlassUi.ACCENT else GlassUi.TEXT_SECONDARY)
                setTypeface(typeface, Typeface.BOLD)
                background = GlassUi.tabSurface(this@EdgeSidebarSettingsActivity, index == selectedIndex)
                isClickable = true
                isFocusable = true
                minimumHeight = dp(42)
                setOnClickListener { onPick(index) }
            }, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                if (index > 0) marginStart = dp(6)
            })
        }
    }

    private fun sheetSlider(
        parent: LinearLayout,
        title: String,
        valueFormat: String,
        initial: Int,
        minimum: Int,
        maximum: Int,
        onChanged: (Int) -> Unit
    ) {
        val value = label(valueFormat.format(initial), 13, GlassUi.ACCENT, true)
        parent.addView(label(title, 13, GlassUi.TEXT_SECONDARY).apply { setPadding(0, dp(8), 0, 0) })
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

    private fun addSwitchRow(
        parent: LinearLayout,
        title: String,
        checked: Boolean,
        onChanged: (Boolean) -> Unit
    ) {
        parent.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
            addView(label(title, 13, GlassUi.TEXT_SECONDARY),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(GlassUi.switch(this@EdgeSidebarSettingsActivity, checked, onChanged))
        })
    }

    private fun colorRow(
        parent: LinearLayout,
        title: String,
        initialColor: Int,
        initialOpacity: Int?,
        onChanged: (Int, Int) -> Unit
    ) {
        var current = initialColor
        var opacity = initialOpacity ?: 100
        val swatch = View(this).apply { background = swatchDrawable(current, opacity) }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GlassUi.fieldBackground(this@EdgeSidebarSettingsActivity, 14)
            minimumHeight = dp(46)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (initialOpacity == null) {
                    PanelColorPicker.show(this@EdgeSidebarSettingsActivity, current, title) { color ->
                        current = color
                        swatch.background = swatchDrawable(current, opacity)
                        onChanged(current, opacity)
                    }
                } else {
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
                            swatch.background = swatchDrawable(current, opacity)
                            onChanged(current, opacity)
                        }
                    ) { color ->
                        current = color
                        swatch.background = swatchDrawable(current, opacity)
                        onChanged(current, opacity)
                    }
                }
            }
        }
        row.addView(label(title, 13, GlassUi.TEXT_SECONDARY),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(swatch, LinearLayout.LayoutParams(dp(42), dp(32)).apply { marginStart = dp(10) })
        parent.addView(row, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) })
    }

    private fun swatchDrawable(color: Int, opacity: Int): GradientDrawable {
        val alpha = opacity.coerceIn(0, 100) * 255 / 100
        return GradientDrawable().apply {
            setColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)))
            cornerRadius = dp(9).toFloat()
            setStroke(dp(1), GlassUi.TEXT_SECONDARY)
        }
    }

    private fun sectionLabel(text: String): TextView =
        label(text, 13, GlassUi.TEXT_PRIMARY, true).apply { setPadding(0, dp(14), 0, dp(2)) }

    private fun hint(text: String): TextView =
        label(text, 12, GlassUi.TEXT_MUTED).apply { setPadding(0, dp(8), 0, 0) }

    private fun addHint(parent: LinearLayout, text: String) {
        parent.addView(hint(text))
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size.toFloat()
            setTextColor(color)
            includeFontPadding = false
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun dp(value: Int): Int = GlassUi.dp(this, value)
}
