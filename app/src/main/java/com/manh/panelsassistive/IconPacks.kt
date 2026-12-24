package com.manh.panelsassistive

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import org.xmlpull.v1.XmlPullParser
import java.io.File

/**
 * ADW/Nova icon packs: appfilter.xml (component -> drawable), drawable.xml
 * (name -> drawable) and the iconback/iconmask/iconupon mask set.
 */
object IconPacks {
    data class Pack(val packageName: String, val label: String)

    /**
     * Portion of one side that stays empty around the source icon once it is
     * placed on a pack frame. 0.16 keeps the icon at ~68% of the tile, inside
     * the 60–72% band that ADW/Nova packs expect; without it the launcher icon
     * was drawn edge to edge and the pack mask cut its outer details (sparkles,
     * corners, rims) away.
     */
    private const val ICON_INSET_RATIO = 0.16f

    private val THEME_ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.gau.go.launcherex.theme",
        "com.anddoes.launcher.THEME",
        "com.teslacoilsw.launcher.THEME",
        "com.smartlauncher.THEME"
    )

    private class PackData(
        val packageName: String,
        val resources: Resources,
        val appFilter: Map<String, String>,
        val packageIcons: Map<String, String>,
        val drawables: List<Pair<String, String>>,
        val back: String?,
        val mask: String?,
        val upon: String?
    )

    private val packCache = HashMap<String, PackData?>()
    private val bitmapCache = LruCache<String, Bitmap>(64)

    fun installedPacks(context: Context): List<Pack> {
        val seen = LinkedHashMap<String, Pack>()
        THEME_ACTIONS.forEach { action ->
            val found = try {
                context.packageManager.queryIntentActivities(Intent(action), 0)
            } catch (_: Exception) {
                emptyList()
            }
            found.forEach { resolved ->
                val info = resolved.activityInfo ?: return@forEach
                if (info.packageName == context.packageName || seen.containsKey(info.packageName)) return@forEach
                val label = try {
                    info.applicationInfo?.loadLabel(context.packageManager)?.toString()
                } catch (_: Exception) {
                    null
                }
                seen[info.packageName] = Pack(info.packageName, label ?: info.packageName)
            }
        }
        return seen.values.sortedBy { it.label.lowercase() }
    }

    fun packIconEntries(context: Context, packageName: String): List<Pair<String, String>> =
        packData(context, packageName)?.drawables.orEmpty()

    fun overrideKey(type: String, value: String): String = "$type|$value"

    /** Override value that keeps the item's own icon and only rounds it. */
    const val OVERRIDE_ROUND_PREFIX = "ROUND|"

    /**
     * Override value for a styled default icon: radius 0..100, the pack frame
     * flag and, when the tile has its own plate, the plate colour with its
     * alpha and the chosen icon colour (0 auto, 1 white, 2 black). Older
     * three- and four-field values still read the same way.
     */
    fun roundOverride(
        radiusPercent: Int,
        packStyled: Boolean,
        plateColor: Int = 0,
        glyphTint: Int = 0
    ): String {
        val base = OVERRIDE_ROUND_PREFIX + radiusPercent.coerceIn(0, 100) + "|" +
            if (packStyled) "1" else "0"
        if (plateColor == 0) return base
        return "$base|$plateColor|${glyphTint.coerceIn(0, 2)}"
    }

    /** True when a ROUND override asks for the pack frame. */
    fun packStyledOf(overrideValue: String?): Boolean {
        if (overrideValue == null || !overrideValue.startsWith(OVERRIDE_ROUND_PREFIX)) return false
        return overrideValue.split('|').getOrNull(2) == "1"
    }

    /** Chosen icon colour of a ROUND override: 0 auto, 1 white, 2 black. */
    fun glyphTintOf(overrideValue: String?): Int {
        if (overrideValue == null || !overrideValue.startsWith(OVERRIDE_ROUND_PREFIX)) return 0
        return (overrideValue.split('|').getOrNull(4)?.toIntOrNull() ?: 0).coerceIn(0, 2)
    }

    /** Plate colour of a ROUND override, or null when the icon sits on no plate. */
    fun plateColorOf(overrideValue: String?): Int? {
        if (overrideValue == null || !overrideValue.startsWith(OVERRIDE_ROUND_PREFIX)) return null
        val value = overrideValue.split('|').getOrNull(3)?.toIntOrNull() ?: return null
        return if (value == 0) null else value
    }

    /** Corner radius of a ROUND override. */
    fun radiusOf(overrideValue: String?): Int {
        if (overrideValue == null || !overrideValue.startsWith(OVERRIDE_ROUND_PREFIX)) return 0
        return overrideValue.split('|').getOrNull(1)?.toIntOrNull() ?: 0
    }

    /** Icon colour on a plate: the chosen white or black, or the readable one. */
    fun tintOn(plateColor: Int, glyphTint: Int): Int = when (glyphTint) {
        1 -> Color.WHITE
        2 -> Color.BLACK
        else -> contrastOn(plateColor)
    }

    /** White text on a dark plate, black text on a light one. */
    fun contrastOn(color: Int): Int {
        val luminance = (android.graphics.Color.red(color) * 299 +
            android.graphics.Color.green(color) * 587 +
            android.graphics.Color.blue(color) * 114) / 1000
        return if (luminance < 140) android.graphics.Color.WHITE else android.graphics.Color.BLACK
    }

    /** Rounded plate of [plateColor] with the action glyph drawn in a readable colour. */
    fun actionPlateBitmap(
        context: Context,
        actionId: String,
        plateColor: Int,
        radiusPercent: Int,
        sizePx: Int,
        glyphTint: Int = 0
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val radius = sizePx * (radiusPercent.coerceIn(0, 100) / 200f)
        canvas.drawRoundRect(
            RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()),
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = plateColor }
        )
        val glyph = runCatching {
            LucideGlyphs.glyph(context, ActionGlyphView.iconFor(actionId))
        }.getOrDefault("")
        if (glyph.isNotEmpty()) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = LucideGlyphs.typeface(context)
                textAlign = Paint.Align.CENTER
                textSize = sizePx * 0.54f
                color = tintOn(plateColor, glyphTint)
            }
            val metrics = paint.fontMetrics
            canvas.drawText(
                glyph,
                sizePx / 2f,
                sizePx / 2f - (metrics.ascent + metrics.descent) / 2f,
                paint
            )
        }
        return out
    }

    /**
     * Rounded plate of [plateColor] with [source] drawn smaller in the middle.
     * A [glyphTint] of 1 or 2 paints that icon white or black; 0 keeps it.
     */
    fun plateWithIcon(
        source: Bitmap,
        plateColor: Int,
        radiusPercent: Int,
        sizePx: Int,
        glyphTint: Int = 0
    ): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val radius = sizePx * (radiusPercent.coerceIn(0, 100) / 200f)
        canvas.drawRoundRect(
            RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()),
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = plateColor }
        )
        val inner = (sizePx * 0.62f).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(square(source, sizePx), inner, inner, true)
        val offset = (sizePx - inner) / 2f
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        if (glyphTint == 0) {
            canvas.drawBitmap(scaled, offset, offset, paint)
        } else {
            // Keep the icon shape and paint it in the chosen colour.
            val tinted = Bitmap.createBitmap(inner, inner, Bitmap.Config.ARGB_8888)
            val tintCanvas = Canvas(tinted)
            tintCanvas.drawBitmap(scaled, 0f, 0f, paint)
            tintCanvas.drawColor(tintOn(plateColor, glyphTint), PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(tinted, offset, offset, paint)
        }
        return out
    }

    /** True when the chosen pack ships iconback / iconmask / iconupon shapes. */
    fun packHasStyle(context: Context, packageName: String = AppPrefs.iconPackPackage(context)): Boolean {
        val pack = packData(context, packageName) ?: return false
        return pack.back != null || pack.mask != null || pack.upon != null
    }

    /**
     * Applies the corner slider and the pack frame to any square source image:
     * a photo, the generated shortcut plate or an app icon. With [packStyled]
     * and a pack that has a frame the pack mask wins; otherwise the corners are
     * rounded by [radiusPercent] of the icon size (100 = full circle).
     */
    fun styleBitmap(
        context: Context,
        source: Bitmap,
        radiusPercent: Int,
        packStyled: Boolean,
        sizePx: Int
    ): Bitmap {
        val square = square(source, sizePx)
        if (packStyled) {
            val pack = packData(context, AppPrefs.iconPackPackage(context))
            if (pack != null && (pack.back != null || pack.mask != null || pack.upon != null)) {
                return masked(context, pack, BitmapDrawable(context.resources, square), sizePx)
            }
        }
        val radius = sizePx * (radiusPercent.coerceIn(0, 100) / 200f)
        if (radius <= 0f) return square
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.clipPath(Path().apply {
            addRoundRect(
                RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()),
                radius,
                radius,
                Path.Direction.CW
            )
        })
        canvas.drawBitmap(
            square,
            0f,
            0f,
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        return out
    }

    /**
     * Icon for a panel tile: per-item override first, then the panel-scoped
     * default, then the shared icon pack / original icon.
     */
    fun resolvePanel(
        context: Context,
        scope: String?,
        overrideValue: String?,
        type: String,
        value: String,
        original: Drawable?,
        sizePx: Int = 128
    ): Drawable? {
        if (overrideValue != null) return resolveFor(context, overrideValue, type, value, original, sizePx)
        if (scope != null) {
            val scoped = AppPrefs.scopedIconOverride(context, scope, type, value)
            if (scoped != null) return resolveFor(context, scoped, type, value, original, sizePx)
        }
        return resolve(context, type, value, original, sizePx)
    }

    /** Applies one override value; falls back to the normal resolution when it is empty. */
    fun resolveFor(
        context: Context,
        overrideValue: String?,
        type: String,
        value: String,
        original: Drawable?,
        sizePx: Int = 128
    ): Drawable? {
        if (overrideValue != null) {
            if (overrideValue.startsWith(OVERRIDE_ROUND_PREFIX)) {
                val parts = overrideValue.split('|')
                val radius = parts.getOrNull(1)?.toIntOrNull() ?: 0
                val styled = parts.getOrNull(2) == "1"
                val plate = plateColorOf(overrideValue)
                val tint = glyphTintOf(overrideValue)
                if (original != null) {
                    val base = drawableBitmap(original, sizePx)
                    val shape = if (plate != null) {
                        plateWithIcon(base, plate, radius, sizePx, tint)
                    } else {
                        base
                    }
                    return BitmapDrawable(
                        context.resources,
                        styleBitmap(context, shape, radius, styled, sizePx)
                    )
                }
            } else {
                decodeOverride(context, overrideValue, sizePx)?.let {
                    return BitmapDrawable(context.resources, it)
                }
            }
        }
        return resolve(context, type, value, original, sizePx)
    }

    /** Final icon for a panel item: user override > icon pack entry > mask composite. */
    fun resolve(
        context: Context,
        type: String,
        value: String,
        original: Drawable?,
        sizePx: Int = 128
    ): Drawable? {
        val override = AppPrefs.iconOverride(context, overrideKey(type, value))
        if (override != null) {
            decodeOverride(context, override, sizePx)?.let {
                return BitmapDrawable(context.resources, it)
            }
        }
        if (type != PanelItemType.APP || !AppPrefs.iconPackEnabled(context)) return original
        val pack = packData(context, AppPrefs.iconPackPackage(context)) ?: return original
        val component = ComponentName.unflattenFromString(value)
        val name = component?.let { lookupAppFilter(pack, it) }
        if (name != null) {
            bitmap(context, pack, name, sizePx)?.let { return BitmapDrawable(context.resources, it) }
        }
        if (!AppPrefs.iconMaskEnabled(context) || original == null) return original
        if (pack.back == null && pack.mask == null) return original
        return BitmapDrawable(context.resources, masked(context, pack, original, sizePx))
    }

    /** Launcher-only customization takes precedence without changing panel icons. */
    fun resolveLauncher(
        context: Context,
        type: String,
        value: String,
        original: Drawable?,
        sizePx: Int = 128
    ): Drawable? {
        val override = AppPrefs.launcherIconOverride(context, overrideKey(type, value))
        if (override != null) {
            decodeOverride(context, override, sizePx)?.let {
                return BitmapDrawable(context.resources, it)
            }
        }
        return resolve(context, type, value, original, sizePx)
    }

    /** Icon from a specific pack, used by the picker previews and stored overrides. */
    fun packIconBitmap(context: Context, packageName: String, drawableName: String, sizePx: Int): Bitmap? =
        packData(context, packageName)?.let { bitmap(context, it, drawableName, sizePx) }

    fun imageOverridePath(context: Context, key: String): File {
        val dir = File(context.filesDir, "icons")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, key.hashCode().toString() + ".png")
    }

    private fun lookupAppFilter(pack: PackData, component: ComponentName): String? {
        val flattened = component.flattenToString()
        pack.appFilter[flattened]?.let { return it }
        pack.appFilter[component.flattenToShortString()]?.let { return it }
        return pack.packageIcons[component.packageName]
    }

    @Synchronized
    private fun packData(context: Context, packageName: String): PackData? {
        if (packageName.isEmpty()) return null
        if (packCache.containsKey(packageName)) return packCache[packageName]
        val data = try {
            val resources = context.packageManager.getResourcesForApplication(packageName)
            val appFilter = HashMap<String, String>()
            val packageIcons = HashMap<String, String>()
            parseItems(resources, "appfilter.xml") { values ->
                val component = values["component"] ?: return@parseItems
                val drawable = values["drawable"] ?: return@parseItems
                if (component.isEmpty() || drawable.isEmpty()) return@parseItems
                val normalized = normalizeComponent(component)
                appFilter[normalized] = drawable
                normalized.substringBefore('/').takeIf { it.isNotEmpty() }?.let {
                    if (!packageIcons.containsKey(it)) packageIcons[it] = drawable
                }
            }
            val drawables = ArrayList<Pair<String, String>>()
            parseItems(resources, "drawable.xml") { values ->
                val drawable = values["drawable"] ?: return@parseItems
                val name = values["name"] ?: drawable
                if (drawable.isNotEmpty()) drawables.add(name to drawable)
            }
            PackData(
                packageName = packageName,
                resources = resources,
                appFilter = appFilter,
                packageIcons = packageIcons,
                drawables = drawables,
                back = findFirst(resources, packageName, "iconback"),
                mask = findFirst(resources, packageName, "iconmask"),
                upon = findFirst(resources, packageName, "iconupon")
            )
        } catch (_: Exception) {
            null
        }
        packCache[packageName] = data
        return data
    }

    private inline fun parseItems(
        resources: Resources,
        asset: String,
        onItem: (Map<String, String>) -> Unit
    ) {
        try {
            resources.assets.open(asset).use { stream ->
                val parser = android.util.Xml.newPullParser()
                parser.setInput(stream, null)
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "item") {
                        val values = HashMap<String, String>()
                        for (index in 0 until parser.attributeCount) {
                            values[parser.getAttributeName(index)] = parser.getAttributeValue(index).orEmpty()
                        }
                        onItem(values)
                    }
                    event = parser.next()
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun normalizeComponent(raw: String): String =
        raw.trim()
            .removePrefix("ComponentInfo")
            .removePrefix("{")
            .removeSuffix("}")
            .trim()

    private fun findFirst(resources: Resources, packageName: String, base: String): String? {
        for (index in 1..6) {
            val name = if (index == 1) base else base + index
            if (resolveId(resources, packageName, name) != 0) return name
        }
        return null
    }

    private fun resolveId(resources: Resources, packageName: String, name: String): Int {
        var id = resources.getIdentifier(name, "drawable", packageName)
        if (id == 0) id = resources.getIdentifier(name, "mipmap", packageName)
        return id
    }

    private fun bitmap(context: Context, pack: PackData, name: String, sizePx: Int): Bitmap? {
        if (name.isEmpty()) return null
        val key = pack.packageName + "/" + name + "/" + sizePx
        bitmapCache.get(key)?.let { return it }
        val result = try {
            val id = resolveId(pack.resources, pack.packageName, name)
            if (id == 0) null else drawableBitmap(pack.resources.getDrawable(id, null), sizePx)
        } catch (_: Exception) {
            null
        }
        if (result != null) bitmapCache.put(key, result)
        return result
    }

    private fun drawableBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(Canvas(out))
        return out
    }

    private fun masked(context: Context, pack: PackData, original: Drawable, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        // No invented background: packs that ship no iconback stay fully transparent,
        // so panel icons never get a rim they did not ask for.
        pack.back?.let { name ->
            bitmap(context, pack, name, sizePx)?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        }
        // Scale the source icon down *before* the mask is applied. The previous
        // build drew it across the whole canvas and then clipped it, so every
        // detail sitting near the edge (star, corner, outer rim) was cut off.
        // The inset is identical for every icon, which also keeps the visual
        // size of pack icons even.
        val inset = (sizePx * ICON_INSET_RATIO).toInt().coerceAtLeast(1)
        val iconSize = (sizePx - inset * 2).coerceAtLeast(1)
        val icon = drawableBitmap(original, iconSize)
        val layer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val layerCanvas = Canvas(layer)
        layerCanvas.drawBitmap(icon, inset.toFloat(), inset.toFloat(), null)
        pack.mask?.let { name ->
            bitmap(context, pack, name, sizePx)?.let { mask ->
                // The mask still owns the outer shape; because the icon is now
                // inset it keeps its full artwork and only the frame decides
                // where the glass edge sits.
                val clip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(maskMode(mask))
                }
                layerCanvas.drawBitmap(mask, 0f, 0f, clip)
            }
        }
        canvas.drawBitmap(layer, 0f, 0f, null)
        pack.upon?.let { name ->
            bitmap(context, pack, name, sizePx)?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        }
        return out
    }

    /**
     * ADW-style masks come in two conventions: "black frame" (opaque outside,
     * transparent inside) must erase with DST_OUT, while "white shape" (transparent
     * outside, opaque inside) must keep with DST_IN. Pick from the alpha of the
     * corners versus the center so both pack families render the same.
     */
    private fun maskMode(mask: Bitmap): PorterDuff.Mode {
        val edge = mask.getPixel(1.coerceAtMost(mask.width - 1), 1.coerceAtMost(mask.height - 1))
        val center = mask.getPixel(mask.width / 2, mask.height / 2)
        return if (Color.alpha(edge) > Color.alpha(center)) {
            PorterDuff.Mode.DST_OUT
        } else {
            PorterDuff.Mode.DST_IN
        }
    }

    private fun decodeOverride(context: Context, value: String, sizePx: Int): Bitmap? = try {
        when {
            value.startsWith("IMG|") -> {
                // IMG|path or IMG|path|radiusPercent|packStyled
                val parts = value.split('|', limit = 4)
                val path = parts.getOrNull(1).orEmpty()
                val radius = parts.getOrNull(2)?.toIntOrNull() ?: 0
                val styled = parts.getOrNull(3) == "1"
                if (path.isEmpty()) null else BitmapFactory.decodeFile(path)?.let {
                    styleBitmap(context, it, radius, styled, sizePx)
                }
            }
            value.startsWith("PACK|") -> {
                val parts = value.split('|', limit = 3)
                if (parts.size < 3) null else packIconBitmap(context, parts[1], parts[2], sizePx)
            }
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    private fun square(source: Bitmap, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scale = maxOf(sizePx.toFloat() / source.width, sizePx.toFloat() / source.height)
        val width = source.width * scale
        val height = source.height * scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
        canvas.drawBitmap(source, null, RectF(
            (sizePx - width) / 2f,
            (sizePx - height) / 2f,
            (sizePx + width) / 2f,
            (sizePx + height) / 2f
        ), paint)
        return out
    }
}
