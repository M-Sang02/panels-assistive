package com.manh.panelsassistive

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class FloatBallSettingsActivity : Activity() {
    /** The Ảnh/GIF chooser stays folded behind the chevron until asked for. */
    private var iconExpanded = false
    private var selectedSettingsTab = SETTINGS_TAB_BALL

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
            getString(R.string.float_ball_title),
            "Biểu tượng, kích thước, chạy ngầm và ẩn cạnh."
        ))
        root.addView(settingsTabs())
        if (selectedSettingsTab == SETTINGS_TAB_IDLE) {
            root.addView(idleModeCard())
        } else {
            root.addView(iconCard())
            root.addView(displayCard())
            root.addView(appearanceCard())
            root.addView(behaviorCard())
            root.addView(edgeHideCard())
        }
        GlassUi.setPageContent(this, ScrollView(this).apply { addView(root) })
    }

    private fun settingsTabs(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(8), 0, dp(4))
        addView(
            iconTab(getString(R.string.float_ball_tab), selectedSettingsTab == SETTINGS_TAB_BALL) {
                selectedSettingsTab = SETTINGS_TAB_BALL
                render()
            },
            LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) }
        )
        addView(
            iconTab(getString(R.string.idle_mode_tab), selectedSettingsTab == SETTINGS_TAB_IDLE) {
                selectedSettingsTab = SETTINGS_TAB_IDLE
                render()
            },
            LinearLayout.LayoutParams(0, dp(42), 1f)
        )
    }

    private fun iconCard(): LinearLayout = GlassUi.glassCard(this).apply {
        val context = this@FloatBallSettingsActivity
        val mode = AppPrefs.floatBallIconMode(context)
        addView(cardTitle("Biểu tượng"))
        // One collapsed header like the blur chooser: chevron reveals Ảnh/GIF,
        // picking one folds the chooser again and shows only that tab's rows.
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setPadding(0, dp(6), 0, dp(6))
            addView(label("Loại biểu tượng", 14, GlassUi.TEXT_PRIMARY))
            addView(View(context), LinearLayout.LayoutParams(0, dp(1), 1f))
            addView(label(
                if (mode == AppPrefs.FloatBallIconMode.GIF) "GIF" else "Ảnh",
                13,
                GlassUi.ACCENT,
                true
            ).apply { setPadding(0, 0, dp(6), 0) })
            addView(
                LucideGlyphView(
                    context,
                    if (iconExpanded) "chevron-up" else "chevron-down",
                    GlassUi.TEXT_SECONDARY
                ),
                LinearLayout.LayoutParams(dp(18), dp(18))
            )
            setOnClickListener {
                iconExpanded = !iconExpanded
                render()
            }
        }
        addView(header)
        addView(hint(currentIconSummary()))
        if (iconExpanded) {
            val tabs = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(4), 0, dp(8))
            }
            val options = listOf(
                AppPrefs.FloatBallIconMode.STATIC to "Ảnh",
                AppPrefs.FloatBallIconMode.GIF to "GIF"
            )
            options.forEachIndexed { index, (key, text) ->
                tabs.addView(
                    iconTab(text, mode == key) {
                        AppPrefs.setFloatBallIconMode(context, key)
                        iconExpanded = false
                        refreshFloatBallIcon()
                        render()
                    },
                    LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                        if (index != 0) marginStart = dp(6)
                    }
                )
            }
            addView(tabs)
        }
        if (mode == AppPrefs.FloatBallIconMode.GIF) {
            addView(gifTabContent())
        } else {
            addView(staticTabContent())
        }
    }

    /** Ảnh tab: default icon first, replacement image right below it. */
    private fun staticTabContent(): LinearLayout {
        val context = this@FloatBallSettingsActivity
        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val hasImage = AppPrefs.floatBallStaticUris(context).isNotEmpty()
        controls.addView(GlassUi.actionButton(
            context,
            "Dùng ảnh mặc định",
            prominent = !hasImage
        ) {
            GlassDialogs.confirm(
                context,
                getString(R.string.reset_float_ball_icon),
                getString(R.string.reset_float_ball_icon_confirmation)
            ) {
                AppPrefs.clearFloatBallIcon(context)
                refreshFloatBallIcon()
                render()
            }
        }, rowParams(top = 0))
        controls.addView(hint("Bóng nổi dùng biểu tượng có sẵn của Panels."))
        controls.addView(GlassUi.actionButton(
            context,
            "Dùng ảnh thay thế",
            prominent = hasImage
        ) {
            pickStaticImage()
        }, rowParams())
        controls.addView(hint(getString(R.string.float_ball_static_image_hint)))
        if (hasImage) {
            controls.addView(GlassUi.actionButton(
                context,
                getString(R.string.crop_float_ball_icon)
            ) { openCrop(AppPrefs.FloatBallIconMode.STATIC) }, rowParams())
        }
        if (AppPrefs.floatBallStaticUris(context).size >= 2) {
            controls.addView(slideshowControls())
        }
        return controls
    }

    /** GIF tab: replace the GIF here, with its playback and freeze options. */
    private fun gifTabContent(): LinearLayout {
        val context = this@FloatBallSettingsActivity
        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val hasGif = AppPrefs.floatBallGifUri(context) != null
        controls.addView(GlassUi.actionButton(
            context,
            if (hasGif) "Thay ảnh GIF" else "Dùng ảnh GIF",
            prominent = !hasGif
        ) {
            pickGifImage()
        }, rowParams(top = 0))
        controls.addView(hint(getString(R.string.float_ball_gif_hint)))
        if (hasGif) {
            controls.addView(GlassUi.actionButton(
                context,
                getString(R.string.crop_float_ball_icon)
            ) { openCrop(AppPrefs.FloatBallIconMode.GIF) }, rowParams())
        }
        controls.addView(gifAnimationControls(), rowParams())
        return controls
    }

    private fun iconTab(text: String, selected: Boolean, onClick: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 13f
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setTextColor(if (selected) GlassUi.ACCENT else GlassUi.TEXT_MUTED)
            background = GlassUi.tabSurface(this@FloatBallSettingsActivity, selected)
            setOnClickListener { onClick() }
        }

    private fun rowParams(top: Int = 6): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(top) }

    private fun currentIconSummary(): String = when (AppPrefs.floatBallIconMode(this)) {
        AppPrefs.FloatBallIconMode.GIF ->
            if (AppPrefs.floatBallGifUri(this) != null) "Đang dùng ảnh GIF động." else "Chưa chọn ảnh GIF."
        AppPrefs.FloatBallIconMode.STATIC -> {
            val count = AppPrefs.floatBallStaticUris(this).size
            when {
                count > 1 -> "Đang dùng $count ảnh tĩnh (có thể bật trình chiếu)."
                count == 1 -> "Đang dùng 1 ảnh tĩnh."
                else -> "Đang dùng biểu tượng mặc định."
            }
        }
    }

    private fun displayCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardTitle(getString(R.string.float_ball_size).replaceFirstChar { it.uppercase() }))
        val sizeValue = GlassUi.bodyText(this@FloatBallSettingsActivity, "", 13f, GlassUi.ACCENT, true)
        var size = AppPrefs.floatBallSize(this@FloatBallSettingsActivity)
        sizeValue.text = "${size}dp"
        addView(sizeValue)
        addView(GlassUi.slider(this@FloatBallSettingsActivity).apply {
            max = 60
            progress = size - 20
            GlassUi.setSliderValueRange(this, 20.0, unit = " dp")
            setOnSeekBarChangeListener(simpleListener { value ->
                size = value + 20
                sizeValue.text = "${size}dp"
                AppPrefs.setFloatBallSize(this@FloatBallSettingsActivity, size)
                updateFloatBall()
            })
        })
        addView(label(getString(R.string.float_ball_opacity), 14, GlassUi.TEXT_SECONDARY).apply {
            setPadding(0, dp(12), 0, 0)
        })
        val opacityValue = GlassUi.bodyText(this@FloatBallSettingsActivity, "", 13f, GlassUi.ACCENT, true)
        opacityValue.text = "${AppPrefs.floatBallOpacity(this@FloatBallSettingsActivity)}%"
        addView(opacityValue)
        addView(GlassUi.slider(this@FloatBallSettingsActivity).apply {
            max = 85
            progress = AppPrefs.floatBallOpacity(this@FloatBallSettingsActivity) - 15
            GlassUi.setSliderValueRange(this, 15.0, unit = "%")
            setOnSeekBarChangeListener(simpleListener { value ->
                AppPrefs.setFloatBallOpacity(this@FloatBallSettingsActivity, value + 15)
                opacityValue.text = "${value + 15}%"
                updateFloatBall()
            })
        })
        addView(label(getString(R.string.float_ball_corner), 14, GlassUi.TEXT_SECONDARY).apply {
            setPadding(0, dp(12), 0, 0)
        })
        val cornerValue = GlassUi.bodyText(this@FloatBallSettingsActivity, "", 13f, GlassUi.ACCENT, true)
        cornerValue.text = "${AppPrefs.floatBallCorner(this@FloatBallSettingsActivity)}%"
        addView(cornerValue)
        addView(GlassUi.slider(this@FloatBallSettingsActivity).apply {
            max = 100
            progress = AppPrefs.floatBallCorner(this@FloatBallSettingsActivity)
            GlassUi.setSliderValueRange(this, 0.0, unit = "%")
            setOnSeekBarChangeListener(simpleListener { value ->
                AppPrefs.setFloatBallCorner(this@FloatBallSettingsActivity, value)
                cornerValue.text = "$value%"
                updateFloatBall()
            })
        })
    }

    /**
     * Optional fill/border/blur for the ball, mirroring the arc menu buttons.
     * Blur is scoped to the ball window only — there is no full-screen blur.
     */
    private fun appearanceCard(): LinearLayout = GlassUi.glassCard(this).apply {
        val context = this@FloatBallSettingsActivity
        addView(cardTitle(getString(R.string.float_ball_background_appearance)))
        addView(hint(getString(R.string.float_ball_background_description)))

        val backgroundControls = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (AppPrefs.floatBallBackgroundEnabled(context)) View.VISIBLE else View.GONE
        }
        addColorPickerRow(
            backgroundControls,
            R.string.float_ball_background_color,
            R.string.float_ball_pick_background_color,
            AppPrefs.floatBallBackgroundColor(context),
            { ctx, color ->
                val previous = AppPrefs.floatBallBackgroundColor(ctx)
                AppPrefs.setFloatBallBackgroundColor(
                    ctx,
                    Color.argb(
                        Color.alpha(previous),
                        Color.red(color),
                        Color.green(color),
                        Color.blue(color)
                    )
                )
            }, refreshAppearance = true
        )
        addIdleSlider(
            backgroundControls,
            getString(R.string.radial_menu_background_opacity),
            { getString(R.string.idle_opacity_value, it) },
            0,
            100,
            Color.alpha(AppPrefs.floatBallBackgroundColor(context)) * 100 / 255
        ) { value ->
            AppPrefs.setFloatBallBackgroundOpacity(context, value)
            updateFloatBallAppearance()
        }
        addView(GlassUi.switch(context, AppPrefs.floatBallBackgroundEnabled(context)) { enabled ->
            AppPrefs.setFloatBallBackgroundEnabled(context, enabled)
            backgroundControls.visibility = if (enabled) View.VISIBLE else View.GONE
            updateFloatBallAppearance()
        }.apply {
            text = getString(R.string.float_ball_background_enabled)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addView(backgroundControls)

        val borderControls = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (AppPrefs.floatBallBorderEnabled(context)) View.VISIBLE else View.GONE
        }
        addIdleSlider(
            borderControls,
            getString(R.string.float_ball_border_width),
            { getString(R.string.float_ball_border_width_value, it) },
            1,
            6,
            AppPrefs.floatBallBorderWidth(context)
        ) { value ->
            AppPrefs.setFloatBallBorderWidth(context, value)
            updateFloatBallAppearance()
        }
        addView(GlassUi.switch(context, AppPrefs.floatBallBorderEnabled(context)) { enabled ->
            AppPrefs.setFloatBallBorderEnabled(context, enabled)
            borderControls.visibility = if (enabled) View.VISIBLE else View.GONE
            updateFloatBallAppearance()
        }.apply {
            text = getString(R.string.float_ball_border_enabled)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addView(borderControls)

        val blurControls = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (AppPrefs.floatBallBlurEnabled(context)) View.VISIBLE else View.GONE
        }
        addIdleSlider(
            blurControls,
            getString(R.string.blur_intensity),
            { getString(R.string.float_ball_border_width_value, it) },
            1,
            80,
            AppPrefs.popupBlurRadius(context).coerceIn(1, 80)
        ) { value ->
            AppPrefs.setPopupBlurRadius(context, value)
            updateFloatBallAppearance()
        }
        addView(GlassUi.switch(context, AppPrefs.floatBallBlurEnabled(context)) { enabled ->
            AppPrefs.setFloatBallBlurEnabled(context, enabled)
            blurControls.visibility = if (enabled) View.VISIBLE else View.GONE
            updateFloatBallAppearance()
        }.apply {
            text = getString(R.string.float_ball_blur_enabled)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addView(blurControls)
        addView(hint(getString(R.string.float_ball_blur_description)))
    }

    private fun behaviorCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardTitle("Hành vi"))
        addView(GlassUi.switch(
            this@FloatBallSettingsActivity,
            AppPrefs.startOnBoot(this@FloatBallSettingsActivity)
        ) { enabled -> AppPrefs.setStartOnBoot(this@FloatBallSettingsActivity, enabled) }.apply {
            text = getString(R.string.start_on_boot)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addView(hint(getString(R.string.start_on_boot_description)))
        addView(GlassUi.switch(
            this@FloatBallSettingsActivity,
            AppPrefs.snapToEdge(this@FloatBallSettingsActivity)
        ) { enabled -> AppPrefs.setSnapToEdge(this@FloatBallSettingsActivity, enabled) }.apply {
            text = getString(R.string.snap_to_edge)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addView(hint(getString(R.string.snap_to_edge_description)))
    }

    private fun idleModeCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardTitle(getString(R.string.idle_mode_title)))
        addView(hint(getString(R.string.idle_mode_description)))
        val controls = LinearLayout(this@FloatBallSettingsActivity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (AppPrefs.idleModeEnabled(this@FloatBallSettingsActivity)) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
        addView(GlassUi.switch(
            this@FloatBallSettingsActivity,
            AppPrefs.idleModeEnabled(this@FloatBallSettingsActivity)
        ) { enabled ->
            AppPrefs.setIdleModeEnabled(this@FloatBallSettingsActivity, enabled)
            controls.visibility = if (enabled) View.VISIBLE else View.GONE
            updateIdleMode()
        }.apply {
            text = getString(R.string.idle_mode_enabled)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addView(hint(getString(R.string.idle_mode_enabled_description)))

        var mode = AppPrefs.idleMode(this@FloatBallSettingsActivity)
        val modes = LinearLayout(this@FloatBallSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }
        listOf(
            Triple(AppPrefs.IDLE_MODE_FADE, R.string.idle_mode_fade, R.string.idle_mode_fade_description),
            Triple(AppPrefs.IDLE_MODE_PEEK, R.string.idle_mode_peek, R.string.idle_mode_peek_description),
            Triple(AppPrefs.IDLE_MODE_EDGE_BAR, R.string.idle_mode_edge_bar, R.string.idle_mode_edge_bar_description)
        ).forEachIndexed { index, (key, titleRes, descriptionRes) ->
            modes.addView(
                iconTab(getString(titleRes), mode == key) {
                    mode = key
                    AppPrefs.setIdleMode(this@FloatBallSettingsActivity, key)
                    updateIdleMode()
                    render()
                }.apply { contentDescription = getString(descriptionRes) },
                LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                    if (index > 0) marginStart = dp(5)
                }
            )
        }
        addView(modes)
        val modeDescription = when (mode) {
            AppPrefs.IDLE_MODE_PEEK -> R.string.idle_mode_peek_description
            AppPrefs.IDLE_MODE_EDGE_BAR -> R.string.idle_mode_edge_bar_description
            else -> R.string.idle_mode_fade_description
        }
        addView(hint(getString(modeDescription)))

        val delay = AppPrefs.idleDelaySeconds(this@FloatBallSettingsActivity)
        addIdleSlider(
            controls,
            getString(R.string.idle_delay),
            { getString(R.string.idle_delay_value, it) },
            1,
            60,
            delay
        ) { seconds ->
            AppPrefs.setIdleDelaySeconds(this@FloatBallSettingsActivity, seconds)
            updateIdleMode()
        }
        when (mode) {
            AppPrefs.IDLE_MODE_PEEK -> addPeekControls(controls)
            AppPrefs.IDLE_MODE_EDGE_BAR -> addEdgeBarControls(controls)
            else -> addIdleSlider(
                controls,
                getString(R.string.idle_opacity),
                { getString(R.string.idle_opacity_value, it) },
                5,
                80,
                AppPrefs.idleOpacity(this@FloatBallSettingsActivity)
            ) { opacity ->
                AppPrefs.setIdleOpacity(this@FloatBallSettingsActivity, opacity)
                updateIdleMode()
            }
        }
        controls.addView(GlassUi.actionButton(
            this@FloatBallSettingsActivity,
            getString(R.string.idle_mode_reset)
        ) {
            AppPrefs.setIdleDelaySeconds(this@FloatBallSettingsActivity, 5)
            when (mode) {
                AppPrefs.IDLE_MODE_PEEK -> {
                    AppPrefs.setIdlePeekDistance(this@FloatBallSettingsActivity, -50)
                    AppPrefs.setIdlePeekOpacity(this@FloatBallSettingsActivity, 25)
                }
                AppPrefs.IDLE_MODE_EDGE_BAR -> AppPrefs.resetIdleBarAppearance(this@FloatBallSettingsActivity)
                else -> AppPrefs.setIdleOpacity(this@FloatBallSettingsActivity, 25)
            }
            updateIdleMode()
            render()
        }, rowParams())
        addView(controls)
    }

    private fun addPeekControls(parent: LinearLayout) {
        addIdleSlider(
            parent,
            getString(R.string.idle_peek_distance),
            { getString(R.string.idle_peek_distance_value, it) },
            -75,
            100,
            AppPrefs.idlePeekDistance(this)
        ) { distance ->
            AppPrefs.setIdlePeekDistance(this, distance)
            updateIdleMode()
        }
        addIdleSlider(
            parent,
            getString(R.string.idle_opacity),
            { getString(R.string.idle_opacity_value, it) },
            5,
            80,
            AppPrefs.idlePeekOpacity(this)
        ) { opacity ->
            AppPrefs.setIdlePeekOpacity(this, opacity)
            updateIdleMode()
        }
    }

    private fun addEdgeBarControls(parent: LinearLayout) {
        parent.addView(label(getString(R.string.idle_bar_appearance), 14, GlassUi.TEXT_PRIMARY, true).apply {
            setPadding(0, dp(10), 0, dp(4))
        })
        addColorPickerRow(
            parent,
            R.string.idle_bar_background_color,
            R.string.idle_bar_color_picker_background,
            AppPrefs.idleBarBackgroundColor(this),
            { context, color -> AppPrefs.setIdleBarBackgroundColor(context, color) }
        )
        addColorPickerRow(
            parent,
            R.string.idle_bar_border_color,
            R.string.idle_bar_color_picker_border,
            AppPrefs.idleBarBorderColor(this),
            { context, color -> AppPrefs.setIdleBarBorderColor(context, color) }
        )
        addColorPickerRow(
            parent,
            R.string.idle_bar_stripe_color,
            R.string.idle_bar_color_picker_stripe,
            AppPrefs.idleBarStripeColor(this),
            { context, color -> AppPrefs.setIdleBarStripeColor(context, color) }
        )
        val lineControls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (AppPrefs.idleBarStripeEnabled(this@FloatBallSettingsActivity)) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }
        parent.addView(GlassUi.switch(
            this,
            AppPrefs.idleBarStripeEnabled(this)
        ) { enabled ->
            AppPrefs.setIdleBarStripeEnabled(this, enabled)
            lineControls.visibility = if (enabled) View.VISIBLE else View.GONE
            updateFloatBall()
        }.apply {
            text = getString(R.string.idle_bar_stripe_enabled)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addIdleSlider(
            lineControls,
            getString(R.string.idle_bar_stripe_thickness),
            { getString(R.string.idle_bar_stripe_thickness_value, it) },
            1,
            8,
            AppPrefs.idleBarStripeThickness(this)
        ) { value -> AppPrefs.setIdleBarStripeThickness(this, value); updateFloatBall() }
        addIdleSlider(
            lineControls,
            getString(R.string.idle_bar_stripe_length),
            { getString(R.string.idle_bar_stripe_length_value, it) },
            8,
            160,
            AppPrefs.idleBarStripeLength(this)
        ) { value -> AppPrefs.setIdleBarStripeLength(this, value); updateFloatBall() }
        parent.addView(lineControls)
        addIdleSlider(
            parent,
            getString(R.string.idle_bar_width),
            { getString(R.string.idle_bar_width_value, it) },
            3,
            24,
            AppPrefs.idleBarWidth(this),
        ) { value -> AppPrefs.setIdleBarWidth(this, value); updateFloatBall() }
        addIdleSlider(
            parent,
            getString(R.string.idle_bar_height),
            { getString(R.string.idle_bar_height_value, it) },
            24,
            160,
            AppPrefs.idleBarHeight(this),
        ) { value -> AppPrefs.setIdleBarHeight(this, value); updateFloatBall() }
        addIdleSlider(
            parent,
            getString(R.string.idle_bar_border_thickness),
            { getString(R.string.idle_bar_border_thickness_value, it) },
            0,
            6,
            AppPrefs.idleBarBorderThickness(this),
        ) { value -> AppPrefs.setIdleBarBorderThickness(this, value); updateFloatBall() }
        addIdleSlider(
            parent,
            getString(R.string.idle_bar_opacity),
            { getString(R.string.idle_bar_opacity_value, it) },
            5,
            100,
            AppPrefs.idleBarOpacity(this),
        ) { value -> AppPrefs.setIdleBarOpacity(this, value); updateFloatBall() }
    }

    private fun addIdleSlider(
        parent: LinearLayout,
        title: String,
        valueText: (Int) -> String,
        minimum: Int,
        maximum: Int,
        initial: Int,
        onChanged: (Int) -> Unit
    ) {
        val value = label(valueText(initial), 13, GlassUi.ACCENT, true)
        parent.addView(label(title, 13, GlassUi.TEXT_SECONDARY).apply {
            setPadding(0, dp(8), 0, 0)
        })
        parent.addView(value)
        parent.addView(GlassUi.slider(this).apply {
            max = maximum - minimum
            progress = (initial - minimum).coerceIn(0, max)
            GlassUi.setSliderValueRange(this, minimum.toDouble())
            setOnSeekBarChangeListener(simpleListener { progress ->
                val next = progress + minimum
                value.text = valueText(next)
                onChanged(next)
            })
        })
    }

    private fun addColorPickerRow(
        parent: LinearLayout,
        titleRes: Int,
        pickerTitleRes: Int,
        initialColor: Int,
        onColor: (android.content.Context, Int) -> Unit,
        refreshAppearance: Boolean = false
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        row.addView(label(getString(titleRes), 13, GlassUi.TEXT_SECONDARY))
        row.addView(View(this), LinearLayout.LayoutParams(0, dp(1), 1f))
        val swatch = View(this).apply {
            isClickable = true
            isFocusable = true
            contentDescription = getString(pickerTitleRes)
            background = colorSwatch(initialColor)
        }
        swatch.setOnClickListener {
            PanelColorPicker.show(this@FloatBallSettingsActivity, initialColor, getString(pickerTitleRes)) { color ->
                onColor(this@FloatBallSettingsActivity, color)
                swatch.background = colorSwatch(color)
                if (refreshAppearance) updateFloatBallAppearance() else updateFloatBall()
            }
        }
        row.addView(swatch, LinearLayout.LayoutParams(dp(42), dp(32)).apply {
            marginStart = dp(10)
        })
        parent.addView(row)
    }

    private fun colorSwatch(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(9).toFloat()
        setStroke(dp(1), GlassUi.TEXT_SECONDARY)
    }

    private fun edgeHideCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(cardTitle(getString(R.string.float_ball_edge_hide)))
        addView(hint(getString(R.string.float_ball_edge_hide_description)))
        val options = LinearLayout(this@FloatBallSettingsActivity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (AppPrefs.floatBallEdgeHideEnabled(this@FloatBallSettingsActivity)) {
                View.VISIBLE
            } else View.GONE
        }
        addView(GlassUi.switch(
            this@FloatBallSettingsActivity,
            AppPrefs.floatBallEdgeHideEnabled(this@FloatBallSettingsActivity)
        ) { enabled ->
            AppPrefs.setFloatBallEdgeHideEnabled(this@FloatBallSettingsActivity, enabled)
            options.visibility = if (enabled) View.VISIBLE else View.GONE
            updateFloatBall()
        }.apply {
            text = "Bật ẩn vào thanh bên"
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        options.addView(orientationSection(landscape = false, title = "Áp dụng cho màn hình dọc"))
        options.addView(orientationSection(landscape = true, title = "Áp dụng cho màn hình ngang"))
        options.addView(GlassUi.switch(
            this@FloatBallSettingsActivity,
            AppPrefs.floatBallAutoMirror(this@FloatBallSettingsActivity)
        ) { enabled ->
            AppPrefs.setFloatBallAutoMirror(this@FloatBallSettingsActivity, enabled)
            updateFloatBall()
        }.apply {
            text = getString(R.string.float_ball_auto_mirror)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        options.addView(hint(getString(R.string.float_ball_auto_mirror_description)))
        addView(options)
    }

    private fun orientationSection(landscape: Boolean, title: String): LinearLayout {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        val sliderBlock = edgeSliderBlock(landscape).apply {
            visibility = if (AppPrefs.floatBallEdgeHideForOrientation(this@FloatBallSettingsActivity, landscape)) {
                View.VISIBLE
            } else View.GONE
        }
        section.addView(GlassUi.switch(
            this,
            AppPrefs.floatBallEdgeHideForOrientation(this, landscape)
        ) { enabled ->
            AppPrefs.setFloatBallEdgeHideForOrientation(this, landscape, enabled)
            sliderBlock.visibility = if (enabled) View.VISIBLE else View.GONE
            updateFloatBall()
        }.apply {
            text = title
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        section.addView(sliderBlock)
        return section
    }

    private fun edgeSliderBlock(landscape: Boolean): LinearLayout {
        val block = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(6))
        }
        val valueLabel = GlassUi.bodyText(this, "", 13f, GlassUi.ACCENT, true)
        val saved = AppPrefs.floatBallEdgeValue(this, landscape)
        valueLabel.text = edgeValueText(saved)
        block.addView(valueLabel)
        val (container, bar) = GlassUi.notchedSlider(this)
        bar.max = 200
        bar.progress = saved + 100
        GlassUi.setSliderValueRange(bar, -100.0)
        block.addView(container)
        block.addView(hint("Kéo sang trái hoặc phải để chọn cạnh ẩn. Mốc giữa = không ẩn."))
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                var value = progress - 100
                if (abs(value) <= 5) value = 0
                AppPrefs.setFloatBallEdgeValue(this@FloatBallSettingsActivity, landscape, value)
                valueLabel.text = edgeValueText(value)
                updateFloatBall()
            }

            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) {
                val progress = bar?.progress ?: 100
                if (abs(progress - 100) <= 5) bar?.progress = 100
            }
        })
        return block
    }

    private fun edgeValueText(value: Int): String = when {
        value == 0 -> "Không ẩn — bóng nổi giữ nguyên vị trí."
        value < 0 -> "Ẩn cạnh trái ${abs(value)}%."
        else -> "Ẩn cạnh phải $value%."
    }

    private fun gifAnimationControls(): LinearLayout {
        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val idleOptions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        controls.addView(GlassUi.switch(
            this,
            AppPrefs.floatBallGifPlayEnabled(this)
        ) { enabled ->
            AppPrefs.setFloatBallGifPlayEnabled(this, enabled)
            idleOptions.visibility = if (enabled && AppPrefs.floatBallGifPauseWhenIdle(this)) {
                View.VISIBLE
            } else View.GONE
            updateFloatBall()
        }.apply {
            text = getString(R.string.float_ball_play_gif)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addHint(controls, getString(R.string.float_ball_play_gif_description))
        controls.addView(GlassUi.switch(
            this,
            AppPrefs.floatBallGifPauseWhenIdle(this)
        ) { enabled ->
            AppPrefs.setFloatBallGifPauseWhenIdle(this, enabled)
            idleOptions.visibility = if (AppPrefs.floatBallGifPlayEnabled(this) && enabled) {
                View.VISIBLE
            } else View.GONE
            updateFloatBall()
        }.apply {
            text = getString(R.string.float_ball_gif_pause_idle)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addHint(controls, getString(R.string.float_ball_gif_pause_idle_description))
        val idleValue = label(
            getString(R.string.float_ball_gif_idle_seconds, AppPrefs.floatBallGifIdleSeconds(this)),
            13,
            GlassUi.ACCENT,
            true
        )
        idleOptions.addView(idleValue)
        idleOptions.addView(GlassUi.slider(this).apply {
            max = 25
            progress = AppPrefs.floatBallGifIdleSeconds(this@FloatBallSettingsActivity) - 5
            GlassUi.setSliderValueRange(this, 5.0, unit = " s")
            setOnSeekBarChangeListener(simpleListener { value ->
                val seconds = value + 5
                AppPrefs.setFloatBallGifIdleSeconds(this@FloatBallSettingsActivity, seconds)
                idleValue.text = getString(R.string.float_ball_gif_idle_seconds, seconds)
                updateFloatBall()
            })
        })
        idleOptions.visibility = if (
            AppPrefs.floatBallGifPlayEnabled(this) && AppPrefs.floatBallGifPauseWhenIdle(this)
        ) View.VISIBLE else View.GONE
        controls.addView(idleOptions)
        return controls
    }

    private fun slideshowControls(): LinearLayout {
        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        controls.addView(GlassUi.switch(
            this,
            AppPrefs.floatBallSlideshowEnabled(this)
        ) { enabled ->
            AppPrefs.setFloatBallSlideshowEnabled(this, enabled)
            updateFloatBall()
        }.apply {
            text = getString(R.string.float_ball_slideshow)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addHint(controls, getString(R.string.float_ball_slideshow_description))
        val intervalValue = label(
            getString(R.string.float_ball_slideshow_interval, AppPrefs.floatBallSlideshowIntervalSeconds(this)),
            13,
            GlassUi.ACCENT,
            true
        )
        controls.addView(intervalValue)
        controls.addView(GlassUi.slider(this).apply {
            max = 295
            progress = AppPrefs.floatBallSlideshowIntervalSeconds(this@FloatBallSettingsActivity) - 5
            GlassUi.setSliderValueRange(this, 5.0, unit = " s")
            setOnSeekBarChangeListener(simpleListener { value ->
                val seconds = value + 5
                AppPrefs.setFloatBallSlideshowIntervalSeconds(this@FloatBallSettingsActivity, seconds)
                intervalValue.text = getString(R.string.float_ball_slideshow_interval, seconds)
                updateFloatBall()
            })
        })
        controls.addView(GlassUi.switch(
            this,
            AppPrefs.floatBallSlideshowPauseWhenScreenOff(this)
        ) { enabled ->
            AppPrefs.setFloatBallSlideshowPauseWhenScreenOff(this, enabled)
            updateFloatBall()
        }.apply {
            text = getString(R.string.float_ball_slideshow_pause_screen_off)
            setTextColor(GlassUi.TEXT_PRIMARY)
        })
        addHint(controls, getString(R.string.float_ball_slideshow_pause_screen_off_description))
        return controls
    }

    private fun simpleListener(onChanged: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) onChanged(progress)
        }

        override fun onStartTrackingTouch(bar: SeekBar?) = Unit
        override fun onStopTrackingTouch(bar: SeekBar?) = Unit
    }

    private fun pickStaticImage() {
        if (!ImagePicker.start(this, REQUEST_STATIC, multiple = true)) {
            Toast.makeText(this, R.string.image_picker_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    private fun pickGifImage() {
        if (!ImagePicker.start(this, REQUEST_GIF, mime = "image/gif")) {
            Toast.makeText(this, R.string.image_picker_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    private fun openCrop(mode: AppPrefs.FloatBallIconMode) {
        val uri = if (mode == AppPrefs.FloatBallIconMode.GIF) AppPrefs.floatBallGifUri(this)
        else AppPrefs.floatBallStaticUris(this).firstOrNull()
        if (uri.isNullOrBlank()) return
        // The crop screen decodes the image in onCreate; keep the task from
        // being removed if that takes longer than HideFromRecents' delay.
        HideFromRecents.beginExternalResult()
        startActivityForResult(Intent(this, FloatBallIconCropActivity::class.java).apply {
            putExtra(FloatBallIconCropActivity.EXTRA_MODE, if (mode == AppPrefs.FloatBallIconMode.GIF) "gif" else "static")
            putExtra(FloatBallIconCropActivity.EXTRA_URI, uri)
        }, REQUEST_CROP)
    }

    @Deprecated("Handles the system picker result on supported Android versions")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        HideFromRecents.endExternalResult()
        if (requestCode == REQUEST_CROP) {
            refreshFloatBallIcon()
            return
        }
        if ((requestCode != REQUEST_STATIC && requestCode != REQUEST_GIF) || resultCode != RESULT_OK) return
        val mode = FloatBallIconImport.apply(this, data, requestCode == REQUEST_GIF) ?: return
        openCrop(mode)
        refreshFloatBallIcon()
        render()
    }

    private fun refreshFloatBallIcon() {
        if (FloatBallService.running) {
            startService(Intent(this, FloatBallService::class.java).apply {
                action = FloatBallService.ACTION_REFRESH_FLOAT_BALL_ICON
            })
        }
    }

    private fun updateFloatBall() {
        if (FloatBallService.running) {
            startService(Intent(this, FloatBallService::class.java).apply {
                action = FloatBallService.ACTION_UPDATE_FLOAT_BALL
            })
        }
    }

    private fun updateFloatBallAppearance() {
        if (FloatBallService.running) {
            startService(Intent(this, FloatBallService::class.java).apply {
                action = FloatBallService.ACTION_UPDATE_FLOAT_BALL_APPEARANCE
            })
        }
    }

    private fun updateIdleMode() {
        if (FloatBallService.running) {
            startService(Intent(this, FloatBallService::class.java).apply {
                action = FloatBallService.ACTION_UPDATE_IDLE_MODE
            })
        }
    }

    private fun cardTitle(text: String): TextView =
        GlassUi.cardTitle(this, text).apply {
            setPadding(0, 0, 0, dp(2))
        }

    private fun hint(text: String): TextView = label(text, 12, GlassUi.TEXT_MUTED).apply {
        setPadding(0, dp(4), 0, dp(6))
    }

    private fun addHint(parent: LinearLayout, text: String) {
        parent.addView(hint(text))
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
        private const val SETTINGS_TAB_BALL = "ball"
        private const val SETTINGS_TAB_IDLE = "idle"
        private const val REQUEST_STATIC = 101
        private const val REQUEST_GIF = 102
        private const val REQUEST_CROP = 103
    }
}
