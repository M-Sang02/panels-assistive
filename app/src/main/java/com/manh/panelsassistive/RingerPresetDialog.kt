package com.manh.panelsassistive

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/**
 * Compact glass sheets for the "Cài đặt chuông" action: the mode chips (the
 * same bell / vibrate / bell-off icons as Bảng mở rộng), the custom volume
 * layout row, and the floating volume editor with four vertical sliders and
 * the ✕ / ✓ pair.
 */
object RingerPresetDialog {

    private class Mode(val key: String, val glyph: String, val labelRes: Int)

    private val modes = listOf(
        Mode("normal", "bell", R.string.ringer_mode_normal),
        Mode("vibrate", "vibrate", R.string.ringer_mode_vibrate),
        Mode("silent", "bell-off", R.string.ringer_mode_silent)
    )

    private val streams = intArrayOf(
        AudioManager.STREAM_MUSIC,
        AudioManager.STREAM_VOICE_CALL,
        AudioManager.STREAM_ALARM,
        AudioManager.STREAM_NOTIFICATION
    )

    private val streamGlyphs = listOf("music", "phone", "alarm-clock", "bell")

    /** Mode chooser: three icon chips plus the custom volume layout row. */
    fun choose(activity: Activity, current: String?, onPicked: (String) -> Unit) {
        val preset = ActionDispatcher.ringerPreset(current.orEmpty())
        val sheet = GlassDialogs.sheet(
            activity,
            activity.getString(R.string.action_ringer_preset),
            null,
            cancelLabel = null
        )
        sheet.content.addView(modeRow(activity, preset?.mode ?: "normal") { mode ->
            sheet.dismiss()
            onPicked(ActionDispatcher.ringerPresetId(mode))
        })
        sheet.content.addView(customRow(activity) {
            sheet.dismiss()
            edit(activity, current, onPicked)
        })
        sheet.content.addView(cancelRow(activity) { sheet.dismiss() })
        sheet.show()
    }

    /** Volume editor: four vertical sliders, mode chips, ✕ and ✓. */
    fun edit(activity: Activity, current: String?, onSaved: (String) -> Unit) {
        val preset = ActionDispatcher.ringerPreset(current.orEmpty())
        val volumes = IntArray(4)
        val stored = intArrayOf(
            preset?.media ?: -1,
            preset?.call ?: -1,
            preset?.alarm ?: -1,
            preset?.notification ?: -1
        )
        fillFromDevice(activity, stored, volumes)
        var mode = preset?.mode ?: "normal"

        val sheet = GlassDialogs.sheet(
            activity,
            activity.getString(R.string.ringer_preset_custom),
            null,
            cancelLabel = null
        )
        sheet.content.addView(sliderRow(activity, volumes))
        sheet.content.addView(modeRow(activity, mode) { picked -> mode = picked })
        sheet.content.addView(confirmRow(
            activity,
            onCancel = { sheet.dismiss() },
            onConfirm = {
                val saved = RingerPreset(
                    mode = mode,
                    media = volumes[0],
                    call = volumes[1],
                    alarm = volumes[2],
                    notification = volumes[3]
                )
                sheet.dismiss()
                ActionDispatcher.applyRingerPreset(activity, saved)
                onSaved(ActionDispatcher.ringerPresetId(saved))
            }
        ))
        sheet.show()
    }

    /** Sliders start at the current device levels so every value is explicit. */
    private fun fillFromDevice(context: Context, stored: IntArray, out: IntArray) {
        val audio = context.getSystemService(AudioManager::class.java)
        streams.forEachIndexed { index, stream ->
            val percent = stored[index]
            if (percent >= 0) {
                out[index] = percent.coerceIn(0, 100)
                return@forEachIndexed
            }
            val max = runCatching { audio?.getStreamMaxVolume(stream) }.getOrNull() ?: 0
            if (max <= 0) {
                out[index] = 0
                return@forEachIndexed
            }
            val level = runCatching { audio?.getStreamVolume(stream) }.getOrNull() ?: 0
            out[index] = (level * 100 / max).coerceIn(0, 100)
        }
    }

    private fun sliderRow(context: Context, volumes: IntArray): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, GlassUi.dp(context, 10), 0, GlassUi.dp(context, 4))
            streams.forEachIndexed { index, _ ->
                val column = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                }
                column.addView(
                    LucideGlyphView(context, streamGlyphs[index], GlassUi.ICON_COLOR),
                    LinearLayout.LayoutParams(GlassUi.dp(context, 16), GlassUi.dp(context, 16))
                )
                val holder = FrameLayout(context)
                val bar = GlassUi.slider(context).apply {
                    max = 100
                    progress = volumes[index]
                    GlassUi.setSliderValueRange(this, 0.0, 1.0, "%")
                }
                val value = petiteLabel(context, "${volumes[index]}%")
                bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        volumes[index] = progress
                        value.text = "$progress%"
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                    override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
                })
                // SeekBars only draw horizontally, so the bar is laid out wide
                // and turned a quarter to stand upright.
                val barWidth = GlassUi.dp(context, 148)
                val barHeight = GlassUi.dp(context, 40)
                holder.addView(bar, FrameLayout.LayoutParams(
                    barWidth,
                    barHeight,
                    Gravity.CENTER
                ).apply { bar.rotation = 270f })
                column.addView(holder, LinearLayout.LayoutParams(
                    barHeight,
                    barWidth
                ).apply { topMargin = GlassUi.dp(context, 6) })
                column.addView(value, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = GlassUi.dp(context, 4) })
                addView(column, LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                ))
            }
        }

    /** The same chips as Bảng mở rộng: tapped chip is accent-filled. */
    private fun modeRow(
        context: Context,
        initialMode: String,
        onPick: (String) -> Unit
    ): LinearLayout {
        val cells = mutableListOf<Triple<FrameLayout, LucideGlyphView, Mode>>()
        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(GlassUi.dp(context, 3), GlassUi.dp(context, 3), GlassUi.dp(context, 3), GlassUi.dp(context, 3))
            background = GradientDrawable().apply {
                setColor(Color.argb(42, 235, 244, 255))
                cornerRadius = GlassUi.dp(context, 20).toFloat()
                setStroke(GlassUi.dp(context, 1), Color.argb(46, 235, 244, 255))
            }
        }
        var selected = initialMode
        fun refresh() {
            cells.forEach { (cell, icon, mode) ->
                val active = mode.key == selected
                cell.background = if (active) GradientDrawable().apply {
                    setColor(GlassUi.SLIDER_COLOR)
                    cornerRadius = GlassUi.dp(context, 17).toFloat()
                } else null
                icon.setIconColor(if (active) Color.rgb(10, 20, 30) else Color.argb(190, 245, 248, 252))
            }
        }
        modes.forEach { mode ->
            val icon = LucideGlyphView(context, mode.glyph, Color.WHITE)
            val cell = FrameLayout(context).apply {
                contentDescription = context.getString(mode.labelRes)
                isClickable = true
                isFocusable = true
                addView(icon, FrameLayout.LayoutParams(
                    GlassUi.dp(context, 20),
                    GlassUi.dp(context, 20),
                    Gravity.CENTER
                ))
                setOnClickListener {
                    selected = mode.key
                    refresh()
                    onPick(mode.key)
                }
            }
            cells.add(Triple(cell, icon, mode))
            pill.addView(cell, LinearLayout.LayoutParams(GlassUi.dp(context, 66), GlassUi.dp(context, 44)))
        }
        refresh()
        pill.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = GlassUi.dp(context, 10) }
        return pill
    }

    /** "Bố cục âm lượng tùy chỉnh" row with the bell + gear mark. */
    private fun customRow(context: Context, onClick: () -> Unit): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = GlassUi.dp(context, 54)
            setPadding(
                GlassUi.dp(context, 12),
                GlassUi.dp(context, 8),
                GlassUi.dp(context, 12),
                GlassUi.dp(context, 8)
            )
            background = GlassUi.glassSurface(context, 16)
            isClickable = true
            isFocusable = true
            addView(bellGear(context), LinearLayout.LayoutParams(
                GlassUi.dp(context, 30),
                GlassUi.dp(context, 30)
            ))
            addView(TextView(context).apply {
                text = context.getString(R.string.ringer_preset_custom)
                textSize = 15f
                setTextColor(GlassUi.TEXT_PRIMARY)
                includeFontPadding = false
                setPadding(GlassUi.dp(context, 12), 0, 0, 0)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(
                LucideGlyphView(context, "chevron-right", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(GlassUi.dp(context, 18), GlassUi.dp(context, 18))
            )
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = GlassUi.dp(context, 12) }
        }

    /** Lucide has no bell+gear glyph, so the gear is drawn on the bell's corner. */
    private fun bellGear(context: Context): FrameLayout =
        FrameLayout(context).apply {
            addView(
                LucideGlyphView(context, "bell", GlassUi.ACCENT),
                FrameLayout.LayoutParams(
                    GlassUi.dp(context, 24),
                    GlassUi.dp(context, 24),
                    Gravity.TOP or Gravity.END
                )
            )
            addView(
                LucideGlyphView(context, "settings", GlassUi.ACCENT).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.argb(255, 12, 22, 34))
                    }
                    setPadding(GlassUi.dp(context, 1), GlassUi.dp(context, 1), GlassUi.dp(context, 1), GlassUi.dp(context, 1))
                },
                FrameLayout.LayoutParams(
                    GlassUi.dp(context, 13),
                    GlassUi.dp(context, 13),
                    Gravity.BOTTOM or Gravity.START
                )
            )
        }

    private fun cancelRow(context: Context, onCancel: () -> Unit): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, GlassUi.dp(context, 14), 0, GlassUi.dp(context, 6))
            addView(
                GlassDialogs.roundButton(context, "x", prominent = false) { onCancel() },
                LinearLayout.LayoutParams(GlassUi.dp(context, 52), GlassUi.dp(context, 52))
            )
        }

    private fun confirmRow(
        context: Context,
        onCancel: () -> Unit,
        onConfirm: () -> Unit
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, GlassUi.dp(context, 14), 0, GlassUi.dp(context, 6))
        addView(
            GlassDialogs.roundButton(context, "x", prominent = false) { onCancel() },
            LinearLayout.LayoutParams(0, GlassUi.dp(context, 52), 1f)
        )
        addView(
            GlassDialogs.roundButton(context, "check", prominent = true) { onConfirm() },
            LinearLayout.LayoutParams(0, GlassUi.dp(context, 52), 1f).apply {
                marginStart = GlassUi.dp(context, 10)
            }
        )
    }

    private fun petiteLabel(context: Context, text: String): TextView = TextView(context).apply {
        this.text = text
        textSize = 10f
        setTextColor(GlassUi.TEXT_MUTED)
        includeFontPadding = false
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
}
