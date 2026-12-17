package com.manh.panelsassistive

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku

class AdvancedSettingsActivity : Activity() {
    private var outsideTouchPage = false

    @Deprecated("Handles the in-page settings screen")
    override fun onBackPressed() {
        if (outsideTouchPage) {
            outsideTouchPage = false
            render()
        } else super.onBackPressed()
    }
    private val shizukuPermissionListener =
        Shizuku.OnRequestPermissionResultListener { _, _ -> runOnUiThread { render() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = GlassUi.PAGE_COLOR
        window.navigationBarColor = GlassUi.PAGE_COLOR
        try {
            Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        } catch (_: Throwable) {
        }
        render()
    }

    override fun onDestroy() {
        try {
            Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        syncAccessibilityFloatBall()
        render()
    }

    /** Keeps the selected level in line with the real Accessibility state. */
    private fun syncAccessibilityFloatBall() {
        val mode = AppPrefs.floatBallDisplayMode(this)
        if (mode == AppPrefs.FLOAT_BALL_DISPLAY_ACCESSIBILITY &&
            !AccessibilityActionService.isEnabled(this)
        ) {
            AppPrefs.setFloatBallDisplayMode(this, AppPrefs.FLOAT_BALL_DISPLAY_NORMAL)
            if (FloatBallService.running) FloatBallService.refreshOverlayLevel(this)
        } else if (mode == AppPrefs.FLOAT_BALL_DISPLAY_AUTO && FloatBallService.running) {
            FloatBallService.refreshOverlayLevel(this)
        }
    }

    private fun selectFloatBallDisplayMode(mode: String) {
        if (mode == AppPrefs.FLOAT_BALL_DISPLAY_NORMAL) {
            AppPrefs.setFloatBallDisplayMode(this, AppPrefs.FLOAT_BALL_DISPLAY_NORMAL)
            if (FloatBallService.running) FloatBallService.refreshOverlayLevel(this)
            render()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            AppPrefs.setFloatBallDisplayMode(this, AppPrefs.FLOAT_BALL_DISPLAY_NORMAL)
            render()
            Toast.makeText(this, R.string.overlay_permission_required, Toast.LENGTH_LONG).show()
            HideFromRecents.beginExternalResult()
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            return
        }
        if (mode == AppPrefs.FLOAT_BALL_DISPLAY_ACCESSIBILITY &&
            !AccessibilityActionService.isEnabled(this)
        ) {
            AppPrefs.setFloatBallDisplayMode(this, AppPrefs.FLOAT_BALL_DISPLAY_NORMAL)
            render()
            Toast.makeText(this, "Hãy bật Trợ năng cho Panels", Toast.LENGTH_LONG).show()
            HideFromRecents.beginExternalResult()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        AppPrefs.setFloatBallDisplayMode(this, mode)
        if (FloatBallService.running) FloatBallService.refreshOverlayLevel(this)
        else FloatBallService.start(this)
        render()
    }

    private fun exportBackup() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json")
            .putExtra(Intent.EXTRA_TITLE, "panels-assistive-settings.json")
        HideFromRecents.beginExternalResult()
        try {
            startActivityForResult(intent, REQUEST_EXPORT_SETTINGS)
        } catch (error: Exception) {
            HideFromRecents.endExternalResult()
            android.util.Log.e(TAG, "Unable to open the export picker", error)
            Toast.makeText(this, R.string.settings_file_error, Toast.LENGTH_LONG).show()
        }
    }

    private fun importBackup() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
            .putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("application/json", "text/plain", "application/octet-stream")
            )
        HideFromRecents.beginExternalResult()
        try {
            startActivityForResult(intent, REQUEST_IMPORT_SETTINGS)
        } catch (error: Exception) {
            HideFromRecents.endExternalResult()
            android.util.Log.e(TAG, "Unable to open the import picker", error)
            Toast.makeText(this, R.string.settings_file_error, Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        HideFromRecents.endExternalResult()
        if (AppPrefs.handleRestoreResult(this, requestCode, resultCode)) return
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            REQUEST_EXPORT_SETTINGS -> try {
                val serialized = AppPrefs.exportSettings(this)
                if (serialized.isBlank()) throw java.io.IOException("Empty settings backup.")
                val output = contentResolver.openOutputStream(uri, "w")
                    ?: throw java.io.IOException("Unable to open the selected file.")
                output.use { it.write(serialized.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(this, R.string.settings_exported, Toast.LENGTH_SHORT).show()
            } catch (error: Exception) {
                android.util.Log.e(TAG, "Unable to export settings", error)
                Toast.makeText(this, R.string.settings_file_error, Toast.LENGTH_LONG).show()
            }
            REQUEST_IMPORT_SETTINGS -> try {
                val input = contentResolver.openInputStream(uri)
                    ?: throw java.io.IOException("Unable to open the selected file.")
                val serialized = input.bufferedReader(Charsets.UTF_8).use {
                    it.readText().removePrefix("\uFEFF").trim()
                }
                if (serialized.isBlank()) throw java.io.IOException("Empty settings backup.")
                AppPrefs.importSettings(this, serialized)
                if (AppPrefs.floatBallEnabled(this)) {
                    if (Settings.canDrawOverlays(this)) {
                        FloatBallService.start(this)
                    } else {
                        AppPrefs.setPendingOverlayEnable(this, true)
                        startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName")
                            )
                        )
                    }
                } else {
                    FloatBallService.stop(this)
                }
                Toast.makeText(this, R.string.settings_imported, Toast.LENGTH_SHORT).show()
                render()
                AppPrefs.restoreWidgets(this)
            } catch (error: Exception) {
                android.util.Log.e(TAG, "Unable to import settings", error)
                Toast.makeText(this, R.string.settings_file_error, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(28))
            background = GlassUi.pageBackground()
        }
        root.addView(GlassUi.backBar(this) {
            if (outsideTouchPage) {
                outsideTouchPage = false
                render()
            } else finish()
        })
        if (outsideTouchPage) {
            root.addView(GlassUi.pageHeader(this, "Khi chạm ngoài bảng", "Chọn cách xử lý riêng cho từng bảng."))
            root.addView(outsideTouchCard())
        } else {
            root.addView(GlassUi.pageHeader(
                this,
                getString(R.string.advanced_settings_title),
                "Lối tắt hệ thống, ô cài đặt nhanh, sao lưu và trạng thái dự án."
            ))
            root.addView(shortcutsCard())
            root.addView(recentsCard())
            root.addView(outsideTouchEntryCard())
            root.addView(freeformCard())
            root.addView(accessibilityBallCard())
            root.addView(tilesCard())
            root.addView(widgetPromptCard())
            root.addView(backupCard())
            root.addView(statusCard())
        }
        GlassUi.setPageContent(this, ScrollView(this).apply { addView(root) })
    }

    private fun shortcutsCard(): LinearLayout = GlassUi.glassCard(this).apply {
        val activity = this@AdvancedSettingsActivity
        addView(cardHeader("settings-2", "Lối tắt nâng cao"))
        addView(label(
            "Mở nhanh các màn hình hệ thống: mục cài đặt ẩn, tiết kiệm pin, " +
                "tùy chọn nhà phát triển và thông tin ứng dụng.",
            13,
            GlassUi.TEXT_SECONDARY
        ).apply { setPadding(0, dp(8), 0, dp(4)) })
        addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(2))
            isClickable = true
            isFocusable = true
            addView(label("Mở lối tắt nâng cao", 14, GlassUi.TEXT_PRIMARY),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(LucideGlyphView(activity, "chevron-right", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(18), dp(18)))
            setOnClickListener {
                startActivity(Intent(activity, AdvancedShortcutsActivity::class.java))
            }
        })
    }

    private fun recentsCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("eye-off", "Ứng dụng"))
        addView(GlassUi.switch(
            this@AdvancedSettingsActivity,
            AppPrefs.hideFromRecents(this@AdvancedSettingsActivity)
        ) { enabled ->
            AppPrefs.setHideFromRecents(this@AdvancedSettingsActivity, enabled)
        }.apply {
            text = "Tự động ẩn khỏi màn hình gần đây"
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addView(label(
            "Khi rời ứng dụng, tác vụ được đóng và xoá khỏi danh sách ứng dụng gần đây.",
            12,
            GlassUi.TEXT_MUTED
        ).apply { setPadding(0, dp(6), 0, 0) })
    }

    private fun outsideTouchEntryCard(): LinearLayout = GlassUi.glassCard(this).apply {
        val activity = this@AdvancedSettingsActivity
        addView(cardHeader("pointer", "Khi chạm ngoài bảng"))
        addView(label("Cài cách đóng và thao tác ngoài cho từng bảng.", 13, GlassUi.TEXT_SECONDARY)
            .apply { setPadding(0, dp(8), 0, dp(4)) })
        addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(2))
            isClickable = true
            isFocusable = true
            addView(label("Mở cài đặt", 14, GlassUi.TEXT_PRIMARY),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(LucideGlyphView(activity, "chevron-right", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(18), dp(18)))
            setOnClickListener { outsideTouchPage = true; render() }
        })
    }

    private fun outsideTouchCard(): LinearLayout = GlassUi.glassCard(this).apply {
        val activity = this@AdvancedSettingsActivity
        val choices = listOf(
            Triple(
                AppPrefs.OUTSIDE_PANEL_DIRECT,
                "Chạm ngoài để thao tác ngay",
                "Giữ hành vi hiện tại: bảng đóng và thao tác được chuyển xuống ứng dụng bên dưới."
            ),
            Triple(
                AppPrefs.OUTSIDE_PANEL_CLOSE_FIRST,
                "Đóng bảng trước",
                "Lần chạm hoặc vuốt ngoài chỉ đóng bảng. Cần chạm lần nữa để thao tác với ứng dụng."
            ),
            Triple(
                AppPrefs.OUTSIDE_PANEL_CLOSE_ON_BALL,
                "Đóng bằng nút bóng nổi",
                "Chạm ngoài không đóng bảng; nhấn nút O/X trên bóng nổi để đóng."
            )
        )
        listOf(
            "widgets" to "Bảng tiện ích",
            "expansion" to "Bảng mở rộng",
            "radial" to "Menu vòng cung"
        ).forEach { (target, title) ->
            val enabled = AppPrefs.outsidePanelAppliesTo(activity, target)
            addView(GlassUi.switch(activity, enabled) { value ->
                AppPrefs.setOutsidePanelAppliesTo(activity, target, value)
                render()
            }.apply { text = title; setTextColor(GlassUi.TEXT_PRIMARY) })
            if (enabled) {
                val selected = AppPrefs.outsidePanelAction(activity, target)
                choices.forEach { (value, choiceTitle, description) ->
                    val active = selected == value
                    addView(LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(8), dp(8), dp(4), dp(8))
                        isClickable = true
                        isFocusable = true
                        addView(TextView(activity).apply {
                            text = if (active) "●" else "○"
                            textSize = 18f
                            gravity = Gravity.CENTER
                            setTextColor(if (active) GlassUi.ACCENT else GlassUi.TEXT_MUTED)
                        }, LinearLayout.LayoutParams(dp(28), dp(28)))
                        val copy = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(8), 0, 0, 0)
                            addView(label(choiceTitle, 13, GlassUi.TEXT_PRIMARY, bold = active))
                            addView(label(description, 11, GlassUi.TEXT_MUTED).apply { setPadding(0, dp(2), 0, 0) })
                        }
                        addView(copy, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                        setOnClickListener { AppPrefs.setOutsidePanelAction(activity, target, value); render() }
                    }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
                }
            }
        }
    }

    private fun freeformCard(): LinearLayout = GlassUi.glassCard(this).apply {
        val activity = this@AdvancedSettingsActivity
        addView(cardHeader("app-window", "Cửa sổ tự do"))
        addView(label(
            "Mở app trên bảng tiện ích/bảng mở rộng/menu vòng cung trong cửa sổ nổi. Bật là áp dụng ngay. " +
                "Cửa sổ tự do cho app của thao tác được bật riêng trong Thao tác và cử chỉ.",
            13,
            GlassUi.TEXT_SECONDARY
        ).apply { setPadding(0, dp(8), 0, dp(6)) })
        addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(label("Bật cửa sổ tự do cho bảng", 14, GlassUi.TEXT_PRIMARY),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(GlassUi.switch(activity, AppPrefs.freeformApps(activity)) { on ->
                AppPrefs.setFreeformApps(activity, on)
                if (on) {
                    if (AppPrefs.freeformPolicy(activity) == FloatingApps.Policy.ALWAYS_FULLSCREEN.id) {
                        AppPrefs.setFreeformPolicy(activity, FloatingApps.Policy.ALWAYS_FREE_WINDOW.id)
                    }
                    FloatingApps.enableFreeformSupport()
                    if (FloatingApps.shizukuInstalled(activity) && !FloatingApps.shizukuReady()) {
                        FloatingApps.requestShizukuPermission(activity)
                    }
                }
                render()
            })
        })
        addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(4))
            isClickable = true
            isFocusable = true
            addView(label("Cài đặt cửa sổ tự do", 14, GlassUi.TEXT_PRIMARY),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(LucideGlyphView(activity, "chevron-right", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(18), dp(18)))
            setOnClickListener {
                startActivity(Intent(activity, FreeformSettingsActivity::class.java))
            }
        })
    }

    private fun accessibilityBallCard(): LinearLayout = GlassUi.glassCard(this).apply {
        val activity = this@AdvancedSettingsActivity
        addView(cardHeader("accessibility", "Mức hiển thị bóng nổi"))
        addView(label(
            "Chọn mức hiển thị cho bóng nổi. Mức Trợ năng hiển thị trên cả màn hình khoá, " +
                "thông báo và cài đặt.",
            13,
            GlassUi.TEXT_SECONDARY
        ).apply { setPadding(0, dp(8), 0, dp(6)) })
        val selected = AppPrefs.floatBallDisplayMode(activity)
        val choices = listOf(
            Triple(
                AppPrefs.FLOAT_BALL_DISPLAY_NORMAL,
                "Chỉ hiển thị trên ứng dụng khác",
                "Mặc định. Bóng nổi dùng quyền hiển thị trên ứng dụng khác, không cần Trợ năng."
            ),
            Triple(
                AppPrefs.FLOAT_BALL_DISPLAY_ACCESSIBILITY,
                "Dùng Trợ năng",
                "Kiểm tra và mở cài đặt Trợ năng nếu chưa bật. Khi Trợ năng tắt, tự về lựa chọn 1."
            ),
            Triple(
                AppPrefs.FLOAT_BALL_DISPLAY_AUTO,
                "Tự động theo Trợ năng",
                "Tự dùng mức Trợ năng khi Trợ năng bật và về mức thường khi Trợ năng tắt, không cần chọn lại."
            )
        )
        choices.forEach { (mode, title, description) ->
            val active = selected == mode
            addView(LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(8), dp(4), dp(8))
                isClickable = true
                isFocusable = true
                addView(TextView(activity).apply {
                    text = if (active) "●" else "○"
                    textSize = 18f
                    gravity = Gravity.CENTER
                    setTextColor(if (active) GlassUi.ACCENT else GlassUi.TEXT_MUTED)
                }, LinearLayout.LayoutParams(dp(28), dp(28)))
                val copy = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(8), 0, 0, 0)
                    addView(label(title, 13, GlassUi.TEXT_PRIMARY, bold = active))
                    addView(label(description, 11, GlassUi.TEXT_MUTED).apply { setPadding(0, dp(2), 0, 0) })
                }
                addView(copy, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                setOnClickListener { selectFloatBallDisplayMode(mode) }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun tilesCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("layout-grid", getString(R.string.quick_settings_section)))
        addView(label(getString(R.string.quick_settings_description), 13, GlassUi.TEXT_SECONDARY).apply {
            setPadding(0, dp(8), 0, dp(4))
        })
        addView(GlassUi.actionRow(
            this@AdvancedSettingsActivity,
            getString(R.string.add_panels_tile),
            getString(R.string.add_accessibility_tile),
            onFirst = {
                QuickSettingsTiles.requestAdd(this@AdvancedSettingsActivity, accessibilityTile = false)
            },
            onSecond = {
                QuickSettingsTiles.requestAdd(this@AdvancedSettingsActivity, accessibilityTile = true)
            }
        ))
    }

    /** Re-enables the short "Add this widget?" question after it was skipped. */
    private fun widgetPromptCard(): LinearLayout = GlassUi.glassCard(this).apply {
        val activity = this@AdvancedSettingsActivity
        addView(cardHeader("layout-grid", "Widget màn hình chính"))
        addView(label(
            "Hỏi một câu ngắn trước khi tạo widget và xin quyền hiển thị. " +
                "Tắt để lần sau bấm Thêm là tạo và cho phép luôn.",
            13,
            GlassUi.TEXT_SECONDARY
        ).apply { setPadding(0, dp(8), 0, dp(6)) })
        addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(label("Hỏi trước khi thêm tiện ích", 14, GlassUi.TEXT_PRIMARY),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(GlassUi.switch(activity, AppPrefs.widgetConfirmEnabled(activity)) { on ->
                AppPrefs.setWidgetConfirmEnabled(activity, on)
            })
        })
    }

    private fun backupCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("download", getString(R.string.settings_backup_section)))
        addView(GlassUi.actionRow(
            this@AdvancedSettingsActivity,
            getString(R.string.export_settings),
            getString(R.string.import_settings),
            prominentFirst = true,
            onFirst = { exportBackup() },
            onSecond = {
                GlassDialogs.confirm(
                    this@AdvancedSettingsActivity,
                    getString(R.string.import_settings),
                    getString(R.string.import_settings_confirmation)
                ) { importBackup() }
            }
        ))
    }

    private fun statusCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("info", getString(R.string.project_status_section)))
        addView(label(getString(R.string.implemented_title), 15, GlassUi.TEXT_PRIMARY, true).apply {
            setPadding(0, dp(8), 0, 0)
        })
        addView(label(getString(R.string.implemented_description), 13, GlassUi.TEXT_SECONDARY).apply {
            setPadding(0, dp(4), 0, 0)
        })
    }

    private fun cardHeader(icon: String, title: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(GlassUi.iconTile(this@AdvancedSettingsActivity, icon, sizeDp = 36, glyphDp = 20))
            addView(
                GlassUi.cardTitle(this@AdvancedSettingsActivity, title).apply {
                    setPadding(dp(12), 0, 0, 0)
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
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

    private companion object {
        private const val TAG = "AdvancedSettingsActivity"
        private const val REQUEST_EXPORT_SETTINGS = 45
        private const val REQUEST_IMPORT_SETTINGS = 46
    }
}
