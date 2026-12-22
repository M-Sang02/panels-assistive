package com.manh.panelsassistive

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One-shot screenshot for gestures, quick tiles and panel shortcuts.
 * It uses the Accessibility service frame grab and writes a PNG into
 * Pictures/Panels Assistive, so no MediaProjection prompt is needed.
 */
object ScreenshotCapture {
    private const val TAG = "ScreenshotCapture"
    private const val ALBUM = "Panels Assistive"

    fun take(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(context, R.string.screenshot_needs_android_11, Toast.LENGTH_LONG).show()
            return
        }
        if (!AccessibilityActionService.isConnected()) {
            Toast.makeText(context, R.string.screenshot_needs_accessibility, Toast.LENGTH_LONG).show()
            return
        }
        val appContext = context.applicationContext
        AccessibilityActionService.captureScreen { bitmap ->
            if (bitmap == null) {
                Toast.makeText(appContext, R.string.screenshot_failed, Toast.LENGTH_SHORT).show()
                return@captureScreen
            }
            Thread {
                val saved = save(appContext, bitmap)
                bitmap.recycle()
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    Toast.makeText(
                        appContext,
                        if (saved) R.string.screenshot_saved else R.string.screenshot_failed,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }.start()
        }
    }

    private fun save(context: Context, bitmap: Bitmap): Boolean {
        val values = ContentValues().apply {
            put(
                MediaStore.MediaColumns.DISPLAY_NAME,
                "PanelsAssistive_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
            )
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/$ALBUM"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        return try {
            resolver.openOutputStream(uri)?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            } ?: throw IOException("Missing screenshot output stream")
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null
            )
            true
        } catch (error: Exception) {
            Log.e(TAG, "Unable to save the screenshot", error)
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    }
}
