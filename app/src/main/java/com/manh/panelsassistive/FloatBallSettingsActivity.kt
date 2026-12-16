package com.manh.panelsassistive

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class FloatBallSettingsActivity : Activity() {
    private var selectedSettingsTab = SETTINGS_TAB_BALL
    private var reopenIconManagerAfterCrop: AppPrefs.FloatBallIconMode? = null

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
        addView(cardTitle("Biểu tượng"))
        val mode = AppPrefs.floatBallIconMode(this@FloatBallSettingsActivity)
        addView(LinearLayout(this@FloatBallSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val typeChoices = LinearLayout(this@FloatBallSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(iconTab("Ảnh", mode == AppPrefs.FloatBallIconMode.STATIC) {
                    AppPrefs.setFloatBallIconMode(this@FloatBallSettingsActivity, AppPrefs.FloatBallIconMode.STATIC)
                    refreshFloatBallIcon()
                    render()
                }, LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginEnd = dp(4) })
                addView(iconTab("GIF", mode == AppPrefs.FloatBallIconMode.GIF) {
                    AppPrefs.setFloatBallIconMode(this@FloatBallSettingsActivity, AppPrefs.FloatBallIconMode.GIF)
                    refreshFloatBallIcon()
                    render()
                }, LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginStart = dp(4) })
            }
            addView(typeChoices, LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginEnd = dp(6) })
            val chosenUri = if (AppPrefs.floatBallUsesDefaultIcon(this@FloatBallSettingsActivity)) null
                else if (mode == AppPrefs.FloatBallIconMode.GIF) AppPrefs.floatBallGifUri(this@FloatBallSettingsActivity)
                else AppPrefs.floatBallStaticUris(this@FloatBallSettingsActivity).firstOrNull()
            addView(FrameLayout(this@FloatBallSettingsActivity).apply {
                background = GlassUi.tabSurface(this@FloatBallSettingsActivity, selected = true)
                isClickable = true
                isFocusable = true
                contentDescription = "Mở danh sách biểu tượng ${if (mode == AppPrefs.FloatBallIconMode.GIF) "GIF" else "ảnh"}"
                val icon = ImageView(this@FloatBallSettingsActivity).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    if (chosenUri == null) setImageResource(R.drawable.panels_assistive_ball)
                    else runCatching { setImageURI(android.net.Uri.parse(chosenUri)) }
                }
                addView(icon, FrameLayout.LayoutParams(dp(46), dp(46), Gravity.CENTER))
                addView(LucideGlyphView(this@FloatBallSettingsActivity, "chevron-down", GlassUi.TEXT_SECONDARY),
                    FrameLayout.LayoutParams(dp(16), dp(16), Gravity.BOTTOM or Gravity.END).apply {
                        setMargins(0, 0, dp(5), dp(5))
                    })
                setOnClickListener { showIconManager(mode) }
            }, LinearLayout.LayoutParams(0, dp(58), 1f).apply { marginStart = dp(6) })
        }, rowParams(top = 4))
    }

    private fun showIconManager(mode: AppPrefs.FloatBallIconMode) {
        var editing = false
        val isGif = mode == AppPrefs.FloatBallIconMode.GIF
        val sheet = GlassDialogs.sheet(
            this,
            if (isGif) "Biểu tượng GIF" else "Biểu tượng ảnh",
            "Biểu tượng mặc định luôn ở đầu danh sách và không thể xóa.",
            null
        )
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        sheet.content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(label("Chọn biểu tượng", 13, GlassUi.TEXT_SECONDARY, true),
                LinearLayout.LayoutParams(0, dp(40), 1f))
            addView(managerIconButton("pencil", "Sửa danh sách") {
                editing = !editing
                renderIconGrid(body, mode, editing, sheet)
            }, LinearLayout.LayoutParams(dp(40), dp(40)))
        })
        sheet.content.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            (resources.displayMetrics.heightPixels * 0.48f).toInt().coerceAtLeast(dp(240))
        ))
        if (isGif && AppPrefs.floatBallGifUris(this).isNotEmpty()) {
            sheet.content.addView(GlassUi.glassCard(this).apply {
                addView(cardTitle("Chạy GIF"))
                addView(gifAnimationControls())
            }, rowParams())
        } else if (!isGif && AppPrefs.floatBallStaticUris(this).size > 1) {
            sheet.content.addView(GlassUi.glassCard(this).apply {
                addView(cardTitle("Trình chiếu ảnh"))
                addView(slideshowControls())
            }, rowParams())
        }
        if (customIconCount(mode) > 0) {
            sheet.content.addView(GlassUi.actionButton(this, getString(R.string.crop_float_ball_icon)) {
                reopenIconManagerAfterCrop = mode
                sheet.dismiss()
                openCrop(mode)
            }, rowParams())
        }
        renderIconGrid(body, mode, editing, sheet)
        sheet.show()
    }

    private fun renderIconGrid(
        body: LinearLayout,
        mode: AppPrefs.FloatBallIconMode,
        editing: Boolean,
        sheet: GlassDialogs.Sheet
    ) {
        body.removeAllViews()
        val isGif = mode == AppPrefs.FloatBallIconMode.GIF
        val customUris = if (isGif) AppPrefs.floatBallGifUris(this)
            else AppPrefs.floatBallStaticUris(this)
        val useDefault = AppPrefs.floatBallUsesDefaultIcon(this)
        val cells = mutableListOf<View>()
        cells += iconGridCell(null, "Mặc định", selected = useDefault, editing = false) {
            AppPrefs.setFloatBallUsesDefaultIcon(this, true)
            AppPrefs.setFloatBallIconMode(this, AppPrefs.FloatBallIconMode.STATIC)
            refreshFloatBallIcon()
            render()
            sheet.dismiss()
        }
        customUris.forEachIndexed { index, uri ->
            val selected = !useDefault && AppPrefs.floatBallIconMode(this) == mode &&
                index == 0
            cells += iconGridCell(
                uri,
                if (isGif) (if (customUris.size > 1) "GIF ${index + 1}" else "GIF") else "Ảnh ${index + 1}",
                selected,
                editing
            ) {
                AppPrefs.setFloatBallUsesDefaultIcon(this, false)
                AppPrefs.setFloatBallIconMode(this, mode)
                if (index > 0) {
                    val reordered = customUris.toMutableList().apply {
                        add(0, removeAt(index))
                    }
                    if (isGif) AppPrefs.setFloatBallGifUris(this, reordered)
                    else {
                        AppPrefs.setFloatBallStaticUris(this, reordered)
                        AppPrefs.setFloatBallSlideshowEnabled(this, false)
                    }
                }
                refreshFloatBallIcon()
                render()
                sheet.dismiss()
            }.also { cell ->
                if (editing) {
                    addCornerAction(cell, "x", "Xóa biểu tượng") {
                        if (isGif) {
                            val previousMode = AppPrefs.floatBallIconMode(this)
                            val remainingGifs = customUris.filterIndexed { i, _ -> i != index }
                            saveManagedGifList(remainingGifs)
                            if (previousMode == AppPrefs.FloatBallIconMode.GIF && remainingGifs.isEmpty()) {
                                val remainingImages = AppPrefs.floatBallStaticUris(this)
                                AppPrefs.setFloatBallIconMode(this, AppPrefs.FloatBallIconMode.STATIC)
                                AppPrefs.setFloatBallUsesDefaultIcon(
                                    this,
                                    remainingImages.isEmpty()
                                )
                            }
                        } else {
                            saveManagedImageList(customUris.filterIndexed { i, _ -> i != index })
                        }
                        refreshFloatBallIcon()
                        renderIconGrid(body, mode, editing = true, sheet = sheet)
                    }
                    addCornerAction(cell, "move", "Di chuyển biểu tượng") {
                        showIconMoveControls(mode, index, customUris.size) {
                            renderIconGrid(body, mode, editing = true, sheet = sheet)
                        }
                    }
                }
            }
        }
        cells += iconGridCell(null, if (isGif) "＋ GIF" else "＋ Ảnh", false, false) {
            sheet.dismiss()
            val request = if (isGif) REQUEST_MANAGER_GIF else REQUEST_MANAGER_STATIC
            val mime = if (isGif) "image/gif" else "image/*"
            if (!ImagePicker.start(this, request, mime = mime, multiple = !isGif)) {
                Toast.makeText(this, R.string.image_picker_unavailable, Toast.LENGTH_LONG).show()
            }
        }
        cells.chunked(3).forEach { rowCells ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            rowCells.forEach { cell ->
                row.addView(cell, LinearLayout.LayoutParams(0, dp(104), 1f).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                })
            }
            repeat(3 - rowCells.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, dp(104), 1f))
            }
            body.addView(row)
        }
    }

    private fun iconGridCell(
        uri: String?,
        title: String,
        selected: Boolean,
        editing: Boolean,
        onClick: () -> Unit
    ): FrameLayout = FrameLayout(this).apply {
        background = GradientDrawable().apply {
            cornerRadius = dp(15).toFloat()
            setColor(if (selected) GlassUi.withAlpha(GlassUi.ACCENT, 0.22f) else 0x332B4053)
            setStroke(dp(if (selected) 2 else 1), if (selected) GlassUi.ACCENT else 0x557F98AF)
        }
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
        if (title.startsWith("＋")) {
            addView(LucideGlyphView(this@FloatBallSettingsActivity, "plus", GlassUi.ACCENT),
                FrameLayout.LayoutParams(dp(34), dp(34), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                    topMargin = dp(18)
                })
        } else {
            val preview = ImageView(this@FloatBallSettingsActivity).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                if (uri == null) setImageResource(R.drawable.panels_assistive_ball)
                else runCatching { setImageURI(android.net.Uri.parse(uri)) }
            }
            addView(preview, FrameLayout.LayoutParams(dp(54), dp(54), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = dp(8)
            })
        }
        addView(label(title, 11, if (selected) GlassUi.ACCENT else GlassUi.TEXT_PRIMARY, selected).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(24), Gravity.BOTTOM).apply {
            setMargins(dp(3), 0, dp(3), dp(4))
        })
    }

    private fun addCornerAction(cell: View, glyph: String, description: String, onClick: () -> Unit) {
        val frame = cell as? FrameLayout ?: return
        val action = managerIconButton(glyph, description, onClick)
        val gravity = if (glyph == "x") Gravity.TOP or Gravity.END else Gravity.BOTTOM or Gravity.END
        frame.addView(action, FrameLayout.LayoutParams(dp(28), dp(28), gravity).apply {
            setMargins(dp(2), dp(2), dp(2), dp(2))
        })
    }

    private fun managerIconButton(glyph: String, description: String, onClick: () -> Unit): FrameLayout =
        FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC24384B.toInt())
                setStroke(dp(1), 0x667FA0BB)
            }
            contentDescription = description
            isClickable = true
            isFocusable = true
            addView(LucideGlyphView(this@FloatBallSettingsActivity, glyph, GlassUi.TEXT_PRIMARY),
                FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER))
            setOnClickListener { onClick() }
        }

    private fun showIconMoveControls(
        mode: AppPrefs.FloatBallIconMode,
        index: Int,
        count: Int,
        onMoved: () -> Unit
    ) {
        val sheet = GlassDialogs.sheet(this, "Di chuyển biểu tượng", "Chọn vị trí trong danh sách.", null)
        val canUp = index > 0
        val canDown = index < count - 1
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(GlassUi.actionButton(this@FloatBallSettingsActivity, "↑", prominent = canUp) {
                moveManagedIcon(mode, index, index - 1)
                sheet.dismiss()
                onMoved()
            }.apply { isEnabled = canUp; alpha = if (canUp) 1f else 0.38f },
                LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(6) })
            addView(GlassUi.actionButton(this@FloatBallSettingsActivity, "↓", prominent = canDown) {
                moveManagedIcon(mode, index, index + 1)
                sheet.dismiss()
                onMoved()
            }.apply { isEnabled = canDown; alpha = if (canDown) 1f else 0.38f },
                LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        sheet.content.addView(controls)
        sheet.show()
    }

    private fun moveManagedIcon(mode: AppPrefs.FloatBallIconMode, from: Int, to: Int) {
        val icons = (if (mode == AppPrefs.FloatBallIconMode.GIF) AppPrefs.floatBallGifUris(this)
            else AppPrefs.floatBallStaticUris(this)).toMutableList()
        if (from !in icons.indices || to !in icons.indices) return
        icons.add(to, icons.removeAt(from))
        if (mode == AppPrefs.FloatBallIconMode.GIF) saveManagedGifList(icons)
        else saveManagedImageList(icons)
        refreshFloatBallIcon()
    }

    private fun saveManagedImageList(uris: List<String>) {
        val previousMode = AppPrefs.floatBallIconMode(this)
        val wasDefault = AppPrefs.floatBallUsesDefaultIcon(this)
        AppPrefs.setFloatBallStaticUris(this, uris)
        AppPrefs.setFloatBallIconMode(this, previousMode)
        AppPrefs.setFloatBallUsesDefaultIcon(
            this,
            if (wasDefault) true
            else previousMode == AppPrefs.FloatBallIconMode.STATIC && uris.isEmpty()
        )
    }

    private fun saveManagedGifList(uris: List<String>) {
        val previousMode = AppPrefs.floatBallIconMode(this)
        val wasDefault = AppPrefs.floatBallUsesDefaultIcon(this)
        AppPrefs.setFloatBallGifUris(this, uris)
        AppPrefs.setFloatBallIconMode(this, previousMode)
        AppPrefs.setFloatBallUsesDefaultIcon(
            this,
            wasDefault || (previousMode == AppPrefs.FloatBallIconMode.GIF && uris.isEmpty() &&
                AppPrefs.floatBallStaticUris(this).isEmpty())
        )
    }

    private fun customIconCount(mode: AppPrefs.FloatBallIconMode): Int =
        if (mode == AppPrefs.FloatBallIconMode.GIF) AppPrefs.floatBallGifUris(this).size
        else AppPrefs.floatBallStaticUris(this).size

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
        backgroundControls.addView(GlassUi.paletteRow(
            context,
            AppPrefs.panelPalette,
            AppPrefs.floatBallBackgroundColor(context),
            getString(R.string.float_ball_background_color),
            opacityPercent = AppPrefs.floatBallBackgroundOpacity(context),
            opacityTitle = getString(R.string.radial_menu_background_opacity),
            onOpacityChanged = { value ->
                AppPrefs.setFloatBallBackgroundOpacity(context, value)
                updateFloatBallAppearance()
            }
        ) { color ->
            val previous = AppPrefs.floatBallBackgroundColor(context)
            AppPrefs.setFloatBallBackgroundColor(context, Color.argb(
                Color.alpha(previous), Color.red(color), Color.green(color), Color.blue(color)
            ))
            updateFloatBallAppearance()
        })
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
                100,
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
            100,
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
        var currentColor = initialColor
        val swatch = View(this).apply {
            background = colorSwatch(initialColor)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GlassUi.fieldBackground(this@FloatBallSettingsActivity, 14)
            minimumHeight = dp(46)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isClickable = true
            isFocusable = true
            contentDescription = getString(pickerTitleRes)
            setOnClickListener {
                PanelColorPicker.show(
                    this@FloatBallSettingsActivity,
                    currentColor,
                    getString(pickerTitleRes)
                ) { color ->
                    currentColor = color
                    onColor(this@FloatBallSettingsActivity, color)
                    swatch.background = colorSwatch(color)
                    if (refreshAppearance) updateFloatBallAppearance() else updateFloatBall()
                }
            }
        }
        row.addView(label(getString(titleRes), 13, GlassUi.TEXT_SECONDARY),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(swatch, LinearLayout.LayoutParams(dp(42), dp(32)).apply {
            marginStart = dp(10)
        })
        parent.addView(row, rowParams())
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
            render()
            reopenIconManagerAfterCrop?.let { mode ->
                reopenIconManagerAfterCrop = null
                showIconManager(mode)
            }
            return
        }
        val managedPicker = requestCode == REQUEST_MANAGER_STATIC || requestCode == REQUEST_MANAGER_GIF
        if (!managedPicker || resultCode != RESULT_OK) return
        val isGif = requestCode == REQUEST_MANAGER_GIF
        val mode = FloatBallIconImport.apply(
            this,
            data,
            isGif,
            append = true
        ) ?: return
        refreshFloatBallIcon()
        render()
        if (managedPicker) showIconManager(mode)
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
        private const val REQUEST_CROP = 103
        private const val REQUEST_MANAGER_STATIC = 104
        private const val REQUEST_MANAGER_GIF = 105
    }
}
