package com.manh.panelsassistive

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.Toast

/**
 * Small sheet that changes the icon and the name of one tile.
 *
 * It edits a single panel tile (widget panel, side panel), one expansion
 * shortcut slot, or the default look of one app / shortcut / action inside one
 * panel kind. Every tile keeps its own copy, so two tiles with the same action
 * can look different. The controls come from [ItemLookEditor], the same group
 * the shortcut creator uses.
 */
class ItemIconActivity : Activity() {
    private var scope = PANEL_SCOPE_WIDGET
    private var landscape = false
    private var side = false
    private var panelId: String? = null
    private var instanceId: String? = null
    private var expansionSlot = -1

    private var itemType = PanelItemType.APP
    private var itemValue = ""
    private var baseLabel = ""
    private var iconOverride: String? = null
    private var labelOverride: String? = null

    private var sheet: GlassDialogs.Sheet? = null
    private var editor: ItemLookEditor? = null
    private var saved = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        val intent = intent
        scope = intent.getStringExtra(EXTRA_SCOPE) ?: PANEL_SCOPE_WIDGET
        landscape = intent.getBooleanExtra(EXTRA_LANDSCAPE, false)
        side = intent.getBooleanExtra(EXTRA_SIDE_PANEL, false)
        panelId = intent.getStringExtra(EXTRA_PANEL_ID)
        instanceId = intent.getStringExtra(EXTRA_INSTANCE_ID)
        expansionSlot = intent.getIntExtra(EXTRA_EXPANSION_SLOT, -1)
        itemType = intent.getStringExtra(EXTRA_TYPE) ?: PanelItemType.APP
        itemValue = intent.getStringExtra(EXTRA_VALUE).orEmpty()
        baseLabel = intent.getStringExtra(EXTRA_LABEL).orEmpty()
        loadTarget()
        openSheet()
    }

    override fun onDestroy() {
        super.onDestroy()
        // The panel stepped aside for this sheet; bring it back when the sheet
        // closes, even when the user leaves without saving.
        refreshPanel()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        editor?.handleResult(requestCode, resultCode, data)
    }

    /** Reads the current icon and name of the target, freshly from storage. */
    private fun loadTarget() {
        if (expansionSlot >= 0) {
            AppPrefs.expansionShortcuts(this).getOrNull(expansionSlot)?.let { shortcut ->
                itemType = shortcut.type
                itemValue = shortcut.value
                baseLabel = shortcut.label
                iconOverride = shortcut.iconOverride
                labelOverride = shortcut.labelOverride
            }
            return
        }
        val id = instanceId
        val page = panelId
        if (id != null && page != null) {
            AppPrefs.panelPages(this, landscape, side)
                .firstOrNull { it.id == page }
                ?.items
                ?.firstOrNull { it.instanceId == id }
                ?.let { item ->
                    itemType = item.type
                    itemValue = item.value
                    baseLabel = item.label
                    iconOverride = item.iconOverride
                    labelOverride = item.labelOverride
                }
            return
        }
        // No tile: this edits the default look inside one panel kind.
        iconOverride = AppPrefs.scopedIconOverride(this, scope, itemType, itemValue)
        labelOverride = AppPrefs.scopedLabelOverride(this, scope, itemType, itemValue)
    }

    private fun openSheet() {
        val dialog = GlassDialogs.sheet(
            this,
            "Icon và tên",
            if (baseLabel.isBlank()) "$itemScopeLabel · riêng cho mục này"
            else "$itemScopeLabel · $baseLabel"
        )
        sheet = dialog
        // The controls are taller than some screens; the scroller keeps the
        // corner slider and the pack-style switch reachable on every device.
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroller = MaxHeightScrollView(
            this,
            minOf((resources.displayMetrics.heightPixels * 0.6f).toInt(), dp(520))
        )
        scroller.addView(body, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        dialog.content.addView(scroller, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        val look = ItemLookEditor(
            this,
            "Tên",
            { defaultBitmap() },
            ItemLookEditor.DEFAULT_RADIUS,
            false
        )
        editor = look
        look.storageKey = storageKey()
        look.setInitialName(labelOverride?.takeIf { it.isNotBlank() } ?: baseLabel)
        look.adoptOverride(iconOverride)
        // An action keeps its glyph on the plate, so the plate colour can change
        // while the glyph flips to white or black to stay readable.
        if (itemType == PanelItemType.ACTION) {
            look.plateRenderer = { color, tint ->
                IconPacks.actionPlateBitmap(this, itemValue, color, 0, PREVIEW_SIZE, tint)
            }
        }
        look.build(body)

        dialog.content.addView(GlassUi.actionButton(
            this,
            "Khôi phục mặc định",
            prominent = false
        ) { restoreDefault() }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })

        dialog.content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(10))
            addView(
                GlassDialogs.roundButton(this@ItemIconActivity, "x", prominent = false) {
                    closeSheet()
                },
                LinearLayout.LayoutParams(0, dp(52), 1f)
            )
            addView(
                GlassDialogs.roundButton(this@ItemIconActivity, "check", prominent = true) {
                    save()
                },
                LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(10) }
            )
        })

        dialog.onDismiss = { if (!saved) finish() }
        dialog.show()
    }

    private fun closeSheet() {
        sheet?.onDismiss = null
        sheet?.dismiss()
        finish()
    }

    // --- Writing the result -------------------------------------------------

    private fun currentLabelOverride(): String? {
        val typed = editor?.currentName().orEmpty()
        if (typed.isEmpty()) return null
        return if (typed == baseLabel) null else typed
    }

    private fun save() {
        val look = editor ?: return
        write(look.iconOverride(), currentLabelOverride())
        saved = true
        refreshPanel()
        closeSheet()
    }

    private fun restoreDefault() {
        write(null, null)
        saved = true
        refreshPanel()
        closeSheet()
    }

    private fun write(icon: String?, label: String?) {
        when {
            expansionSlot >= 0 -> AppPrefs.updateExpansionShortcutOverride(
                this,
                expansionSlot,
                icon,
                label
            )
            instanceId != null && panelId != null -> AppPrefs.updatePanelItemOverride(
                this,
                landscape,
                side,
                panelId.orEmpty(),
                instanceId.orEmpty(),
                icon,
                label
            )
            else -> {
                AppPrefs.setScopedIconOverride(this, scope, itemType, itemValue, icon)
                AppPrefs.setScopedLabelOverride(this, scope, itemType, itemValue, label)
            }
        }
    }

    private fun refreshPanel() {
        if (!FloatBallService.running) return
        runCatching {
            startService(Intent(this, FloatBallService::class.java).apply {
                action = FloatBallService.ACTION_REFRESH_WIDGETS
            })
        }
    }

    // --- Default icon -------------------------------------------------------

    /** The tile's own icon before the corner slider and the pack frame. */
    private fun defaultBitmap(): Bitmap? {
        return try {
            if (itemType == PanelItemType.ACTION) return actionPlate()
            val original: Drawable = when (itemType) {
                PanelItemType.APP -> ComponentName.unflattenFromString(itemValue)
                    ?.let { packageManager.getActivityIcon(it) }
                PanelItemType.SHORTCUT -> LauncherShortcut.shortcutIcon(this, itemValue)
                else -> null
            } ?: packageManager.defaultActivityIcon
            val resolved = IconPacks.resolve(this, itemType, itemValue, original, PREVIEW_SIZE)
                ?: original
            val out = Bitmap.createBitmap(PREVIEW_SIZE, PREVIEW_SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            resolved.setBounds(0, 0, PREVIEW_SIZE, PREVIEW_SIZE)
            resolved.draw(canvas)
            out
        } catch (_: Exception) {
            null
        }
    }

    /** Accent plate + action glyph, the same default the panel draws. */
    private fun actionPlate(): Bitmap {
        val size = PREVIEW_SIZE
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bounds = android.graphics.RectF(0f, 0f, size.toFloat(), size.toFloat())
        canvas.drawRect(bounds, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(
                0f, 0f, 0f, size.toFloat(),
                GlassUi.ACCENT_STRONG,
                GlassUi.ACCENT,
                android.graphics.Shader.TileMode.CLAMP
            )
        })
        val glyph = LucideGlyphs.glyph(this, ActionGlyphView.iconFor(itemValue))
        if (glyph.isNotEmpty()) {
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                typeface = LucideGlyphs.typeface(this@ItemIconActivity)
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
        return bitmap
    }

    private fun storageKey(): String = when {
        expansionSlot >= 0 -> "$scope|exp|$expansionSlot|$itemType|$itemValue"
        instanceId != null -> "$scope|tile|$instanceId"
        else -> "$scope|$itemType|$itemValue"
    }

    private val itemScopeLabel: String
        get() = when (scope) {
            PANEL_SCOPE_SIDE -> "Bảng thanh bên"
            PANEL_SCOPE_EXPANSION -> "Bảng mở rộng"
            else -> "Bảng tiện ích"
        }

    private fun dp(value: Int): Int = GlassUi.dp(this, value)

    /** Scroll view that never grows past a share of the screen. */
    private class MaxHeightScrollView(
        context: android.content.Context,
        private val maxHeight: Int
    ) : android.widget.ScrollView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(
                widthMeasureSpec,
                android.view.View.MeasureSpec.makeMeasureSpec(
                    maxHeight,
                    android.view.View.MeasureSpec.AT_MOST
                )
            )
        }
    }

    companion object {
        const val EXTRA_SCOPE = "com.manh.panelsassistive.extra.ICON_SCOPE"
        const val EXTRA_LANDSCAPE = "com.manh.panelsassistive.extra.ICON_LANDSCAPE"
        const val EXTRA_SIDE_PANEL = "com.manh.panelsassistive.extra.ICON_SIDE_PANEL"
        const val EXTRA_PANEL_ID = "com.manh.panelsassistive.extra.ICON_PANEL_ID"
        const val EXTRA_INSTANCE_ID = "com.manh.panelsassistive.extra.ICON_INSTANCE_ID"
        const val EXTRA_EXPANSION_SLOT = "com.manh.panelsassistive.extra.ICON_EXPANSION_SLOT"
        const val EXTRA_TYPE = "com.manh.panelsassistive.extra.ICON_TYPE"
        const val EXTRA_VALUE = "com.manh.panelsassistive.extra.ICON_VALUE"
        const val EXTRA_LABEL = "com.manh.panelsassistive.extra.ICON_LABEL"

        private const val PREVIEW_SIZE = 192
    }
}
