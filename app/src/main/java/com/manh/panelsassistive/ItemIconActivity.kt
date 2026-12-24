package com.manh.panelsassistive

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.io.FileOutputStream

/**
 * Small sheet that changes the icon and the name of one tile.
 *
 * It edits a single panel tile (widget panel, side panel), one expansion
 * shortcut slot, or the default look of one app / shortcut / action inside one
 * panel kind. Every tile keeps its own copy, so two tiles with the same action
 * can look different.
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

    private var source = SOURCE_DEFAULT
    private var photo: Bitmap? = null
    private var photoPath: String? = null
    private var packPackageName: String = ""
    private var packDrawable: String = ""
    private var radius = DEFAULT_RADIUS
    private var packStyled = false

    private var sheet: GlassDialogs.Sheet? = null
    private var preview: ImageView? = null
    private var sourceLabel: TextView? = null
    private var nameField: EditText? = null
    private var sliderBlock: View? = null
    private var sliderLabel: TextView? = null
    private var styleRow: View? = null
    private var pendingName: String? = null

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
        adoptOverride()
        openSheet()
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

    /** Puts a saved override back into the controls so editing starts from it. */
    private fun adoptOverride() {
        val value = iconOverride ?: return
        when {
            value.startsWith("IMG|") -> {
                val parts = value.split('|', limit = 4)
                parts.getOrNull(1)?.let { path ->
                    photoPath = path
                    photo = runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                }
                radius = parts.getOrNull(2)?.toIntOrNull() ?: DEFAULT_RADIUS
                packStyled = parts.getOrNull(3) == "1"
                source = SOURCE_IMAGE
            }
            value.startsWith("PACK|") -> {
                val parts = value.split('|', limit = 3)
                packPackageName = parts.getOrNull(1).orEmpty()
                packDrawable = parts.getOrNull(2).orEmpty()
                source = SOURCE_PACK
            }
            value.startsWith(IconPacks.OVERRIDE_ROUND_PREFIX) -> {
                val parts = value.split('|')
                radius = parts.getOrNull(1)?.toIntOrNull() ?: DEFAULT_RADIUS
                packStyled = parts.getOrNull(2) == "1"
                source = SOURCE_DEFAULT
            }
        }
    }

    private fun openSheet() {
        val dialog = GlassDialogs.sheet(
            this,
            "Icon và tên",
            if (baseLabel.isBlank()) "$itemScopeLabel riêng cho mục này"
            else "$itemScopeLabel · ${baseLabel}"
        )
        sheet = dialog
        val content = dialog.content

        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Icon xem trước"
        }
        preview = image
        val caption = TextView(this).apply {
            textSize = 11f
            setTextColor(GlassUi.TEXT_MUTED)
            setPadding(0, dp(2), 0, 0)
        }
        sourceLabel = caption
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GlassUi.glassSurface(this@ItemIconActivity, 14)
            isClickable = true
            isFocusable = true
            addView(image, LinearLayout.LayoutParams(dp(56), dp(56)))
            addView(LinearLayout(this@ItemIconActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(8), 0)
                addView(TextView(this@ItemIconActivity).apply {
                    text = "Icon"
                    textSize = 14f
                    setTextColor(GlassUi.TEXT_PRIMARY)
                })
                addView(caption)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                LucideGlyphView(this@ItemIconActivity, "chevron-right", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(16), dp(16))
            )
            setOnClickListener { chooseSource() }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) })

        content.addView(TextView(this).apply {
            text = "Tên"
            textSize = 14f
            setTextColor(GlassUi.TEXT_PRIMARY)
            setPadding(0, dp(14), 0, dp(6))
        })
        val name = EditText(this).apply {
            setText(pendingName ?: labelOverride?.takeIf { it.isNotBlank() } ?: baseLabel)
            setSelection(text.length)
            setSingleLine(true)
            textSize = 14f
            setTextColor(GlassUi.TEXT_PRIMARY)
            setHintTextColor(GlassUi.TEXT_MUTED)
            hint = baseLabel
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GlassUi.fieldBackground(this@ItemIconActivity, 14)
            filters = arrayOf<InputFilter>(InputFilter.LengthFilter(40))
        }
        nameField = name
        content.addView(name, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        // Corner slider: hidden for a pack icon, which already brings its shape.
        val radiusTitle = TextView(this).apply {
            text = "Độ bo góc"
            textSize = 13f
            setTextColor(GlassUi.TEXT_SECONDARY)
            includeFontPadding = false
            setPadding(0, dp(12), 0, 0)
        }
        val radiusValue = TextView(this).apply {
            text = "$radius%"
            textSize = 13f
            setTextColor(GlassUi.ACCENT)
            includeFontPadding = false
        }
        sliderLabel = radiusValue
        val bar = GlassUi.slider(this).apply {
            max = 100
            progress = radius.coerceIn(0, 100)
            GlassUi.setSliderValueRange(this, 0.0, 1.0, "%")
            setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: android.widget.SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    if (!fromUser) return
                    radius = progress
                    radiusValue.text = "$progress%"
                    refreshPreview()
                }

                override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) = Unit
            })
        }
        val sliderGroup = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(radiusTitle)
            addView(radiusValue)
            addView(bar)
        }
        sliderBlock = sliderGroup
        content.addView(sliderGroup, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        // Pack frame switch: only when the chosen pack ships a frame.
        val styleGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
            addView(LinearLayout(this@ItemIconActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(this@ItemIconActivity).apply {
                    text = "Áp dụng kiểu của gói icon"
                    textSize = 14f
                    setTextColor(GlassUi.TEXT_PRIMARY)
                })
                addView(TextView(this@ItemIconActivity).apply {
                    text = "Dùng khung của gói cho icon chưa có trong gói."
                    textSize = 11f
                    setTextColor(GlassUi.TEXT_MUTED)
                    setPadding(0, dp(2), 0, 0)
                })
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(GlassUi.switch(this@ItemIconActivity, packStyled) { enabled ->
                packStyled = enabled
                refreshPreview()
            })
        }
        styleRow = styleGroup
        content.addView(styleGroup, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) })

        content.addView(GlassUi.actionButton(
            this,
            "Khôi phục mặc định",
            prominent = false
        ) { restoreDefault() }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })

        content.addView(LinearLayout(this).apply {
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

        refreshPreview()
        updateVisibility()
        dialog.onDismiss = { finish() }
        dialog.show()
    }

    private fun closeSheet() {
        sheet?.onDismiss = null
        sheet?.dismiss()
        finish()
    }

    /** Rebuilds the sheet, keeping the typed name. */
    private fun rebuildSheet() {
        pendingName = nameField?.text?.toString()
        sheet?.onDismiss = null
        sheet?.dismiss()
        openSheet()
    }

    private fun updateVisibility() {
        val showStyle = source != SOURCE_PACK
        sliderBlock?.visibility = if (showStyle) View.VISIBLE else View.GONE
        styleRow?.visibility = if (showStyle && IconPacks.packHasStyle(this)) {
            View.VISIBLE
        } else {
            View.GONE
        }
        sliderLabel?.text = "$radius%"
    }

    private fun refreshPreview() {
        val bitmap = previewBitmap()
        if (bitmap != null) preview?.setImageBitmap(bitmap)
        else preview?.setImageDrawable(packageManager.defaultActivityIcon)
        sourceLabel?.text = when (source) {
            SOURCE_PACK -> "Icon từ gói"
            SOURCE_IMAGE -> "Ảnh từ thư viện"
            else -> if (packStyled && IconPacks.packHasStyle(this)) {
                "Icon mặc định + khung gói"
            } else {
                "Icon mặc định · bo $radius%"
            }
        }
    }

    private fun chooseSource() {
        val items = listOf(
            GlassDialogs.Item(
                SOURCE_DEFAULT,
                "Icon mặc định",
                "Icon gốc, bo góc theo thanh trượt",
                glyph = "sparkles",
                selected = source == SOURCE_DEFAULT
            ),
            GlassDialogs.Item(
                SOURCE_IMAGE,
                "Thư viện ảnh",
                "Ảnh được cắt vuông 1:1",
                glyph = "image",
                selected = source == SOURCE_IMAGE
            ),
            GlassDialogs.Item(
                SOURCE_PACK,
                "Lấy từ gói icon",
                "Dùng thẳng icon trong gói đã cài",
                glyph = "layout-grid",
                selected = source == SOURCE_PACK
            )
        )
        GlassDialogs.show(this, "Icon cho mục này", items) { item ->
            when (item.id) {
                SOURCE_DEFAULT -> {
                    source = SOURCE_DEFAULT
                    packPackageName = ""
                    packDrawable = ""
                    rebuildSheet()
                }
                SOURCE_IMAGE -> pickImage()
                else -> choosePack()
            }
        }
    }

    private fun pickImage() {
        val started = runCatching { ImagePicker.start(this, REQUEST_IMAGE) }.getOrDefault(false)
        if (!started) Toast.makeText(this, "Không mở được trình chọn ảnh", Toast.LENGTH_SHORT).show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_IMAGE || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val bitmap = decodeSquare(uri)
        if (bitmap == null) {
            Toast.makeText(this, "Không đọc được ảnh", Toast.LENGTH_SHORT).show()
            return
        }
        val file = IconPacks.imageOverridePath(this, "item|" + storageKey())
        runCatching {
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }.onFailure {
            Toast.makeText(this, "Không lưu được ảnh", Toast.LENGTH_SHORT).show()
            return
        }
        photo = bitmap
        photoPath = file.absolutePath
        source = SOURCE_IMAGE
        rebuildSheet()
    }

    private fun decodeSquare(uri: Uri): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / sample > 1080) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return@runCatching null
        val side = minOf(decoded.width, decoded.height).coerceAtLeast(1)
        val cropped = Bitmap.createBitmap(
            decoded,
            (decoded.width - side) / 2,
            (decoded.height - side) / 2,
            side,
            side
        )
        Bitmap.createScaledBitmap(cropped, PHOTO_SIZE, PHOTO_SIZE, true)
    }.getOrNull()

    private fun choosePack() {
        val packs = IconPacks.installedPacks(this)
        if (packs.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy gói icon nào được cài", Toast.LENGTH_SHORT).show()
            return
        }
        val current = packPackageName.ifEmpty { AppPrefs.iconPackPackage(this) }
        val items = packs.map { pack ->
            GlassDialogs.Item(
                id = pack.packageName,
                label = pack.label,
                caption = pack.packageName,
                iconPackage = pack.packageName,
                selected = pack.packageName == current
            )
        }
        GlassDialogs.show(this, "Chọn gói icon", items, "Gói chứa biểu tượng bạn muốn dùng") { item ->
            showPackIcons(item.id)
        }
    }

    private fun showPackIcons(packageName: String) {
        val all = IconPacks.packIconEntries(this, packageName)
        if (all.isEmpty()) {
            Toast.makeText(this, "Gói này không có danh sách icon", Toast.LENGTH_SHORT).show()
            return
        }
        val dialog = GlassDialogs.sheet(this, "Chọn icon", "Gói $packageName")
        val search = GlassDialogs.searchField(this, dialog.content)
        val listView = ListView(this).apply {
            setBackgroundColor(0)
            divider = null
            dividerHeight = 0
            clipToPadding = false
        }
        dialog.content.addView(listView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(340)
        ).apply { topMargin = dp(6) })
        val rows = ArrayList(all)
        val adapter = PackAdapter(packageName, rows) { name ->
            packPackageName = packageName
            packDrawable = name
            source = SOURCE_PACK
            dialog.dismiss()
            rebuildSheet()
        }
        listView.adapter = adapter
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                rows.clear()
                val query = s?.toString().orEmpty()
                rows.addAll(all.filter { it.first.contains(query, ignoreCase = true) })
                adapter.notifyDataSetChanged()
            }
        })
        dialog.show()
    }

    // --- Writing the result -------------------------------------------------

    private fun currentIconOverride(): String? = when (source) {
        SOURCE_PACK ->
            if (packPackageName.isEmpty() || packDrawable.isEmpty()) null
            else "PACK|$packPackageName|$packDrawable"
        SOURCE_IMAGE -> photoPath?.let {
            "IMG|$it|$radius|" + if (packStyled) "1" else "0"
        }
        else -> if (radius == DEFAULT_RADIUS && !packStyled) null
        else IconPacks.roundOverride(radius, packStyled)
    }

    private fun currentLabelOverride(): String? {
        val typed = nameField?.text?.toString()?.trim().orEmpty()
        if (typed.isEmpty()) return null
        return if (typed == baseLabel) null else typed
    }

    private fun save() {
        val icon = currentIconOverride()
        val label = currentLabelOverride()
        write(icon, label)
        closeSheet()
        refreshPanel()
    }

    private fun restoreDefault() {
        write(null, null)
        closeSheet()
        refreshPanel()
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

    // --- Preview ------------------------------------------------------------

    /** The tile's own icon with the shared pack applied, as a flat bitmap. */
    private fun defaultBitmap(): Bitmap? {
        return try {
            if (itemType == PanelItemType.ACTION) {
                return actionPlate()
            }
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

    private fun previewBitmap(): Bitmap? = when (source) {
        SOURCE_PACK -> if (packPackageName.isEmpty() || packDrawable.isEmpty()) null
        else IconPacks.packIconBitmap(this, packPackageName, packDrawable, PREVIEW_SIZE)
        SOURCE_IMAGE -> photo?.let {
            IconPacks.styleBitmap(this, it, radius, packStyled, PREVIEW_SIZE)
        }
        else -> defaultBitmap()?.let {
            IconPacks.styleBitmap(this, it, radius, packStyled, PREVIEW_SIZE)
        }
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

    private inner class PackAdapter(
        private val packageName: String,
        private val items: List<Pair<String, String>>,
        private val onPick: (String) -> Unit
    ) : BaseAdapter() {
        private val icons = HashMap<String, Bitmap?>()

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): Any = items[position]
        override fun getItemId(position: Int): Long = items[position].second.hashCode().toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val row = convertView as? LinearLayout ?: LinearLayout(this@ItemIconActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(6), dp(6), dp(6), dp(6))
                addView(ImageView(this@ItemIconActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                })
                addView(TextView(this@ItemIconActivity).apply {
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
                IconPacks.packIconBitmap(this@ItemIconActivity, packageName, drawableName, dp(40))
            }
            if (icon != null) image.setImageBitmap(icon)
            else image.setImageDrawable(packageManager.defaultActivityIcon)
            (row.getChildAt(1) as TextView).text = label
            row.setOnClickListener { onPick(drawableName) }
            return row
        }
    }

    private fun dp(value: Int): Int = GlassUi.dp(this, value)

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

        private const val REQUEST_IMAGE = 7501
        private const val SOURCE_DEFAULT = "default"
        private const val SOURCE_IMAGE = "image"
        private const val SOURCE_PACK = "pack"
        private const val DEFAULT_RADIUS = 25
        private const val PREVIEW_SIZE = 192
        private const val PHOTO_SIZE = 512
    }
}
