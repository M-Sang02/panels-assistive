package com.manh.panelsassistive

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.Editable
import android.text.InputFilter
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.io.FileOutputStream

/**
 * The one Icon và tên control group of the app.
 *
 * The shortcut creator and the per-tile icon editor both build this class, so
 * the two screens always show the same controls and write the same override
 * format: the preview row, the name field, the corner slider (default 25%,
 * max 100%) and the "Áp dụng kiểu của gói icon" switch. A pack icon hides the
 * slider and the switch, because it is used exactly as the pack draws it.
 *
 * The group never rebuilds itself: a source change only shows or hides rows,
 * so the typed name and the open sheet stay in place.
 */
class ItemLookEditor(
    private val activity: Activity,
    private val nameTitle: String,
    private val defaultIcon: () -> Bitmap?,
    initialRadius: Int = DEFAULT_RADIUS,
    initialPackStyled: Boolean = false
) {
    var source = SOURCE_DEFAULT
    var radius = initialRadius.coerceIn(0, 100)
    var packStyled = initialPackStyled
    var packPackageName = ""
    var packDrawable = ""
    var photo: Bitmap? = null
    var photoPath: String? = null
    var nameField: EditText? = null

    /** Plate behind the icon: colour and alpha together. Off by default. */
    var backgroundEnabled = false
    var backgroundColor = GlassUi.ACCENT
    var backgroundOpacity = 100

    /** Icon colour on the plate: 0 auto, 1 white, 2 black. */
    var glyphTint = 0

    /**
     * Draws a plate for an action icon: the plate takes the colour and the
     * glyph takes the chosen colour, or stays readable. Null keeps the icon.
     */
    var plateRenderer: ((Int, Int) -> Bitmap?)? = null

    private var backgroundRow: View? = null
    private var paletteBlock: View? = null
    private var tintChips: List<Pair<Int, View>> = emptyList()

    /** Used for the saved photo file, so each target keeps its own photo. */
    var storageKey: String = "shared"

    private var preview: ImageView? = null
    private var caption: TextView? = null
    private var sliderBlock: View? = null
    private var sliderValue: TextView? = null
    private var sliderBar: SeekBar? = null
    private var styleRow: View? = null
    private var initialName: String = ""

    fun setInitialName(text: String) {
        initialName = text
    }

    /** Puts a saved override back into the controls before [build]. */
    fun adoptOverride(value: String?) {
        if (value.isNullOrBlank()) return
        when {
            value.startsWith("IMG|") -> {
                val parts = value.split('|', limit = 4)
                parts.getOrNull(1)?.let { path ->
                    photoPath = path
                    photo = runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                }
                radius = (parts.getOrNull(2)?.toIntOrNull() ?: DEFAULT_RADIUS).coerceIn(0, 100)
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
                radius = (parts.getOrNull(1)?.toIntOrNull() ?: DEFAULT_RADIUS).coerceIn(0, 100)
                packStyled = parts.getOrNull(2) == "1"
                IconPacks.plateColorOf(value)?.let { plate ->
                    backgroundEnabled = true
                    backgroundColor = plate
                    backgroundOpacity = (android.graphics.Color.alpha(plate) * 100 / 255)
                        .coerceIn(0, 100)
                }
                glyphTint = IconPacks.glyphTintOf(value)
            }
        }
    }

    /** Adds the controls to a sheet body. */
    fun build(content: LinearLayout) {
        val image = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Icon xem trước"
        }
        preview = image
        val sourceLabel = TextView(activity).apply {
            textSize = 11f
            setTextColor(GlassUi.TEXT_MUTED)
            setPadding(0, dp(2), 0, 0)
        }
        caption = sourceLabel
        content.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GlassUi.glassSurface(activity, 14)
            isClickable = true
            isFocusable = true
            addView(image, LinearLayout.LayoutParams(dp(52), dp(52)))
            addView(LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(8), 0)
                addView(TextView(activity).apply {
                    text = "Icon"
                    textSize = 14f
                    setTextColor(GlassUi.TEXT_PRIMARY)
                })
                addView(sourceLabel)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                LucideGlyphView(activity, "chevron-right", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(16), dp(16))
            )
            setOnClickListener { chooseSource() }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) })

        content.addView(TextView(activity).apply {
            text = nameTitle
            textSize = 14f
            setTextColor(GlassUi.TEXT_PRIMARY)
            setPadding(0, dp(12), 0, dp(6))
        })
        val name = EditText(activity).apply {
            setText(initialName)
            setSelection(text.length)
            setSingleLine(true)
            textSize = 14f
            setTextColor(GlassUi.TEXT_PRIMARY)
            setHintTextColor(GlassUi.TEXT_MUTED)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GlassUi.fieldBackground(activity, 14)
            filters = arrayOf<InputFilter>(InputFilter.LengthFilter(40))
        }
        nameField = name
        content.addView(name, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        // Corner slider: hidden for a pack icon, which already brings its shape.
        val radiusTitle = TextView(activity).apply {
            text = "Độ bo góc"
            textSize = 13f
            setTextColor(GlassUi.TEXT_SECONDARY)
            includeFontPadding = false
            setPadding(0, dp(12), 0, 0)
        }
        val radiusValue = TextView(activity).apply {
            text = "$radius%"
            textSize = 13f
            setTextColor(GlassUi.ACCENT)
            includeFontPadding = false
        }
        sliderValue = radiusValue
        val bar = GlassUi.slider(activity).apply {
            max = 100
            // One thin track in every sheet that hosts this group, so the
            // slider looks the same in the shortcut creator and in the panel.
            slimTrack()
            progress = radius
            GlassUi.setSliderValueRange(this, 0.0, 1.0, "%")
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    if (!fromUser) return
                    radius = progress
                    radiusValue.text = "$progress%"
                    updateControls()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        sliderBar = bar
        val sliderGroup = LinearLayout(activity).apply {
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
        val styleGroup = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(4), dp(8))
            addView(LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(activity).apply {
                    text = "Áp dụng kiểu của gói icon"
                    textSize = 14f
                    setTextColor(GlassUi.TEXT_PRIMARY)
                })
                addView(TextView(activity).apply {
                    text = "Dùng khung của gói cho icon chưa có trong gói."
                    textSize = 11f
                    setTextColor(GlassUi.TEXT_MUTED)
                    setPadding(0, dp(2), 0, 0)
                })
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val styleSwitch = GlassUi.switch(activity, packStyled) { enabled ->
                packStyled = enabled
                updateControls()
            }
            addView(styleSwitch)
            // The whole row is the switch, so a small thumb is easy to hit.
            isClickable = true
            isFocusable = true
            setOnClickListener { styleSwitch.isChecked = !styleSwitch.isChecked }
        }
        styleRow = styleGroup
        content.addView(styleGroup, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(4) })

        // Plate behind the icon: one switch, then the colour and the alpha.
        val bgSwitch = GlassUi.switch(activity, backgroundEnabled) { enabled ->
            backgroundEnabled = enabled
            updateControls()
        }
        val bgGroup = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(4), dp(8))
            addView(LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(activity).apply {
                    text = "Nền"
                    textSize = 14f
                    setTextColor(GlassUi.TEXT_PRIMARY)
                })
                addView(TextView(activity).apply {
                    text = "Màu nền riêng cho icon này."
                    textSize = 11f
                    setTextColor(GlassUi.TEXT_MUTED)
                    setPadding(0, dp(2), 0, 0)
                })
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(bgSwitch)
            isClickable = true
            isFocusable = true
            setOnClickListener { bgSwitch.isChecked = !bgSwitch.isChecked }
        }
        backgroundRow = bgGroup
        content.addView(bgGroup, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(4) })

        val palette = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            addView(GlassUi.paletteRow(
                activity,
                AppPrefs.panelPalette,
                backgroundColor,
                "Màu nền",
                opacityPercent = backgroundOpacity,
                opacityTitle = "Độ trong suốt",
                onOpacityChanged = { opacity ->
                    backgroundOpacity = opacity
                    updateControls()
                }
            ) { color ->
                backgroundColor = color
                updateControls()
            })
            addView(tintRow(), LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) })
        }
        paletteBlock = palette
        content.addView(palette, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(4) })

        updateControls()
    }

    /** Thin rounded track and small round thumb, shared by every host sheet. */
    private fun SeekBar.slimTrack() {
        val thickness = dp(6)
        val base = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = thickness / 2f
            setColor(android.graphics.Color.argb(72, 255, 255, 255))
        }
        val fill = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = thickness / 2f
            setColor(GlassUi.SLIDER_FILL)
        }
        progressDrawable = android.graphics.drawable.LayerDrawable(
            arrayOf(
                base,
                android.graphics.drawable.ClipDrawable(
                    fill,
                    Gravity.START,
                    android.graphics.drawable.ClipDrawable.HORIZONTAL
                )
            )
        ).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
        }
        maxHeight = dp(12)
        minimumHeight = dp(12)
        splitTrack = false
        thumb = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(GlassUi.SLIDER_COLOR)
            setSize(dp(18), dp(18))
        }
    }

    /** Refreshes the preview and the row visibility from the current state. */
    fun updateControls() {
        // A damaged pack resource must never crash the app that hosts the sheet.
        val bitmap = runCatching { previewBitmap() }.getOrNull()
        if (bitmap != null) preview?.setImageBitmap(bitmap)
        else preview?.setImageDrawable(activity.packageManager.defaultActivityIcon)
        caption?.text = when (source) {
            SOURCE_PACK -> "Icon từ gói · dùng nguyên gốc"
            SOURCE_IMAGE -> "Ảnh từ thư viện · bo $radius%"
            else -> if (packStyled && IconPacks.packHasStyle(activity)) {
                "Icon mặc định + kiểu gói"
            } else {
                "Icon mặc định · bo $radius%"
            }
        }
        val showShape = source != SOURCE_PACK
        sliderBlock?.visibility = if (showShape) View.VISIBLE else View.GONE
        // The plate belongs to the default icon only: a gallery picture keeps
        // its own pixels, so it has no background switch and no colour row.
        val showPlate = source == SOURCE_DEFAULT
        backgroundRow?.visibility = if (showPlate) View.VISIBLE else View.GONE
        paletteBlock?.visibility = if (showPlate && backgroundEnabled) {
            View.VISIBLE
        } else {
            View.GONE
        }
        styleRow?.visibility = if (showShape && IconPacks.packHasStyle(activity)) {
            View.VISIBLE
        } else {
            View.GONE
        }
        sliderValue?.text = "$radius%"
        sliderBar?.progress = radius
    }

    /** The finished icon: styled default, styled photo, or the pack icon as it is. */
    fun iconBitmap(sizePx: Int = PREVIEW_SIZE): Bitmap? =
        runCatching { previewBitmap(sizePx) }.getOrNull()

    private fun previewBitmap(sizePx: Int = PREVIEW_SIZE): Bitmap? {
        val base = when (source) {
            SOURCE_PACK -> return if (packPackageName.isEmpty() || packDrawable.isEmpty()) null
            else IconPacks.packIconBitmap(activity, packPackageName, packDrawable, sizePx)
            SOURCE_IMAGE -> photo
            else -> defaultIcon()
        } ?: return null
        val plate = if (backgroundEnabled) plateColor() else 0
        if (plate == 0) return IconPacks.styleBitmap(activity, base, radius, packStyled, sizePx)
        val shaped = plateRenderer?.invoke(plate, glyphTint)
            ?: IconPacks.plateWithIcon(base, plate, radius, sizePx, glyphTint)
        // The plate is the tile shape, so the pack frame still applies over it.
        return IconPacks.styleBitmap(activity, shaped, radius, packStyled, sizePx)
    }

    /** The plate colour with the alpha of the opacity slider. */
    private fun plateColor(): Int = android.graphics.Color.argb(
        backgroundOpacity.coerceIn(0, 100) * 255 / 100,
        android.graphics.Color.red(backgroundColor),
        android.graphics.Color.green(backgroundColor),
        android.graphics.Color.blue(backgroundColor)
    )

    /** Override value for the target, or null when the default look is enough. */
    fun iconOverride(): String? = when (source) {
        SOURCE_PACK ->
            if (packPackageName.isEmpty() || packDrawable.isEmpty()) null
            else "PACK|$packPackageName|$packDrawable"
        SOURCE_IMAGE -> photoPath?.let {
            "IMG|$it|$radius|" + if (packStyled) "1" else "0"
        }
        else -> if (radius == DEFAULT_RADIUS && !packStyled && !backgroundEnabled) null
        else IconPacks.roundOverride(
            radius,
            packStyled,
            if (backgroundEnabled) plateColor() else 0,
            glyphTint
        )
    }

    fun currentName(): String = nameField?.text?.toString()?.trim().orEmpty()

    /** True when this request belongs to the editor, so the caller stops handling it. */
    fun handleResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != REQUEST_IMAGE) return false
        if (resultCode != Activity.RESULT_OK) return true
        val uri = data?.data ?: return true
        val bitmap = decodeSquare(uri)
        if (bitmap == null) {
            Toast.makeText(activity, "Không đọc được ảnh", Toast.LENGTH_SHORT).show()
            return true
        }
        val file = IconPacks.imageOverridePath(activity, "item|" + storageKey)
        val saved = runCatching {
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }.isSuccess
        if (!saved) {
            Toast.makeText(activity, "Không lưu được ảnh", Toast.LENGTH_SHORT).show()
            return true
        }
        photo = bitmap
        photoPath = file.absolutePath
        source = SOURCE_IMAGE
        updateControls()
        return true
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
        GlassDialogs.show(activity, "Chọn icon", items) { item ->
            when (item.id) {
                SOURCE_IMAGE -> pickImage()
                SOURCE_PACK -> choosePack()
                else -> {
                    source = SOURCE_DEFAULT
                    packPackageName = ""
                    packDrawable = ""
                    updateControls()
                }
            }
        }
    }

    private fun pickImage() {
        val started = runCatching { ImagePicker.start(activity, REQUEST_IMAGE) }
            .getOrDefault(false)
        if (!started) {
            Toast.makeText(activity, "Không mở được trình chọn ảnh", Toast.LENGTH_SHORT).show()
        }
    }

    private fun decodeSquare(uri: Uri): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        activity.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / sample > 1080) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = activity.contentResolver.openInputStream(uri)?.use {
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
        val packs = IconPacks.installedPacks(activity)
        if (packs.isEmpty()) {
            Toast.makeText(activity, "Không tìm thấy gói icon nào được cài", Toast.LENGTH_SHORT)
                .show()
            return
        }
        val current = packPackageName.ifEmpty { AppPrefs.iconPackPackage(activity) }
        val items = packs.map { pack ->
            GlassDialogs.Item(
                id = pack.packageName,
                label = pack.label,
                caption = pack.packageName,
                iconPackage = pack.packageName,
                selected = pack.packageName == current
            )
        }
        GlassDialogs.show(activity, "Chọn gói icon", items) { item ->
            showPackIcons(item.id)
        }
    }

    private fun showPackIcons(packageName: String) {
        val all = IconPacks.packIconEntries(activity, packageName)
        if (all.isEmpty()) {
            Toast.makeText(activity, "Gói này không có danh sách icon", Toast.LENGTH_SHORT).show()
            return
        }
        val dialog = GlassDialogs.sheet(activity, "Chọn icon", "Gói $packageName")
        val search = GlassDialogs.searchField(activity, dialog.content)
        val listView = ListView(activity).apply {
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
            updateControls()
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
            val row = convertView as? LinearLayout ?: LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(2), dp(2), dp(2))
                addView(ImageView(activity), LinearLayout.LayoutParams(dp(40), dp(40)))
                addView(TextView(activity).apply {
                    textSize = 14f
                    setTextColor(GlassUi.TEXT_PRIMARY)
                    setPadding(dp(12), 0, 0, 0)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            }
            val (label, drawableName) = items[position]
            val image = row.getChildAt(0) as ImageView
            if (icons.size > 96) icons.clear()
            val icon = icons.getOrPut(drawableName) {
                IconPacks.packIconBitmap(activity, packageName, drawableName, dp(40))
            }
            if (icon != null) image.setImageBitmap(icon)
            else image.setImageDrawable(activity.packageManager.defaultActivityIcon)
            (row.getChildAt(1) as TextView).text = label
            row.setOnClickListener { onPick(drawableName) }
            return row
        }
    }

    /** Two icon colours under the background colour: white or black. */
    private fun tintRow(): LinearLayout {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GlassUi.fieldBackground(activity, 14)
            addView(TextView(activity).apply {
                text = "Màu icon"
                textSize = 13f
                setTextColor(GlassUi.TEXT_PRIMARY)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        tintChips = listOf(1, 2).map { tint ->
            val chip = View(activity).apply {
                contentDescription = if (tint == 1) "Icon trắng" else "Icon đen"
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    glyphTint = if (glyphTint == tint) 0 else tint
                    paintTintChips()
                    updateControls()
                }
            }
            row.addView(chip, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginStart = dp(10) })
            tint to chip
        }
        paintTintChips()
        return row
    }

    private fun paintTintChips() {
        tintChips.forEach { (tint, chip) ->
            val colour = if (tint == 1) android.graphics.Color.WHITE else android.graphics.Color.BLACK
            val chosen = tint == glyphTint
            chip.background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(colour)
                setStroke(
                    dp(if (chosen) 2 else 1),
                    if (chosen) GlassUi.ACCENT
                    else android.graphics.Color.argb(120, 255, 255, 255)
                )
            }
        }
    }

    private fun dp(value: Int): Int = GlassUi.dp(activity, value)

    companion object {
        const val SOURCE_DEFAULT = "default"
        const val SOURCE_IMAGE = "image"
        const val SOURCE_PACK = "pack"

        /** Request code for the gallery picker, shared by both callers. */
        const val REQUEST_IMAGE = 7501

        const val DEFAULT_RADIUS = 25
        private const val PREVIEW_SIZE = 192
        private const val PHOTO_SIZE = 512
    }
}
