package com.manh.panelsassistive

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/**
 * Shared HSV picker. Uses the same glass sheet as the other choosers, with a
 * rainbow hue bar whose thumb takes the current colour, a live preview and a
 * hex field so a colour can also be typed by hand.
 */
object PanelColorPicker {
    fun show(activity: Activity, initial: Int, onColor: (Int) -> Unit) =
        show(activity, initial, "Màu nền tùy chỉnh", onColor)

    fun show(activity: Activity, initial: Int, title: String, onColor: (Int) -> Unit) =
        show(activity, initial, title, AppPrefs.panelPalette, null, 0, null, null, onColor)

    fun show(
        activity: Activity,
        initial: Int,
        title: String,
        palette: IntArray,
        opacityPercent: Int? = null,
        opacityMinimum: Int = 0,
        opacityTitle: String? = null,
        onOpacityChanged: ((Int) -> Unit)? = null,
        onColor: (Int) -> Unit
    ) {
        // Same rule as the side panel: the picker lifts in and never darkens
        // the screen behind it, so the colour stays true while you choose.
        val sheet = GlassDialogs.sheet(
            activity,
            title,
            "Kéo trên bảng, kéo thanh sắc độ hoặc nhập mã màu bằng tay.",
            cancelLabel = null,
            dimAmount = 0f
        )
        val picker = PickerUi(
            activity, initial, palette, opacityPercent, opacityMinimum,
            opacityTitle, onOpacityChanged, onColor
        )
        picker.build(sheet.content)
        // Huỷ and OK share one footer row; OK confirms the picked colour.
        sheet.content.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, GlassUi.dp(activity, 12), 0, GlassUi.dp(activity, 8))
            addView(
                GlassUi.actionButton(activity, "Huỷ") { sheet.dismiss() },
                LinearLayout.LayoutParams(0, GlassUi.dp(activity, 44), 1f)
            )
            addView(
                GlassUi.actionButton(activity, "OK", prominent = true) {
                    remember(activity, picker.currentColor())
                    sheet.dismiss()
                },
                LinearLayout.LayoutParams(0, GlassUi.dp(activity, 44), 1f).apply {
                    marginStart = GlassUi.dp(activity, 10)
                }
            )
        })
        sheet.show()
    }

    private class PickerUi(
        private val activity: Activity,
        initial: Int,
        private val palette: IntArray,
        opacityPercent: Int?,
        private val opacityMinimum: Int,
        private val opacityTitle: String?,
        private val onOpacityChanged: ((Int) -> Unit)?,
        private val onColor: (Int) -> Unit
    ) {
        private var alpha = Color.alpha(initial)
        private var opacity = opacityPercent ?: (alpha * 100 / 255)
        private val hsv = FloatArray(3).also { Color.colorToHSV(initial, it) }
        private var syncing = false

        private val plane = ColorPlane(activity, hsv[0]) { h, s, v ->
            hsv[0] = h
            hsv[1] = s
            hsv[2] = v
            push(syncPlane = false, syncHex = true)
        }

        private val preview = FrameLayout(activity)

        private val hexInput = EditText(activity).apply {
            background = null
            hint = "#RRGGBB"
            setHintTextColor(GlassUi.TEXT_MUTED)
            setTextColor(GlassUi.TEXT_PRIMARY)
            textSize = 15f
            letterSpacing = 0.06f
            setSingleLine()
            setPadding(dp(12), 0, dp(12), 0)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        }

        private val hueBar = GlassUi.slider(activity).apply {
            max = 359
            progress = hsv[0].toInt().coerceIn(0, 359)
            splitTrack = false
            minimumHeight = dp(40)
            progressDrawable = RainbowDrawable(dp(8))
        }

        init {
            GlassUi.setSliderValueRange(hueBar, 0.0, 1.0, "°")
            plane.setHsv(hsv[0], hsv[1], hsv[2])
            hueBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    hsv[0] = progress.toFloat()
                    plane.setHue(hsv[0])
                    push(syncPlane = false, syncHex = true)
                }

                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
            hexInput.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    if (syncing) return
                    val parsed = parseHex(s?.toString().orEmpty()) ?: return
                    alpha = Color.alpha(parsed)
                    Color.colorToHSV(parsed, hsv)
                    push(syncPlane = true, syncHex = false)
                }
            })
            push(syncPlane = false, syncHex = true, emit = false)
        }

        fun build(content: LinearLayout) {
            val body = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            val maxBodyHeight = (activity.resources.displayMetrics.heightPixels * 0.62f).toInt()
            content.addView(ScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                addView(body)
            }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                maxBodyHeight.coerceAtLeast(dp(260))
            ))
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(preview, LinearLayout.LayoutParams(dp(46), dp(46)))
            row.addView(LinearLayout(activity).apply {
                background = GlassUi.fieldBackground(activity, 14)
                addView(hexInput, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(46)
                ))
            }, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(12) })
            body.addView(row, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))

            body.addView(caption("Màu mặc định"), LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) })
            body.addView(colorSwatchRow(palette.toList()))
            body.addView(caption("Màu đã chọn gần đây"), LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) })
            body.addView(colorSwatchRow(recent(activity)))

            if (onOpacityChanged != null) {
                val minimum = opacityMinimum.coerceIn(0, 99)
                val valueLabel = caption("${opacity}%")
                body.addView(LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(caption(opacityTitle ?: "Độ trong suốt"),
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                    addView(valueLabel)
                }, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) })
                body.addView(GlassUi.slider(activity).apply {
                    max = 100 - minimum
                    progress = (opacity - minimum).coerceIn(0, max)
                    GlassUi.setSliderValueRange(this, minimum.toDouble(), 1.0, "%")
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                            if (!fromUser) return
                            opacity = minimum + progress
                            valueLabel.text = "${opacity}%"
                            onOpacityChanged.invoke(opacity)
                        }
                        override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                        override fun onStopTrackingTouch(bar: SeekBar?) = Unit
                    })
                }, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(42)
                ))
            }

            val frame = FrameLayout(activity)
            frame.addView(plane, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
            frame.clipToOutline = true
            frame.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(16).toFloat())
                }
            }
            body.addView(frame, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(200)
            ).apply { topMargin = dp(14) })

            body.addView(caption("Sắc độ"), LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) })
            body.addView(hueBar, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(40)
            ))
            body.addView(caption(
                "Mã màu nhận #RRGGBB hoặc #AARRGGBB. Thay đổi được áp dụng ngay."
            ), LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) })
        }

        fun currentColor(): Int =
            (Color.HSVToColor(hsv) and 0x00FFFFFF) or (alpha shl 24)

        private fun colorSwatchRow(colors: List<Int>): View =
            android.widget.HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                addView(LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(4), 0, dp(2))
                    colors.forEach { color ->
                        val swatch = View(activity).apply {
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(color)
                                setStroke(dp(1), Color.argb(120, 255, 255, 255))
                            }
                            isClickable = true
                            isFocusable = true
                            contentDescription = String.format(Locale.US, "#%08X", color)
                            setOnClickListener {
                                this@PickerUi.alpha = Color.alpha(color)
                                Color.colorToHSV(color, hsv)
                                push(syncPlane = true, syncHex = true)
                            }
                        }
                        addView(swatch, LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                            marginEnd = dp(8)
                        })
                    }
                })
            }

        private fun caption(text: String): TextView = TextView(activity).apply {
            this.text = text
            textSize = 11f
            setTextColor(GlassUi.TEXT_MUTED)
            includeFontPadding = false
        }

        private fun push(syncPlane: Boolean, syncHex: Boolean, emit: Boolean = true) {
            val color = (Color.HSVToColor(floatArrayOf(hsv[0], hsv[1], hsv[2])) and 0x00FFFFFF) or
                (alpha shl 24)
            preview.background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(color)
                setStroke(dp(1), Color.argb(96, 255, 255, 255))
            }
            hueBar.thumbTintList = ColorStateList.valueOf(
                Color.HSVToColor(floatArrayOf(hsv[0], 0.9f, 1f))
            )
            if (syncPlane) {
                plane.setHsv(hsv[0], hsv[1], hsv[2])
                hueBar.progress = hsv[0].toInt().coerceIn(0, 359)
            }
            if (syncHex) {
                syncing = true
                hexInput.setText(hexText(color))
                hexInput.setSelection(hexInput.text.length)
                syncing = false
            }
            if (emit) onColor(color)
        }

        private fun hexText(color: Int): String =
            if (Color.alpha(color) == 255) {
                String.format(Locale.US, "#%06X", color and 0x00FFFFFF)
            } else {
                String.format(Locale.US, "#%08X", color)
            }

        private fun parseHex(text: String): Int? {
            val cleaned = text.trim().removePrefix("#")
            if (cleaned.length != 6 && cleaned.length != 8) return null
            if (!cleaned.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
            val value = cleaned.toLongOrNull(16) ?: return null
            return if (cleaned.length == 6) (0xFF000000L or value).toInt() else value.toInt()
        }

        private fun dp(value: Int): Int = GlassUi.dp(activity, value)
    }

    private fun recent(activity: Activity): List<Int> = activity
        .getSharedPreferences("panel_color_history", Context.MODE_PRIVATE)
        .getString("recent", "")!!.split(',').mapNotNull { it.toLongOrNull(16)?.toInt() }

    private fun remember(activity: Activity, color: Int) {
        val values = (listOf(color) + recent(activity)).distinct().take(8)
        activity.getSharedPreferences("panel_color_history", Context.MODE_PRIVATE).edit()
            .putString("recent", values.joinToString(",") { "%08X".format(Locale.US, it) })
            .apply()
    }

    /** Hue bar track: a static rainbow, independent of the current value. */
    private class RainbowDrawable(private val heightPx: Int) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private val colors = intArrayOf(
            0xFFFF0000.toInt(),
            0xFFFFFF00.toInt(),
            0xFF00FF00.toInt(),
            0xFF00FFFF.toInt(),
            0xFF0000FF.toInt(),
            0xFFFF00FF.toInt(),
            0xFFFF0000.toInt()
        )

        override fun draw(canvas: Canvas) {
            if (bounds.width() <= 0 || bounds.height() <= 0) return
            rect.set(bounds)
            paint.shader = LinearGradient(
                rect.left, 0f, rect.right, 0f,
                colors, null, Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, paint)
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
            invalidateSelf()
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
            invalidateSelf()
        }

        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

        override fun getIntrinsicHeight(): Int = heightPx
    }

    private class ColorPlane(
        context: Context,
        initialHue: Float,
        private val onChanged: (Float, Float, Float) -> Unit
    ) : View(context) {
        private var hue = initialHue
        private var saturation = 1f
        private var value = 1f
        private val paint = Paint()
        private val marker = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }

        fun setHue(newHue: Float) {
            hue = newHue
            invalidate()
        }

        fun setHsv(h: Float, s: Float, v: Float) {
            hue = h
            saturation = s
            value = v
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val step = dp(6).coerceAtLeast(4)
            var y = 0
            while (y < height) {
                val yFraction = if (height > 0) y.toFloat() / height else 0f
                var x = 0
                while (x < width) {
                    val xFraction = if (width > 0) x.toFloat() / width else 0f
                    val valueFraction = 1f - yFraction
                    paint.color = Color.HSVToColor(floatArrayOf(hue, xFraction, valueFraction))
                    canvas.drawRect(
                        x.toFloat(),
                        y.toFloat(),
                        (x + step).toFloat().coerceAtMost(width.toFloat()),
                        (y + step).toFloat().coerceAtMost(height.toFloat()),
                        paint
                    )
                    x += step
                }
                y += step
            }
            canvas.drawCircle(saturation * width, (1f - value) * height, dp(7).toFloat(), marker)
        }

        override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
            if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN ||
                event.actionMasked == android.view.MotionEvent.ACTION_MOVE
            ) {
                saturation = (event.x / width.coerceAtLeast(1)).coerceIn(0f, 1f)
                value = (1f - event.y / height.coerceAtLeast(1)).coerceIn(0f, 1f)
                invalidate()
                onChanged(hue, saturation, value)
                return true
            }
            return super.onTouchEvent(event)
        }

        private fun dp(value: Int): Int =
            (value * resources.displayMetrics.density).toInt().coerceAtLeast(1)
    }
}
