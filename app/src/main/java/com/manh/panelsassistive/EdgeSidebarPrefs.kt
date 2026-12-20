package com.manh.panelsassistive

import android.content.Context
import android.graphics.Color
import org.json.JSONArray

/**
 * Settings for the edge sidebar (thanh bên). Kept in its own object so the
 * sidebar component stays reusable: it only needs a [EdgeSidebarConfig].
 */
object EdgeSidebarPrefs {
    const val EDGE_LEFT = 0
    const val EDGE_RIGHT = 1

    private const val FILE_NAME = "panels_assistive"
    private const val KEY_ENABLED = "edge_sidebar_enabled"
    private const val KEY_EDGE = "edge_sidebar_edge"
    private const val KEY_STRIP_WIDTH = "edge_sidebar_strip_width"
    private const val KEY_STRIP_GAP = "edge_sidebar_strip_gap"
    private const val KEY_STRIP_LENGTH = "edge_sidebar_strip_length"
    private const val KEY_PANEL_WIDTH = "edge_sidebar_panel_width"
    private const val KEY_PANEL_COLOR = "edge_sidebar_panel_color"
    private const val KEY_PANEL_OPACITY = "edge_sidebar_panel_opacity"
    private const val KEY_PANEL_RADIUS = "edge_sidebar_panel_radius"
    private const val KEY_BLUR = "edge_sidebar_blur"
    private const val KEY_BLUR_RADIUS = "edge_sidebar_blur_radius"
    private const val KEY_SHOW_LABELS = "edge_sidebar_show_labels"
    private const val KEY_SHOW_SHORTCUTS = "edge_sidebar_show_shortcuts"
    private const val KEY_SCALE = "edge_sidebar_scale"
    private const val KEY_PAGES = "edge_sidebar_pages"
    private const val KEY_REST_ENABLED = "edge_sidebar_rest_enabled"
    private const val KEY_REST_DELAY = "edge_sidebar_rest_delay"
    private const val KEY_REST_OPACITY = "edge_sidebar_rest_opacity"
    private const val KEY_REST_STRIPE_OPACITY = "edge_sidebar_rest_stripe_opacity"
    private const val KEY_REST_BORDER_OPACITY = "edge_sidebar_rest_border_opacity"
    private const val KEY_REST_BACKGROUND_OPACITY = "edge_sidebar_rest_background_opacity"

    private fun store(context: Context) =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun enabled(context: Context) = store(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** [EDGE_LEFT] or [EDGE_RIGHT]. */
    fun edge(context: Context) = store(context).getInt(KEY_EDGE, EDGE_RIGHT).coerceIn(0, 1)

    fun setEdge(context: Context, edge: Int) {
        store(context).edit().putInt(KEY_EDGE, edge.coerceIn(0, 1)).apply()
    }

    /** Touch strip width in dp (20..24 by default, wider is allowed up to 40). */
    fun stripWidthDp(context: Context) =
        store(context).getInt(KEY_STRIP_WIDTH, 24).coerceIn(16, 40)

    fun setStripWidthDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_STRIP_WIDTH, value.coerceIn(16, 40)).apply()
    }

    /** Gap between the screen edge and the strip, 2..4dp by default. */
    fun stripGapDp(context: Context) =
        store(context).getInt(KEY_STRIP_GAP, 3).coerceIn(0, 12)

    fun setStripGapDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_STRIP_GAP, value.coerceIn(0, 12)).apply()
    }

    /** Share of the screen height the strip covers, centred vertically. */
    fun stripLengthPercent(context: Context) =
        store(context).getInt(KEY_STRIP_LENGTH, 55).coerceIn(20, 100)

    fun setStripLengthPercent(context: Context, value: Int) {
        store(context).edit().putInt(KEY_STRIP_LENGTH, value.coerceIn(20, 100)).apply()
    }

    /** Share of the screen width the open panel covers. */
    fun panelWidthPercent(context: Context) =
        store(context).getInt(KEY_PANEL_WIDTH, 78).coerceIn(45, 95)

    fun setPanelWidthPercent(context: Context, value: Int) {
        store(context).edit().putInt(KEY_PANEL_WIDTH, value.coerceIn(45, 95)).apply()
    }

    fun panelColor(context: Context) =
        store(context).getInt(KEY_PANEL_COLOR, Color.rgb(24, 41, 61))

    fun setPanelColor(context: Context, color: Int) {
        store(context).edit().putInt(KEY_PANEL_COLOR, color).apply()
    }

    fun panelOpacity(context: Context) =
        store(context).getInt(KEY_PANEL_OPACITY, 78).coerceIn(0, 100)

    fun setPanelOpacity(context: Context, value: Int) {
        store(context).edit().putInt(KEY_PANEL_OPACITY, value.coerceIn(0, 100)).apply()
    }

    fun panelRadiusDp(context: Context) =
        store(context).getInt(KEY_PANEL_RADIUS, 26).coerceIn(0, 40)

    fun setPanelRadiusDp(context: Context, value: Int) {
        store(context).edit().putInt(KEY_PANEL_RADIUS, value.coerceIn(0, 40)).apply()
    }

    fun blurEnabled(context: Context) = store(context).getBoolean(KEY_BLUR, false)

    fun setBlurEnabled(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(KEY_BLUR, enabled).apply()
    }

    fun blurRadius(context: Context) =
        store(context).getInt(KEY_BLUR_RADIUS, 20).coerceIn(0, 40)

    fun setBlurRadius(context: Context, value: Int) {
        store(context).edit().putInt(KEY_BLUR_RADIUS, value.coerceIn(0, 40)).apply()
    }

    fun showLabels(context: Context) = store(context).getBoolean(KEY_SHOW_LABELS, true)

    fun setShowLabels(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(KEY_SHOW_LABELS, enabled).apply()
    }

    fun showShortcuts(context: Context) = store(context).getBoolean(KEY_SHOW_SHORTCUTS, true)

    fun setShowShortcuts(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(KEY_SHOW_SHORTCUTS, enabled).apply()
    }

    /** Icon scale of the panel grid, in percent. */
    fun scalePercent(context: Context) =
        store(context).getInt(KEY_SCALE, 100).coerceIn(70, 140)

    fun setScalePercent(context: Context, value: Int) {
        store(context).edit().putInt(KEY_SCALE, value.coerceIn(70, 140)).apply()
    }

    /** Custom pages: each page is a list of "package/activity" components. */
    fun pages(context: Context): List<List<String>>? {
        val raw = store(context).getString(KEY_PAGES, null) ?: return null
        return runCatching {
            val root = JSONArray(raw)
            (0 until root.length()).map { pageIndex ->
                val page = root.getJSONArray(pageIndex)
                (0 until page.length()).map { page.getString(it) }
            }
        }.getOrNull()
    }

    fun setPages(context: Context, pages: List<List<String>>) {
        val root = JSONArray()
        pages.forEach { page ->
            val array = JSONArray()
            page.forEach { array.put(it) }
            root.put(array)
        }
        store(context).edit().putString(KEY_PAGES, root.toString()).apply()
    }

    fun resetPages(context: Context) {
        store(context).edit().remove(KEY_PAGES).apply()
    }

    // Rest mode (chế độ nghỉ): the handle turns into a quiet thin bar.
    fun restEnabled(context: Context) = store(context).getBoolean(KEY_REST_ENABLED, false)

    fun setRestEnabled(context: Context, enabled: Boolean) {
        store(context).edit().putBoolean(KEY_REST_ENABLED, enabled).apply()
    }

    fun restDelaySeconds(context: Context) =
        store(context).getInt(KEY_REST_DELAY, 8).coerceIn(2, 60)

    fun setRestDelaySeconds(context: Context, value: Int) {
        store(context).edit().putInt(KEY_REST_DELAY, value.coerceIn(2, 60)).apply()
    }

    fun restOpacity(context: Context) =
        store(context).getInt(KEY_REST_OPACITY, 45).coerceIn(5, 100)

    fun setRestOpacity(context: Context, value: Int) {
        store(context).edit().putInt(KEY_REST_OPACITY, value.coerceIn(5, 100)).apply()
    }

    fun restStripeOpacity(context: Context) =
        store(context).getInt(KEY_REST_STRIPE_OPACITY, 100).coerceIn(0, 100)

    fun setRestStripeOpacity(context: Context, value: Int) {
        store(context).edit().putInt(KEY_REST_STRIPE_OPACITY, value.coerceIn(0, 100)).apply()
    }

    fun restBorderOpacity(context: Context) =
        store(context).getInt(KEY_REST_BORDER_OPACITY, 100).coerceIn(0, 100)

    fun setRestBorderOpacity(context: Context, value: Int) {
        store(context).edit().putInt(KEY_REST_BORDER_OPACITY, value.coerceIn(0, 100)).apply()
    }

    fun restBackgroundOpacity(context: Context) =
        store(context).getInt(KEY_REST_BACKGROUND_OPACITY, 100).coerceIn(0, 100)

    fun setRestBackgroundOpacity(context: Context, value: Int) {
        store(context).edit().putInt(KEY_REST_BACKGROUND_OPACITY, value.coerceIn(0, 100)).apply()
    }

    /** Snapshot used by the overlay component. */
    fun config(context: Context): EdgeSidebarConfig = EdgeSidebarConfig(
        edge = edge(context),
        stripWidthDp = stripWidthDp(context),
        stripGapDp = stripGapDp(context),
        stripLengthPercent = stripLengthPercent(context),
        panelWidthPercent = panelWidthPercent(context),
        panelColor = panelColor(context),
        panelOpacity = panelOpacity(context),
        panelRadiusDp = panelRadiusDp(context),
        blurEnabled = blurEnabled(context),
        blurRadius = blurRadius(context),
        showLabels = showLabels(context),
        showShortcuts = showShortcuts(context),
        scalePercent = scalePercent(context),
        restEnabled = restEnabled(context),
        restDelaySeconds = restDelaySeconds(context),
        restOpacity = restOpacity(context),
        restStripeOpacity = restStripeOpacity(context),
        restBorderOpacity = restBorderOpacity(context),
        restBackgroundOpacity = restBackgroundOpacity(context)
    )
}
