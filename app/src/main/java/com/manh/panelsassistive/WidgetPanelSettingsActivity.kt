package com.manh.panelsassistive

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextWatcher
import android.text.Editable
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.ceil

class WidgetPanelSettingsActivity : Activity() {
    private val foreground = GlassUi.TEXT_PRIMARY
    private val secondary = GlassUi.TEXT_SECONDARY
    private val pageColor = GlassUi.PAGE_COLOR
    private var landscape = false
    /** True when this editor edits the side panel set ("Bảng thanh bên"). */
    private var side = false
    private lateinit var host: AppWidgetHost
    private lateinit var panelSelectorName: TextView
    private lateinit var panelSelectorCaption: TextView
    private lateinit var previewGrid: FrameLayout
    private lateinit var previewCenterSurface: FrameLayout
    private lateinit var previewScroll: HorizontalScrollView
    /** Visible window of the preview; the content inside it can be dragged. */
    private var previewViewport: FrameLayout? = null
    private var previewContent: View? = null
    private var previewPanX = 0
    private var previewPanY = 0
    private var previewPanPage: String? = null
    private var previewPanCenter = true
    private enum class EditMode { NONE, ALL, MOVE, RESIZE, DELETE, ICON }
    private var editMode = EditMode.NONE
    /** Tile picked by the icon tool; only that tile shows the icon button. */
    private var selectedItemId: String? = null
    private val editingPreview: Boolean
        get() = editMode != EditMode.NONE
    private var refreshEditorButtons: (() -> Unit)? = null
    private var previewHostListening = false
    private val popupChips = mutableListOf<Pair<Int, View>>()
    private val panelRefreshHandler = Handler(Looper.getMainLooper())
    private val panelRefreshRunnable = Runnable {
        FloatBallService.refreshPanelLayout(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        landscape = intent.getBooleanExtra(EXTRA_LANDSCAPE_LAYOUT, false)
        side = intent.getBooleanExtra(EXTRA_SIDE_PANEL, false)
        window.statusBarColor = pageColor
        window.navigationBarColor = pageColor
        host = AppWidgetHost(applicationContext, FloatBallService.WIDGET_HOST_ID)
        startPreviewHost()
        render()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (landscape &&
            newConfig.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
        ) {
            finish()
            startActivity(
                Intent(this, WidgetPanelSettingsActivity::class.java)
                    .putExtra(EXTRA_SIDE_PANEL, side)
            )
            return
        }
        if (!landscape &&
            newConfig.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE &&
            AppPrefs.landscapeWidgetLayoutEnabled(this)
        ) {
            landscape = true
        }
        render()
    }

    override fun onDestroy() {
        panelRefreshHandler.removeCallbacks(panelRefreshRunnable)
        stopPreviewHost()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        startPreviewHost()
        if (::previewGrid.isInitialized) render()
    }

    override fun onPause() {
        // Previews only stay live while this screen is in front.
        stopPreviewHost()
        super.onPause()
    }

    private fun startPreviewHost() {
        if (previewHostListening) return
        try {
            host.startListening()
            previewHostListening = true
        } catch (error: Exception) {
            Log.e(TAG, "Unable to start widget previews", error)
            Toast.makeText(this, R.string.widget_host_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    private fun stopPreviewHost() {
        if (!previewHostListening) return
        try {
            host.stopListening()
        } catch (error: Exception) {
            Log.w(TAG, "Unable to stop widget preview host", error)
        }
        previewHostListening = false
    }

    private fun render() {
        val waitingForRotation = landscape &&
            resources.configuration.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(28))
        }
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(text(getString(R.string.brand_name), 11, GlassUi.ACCENT, true).apply {
                letterSpacing = 0.18f
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(GlassUi.homeButton(this@WidgetPanelSettingsActivity),
                LinearLayout.LayoutParams(dp(36), dp(36)))
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        content.addView(text(
            when {
                side && landscape -> "Bảng thanh bên khi ngang"
                side -> "Bảng thanh bên"
                landscape -> getString(R.string.landscape_panel_editor)
                else -> getString(R.string.widget_panel_editor)
            },
            24,
            foreground,
            true
        ).apply { setPadding(0, dp(6), 0, dp(12)) })
        if (side) {
            content.addView(text(
                "Bản sao riêng của bảng tiện ích. Bảng mở bám vào bên trái hoặc phải màn hình.",
                13,
                secondary
            ).apply { setPadding(0, 0, 0, dp(12)) })
        }
        if (waitingForRotation) {
            content.addView(text(getString(R.string.rotate_to_edit_landscape), 15, secondary))
            content.addView(button(R.string.back_to_portrait_panels) {
                finish()
                startActivity(
                    Intent(this, WidgetPanelSettingsActivity::class.java)
                        .putExtra(EXTRA_SIDE_PANEL, side)
                )
            })
            GlassUi.setPageContent(this, glassPage(content))
            return
        }
        // One switch decides whether the landscape set exists, for the widget
        // panel and the side panel alike. The side handle's own landscape mode
        // only changes the bar size, never which panel set is used.
        if (landscape && !AppPrefs.landscapeWidgetLayoutEnabled(this)) {
            content.addView(text(getString(R.string.enable_landscape_panels_first), 15, secondary))
            GlassUi.setPageContent(this, glassPage(content))
            return
        }
        val showOrientationTabs = AppPrefs.landscapeWidgetLayoutEnabled(this)
        if (showOrientationTabs) content.addView(orientationTabs())
        content.addView(panelManagement())
        content.addView(backgroundCard())
        content.addView(settingsCard())
        content.addView(text(getString(R.string.panel_preview), 15, foreground, true).apply {
            setPadding(0, dp(18), 0, dp(8))
        })
        previewGrid = FrameLayout(this).apply {
            clipToPadding = false
            clipChildren = false
        }
        previewScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = false
            previewCenterSurface = FrameLayout(this@WidgetPanelSettingsActivity)
            addView(previewCenterSurface)
        }
        content.addView(previewScroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            lateinit var previewButton: FrameLayout
            lateinit var addButton: FrameLayout
            lateinit var editButton: FrameLayout
            lateinit var moveOnlyButton: FrameLayout
            lateinit var resizeOnlyButton: FrameLayout
            lateinit var deleteOnlyButton: FrameLayout
            lateinit var iconOnlyButton: FrameLayout
            lateinit var modeRow: LinearLayout
            fun refreshButtons() {
                previewButton.background = GlassUi.tabSurface(
                    this@WidgetPanelSettingsActivity,
                    editMode == EditMode.MOVE
                )
                addButton.background = GlassUi.tabSurface(
                    this@WidgetPanelSettingsActivity,
                    editMode == EditMode.RESIZE
                )
                editButton.background = GlassUi.tabSurface(
                    this@WidgetPanelSettingsActivity,
                    editMode == EditMode.ALL
                )
                moveOnlyButton.background = GlassUi.tabSurface(
                    this@WidgetPanelSettingsActivity,
                    editMode == EditMode.MOVE
                )
                resizeOnlyButton.background = GlassUi.tabSurface(
                    this@WidgetPanelSettingsActivity,
                    editMode == EditMode.RESIZE
                )
                deleteOnlyButton.background = GlassUi.tabSurface(
                    this@WidgetPanelSettingsActivity,
                    editMode == EditMode.DELETE
                )
                iconOnlyButton.background = GlassUi.tabSurface(
                    this@WidgetPanelSettingsActivity,
                    editMode == EditMode.ICON
                )
                // The icon tool hides the other three buttons; tapping a tile
                // then asks for that tile's icon and name.
                val iconTool = editMode == EditMode.ICON
                moveOnlyButton.visibility = if (iconTool) View.GONE else View.VISIBLE
                resizeOnlyButton.visibility = if (iconTool) View.GONE else View.VISIBLE
                deleteOnlyButton.visibility = if (iconTool) View.GONE else View.VISIBLE
                editButton.contentDescription = getString(
                    if (editingPreview) R.string.finish_editing_panel else R.string.edit_panel_items
                )
                modeRow.visibility = if (editingPreview) View.VISIBLE else View.GONE
            }
            refreshEditorButtons = { refreshButtons() }
            previewButton = editorButton("eye", R.string.preview_panel_outside_app) {
                previewPopup()
            }
            addButton = editorButton("plus", R.string.add_panel_item) {
                showAddItemDialog(nextAvailablePosition())
            }
            editButton = editorButton(
                "pencil",
                if (editingPreview) R.string.finish_editing_panel else R.string.edit_panel_items
            ) {
                toggleEditMode(EditMode.ALL)
            }
            moveOnlyButton = editorButton("move", R.string.move_panel_item) {
                toggleEditMode(EditMode.MOVE)
            }
            resizeOnlyButton = editorButton("expand", R.string.resize_panel_item) {
                toggleEditMode(EditMode.RESIZE)
            }
            deleteOnlyButton = editorButton("trash", R.string.remove_panel_item) {
                toggleEditMode(EditMode.DELETE)
            }
            iconOnlyButton = editorButton("image", R.string.panel_icon_tool) {
                toggleEditMode(EditMode.ICON)
            }
            val mainRow = LinearLayout(this@WidgetPanelSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                addView(previewButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                    marginEnd = dp(6)
                })
                addView(addButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                    setMargins(dp(6), 0, dp(6), 0)
                })
                addView(editButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                    marginStart = dp(6)
                })
            }
            // Four cells: move, resize, delete and the icon tool.
            modeRow = LinearLayout(this@WidgetPanelSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                addView(moveOnlyButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                    marginEnd = dp(4)
                })
                addView(resizeOnlyButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                    setMargins(dp(4), 0, dp(4), 0)
                })
                addView(deleteOnlyButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                    setMargins(dp(4), 0, dp(4), 0)
                })
                addView(iconOnlyButton, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                    marginStart = dp(4)
                })
            }
            addView(mainRow, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44)
            ))
            addView(modeRow, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44)
            ).apply { topMargin = dp(6) })
            refreshButtons()
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }
        GlassUi.setPageContent(this, glassPage(scroll))
        renderPanelPicker()
        renderPreview()
    }

    private fun editorButton(icon: String, description: Int, onClick: () -> Unit): FrameLayout =
        FrameLayout(this).apply {
            contentDescription = getString(description)
            isClickable = true
            isFocusable = true
            addView(
                LucideGlyphView(this@WidgetPanelSettingsActivity, icon, GlassUi.ACCENT),
                FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
            )
            setOnClickListener { onClick() }
        }

    private fun toggleEditMode(mode: EditMode) {
        editMode = when {
            mode == EditMode.ALL && editingPreview -> EditMode.NONE
            // A second tap on the icon tool goes back to the full tool set.
            mode == EditMode.ICON && editMode == EditMode.ICON -> EditMode.ALL
            editMode == mode -> EditMode.NONE
            else -> mode
        }
        if (editMode != EditMode.ICON) selectedItemId = null
        refreshEditorButtons?.invoke()
        renderPreview()
        Toast.makeText(
            this,
            when (editMode) {
                EditMode.NONE -> getString(R.string.panel_edit_off)
                EditMode.ALL -> getString(R.string.panel_edit_all)
                EditMode.MOVE -> getString(R.string.panel_edit_move)
                EditMode.RESIZE -> getString(R.string.panel_edit_resize)
                EditMode.DELETE -> getString(R.string.panel_edit_delete)
                EditMode.ICON -> getString(R.string.panel_icon_tool)
            },
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun glassPage(content: View): View = FrameLayout(this).apply {
        background = GlassUi.pageBackground()
        addView(content, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
    }

    private fun orientationTabs(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(orientationTab(getString(R.string.portrait_panels), !landscape) {
            finish()
            startActivity(
                Intent(this@WidgetPanelSettingsActivity, WidgetPanelSettingsActivity::class.java)
                    .putExtra(EXTRA_SIDE_PANEL, side)
            )
        }, LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(6) })
        addView(orientationTab(getString(R.string.landscape_panels), landscape) {
            finish()
            startActivity(
                Intent(this@WidgetPanelSettingsActivity, WidgetPanelSettingsActivity::class.java)
                    .putExtra(EXTRA_LANDSCAPE_LAYOUT, true)
                    .putExtra(EXTRA_SIDE_PANEL, side)
            )
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) }
    }

    private fun orientationTab(label: String, selected: Boolean, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 13f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(if (selected) GlassUi.ACCENT else secondary)
            background = GlassUi.tabSurface(this@WidgetPanelSettingsActivity, selected)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

    private fun panelManagement(): LinearLayout = glassCard().apply {
        panelSelectorName = text("", 15, this@WidgetPanelSettingsActivity.foreground, true)
        panelSelectorCaption = text("", 11, secondary).apply { setPadding(0, dp(3), 0, 0) }
        addView(LinearLayout(this@WidgetPanelSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GlassUi.fieldBackground(this@WidgetPanelSettingsActivity, 16)
            isClickable = true
            isFocusable = true
            setOnClickListener { showPanelPickerSheet() }
            addView(GlassUi.iconTile(
                this@WidgetPanelSettingsActivity,
                "layout-grid",
                sizeDp = 38,
                glyphDp = 20
            ))
            addView(LinearLayout(this@WidgetPanelSettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(8), 0)
                addView(panelSelectorName)
                addView(panelSelectorCaption)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                LucideGlyphView(
                    this@WidgetPanelSettingsActivity,
                    "chevron-down",
                    this@WidgetPanelSettingsActivity.foreground
                ),
                LinearLayout.LayoutParams(dp(18), dp(18))
            )
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        addView(LinearLayout(this@WidgetPanelSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
            val actions: List<Triple<String, Int, () -> Unit>> = listOf(
                Triple("plus", R.string.add_panel, { addPanel() }),
                Triple("pencil", R.string.rename_panel, { renamePanel() }),
                Triple("copy", R.string.duplicate_panel, { duplicatePanel() }),
                Triple("trash", R.string.delete_panel, { deletePanel() })
            )
            actions.forEachIndexed { index, (icon, description, action) ->
                addView(panelIconAction(icon, description, action),
                    LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                        if (index > 0) marginStart = dp(6)
                    })
            }
        })
    }

    /** Icon-only panel action (add / rename / delete) with a hidden label for talkback. */
    private fun panelIconAction(icon: String, description: Int, action: () -> Unit): View =
        FrameLayout(this).apply {
            background = GlassUi.fieldBackground(this@WidgetPanelSettingsActivity, 14)
            contentDescription = getString(description)
            isClickable = true
            isFocusable = true
            addView(
                LucideGlyphView(
                    this@WidgetPanelSettingsActivity,
                    icon,
                    this@WidgetPanelSettingsActivity.foreground
                ),
                FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
            )
            setOnClickListener { action() }
        }

    private fun backgroundCard(): LinearLayout = glassCard().apply {
        val page = selectedPage()
        addView(text("Nền bảng", 16, this@WidgetPanelSettingsActivity.foreground, true))
        addView(text(
            "Mỗi bảng có nền, bo góc, viền và làm mờ riêng; chỉnh bảng nào chỉ đổi bảng đó. " +
                "Bảng mới tự nhận một màu nền mới.",
            12,
            secondary
        ).apply { setPadding(0, dp(6), 0, dp(2)) })
        popupChips.clear()
        addView(GlassUi.paletteRow(
            this@WidgetPanelSettingsActivity,
            AppPrefs.panelPalette,
            page.backgroundColor,
            "Nền bảng",
            popupChips,
            opacityPercent = page.backgroundOpacity,
            opacityTitle = "Độ trong suốt nền",
            onOpacityChanged = { opacity ->
                updatePage { it.copy(backgroundOpacity = opacity) }
                refreshPopupSurface()
            }
        ) { color ->
            updatePage { it.copy(backgroundColor = color) }
            refreshPopupSurface()
        })
        val cornerValue = text(
            "${page.cornerDp}dp",
            13,
            GlassUi.ACCENT,
            true
        )
        addView(text("Bo góc", 13, secondary, true).apply { setPadding(0, dp(12), 0, 0) })
        addView(cornerValue)
        addView(GlassUi.slider(this@WidgetPanelSettingsActivity).apply {
            max = 48
            progress = page.cornerDp
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    cornerValue.text = "${progress}dp"
                    updatePage { it.copy(cornerDp = progress) }
                    refreshPopupSurface()
                }

                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        })
        addView(GlassUi.divider(this@WidgetPanelSettingsActivity))
        addView(LinearLayout(this@WidgetPanelSettingsActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                text("Viền trắng", 14, this@WidgetPanelSettingsActivity.foreground, true),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            addView(GlassUi.switch(
                this@WidgetPanelSettingsActivity,
                page.borderEnabled
            ) { enabled ->
                updatePage { it.copy(borderEnabled = enabled) }
                refreshPopupSurface()
            }.apply { contentDescription = "Bật tắt viền trắng bảng tiện ích" })
        })
        addView(text(
            "Viền này chỉ thuộc bảng đang chọn, không ảnh hưởng các bảng khác. " +
                "Chỉnh độ đậm và độ dày riêng bên dưới.",
            12,
            GlassUi.TEXT_MUTED
        ))
        val borderAlphaValue = text("${borderAlphaPercent(page)}%", 13, GlassUi.ACCENT, true)
        addView(text("Độ đậm viền", 13, secondary, true).apply { setPadding(0, dp(12), 0, 0) })
        addView(borderAlphaValue)
        addView(GlassUi.slider(this@WidgetPanelSettingsActivity).apply {
            max = 100
            progress = borderAlphaPercent(page)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    borderAlphaValue.text = "$progress%"
                    updatePage {
                        it.copy(borderAlpha = (progress * 255 / 100).coerceIn(0, 255))
                    }
                    refreshPopupSurface()
                }

                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        })
        val borderWidthValue = text(
            borderWidthLabel(page.borderWidthDp),
            13,
            GlassUi.ACCENT,
            true
        )
        addView(text("Độ dày viền", 13, secondary, true).apply { setPadding(0, dp(12), 0, 0) })
        addView(borderWidthValue)
        addView(GlassUi.slider(this@WidgetPanelSettingsActivity).apply {
            max = 5
            progress = borderWidthProgress(page)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val width = 0.5f + progress * 0.5f
                    borderWidthValue.text = borderWidthLabel(width)
                    updatePage { it.copy(borderWidthDp = width) }
                    refreshPopupSurface()
                }

                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        })
        addView(widgetBlurSection(page))
    }

    private fun widgetBlurSection(page: WidgetPanelPage): LinearLayout =
        LinearLayout(this@WidgetPanelSettingsActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(GlassUi.divider(this@WidgetPanelSettingsActivity))
            addView(text("Làm mờ nền bảng", 13, secondary, true))
            addView(text(
                "Tách riêng với mục Hiệu ứng và chỉ áp dụng cho bảng đang chọn; có thể chọn mờ toàn màn hình hoặc chỉ trong phạm vi bảng. Cách kích hoạt (mặc định/Trợ năng/nhà phát triển/Shizuku) dùng chung trong Hiệu ứng.",
                12,
                GlassUi.TEXT_MUTED
            ).apply { setPadding(0, dp(4), 0, dp(2)) })
            val supported = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
            val enabled = page.blurEnabled && supported
            val blurValue = text(
                page.blurRadius.toString(),
                13,
                GlassUi.ACCENT,
                true
            )
            val blurSlider = GlassUi.slider(this@WidgetPanelSettingsActivity).apply {
                max = 80
                progress = page.blurRadius
                isEnabled = enabled
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (!fromUser) return
                        blurValue.text = progress.toString()
                        updatePage { it.copy(blurRadius = progress) }
                        refreshPopupSurface()
                    }

                    override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                    override fun onStopTrackingTouch(bar: SeekBar?) = Unit
                })
            }
            val controls = LinearLayout(this@WidgetPanelSettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
                visibility = if (enabled) View.VISIBLE else View.GONE
            }
            val scopeRow = LinearLayout(this@WidgetPanelSettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
            }
            lateinit var screenChip: TextView
            lateinit var panelChip: TextView
            fun refreshScope() {
                val panel = selectedPage().blurScope == AppPrefs.BLUR_SCOPE_PANEL
                screenChip.isSelected = !panel
                screenChip.setTextColor(if (!panel) GlassUi.ACCENT else GlassUi.TEXT_MUTED)
                screenChip.background = GlassUi.tabSurface(this@WidgetPanelSettingsActivity, !panel)
                panelChip.isSelected = panel
                panelChip.setTextColor(if (panel) GlassUi.ACCENT else GlassUi.TEXT_MUTED)
                panelChip.background = GlassUi.tabSurface(this@WidgetPanelSettingsActivity, panel)
            }
            fun chooseScope(panel: Boolean) {
                updatePage {
                    it.copy(
                        blurScope = if (panel) {
                            AppPrefs.BLUR_SCOPE_PANEL
                        } else {
                            AppPrefs.BLUR_SCOPE_SCREEN
                        }
                    )
                }
                refreshScope()
                refreshPopupSurface()
            }
            screenChip = chip(getString(R.string.popup_blur_scope_screen)) { chooseScope(false) }
            panelChip = chip(getString(R.string.popup_blur_scope_panel)) { chooseScope(true) }
            // Full-width rows: the two scopes used to share one line and long
            // Vietnamese labels were clipped at the ends.
            scopeRow.addView(screenChip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44)
            ))
            scopeRow.addView(panelChip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44)
            ).apply { topMargin = dp(6) })
            controls.addView(text("Chọn phạm vi làm mờ", 13, secondary, true).apply {
                setPadding(0, dp(10), 0, dp(5))
            })
            controls.addView(scopeRow)
            controls.addView(blurValue.apply { setPadding(0, dp(8), 0, 0) })
            controls.addView(blurSlider)
            refreshScope()
            addView(GlassUi.switch(this@WidgetPanelSettingsActivity, enabled) { on ->
                updatePage { it.copy(blurEnabled = on) }
                controls.visibility = if (on) View.VISIBLE else View.GONE
                blurSlider.isEnabled = on
                refreshPopupSurface()
            }.apply {
                text = "Bật làm mờ"
                setTextColor(this@WidgetPanelSettingsActivity.foreground)
                setPadding(0, dp(6), 0, dp(6))
                isEnabled = supported
            })
            addView(controls)
            when {
                !supported -> addView(
                    text("Android trên máy này cũ hơn 12 nên không có làm mờ thời gian thực.", 12, GlassUi.TEXT_MUTED)
                )
                page.blurEnabled && !WindowBlur.enabled(this@WidgetPanelSettingsActivity) -> addView(
                    text(
                        "Hệ thống đang tắt làm mờ cửa sổ (tiết kiệm pin, giảm chuyển động hoặc mục \"Cho phép làm mờ cửa sổ\" trong Tùy chọn nhà phát triển đang tắt). Bảng dùng kính đặc; muốn bảng vẫn mờ, chọn chế độ Dùng Trợ năng trong Hiệu ứng.",
                        12,
                        GlassUi.ACCENT
                    ).apply { setPadding(0, dp(4), 0, 0) }
                )
            }
        }

    private fun updatePreviewBackground() {
        if (!::previewGrid.isInitialized) return
        val page = selectedPage()
        val color = page.backgroundColor
        val alpha = (page.backgroundOpacity.coerceIn(0, 100) * 255 / 100).coerceIn(0, 255)
        previewGrid.background = GradientDrawable().apply {
            setColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)))
            cornerRadius = dp(page.cornerDp).toFloat()
            GlassUi.applyWidgetPanelBorder(
                this@WidgetPanelSettingsActivity,
                this,
                page.borderEnabled,
                page.borderAlpha,
                page.borderWidthDp
            )
        }
        updatePopupChips(color)
    }

    private fun borderAlphaPercent(page: WidgetPanelPage): Int = page.borderAlpha * 100 / 255

    /** 0..5 maps to 0.5dp..3dp. */
    private fun borderWidthProgress(page: WidgetPanelPage): Int =
        ((page.borderWidthDp - 0.5f) / 0.5f).toInt().coerceIn(0, 5)

    private fun borderWidthLabel(width: Float): String {
        val rounded = (width * 2).toInt() / 2f
        return if (rounded % 1f == 0f) "${rounded.toInt()}dp" else "$rounded dp"
    }

    private fun updatePopupChips(color: Int) {
        popupChips.forEach { (swatch, chip) ->
            GlassUi.paintSwatch(this, chip, swatch, swatch == color)
        }
    }

    private fun refreshPopupSurface() {
        FloatBallService.refreshPopupAppearance(this)
    }

    private fun settingsCard(): LinearLayout = glassCard().apply {
        // The triple tap opens this widget panel editor only, so the side panel
        // editor must not show the switch.
        if (!side) {
            addView(styledSwitch(
                R.string.quick_panel_settings,
                AppPrefs.quickPanelSettingsEnabled(this@WidgetPanelSettingsActivity)
            ) { checked ->
                AppPrefs.setQuickPanelSettingsEnabled(this@WidgetPanelSettingsActivity, checked)
            })
            addView(text(getString(R.string.quick_panel_settings_description), 12, secondary).apply {
                setPadding(0, dp(2), 0, dp(6))
            })
        }
        addView(styledSwitch(R.string.show_panel_labels, AppPrefs.showPanelLabels(this@WidgetPanelSettingsActivity)) { checked ->
            AppPrefs.setShowPanelLabels(this@WidgetPanelSettingsActivity, checked)
            renderPreview()
            schedulePanelRefresh()
        })
        addView(styledSwitch(R.string.close_panel_after_tap, AppPrefs.closePanelAfterTap(this@WidgetPanelSettingsActivity)) { checked ->
            AppPrefs.setClosePanelAfterTap(this@WidgetPanelSettingsActivity, checked)
        })
        addView(styledSwitch(R.string.hold_toolbox, AppPrefs.holdToolbox(this@WidgetPanelSettingsActivity)) { checked ->
            AppPrefs.setHoldToolbox(this@WidgetPanelSettingsActivity, checked)
        })
        addView(text(getString(R.string.hold_toolbox_description), 12, secondary).apply {
            setPadding(0, dp(2), 0, dp(6))
        })
        addView(styledSwitch(R.string.panel_free_mode, AppPrefs.panelFreeMode(this@WidgetPanelSettingsActivity)) { checked ->
            AppPrefs.setPanelFreeMode(this@WidgetPanelSettingsActivity, checked)
            renderPreview()
            schedulePanelRefresh()
        })
        addView(text(getString(R.string.panel_free_mode_description), 12, secondary).apply {
            setPadding(0, dp(2), 0, dp(6))
        })
        addView(valueControl(
            getString(R.string.grid_cell_width),
            selectedPage().cellWidthDp,
            20,
            120,
            icon = "move-horizontal"
        ) { value -> updatePage { it.copy(cellWidthDp = value, rowHeightDp = value) } })
        addView(valueControl(
            getString(R.string.panel_columns),
            selectedPage().columns.coerceAtMost(AppPrefs.maxGridColumns(landscape)),
            2,
            AppPrefs.maxGridColumns(landscape),
            icon = "columns-3"
        ) { value -> updatePage { it.copy(columns = value) } })
        addView(valueControl(
            getString(R.string.panel_rows),
            selectedPage().rows.coerceAtMost(AppPrefs.maxGridRows(landscape)),
            1,
            AppPrefs.maxGridRows(landscape),
            icon = "rows-3"
        ) { value -> updatePage { it.copy(rows = value) } })
        addView(text(getString(R.string.panel_area_size), 14, secondary).apply {
            setPadding(0, dp(14), 0, dp(6))
        })
        addView(panelAreaControl())
        if (!landscape) {
            addView(styledSwitch(
                R.string.separate_landscape_layout,
                AppPrefs.landscapeWidgetLayoutEnabled(this@WidgetPanelSettingsActivity)
            ) { checked ->
                AppPrefs.setLandscapeWidgetLayoutEnabled(this@WidgetPanelSettingsActivity, checked)
                render()
            })
        }
    }

    private fun panelAreaControl(): View {
        val page = selectedPage()
        fun input(value: Int, hint: Int) = EditText(this).apply {
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(value.toString())
            setHint(hint)
            setHintTextColor(secondary)
            setTextColor(this@WidgetPanelSettingsActivity.foreground)
            gravity = Gravity.CENTER
            background = GlassUi.fieldBackground(this@WidgetPanelSettingsActivity, 14)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val columns = input(page.areaColumns, R.string.panel_area_columns_hint)
        val rows = input(page.areaRows, R.string.panel_area_rows_hint)
        val padding = input(page.areaPaddingDp, R.string.panel_area_padding_hint)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(LinearLayout(this@WidgetPanelSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(columns, LinearLayout.LayoutParams(0, dp(48), 1f))
                addView(text("×", 16, this@WidgetPanelSettingsActivity.foreground).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(10), 0, dp(10), 0)
                })
                addView(rows, LinearLayout.LayoutParams(0, dp(48), 1f))
            })
            addView(LinearLayout(this@WidgetPanelSettingsActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, 0)
                addView(text("+", 16, this@WidgetPanelSettingsActivity.foreground).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, 0, dp(10), 0)
                })
                addView(padding, LinearLayout.LayoutParams(0, dp(48), 1f))
                addView(text("dp", 13, secondary).apply {
                    setPadding(dp(8), 0, dp(10), 0)
                })
                addView(button(R.string.panel_apply) {
                    val areaColumns = columns.text.toString().toIntOrNull()
                    val areaRows = rows.text.toString().toIntOrNull()
                    val areaPadding = padding.text.toString().toIntOrNull()
                    if (areaColumns?.let { it in 1..30 } != true ||
                        areaRows?.let { it in 1..30 } != true ||
                        areaPadding?.let { it in 0..100 } != true
                    ) {
                        Toast.makeText(this@WidgetPanelSettingsActivity, R.string.panel_area_invalid, Toast.LENGTH_SHORT).show()
                        return@button
                    }
                    updatePage {
                        it.copy(
                            areaColumns = areaColumns!!,
                            areaRows = areaRows!!,
                            areaPaddingDp = areaPadding!!
                        )
                    }
                }, LinearLayout.LayoutParams(0, dp(48), 1f))
            })
        }
    }

    private fun updatePage(transform: (WidgetPanelPage) -> WidgetPanelPage) {
        AppPrefs.updatePanel(this, landscape, transform(selectedPage()), side)
        if (::previewGrid.isInitialized) renderPreview()
        schedulePanelRefresh()
    }

    private fun schedulePanelRefresh() {
        panelRefreshHandler.removeCallbacks(panelRefreshRunnable)
        panelRefreshHandler.postDelayed(panelRefreshRunnable, 250L)
    }

    private fun valueControl(
        title: String,
        initial: Int,
        minimum: Int,
        maximum: Int,
        enabled: Boolean = true,
        icon: String? = null,
        onValue: (Int) -> Unit
    ): View {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isEnabled = enabled
            setPadding(0, dp(7), 0, dp(4))
        }
        var current = initial.coerceIn(minimum, maximum)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        if (icon != null) {
            header.addView(
                LucideGlyphView(this, icon, secondary),
                LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(8) }
            )
        }
        header.addView(text(title, 14, secondary), LinearLayout.LayoutParams(0, dp(36), 1f))
        val input = EditText(this).apply {
            setText(current.toString())
            setTextColor(this@WidgetPanelSettingsActivity.foreground)
            textSize = 14f
            gravity = Gravity.CENTER
            inputType = InputType.TYPE_CLASS_NUMBER
            background = GlassUi.fieldBackground(this@WidgetPanelSettingsActivity, 10)
            setPadding(dp(8), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(38))
            isEnabled = enabled
        }
        header.addView(input)
        container.addView(header)
        val seek = GlassUi.slider(this).apply {
            max = maximum - minimum
            progress = current - minimum
            isEnabled = enabled
        }
        var editing = false
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                current = minimum + progress
                if (!editing) {
                    editing = true
                    input.setText(current.toString())
                    input.setSelection(input.text.length)
                    editing = false
                }
                onValue(current)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (editing) return
                val value = s?.toString()?.toIntOrNull() ?: return
                if (value in minimum..maximum) {
                    current = value
                    seek.progress = current - minimum
                    onValue(current)
                }
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        input.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                current = (input.text.toString().toIntOrNull() ?: current).coerceIn(minimum, maximum)
                editing = true
                input.setText(current.toString())
                editing = false
                seek.progress = current - minimum
                onValue(current)
            }
        }
        container.addView(seek)
        return container
    }

    private fun renderPanelPicker() {
        val pages = AppPrefs.panelPages(this, landscape, side)
        val page = selectedPage()
        panelSelectorName.text = page.name
        panelSelectorCaption.text = if (pages.size <= 1) {
            "Bảng duy nhất · chạm để quản lý bảng"
        } else {
            "Bảng ${pages.indexOfFirst { it.id == page.id } + 1}/${pages.size} · chạm để chọn bảng"
        }
    }

    /** Glass panel chooser: tap a row to edit it, hold and drag to reorder, "…" for more. */
    private fun showPanelPickerSheet() {
        val sheet = GlassDialogs.sheet(
            this,
            "Chọn bảng",
            "Chạm để chỉnh bảng đó · nhấn giữ rồi kéo để đổi thứ tự · dấu … để đổi tên, nhân bản hoặc xoá."
        )
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun renderRows() {
            list.removeAllViews()
            AppPrefs.panelPages(this, landscape, side).forEachIndexed { index, page ->
                list.addView(panelPickerRow(page, index, sheet) {
                    renderRows()
                    renderPanelPicker()
                })
            }
        }
        sheet.content.addView(ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(list)
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(300)))
        renderRows()
        sheet.show()
    }

    @Suppress("DEPRECATION")
    private val dragOriginals = mutableMapOf<View, android.graphics.drawable.Drawable?>()

    private fun startPanelRowDrag(view: View, index: Int): Boolean {
        // Darken the row that is being moved so the user sees the source.
        dragOriginals[view] = view.background
        view.background = GlassUi.dragSurface(this, 12)
        val clip = ClipData.newPlainText("panel-index", index.toString())
        val shadow = View.DragShadowBuilder(view)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            view.startDragAndDrop(clip, shadow, view, 0)
        } else {
            view.startDrag(clip, shadow, view, 0)
        }
    }

    private fun panelPickerRow(
        page: WidgetPanelPage,
        index: Int,
        sheet: GlassDialogs.Sheet,
        onReordered: () -> Unit
    ): LinearLayout {
        val isCurrent = page.id == AppPrefs.currentPanelId(this, landscape, side)
        val items = page.items.size
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(4), dp(6))
            isClickable = true
            isFocusable = true
            tag = index
            setOnClickListener {
                AppPrefs.setCurrentPanel(this@WidgetPanelSettingsActivity, landscape, page.id, side)
                sheet.dismiss()
                render()
            }
            setOnLongClickListener {
                startPanelRowDrag(this, index)
            }
            setOnDragListener { target, event ->
                when (event.action) {
                    android.view.DragEvent.ACTION_DRAG_STARTED -> true
                    android.view.DragEvent.ACTION_DRAG_ENTERED -> {
                        target.alpha = 0.65f
                        true
                    }
                    android.view.DragEvent.ACTION_DRAG_EXITED -> {
                        target.alpha = 1f
                        true
                    }
                    android.view.DragEvent.ACTION_DROP -> {
                        val from = (event.localState as? View)?.tag as? Int
                        val to = target.tag as? Int
                        target.alpha = 1f
                        if (from != null && to != null && from != to) {
                            AppPrefs.movePanel(
                                this@WidgetPanelSettingsActivity,
                                landscape,
                                from,
                                to,
                                side
                            )
                            onReordered()
                        }
                        true
                    }
                    android.view.DragEvent.ACTION_DRAG_ENDED -> {
                        target.alpha = 1f
                        target.background = dragOriginals.remove(target)
                        true
                    }
                    else -> true
                }
            }
            addView(GlassUi.iconTile(this@WidgetPanelSettingsActivity, "layout-grid", 34, 18))
            addView(LinearLayout(this@WidgetPanelSettingsActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), 0, dp(6), 0)
                addView(text(
                    page.name,
                    14,
                    if (isCurrent) GlassUi.ACCENT
                    else this@WidgetPanelSettingsActivity.foreground,
                    true
                ))
                addView(text(
                    if (items == 0) "Bảng trống" else "$items mục · ${page.columns} cột × ${page.rows} hàng",
                    11,
                    secondary
                ).apply { setPadding(0, dp(2), 0, 0) })
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                LucideGlyphView(this@WidgetPanelSettingsActivity, "grip", secondary),
                LinearLayout.LayoutParams(dp(18), dp(18))
            )
            addView(panelIconAction("more-vertical", R.string.panel_actions) {
                sheet.dismiss()
                showPanelRowActions(page)
            }, LinearLayout.LayoutParams(dp(44), dp(40)))
        }
    }

    private fun showPanelRowActions(page: WidgetPanelPage) {
        val actions = listOf(
            GlassDialogs.Item("rename", getString(R.string.rename_panel), "Đổi tên bảng", glyph = "pencil"),
            GlassDialogs.Item("duplicate", getString(R.string.duplicate_panel), "Tạo một bản sao y hệt", glyph = "copy"),
            GlassDialogs.Item("delete", getString(R.string.delete_panel), "Xoá bảng và các mục bên trong", glyph = "trash")
        )
        GlassDialogs.show(this, page.name, actions) { item ->
            when (item.id) {
                "rename" -> renamePanel(page.id)
                "duplicate" -> duplicatePanel(page.id)
                "delete" -> deletePanel(page.id)
            }
        }
    }

    /**
     * Clamps the preview pan so the content never leaves blank space. A new page
     * starts centred horizontally and at the top, like the live panel.
     */
    private fun applyPreviewPan() {
        val viewport = previewViewport ?: return
        val content = previewContent ?: return
        val vw = viewport.width
        val vh = viewport.height
        val cw = content.width
        val ch = content.height
        if (vw <= 0 || vh <= 0 || cw <= 0 || ch <= 0) return
        if (previewPanCenter) {
            previewPanCenter = false
            previewPanX = if (cw > vw) (vw - cw) / 2 else 0
            previewPanY = 0
        }
        previewPanX = previewPanX.coerceIn(minOf(0, vw - cw), 0)
        previewPanY = previewPanY.coerceIn(minOf(0, vh - ch), 0)
        content.translationX = previewPanX.toFloat()
        content.translationY = previewPanY.toFloat()
    }

    private fun renderPreview() {
        if (!::previewGrid.isInitialized) return
        previewGrid.removeAllViews()
        val page = selectedPage()
        updatePreviewBackground()
        val columns = page.columns.coerceIn(2, 20)
        val showLabels = AppPrefs.showPanelLabels(this)
        val rows = maxOf(page.rows, page.items.maxOfOrNull { item ->
            (item.position.coerceAtLeast(0) / columns) +
                ceil(item.offsetY.coerceIn(0f, 0.95f) + item.spanY).toInt() +
                AppPrefs.labelRows(this, item.type)
        } ?: 1).coerceIn(1, 30)
        val grid = GridLayout(this).apply {
            columnCount = columns
            rowCount = rows
            setPadding(dp(2), dp(2), dp(2), dp(2))
            background = if (editingPreview) {
                PanelEditDialogs.guideBackground(
                    this@WidgetPanelSettingsActivity,
                    columns,
                    page.cellWidthDp,
                    page.rowHeightDp
                )
            } else {
                null
            }
        }
        val occupied = mutableSetOf<Int>()
        page.items.forEach { item ->
            val position = item.position.coerceAtLeast(0)
            val row = position / columns
            val column = position % columns
            if (row >= rows) return@forEach
            val offsetX = item.offsetX.coerceIn(0f, 0.95f)
            val offsetY = item.offsetY.coerceIn(0f, 0.95f)
            val labelRows = AppPrefs.labelRows(this, item.type)
            val spanX = item.spanX.coerceIn(
                1f,
                (columns - column - offsetX).coerceAtLeast(1f)
            )
            val spanY = item.spanY.coerceIn(
                1f,
                (rows - row - offsetY - labelRows).coerceAtLeast(1f)
            )
            // Fractional sizes draw exactly but reserve whole cells for the grid
            // so neighbouring tiles keep clear of the half cell. The name row
            // below the icon is reserved the same way.
            val occupiedX = ceil(offsetX + spanX).toInt().coerceAtLeast(1)
                .coerceAtMost(columns - column)
            val occupiedY = (ceil(offsetY + spanY).toInt().coerceAtLeast(1) + labelRows)
                .coerceAtMost(rows - row)
            for (dy in 0 until occupiedY) {
                for (dx in 0 until occupiedX) {
                    occupied.add((row + dy) * columns + column + dx)
                }
            }
            val tile = previewTile(item, position, spanX, spanY)
            // The holder reserves the full (ceil) slot; the tile is drawn at the
            // exact fractional size at the top-start so the half cell stays clear.
            val holder = FrameLayout(this).apply {
                clipChildren = false
                clipToPadding = false
                addView(tile, FrameLayout.LayoutParams(
                    PanelViewportMetrics.spanPx(
                        this@WidgetPanelSettingsActivity, page.cellWidthDp, spanX
                    ),
                    PanelViewportMetrics.spanPx(
                        this@WidgetPanelSettingsActivity, page.rowHeightDp, spanY
                    )
                ).apply {
                    leftMargin = PanelViewportMetrics.shiftPx(
                        this@WidgetPanelSettingsActivity, page.cellWidthDp, offsetX
                    )
                    topMargin = PanelViewportMetrics.shiftPx(
                        this@WidgetPanelSettingsActivity, page.rowHeightDp, offsetY
                    )
                })
                if (labelRows > 0 && showLabels) {
                    addView(
                        PanelEditDialogs.panelLabelView(
                            this@WidgetPanelSettingsActivity,
                            item.label
                        ),
                        FrameLayout.LayoutParams(
                            PanelViewportMetrics.spanPx(
                                this@WidgetPanelSettingsActivity, page.cellWidthDp, spanX
                            ),
                            PanelViewportMetrics.sizePx(
                                this@WidgetPanelSettingsActivity,
                                page.rowHeightDp / 2
                            )
                        ).apply {
                            leftMargin = PanelViewportMetrics.shiftPx(
                                this@WidgetPanelSettingsActivity, page.cellWidthDp, offsetX
                            )
                            topMargin = PanelViewportMetrics.shiftPx(
                                this@WidgetPanelSettingsActivity, page.rowHeightDp, offsetY
                            ) + PanelViewportMetrics.spanPx(
                                this@WidgetPanelSettingsActivity, page.rowHeightDp, spanY
                            )
                        }
                    )
                }
            }
            val params = GridLayout.LayoutParams(
                GridLayout.spec(row, occupiedY),
                GridLayout.spec(column, occupiedX)
            ).apply {
                width = PanelViewportMetrics.spanPx(
                    this@WidgetPanelSettingsActivity, page.cellWidthDp, occupiedX
                )
                height = PanelViewportMetrics.spanPx(
                    this@WidgetPanelSettingsActivity, page.rowHeightDp, occupiedY
                )
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            grid.addView(holder, params)
        }
        for (position in 0 until rows * columns) {
            if (position in occupied) continue
            val row = position / columns
            val column = position % columns
            grid.addView(View(this).apply {
                if (editingPreview) {
                    contentDescription = getString(R.string.panel_grid_cell, row + 1, column + 1)
                }
            }, GridLayout.LayoutParams(
                GridLayout.spec(row),
                GridLayout.spec(column)
            ).apply {
                width = PanelViewportMetrics.sizePx(
                    this@WidgetPanelSettingsActivity, page.cellWidthDp
                )
                height = PanelViewportMetrics.sizePx(
                    this@WidgetPanelSettingsActivity, page.rowHeightDp
                )
                setMargins(dp(3), dp(3), dp(3), dp(3))
            })
        }

        val viewportWidthDp = PanelViewportMetrics.widthDp(page.areaColumns, page.cellWidthDp)
        val viewportHeightDp = PanelViewportMetrics.heightDp(page.areaRows, page.rowHeightDp)
        val surfaceWidth = dp(maxOf(
            viewportWidthDp,
            PanelViewportMetrics.widthDp(columns, page.cellWidthDp)
        ))
        // Mirrors FloatBallService.showPopup(): top-aligned grid so the preview and
        // the live panel share the exact same top inset. The grid keeps the chosen
        // scale; the viewport is the chosen "Phạm vi bảng" and can be dragged, so
        // items outside the area can still be reached and edited.
        val content = FrameLayout(this).apply {
            addView(grid, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ))
        }
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var lastX = 0f
        var lastY = 0f
        var dragging = false
        val viewport = object : FrameLayout(this@WidgetPanelSettingsActivity) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                // The content is measured without a height limit, so rows below
                // the visible area still exist and can be dragged into view.
                content.measure(
                    View.MeasureSpec.makeMeasureSpec(surfaceWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
                setMeasuredDimension(
                    View.MeasureSpec.getSize(widthMeasureSpec),
                    View.MeasureSpec.getSize(heightMeasureSpec)
                )
            }

            override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        lastX = event.rawX
                        lastY = event.rawY
                        dragging = false
                        // The page scroll would otherwise take a vertical drag
                        // before this window sees it.
                        parent?.requestDisallowInterceptTouchEvent(
                            content.width > width || content.height > height
                        )
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        dragging = false
                        parent?.requestDisallowInterceptTouchEvent(false)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!dragging) {
                            val dx = abs(event.rawX - downX)
                            val dy = abs(event.rawY - downY)
                            if (dx > touchSlop || dy > touchSlop) {
                                val canX = content.width > width
                                val canY = content.height > height
                                if ((dx > dy && canX) || (canY && dy >= dx)) {
                                    dragging = true
                                    parent?.requestDisallowInterceptTouchEvent(true)
                                    lastX = event.rawX
                                    lastY = event.rawY
                                    return true
                                }
                            }
                        }
                    }
                }
                return super.onInterceptTouchEvent(event)
            }

            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastX = event.rawX
                        lastY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        previewPanX += (event.rawX - lastX).toInt()
                        previewPanY += (event.rawY - lastY).toInt()
                        lastX = event.rawX
                        lastY = event.rawY
                        applyPreviewPan()
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        dragging = false
                        parent?.requestDisallowInterceptTouchEvent(false)
                        return true
                    }
                }
                return super.onTouchEvent(event)
            }
        }
        viewport.clipChildren = true
        viewport.clipToPadding = false
        viewport.addView(content, FrameLayout.LayoutParams(
            surfaceWidth,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ))
        previewViewport = viewport
        previewContent = content
        if (previewPanPage != page.id) {
            previewPanPage = page.id
            previewPanCenter = true
            previewPanY = 0
        }
        val panelWidth = dp(PanelViewportMetrics.panelWidthDp(page))
        val panelHeight = dp(PanelViewportMetrics.panelHeightDp(page))
        previewGrid.layoutParams = FrameLayout.LayoutParams(panelWidth, panelHeight)
        previewGrid.addView(viewport, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ).apply {
            val inset = dp(page.areaPaddingDp.coerceIn(0, 100))
            setMargins(inset, inset, inset, inset)
        })
        val centerWidth = maxOf(panelWidth, resources.displayMetrics.widthPixels - dp(36))
        previewCenterSurface.removeAllViews()
        previewCenterSurface.layoutParams = FrameLayout.LayoutParams(
            centerWidth,
            panelHeight
        )
        previewCenterSurface.addView(previewGrid, FrameLayout.LayoutParams(
            panelWidth,
            panelHeight,
            Gravity.CENTER
        ))
        previewScroll.layoutParams = previewScroll.layoutParams.apply {
            height = panelHeight
        }
        viewport.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            applyPreviewPan()
        }
        viewport.post { applyPreviewPan() }
        PanelEditDialogs.reattachUndoNotice(previewGrid)
    }

    private fun previewTile(
        item: PanelItem,
        position: Int,
        spanX: Float = item.spanX,
        spanY: Float = item.spanY
    ): View {
        val page = selectedPage()
        val tile = FrameLayout(this)
        if (item.type == PanelItemType.WIDGET) {
            val widgetId = item.value.toIntOrNull()
            val info = widgetId?.let { AppWidgetManager.getInstance(this).getAppWidgetInfo(it) }
            if (info != null) {
                try {
                    val widgetView = host.createView(this, widgetId, info)
                    val widthDp = PanelViewportMetrics.spanDp(
                        this@WidgetPanelSettingsActivity, page.cellWidthDp, spanX
                    )
                    val heightDp = PanelViewportMetrics.spanDp(
                        this@WidgetPanelSettingsActivity, page.rowHeightDp, spanY
                    )
                    widgetView.updateAppWidgetSize(
                        null,
                        widthDp,
                        heightDp,
                        widthDp,
                        heightDp
                    )
                    tile.addView(widgetView, FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    ))
                } catch (error: RuntimeException) {
                    Log.e(TAG, "Unable to preview widget $widgetId", error)
                }
            }
        } else {
            val pad = if (item.type == PanelItemType.SHORTCUT) 2 else 6
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
            }
            val iconDp = (minOf(page.cellWidthDp * spanX, page.rowHeightDp * spanY) - pad * 2f)
                .coerceIn(18f, 320f).toInt()
            val iconSize = dp(iconDp)
            val artworkOverride = item.iconOverride?.let {
                it.startsWith("IMG|") || it.startsWith("PACK|")
            } == true
            if (item.type == PanelItemType.ACTION && !artworkOverride) {
                cell.addView(
                    ActionGlyphView(this, item.value, GlassUi.ACCENT),
                    LinearLayout.LayoutParams(iconSize, iconSize)
                )
            } else {
                val icon = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                    try {
                        val drawable = when (item.type) {
                            PanelItemType.APP -> ComponentName.unflattenFromString(item.value)
                                ?.let { packageManager.getActivityIcon(it) }
                            PanelItemType.SHORTCUT -> LauncherShortcut.shortcutIcon(
                                this@WidgetPanelSettingsActivity,
                                item.value
                            )
                            else -> null
                        }
                        setImageDrawable(
                            IconPacks.resolvePanel(
                                this@WidgetPanelSettingsActivity,
                                if (side) PANEL_SCOPE_SIDE else PANEL_SCOPE_WIDGET,
                                item.iconOverride,
                                item.type,
                                item.value,
                                drawable ?: packageManager.getDefaultActivityIcon(),
                                iconSize
                            )
                        )
                    } catch (error: Exception) {
                        Log.w(TAG, "Unable to load preview icon", error)
                        setImageResource(android.R.drawable.sym_def_app_icon)
                    }
                }
                cell.addView(icon)
            }
            tile.addView(cell, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }
        val iconTool = editMode == EditMode.ICON
        val picked = iconTool && item.id == selectedItemId
        val showControls = Runnable {
            if (editMode == EditMode.NONE) return@Runnable
            if (tile.findViewWithTag<View>("remove") != null) return@Runnable
            if (!iconTool) {
                if (editMode == EditMode.ALL || editMode == EditMode.DELETE) {
                    tile.addView(iconAction("x", R.string.remove_panel_item) {
                        removeItem(item)
                    }.apply { tag = "remove" }, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP or Gravity.END))
                }
                if (editMode == EditMode.ALL || editMode == EditMode.RESIZE) {
                    tile.addView(iconAction("expand", R.string.resize_panel_item) {
                        showPreviewItemSizeDialog(item)
                    }.apply {
                        tag = "resize"
                    }, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.BOTTOM or Gravity.END))
                }
                if (editMode == EditMode.ALL || editMode == EditMode.MOVE) {
                    tile.addView(iconAction("move", R.string.move_panel_item) {
                        PanelEditDialogs.showMove(this, item.label) { dx, dy ->
                            movePreviewItemBy(item, dx, dy)
                        }
                    }.apply {
                        tag = "move"
                    }, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.BOTTOM or Gravity.START))
                }
            } else if (picked && item.type != PanelItemType.WIDGET) {
                // The icon tool puts its button where the remove handle sits.
                tile.addView(iconAction("image", R.string.panel_icon_tool) {
                    openItemIconEditor(item, page.id)
                }.apply { tag = "icon" }, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP or Gravity.END))
            }
            tile.foreground = if (iconTool && !picked) {
                null
            } else {
                GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(2), Color.rgb(125, 188, 255))
                }
            }
        }
        if (editingPreview) {
            if (iconTool) {
                // A tap picks the tile; the picked one lights up with a border
                // and shows only the icon button.
                tile.addView(FrameLayout(this).apply {
                    isClickable = true
                    setOnClickListener {
                        selectedItemId = item.id
                        renderPreview()
                    }
                }, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ))
            }
            showControls.run()
        }
        tile.setOnTouchListener { _, _ -> editingPreview }
        if (editingPreview && item.type == PanelItemType.WIDGET) {
            tile.getChildAt(0)?.let(::blockPreviewTouches)
        }
        tile.contentDescription = item.label
        tile.tag = position
        return tile
    }

    private fun blockPreviewTouches(view: View) {
        view.setOnTouchListener { _, _ -> editingPreview }
        if (view is android.view.ViewGroup) {
            for (index in 0 until view.childCount) {
                blockPreviewTouches(view.getChildAt(index))
            }
        }
    }

    private fun iconAction(icon: String, description: Int, action: () -> Unit): View =
        FrameLayout(this).apply {
            background = roundedBackground(Color.argb(150, 7, 18, 33), dp(10))
            contentDescription = getString(description)
            isClickable = true
            isFocusable = true
            addView(
                LucideGlyphView(this@WidgetPanelSettingsActivity, icon, GlassUi.ACCENT),
                FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
            )
            setOnClickListener { action() }
        }

    /** Opens the icon and name sheet for one tile of this preview. */
    private fun openItemIconEditor(item: PanelItem, pageId: String) {
        startActivity(Intent(this, ItemIconActivity::class.java)
            .putExtra(ItemIconActivity.EXTRA_SCOPE, if (side) PANEL_SCOPE_SIDE else PANEL_SCOPE_WIDGET)
            .putExtra(ItemIconActivity.EXTRA_LANDSCAPE, landscape)
            .putExtra(ItemIconActivity.EXTRA_SIDE_PANEL, side)
            .putExtra(ItemIconActivity.EXTRA_PANEL_ID, pageId)
            .putExtra(ItemIconActivity.EXTRA_INSTANCE_ID, item.instanceId)
            .putExtra(ItemIconActivity.EXTRA_TYPE, item.type)
            .putExtra(ItemIconActivity.EXTRA_VALUE, item.value)
            .putExtra(ItemIconActivity.EXTRA_LABEL, item.label))
    }

    private fun showPreviewItemSizeDialog(item: PanelItem) {
        val page = selectedPage()
        val current = page.items.firstOrNull { it.id == item.id } ?: return
        val column = current.position.coerceAtLeast(0) % page.columns
        PanelEditDialogs.showSize(
            this,
            current.spanX,
            current.spanY,
            (page.columns - column).coerceAtLeast(1)
        ) { spanX, spanY ->
            val row = current.position.coerceAtLeast(0) / page.columns
            val targetLeft = kotlin.math.floor(column + current.offsetX).toInt()
            val targetRight = ceil(column + current.offsetX + spanX - 0.001f).toInt()
            val targetTop = kotlin.math.floor(row + current.offsetY).toInt()
            val targetBottom =
                ceil(row + current.offsetY + spanY - 0.001f).toInt() +
                    AppPrefs.labelRows(this, current.type)
            val overlaps = !AppPrefs.panelFreeMode(this) && page.items.any { other ->
                if (other.id == current.id) return@any false
                val otherPosition = other.position.coerceAtLeast(0)
                val otherColumn = otherPosition % page.columns
                val otherRow = otherPosition / page.columns
                val otherLeft = kotlin.math.floor(otherColumn + other.offsetX).toInt()
                val otherRight =
                    ceil(otherColumn + other.offsetX + other.spanX - 0.001f).toInt()
                val otherTop = kotlin.math.floor(otherRow + other.offsetY).toInt()
                val otherBottom =
                    ceil(otherRow + other.offsetY + other.spanY - 0.001f).toInt() +
                        AppPrefs.labelRows(this, other.type)
                targetLeft < otherRight &&
                    targetRight > otherLeft &&
                    targetTop < otherBottom &&
                    targetBottom > otherTop
            }
            if (overlaps) return@showSize false
            val items = page.items.map {
                if (it.id == current.id) it.copy(spanX = spanX, spanY = spanY) else it
            }
            AppPrefs.updatePanel(this, landscape, page.copy(items = items), side)
            renderPreview()
            true
        }
    }

    private fun movePreviewItemBy(item: PanelItem, dx: Float, dy: Float) {
        when (AppPrefs.movePanelItem(this, landscape, selectedPage().id, item.id, dx, dy, side)) {
            PanelMoveResult.MOVED -> renderPreview()
            PanelMoveResult.BLOCKED ->
                Toast.makeText(this, R.string.panel_move_blocked, Toast.LENGTH_SHORT).show()
            PanelMoveResult.UNCHANGED -> Unit
        }
    }

    private fun removeItem(item: PanelItem) {
        val page = selectedPage()
        AppPrefs.removePanelItem(this, landscape, page.id, item.id, side)
        renderPreview()
        PanelEditDialogs.showUndoNotice(
            previewGrid,
            getString(R.string.panel_item_removed),
            onUndo = {
                                    val restored = AppPrefs.restorePanelItem(this, landscape, page.id, item, side)
                if (restored) renderPreview()
                restored
            },
            onExpire = {
                if (item.type == PanelItemType.WIDGET) {
                    val id = item.value.toIntOrNull()
                    val usedIds = AppPrefs.widgetIds(this, false) + AppPrefs.widgetIds(this, true)
                    if (id != null && id.toString() !in usedIds) host.deleteAppWidgetId(id)
                }
            }
        )
    }

    private fun nextAvailablePosition(): Int {
        val page = selectedPage()
        val occupied = page.items.flatMap { item ->
            val position = item.position.coerceAtLeast(0)
            val row = position / page.columns
            val column = position % page.columns
            val nameRow = AppPrefs.labelRows(this, item.type)
            (0 until (item.occupiedRows + nameRow).coerceAtMost(10)).flatMap { dy ->
                (0 until item.occupiedColumns.coerceAtMost(page.columns - column)).map { dx ->
                    (row + dy) * page.columns + column + dx
                }
            }
        }.toSet()
        return (0 until page.columns * page.rows).firstOrNull { it !in occupied }
            ?: (occupied.maxOrNull()?.plus(1) ?: 0)
    }

    private fun showAddItemDialog(position: Int) {
        val items = listOf(
            GlassDialogs.Item(
                PanelItemType.WIDGET,
                getString(R.string.choose_widget),
                "Tiện ích đặt trên lưới bảng",
                glyph = "layout-grid"
            ),
            GlassDialogs.Item(
                PanelItemType.ACTION,
                getString(R.string.choose_phone_shortcut),
                "Xoay màn hình, chuông, trợ lý, điều hướng…",
                glyph = "zap"
            ),
            GlassDialogs.Item(
                PanelItemType.APP,
                getString(R.string.choose_app),
                "Mở ứng dụng đã cài",
                glyph = "app-window"
            ),
            GlassDialogs.Item(
                PanelItemType.SHORTCUT,
                getString(R.string.choose_shortcut),
                "Lối tắt do ứng dụng cung cấp",
                glyph = "arrow-up-right"
            )
        )
        GlassDialogs.show(this, getString(R.string.add_panel_item), items) { item ->
            startActivity(
                Intent(this, WidgetPickerActivity::class.java)
                    .putExtra(WidgetPickerActivity.EXTRA_LANDSCAPE_LAYOUT, landscape)
                    .putExtra(WidgetPickerActivity.EXTRA_PANEL_ID, selectedPage().id)
                    .putExtra(WidgetPickerActivity.EXTRA_SIDE_PANEL, side)
                    .putExtra(WidgetPickerActivity.EXTRA_ITEM_TYPE, item.id)
                    .putExtra(WidgetPickerActivity.EXTRA_POSITION, position)
            )
        }
    }

    private fun previewPopup() {
        FloatBallService.start(
            this,
            FloatBallService.ACTION_SHOW_POPUP,
            selectedPage().id,
            side = side
        )
    }

    private fun renamePanel(id: String = selectedPage().id) {
        val page = AppPrefs.panelPages(this, landscape, side).firstOrNull { it.id == id } ?: return
        editPanelName(page.name) { name ->
            AppPrefs.updatePanel(this, landscape, page.copy(name = name), side)
            render()
        }
    }

    private fun duplicatePanel(id: String = selectedPage().id) {
        val page = AppPrefs.panelPages(this, landscape, side).firstOrNull { it.id == id } ?: return
        val copy = AppPrefs.duplicatePanel(this, landscape, page.id, copyName(page.name), side) ?: return
        AppPrefs.setCurrentPanel(this, landscape, copy.id, side)
        render()
        Toast.makeText(
            this,
            getString(R.string.panel_duplicated, copy.name),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun copyName(name: String): String {
        val existing = AppPrefs.panelPages(this, landscape, side).map { it.name }.toSet()
        var candidate = "$name (bản sao)"
        var index = 2
        while (candidate in existing) {
            candidate = "$name (bản sao $index)"
            index++
        }
        return candidate
    }

    private fun deletePanel(id: String = selectedPage().id) {
        val page = AppPrefs.panelPages(this, landscape, side).firstOrNull { it.id == id } ?: return
        if (AppPrefs.panelPages(this, landscape, side).size <= 1) {
            Toast.makeText(this, R.string.keep_one_panel, Toast.LENGTH_SHORT).show()
            return
        }
        GlassDialogs.confirm(
            this,
            getString(R.string.delete_panel),
            getString(R.string.delete_panel_confirmation, page.name)
        ) {
            page.items.filter { it.type == PanelItemType.WIDGET }.forEach { item ->
                item.value.toIntOrNull()?.let { host.deleteAppWidgetId(it) }
            }
            AppPrefs.removePanel(this, landscape, page.id, side)
            render()
        }
    }

    private fun addPanel() {
        var selectedKind = PanelKind.WIDGET
        val sheet = GlassDialogs.sheet(
            this,
            getString(R.string.add_panel),
            getString(
                if (side) R.string.side_panel_add_panel_subtitle
                else R.string.add_panel_subtitle
            )
        )
        val input = EditText(this).apply {
            setSingleLine(true)
            hint = getString(R.string.panel_name_hint)
            setHintTextColor(secondary)
            setTextColor(this@WidgetPanelSettingsActivity.foreground)
            textSize = 15f
            background = GlassUi.fieldBackground(this@WidgetPanelSettingsActivity, 14)
            setPadding(dp(14), 0, dp(14), 0)
        }
        sheet.content.addView(input, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(50)
        ))
        sheet.content.addView(text(getString(R.string.panel_kind_label), 13, secondary, true).apply {
            setPadding(0, dp(14), 0, dp(8))
        })
        lateinit var widgetOption: LinearLayout
        lateinit var appOption: LinearLayout
        fun paintOptions() {
            listOf(widgetOption to PanelKind.WIDGET, appOption to PanelKind.APP).forEach { (row, kind) ->
                row.background = GlassUi.tabSurface(this, kind == selectedKind)
            }
        }
        fun optionRow(icon: String, title: String, caption: String, kind: String): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    selectedKind = kind
                    paintOptions()
                }
                addView(GlassUi.iconTile(
                    this@WidgetPanelSettingsActivity,
                    icon,
                    sizeDp = 36,
                    glyphDp = 19
                ))
                addView(LinearLayout(this@WidgetPanelSettingsActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(10), 0, 0, 0)
                    addView(text(title, 14, this@WidgetPanelSettingsActivity.foreground, true))
                    addView(text(caption, 11, secondary).apply { setPadding(0, dp(2), 0, 0) })
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            }
        widgetOption = optionRow(
            "layout-grid",
            getString(R.string.panel_kind_widget),
            getString(
                if (side) R.string.side_panel_kind_widget_caption
                else R.string.panel_kind_widget_caption
            ),
            PanelKind.WIDGET
        )
        appOption = optionRow(
            "app-window",
            getString(R.string.panel_kind_app),
            getString(
                if (side) R.string.side_panel_kind_app_caption
                else R.string.panel_kind_app_caption
            ),
            PanelKind.APP
        )
        sheet.content.addView(widgetOption, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        sheet.content.addView(appOption, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) })
        paintOptions()
        sheet.content.addView(GlassUi.actionButton(
            this,
            getString(R.string.create_panel),
            prominent = true
        ) {
            val name = input.text.toString().trim()
            if (name.isBlank()) {
                input.error = getString(R.string.panel_name_required)
                return@actionButton
            }
            AppPrefs.addPanel(this, landscape, name, selectedKind, side)
            sheet.dismiss()
            render()
        })
        sheet.show()
    }

    private fun editPanelName(initial: String, onSave: (String) -> Unit) {
        val sheet = GlassDialogs.sheet(
            this,
            getString(R.string.rename_panel),
            "Đặt tên mới cho bảng đang chọn."
        )
        val input = EditText(this).apply {
            setText(initial)
            setSelection(initial.length)
            setSingleLine(true)
            hint = getString(R.string.panel_name_hint)
            setHintTextColor(secondary)
            setTextColor(this@WidgetPanelSettingsActivity.foreground)
            textSize = 15f
            background = GlassUi.fieldBackground(this@WidgetPanelSettingsActivity, 14)
            setPadding(dp(14), 0, dp(14), 0)
        }
        sheet.content.addView(input, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(50)
        ))
        sheet.content.addView(GlassUi.actionButton(this, "Lưu", prominent = true) {
            val name = input.text.toString().trim()
            if (name.isBlank()) {
                input.error = getString(R.string.panel_name_required)
                return@actionButton
            }
            sheet.dismiss()
            onSave(name)
        })
        sheet.show()
    }

    private fun selectedPage(): WidgetPanelPage {
        val pages = AppPrefs.panelPages(this, landscape, side)
        val id = AppPrefs.currentPanelId(this, landscape, side)
        return pages.firstOrNull { it.id == id } ?: pages.first()
    }

    private fun glassCard() = GlassUi.glassCard(this)

    private fun styledSwitch(title: Int, checked: Boolean, onChanged: (Boolean) -> Unit): Switch =
        GlassUi.switch(this, checked, onChanged).apply {
            text = getString(title)
            setTextColor(this@WidgetPanelSettingsActivity.foreground)
            setPadding(0, dp(6), 0, dp(6))
        }

    private fun button(title: Int, action: () -> Unit): TextView =
        GlassUi.actionButton(this, getString(title), onAction = action).apply {
            textSize = 13f
        }

    private fun chip(label: CharSequence, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 13f
        gravity = android.view.Gravity.CENTER
        setPadding(dp(8), dp(9), dp(8), dp(9))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            includeFontPadding = false
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun roundedBackground(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_LANDSCAPE_LAYOUT = "com.manh.panelsassistive.extra.EDITOR_LANDSCAPE"
        const val EXTRA_SIDE_PANEL = "com.manh.panelsassistive.extra.EDITOR_SIDE_PANEL"
        private const val TAG = "WidgetPanelEditor"
    }
}
