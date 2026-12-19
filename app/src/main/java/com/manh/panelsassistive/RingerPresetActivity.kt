package com.manh.panelsassistive

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * Volume and ringer setup for one saved "Cài đặt chuông" action. It shows the
 * four volume sliders and the three ringer modes; ✓ saves the values into the
 * assigned action and applies them right away.
 */
class RingerPresetActivity : Activity() {
    private var mode = "normal"

    /** Media, call, alarm, notification percentages; -1 means "not set yet". */
    private val volumes = IntArray(4) { -1 }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = GlassUi.PAGE_COLOR
        window.navigationBarColor = GlassUi.PAGE_COLOR
        val preset = ActionDispatcher.ringerPreset(intent.getStringExtra(EXTRA_PRESET).orEmpty())
        if (preset != null) {
            mode = preset.mode
            volumes[0] = preset.media
            volumes[1] = preset.call
            volumes[2] = preset.alarm
            volumes[3] = preset.notification
        }
        fillFromDevice()
        render()
    }

    /** Sliders start at the current device levels so every value is explicit. */
    private fun fillFromDevice() {
        val audio = getSystemService(AudioManager::class.java) ?: return
        streams().forEachIndexed { index, stream ->
            if (volumes[index] >= 0) return@forEachIndexed
            val max = runCatching { audio.getStreamMaxVolume(stream) }.getOrDefault(0)
            if (max <= 0) return@forEachIndexed
            val level = runCatching { audio.getStreamVolume(stream) }.getOrDefault(0)
            volumes[index] = (level * 100 / max).coerceIn(0, 100)
        }
    }

    private fun streams() = intArrayOf(
        AudioManager.STREAM_MUSIC,
        AudioManager.STREAM_VOICE_CALL,
        AudioManager.STREAM_ALARM,
        AudioManager.STREAM_NOTIFICATION
    )

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(28))
            background = GlassUi.pageBackground()
        }
        root.addView(GlassUi.backBar(this) { finish() })
        root.addView(GlassUi.pageHeader(
            this,
            getString(R.string.ringer_preset_title),
            getString(R.string.ringer_preset_description)
        ))
        root.addView(slidersCard())
        root.addView(modesCard())
        root.addView(GlassUi.actionButton(
            this,
            getString(R.string.ringer_preset_save),
            prominent = true
        ) { saveAndApply() })
        GlassUi.setPageContent(this, ScrollView(this).apply { addView(root) })
    }

    private fun slidersCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(title(getString(R.string.ringer_preset_volumes)))
        streams().forEachIndexed { index, _ ->
            val value = volumes[index].coerceIn(0, 100)
            addView(TextView(this@RingerPresetActivity).apply {
                text = "${streamLabel(index)} · $value%"
                textSize = 13f
                setTextColor(GlassUi.TEXT_SECONDARY)
                includeFontPadding = false
                setPadding(0, dp(8), 0, dp(2))
            })
            addView(GlassUi.slider(this@RingerPresetActivity).apply {
                max = 100
                progress = value
                GlassUi.setSliderValueRange(this, 0.0, 1.0, "%")
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (!fromUser) return
                        volumes[index] = progress
                        // Keep the label in step without a full redraw.
                        (bar?.parent as? LinearLayout)?.let { parent ->
                            val labelIndex = parent.indexOfChild(bar) - 1
                            (parent.getChildAt(labelIndex) as? TextView)?.text =
                                "${streamLabel(index)} · $progress%"
                        }
                    }

                    override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                    override fun onStopTrackingTouch(bar: SeekBar?) = Unit
                })
            })
        }
    }

    private fun modesCard(): LinearLayout = GlassUi.glassCard(this).apply {
        addView(title(getString(R.string.ringer_preset_mode)))
        addView(LinearLayout(this@RingerPresetActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            listOf(
                "normal" to R.string.ringer_mode_normal,
                "vibrate" to R.string.ringer_mode_vibrate,
                "silent" to R.string.ringer_mode_silent
            ).forEachIndexed { index, (key, labelId) ->
                addView(GlassUi.actionButton(
                    this@RingerPresetActivity,
                    getString(labelId),
                    prominent = mode == key
                ) {
                    mode = key
                    render()
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (index > 0) marginStart = dp(5)
                    if (index < 2) marginEnd = dp(5)
                })
            }
        })
    }

    private fun saveAndApply() {
        val preset = RingerPreset(
            mode = mode,
            media = volumes[0].coerceAtLeast(0),
            call = volumes[1].coerceAtLeast(0),
            alarm = volumes[2].coerceAtLeast(0),
            notification = volumes[3].coerceAtLeast(0)
        )
        val action = ActionDispatcher.ringerPresetId(preset)
        ActionDispatcher.applyRingerPreset(this, preset)
        setResult(RESULT_OK, Intent().putExtra(EXTRA_PRESET, action))
        finish()
    }

    private fun streamLabel(index: Int) = getString(
        when (index) {
            0 -> R.string.ringer_stream_media
            1 -> R.string.ringer_stream_call
            2 -> R.string.ringer_stream_alarm
            else -> R.string.ringer_stream_notification
        }
    )

    private fun title(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 15f
        setTextColor(GlassUi.TEXT_PRIMARY)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        includeFontPadding = false
    }

    private fun dp(value: Int): Int = GlassUi.dp(this, value)

    companion object {
        const val EXTRA_PRESET = "com.manh.panelsassistive.extra.RINGER_PRESET"

        fun intent(context: Context, presetAction: String?): Intent =
            Intent(context, RingerPresetActivity::class.java).apply {
                if (!presetAction.isNullOrBlank()) putExtra(EXTRA_PRESET, presetAction)
            }
    }
}
