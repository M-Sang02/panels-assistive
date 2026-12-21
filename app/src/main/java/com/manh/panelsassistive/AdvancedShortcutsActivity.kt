package com.manh.panelsassistive

import android.app.Activity
import android.content.ComponentName
import android.content.Context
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

/** Quick access to the system screens that are hard to reach in Settings. */
class AdvancedShortcutsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = GlassUi.PAGE_COLOR
        window.navigationBarColor = GlassUi.PAGE_COLOR
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(28))
            background = GlassUi.pageBackground()
        }
        root.addView(GlassUi.backBar(this) { finish() })
        root.addView(
            GlassUi.pageHeader(
                this,
                "Lối tắt nâng cao",
                "Mở nhanh các màn hình hệ thống ít dùng tới."
            )
        )
        root.addView(shortcutsCard())
        GlassUi.setPageContent(this, ScrollView(this).apply { addView(root) })
    }

    private fun shortcutsCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardHeader("settings-2", "Màn hình hệ thống"))
        AdvancedShortcuts.entries(this@AdvancedShortcutsActivity).forEach { entry ->
            addView(shortcutRow(entry.icon, entry.title, entry.subtitle) {
                if (!AdvancedShortcuts.open(this@AdvancedShortcutsActivity, entry.id)) {
                    toastFailure(entry.id)
                }
            })
        }
        addView(label(
            "Mục cài đặt ẩn mở thẳng màn hình System UI Tuner có sẵn trong hệ thống, " +
                "không cần cài thêm ứng dụng. Một số máy đã gỡ bỏ trang này.",
            12,
            GlassUi.TEXT_MUTED
        ).apply { setPadding(dp(2), dp(10), dp(2), 0) })
    }

    private fun shortcutRow(
        icon: String,
        title: String,
        subtitle: String,
        onClick: () -> Unit
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(12), dp(10), dp(12))
        background = GlassUi.glassSurface(this@AdvancedShortcutsActivity, 18)
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
        addView(GlassUi.iconTile(this@AdvancedShortcutsActivity, icon, sizeDp = 38, glyphDp = 20))
        addView(LinearLayout(this@AdvancedShortcutsActivity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
            addView(label(title, 15, GlassUi.TEXT_PRIMARY, true))
            addView(label(subtitle, 12, GlassUi.TEXT_MUTED).apply {
                setPadding(0, dp(3), 0, 0)
            })
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(
            LucideGlyphView(this@AdvancedShortcutsActivity, "chevron-right", GlassUi.TEXT_MUTED)
                .apply { alpha = 0.7f },
            LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginStart = dp(4) }
        )
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) }
    }

    private fun toastFailure(action: String) {
        val message = if (action == ActionDispatcher.ADVANCED_HIDDEN_SETTINGS) {
            "Máy này không còn màn hình cài đặt ẩn"
        } else {
            "Không mở được màn hình này trên thiết bị"
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun cardHeader(icon: String, title: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(GlassUi.iconTile(this@AdvancedShortcutsActivity, icon, sizeDp = 36, glyphDp = 20))
            addView(
                GlassUi.cardTitle(this@AdvancedShortcutsActivity, title).apply {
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
}

/** Opens the advanced system shortcuts from the screen or from an action. */
object AdvancedShortcuts {
    data class Entry(
        val id: String,
        val icon: String,
        val title: String,
        val subtitle: String
    )

    fun entries(context: Context): List<Entry> = listOf(
        Entry(
            ActionDispatcher.ADVANCED_ACCESSIBILITY,
            "accessibility",
            context.getString(R.string.advanced_shortcut_accessibility_title),
            context.getString(R.string.advanced_shortcut_accessibility_description)
        ),
        Entry(
            ActionDispatcher.ADVANCED_HIDDEN_SETTINGS,
            "sliders-horizontal",
            context.getString(R.string.advanced_shortcut_hidden_title),
            context.getString(R.string.advanced_shortcut_hidden_description)
        ),
        Entry(
            ActionDispatcher.ADVANCED_BATTERY_SAVER,
            "battery-charging",
            context.getString(R.string.advanced_shortcut_battery_title),
            context.getString(R.string.advanced_shortcut_battery_description)
        ),
        Entry(
            ActionDispatcher.ADVANCED_DEVELOPER_OPTIONS,
            "code",
            context.getString(R.string.advanced_shortcut_developer_title),
            context.getString(R.string.advanced_shortcut_developer_description)
        ),
        Entry(
            ActionDispatcher.ADVANCED_APP_INFO,
            "info",
            context.getString(R.string.advanced_shortcut_app_info_title),
            context.getString(R.string.advanced_shortcut_app_info_description)
        )
    )

    fun open(context: Context, action: String): Boolean {
        val intent = when (action) {
            ActionDispatcher.ADVANCED_ACCESSIBILITY ->
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            ActionDispatcher.ADVANCED_HIDDEN_SETTINGS ->
                Intent().setComponent(ComponentName(HIDDEN_SETTINGS_PACKAGE, HIDDEN_SETTINGS_COMPONENT))
            ActionDispatcher.ADVANCED_BATTERY_SAVER ->
                Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            ActionDispatcher.ADVANCED_DEVELOPER_OPTIONS ->
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            ActionDispatcher.ADVANCED_APP_INFO ->
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:${context.packageName}"))
            else -> return false
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (action != ActionDispatcher.ADVANCED_HIDDEN_SETTINGS &&
            intent.resolveActivity(context.packageManager) == null
        ) {
            return false
        }
        return try {
            HideFromRecents.beginExternalResult()
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            HideFromRecents.endExternalResult()
            false
        }
    }

    private const val HIDDEN_SETTINGS_PACKAGE = "com.android.systemui"
    private const val HIDDEN_SETTINGS_COMPONENT = "com.android.systemui.DemoMode"
}
