package com.manh.panelsassistive

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Small themed dialog shown before a quick screen recording: pick the
 * microphones (phone on, outside off, both allowed), then tap ✓.
 * X closes without recording. On ✓ the system screen-capture prompt opens
 * and the shared recording service starts with the same pause/save controls
 * as the quick background recording.
 */
class QuickScreenRecordActivity : Activity() {
    private var phoneEnabled = true
    private var externalEnabled = false
    private var phoneCell: FrameLayout? = null
    private var externalCell: FrameLayout? = null
    private var pendingConfirm = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        phoneEnabled = AppPrefs.screenRecordingMicPhone(this)
        externalEnabled = AppPrefs.screenRecordingMicExternal(this)
        window.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setGravity(Gravity.CENTER)
            val params = attributes
            params.dimAmount = 0.55f
            attributes = params
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        }
        setContentView(buildContent())
    }

    override fun onResume() {
        super.onResume()
        if (pendingConfirm && microphoneNeeded() && !hasMicrophonePermission()) {
            pendingConfirm = false
            requestMicrophonePermission()
        }
    }

    private fun buildContent(): View {
        val root = FrameLayout(this).apply {
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = cardBackground()
        }
        root.addView(card, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(GlassUi.iconTile(this@QuickScreenRecordActivity, "video", sizeDp = 34, glyphDp = 18))
        header.addView(TextView(this@QuickScreenRecordActivity).apply {
            text = "Quay màn hình nhanh"
            textSize = 15f
            setTextColor(GlassUi.TEXT_PRIMARY)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(dp(10), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(header)

        val sourceRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(10))
        }
        phoneCell = sourceCell("smartphone", getString(R.string.recording_phone_source)) {
            phoneEnabled = !phoneEnabled
            AppPrefs.setScreenRecordingMicPhone(this, phoneEnabled)
            refreshSources()
        }
        externalCell = sourceCell("headphones", getString(R.string.recording_external_source)) {
            externalEnabled = !externalEnabled
            AppPrefs.setScreenRecordingMicExternal(this, externalEnabled)
            refreshSources()
        }
        sourceRow.addView(phoneCell, LinearLayout.LayoutParams(dp(56), dp(56)).apply {
            rightMargin = dp(14)
        })
        sourceRow.addView(externalCell, LinearLayout.LayoutParams(dp(56), dp(56)))
        card.addView(sourceRow)

        card.addView(TextView(this).apply {
            text = getString(R.string.screen_record_dialog_hint)
            textSize = 11f
            setTextColor(GlassUi.TEXT_MUTED)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(10))
        })

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        actions.addView(actionButton("x", R.string.screen_record_cancel, STOP_COLOR) { finish() },
            LinearLayout.LayoutParams(dp(56), dp(56)).apply { rightMargin = dp(18) })
        actions.addView(actionButton("check", R.string.screen_record_confirm, GlassUi.ACCENT) {
            confirm()
        }, LinearLayout.LayoutParams(dp(56), dp(56)))
        card.addView(actions)

        refreshSources()
        return root
    }

    private fun sourceCell(icon: String, description: String, onClick: () -> Unit): FrameLayout {
        val cell = FrameLayout(this).apply {
            background = GlassUi.tabSurface(this@QuickScreenRecordActivity, false)
            contentDescription = description
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        cell.addView(
            LucideGlyphView(this, icon, GlassUi.TEXT_PRIMARY),
            FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
        )
        val badge = LucideGlyphView(this, "check", GlassUi.ACCENT).apply { tag = "badge" }
        cell.addView(
            badge,
            FrameLayout.LayoutParams(dp(14), dp(14), Gravity.BOTTOM or Gravity.END).apply {
                rightMargin = dp(6)
                bottomMargin = dp(6)
            }
        )
        return cell
    }

    private fun actionButton(
        icon: String,
        description: Int,
        color: Int,
        onClick: () -> Unit
    ): FrameLayout = FrameLayout(this).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(36, 224, 236, 255))
            setStroke(dp(1), Color.argb(120, 124, 190, 255))
        }
        contentDescription = getString(description)
        isClickable = true
        isFocusable = true
        addView(
            LucideGlyphView(this@QuickScreenRecordActivity, icon, color),
            FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
        )
        setOnClickListener { onClick() }
    }

    private fun refreshSources() {
        phoneCell?.let { cell ->
            cell.background = GlassUi.tabSurface(this, phoneEnabled)
            cell.findViewWithTag<View>("badge")?.visibility =
                if (phoneEnabled) View.VISIBLE else View.GONE
        }
        externalCell?.let { cell ->
            cell.background = GlassUi.tabSurface(this, externalEnabled)
            cell.findViewWithTag<View>("badge")?.visibility =
                if (externalEnabled) View.VISIBLE else View.GONE
        }
    }

    private fun confirm() {
        if (microphoneNeeded() && !hasMicrophonePermission()) {
            pendingConfirm = true
            requestMicrophonePermission()
            return
        }
        AppPrefs.setScreenRecordingMicPhone(this, phoneEnabled)
        AppPrefs.setScreenRecordingMicExternal(this, externalEnabled)
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_PROJECTION)
    }

    private fun microphoneNeeded() = phoneEnabled || externalEnabled

    private fun hasMicrophonePermission() =
        checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun requestMicrophonePermission() {
        val missing = mutableListOf<String>()
        if (!hasMicrophonePermission()) missing.add(android.Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            missing.add(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        if (missing.isEmpty()) {
            confirm()
            return
        }
        requestPermissions(missing.toTypedArray(), REQUEST_PERMISSIONS)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_PERMISSIONS) return
        if (hasMicrophonePermission()) {
            confirm()
        } else {
            Toast.makeText(this, R.string.recording_start_failed, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    @Deprecated("MediaProjection consent returns through the legacy result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_PROJECTION) return
        if (resultCode != RESULT_OK || data == null) {
            Toast.makeText(this, R.string.screen_record_cancelled, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        BackgroundRecordingService.startScreen(this, resultCode, data)
        finish()
    }

    private fun cardBackground(): GradientDrawable = GradientDrawable().apply {
        setColor(Color.argb(244, 10, 22, 38))
        cornerRadius = dp(22).toFloat()
        setStroke(dp(1), Color.argb(150, 124, 190, 255))
    }

    private fun dp(value: Int): Int = GlassUi.dp(this, value)

    companion object {
        private const val REQUEST_PROJECTION = 71
        private const val REQUEST_PERMISSIONS = 72
        private val STOP_COLOR = Color.rgb(255, 122, 122)

        /** Starts the dialog, or stops the running recording (audio or screen). */
        fun launch(context: Context) {
            if (BackgroundRecordingService.isActive) {
                BackgroundRecordingService.requestStop(context)
                return
            }
            context.startActivity(
                Intent(context, QuickScreenRecordActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
