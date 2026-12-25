package com.manh.panelsassistive

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import androidx.core.content.res.ResourcesCompat
import kotlin.math.cos
import kotlin.math.sin

/** Lucide icon-font renderer, using the same icon font catalog shipped by XGesture. */
open class LucideGlyphView(
    context: Context,
    iconName: String,
    color: Int = Color.WHITE
) : View(context) {
    private var name = iconName
    private var glyph = LucideGlyphs.glyph(context, iconName)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = LucideGlyphs.typeface(context)
        textAlign = Paint.Align.CENTER
        // Accent-tinted icons honour the separate icon colour in Giao diện.
        this.color = if (color == GlassUi.ACCENT) GlassUi.ICON_COLOR else color
        style = Paint.Style.FILL
    }

    fun setIconColor(color: Int) { paint.color = color; invalidate() }

    fun setIconName(name: String) {
        this.name = name
        glyph = LucideGlyphs.glyph(context, name)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val side = minOf(width, height).toFloat()
        if (ArcMenuGlyph.matches(name)) {
            ArcMenuGlyph.draw(canvas, width / 2f, height / 2f, side * 0.92f, paint.color)
            return
        }
        if (glyph.isEmpty()) return
        paint.textSize = side * 0.82f
        val metrics = paint.fontMetrics
        val baseline = height / 2f - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(glyph, width / 2f, baseline, paint)
    }
}

/**
 * The arc-menu mark: one ring with three dots around it (top, left, bottom).
 * The font has no matching glyph, so it is drawn here and used everywhere the
 * menu appears: long-press shortcut rows, settings rows and action pickers.
 */
internal object ArcMenuGlyph {
    /** The icon name that stands for the arc menu in every glyph lookup. */
    const val NAME = "orbit"

    fun matches(name: String): Boolean = name == NAME

    fun draw(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        // Centre ring: the ball the menu opens around.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = size * 0.075f
        canvas.drawCircle(cx, cy, size * 0.19f, paint)
        // Three dots on the open side of the arc.
        paint.style = Paint.Style.FILL
        val orbit = size * 0.35f
        val dot = size * 0.068f
        for (angle in intArrayOf(90, 180, 270)) {
            val radians = Math.toRadians(angle.toDouble())
            val x = cx + (orbit * cos(radians)).toFloat()
            val y = cy - (orbit * sin(radians)).toFloat()
            canvas.drawCircle(x, y, dot, paint)
        }
    }
}

internal object LucideGlyphs {
    @Volatile private var typefaceCache: Typeface? = null
    @Volatile private var mapCache: Map<String, Int>? = null

    fun typeface(context: Context): Typeface = typefaceCache ?: synchronized(this) {
        typefaceCache ?: (ResourcesCompat.getFont(context, R.font.lucide) ?: Typeface.DEFAULT)
            .also { typefaceCache = it }
    }

    fun glyph(context: Context, name: String): String {
        val map = mapCache ?: synchronized(this) {
            mapCache ?: runCatching {
                context.applicationContext.assets.open("lucide_icons.tsv").bufferedReader().useLines { lines ->
                    lines.mapNotNull { line ->
                        val parts = line.split('\t')
                        if (parts.size != 2) null else parts[0] to parts[1].toIntOrNull()
                    }.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
                }
            }.getOrDefault(emptyMap()).also { mapCache = it }
        }
        return map[name]?.let { String(Character.toChars(it)) }.orEmpty()
    }

    /**
     * Paints one icon into a bitmap canvas, centred on [cx]/[cy]. Hand-drawn
     * marks such as the arc menu come from [ArcMenuGlyph], the rest from the
     * Lucide font at [textSize].
     */
    fun drawIcon(
        canvas: Canvas,
        context: Context,
        name: String,
        cx: Float,
        cy: Float,
        textSize: Float,
        color: Int
    ) {
        if (ArcMenuGlyph.matches(name)) {
            ArcMenuGlyph.draw(canvas, cx, cy, textSize * 1.15f, color)
            return
        }
        val glyph = glyph(context, name)
        if (glyph.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = LucideGlyphs.typeface(context)
            textAlign = Paint.Align.CENTER
            this.textSize = textSize
            this.color = color
        }
        val metrics = paint.fontMetrics
        canvas.drawText(glyph, cx, cy - (metrics.ascent + metrics.descent) / 2f, paint)
    }

    /** Same as [drawIcon], for the glyph of one app action. */
    fun drawActionIcon(
        canvas: Canvas,
        context: Context,
        actionId: String,
        cx: Float,
        cy: Float,
        textSize: Float,
        color: Int
    ) = drawIcon(canvas, context, ActionGlyphView.iconFor(actionId), cx, cy, textSize, color)
}
