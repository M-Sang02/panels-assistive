package com.manh.panelsassistive

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class RecordingSettingsActivity : Activity() {
    private enum class Tab { AUDIO, SCREEN }

    private var tab = Tab.AUDIO

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = GlassUi.PAGE_COLOR
        window.navigationBarColor = GlassUi.PAGE_COLOR
        render()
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
            "Ghi âm nền nhanh và quay màn hình",
            "Hai chế độ dùng chung thanh điều khiển, thông báo và nút lưu."
        ))
        root.addView(tabRow())
        when (tab) {
            Tab.AUDIO -> {
                root.addView(sourcesCard())
                root.addView(controlsCard())
                root.addView(permissionCard())
            }
            Tab.SCREEN -> {
                root.addView(screenMicCard())
                root.addView(screenQualityCard())
                root.addView(screenControlsCard())
            }
        }
        GlassUi.setPageContent(this, ScrollView(this).apply { addView(root) })
    }

    private fun tabRow(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(12), 0, dp(2))
        addView(tabChip("Ghi âm nền nhanh", Tab.AUDIO),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { rightMargin = dp(6) })
        addView(tabChip("Quay màn hình", Tab.SCREEN),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { leftMargin = dp(6) })
    }

    private fun tabChip(text: String, value: Tab): TextView = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(if (tab == value) GlassUi.TEXT_PRIMARY else GlassUi.TEXT_SECONDARY)
        gravity = Gravity.CENTER
        setPadding(dp(6), dp(11), dp(6), dp(11))
        background = GlassUi.tabSurface(this@RecordingSettingsActivity, tab == value)
        isClickable = true
        isFocusable = true
        setOnClickListener {
            if (tab == value) return@setOnClickListener
            tab = value
            render()
        }
    }

    private fun sourcesCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("audio-lines", "Nguồn âm thanh"))
        addView(hint(getString(R.string.quick_recording_source_description)))
        val ctx = this@RecordingSettingsActivity
        var phoneRow: Pair<LinearLayout, LucideGlyphView>? = null
        var externalRow: Pair<LinearLayout, LucideGlyphView>? = null
        fun refresh() {
            val phone = AppPrefs.recordingPhoneSourceEnabled(ctx)
            val external = AppPrefs.recordingExternalSourceEnabled(ctx)
            phoneRow?.let { (row, check) ->
                row.background = GlassUi.tabSurface(ctx, phone)
                check.visibility = if (phone) View.VISIBLE else View.GONE
            }
            externalRow?.let { (row, check) ->
                row.background = GlassUi.tabSurface(ctx, external)
                check.visibility = if (external) View.VISIBLE else View.GONE
            }
        }
        fun toggleSource(phone: Boolean) {
            val enabled = if (phone) {
                AppPrefs.recordingPhoneSourceEnabled(ctx)
            } else {
                AppPrefs.recordingExternalSourceEnabled(ctx)
            }
            val otherEnabled = if (phone) {
                AppPrefs.recordingExternalSourceEnabled(ctx)
            } else {
                AppPrefs.recordingPhoneSourceEnabled(ctx)
            }
            // Keep at least one source active so the recorder still has input.
            if (enabled && !otherEnabled) return
            if (phone) {
                AppPrefs.setRecordingPhoneSourceEnabled(ctx, !enabled)
            } else {
                AppPrefs.setRecordingExternalSourceEnabled(ctx, !enabled)
            }
            refresh()
        }
        phoneRow = sourceRow(
            "smartphone",
            getString(R.string.recording_phone_source),
            "Micro tích hợp trên điện thoại."
        ) { toggleSource(true) }
        externalRow = sourceRow(
            "headphones",
            getString(R.string.recording_external_source),
            "Tai nghe hoặc micro ngoài được kết nối."
        ) { toggleSource(false) }
        addView(phoneRow!!.first)
        addView(externalRow!!.first)
        refresh()
    }

    private fun controlsCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("sliders-horizontal", getString(R.string.recording_control_labels)))
        addView(hint(getString(R.string.recording_control_labels_description)))
        addView(styledSwitch(
            "Hiện nhãn Pause/Stop",
            AppPrefs.recordingControlLabels(this@RecordingSettingsActivity)
        ) { checked ->
            AppPrefs.setRecordingControlLabels(this@RecordingSettingsActivity, checked)
            BackgroundRecordingService.refreshControls(this@RecordingSettingsActivity)
        })
        addView(GlassUi.actionButton(
            this@RecordingSettingsActivity,
            "Gán cử chỉ ghi âm nhanh"
        ) {
            startActivity(Intent(this@RecordingSettingsActivity, GestureSettingsActivity::class.java))
        })
        addView(GlassUi.actionButton(
            this@RecordingSettingsActivity,
            "Mở bản ghi đã lưu"
        ) {
            startActivity(Intent(this@RecordingSettingsActivity, RecordingPlaybackActivity::class.java).apply {
                action = RecordingPlaybackActivity.ACTION_SHOW_RECORDINGS
            })
        })
        addView(hint(getString(R.string.recording_drag_controls)))
    }

    private fun screenMicCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("mic", "Micro khi quay màn hình"))
        addView(hint("Chọn micro mặc định cho hộp thoại quay màn hình. Có thể bật cả hai."))
        val ctx = this@RecordingSettingsActivity
        var phoneRow: Pair<LinearLayout, LucideGlyphView>? = null
        var externalRow: Pair<LinearLayout, LucideGlyphView>? = null
        fun refresh() {
            val phone = AppPrefs.screenRecordingMicPhone(ctx)
            val external = AppPrefs.screenRecordingMicExternal(ctx)
            phoneRow?.let { (row, check) ->
                row.background = GlassUi.tabSurface(ctx, phone)
                check.visibility = if (phone) View.VISIBLE else View.GONE
            }
            externalRow?.let { (row, check) ->
                row.background = GlassUi.tabSurface(ctx, external)
                check.visibility = if (external) View.VISIBLE else View.GONE
            }
        }
        phoneRow = sourceRow(
            "smartphone",
            getString(R.string.recording_phone_source),
            "Bật sẵn trong hộp thoại quay màn hình."
        ) {
            AppPrefs.setScreenRecordingMicPhone(ctx, !AppPrefs.screenRecordingMicPhone(ctx))
            refresh()
        }
        externalRow = sourceRow(
            "headphones",
            getString(R.string.recording_external_source),
            "Tai nghe hoặc micro ngoài được kết nối."
        ) {
            AppPrefs.setScreenRecordingMicExternal(ctx, !AppPrefs.screenRecordingMicExternal(ctx))
            refresh()
        }
        addView(phoneRow!!.first)
        addView(externalRow!!.first)
        refresh()
    }

    private fun screenQualityCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("monitor", "Kích thước video"))
        addView(hint("Video luôn giữ đúng tỉ lệ màn hình. Bản nhỏ hơn có tệp nhẹ hơn."))
        val options = listOf(
            1920 to "Full HD (1920)",
            1280 to "HD (1280)",
            854 to "SD (854)",
            0 to "Theo màn hình"
        )
        val rows = mutableListOf<Pair<LinearLayout, LucideGlyphView>>()
        fun refresh() {
            val selected = AppPrefs.screenRecordingLongSide(this@RecordingSettingsActivity)
            options.forEachIndexed { index, (value, _) ->
                val (row, check) = rows[index]
                row.background = GlassUi.tabSurface(this@RecordingSettingsActivity, selected == value)
                check.visibility = if (selected == value) View.VISIBLE else View.GONE
            }
        }
        options.forEach { (value, title) ->
            val pair = sourceRow("video", title, if (value == 0) "Dùng đúng độ phân giải của máy." else "") {
                AppPrefs.setScreenRecordingLongSide(this@RecordingSettingsActivity, value)
                refresh()
            }
            rows.add(pair)
            addView(pair.first)
        }
        refresh()
    }

    private fun screenControlsCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("sliders-horizontal", "Thanh điều khiển và thông báo"))
        addView(hint(
            "Tạm dừng, lưu và mở bản ghi dùng chung thanh điều khiển với ghi âm nền nhanh."
        ))
        addView(styledSwitch(
            "Hiện nhãn Pause/Stop",
            AppPrefs.recordingControlLabels(this@RecordingSettingsActivity)
        ) { checked ->
            AppPrefs.setRecordingControlLabels(this@RecordingSettingsActivity, checked)
            BackgroundRecordingService.refreshControls(this@RecordingSettingsActivity)
        })
        addView(GlassUi.actionButton(
            this@RecordingSettingsActivity,
            "Quay màn hình ngay"
        ) { QuickScreenRecordActivity.launch(this@RecordingSettingsActivity) })
        val microphone = LucideGlyphView(
            this@RecordingSettingsActivity,
            if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) "check" else "mic-off",
            GlassUi.TEXT_SECONDARY
        )
        addView(LinearLayout(this@RecordingSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
            addView(microphone, LinearLayout.LayoutParams(dp(16), dp(16)))
            addView(label(
                if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                ) "Đã cấp quyền micro." else "Chưa cấp quyền micro. Hộp thoại sẽ hỏi lại.",
                12,
                GlassUi.TEXT_MUTED
            ).apply { setPadding(dp(8), 0, 0, 0) })
        })
        addView(hint("Video được lưu vào thư mục Movies/Panels Assistive."))
    }

    private fun permissionCard(): LinearLayout = GlassUi.glassCard(this).apply {
        val granted = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        addView(cardHeader(if (granted) "shield-check" else "mic-off", "Quyền ghi âm"))
        val statusRow = LinearLayout(this@RecordingSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(2))
        }
        statusRow.addView(LucideGlyphView(
            this@RecordingSettingsActivity,
            if (granted) "check" else "mic-off",
            if (granted) GlassUi.ACCENT else GlassUi.TEXT_SECONDARY
        ), LinearLayout.LayoutParams(dp(16), dp(16)))
        statusRow.addView(label(
            if (granted) "Đã cấp quyền micro." else "Chưa cấp quyền micro.",
            13,
            if (granted) GlassUi.ACCENT else GlassUi.TEXT_SECONDARY
        ).apply { setPadding(dp(8), 0, 0, 0) })
        addView(statusRow)
        if (!granted) {
            addView(GlassUi.actionButton(
                this@RecordingSettingsActivity,
                "Cấp quyền ghi âm",
                prominent = true
            ) { requestRecordingPermission() })
        }
    }

    private fun cardHeader(icon: String, title: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(GlassUi.iconTile(this@RecordingSettingsActivity, icon, sizeDp = 36, glyphDp = 20))
            addView(
                label(title, 16, GlassUi.TEXT_PRIMARY, true).apply { setPadding(dp(10), 0, 0, 0) },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
        }

    private fun sourceRow(
        icon: String,
        title: String,
        description: String,
        onClick: () -> Unit
    ): Pair<LinearLayout, LucideGlyphView> {
        val check = LucideGlyphView(this, "check", GlassUi.ACCENT)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            addView(
                LucideGlyphView(this@RecordingSettingsActivity, icon, GlassUi.TEXT_SECONDARY),
                LinearLayout.LayoutParams(dp(20), dp(20))
            )
            addView(LinearLayout(this@RecordingSettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), 0, dp(8), 0)
                addView(label(title, 14, GlassUi.TEXT_PRIMARY, true))
                if (description.isNotEmpty()) {
                    addView(label(description, 12, GlassUi.TEXT_MUTED).apply {
                        setPadding(0, dp(2), 0, 0)
                    })
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(check, LinearLayout.LayoutParams(dp(18), dp(18)))
        }
        row.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) }
        return row to check
    }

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

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_RECORDING_PERMISSION) render()
    }

    private fun styledSwitch(
        title: String,
        checked: Boolean,
        onChanged: (Boolean) -> Unit
    ) = GlassUi.switch(this, checked, onChanged).apply {
        text = title
        setTextColor(GlassUi.TEXT_PRIMARY)
        setPadding(0, dp(6), 0, dp(6))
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
        private const val REQUEST_RECORDING_PERMISSION = 301
    }
}
