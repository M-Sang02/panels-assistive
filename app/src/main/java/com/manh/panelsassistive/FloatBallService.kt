package com.manh.panelsassistive

import android.Manifest
import android.animation.ValueAnimator
import android.app.Dialog
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.ImageDecoder
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.dynamicanimation.animation.FloatPropertyCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.function.Consumer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

class FloatBallService : Service() {
    private lateinit var windowManager: WindowManager
    /** WindowManager that actually owns the Float Ball window (may be the AccessibilityService's). */
    private var floatBallWindowManager: WindowManager? = null
    private lateinit var widgetHost: AppWidgetHost
    private val handler = Handler(Looper.getMainLooper())
    private val environmentListener: () -> Unit = { handler.post { onEnvironmentChanged() } }
    private val idleModeRunnable = Runnable { enterIdleMode() }
    private var floatBall: FloatBallIconView? = null
    private var floatBallParams: WindowManager.LayoutParams? = null
    private var floatBallAttached = false
    private var floatBallBlurDialog: Dialog? = null
    private var floatBallBlurRadiusApplied = 0
    private var floatBallBlurWidth = 0
    private var floatBallBlurHeight = 0
    private var floatBallBlurCorner = -1
    private var floatBallBlurCaptureGeneration = 0
    private var floatBallBlurCaptureRunnable: Runnable? = null
    private var idleBarView: IdleEdgeBarView? = null
    private var idleBarParams: WindowManager.LayoutParams? = null
    private var idleBarLeftSide = false
    private var idleRestingX: Int? = null
    private var idleRestingY: Int? = null
    private var idleAnimator: ValueAnimator? = null
    private var idlePresentation = IdlePresentation.NORMAL
    private var lastSnappedSideLeft: Boolean? = null
    private var floatBallDragging = false
    /** Ball shown only while a shortcut-opened overlay is on screen. */
    private var temporaryFloatBall = false
    private var fullscreenActive = false
    private var fullscreenShowOnce = false
    private var fullscreenNoticeShown = false
    private var screenInteractive = true
    private var popup: View? = null
    private var popupDialog: Dialog? = null
    private val radialActionDialogs = ArrayList<Dialog>()
    private var radialButtonsSeparateBlur = false
    private var popupList: GridLayout? = null
    private var popupAddButton: View? = null

    /** The hold toolbox (or the empty-cell pencil) shown over the panel content. */
    private var holdToolbarOverlay: View? = null
    /** Empty cell picked in edit mode, painted black until something fills it. */
    private var popupEditCellPosition = -1
    /** Item whose controls are open while editing; null means none is picked. */
    private var popupSelectedItemId: String? = null
    /** True while every item shows its move handle for a quick target swap. */
    private var popupMoveAll = false
    /** Uptime of the first tap outside the panel while editing. */
    private var editOutsideTapAt = 0L
    private val popupBlankCells = mutableMapOf<Int, View>()
    private val popupItemHolders = mutableMapOf<String, FrameLayout>()
    private val popupItemData = mutableMapOf<String, PanelItem>()
    private var popupTemporarilyHidden = false
    private var hideRestore: Runnable? = null
    private var popupEditMode = false
    private var popupEditModeKind = PopupEditMode.ALL
    private var popupEditToolbar: View? = null
    private var popupEditToolbarParams: WindowManager.LayoutParams? = null
    private var popupEditToolbarArrow: LucideGlyphView? = null
    private var popupEditToolbarChoices: LinearLayout? = null
    private var popupEditToolbarAdd: View? = null
    private var popupEditToolbarExpanded = false
    private var popupEditToolbarAbove = true
    private val popupEditToolbarButtons = mutableMapOf<PopupEditMode, View>()
    private val popupEditToolbarGlyphs = mutableMapOf<PopupEditMode, View>()
    /** True while a background recording borrows the ball and its 2-button box. */
    private var recordingControlsVisible = false
    private var recordingPaused = false
    /** Tap on the ball hides the box; a second tap shows it again. */
    private var recordingToolbarHidden = false
    private var recordingToolbar: LinearLayout? = null
    private var recordingToolbarParams: WindowManager.LayoutParams? = null
    private var recordingPauseButton: FrameLayout? = null
    private var recordingPauseGlyph: LucideGlyphView? = null
    private var popupScroller: android.widget.HorizontalScrollView? = null
    private var popupViewport: ScrollView? = null
    /** True while the popup shows the side panel set and docks to one edge. */
    private var sidePanelOpen = false
    /** Panel kind of the tiles currently drawn (widget / side / expansion). */
    private var popupItemScope: String = PANEL_SCOPE_WIDGET
    /** Page that owns the current tiles; null when the expansion panel is up. */
    private var popupPageId: String? = null
    /** Expansion slot of the current tile, or -1. */
    private var popupExpansionSlot: Int = -1
    /** True while an edge drag is building the side panel window off screen. */
    private var sideDragOpening = false
    /** True once the side panel is built off screen by a touch down. */
    private var edgePanelPrepared = false
    /** True while the touch-down prepare builds the panel, not a real open. */
    private var sidePanelPreparing = false
    /** Eased slide of the side panel, cancelled when a new one starts. */
    private var sideSlideSpring: SpringAnimation? = null
    /** Content view that slides; the side panel window itself never moves. */
    private var popupSlideView: View? = null
    /**
     * Glass drawable drawn behind the sliding side panel content. It is a
     * child of the sliding view, not the window background, so it travels with
     * the panel and leaves no haze at the dock.
     */
    private var sideGlassDrawable: Drawable? = null
    /** Finger speed tracker for a drag that starts on the panel itself. */
    private var sideDragVelocity: android.view.VelocityTracker? = null
    /** How far the side panel is slid in, 0 = fully hidden, 1 = open. */
    private var sideSlideProgress = 1f
    private var sideTouchDownX = 0f
    private var sideTouchDownY = 0f
    private var sideTouchSliding = false
    /** True when an edge drag shows the panel straight at its dock. */
    private var sidePanelDockedFromEdge = false
    /** Window width of the side panel, used as the slide travel distance. */
    private var sidePanelWidthPx = 0
    /** Full-screen still for the screen blur scope in the Trợ năng mode. */
    private var screenBlurBackdrop: ScreenBlurBackdrop? = null
    /** Panel dialog the backdrop belongs to, so a late dismissal cannot remove a newer one. */
    private var screenBlurBackdropPanel: Dialog? = null
    /** No dim while the Trợ năng still is being captured, so it is not baked in. */
    private var backdropCaptureInFlight = false
    /** True between hiding the overlays and the scan taking its screenshot. */
    private var screenSearchActive = false
    private var widgetHostListening = false
    private var crossWindowBlurListener: Consumer<Boolean>? = null
    private var brightnessPermissionPrompted = false
    /** The blur-mode hint is asked at most once per service session. */
    private var blurModePrompted = false
    private var longPressTriggered = false
    private var tapCount = 0
    private var downRawX = 0f
    private var downRawY = 0f
    private var downWindowX = 0
    private var downWindowY = 0
    private var torchCameraId: String? = null
    private var torchOn = false
    private var torchCallbackRegistered = false
    private var overlaySurface = OverlaySurface.NONE

    private enum class OverlaySurface { NONE, WIDGETS, EXPANSION, BRIGHTNESS, RADIAL }
    private enum class IdlePresentation { NORMAL, FADE, PEEK, EDGE_BAR }
    /** ICON is the icon tool: it shrinks the box to one tool and picks a tile. */
    private enum class PopupEditMode { ALL, DELETE, RESIZE, MOVE, ICON }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId != torchCameraId) return
            torchOn = enabled
            AppPrefs.setFlashlightEnabled(this@FloatBallService, enabled)
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId != torchCameraId) return
            torchOn = false
            AppPrefs.setFlashlightEnabled(this@FloatBallService, false)
        }
    }

    private val configurationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_CONFIGURATION_CHANGED -> {
                    repositionFloatBall(preserveIdlePresentation = true)
                    if (popup != null) {
                        startWidgetUpdates()
                        populateWidgetList()
                    }
                }
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractive = false
                    cancelIdleTimer()
                    cancelIdleAnimation()
                    if (idlePresentation != IdlePresentation.NORMAL) {
                        wakeFromIdle(animated = false)
                    }
                    floatBall?.onScreenOff()
                    // Nothing in the widget panel is visible while the screen is off.
                    if (popupList != null) stopWidgetUpdates()
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenInteractive = true
                    floatBall?.onScreenOn()
                    scheduleIdleMode()
                    if (popupList != null) {
                        startWidgetUpdates()
                        populateWidgetList()
                    }
                }
            }
        }
    }

    private val longPressRunnable = Runnable {
        longPressTriggered = true
        handler.removeCallbacks(tapSequenceRunnable)
        tapCount = 0
        if (recordingControlsVisible) {
            // Holding the ball does the same as a tap: show or hide the box.
            toggleRecordingToolbar()
        } else if (radialMenuRoot != null) {
            // Holding the ball while the arc menu is open goes to its settings.
            if (AppPrefs.radialMenuLongPressSettings(this)) {
                openRadialMenuSettings()
            } else {
                removeRadialMenu()
            }
        } else if (popupList != null && popupDialog?.isShowing == true) {
            if (popupEditMode) exitPanelEditMode() else enterPanelEditMode()
        } else {
            ActionDispatcher.dispatch(
                this,
                AppPrefs.action(this, Gesture.LONG_PRESS, ActionDispatcher.FLASHLIGHT)
            )
        }
    }

    private val tapSequenceRunnable = Runnable {
        val taps = tapCount
        tapCount = 0
        if (taps > 0) dispatchTaps(taps)
    }

    /** Highest tap count the current sequence waits for before firing. */
    private fun tapLimit(): Int =
        maxOf(3, AppPrefs.tapGestures(this).maxOfOrNull { it.count } ?: 0)

    private fun dispatchTaps(taps: Int) {
        if (popupDialog?.isShowing == true) {
            when (taps) {
                1 -> removePopup()
                2 -> switchToNextPanel()
                3 -> openPanelSettingsFromPopup()
            }
            return
        }
        val action = when (taps) {
            1 -> AppPrefs.action(this, Gesture.SINGLE_TAP, ActionDispatcher.EXPANSION_PANEL)
            2 -> AppPrefs.action(this, Gesture.DOUBLE_TAP, ActionDispatcher.WIDGET_POPUP)
            3 -> AppPrefs.action(this, Gesture.TRIPLE_TAP, ActionDispatcher.RADIAL_MENU)
            else -> AppPrefs.tapGestures(this).firstOrNull { it.count == taps }?.action
        } ?: return
        ActionDispatcher.dispatch(this, action)
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        instance = this
        ActionDispatcher.dropEdgePanelActions(this)
        screenInteractive = getSystemService(android.os.PowerManager::class.java)?.isInteractive ?: true
        // Keep the level observers alive while the service runs so the volume
        // and brightness cards follow the hardware keys even after the launcher
        // stops refreshing them.
        WidgetLevelObserver.ensure(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        torchOn = AppPrefs.flashlightEnabled(this)
        getSystemService(CameraManager::class.java)?.let { cameraManager ->
            if (checkSelfPermission(Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                torchCameraId = findTorchCameraId(cameraManager)
            }
            try {
                cameraManager.registerTorchCallback(torchCallback, handler)
                torchCallbackRegistered = true
            } catch (error: Exception) {
                Log.w(TAG, "Unable to observe flashlight state", error)
            }
        }
        widgetHost = AppWidgetHost(applicationContext, WIDGET_HOST_ID)
        NotificationChannels.ensure(this)
        startInForeground()
        PanelsAccessibilityEnvironment.addListener(environmentListener)
        // The handle can be on while the ball is off; the host starts this
        // service for that case and keeps it alive until both are off.
        EdgeSidebarHost.sync(this)
        // Pick up a fullscreen state that started before this service did.
        handler.post { onEnvironmentChanged() }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(configurationReceiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(configurationReceiver, filter)
        }
    }

    /**
     * The widget host only listens while the widget panel is open, so widgets do
     * not keep receiving/applying updates in the background and drain the battery.
     */
    private fun startWidgetUpdates() {
        if (widgetHostListening) return
        try {
            widgetHost.startListening()
            widgetHostListening = true
        } catch (error: Exception) {
            Log.e(TAG, "Unable to start widget host", error)
            Toast.makeText(this, R.string.widget_host_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    private fun stopWidgetUpdates() {
        if (!widgetHostListening) return
        try {
            widgetHost.stopListening()
        } catch (error: Exception) {
            Log.w(TAG, "Unable to pause widget host", error)
        }
        widgetHostListening = false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE_ACCESSIBILITY &&
            !AppPrefs.hasOverlayPermission(this)
        ) {
            AccessibilityActionService.pauseOrOpenSettings(this)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent?.action != ACTION_STOP &&
            intent?.action != ACTION_TOGGLE_FLASHLIGHT &&
            !AppPrefs.hasOverlayPermission(this)
        ) {
            AppPrefs.setFloatBallEnabled(this, false)
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_STOP -> {
                AppPrefs.setFloatBallEnabled(this, false)
                AppPrefs.setFloatBallHiddenUntil(this, 0L)
                cancelBallNotifications()
                if (EdgeSidebarPrefs.enabled(this) && AppPrefs.hasOverlayPermission(this)) {
                    // Only the ball goes away. The edge handle keeps this service.
                    removePopup()
                    keepFloatBallAvailable()
                    return START_STICKY
                }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW_POPUP -> {
                sidePanelOpen = intent.getBooleanExtra(EXTRA_PANEL_SIDE, false)
                intent.getStringExtra(EXTRA_PANEL_ID)?.let {
                    AppPrefs.setCurrentPanel(this, usesLandscapeLayout(), it, sidePanelOpen)
                }
                showBallForOverlay()
                showPopup()
                return START_STICKY
            }
            ACTION_HIDE_POPUP -> {
                removePopup()
                return START_STICKY
            }
            ACTION_HIDE_POPUP_TEMPORARY -> {
                hidePopupForActivity()
                return START_STICKY
            }
            ACTION_PAUSE_ACCESSIBILITY -> {
                removePopup(stopIfEmpty = false)
                handler.postDelayed({
                    AccessibilityActionService.pauseOrOpenSettings(this)
                    if (floatBall == null) keepFloatBallAvailable()
                }, 100L)
                return START_STICKY
            }
            ACTION_SHOW_EXPANSION_PANEL -> {
                showExpansionPanel()
                return START_STICKY
            }
            ACTION_SHOW_RADIAL_MENU -> {
                if (isRadialMenuShowing()) {
                    removeRadialMenu()
                } else {
                    showRadialMenu()
                }
                return START_STICKY
            }
            ACTION_SHOW_BRIGHTNESS_SLIDER -> {
                showBrightnessSlider()
                return START_STICKY
            }
            ACTION_SCREEN_SEARCH -> {
                showScreenSearch()
                return START_STICKY
            }
            ACTION_RECORDING_STARTED -> {
                enterRecordingControls(
                    intent.getBooleanExtra(EXTRA_RECORDING_PAUSED, false)
                )
                return START_STICKY
            }
            ACTION_RECORDING_PAUSED -> {
                if (recordingControlsVisible) {
                    recordingPaused = intent.getBooleanExtra(EXTRA_RECORDING_PAUSED, false)
                    updateRecordingPauseState()
                }
                return START_STICKY
            }
            ACTION_RECORDING_STOPPED -> {
                exitRecordingControls()
                if (AppPrefs.floatBallEnabled(this) || EdgeSidebarPrefs.enabled(this) ||
                    popup != null
                ) {
                    keepFloatBallAvailable()
                    return START_STICKY
                }
                stopSelf(startId)
                return START_NOT_STICKY
            }
            ACTION_CANCEL_HIDE -> {
                hideRestore?.let { handler.removeCallbacks(it) }
                hideRestore = null
                AppPrefs.setFloatBallHiddenUntil(this, 0L)
                cancelHideNotification()
                if (AppPrefs.floatBallEnabled(this)) applyEnvironment()
                return START_STICKY
            }
            ACTION_FULLSCREEN_SHOW_ONCE -> {
                fullscreenShowOnce = true
                cancelFullscreenNotification()
                applyEnvironment()
                return START_STICKY
            }
            ACTION_DISABLE_FULLSCREEN_HIDE -> {
                AppPrefs.setFloatBallAutoHideFullscreen(this, false)
                fullscreenShowOnce = false
                cancelFullscreenNotification()
                applyEnvironment()
                return START_STICKY
            }
            ACTION_HIDE_BALL -> {
                hideFloatBall(intent.getIntExtra(EXTRA_HIDE_MINUTES, 0))
                return START_STICKY
            }
            ACTION_TOGGLE_FLASHLIGHT -> {
                if (AppPrefs.floatBallEnabled(this)) showFloatBall()
                performFlashlightToggle()
                if (floatBall == null && popup == null) {
                    stopSelf(startId)
                    return START_NOT_STICKY
                }
                return START_STICKY
            }
            ACTION_REFRESH_PANEL_LAYOUT -> {
                if (popupDialog?.isShowing == true) {
                    removePopup(stopIfEmpty = false)
                    showPopup()
                }
                return START_STICKY
            }
            ACTION_REFRESH_WIDGETS -> {
                if (popup != null && popupList == null) {
                    if (popupTemporarilyHidden) {
                        popupTemporarilyHidden = false
                        popupDialog?.show()
                    }
                    if (floatBall == null && overlaySurface == OverlaySurface.WIDGETS) {
                        showBallForOverlay()
                    }
                    bringFloatBallToFront()
                    syncPanelEditToolbar()
                    return START_STICKY
                }
                if (popup != null) {
                    startWidgetUpdates()
                    populateWidgetList()
                }
                if (popupTemporarilyHidden) {
                    popupTemporarilyHidden = false
                    popupDialog?.show()
                }
                if (floatBall == null && overlaySurface == OverlaySurface.WIDGETS) {
                    showBallForOverlay()
                }
                bringFloatBallToFront()
                syncPanelEditToolbar()
                return START_STICKY
            }
            ACTION_UPDATE_FLOAT_BALL -> {
                syncFullscreenState()
                applyEnvironment()
                return START_STICKY
            }
            ACTION_UPDATE_FLOAT_BALL_APPEARANCE -> {
                updateFloatBallAppearance()
                return START_STICKY
            }
            ACTION_REFRESH_FLOAT_BALL_ICON -> {
                val view = floatBall
                if (view != null) view.setIconSources(this) else applyEnvironment()
                return START_STICKY
            }
            ACTION_UPDATE_IDLE_MODE -> {
                applyIdleConfiguration()
                return START_STICKY
            }
            ACTION_SYNC_OVERLAYS -> {
                if (EdgeSidebarPrefs.enabled(this)) EdgeSidebarHost.sync(this)
                if (!AppPrefs.floatBallEnabled(this) &&
                    popup == null && popupDialog?.isShowing != true
                ) {
                    // Stops this service when the ball and the handle are both off.
                    keepFloatBallAvailable()
                }
                return START_STICKY
            }
            ACTION_UPDATE_POPUP_APPEARANCE -> {
                popupDialog?.window?.let { window -> applyPopupBlur(window, overlaySurface) }
                if (popupDialog?.isShowing == true) {
                    when (overlaySurface) {
                        OverlaySurface.WIDGETS -> popupDialog?.window?.let { window ->
                            window.setBackgroundDrawable(popupPanelBackground())
                            window.decorView.setPadding(0, 0, 0, 0)
                            // Re-apply so the background blur survives the drawable swap.
                            applyPopupBlur(window, OverlaySurface.WIDGETS)
                        }
                        OverlaySurface.EXPANSION -> showExpansionPanel()
                        OverlaySurface.BRIGHTNESS -> showBrightnessSlider()
                        OverlaySurface.RADIAL -> showRadialMenu()
                        OverlaySurface.NONE -> Unit
                    }
                }
                return START_STICKY
            }
        }

        if (!AppPrefs.hasOverlayPermission(this)) {
            AppPrefs.setFloatBallEnabled(this, false)
            stopSelf()
            return START_NOT_STICKY
        }
        // A plain start means the user turned the ball back on, which ends any
        // temporary hide; a null restart keeps the remaining hide time.
        if (intent != null) {
            hideRestore?.let { handler.removeCallbacks(it) }
            hideRestore = null
            AppPrefs.setFloatBallHiddenUntil(this, 0L)
            cancelHideNotification()
        }
        scheduleFloatBallRestore()
        AppPrefs.setFloatBallEnabled(this, true)
        showFloatBall()
        QuickSettingsTiles.updateListeningServices(this)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        if (instance === this) instance = null
        recordingControlsVisible = false
        removeRecordingToolbar()
        EdgeSidebarHost.release()
        cancelIdleTimer()
        cancelIdleAnimation()
        PanelsAccessibilityEnvironment.removeListener(environmentListener)
        if (torchCallbackRegistered) {
            torchCallbackRegistered = false
            try {
                getSystemService(CameraManager::class.java)
                    ?.unregisterTorchCallback(torchCallback)
            } catch (error: Exception) {
                Log.w(TAG, "Unable to stop observing flashlight state", error)
            }
        }
        handler.removeCallbacksAndMessages(null)
        crossWindowBlurListener?.let { listener ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                windowManager.removeCrossWindowBlurEnabledListener(listener)
            }
        }
        crossWindowBlurListener = null
        try {
            unregisterReceiver(configurationReceiver)
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Configuration receiver was already unregistered", error)
        }
        removePopup(stopIfEmpty = false)
        removeRadialMenu(restoreFloatBall = false)
        removeFloatBall()
        cancelBallNotifications()
        stopWidgetUpdates()
        QuickSettingsTiles.updateListeningServices(this)
        super.onDestroy()
    }

    private fun startInForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    /**
     * Plain system-style ongoing card: monochrome small icon, no colorized
     * background and no oversized artwork, so it reads like the stock
     * "running in background" notification instead of a custom blue banner.
     */
    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // The channel already has sound and vibration disabled.
            Notification.Builder(this, NotificationChannels.BACKGROUND)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).apply {
                @Suppress("DEPRECATION")
                setPriority(Notification.PRIORITY_LOW)
            }
        }
        return builder
            .setSmallIcon(android.graphics.drawable.Icon.createWithBitmap(ballNotificationBitmap(96, true)))
            .setContentTitle(getString(R.string.float_ball_notification_title))
            .setContentText(getString(R.string.float_ball_notification_text))
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setShowWhen(false)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()
    }

    private fun notificationBuilder(channel: String): Notification.Builder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channel)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).apply {
                @Suppress("DEPRECATION")
                setPriority(Notification.PRIORITY_LOW)
            }
        }

    private fun notificationServiceIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, FloatBallService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** Dismissable notice for a timed hide; tapping it ends the hide. */
    private fun showHideNotification(minutes: Int, until: Long) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(until))
        val text = getString(R.string.hide_notification_text, minutes, clock)
        val notification = notificationBuilder(NotificationChannels.OTHER)
            .setSmallIcon(
                android.graphics.drawable.Icon.createWithBitmap(ballNotificationBitmap(96, true))
            )
            .setContentTitle(getString(R.string.hide_notification_title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(notificationServiceIntent(ACTION_CANCEL_HIDE, 4201))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        manager.notify(HIDE_NOTIFICATION_ID, notification)
    }

    /** Dismissable notice while fullscreen auto-hide is active. */
    private fun showFullscreenNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val text = getString(R.string.fullscreen_hide_notification_text)
        val notification = notificationBuilder(NotificationChannels.OTHER)
            .setSmallIcon(
                android.graphics.drawable.Icon.createWithBitmap(ballNotificationBitmap(96, true))
            )
            .setContentTitle(getString(R.string.fullscreen_hide_notification_title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(notificationServiceIntent(ACTION_FULLSCREEN_SHOW_ONCE, 4202))
            .addAction(
                0,
                getString(R.string.fullscreen_auto_hide_disable_action),
                notificationServiceIntent(ACTION_DISABLE_FULLSCREEN_HIDE, 4203)
            )
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        manager.notify(FULLSCREEN_NOTIFICATION_ID, notification)
    }

    private fun cancelHideNotification() {
        (getSystemService(NOTIFICATION_SERVICE) as? NotificationManager)
            ?.cancel(HIDE_NOTIFICATION_ID)
    }

    private fun cancelFullscreenNotification() {
        (getSystemService(NOTIFICATION_SERVICE) as? NotificationManager)
            ?.cancel(FULLSCREEN_NOTIFICATION_ID)
    }

    private fun cancelBallNotifications() {
        cancelHideNotification()
        cancelFullscreenNotification()
    }

    private fun ballNotificationBitmap(sizePx: Int, silhouette: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val drawable = getDrawable(R.drawable.panels_assistive_ball)?.mutate()
        if (silhouette) drawable?.setTint(Color.WHITE)
        drawable?.setBounds(0, 0, sizePx, sizePx)
        drawable?.draw(canvas)
        return bitmap
    }

    private fun showFloatBall(ignoreHidden: Boolean = false) {
        if (floatBall != null || idleBarView != null) return
        // A recording borrows the ball, so it shows even when the user hid or
        // switched the ball off. The saved state comes back when it stops.
        if (!recordingControlsVisible &&
            (floatBallSuppressed() || fullscreenHidesBall() ||
                (!ignoreHidden && floatBallHidden()))
        ) return
        val size = dp(AppPrefs.floatBallSize(this))
        val view = FloatBallIconView(this).apply {
            setIconSources(this@FloatBallService)
            setCornerPercent(AppPrefs.floatBallCorner(this@FloatBallService))
            setCloseState(overlaySurface != OverlaySurface.NONE)
            alpha = AppPrefs.floatBallOpacity(this@FloatBallService) / 100f
            elevation = dp(8).toFloat()
            setOnTouchListener(floatBallTouchListener)
        }
        val hostManager = floatBallHostWindowManager()
        val params = WindowManager.LayoutParams(
            size,
            size,
            floatBallWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (sidePanelToolsBallBorrowed()) {
                // Side panel edit: park the ball in the free half so the panel
                // window never covers it, wherever the ball was saved before.
                x = borrowedBallX(size)
                y = borrowedBallY(size)
            } else {
                val position = AppPrefs.position(this@FloatBallService) ?: Pair(1f, 0.5f)
                x = (position.first * maxX(size)).toInt()
                y = safeTop() + (position.second * maxY(size)).toInt()
                if (AppPrefs.floatBallEdgeHideEnabled(this@FloatBallService)) {
                    applyEdgeHide(this, size)
                }
            }
        }
        rememberSnappedSide(params.x, size)
        try {
            updateFloatBallBlurSurface(params)
            hostManager.addView(view, params)
            floatBallWindowManager = hostManager
            floatBall = view
            floatBallParams = params
            floatBallAttached = true
            idlePresentation = IdlePresentation.NORMAL
            scheduleIdleMode()
        } catch (error: WindowManager.BadTokenException) {
            removeFloatBallBlurSurface()
            Log.e(TAG, "Unable to display floating shortcut", error)
            Toast.makeText(this, R.string.overlay_permission_required, Toast.LENGTH_LONG).show()
            stopSelf()
        } catch (error: SecurityException) {
            removeFloatBallBlurSurface()
            Log.e(TAG, "Overlay permission was revoked before the floating shortcut appeared", error)
            AppPrefs.setFloatBallEnabled(this, false)
            stopSelf()
        }
    }

    /**
     * Places a ball-sized, non-touchable blur surface behind the Float Ball.
     * Background blur follows the surface shape, like the separate radial
     * action-button windows, and never requests blur behind the whole screen.
     * The regular Float Ball window is brought above this surface.
     */
    private fun updateFloatBallBlurSurface(params: WindowManager.LayoutParams): Boolean {
        val screenshotBlur = blurScreenshotFallbackNeeded()
        val nativeBlur = AppPrefs.popupBlurMode(this) != AppPrefs.BLUR_MODE_ACCESSIBILITY &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && WindowBlur.enabled(this)
        val radius = if (AppPrefs.floatBallBlurEnabled(this) && (screenshotBlur || nativeBlur)) {
            AppPrefs.popupBlurRadius(this).coerceIn(1, 80)
        } else 0
        if (radius <= 0) {
            removeFloatBallBlurSurface()
            return false
        }

        var created = false
        var dialog = floatBallBlurDialog
        if (dialog == null) {
            dialog = Dialog(this, R.style.GlassOverlayDialog).apply {
                setContentView(View(this@FloatBallService))
                setCancelable(false)
                setCanceledOnTouchOutside(false)
            }
            floatBallBlurDialog = dialog
            created = true
        }

        val window = dialog.window ?: return created
        val cornerPercent = AppPrefs.floatBallCorner(this).coerceIn(0, 100)
        if (created) {
            window.setType(overlayWindowType())
            window.setFormat(PixelFormat.TRANSLUCENT)
            window.addFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            )
            window.clearFlags(
                WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                    WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false)
                window.decorView.setOnApplyWindowInsetsListener { _, _ ->
                    android.view.WindowInsets.CONSUMED
                }
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility =
                    window.decorView.systemUiVisibility or
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                @Suppress("DEPRECATION")
                window.decorView.setOnApplyWindowInsetsListener { _, insets ->
                    insets.consumeSystemWindowInsets()
                }
            }
        }
        // The idle peek can move half of the ball outside the display. Keep
        // the blur window's layout limits identical or WindowManager clamps
        // the backdrop at the edge while the ball itself continues inward.
        val allowOutsideDisplay = params.flags and
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS != 0
        val blurWindowAllowsOutside = window.attributes.flags and
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS != 0
        if (allowOutsideDisplay != blurWindowAllowsOutside) {
            if (allowOutsideDisplay) {
                window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            }
        }
        val geometryChanged = created || params.width != floatBallBlurWidth ||
            params.height != floatBallBlurHeight || cornerPercent != floatBallBlurCorner
        if (geometryChanged) {
            window.setBackgroundDrawable(GradientDrawable().apply {
                cornerRadius = params.width.coerceAtLeast(1) * 0.5f * cornerPercent / 100f
                // In screenshot mode the sampled crop supplies the glass; native
                // blur uses a faint translucent surface to reveal the compositor.
                setColor(if (screenshotBlur) Color.TRANSPARENT else Color.argb(14, 255, 255, 255))
            })
            floatBallBlurWidth = params.width
            floatBallBlurHeight = params.height
            floatBallBlurCorner = cornerPercent
        }
        window.attributes = window.attributes.apply {
            width = params.width
            height = params.height
            gravity = Gravity.TOP or Gravity.START
            x = params.x
            y = params.y
            dimAmount = 0f
        }
        if (!dialog.isShowing) dialog.show()
        dialog.window?.let { shown ->
            shown.setLayout(params.width, params.height)
            shown.attributes = shown.attributes.apply {
                gravity = Gravity.TOP or Gravity.START
                x = params.x
                y = params.y
                dimAmount = 0f
            }
            shown.decorView.setPadding(0, 0, 0, 0)
            val nativeRadius = if (screenshotBlur) 0 else radius
            if (nativeRadius != floatBallBlurRadiusApplied) {
                shown.setBackgroundBlurRadius(nativeRadius)
                floatBallBlurRadiusApplied = nativeRadius
            }
            if (screenshotBlur && radius > 0) {
                scheduleFloatBallScreenshotBackdrop(params, shown, radius, cornerPercent)
            }
        }
        return created
    }

    private fun removeFloatBallBlurSurface() {
        floatBallBlurCaptureGeneration++
        floatBallBlurCaptureRunnable?.let(handler::removeCallbacks)
        floatBallBlurCaptureRunnable = null
        floatBallBlurDialog?.dismiss()
        floatBallBlurDialog = null
        floatBallBlurRadiusApplied = 0
        floatBallBlurWidth = 0
        floatBallBlurHeight = 0
        floatBallBlurCorner = -1
    }

    private fun scheduleFloatBallScreenshotBackdrop(
        params: WindowManager.LayoutParams,
        window: android.view.Window,
        radius: Int,
        cornerPercent: Int
    ) {
        val generation = ++floatBallBlurCaptureGeneration
        floatBallBlurCaptureRunnable?.let(handler::removeCallbacks)
        val capture = Runnable {
            floatBallBlurCaptureRunnable = null
            if (generation != floatBallBlurCaptureGeneration || !blurScreenshotFallbackNeeded()) return@Runnable
            val x = params.x
            val y = params.y
            val width = params.width
            val height = params.height
            val ball = floatBall
            val oldAlpha = ball?.alpha
            if (ball?.isAttachedToWindow == true) ball.alpha = 0f
            val restoreBall = Runnable {
                if (ball?.isAttachedToWindow == true && oldAlpha != null) ball.alpha = oldAlpha
            }
            handler.postDelayed(restoreBall, 420L)
            handler.postDelayed({
                AccessibilityActionService.captureScreen { frame ->
                    handler.post {
                        handler.removeCallbacks(restoreBall)
                        restoreBall.run()
                        if (generation != floatBallBlurCaptureGeneration) return@post
                        val activeDialog = floatBallBlurDialog
                        val backdrop = frame?.let {
                            val cornerDp = (width / resources.displayMetrics.density *
                                0.5f * cornerPercent / 100f).roundToInt()
                            radialButtonBackdrop(it, x, y, width, radius, cornerDp)
                        }
                        if (backdrop != null && activeDialog?.isShowing == true) {
                            activeDialog.window?.let { activeWindow ->
                                activeWindow.setBackgroundDrawable(backdrop)
                                activeWindow.decorView.setPadding(0, 0, 0, 0)
                            }
                        } else if (activeDialog?.isShowing == true &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && WindowBlur.enabled(this)
                        ) {
                            activeDialog.window?.setBackgroundBlurRadius(radius)
                            floatBallBlurRadiusApplied = radius
                        }
                    }
                }
            }, 32L)
        }
        floatBallBlurCaptureRunnable = capture
        handler.postDelayed(capture, 90L)
    }

    /** True while the blacklist asks for no ball. */
    private fun floatBallSuppressed(): Boolean =
        PanelsAccessibilityEnvironment.isBlocked(this)

    /** True while the user asked the ball to stay away for a while. */
    private fun floatBallHidden(): Boolean =
        System.currentTimeMillis() < AppPrefs.floatBallHiddenUntil(this)

    private fun hideFloatBall(minutes: Int) {
        if (minutes <= 0) return
        val until = System.currentTimeMillis() + minutes * 60_000L
        AppPrefs.setFloatBallHiddenUntil(this, until)
        removeFloatBall()
        scheduleFloatBallRestore()
        showHideNotification(minutes, until)
    }

    /** Keeps the hide across service restarts; fires once the deadline passes. */
    private fun scheduleFloatBallRestore() {
        hideRestore?.let { handler.removeCallbacks(it) }
        hideRestore = null
        val delay = AppPrefs.floatBallHiddenUntil(this) - System.currentTimeMillis()
        if (delay <= 0) {
            AppPrefs.setFloatBallHiddenUntil(this, 0L)
            cancelHideNotification()
            return
        }
        val runnable = Runnable {
            hideRestore = null
            AppPrefs.setFloatBallHiddenUntil(this, 0L)
            cancelHideNotification()
            applyEnvironment()
        }
        hideRestore = runnable
        handler.postDelayed(runnable, delay)
    }

    /** True while the fullscreen auto-hide keeps the ball off screen. */
    private fun fullscreenHidesBall(): Boolean =
        AppPrefs.floatBallAutoHideFullscreen(this) &&
            PanelsAccessibilityEnvironment.isFullscreen() &&
            !fullscreenShowOnce

    private fun onEnvironmentChanged() {
        syncFullscreenState()
        applyEnvironment()
    }

    private fun syncFullscreenState() {
        val fullscreen = PanelsAccessibilityEnvironment.isFullscreen()
        if (!fullscreen) {
            fullscreenActive = false
            fullscreenShowOnce = false
            fullscreenNoticeShown = false
            cancelFullscreenNotification()
            return
        }
        if (!fullscreenActive) {
            fullscreenActive = true
            fullscreenShowOnce = false
            fullscreenNoticeShown = false
        }
        val enabled = AppPrefs.floatBallAutoHideFullscreen(this) &&
            AppPrefs.floatBallEnabled(this) &&
            AppPrefs.hasOverlayPermission(this)
        if (!enabled) {
            fullscreenShowOnce = false
            fullscreenNoticeShown = false
            cancelFullscreenNotification()
            return
        }
        if (fullscreenShowOnce) {
            cancelFullscreenNotification()
        } else if (!fullscreenNoticeShown) {
            fullscreenNoticeShown = true
            showFullscreenNotification()
        }
    }

    private fun applyEnvironment() {
        if (!AppPrefs.floatBallEnabled(this)) return
        if (floatBall != null && floatBallParams?.type != floatBallWindowType()) {
            removeFloatBall()
        }
        if (floatBallSuppressed() || floatBallHidden() || fullscreenHidesBall()) {
            removeFloatBall()
            return
        }
        if (floatBall == null) {
            if (AppPrefs.hasOverlayPermission(this)) showFloatBall()
        } else {
            repositionFloatBall()
        }
    }

    /** Refresh fill, border and blur without rebuilding or reloading the chosen image. */
    private fun updateFloatBallAppearance() {
        val view = floatBall
        if (view == null) {
            applyEnvironment()
            return
        }
        view.updateAppearance(this)
        val params = floatBallParams ?: return
        if (floatBallAttached) attachOrUpdateFloatBall(view, params)
    }

    private val floatBallTouchListener = View.OnTouchListener { _, event ->
        val view = floatBall ?: return@OnTouchListener false
        val params = floatBallParams ?: return@OnTouchListener false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelIdleTimer()
                if (idlePresentation != IdlePresentation.NORMAL) {
                    Log.d(TAG, "User interaction exits idle presentation=$idlePresentation")
                }
                val restingX = if (idlePresentation == IdlePresentation.PEEK) {
                    idleRestingX ?: params.x
                } else {
                    params.x
                }
                val restingY = if (idlePresentation == IdlePresentation.PEEK) {
                    idleRestingY ?: params.y
                } else {
                    params.y
                }
                wakeFromIdle(animated = true)
                view.onUserInteraction()
                downRawX = event.rawX
                downRawY = event.rawY
                downWindowX = restingX
                downWindowY = restingY
                floatBallDragging = false
                longPressTriggered = false
                handler.postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val distance = kotlin.math.hypot(
                    (event.rawX - downRawX).toDouble(),
                    (event.rawY - downRawY).toDouble()
                )
                if (distance > ViewConfiguration.get(this).scaledTouchSlop) {
                    if (!floatBallDragging) {
                        floatBallDragging = true
                        cancelIdleAnimation()
                        idlePresentation = IdlePresentation.NORMAL
                        lastSnappedSideLeft = null
                        idleRestingX = null
                        idleRestingY = null
                        setPeekWindowLimits(params, allowOutside = false)
                        view.alpha = AppPrefs.floatBallOpacity(this) / 100f
                    }
                    handler.removeCallbacks(longPressRunnable)
                    params.x = (downWindowX + event.rawX - downRawX).toInt()
                    params.y = (downWindowY + event.rawY - downRawY).toInt()
                    clampPosition(params, view.width.takeIf { it > 0 } ?: dp(AppPrefs.floatBallSize(this)))
                    updateAttachedBallPosition()
                }
                true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                if (longPressTriggered) {
                    floatBallDragging = false
                    scheduleIdleMode()
                    true
                } else {
                    val moved = kotlin.math.hypot(
                        (event.rawX - downRawX).toDouble(),
                        (event.rawY - downRawY).toDouble()
                    ) > ViewConfiguration.get(this).scaledTouchSlop
                    // The side panel only borrows the ball as a tools handle;
                    // its drag must not move the ball the user keeps on screen.
                    val borrowed = sidePanelToolsBallBorrowed()
                    if (moved) {
                        idleRestingX = null
                        idleRestingY = null
                        if (!borrowed) {
                            if (AppPrefs.snapToEdge(this)) {
                                val sizePx = view.width.takeIf { it > 0 } ?: dp(AppPrefs.floatBallSize(this))
                                params.x = if (params.x + sizePx / 2 < resources.displayMetrics.widthPixels / 2) {
                                    0
                                } else {
                                    maxX(sizePx)
                                }
                                rememberSnappedSide(params.x, sizePx)
                                updateAttachedBallPosition()
                            } else {
                                lastSnappedSideLeft = null
                            }
                            persistPosition(params, view.width.takeIf { it > 0 } ?: dp(AppPrefs.floatBallSize(this)))
                            if (AppPrefs.floatBallEdgeHideEnabled(this)) {
                                applyEdgeHide(params, view.width.takeIf { it > 0 } ?: dp(AppPrefs.floatBallSize(this)))
                                updateAttachedBallPosition()
                            }
                            repositionRadialMenu()
                        }
                    } else {
                        handleTap()
                    }
                    floatBallDragging = false
                    scheduleIdleMode()
                    true
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                floatBallDragging = false
                scheduleIdleMode()
                true
            }
            else -> false
        }
    }

    private fun handleTap() {
        if (recordingControlsVisible) {
            toggleRecordingToolbar()
            return
        }
        // While editing, a tap on the ball saves and leaves edit mode, like before.
        if (isPanelEditActive()) {
            exitPanelEditMode()
            return
        }
        if (popupDialog?.isShowing == true &&
            outsidePanelMode(overlaySurface) == AppPrefs.OUTSIDE_PANEL_CLOSE_ON_BALL
        ) {
            removePopup()
            return
        }
        if (isRadialMenuShowing()) {
            removeRadialMenu()
            return
        }
        if (popupDialog?.isShowing == true) {
            tapCount++
            handler.removeCallbacks(tapSequenceRunnable)
            if (tapCount >= 3) {
                val taps = tapCount
                tapCount = 0
                if (taps == 3) openPanelSettingsFromPopup()
            } else {
                handler.postDelayed(
                    tapSequenceRunnable,
                    ViewConfiguration.getDoubleTapTimeout().toLong()
                )
            }
            return
        }
        if (popup != null) {
            removePopup()
            return
        }
        tapCount++
        handler.removeCallbacks(tapSequenceRunnable)
        if (tapCount >= tapLimit()) {
            val taps = tapCount
            tapCount = 0
            dispatchTaps(taps)
        } else {
            handler.postDelayed(tapSequenceRunnable, ViewConfiguration.getDoubleTapTimeout().toLong())
        }
    }

    private fun switchToNextPanel() {
        val landscape = usesLandscapeLayout()
        val pages = AppPrefs.panelPages(this, landscape, sidePanelOpen)
        if (pages.size < 2) return
        val currentIndex = pages.indexOfFirst {
            it.id == AppPrefs.currentPanelId(this, landscape, sidePanelOpen)
        }
        val nextPage = pages[(currentIndex.coerceAtLeast(0) + 1) % pages.size]
        AppPrefs.setCurrentPanel(this, landscape, nextPage.id, sidePanelOpen)
        removePopup()
        showPopup()
    }

    /** Triple tap while the panel is open jumps straight to the panel settings. */
    private fun openPanelSettingsFromPopup() {
        // The triple tap belongs to the widget panel only, not the side panel.
        if (sidePanelOpen) return
        if (!AppPrefs.quickPanelSettingsEnabled(this)) return
        val landscape = usesLandscapeLayout()
        removePopup()
        startActivity(Intent(this, WidgetPanelSettingsActivity::class.java).apply {
            putExtra(WidgetPanelSettingsActivity.EXTRA_LANDSCAPE_LAYOUT, landscape)
            putExtra(WidgetPanelSettingsActivity.EXTRA_SIDE_PANEL, sidePanelOpen)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    private fun repositionFloatBall(preserveIdlePresentation: Boolean = false) {
        val view = floatBall ?: return
        val params = floatBallParams ?: return
        val previousPresentation = idlePresentation
        cancelIdleTimer()
        cancelIdleAnimation()
        val size = dp(AppPrefs.floatBallSize(this))
        val position = AppPrefs.position(this) ?: Pair(1f, 0.5f)
        params.width = size
        params.height = size
        setPeekWindowLimits(params, allowOutside = false)
        view.alpha = AppPrefs.floatBallOpacity(this) / 100f
        view.updateAppearance(this)
        params.x = (position.first * maxX(size)).toInt()
        params.y = safeTop() + (position.second * maxY(size)).toInt()
        clampPosition(params, size)
        if (AppPrefs.floatBallEdgeHideEnabled(this)) {
            applyEdgeHide(params, size)
        }
        rememberSnappedSide(params.x, size)
        val presentation = if (preserveIdlePresentation) {
            previousPresentation
        } else {
            if (previousPresentation == IdlePresentation.EDGE_BAR) removeIdleBarView()
            idlePresentation = IdlePresentation.NORMAL
            idleRestingX = null
            idleRestingY = null
            IdlePresentation.NORMAL
        }
        when (presentation) {
            IdlePresentation.EDGE_BAR -> {
                view.alpha = 0f
                floatBallAttached = false
                showOrUpdateIdleBar(animateIn = false)
            }
            IdlePresentation.PEEK -> {
                idleRestingX = params.x
                idleRestingY = params.y
                view.alpha = AppPrefs.floatBallOpacity(this) / 100f
                attachOrUpdateFloatBall(view, params)
                moveBallToPeek(animate = false)
            }
            IdlePresentation.FADE -> {
                view.alpha = AppPrefs.floatBallOpacity(this) / 100f *
                    AppPrefs.idleOpacity(this) / 100f
                attachOrUpdateFloatBall(view, params)
                idlePresentation = IdlePresentation.FADE
            }
            IdlePresentation.NORMAL -> {
                view.alpha = AppPrefs.floatBallOpacity(this) / 100f
                idlePresentation = IdlePresentation.NORMAL
                attachOrUpdateFloatBall(view, params)
                scheduleIdleMode()
            }
        }
        updatePanelEditToolbarPosition()
    }

    private fun showPopup() {
        if (popup != null) {
            removePopup()
            return
        }
        // An edge drag builds the window off screen and slides it in instead of
        // fading it in place.
        val slideFromEdge = sidePanelOpen && sideDragOpening
        popupEditMode = false
        popupEditCellPosition = -1
        popupSelectedItemId = null
        popupMoveAll = false
        startWidgetUpdates()
        val landscape = usesLandscapeLayout()
        val pages = AppPrefs.panelPages(this, landscape, sidePanelOpen)
        val page = pages.firstOrNull {
            it.id == AppPrefs.currentPanelId(this, landscape, sidePanelOpen)
        } ?: pages.first()
        val popupBackground = popupPanelBackground(page)
        // "Bảng thanh bên" hugs the chosen edge and uses only half the screen.
        val dockGravity = when {
            !sidePanelOpen -> Gravity.CENTER
            AppPrefs.sidePanelEdge(this) == EDGE_SIDE_LEFT -> Gravity.CENTER_VERTICAL or Gravity.START
            else -> Gravity.CENTER_VERTICAL or Gravity.END
        }
        // Positive x moves inward for both START and END gravity.
        val dockOffset = if (sidePanelOpen) sideDockGap() else 0
        val root = FrameLayout(this).apply {
            elevation = dp(18).toFloat()
        }
        val columns = page.columns.coerceIn(2, 20)
        val rows = maxOf(
            page.rows.coerceIn(1, 30),
            page.items.maxOfOrNull {
                (it.position.coerceAtLeast(0) / columns) +
                    ceil(it.offsetY.coerceIn(0f, 0.95f) + it.spanY).toInt() +
                    AppPrefs.labelRows(this, it.type)
            } ?: 1
        ).coerceIn(1, 30)
        val viewportWidthDp = PanelViewportMetrics.widthDp(page.areaColumns, page.cellWidthDp)
        val viewportHeightDp = PanelViewportMetrics.heightDp(page.areaRows, page.rowHeightDp)
        val surfaceWidth = dp(maxOf(
            viewportWidthDp,
            PanelViewportMetrics.widthDp(columns, page.cellWidthDp)
        ))
        val grid = GridLayout(this).apply {
            columnCount = columns
            rowCount = rows
            setPadding(dp(2), dp(2), dp(2), dp(2))
            clipChildren = false
            clipToPadding = false
        }
        popupList = grid
        val surface = FrameLayout(this).apply {
            addView(grid, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ))
        }
        // Content is pinned to the top so row 0 hugs the panel edge; extra space
        // stays below the grid instead of pushing it down, exactly like the preview.
        val vertical = ScrollView(this).apply {
            isFillViewport = false
            isVerticalScrollBarEnabled = false
            addView(surface, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ))
        }
        val horizontal = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = false
            addView(vertical, FrameLayout.LayoutParams(surfaceWidth, dp(viewportHeightDp)))
        }
        root.addView(horizontal, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ).apply {
            val inset = dp(page.areaPaddingDp.coerceIn(0, 100))
            setMargins(inset, inset, inset, inset)
        })
        grid.setOnTouchListener(panelSwipeListener)
        root.setOnTouchListener(panelSwipeListener)
        popupViewport = vertical
        popupScroller = horizontal
        val naturalWidth = dp(PanelViewportMetrics.panelWidthDp(page))
        val panelWidth = if (sidePanelOpen) {
            minOf(naturalWidth, resources.displayMetrics.widthPixels / 2)
        } else {
            naturalWidth
        }
        sidePanelWidthPx = if (sidePanelOpen) panelWidth else 0
        showOverlayPanel(
            root,
            panelWidth,
            dp(PanelViewportMetrics.panelHeightDp(page)),
            windowBackground = popupBackground,
            surface = OverlaySurface.WIDGETS,
            cornerDp = page.cornerDp,
            windowGravity = dockGravity,
            windowX = dockOffset,
            slideFromEdge = slideFromEdge
        )
        // Widget views are inflated only after the panel window is up, during the
        // open fade, so RemoteViews loading does not stall the first frame.
        root.postDelayed({
            populateWidgetList(root)
            horizontal.scrollTo(
                ((vertical.width - horizontal.width) / 2).coerceAtLeast(0),
                0
            )
        }, 32L)
    }

    // --------------------------------------------------------- side panel slide

    /** Window width the slide uses; the panel takes at most half the screen. */
    private fun edgeSlideWidth(): Int {
        if (sidePanelWidthPx > 0) return sidePanelWidthPx
        val width = popupDialog?.window?.attributes?.width ?: 0
        return if (width > 0) width else (resources.displayMetrics.widthPixels / 2).coerceAtLeast(1)
    }

    /**
     * Gap between the open side panel and its screen edge, in pixels. A thick
     * handle widens the gap, so the panel never covers the strip.
     */
    private fun sideDockGap(): Int = dp(EdgeSidebarPrefs.panelGapDp(this))

    /** Raises the edge handle above the opened side panel. */
    private fun raiseSideStripAbovePanel() {
        if (!sidePanelOpen) return
        EdgeSidebarHost.bringToFront(this)
    }

    /**
     * The open side panel takes the whole half it docks to, so the ball steps
     * aside. Called when a drag finishes opening the panel, because the panel
     * was built during the touch down and kept the ball until now.
     */
    private fun hideFloatBallForSidePanel() {
        if (!sidePanelOpen || popupEditMode) return
        temporaryFloatBall = false
        if (floatBall != null || idleBarView != null) removeFloatBall()
    }

    /**
     * Places the side panel for a slide position: 0 hides it past the edge and
     * 1 docks it.
     *
     * The whole window travels, so the window blur travels with it: the
     * panel-scope background blur and the screen-scope blur behind both use the
     * window bounds, so they sit under the panel at every position and are cut
     * at the screen edge. Translating only the content left the blur behind at
     * the dock as a haze while the panel slid away.
     *
     * A pull past either end is rubber-banded to a sixth of its distance, so
     * the panel never tears away from the edge.
     */
    private fun applySideSlide(progress: Float) {
        sideSlideProgress = progress.coerceIn(-0.1f, 1.1f)
        // The glass is a child view; it moves with the window, never on its own.
        popupSlideView?.translationX = 0f
        if (!sidePanelOpen) return
        val dialog = popupDialog ?: return
        if (!dialog.isShowing) return
        val window = dialog.window ?: return
        val travel = when {
            progress < 0f -> progress * 0.15f
            progress > 1f -> 1f + (progress - 1f) * 0.15f
            else -> progress
        }
        val hiddenPx = ((1f - travel) * edgeSlideWidth()).toInt()
        // x grows inward for both START and END gravity, so the same value
        // pushes the panel out past the edge on either side.
        val attributes = window.attributes
        attributes.x = sideDockGap() - hiddenPx
        window.attributes = attributes
    }

    /** Slide position the spring reads and writes, in 0..1 panel widths. */
    private val slideProgressProperty = object : FloatPropertyCompat<FloatBallService>(
        "sidePanelSlide"
    ) {
        override fun getValue(target: FloatBallService): Float = target.sideSlideProgress

        override fun setValue(target: FloatBallService, value: Float) {
            target.applySideSlide(value)
        }
    }

    /**
     * Eases the panel to [target] with spring physics, so a release carries the
     * finger speed and settles softly. [velocity] is in panel widths per second.
     */
    private fun animateSideSlide(
        target: Float,
        velocity: Float = 0f,
        onEnd: () -> Unit
    ) {
        sideSlideSpring?.cancel()
        sideSlideSpring = null
        val goal = target.coerceIn(0f, 1f)
        val animatorsOn = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            android.animation.ValueAnimator.areAnimatorsEnabled()
        if (popupSlideView == null || !animatorsOn) {
            applySideSlide(goal)
            onEnd()
            return
        }
        val spring = SpringAnimation(this, slideProgressProperty)
        spring.spring = SpringForce(goal).apply {
            // Snappy and nearly bounce free: damping 0.86 with a high stiffness
            // snaps to the dock and carries the release speed. Closing is a
            // little firmer than opening.
            stiffness = if (goal >= sideSlideProgress) {
                SIDE_SPRING_STIFFNESS_OPEN
            } else {
                SIDE_SPRING_STIFFNESS_CLOSE
            }
            dampingRatio = SIDE_SPRING_DAMPING
        }
        spring.setStartValue(sideSlideProgress)
        spring.setStartVelocity(velocity.coerceIn(-MAX_SLIDE_SPEED, MAX_SLIDE_SPEED))
        spring.addEndListener { _, canceled, _, _ ->
            if (sideSlideSpring === spring) sideSlideSpring = null
            if (!canceled) {
                // Pin the end value: a spring stops inside its threshold, so the
                // dock or the closed end would otherwise stay a pixel short.
                applySideSlide(goal)
                onEnd()
            }
        }
        sideSlideSpring = spring
        spring.start()
    }

    /** Runs once the panel has settled open: ball away, strip up. */
    private fun finishSidePanelOpen() {
        raiseSideStripAbovePanel()
        hideFloatBallForSidePanel()
    }

    /** Opens the side panel off screen so an edge drag can slide it in. */
    private fun beginEdgePanelDragInternal(): Boolean {
        // A second drag while the panel is open changes to the next side panel
        // tab. With a single panel nothing happens.
        if (sidePanelOpen && popupDialog?.isShowing == true) {
            if (edgePanelPrepared) {
                // The panel was built on touch down and is waiting off screen.
                edgePanelPrepared = false
                dockSidePanelAtOnce()
                return true
            }
            switchToNextSidePanel()
            return false
        }
        if (!prepareEdgePanelInternal()) return false
        edgePanelPrepared = false
        dockSidePanelAtOnce()
        return true
    }

    /**
     * Shows the side panel at once where it belongs: docked, 10dp off the edge,
     * natively blurred. Sliding a fixed window in would leave the blur behind
     * and let it spill outside the panel, so the panel is simply there when the
     * drag starts and the finger only pulls it shut again.
     */
    private fun dockSidePanelAtOnce() {
        sidePanelDockedFromEdge = true
        applySideSlide(1f)
    }

    /**
     * Builds the side panel off screen as the finger lands on the handle, so
     * the first finger move already drags a ready panel instead of waiting for
     * the window to be built. The panel stays at the edge and invisible.
     */
    private fun prepareEdgePanelInternal(): Boolean {
        if (edgePanelPrepared) return true
        if (sidePanelOpen && popupDialog?.isShowing == true) return false
        if (popup != null || popupDialog?.isShowing == true) return false
        if (!AppPrefs.hasOverlayPermission(this)) return false
        // The panel leaves the same edge the handle sits on.
        AppPrefs.setSidePanelEdge(
            this,
            if (EdgeSidebarPrefs.edge(this) == EdgeSidebarPrefs.EDGE_LEFT) EDGE_SIDE_LEFT else 1
        )
        EdgeSidebarPrefs.panelId(this).takeIf { it.isNotBlank() }?.let { chosen ->
            AppPrefs.setCurrentPanel(this, usesLandscapeLayout(), chosen, true)
        }
        sideDragOpening = true
        sidePanelPreparing = true
        sidePanelOpen = true
        // The panel is built hidden.
        sideSlideProgress = 0f
        showPopup()
        sidePanelPreparing = false
        sideDragOpening = false
        if (popupDialog == null) {
            sidePanelOpen = false
            return false
        }
        applySideSlide(0f)
        edgePanelPrepared = true
        return true
    }

    private fun dragEdgePanelInternal(inwardPx: Float) {
        if (popupDialog == null) return
        // The panel is already at its final place: the finger moves the handle,
        // not the panel, so the blur always sits under the panel itself.
        if (sidePanelDockedFromEdge) return
        applySideSlide(inwardPx / edgeSlideWidth())
    }

    private fun endEdgePanelDragInternal(inwardPx: Float, velocityPx: Float = 0f) {
        edgePanelPrepared = false
        if (popupDialog == null) return
        if (sidePanelDockedFromEdge) {
            // The panel is already open; a release just keeps it.
            sidePanelDockedFromEdge = false
            applySideSlide(1f)
            finishSidePanelOpen()
            return
        }
        val width = edgeSlideWidth().coerceAtLeast(1)
        val progress = (inwardPx / width).coerceIn(0f, 1f)
        // A flick wins over the distance, so a quick short swipe still opens
        // and a quick push back still closes, like a normal spring sheet.
        val speed = (velocityPx / width).coerceIn(-16f, 16f)
        val open = if (abs(speed) > 1.8f) speed > 0f else progress >= 0.28f
        if (open) {
            animateSideSlide(1f, speed) { finishSidePanelOpen() }
        } else {
            animateSideSlide(0f, speed) { removePopup() }
        }
    }

    private fun cancelEdgePanelDragInternal() {
        edgePanelPrepared = false
        if (popupDialog == null) return
        if (sidePanelDockedFromEdge) {
            sidePanelDockedFromEdge = false
            removePopup()
            return
        }
        animateSideSlide(0f) { removePopup() }
    }

    /**
     * Next side panel tab with the panel still docked to its edge. A single
     * panel leaves everything as it is.
     */
    private fun switchToNextSidePanel() {
        if (!sidePanelOpen || popupDialog?.isShowing != true) return
        val landscape = usesLandscapeLayout()
        val pages = AppPrefs.panelPages(this, landscape, true)
        if (pages.size < 2) return
        val currentIndex = pages.indexOfFirst {
            it.id == AppPrefs.currentPanelId(this, landscape, true)
        }
        val nextPage = pages[(currentIndex.coerceAtLeast(0) + 1) % pages.size]
        AppPrefs.setCurrentPanel(this, landscape, nextPage.id, true)
        if (popupEditMode) exitPanelEditMode()
        // The window size and corner follow the page, so the panel is rebuilt.
        removePopup(stopIfEmpty = false)
        sidePanelOpen = true
        sideDragOpening = false
        sideSlideProgress = 1f
        showPopup()
        raiseSideStripAbovePanel()
    }

    /** Long press on the outer edge of the side handle toggles the panel tools. */
    private fun toggleSidePanelEditModeInternal(): Boolean {
        if (!sidePanelOpen || popupDialog?.isShowing != true) return false
        if (popupEditMode) exitPanelEditMode() else enterSidePanelEditMode()
        return true
    }

    private fun enterSidePanelEditMode() {
        if (!sidePanelOpen || popupDialog?.isShowing != true) return
        if (!popupEditMode) enterPanelEditMode() else syncPanelEditToolbar()
        // The side panel hides the ball, so edit mode brings one back to hold
        // the tools. It is parked on the half opposite the panel first.
        if (floatBall == null) {
            temporaryFloatBall = true
            showFloatBall(ignoreHidden = true)
        }
        bringFloatBallToFront()
        if (floatBall == null) {
            temporaryFloatBall = true
            showFloatBall(ignoreHidden = true)
        }
        placeBallForSidePanelTools()
        syncPanelEditToolbar()
        updatePanelEditToolbarPosition()
    }

    /** X of the ball parked in the free half, opposite the side panel. */
    private fun borrowedBallX(size: Int): Int =
        if (AppPrefs.sidePanelEdge(this) == EDGE_SIDE_LEFT) {
            maxX(size) - dp(14)
        } else {
            dp(14)
        }

    /** Y of the ball parked in the free half, centred on the screen. */
    private fun borrowedBallY(size: Int): Int =
        ((resources.displayMetrics.heightPixels - size) / 2).coerceAtLeast(safeTop())

    /** Parks the ball near the edge opposite the side panel. */
    private fun placeBallForSidePanelTools() {
        val params = floatBallParams ?: return
        val size = params.width.takeIf { it > 0 } ?: dp(AppPrefs.floatBallSize(this))
        params.x = borrowedBallX(size)
        params.y = borrowedBallY(size)
        updateAttachedBallPosition()
        updatePanelEditToolbarPosition()
    }

    /**
     * Container that watches panel touches before any child: a drag toward the
     * docked edge slides the side panel out, in step with the finger.
     */
    private inner class EdgeSlideContainer(context: Context) : FrameLayout(context) {
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            if (watchesSideSlide() && handleSideSlideTouch(event)) return true
            return super.dispatchTouchEvent(event)
        }
    }

    private fun watchesSideSlide(): Boolean =
        sidePanelOpen && popupDialog != null && !popupEditMode

    private fun handleSideSlideTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                sideTouchDownX = event.rawX
                sideTouchDownY = event.rawY
                sideTouchSliding = false
                sideDragVelocity?.recycle()
                sideDragVelocity = android.view.VelocityTracker.obtain().also {
                    it.addMovement(event)
                }
                return false
            }

            MotionEvent.ACTION_MOVE -> {
                sideDragVelocity?.addMovement(event)
                val dx = event.rawX - sideTouchDownX
                val dy = event.rawY - sideTouchDownY
                // Positive when the finger moves toward the docked edge.
                val toward = if (AppPrefs.sidePanelEdge(this) == EDGE_SIDE_LEFT) -dx else dx
                if (!sideTouchSliding) {
                    if (toward <= dp(12) || abs(toward) <= abs(dy)) return false
                    sideTouchSliding = true
                    // The finger takes over: drop any spring still running.
                    sideSlideSpring?.cancel()
                    sideSlideSpring = null
                }
                // Direct translation under the finger, no animation here.
                applySideSlide(1f - toward / edgeSlideWidth())
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val edgeSpeed = sideSlideVelocity()
                if (!sideTouchSliding) return false
                sideTouchSliding = false
                // Moving toward the edge closes, so the progress speed flips.
                val progressSpeed = -edgeSpeed / edgeSlideWidth().coerceAtLeast(1)
                if (event.actionMasked == MotionEvent.ACTION_CANCEL ||
                    sideSlideProgress < 0.6f
                ) {
                    animateSideSlide(0f, progressSpeed) { removePopup() }
                } else {
                    animateSideSlide(1f, progressSpeed) { finishSidePanelOpen() }
                }
                return true
            }
        }
        return false
    }

    /** Finger speed toward the docked edge, in pixels per second. */
    private fun sideSlideVelocity(): Float {
        val tracker = sideDragVelocity ?: return 0f
        tracker.computeCurrentVelocity(1000)
        val speed = if (AppPrefs.sidePanelEdge(this) == EDGE_SIDE_LEFT) {
            -tracker.xVelocity
        } else {
            tracker.xVelocity
        }
        tracker.recycle()
        sideDragVelocity = null
        return speed
    }

    private fun populateWidgetList(root: View? = popup) {
        if (root !is FrameLayout || popupList == null) return
        val grid = popupList ?: return
        dismissHoldToolbar()
        popupAddButton?.let { button ->
            (button.parent as? ViewGroup)?.removeView(button)
            popupAddButton = null
        }
        grid.removeAllViews()
        popupBlankCells.clear()
        popupItemHolders.clear()
        popupItemData.clear()
        val pages = AppPrefs.panelPages(this, usesLandscapeLayout(), sidePanelOpen)
        val page = pages.firstOrNull {
            it.id == AppPrefs.currentPanelId(this, usesLandscapeLayout(), sidePanelOpen)
        } ?: pages.first()
        popupPageId = page.id
        popupExpansionSlot = -1
        popupItemScope = if (sidePanelOpen) PANEL_SCOPE_SIDE else PANEL_SCOPE_WIDGET
        grid.background = if (popupEditMode) {
            PanelEditDialogs.guideBackground(
                this,
                page.columns,
                page.cellWidthDp,
                page.rowHeightDp
            )
        } else {
            null
        }
        val columns = page.columns.coerceIn(2, 20)
        val maxRowExclusive = page.items.maxOfOrNull { item ->
            (item.position.coerceAtLeast(0) / columns) +
                ceil(item.offsetY.coerceIn(0f, 0.95f) + item.spanY).toInt() +
                AppPrefs.labelRows(this, item.type)
        } ?: 1
        val rows = maxOf(page.rows.coerceIn(1, 30), maxRowExclusive).coerceIn(1, 30)
        grid.rowCount = rows
        val occupied = mutableSetOf<Int>()
        val showLabels = AppPrefs.showPanelLabels(this)
        page.items.forEach { item ->
            val position = item.position.coerceAtLeast(0)
            val row = position / columns
            val column = position % columns
            if (row >= rows) return@forEach
            val offsetX = item.offsetX.coerceIn(0f, 0.95f)
            val offsetY = item.offsetY.coerceIn(0f, 0.95f)
            val labelRows = AppPrefs.labelRows(this, item.type)
            // Fractional spans and offsets draw at their exact size but reserve
            // whole cells (ceil), so neighbours keep clear of the half cell and
            // of the name row below the icon. Free mode skips collisions.
            val spanX = item.spanX.coerceIn(
                1f,
                (columns - column - offsetX).coerceAtLeast(1f)
            )
            val spanY = item.spanY.coerceIn(
                1f,
                (rows - row - offsetY - labelRows).coerceAtLeast(1f)
            )
            val occupiedX = ceil(offsetX + spanX).toInt().coerceAtLeast(1)
                .coerceAtMost(columns - column)
            val occupiedY = (ceil(offsetY + spanY).toInt().coerceAtLeast(1) + labelRows)
                .coerceAtMost(rows - row)
            for (dy in 0 until occupiedY) for (dx in 0 until occupiedX) {
                occupied.add((row + dy) * columns + column + dx)
            }
            val child = createPopupItem(item, page.cellWidthDp, page.rowHeightDp, spanX, spanY)
            // The holder takes the whole reserved (ceil) slot so GridLayout keeps
            // exact whole-cell rows/columns; the item itself is drawn at the
            // fractional size at the top-start, leaving the half cell empty.
            val holder = FrameLayout(this).apply {
                clipChildren = false
                clipToPadding = false
                addView(child, FrameLayout.LayoutParams(
                    PanelViewportMetrics.spanPx(this@FloatBallService, page.cellWidthDp, spanX),
                    PanelViewportMetrics.spanPx(this@FloatBallService, page.rowHeightDp, spanY),
                    Gravity.TOP or Gravity.START
                ).apply {
                    leftMargin = PanelViewportMetrics.shiftPx(
                        this@FloatBallService, page.cellWidthDp, offsetX
                    )
                    topMargin = PanelViewportMetrics.shiftPx(
                        this@FloatBallService, page.rowHeightDp, offsetY
                    )
                })
                if (labelRows > 0 && showLabels) {
                    val labelView = PanelEditDialogs.panelLabelView(
                        this@FloatBallService,
                        AppPrefs.panelItemDisplayLabel(
                            this@FloatBallService,
                            popupItemScope,
                            item.type,
                            item.value,
                            item.label,
                            item.labelOverride
                        )
                    )
                    if (!popupEditMode) {
                        labelView.setOnClickListener {
                            launchPanelItem(item)
                            scheduleCloseAfterTap()
                        }
                    }
                    addView(
                        labelView,
                        FrameLayout.LayoutParams(
                            PanelViewportMetrics.spanPx(
                                this@FloatBallService, page.cellWidthDp, spanX
                            ),
                            PanelViewportMetrics.sizePx(
                                this@FloatBallService, page.rowHeightDp / 2
                            ),
                            Gravity.TOP or Gravity.START
                        ).apply {
                            leftMargin = PanelViewportMetrics.shiftPx(
                                this@FloatBallService, page.cellWidthDp, offsetX
                            )
                            topMargin = PanelViewportMetrics.shiftPx(
                                this@FloatBallService, page.rowHeightDp, offsetY
                            ) + PanelViewportMetrics.spanPx(
                                this@FloatBallService, page.rowHeightDp, spanY
                            )
                        }
                    )
                }
            }
            val params = GridLayout.LayoutParams(
                GridLayout.spec(row, occupiedY),
                GridLayout.spec(column, occupiedX)
            ).apply {
                // Exact slot span: n cells plus the (n - 1) inner gaps. Using
                // dp(cell * span) made spanned widgets narrower than the slots
                // they covered, which is what made them drift from the grid.
                width = PanelViewportMetrics.spanPx(this@FloatBallService, page.cellWidthDp, occupiedX)
                height = PanelViewportMetrics.spanPx(this@FloatBallService, page.rowHeightDp, occupiedY)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            grid.addView(holder, params)
            // Re-apply once the item has a holder, so the picked item can be
            // lifted above its neighbours.
            if (popupEditMode) {
                popupItemHolders[item.id]?.let { applyPopupItemControls(it, item) }
            }
        }
        // The picked cell stops being blank once something was added there.
        if (popupEditCellPosition >= 0 && popupEditCellPosition in occupied) {
            popupEditCellPosition = -1
        }
        if (popupSelectedItemId != null && page.items.none { it.id == popupSelectedItemId }) {
            popupSelectedItemId = null
        }
        val slotCount = maxOf(rows, page.rows.coerceIn(1, 30)) * columns
        for (position in 0 until slotCount) {
            if (position in occupied) continue
            val row = position / columns
            val column = position % columns
            val blank = FrameLayout(this).apply {
                isLongClickable = true
                if (popupEditMode) {
                    isClickable = true
                    setOnClickListener { selectPopupEditCell(position) }
                }
                setOnTouchListener { _, event ->
                    panelSwipeListener.onTouch(this, event)
                    false
                }
                setOnLongClickListener {
                    if (popupEditMode) {
                        // Long press on the black cell leaves edit mode.
                        if (position == popupEditCellPosition) {
                            exitPanelEditMode()
                        } else {
                            selectPopupEditCell(position)
                        }
                    } else {
                        showInlineEditButton(this, position)
                    }
                    true
                }
            }
            popupBlankCells[position] = blank
            grid.addView(blank, GridLayout.LayoutParams(
                GridLayout.spec(row),
                GridLayout.spec(column)
            ).apply {
                width = PanelViewportMetrics.sizePx(this@FloatBallService, page.cellWidthDp)
                height = PanelViewportMetrics.sizePx(this@FloatBallService, page.rowHeightDp)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            })
        }
        applyEditCellHighlight()
    }

    private fun createPopupItem(
        item: PanelItem,
        cellWidthDp: Int,
        rowHeightDp: Int,
        spanX: Float = item.spanX,
        spanY: Float = item.spanY
    ): View {
        val wrapper = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }
        val content = if (item.type == PanelItemType.WIDGET) {
            val id = item.value.toIntOrNull() ?: return View(this)
            val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)
            if (info == null) {
                AppPrefs.removeWidget(this, id)
                widgetHost.deleteAppWidgetId(id)
                return View(this)
            }
            try {
                widgetHost.createView(this, id, info).apply {
                    // Report the exact pixel slot converted to dp (see spanDp):
                    // the old dp arithmetic rounded up at large spans, so a
                    // widget filling 100% of the cells was laid out wider than
                    // its view and got cropped.
                    val widthDp = PanelViewportMetrics.spanDp(this@FloatBallService, cellWidthDp, spanX)
                    val heightDp = PanelViewportMetrics.spanDp(this@FloatBallService, rowHeightDp, spanY)
                    updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
                    setOnTouchListener { _, event ->
                        if (popupEditMode) return@setOnTouchListener true
                        panelSwipeListener.onTouch(this, event)
                        false
                    }
                    // The widget keeps its own taps; the hold watch only
                    // listens for a long press on any view inside it.
                    if (!popupEditMode && AppPrefs.holdToolbox(this@FloatBallService)) {
                        attachHoldWatch(this, wrapper, item)
                    }
                }
            } catch (error: RuntimeException) {
                Log.e(TAG, "Unable to create widget view for $id", error)
                View(this)
            }
        } else {
            createPanelShortcut(
                item,
                tileWidthDp = PanelViewportMetrics.spanDp(this, cellWidthDp, spanX),
                tileHeightDp = PanelViewportMetrics.spanDp(this, rowHeightDp, spanY)
            )
        }
        wrapper.addView(content, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        if (popupEditMode) {
            blockWidgetTouches(content)
            // A transparent layer over the item turns a tap into a selection,
            // so the item's controls stay hidden until it is picked.
            wrapper.addView(FrameLayout(this).apply {
                isClickable = true
                setOnClickListener { onPopupItemTapped(item) }
                // Long press on the picked item leaves edit mode.
                setOnLongClickListener {
                    if (item.id == popupSelectedItemId) {
                        exitPanelEditMode()
                    } else {
                        onPopupItemTapped(item)
                    }
                    true
                }
            }, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
            popupItemHolders[item.id] = wrapper
            popupItemData[item.id] = item
            applyPopupItemControls(wrapper, item)
        }
        return wrapper
    }

    private fun blockWidgetTouches(view: View) {
        view.setOnTouchListener { _, _ -> true }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                blockWidgetTouches(view.getChildAt(index))
            }
        }
    }



    /** Vertical bars ordered by Cài đặt → Bảng mở rộng, with optional shortcuts below. */
    private fun showExpansionPanel() {
        if (popup != null) removePopup(stopIfEmpty = false)
        // The expansion panel does not need a temporary ball when the ball is off.
        releaseTemporaryBallForOverlay()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(12))
        }
        val audio = getSystemService(android.media.AudioManager::class.java)
        val sliderKeys = AppPrefs.expansionSliders(this)
        val ringerChoices = AppPrefs.expansionRingerModes(this).filter { it.enabled }
        val showRinger = audio != null && ringerChoices.isNotEmpty()
        val quickToggles = AppPrefs.expansionQuickToggles(this)
        val showModeRow = showRinger || quickToggles.any { it != null }
        val widthDp = (28 + 50 * sliderKeys.size).coerceIn(200, 390)
        // Icon row + 172dp bars + panel padding, plus the mode row when shown.
        val baseHeightDp = 229 + if (showModeRow) 48 else 0

        // Bar order and visibility come from Cài đặt → Bảng mở rộng; media is last
        // by default so it sits at the far right edge of the panel.
        val volumeRows = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(2))
        }
        val brightnessValue = try {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128).coerceIn(1, 255)
        } catch (_: Exception) { 128 }
        sliderKeys.forEach { key ->
            if (key == "brightness") {
                addVerticalLevelSlider(
                    volumeRows, PopupIcon.BRIGHTNESS, "Sáng", 255, brightnessValue,
                    onChanged = { updateBrightness(it) }
                )
                return@forEach
            }
            if (audio == null) return@forEach
            val stream = when (key) {
                "media" -> android.media.AudioManager.STREAM_MUSIC
                "ring" -> android.media.AudioManager.STREAM_RING
                "notification" -> android.media.AudioManager.STREAM_NOTIFICATION
                else -> android.media.AudioManager.STREAM_ALARM
            }
            val icon = when (key) {
                "media" -> PopupIcon.MEDIA
                "ring" -> PopupIcon.RING
                "notification" -> PopupIcon.NOTIFICATION
                else -> PopupIcon.ALARM
            }
            val label = when (key) {
                "media" -> "Media"
                "ring" -> "Chuông"
                "notification" -> "Thông báo"
                else -> "Báo thức"
            }
            val maximum = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
            val current = audio.getStreamVolume(stream).coerceIn(0, maximum)
            addVerticalLevelSlider(
                volumeRows,
                icon,
                label,
                maximum,
                current,
                { applyStreamVolume(audio, stream, it) },
                { finishStreamVolume(audio, stream, it) }
            )
        }
        panel.addView(volumeRows)
        // Ringer pill flanked by the two optional quick buttons
        // (Cài đặt → Bảng mở rộng → Lối tắt cạnh nút chuông).
        if (showModeRow) {
            val leftKey = quickToggles.getOrNull(0)
            val rightKey = quickToggles.getOrNull(1)
            val modeRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            if (leftKey != null) {
                modeRow.addView(
                    quickToggleButton(leftKey),
                    LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(8) }
                )
            }
            if (showRinger && audio != null) {
                modeRow.addView(
                    ringerModePill(audio, ringerChoices),
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36)).apply {
                        if (rightKey != null) marginEnd = dp(8)
                    }
                )
            }
            if (rightKey != null) {
                modeRow.addView(quickToggleButton(rightKey), LinearLayout.LayoutParams(dp(36), dp(36)))
            }
            panel.addView(
                modeRow,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36)).apply {
                    topMargin = dp(12)
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            )
        }

        // Shortcuts are managed in Cài đặt → Bảng mở rộng, so the panel shows
        // only filled slots and shrinks to the bars when there are none.
        val shortcutEntries = AppPrefs.expansionShortcuts(this)
            .mapIndexedNotNull { index, shortcut -> shortcut?.let { index to it } }
        val shortcutRows = shortcutEntries.chunked(4)
        // Toggle row (30dp + 3dp) + area padding, then 44dp rows with 3dp gaps.
        val shortcutHeightDp = if (shortcutRows.isEmpty()) 0 else {
            38 + shortcutRows.size * 44 + (shortcutRows.size - 1) * 3
        }
        val maxHeightPx = resources.displayMetrics.heightPixels - dp(80)
        val expandedHeightPx = minOf(dp(baseHeightDp + shortcutHeightDp), maxHeightPx)
        val collapsedHeightPx = minOf(dp(baseHeightDp + 38), maxHeightPx)
        if (shortcutRows.isNotEmpty()) {
            val shortcutArea = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(5), 0, 0)
            }
            shortcutRows.forEachIndexed { rowIndex, rowShortcuts ->
                val shortcutRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    if (rowIndex > 0) setPadding(0, dp(3), 0, 0)
                }
                rowShortcuts.forEach { (slotIndex, shortcut) ->
                    val cell = FrameLayout(this).apply {
                        background = sliderTileBackground()
                        val panelItem = PanelItem(
                            shortcut.type,
                            shortcut.value,
                            shortcut.label,
                            iconOverride = shortcut.iconOverride,
                            labelOverride = shortcut.labelOverride
                        )
                        popupItemScope = PANEL_SCOPE_EXPANSION
                        popupPageId = null
                        popupExpansionSlot = slotIndex
                        val shortcutView = createPanelShortcut(
                            panelItem,
                            tileWidthDp = 44,
                            tileHeightDp = 44
                        )
                        addView(shortcutView, FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
                        ))
                        contentDescription = AppPrefs.panelItemDisplayLabel(
                            this@FloatBallService,
                            PANEL_SCOPE_EXPANSION,
                            shortcut.type,
                            shortcut.value,
                            shortcut.label,
                            shortcut.labelOverride
                        )
                        // Expansion taps follow the auto-close preference; the
                        // block below replaces the panel-shortcut default tap.
                        shortcutView.setOnClickListener {
                            launchExpansionShortcut(panelItem)
                        }
                        // Long press mirrors the expansion/radial freeform policy.
                        shortcutView.setOnLongClickListener {
                            launchLongPressPanelItem(
                                panelItem,
                                pauseAccessibility = false
                            ) {
                                // Always close: the float window lives behind
                                // the panel, not inside it.
                                handler.postDelayed({ removePopup() }, 180)
                            }
                            true
                        }
                    }
                    shortcutRow.addView(cell, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                        setMargins(dp(3), 0, dp(3), 0)
                    })
                }
                shortcutArea.addView(shortcutRow)
            }

            var shortcutsExpanded = true
            val shortcutToggle = FrameLayout(this).apply {
                isClickable = true
                isFocusable = true
                contentDescription = "Thu gọn hoặc mở rộng lối tắt"
                addView(PopupIconView(this@FloatBallService, PopupIcon.CHEVRON_UP).apply {
                    setIconColor(Color.WHITE)
                }, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
                setOnClickListener {
                    shortcutsExpanded = !shortcutsExpanded
                    shortcutArea.visibility = if (shortcutsExpanded) View.VISIBLE else View.GONE
                    (getChildAt(0) as? PopupIconView)?.setIcon(shortcutsExpanded)
                    // The window background is the panel: resize it with the content,
                    // otherwise the collapsed panel leaves a tall empty sheet.
                    popupDialog?.window?.setLayout(
                        dp(widthDp),
                        if (shortcutsExpanded) expandedHeightPx else collapsedHeightPx
                    )
                }
            }
            panel.addView(shortcutToggle, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(30)
            ).apply { topMargin = dp(3) })
            panel.addView(shortcutArea)
        }

        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(panel, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        // Slider columns + mode pill + panel padding, then the optional
        // shortcut block (toggle + 44dp rows).
        showOverlayPanel(
            scroll,
            dp(widthDp),
            expandedHeightPx,
            windowBackground = sharedPanelBackground(),
            surface = OverlaySurface.EXPANSION,
            cornerDp = AppPrefs.sharedPanelCorner(this)
        )
    }

    /** Compact bell / vibrate / silent chips; order and visibility come from Cài đặt → Bảng mở rộng. */
    private fun ringerModePill(
        audio: android.media.AudioManager,
        choices: List<RingerModeChoice>
    ): LinearLayout {
        val cells = mutableListOf<Triple<FrameLayout, LucideGlyphView, Int>>()
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(3), dp(3), dp(3), dp(3))
            background = GradientDrawable().apply {
                setColor(Color.argb(42, 235, 244, 255))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.argb(46, 235, 244, 255))
            }
        }
        fun refresh() {
            val current = runCatching { audio.ringerMode }
                .getOrDefault(android.media.AudioManager.RINGER_MODE_NORMAL)
            cells.forEach { (cell, icon, mode) ->
                val active = mode == current
                cell.background = if (active) GradientDrawable().apply {
                    setColor(GlassUi.SLIDER_COLOR)
                    cornerRadius = dp(15).toFloat()
                } else null
                icon.setIconColor(if (active) Color.rgb(10, 20, 30) else Color.argb(190, 245, 248, 252))
            }
        }
        choices.forEach { choice ->
            val (mode, glyph, label) = when (choice.key) {
                "vibrate" -> Triple(android.media.AudioManager.RINGER_MODE_VIBRATE, "vibrate", "Rung")
                "silent" -> Triple(android.media.AudioManager.RINGER_MODE_SILENT, "bell-off", "Im lặng")
                else -> Triple(android.media.AudioManager.RINGER_MODE_NORMAL, "bell", "Chuông")
            }
            val icon = LucideGlyphView(this, glyph, Color.WHITE)
            val cell = FrameLayout(this).apply {
                contentDescription = label
                isClickable = true
                isFocusable = true
                addView(icon, FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER))
                setOnClickListener {
                    runCatching { audio.ringerMode = mode }
                    refresh()
                }
                // The panel has no settings gear any more: long press opens
                // the ringer-chip editor in Cài đặt → Bảng mở rộng.
                setOnLongClickListener {
                    removePopup(stopIfEmpty = false)
                    runCatching {
                        startActivity(
                            Intent(this@FloatBallService, ExpansionSettingsActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    true
                }
            }
            cells.add(Triple(cell, icon, mode))
            pill.addView(cell, LinearLayout.LayoutParams(dp(40), dp(30)))
        }
        refresh()
        return pill
    }

    /** One circular glass button beside the ringer pill; accent fill marks the ON state. */
    private fun quickToggleButton(key: String): FrameLayout {
        val icon = LucideGlyphView(this, quickToggleGlyph(key), GlassUi.ICON_COLOR)
        val button = FrameLayout(this).apply {
            contentDescription = quickToggleLabel(key)
            isClickable = true
            isFocusable = true
            addView(icon, FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
        }
        fun refresh() {
            val on = quickToggleActive(key)
            button.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (on) GlassUi.SLIDER_COLOR else Color.argb(42, 235, 244, 255))
                setStroke(dp(1), if (on) Color.TRANSPARENT else Color.argb(46, 235, 244, 255))
            }
            icon.setIconName(quickToggleGlyph(key))
            icon.setIconColor(if (on) Color.rgb(10, 20, 30) else GlassUi.ICON_COLOR)
        }
        button.setOnClickListener {
            runQuickToggle(key)
            refresh()
            // Night Light is written through Shizuku on a worker thread, so the
            // secure setting needs a moment before it reads back as ON.
            handler.postDelayed({ refresh() }, 420)
        }
        // Live state while the panel is open: hardware keys (torch, headset
        // play/pause) or another app can flip these without our knowledge.
        val poll = object : Runnable {
            override fun run() {
                refresh()
                handler.postDelayed(this, 700)
            }
        }
        button.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                handler.removeCallbacks(poll)
                handler.post(poll)
            }

            override fun onViewDetachedFromWindow(v: View) {
                handler.removeCallbacks(poll)
            }
        })
        refresh()
        return button
    }

    private fun quickToggleActive(key: String): Boolean = when (key) {
        "auto_brightness" -> isAutoBrightness()
        "media_play_pause" ->
            getSystemService(android.media.AudioManager::class.java)?.isMusicActive == true
        "torch" -> torchOn
        "auto_rotate" -> try {
            Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        } catch (_: Exception) { false }
        "night_light" -> isNightLight()
        "keep_screen_on" -> AppPrefs.keepScreenOn(this)
        else -> false
    }

    private fun quickToggleGlyph(key: String): String = when (key) {
        "auto_brightness" -> if (quickToggleActive(key)) "sun-medium" else "sun"
        "media_play_pause" -> if (quickToggleActive(key)) "pause" else "play"
        "torch" -> "flashlight"
        "auto_rotate" -> "rotate-cw"
        "night_light" -> "moon"
        "keep_screen_on" -> "coffee"
        else -> "zap"
    }

    private fun quickToggleLabel(key: String): String = when (key) {
        "auto_brightness" -> "Sáng tự động"
        "media_play_pause" -> "Phát hoặc tạm dừng nhạc"
        "torch" -> "Đèn pin"
        "auto_rotate" -> "Xoay màn hình"
        "night_light" -> "Ánh sáng đêm"
        "keep_screen_on" -> "Giữ màn hình luôn sáng"
        else -> "Lối tắt nhanh"
    }

    private fun runQuickToggle(key: String) {
        when (key) {
            "auto_brightness" -> setAutoBrightness(!isAutoBrightness())
            "media_play_pause" ->
                WidgetMedia.dispatchKey(this, android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            "torch" -> performFlashlightToggle()
            "auto_rotate" -> {
                if (!Settings.System.canWrite(this)) {
                    promptBrightnessPermission()
                    return
                }
                try {
                    val auto = Settings.System.getInt(
                        contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0
                    ) == 1
                    Settings.System.putInt(
                        contentResolver,
                        Settings.System.ACCELEROMETER_ROTATION,
                        if (auto) 0 else 1
                    )
                } catch (error: Exception) {
                    Log.e(TAG, "Unable to toggle auto-rotate", error)
                }
            }
            "night_light" -> setNightLight(!isNightLight())
            "keep_screen_on" -> ActionDispatcher.toggleKeepScreenOn(this)
        }
    }

    /**
     * Circle to Search: every Panels overlay is removed first so the scan sees
     * a clean screen, then the system omni session is started. The ball comes
     * back once the scan has had time to take its screenshot.
     */
    private fun showScreenSearch() {
        screenSearchActive = true
        removePopup(stopIfEmpty = false)
        removeFloatBall()
        handler.postDelayed({
            CircleSearch.fire(this, AppPrefs.circleSearchDelay(this)) {
                if (AppPrefs.floatBallEnabled(this)) {
                    handler.postDelayed({
                        screenSearchActive = false
                        if (floatBall == null && popup == null) showFloatBall()
                    }, SCREEN_SEARCH_RESTORE_DELAY_MS)
                } else {
                    screenSearchActive = false
                    if (!BackgroundRecordingService.isActive && !EdgeSidebarPrefs.enabled(this)) {
                        stopSelf()
                    }
                }
            }
        }, SCREEN_SEARCH_HIDE_DELAY_MS)
    }

    /** Type of the stand-in button that an empty menu shows to add one action. */
    private val radialQuickAddType = "radial_quick_add"

    /**
     * Slots to draw. An empty menu still opens, with one plus button in the
     * inner middle slot, so a shortcut can be added in one tap.
     */
    private fun radialMenuShownSlots(): List<RadialMenuItem?> {
        val slots = AppPrefs.radialMenuSlots(this)
        if (slots.any { it != null }) return slots
        return MutableList<RadialMenuItem?>(AppPrefs.RADIAL_MENU_SLOT_COUNT) { null }.apply {
            this[AppPrefs.RADIAL_MENU_OUTER_SLOTS + 1] = RadialMenuItem(
                radialQuickAddType,
                "",
                getString(R.string.radial_menu_empty_add)
            )
        }
    }

    /** The plus button opens the shared action picker; the first action fills the slot. */
    private fun openRadialQuickAdd() {
        removeRadialMenu(restoreFloatBall = false)
        startActivity(
            Intent(this, WidgetPickerActivity::class.java).apply {
                putExtra(WidgetPickerActivity.EXTRA_ITEM_TYPE, PanelItemType.ACTION)
                putExtra(
                    WidgetPickerActivity.EXTRA_ACTION_PICKER_TARGET,
                    GestureSettingsActivity.ACTION_PICKER_RADIAL
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        if (!AppPrefs.floatBallEnabled(this)) keepFloatBallAvailable()
    }

    private fun showRadialMenu() {
        val slots = radialMenuShownSlots()
        cancelIdleTimer()
        removePopup(stopIfEmpty = false)
        if (floatBall == null) showBallForOverlay()

        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val blurScope = AppPrefs.radialMenuBlurScope(this)
        val separateButtonBlur = blurScope == AppPrefs.BLUR_SCOPE_PANEL &&
            requestedPopupBlurRadius(OverlaySurface.RADIAL) > 0
        radialButtonsSeparateBlur = separateButtonBlur
        val ballSize = dp(AppPrefs.floatBallSize(this))
        val location = IntArray(2)
        val ball = floatBall
        val anchorX: Int
        val anchorY: Int
        if (ball != null && ball.isAttachedToWindow && ball.width > 0 && ball.height > 0) {
            ball.getLocationOnScreen(location)
            anchorX = location[0] + ball.width / 2
            anchorY = location[1] + ball.height / 2
        } else {
            val params = floatBallParams
            val rightPinned = lastSnappedSideLeft == false
            anchorX = if (rightPinned) screenWidth - kotlin.math.abs(params?.x ?: 0) - ballSize / 2
                else (params?.x ?: 0) + ballSize / 2
            anchorY = (params?.y ?: screenHeight / 2) + ballSize / 2
        }
        val layout = computeRadialLayout(slots, anchorX, anchorY, blurScope)
        radialLayout = layout
        val placements = layout.placements
        val itemSize = layout.itemSize
        val windowLeft = layout.windowLeft
        val windowTop = layout.windowTop
        val rootWidth = layout.rootWidth
        val rootHeight = layout.rootHeight
        val showPills = AppPrefs.radialMenuShowPills(this)
        val showLabels = AppPrefs.radialMenuShowLabels(this)
        val pillColor = AppPrefs.radialMenuBackgroundColor(this)
        val pillAlpha = AppPrefs.radialMenuBackgroundOpacity(this)
        val radialRoot = FrameLayout(this).apply {
            isClickable = true
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { removeRadialMenu() }
            setOnLongClickListener {
                // Hold the open menu to reach its settings page.
                if (AppPrefs.radialMenuLongPressSettings(this@FloatBallService)) {
                    openRadialMenuSettings()
                } else {
                    removeRadialMenu()
                }
                true
            }
        }
        val pendingRadialButtons = ArrayList<Triple<View, Int, Int>>(layout.placements.size)
        placements.forEachIndexed { index, (item, itemCenterX, itemCenterY) ->
            val action = if (item.type == ActionDispatcher.OPEN_SELECTED_APP ||
                item.type == ActionDispatcher.OPEN_SELECTED_SHORTCUT
            ) {
                ActionDispatcher.encodeSelectedAction(
                    item.type,
                    item.value,
                    item.label,
                    item.pauseAccessibilityBeforeLaunch
                )
            } else {
                item.type
            }
            val button = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                contentDescription = item.label
                background = if (showPills) GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = itemSize / 2f *
                        (AppPrefs.radialMenuCornerPercent(this@FloatBallService) / 100f)
                    setColor(Color.argb(
                        (pillAlpha * 255 / 100).coerceIn(0, 255),
                        Color.red(pillColor),
                        Color.green(pillColor),
                        Color.blue(pillColor)
                    ))
                    GlassUi.applyPanelBorder(this@FloatBallService, this)
                } else {
                    null
                }
                elevation = if (showPills) dp(8).toFloat() else 0f
                val iconSize = (itemSize * 0.36f).toInt().coerceIn(dp(18), dp(32))
                val panelItemType = when (item.type) {
                    ActionDispatcher.OPEN_SELECTED_APP -> PanelItemType.APP
                    ActionDispatcher.OPEN_SELECTED_SHORTCUT -> PanelItemType.SHORTCUT
                    else -> null
                }
                if (item.type == radialQuickAddType) {
                    addView(
                        LucideGlyphView(this@FloatBallService, "plus", Color.WHITE),
                        LinearLayout.LayoutParams(iconSize, iconSize)
                    )
                } else if (panelItemType == null) {
                    addView(ActionGlyphView(this@FloatBallService, item.type, Color.WHITE),
                        LinearLayout.LayoutParams(iconSize, iconSize))
                } else {
                    val panelItem = PanelItem(panelItemType, item.value, item.label)
                    addView(ImageView(this@FloatBallService).apply {
                        layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageDrawable(panelItemIconDrawable(panelItem, iconSize))
                    })
                }
                if (showLabels) {
                    addView(TextView(this@FloatBallService).apply {
                        text = item.label
                        textSize = 9f
                        maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        gravity = Gravity.CENTER
                        setTextColor(Color.WHITE)
                        setPadding(dp(3), dp(3), dp(3), 0)
                    }, LinearLayout.LayoutParams(
                        (itemSize - dp(4)).coerceAtLeast(dp(30)),
                        dp(20)
                    ))
                }
                val opensOverlay = item.type == ActionDispatcher.WIDGET_POPUP ||
                    item.type == ActionDispatcher.EXPANSION_PANEL ||
                    item.type == ActionDispatcher.RADIAL_MENU ||
                    item.type == ActionDispatcher.BRIGHTNESS_SLIDER
                setOnClickListener {
                    if (item.type == radialQuickAddType) {
                        openRadialQuickAdd()
                        return@setOnClickListener
                    }
                    if (item.type == ActionDispatcher.WIDGET_POPUP ||
                        item.type == ActionDispatcher.EXPANSION_PANEL ||
                        item.type == ActionDispatcher.BRIGHTNESS_SLIDER
                    ) {
                        launchExpansionShortcut(
                            PanelItem(PanelItemType.ACTION, item.type, item.label)
                        )
                        return@setOnClickListener
                    }
                    if (panelItemType != null) {
                        ActionDispatcher.dispatch(
                            this@FloatBallService,
                            action,
                            usePanelWindowing = true,
                            trigger = launchTriggerPoint()
                        )
                        handler.postDelayed({ removeRadialMenu() }, 180L)
                        return@setOnClickListener
                    }
                    removeRadialMenu(restoreFloatBall = !opensOverlay)
                    val dispatchAction = {
                        when (item.type) {
                            ActionDispatcher.RADIAL_MENU ->
                                ActionDispatcher.dispatch(this@FloatBallService, action)
                            else -> ActionDispatcher.dispatch(
                                this@FloatBallService,
                                action,
                                usePanelWindowing = true,
                                trigger = launchTriggerPoint()
                            )
                        }
                    }
                    if (opensOverlay) handler.postDelayed({ dispatchAction() }, 120L)
                    else dispatchAction()
                }
                if (panelItemType != null) {
                    val panelItem = PanelItem(panelItemType, item.value, item.label)
                    setOnLongClickListener {
                        launchLongPressPanelItem(
                            panelItem,
                            pauseAccessibility = item.pauseAccessibilityBeforeLaunch
                        ) {
                            handler.postDelayed({ removeRadialMenu() }, 180L)
                        }
                        true
                    }
                }
            }
            if (item.type == radialQuickAddType) {
                // A lone plus needs its own glass circle so it reads as a button
                // even when the menu background is off.
                button.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(56, 255, 255, 255))
                    setStroke(dp(1).coerceAtLeast(1), Color.argb(110, 255, 255, 255))
                }
                button.elevation = dp(6).toFloat()
            }
            val buttonLeft = itemCenterX - itemSize / 2
            val buttonTop = itemCenterY - itemSize / 2
            if (separateButtonBlur) {
                // Every button keeps its own small blurred window, the way the
                // menu always looked. It opens with one window per button and
                // the menu stops at ten slots, the display's limit for blurred
                // windows, so no button loses its blur any more.
                pendingRadialButtons.add(Triple(button, buttonLeft, buttonTop))
            } else {
                radialRoot.addView(button, FrameLayout.LayoutParams(itemSize, itemSize).apply {
                    leftMargin = buttonLeft - windowLeft
                    topMargin = buttonTop - windowTop
                })
                animateRadialButton(button, index)
            }
        }
        radialMenuRoot = radialRoot
        val panelOnly = blurScope == AppPrefs.BLUR_SCOPE_PANEL
        showOverlayPanel(
            radialRoot,
            rootWidth,
            rootHeight,
            windowBackground = GradientDrawable().apply { setColor(Color.TRANSPARENT) },
            surface = OverlaySurface.RADIAL,
            cornerDp = AppPrefs.sharedPanelCorner(this),
            windowGravity = if (panelOnly) Gravity.TOP or Gravity.START else Gravity.CENTER,
            windowX = if (panelOnly) windowLeft else 0,
            windowY = if (panelOnly) windowTop else 0,
            windowDimAmount = 0f,
            touchModal = true,
            allowFullScreen = !panelOnly,
            blurRadiusOverride = if (separateButtonBlur) 0 else null
        )
        if (separateButtonBlur) {
            var buttonsShown = false
            // Same corner as the drawn button, in dp, so the blurred shape
            // matches every button shape from square to full circle.
            val corner = (AppPrefs.radialMenuItemSize(this) / 2f *
                (AppPrefs.radialMenuCornerPercent(this) / 100f)).toInt()
            val reveal: (Bitmap?) -> Unit = { frame ->
                if (!buttonsShown && popupDialog?.isShowing == true &&
                    overlaySurface == OverlaySurface.RADIAL &&
                    radialMenuRoot === radialRoot
                ) {
                    buttonsShown = true
                    val radius = requestedPopupBlurRadius(OverlaySurface.RADIAL)
                    pendingRadialButtons.forEachIndexed { index, (button, left, top) ->
                        val backdrop = frame?.let {
                            runCatching {
                                radialButtonBackdrop(it, left, top, itemSize, radius, corner)
                            }.getOrNull()
                        }
                        showRadialActionButton(
                            button,
                            left,
                            top,
                            itemSize,
                            corner,
                            backdrop,
                            index
                        )
                    }
                    if (!WindowBlur.enabled(this) &&
                        AppPrefs.popupBlurMode(this) == AppPrefs.BLUR_MODE_AUTO
                    ) {
                        promptBlurModeFallback()
                    }
                }
            }
            if (blurScreenshotFallbackNeeded()) {
                AccessibilityActionService.captureScreen { frame ->
                    handler.post { reveal(frame) }
                }
                handler.postDelayed({ reveal(null) }, 700L)
            } else {
                handler.post { reveal(null) }
            }
        }
    }

    private var radialMenuRoot: View? = null

    private var radialLayout: RadialLayout? = null

    private data class RadialLayout(
        val placements: List<Triple<RadialMenuItem, Int, Int>>,
        val itemSize: Int,
        val windowLeft: Int,
        val windowTop: Int,
        val rootWidth: Int,
        val rootHeight: Int,
        val panelOnly: Boolean,
        val separateButtonBlur: Boolean
    )

    /**
     * Builds the arc geometry for [items] centred on the float ball at
     * ([anchorX], [anchorY]).
     */
    private fun computeRadialLayout(
        slots: List<RadialMenuItem?>,
        anchorX: Int,
        anchorY: Int,
        blurScope: String
    ): RadialLayout {
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val itemSize = dp(AppPrefs.radialMenuItemSize(this))
        val safeLeft = itemSize / 2 + dp(8)
        val safeRight = (screenWidth - safeLeft).coerceAtLeast(safeLeft)
        val centerX = anchorX.coerceIn(safeLeft, safeRight)
        val outerItems = slots.take(AppPrefs.RADIAL_MENU_OUTER_SLOTS).filterNotNull()
        val innerItems = slots.drop(AppPrefs.RADIAL_MENU_OUTER_SLOTS).filterNotNull()
        val chord = itemSize.toDouble() + dp(10)
        val arcSpan = Math.toRadians(148.0)
        // Each ring keeps the radius that fits all of its slots with one chord
        // between them, so turning slots off only widens the gaps. The outer
        // ring then sits one chord further out, never on top of the inner one.
        val innerRadius = maxOf(
            dp(AppPrefs.radialMenuActionDistance(this)).toDouble(),
            chord / (2.0 * kotlin.math.sin(
                arcSpan / 2.0 / (AppPrefs.RADIAL_MENU_INNER_SLOTS - 1).coerceAtLeast(1)
            ))
        )
        val outerRadius = maxOf(
            innerRadius + chord,
            chord / (2.0 * kotlin.math.sin(
                arcSpan / 2.0 / (AppPrefs.RADIAL_MENU_OUTER_SLOTS - 1).coerceAtLeast(1)
            ))
        )
        val maxRadius = (if (outerItems.isNotEmpty()) outerRadius else innerRadius)
            .coerceAtLeast(1.0)
        val leftSpace = centerX - safeLeft
        val rightSpace = safeRight - centerX
        val opensRight = rightSpace >= leftSpace
        val availableHorizontal = (if (opensRight) rightSpace else leftSpace).toFloat()
        val backSpace = (if (opensRight) leftSpace else rightSpace).toFloat()
        val halfSpan = arcSpan / 2.0
        val minCenterY = dp(8) + itemSize / 2
        val maxCenterY = (screenHeight - dp(8) - itemSize / 2).coerceAtLeast(minCenterY)
        val centerY = anchorY.coerceIn(minCenterY, maxCenterY)
        // Base the radius scale on the screen's full vertical capacity so dragging
        // the ball toward the top or bottom never collapses the arc inward.
        val availableVertical = ((maxCenterY - minCenterY).coerceAtLeast(0) / 2f) /
            kotlin.math.sin(halfSpan).toFloat()
        val radiusScale = (
            minOf(availableHorizontal.toDouble(), availableVertical.toDouble()) / maxRadius
        ).coerceIn(0.0, 1.0).toFloat()
        val effectiveMaxRadius = (maxRadius * radiusScale).toFloat().coerceAtLeast(1f)
        val roomAbove = (centerY - minCenterY).coerceAtLeast(0).toDouble()
        val roomBelow = (maxCenterY - centerY).coerceAtLeast(0).toDouble()
        val maxBackAngle = kotlin.math.asin(
            (backSpace / effectiveMaxRadius).toDouble().coerceIn(0.0, 1.0)
        )
        val topLimitForward = -kotlin.math.asin(
            (roomAbove / effectiveMaxRadius).coerceIn(0.0, 1.0)
        )
        val bottomLimitForward = kotlin.math.asin(
            (roomBelow / effectiveMaxRadius).coerceIn(0.0, 1.0)
        )
        val minAllowedTop = if (roomAbove >= effectiveMaxRadius) {
            -Math.PI / 2.0 - maxBackAngle
        } else {
            topLimitForward
        }
        val maxAllowedBottom = if (roomBelow >= effectiveMaxRadius) {
            Math.PI / 2.0 + maxBackAngle
        } else {
            bottomLimitForward
        }
        val span = halfSpan * 2.0
        var minAngle = -halfSpan
        var maxAngle = halfSpan
        if (maxAngle > bottomLimitForward) {
            maxAngle = bottomLimitForward
            minAngle = (maxAngle - span).coerceAtLeast(minAllowedTop)
        } else if (minAngle < topLimitForward) {
            minAngle = topLimitForward
            maxAngle = (minAngle + span).coerceAtMost(maxAllowedBottom)
        }
        val placements = ArrayList<Triple<RadialMenuItem, Int, Int>>(slots.size)
        fun placeItem(item: RadialMenuItem, fraction: Double, ringIndex: Int) {
            val topToBottomAngle = minAngle + (maxAngle - minAngle) * fraction.coerceIn(0.0, 1.0)
            val angle = if (opensRight) topToBottomAngle else Math.PI - topToBottomAngle
            val baseRadius = if (ringIndex == 0) innerRadius else outerRadius
            val radius = (baseRadius * radiusScale).toDouble()
            val itemCenterX = (centerX.toDouble() + kotlin.math.cos(angle) * radius).toInt()
                .coerceIn(safeLeft, safeRight)
            val itemCenterY = (centerY.toDouble() + kotlin.math.sin(angle) * radius).toInt()
                .coerceIn(minCenterY, maxCenterY)
            placements.add(Triple(item, itemCenterX, itemCenterY))
        }
        // Each ring spreads its own filled slots evenly over the whole arc and
        // stays centred on it. A missing slot therefore leaves no gap on one
        // side, and the two rings never balance each other.
        fun placeRing(items: List<RadialMenuItem>, ringIndex: Int) {
            items.forEachIndexed { index, item ->
                val fraction = if (items.size <= 1) 0.5
                    else index.toDouble() / (items.size - 1).toDouble()
                placeItem(item, fraction, ringIndex)
            }
        }
        placeRing(innerItems, 0)
        placeRing(outerItems, 1)

        val panelOnly = blurScope == AppPrefs.BLUR_SCOPE_PANEL
        val separateButtonBlur = panelOnly &&
            requestedPopupBlurRadius(OverlaySurface.RADIAL) > 0
        val windowLeft: Int
        val windowTop: Int
        val rootWidth: Int
        val rootHeight: Int
        if (blurScope == AppPrefs.BLUR_SCOPE_SCREEN) {
            windowLeft = 0
            windowTop = 0
            rootWidth = screenWidth
            rootHeight = screenHeight
        } else {
            val padding = dp(10)
            val edgeMargin = dp(4)
            windowLeft = (placements.minOf { it.second } - itemSize / 2 - padding)
                .coerceIn(edgeMargin, (screenWidth - edgeMargin).coerceAtLeast(edgeMargin))
            windowTop = (placements.minOf { it.third } - itemSize / 2 - padding)
                .coerceIn(edgeMargin, (screenHeight - edgeMargin).coerceAtLeast(edgeMargin))
            val windowRight = (placements.maxOf { it.second } + itemSize / 2 + padding)
                .coerceIn(windowLeft + 1, (screenWidth - edgeMargin).coerceAtLeast(windowLeft + 1))
            val windowBottom = (placements.maxOf { it.third } + itemSize / 2 + padding)
                .coerceIn(windowTop + 1, (screenHeight - edgeMargin).coerceAtLeast(windowTop + 1))
            rootWidth = (windowRight - windowLeft).coerceAtMost(
                (screenWidth - edgeMargin * 2).coerceAtLeast(dp(1))
            )
            rootHeight = (windowBottom - windowTop).coerceAtMost(
                (screenHeight - edgeMargin * 2).coerceAtLeast(dp(1))
            )
        }
        return RadialLayout(
            placements = placements,
            itemSize = itemSize,
            windowLeft = windowLeft,
            windowTop = windowTop,
            rootWidth = rootWidth,
            rootHeight = rootHeight,
            panelOnly = panelOnly,
            separateButtonBlur = separateButtonBlur
        )
    }

    /**
     * Re-anchors an open radial menu on the current float ball position, so the
     * arc follows the ball while it is dragged.
     */
    private fun repositionRadialMenu() {
        val state = radialLayout ?: return
        if (!isRadialMenuShowing()) return
        val ball = floatBall ?: return
        if (!ball.isAttachedToWindow || ball.width <= 0 || ball.height <= 0) return
        val location = IntArray(2)
        ball.getLocationOnScreen(location)
        val layout = computeRadialLayout(
            radialMenuShownSlots(),
            location[0] + ball.width / 2,
            location[1] + ball.height / 2,
            AppPrefs.radialMenuBlurScope(this)
        )

        if (state.separateButtonBlur) {
            // Every button is its own small window, so move each one.
            layout.placements.forEachIndexed { index, (_, centerX, centerY) ->
                val dialog = radialActionDialogs.getOrNull(index) ?: return@forEachIndexed
                val window = dialog.window ?: return@forEachIndexed
                val attributes = window.attributes
                attributes.gravity = Gravity.TOP or Gravity.START
                attributes.x = centerX - layout.itemSize / 2
                attributes.y = centerY - layout.itemSize / 2
                window.attributes = attributes
            }
        } else {
            (radialMenuRoot as? ViewGroup)?.let { root ->
                layout.placements.forEachIndexed { index, (_, centerX, centerY) ->
                    val child = root.getChildAt(index) ?: return@forEachIndexed
                    val params = child.layoutParams as? FrameLayout.LayoutParams
                        ?: return@forEachIndexed
                    params.leftMargin = centerX - layout.itemSize / 2 - layout.windowLeft
                    params.topMargin = centerY - layout.itemSize / 2 - layout.windowTop
                    child.layoutParams = params
                }
            }
        }
        val dialog = popupDialog ?: return
        val window = dialog.window ?: return
        val attributes = window.attributes
        if (layout.panelOnly) {
            attributes.gravity = Gravity.TOP or Gravity.START
            attributes.x = layout.windowLeft
            attributes.y = layout.windowTop
        }
        attributes.width = layout.rootWidth
        attributes.height = layout.rootHeight
        window.attributes = attributes
        radialLayout = layout
    }

    private fun animateRadialButton(button: View, index: Int) {
        button.alpha = 0f
        button.scaleX = 0.72f
        button.scaleY = 0.72f
        button.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setStartDelay(index * 24L)
            .setDuration(210L)
            .setInterpolator(android.view.animation.OvershootInterpolator(0.9f))
            .start()
    }

    private fun radialButtonBackdrop(
        frame: Bitmap,
        left: Int,
        top: Int,
        size: Int,
        radius: Int,
        cornerDp: Int
    ): Drawable? {
        val metrics = resources.displayMetrics
        val scaleX = frame.width.toFloat() / metrics.widthPixels.coerceAtLeast(1)
        val scaleY = frame.height.toFloat() / metrics.heightPixels.coerceAtLeast(1)
        val sourceLeft = (left * scaleX).toInt().coerceIn(0, frame.width - 1)
        val sourceTop = (top * scaleY).toInt().coerceIn(0, frame.height - 1)
        val sourceWidth = (size * scaleX).roundToInt()
            .coerceIn(1, frame.width - sourceLeft)
        val sourceHeight = (size * scaleY).roundToInt()
            .coerceIn(1, frame.height - sourceTop)
        val crop = Bitmap.createBitmap(frame, sourceLeft, sourceTop, sourceWidth, sourceHeight)
        return BitmapDrawable(resources, blurredBackdrop(crop, radius, cornerDp))
    }

    /** One small overlay window per radial button, blurred on its own. */
    private fun showRadialActionButton(
        button: View,
        left: Int,
        top: Int,
        size: Int,
        cornerDp: Int,
        screenshotBackdrop: Drawable?,
        index: Int
    ) {
        val dialog = Dialog(this, R.style.GlassOverlayDialog)
        dialog.setContentView(button)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        val window = dialog.window ?: return
        dialog.setOnDismissListener { radialActionDialogs.remove(dialog) }
        radialActionDialogs.add(dialog)
        try {
            window.setType(overlayWindowType())
            window.setFormat(PixelFormat.TRANSLUCENT)
            window.setBackgroundDrawable(
                screenshotBackdrop ?: GradientDrawable().apply {
                    cornerRadius = dp(cornerDp).toFloat().coerceAtMost(size / 2f)
                    setColor(Color.TRANSPARENT)
                }
            )
            window.decorView.setPadding(0, 0, 0, 0)
            window.addFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            )
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.setLayout(size, size)
            window.attributes = window.attributes.apply {
                dimAmount = 0f
                gravity = Gravity.TOP or Gravity.START
                x = left
                y = top
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
                window.setDecorFitsSystemWindows(false)
                window.decorView.setOnApplyWindowInsetsListener { _, _ ->
                    android.view.WindowInsets.CONSUMED
                }
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility =
                    window.decorView.systemUiVisibility or
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                @Suppress("DEPRECATION")
                window.decorView.setOnApplyWindowInsetsListener { _, insets ->
                    insets.consumeSystemWindowInsets()
                }
            }
            dialog.show()
            dialog.window?.let { shown ->
                shown.setLayout(size, size)
                shown.attributes = shown.attributes.apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = left
                    y = top
                    dimAmount = 0f
                }
                shown.decorView.setPadding(0, 0, 0, 0)
                applyPopupBlur(
                    shown,
                    OverlaySurface.RADIAL,
                    requestedPopupBlurRadius(OverlaySurface.RADIAL)
                )
            }
            animateRadialButton(button, index)
        } catch (error: WindowManager.BadTokenException) {
            radialActionDialogs.remove(dialog)
            Log.e(TAG, "Unable to display a radial menu action", error)
        } catch (error: SecurityException) {
            radialActionDialogs.remove(dialog)
            Log.e(TAG, "Overlay permission was revoked for a radial menu action", error)
        }
    }

    private fun dismissRadialActionDialogs() {
        radialActionDialogs.toList().forEach { dialog ->
            if (dialog.isShowing) dialog.dismiss()
        }
        radialActionDialogs.clear()
    }

    /** Closes the arc menu and opens its own settings page. */
    private fun openRadialMenuSettings() {
        removeRadialMenu()
        startActivity(
            Intent(this, GestureSettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(GestureSettingsActivity.EXTRA_RADIAL_MENU_SETTINGS, true)
            }
        )
    }

    private fun removeRadialMenu(restoreFloatBall: Boolean = true) {
        radialMenuRoot?.let { root ->
            root.animate().cancel()
            if (root is ViewGroup) {
                for (index in 0 until root.childCount) {
                    root.getChildAt(index).animate().cancel()
                }
            }
        }
        radialMenuRoot = null
        radialLayout = null
        dismissRadialActionDialogs()
        radialButtonsSeparateBlur = false
        if (overlaySurface == OverlaySurface.RADIAL) removePopup(stopIfEmpty = false)
        if (restoreFloatBall) keepFloatBallAvailable()
        scheduleIdleMode()
    }

    private fun showBrightnessSlider() {
        if (popup != null) removePopup(stopIfEmpty = false)
        // Only the widget panel and ring menu use a temporary ball.
        releaseTemporaryBallForOverlay()
        val current = try {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128).coerceIn(1, 255)
        } catch (_: Exception) { 128 }
        val autoIcon = LucideGlyphView(this, "sun", Color.WHITE)
        val autoButton = FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            addView(autoIcon, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        }
        fun refreshAutoBrightnessIcon() {
            val enabled = isAutoBrightness()
            autoIcon.setIconName(if (enabled) "sun-medium" else "sun")
            autoIcon.setIconColor(if (enabled) Color.rgb(10, 20, 30) else Color.WHITE)
            autoButton.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (enabled) GlassUi.SLIDER_COLOR else Color.argb(42, 235, 244, 255))
            }
            autoButton.contentDescription = if (enabled) "Tắt sáng tự động" else "Bật sáng tự động"
            autoButton.isSelected = enabled
        }
        refreshAutoBrightnessIcon()
        autoButton.setOnClickListener {
            setAutoBrightness(!isAutoBrightness())
            refreshAutoBrightnessIcon()
        }
        val autoIconPoll = object : Runnable {
            override fun run() {
                refreshAutoBrightnessIcon()
                handler.postDelayed(this, 700)
            }
        }
        autoButton.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                handler.removeCallbacks(autoIconPoll)
                handler.post(autoIconPoll)
            }

            override fun onViewDetachedFromWindow(v: View) {
                handler.removeCallbacks(autoIconPoll)
            }
        })
        val track = VerticalBrightnessTrackView(
            this@FloatBallService, 255, current,
            onValueChanged = {
                updateBrightness(it)
                refreshAutoBrightnessIcon()
            },
            horizontal = false
        )
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            addView(track, LinearLayout.LayoutParams(dp(48), dp(200)))
            addView(autoButton, LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                topMargin = dp(8)
            })
        }
        showOverlayPanel(
            panel,
            dp(76),
            dp(276),
            windowBackground = sharedPanelBackground(),
            surface = OverlaySurface.BRIGHTNESS,
            cornerDp = AppPrefs.sharedPanelCorner(this)
        )
    }

    private fun isAutoBrightness(): Boolean = try {
        Settings.System.getInt(
            contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE
        ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    } catch (_: Exception) { false }

    private fun setAutoBrightness(enable: Boolean): Boolean {
        if (!Settings.System.canWrite(this)) {
            promptBrightnessPermission()
            return false
        }
        return try {
            Settings.System.putInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (enable) {
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                } else {
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                }
            )
        } catch (_: Exception) { false }
    }

    private fun isNightLight(): Boolean = try {
        Settings.Secure.getInt(contentResolver, "night_display_activated") == 1
    } catch (_: Exception) { false }

    /** Night Light needs shell access (Shizuku), otherwise open its settings. */
    private fun setNightLight(enable: Boolean): Boolean {
        if (!FloatingApps.shizukuReady()) {
            Toast.makeText(this, R.string.quick_toggle_needs_shizuku, Toast.LENGTH_SHORT).show()
            openSystemPage("android.settings.NIGHT_DISPLAY_SETTINGS")
            return false
        }
        FloatingApps.shizukuShell(
            "settings put secure night_display_activated " + if (enable) 1 else 0
        )
        return true
    }

    private fun openSystemPage(action: String) {
        try {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
                return
            }
        } catch (_: Exception) {
        }
        try {
            startActivity(
                Intent(Settings.ACTION_DISPLAY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    /**
     * Rounded two-tone pill: a translucent accent track with a solid accent
     * fill up to a thin white crossbar thumb. The crossbar is only as wide as
     * the pill at its height, so it never floats outside the rounded frame.
     * Drawn vertically, or horizontally when the panel sits in landscape.
     */
    private inner class VerticalBrightnessTrackView(
        context: Context,
        private val maximum: Int,
        initialProgress: Int,
        private val onValueChanged: (Int) -> Unit,
        private val onFinished: ((Int) -> Unit)? = null,
        private val horizontal: Boolean = false
    ) : View(context) {
        private val density = resources.displayMetrics.density
        private val margin = 6f * density
        private val handleHalf = 1.4f * density
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            // The empty tone fades together with the fill transparency.
            color = GlassUi.withAlpha(GlassUi.SLIDER_COLOR, 0.26f * GlassUi.SLIDER_OPACITY)
        }
        private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GlassUi.SLIDER_FILL }
        private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            // Soft translucent crossbar, closer to the misty top half tone.
            color = Color.argb(105, 255, 255, 255)
        }
        private var value = initialProgress.coerceIn(0, maximum)
        private var tracking = false
        private var changed = false
        private var longPressTriggered = false
        private var downX = 0f
        private var downY = 0f
        private val manualEntryRunnable = Runnable {
            if (tracking) {
                tracking = false
                longPressTriggered = true
                showSliderNumberInput(value, maximum) { next ->
                    value = next.coerceIn(0, maximum)
                    changed = true
                    invalidate()
                    onValueChanged(value)
                    onFinished?.invoke(value)
                }
            }
        }
        init { isClickable = true; contentDescription = getString(R.string.brightness_slider) }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val fraction = value.toFloat() / maximum
            if (horizontal) drawHorizontal(canvas, fraction) else drawVertical(canvas, fraction)
        }

        private fun drawVertical(canvas: Canvas, fraction: Float) {
            val top = margin
            val bottom = height - margin
            if (bottom <= top) return
            val cx = width / 2f
            val half = (width / 2f - 3f * density).coerceAtLeast(5f * density)
            val radius = half
            val pill = Path().apply {
                addRoundRect(
                    RectF(cx - half, top, cx + half, bottom),
                    radius, radius, Path.Direction.CW
                )
            }
            canvas.drawPath(pill, trackPaint)
            val y = (bottom - (bottom - top) * fraction).coerceIn(top, bottom)
            // Fill is clipped to the pill, so its square top edge can never
            // poke through the rounded caps at either end of the travel.
            if (y < bottom - 0.5f) {
                canvas.save()
                canvas.clipPath(pill)
                canvas.drawRect(cx - half, y, cx + half, bottom, activePaint)
                canvas.restore()
            }
            // Crossbar hugs the silhouette: widest in the straight middle,
            // shortening smoothly over the caps without ever leaving the pill.
            val lineY = y.coerceIn(top + handleHalf, bottom - handleHalf)
            val dy = when {
                lineY < top + radius -> (top + radius) - lineY
                lineY > bottom - radius -> lineY - (bottom - radius)
                else -> 0f
            }
            val widthAtY = if (dy <= 0f) radius else
                kotlin.math.sqrt((radius * radius - dy * dy).coerceAtLeast(0f))
            val lineHalf = (widthAtY + 2f * density * (widthAtY / radius))
                .coerceAtMost(radius + 2f * density)
                .coerceAtLeast(2.5f * density)
            canvas.drawRoundRect(
                cx - lineHalf, lineY - handleHalf, cx + lineHalf, lineY + handleHalf,
                handleHalf, handleHalf, handlePaint
            )
        }

        private fun drawHorizontal(canvas: Canvas, fraction: Float) {
            val left = margin
            val right = width - margin
            if (right <= left) return
            val cy = height / 2f
            val half = (height / 2f - 3f * density).coerceAtLeast(5f * density)
            val radius = half
            val pill = Path().apply {
                addRoundRect(
                    RectF(left, cy - half, right, cy + half),
                    radius, radius, Path.Direction.CW
                )
            }
            canvas.drawPath(pill, trackPaint)
            val x = (left + (right - left) * fraction).coerceIn(left, right)
            if (x > left + 0.5f) {
                canvas.save()
                canvas.clipPath(pill)
                canvas.drawRect(left, cy - half, x, cy + half, activePaint)
                canvas.restore()
            }
            val lineX = x.coerceIn(left + handleHalf, right - handleHalf)
            val dx = when {
                lineX < left + radius -> (left + radius) - lineX
                lineX > right - radius -> lineX - (right - radius)
                else -> 0f
            }
            val heightAtX = if (dx <= 0f) radius else
                kotlin.math.sqrt((radius * radius - dx * dx).coerceAtLeast(0f))
            val lineHalf = (heightAtX + 2f * density * (heightAtX / radius))
                .coerceAtMost(radius + 2f * density)
                .coerceAtLeast(2.5f * density)
            canvas.drawRoundRect(
                lineX - handleHalf, cy - lineHalf, lineX + handleHalf, cy + lineHalf,
                handleHalf, handleHalf, handlePaint
            )
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    tracking = true
                    longPressTriggered = false
                    changed = false
                    downX = event.x
                    downY = event.y
                    handler.removeCallbacks(manualEntryRunnable)
                    handler.postDelayed(manualEntryRunnable, ViewConfiguration.getLongPressTimeout().toLong())
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (tracking && (kotlin.math.abs(event.x - downX) > ViewConfiguration.get(this@FloatBallService).scaledTouchSlop ||
                        kotlin.math.abs(event.y - downY) > ViewConfiguration.get(this@FloatBallService).scaledTouchSlop)
                    ) {
                        handler.removeCallbacks(manualEntryRunnable)
                    }
                    if (tracking) updateValue(event)
                    return tracking || longPressTriggered
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(manualEntryRunnable)
                    if (longPressTriggered) {
                        tracking = false
                        parent?.requestDisallowInterceptTouchEvent(false)
                        return true
                    }
                    if (tracking) updateValue(event)
                    tracking = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (changed) onFinished?.invoke(value)
                    performClick()
                    return true
                }
            }
            return tracking
        }
        override fun performClick(): Boolean { super.performClick(); return true }

        private fun updateValue(event: MotionEvent) {
            val span = if (horizontal) width - margin * 2f else height - margin * 2f
            if (span <= 0f) return
            val ratio = if (horizontal) {
                (event.x - margin) / span
            } else {
                (margin + span - event.y) / span
            }
            val next = (ratio.coerceIn(0f, 1f) * maximum).toInt()
            if (next != value) { value = next; changed = true; invalidate(); onValueChanged(value) }
        }
    }

    private fun showSliderNumberInput(
        current: Int,
        maximum: Int,
        onValue: (Int) -> Unit
    ) {
        val input = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setSingleLine()
            setText(current.toString())
            setSelection(text.length)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.slider_manual_entry_title)
            .setMessage(getString(R.string.slider_manual_entry_range, "0", maximum.toString()))
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create()
        try {
            dialog.window?.setType(overlayWindowType())
            dialog.setOnShowListener {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val next = input.text.toString().toIntOrNull()
                    if (next == null || next !in 0..maximum) {
                        input.error = getString(R.string.slider_manual_entry_invalid)
                        return@setOnClickListener
                    }
                    onValue(next)
                    dialog.dismiss()
                }
            }
            dialog.show()
        } catch (error: WindowManager.BadTokenException) {
            Log.e(TAG, "Unable to open slider value entry", error)
            Toast.makeText(this, R.string.slider_manual_entry_invalid, Toast.LENGTH_SHORT).show()
        }
    }

    private fun addVerticalLevelSlider(
        parent: LinearLayout,
        icon: PopupIcon,
        label: String,
        maximum: Int,
        progress: Int,
        onChanged: (Int) -> Unit,
        onFinished: ((Int) -> Unit)? = null
    ) {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), 0, dp(2), 0)
            addView(PopupIconView(this@FloatBallService, icon).apply {
                setIconColor(Color.WHITE)
                contentDescription = label
            }, LinearLayout.LayoutParams(dp(18), dp(18)).apply { bottomMargin = dp(6) })
            addView(VerticalBrightnessTrackView(this@FloatBallService, maximum.coerceAtLeast(1), progress, {
                onChanged(it)
            }, onFinished), LinearLayout.LayoutParams(dp(36), dp(172)))
        }
        parent.addView(column, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    }

    private fun sharedPanelBackground() = panelBackground(
        AppPrefs.sharedPanelColor(this),
        AppPrefs.sharedPanelOpacity(this),
        AppPrefs.sharedPanelCorner(this)
    )

    private fun popupPanelBackground(page: WidgetPanelPage? = null): GradientDrawable {
        val target = page ?: selectedPanelPage()
        return panelBackground(
            target?.backgroundColor ?: AppPrefs.popupPanelColor(this),
            target?.backgroundOpacity ?: AppPrefs.popupPanelOpacity(this),
            target?.cornerDp ?: AppPrefs.popupPanelCorner(this),
            widgetPanel = true,
            page = target
        )
    }

    private fun selectedPanelPage(): WidgetPanelPage? {
        val landscape = usesLandscapeLayout()
        return AppPrefs.panelPages(this, landscape, sidePanelOpen)
            .firstOrNull { it.id == AppPrefs.currentPanelId(this, landscape, sidePanelOpen) }
    }

    private fun panelBackground(
        color: Int,
        opacity: Int,
        corner: Int,
        widgetPanel: Boolean = false,
        page: WidgetPanelPage? = null
    ) = GradientDrawable().apply {
        val alpha = opacity.coerceIn(0, 100) * 255 / 100
        setColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)))
        cornerRadius = dp(corner).toFloat()
        if (widgetPanel) {
            GlassUi.applyWidgetPanelBorder(
                this@FloatBallService,
                this,
                page?.borderEnabled ?: AppPrefs.widgetPanelBorderEnabled(this@FloatBallService),
                page?.borderAlpha ?: AppPrefs.widgetPanelBorderAlpha(this@FloatBallService),
                page?.borderWidthDp ?: AppPrefs.widgetPanelBorderWidth(this@FloatBallService)
            )
        } else {
            GlassUi.applyPanelBorder(this@FloatBallService, this)
        }
    }

    private fun sliderTileBackground() = GradientDrawable().apply {
        setColor(Color.argb(58, 220, 235, 250))
        cornerRadius = dp(18).toFloat()
        setStroke(dp(1), Color.argb(55, 220, 235, 250))
    }

    private fun promptBrightnessPermission() {
        if (brightnessPermissionPrompted) return
        brightnessPermissionPrompted = true
        showOverlayDialog(AlertDialog.Builder(this)
            .setMessage(R.string.brightness_permission_required)
            .setPositiveButton(R.string.grant_brightness_permission) { _, _ ->
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                        .setData(Uri.parse("package:$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (error: Exception) {
                    Log.e(TAG, "Unable to open brightness permission settings", error)
                }
            }
            .setNegativeButton(android.R.string.cancel, null))
    }

    private fun updateBrightness(progress: Int) {
        if (!Settings.System.canWrite(this)) {
            promptBrightnessPermission()
            return
        }
        brightnessPermissionPrompted = false
        try {
            Settings.System.putInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            val saved = Settings.System.putInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                progress.coerceIn(1, 255)
            )
            if (!saved) {
                Toast.makeText(this, R.string.brightness_update_failed, Toast.LENGTH_SHORT).show()
            }
        } catch (error: SecurityException) {
            Log.e(TAG, "Unable to update screen brightness", error)
            Toast.makeText(this, R.string.brightness_update_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun performFlashlightToggle() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            startActivity(Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(MainActivity.EXTRA_REQUEST_CAMERA_PERMISSION, true)
                putExtra(MainActivity.EXTRA_RUN_TORCH_AFTER_PERMISSION, true)
            })
            return
        }
        val cameraManager = getSystemService(CameraManager::class.java)
        if (cameraManager == null) {
            Toast.makeText(this, R.string.flashlight_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val cameraId = torchCameraId ?: findTorchCameraId(cameraManager)?.also {
                torchCameraId = it
            }
            if (cameraId == null) {
                Toast.makeText(this, R.string.flashlight_unavailable, Toast.LENGTH_SHORT).show()
                return
            }
            val enabled = !torchOn
            cameraManager.setTorchMode(cameraId, enabled)
            torchOn = enabled
            AppPrefs.setFlashlightEnabled(this, enabled)
        } catch (error: CameraAccessException) {
            Log.e(TAG, "Flashlight is unavailable", error)
            Toast.makeText(this, R.string.flashlight_unavailable, Toast.LENGTH_SHORT).show()
        } catch (error: Exception) {
            Log.e(TAG, "Unable to toggle the flashlight", error)
            Toast.makeText(this, R.string.flashlight_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun findTorchCameraId(cameraManager: CameraManager): String? {
        var fallback: String? = null
        for (cameraId in cameraManager.cameraIdList) {
            val characteristics = try {
                cameraManager.getCameraCharacteristics(cameraId)
            } catch (error: Exception) {
                Log.w(TAG, "Unable to read camera $cameraId", error)
                continue
            }
            if (characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) != true) continue
            if (characteristics.get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
            ) {
                return cameraId
            }
            if (fallback == null) fallback = cameraId
        }
        return fallback
    }

    /**
     * Applied on every drag frame without the system panel so the level follows
     * the finger. Some OEM ROMs ignore volume calls made by a background
     * service; [finishStreamVolume] detects and works around that.
     */
    private fun applyStreamVolume(
        audio: android.media.AudioManager,
        stream: Int,
        requested: Int
    ) {
        try {
            audio.setStreamVolume(
                stream,
                requested.coerceIn(0, audio.getStreamMaxVolume(stream).coerceAtLeast(1)),
                0
            )
        } catch (error: SecurityException) {
            Log.e(TAG, "Unable to update volume stream $stream", error)
        }
    }

    private fun finishStreamVolume(
        audio: android.media.AudioManager,
        stream: Int,
        requested: Int
    ) {
        val clamped = requested.coerceIn(0, audio.getStreamMaxVolume(stream).coerceAtLeast(1))
        try {
            audio.setStreamVolume(stream, clamped, android.media.AudioManager.FLAG_SHOW_UI)
            // OnePlus/Oppo/Realme and similar ROMs silently drop volume changes
            // from a background service; retry from a briefly visible activity.
            if (audio.getStreamVolume(stream) != clamped) {
                VolumeApplyActivity.request(this, stream, clamped)
            }
        } catch (error: SecurityException) {
            Log.e(TAG, "Unable to update volume stream $stream", error)
            Toast.makeText(this, R.string.volume_update_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun maxX(size: Int): Int =
        (resources.displayMetrics.widthPixels - size).coerceAtLeast(0)

    private fun rememberSnappedSide(x: Int, size: Int) {
        val edgeThreshold = dp(12)
        val max = maxX(size)
        lastSnappedSideLeft = when {
            x < 0 -> true
            x > max -> false
            x <= edgeThreshold -> true
            x >= max - edgeThreshold -> false
            else -> null
        }
    }

    private fun safeTop(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else 0
    }

    private fun maxY(size: Int): Int =
        (resources.displayMetrics.heightPixels - safeTop() - size).coerceAtLeast(0)

    private fun clampPosition(params: WindowManager.LayoutParams, size: Int) {
        params.x = params.x.coerceIn(0, maxX(size))
        params.y = (params.y - safeTop()).coerceIn(0, maxY(size)) + safeTop()
    }

    private fun setPeekWindowLimits(
        params: WindowManager.LayoutParams,
        allowOutside: Boolean
    ) {
        val flag = WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        params.flags = if (allowOutside) params.flags or flag else params.flags and flag.inv()
    }

    private fun persistPosition(params: WindowManager.LayoutParams, size: Int) {
        val normalizedX = if (maxX(size) == 0) 0f else params.x.toFloat() / maxX(size)
        val normalizedY = if (maxY(size) == 0) 0f else (params.y - safeTop()).toFloat() / maxY(size)
        AppPrefs.setPosition(this, normalizedX, normalizedY)
    }

    private fun applyEdgeHide(params: WindowManager.LayoutParams, size: Int) {
        val landscape = resources.configuration.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        if (!AppPrefs.floatBallEdgeHideForOrientation(this, landscape)) return
        val value = AppPrefs.floatBallEdgeValue(this, landscape)
        if (value == 0) return
        val hideLeft = if (AppPrefs.floatBallAutoMirror(this)) {
            params.x + size / 2 < resources.displayMetrics.widthPixels / 2
        } else {
            value < 0
        }
        val hiddenAmount = (size * kotlin.math.abs(value) / 100f)
            .toInt()
            .coerceAtMost((size - dp(10)).coerceAtLeast(1))
        params.x = if (hideLeft) -hiddenAmount else maxX(size) + hiddenAmount
    }

    private fun roundedBackground(color: Int, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }

    private fun usesLandscapeLayout(): Boolean = AppPrefs.panelUsesLandscape(this)

    private fun showOverlayDialog(builder: AlertDialog.Builder) {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val dialog = builder.create()
        dialog.window?.setType(overlayType)
        dialog.show()
    }

    /**
     * Steps the panel aside for a dialog activity that must not sit under it.
     * The panel comes back on ACTION_REFRESH_WIDGETS, when that activity closes.
     */
    private fun hidePopupForActivity() {
        if (popupDialog?.isShowing != true) return
        popupTemporarilyHidden = true
        screenBlurBackdrop?.detach()
        screenBlurBackdrop = null
        screenBlurBackdropPanel = null
        popupDialog?.hide()
        removePanelEditToolbar()
    }

    private fun openWidgetPicker(type: String, position: Int) {
        val page = selectedPopupPage()
        // Overlay windows sit above activities, so the panel has to step aside
        // for the picker. ACTION_REFRESH_WIDGETS brings it back when the picker
        // closes, whether an item was added or not.
        if (popupDialog?.isShowing == true) {
            popupTemporarilyHidden = true
            screenBlurBackdrop?.detach()
            screenBlurBackdrop = null
            screenBlurBackdropPanel = null
            popupDialog?.hide()
            removePanelEditToolbar()
        }
        try {
            startActivity(Intent(this, WidgetPickerActivity::class.java).apply {
                putExtra(WidgetPickerActivity.EXTRA_ITEM_TYPE, type)
                putExtra(WidgetPickerActivity.EXTRA_LANDSCAPE_LAYOUT, usesLandscapeLayout())
                putExtra(WidgetPickerActivity.EXTRA_PANEL_ID, page.id)
                putExtra(WidgetPickerActivity.EXTRA_POSITION, position)
                // Items added from the side panel stay in the side panel set.
                putExtra(WidgetPickerActivity.EXTRA_SIDE_PANEL, sidePanelOpen)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (error: Exception) {
            Log.e(TAG, "Unable to open the widget picker", error)
            // Nothing will refresh the panel if the picker never started.
            if (popupTemporarilyHidden) {
                popupTemporarilyHidden = false
                popupDialog?.show()
            }
            Toast.makeText(this, "Không mở được trình chọn", Toast.LENGTH_SHORT).show()
        }
    }

    private fun enterPanelEditMode(cell: Int = -1) {
        if (popupDialog?.isShowing != true) return
        popupEditMode = true
        popupEditModeKind = PopupEditMode.ALL
        popupEditToolbarExpanded = false
        popupEditCellPosition = cell
        popupSelectedItemId = null
        popupMoveAll = false
        popupAddButton?.let { button -> (button.parent as? ViewGroup)?.removeView(button) }
        popupAddButton = null
        // Outside taps stay inside the panel window while editing, so they do
        // not close the panel or reach the app behind it.
        applyWidgetPanelOutsidePolicy()
        populateWidgetList()
        Toast.makeText(this, R.string.panel_edit_mode_enabled, Toast.LENGTH_SHORT).show()
        // The ball is the add button here, so it must be on screen.
        if (floatBall == null) {
            temporaryFloatBall = true
            showFloatBall(ignoreHidden = true)
        }
        bringFloatBallToFront()
        syncPanelEditToolbar()
        scheduleIdleMode()
    }

    private fun exitPanelEditMode() {
        if (!popupEditMode) return
        // Every edit is written to AppPrefs as it happens; redraw the panel
        // from those saved values before leaving edit mode.
        popupEditMode = false
        popupEditModeKind = PopupEditMode.ALL
        popupEditCellPosition = -1
        popupSelectedItemId = null
        popupMoveAll = false
        editOutsideTapAt = 0L
        PanelEditDialogs.dismissMove()
        applyWidgetPanelOutsidePolicy()
        populateWidgetList()
        Toast.makeText(this, R.string.panel_edit_mode_disabled, Toast.LENGTH_SHORT).show()
        syncPanelEditToolbar()
        // The ball only borrows the screen for the tools; the side panel keeps it hidden.
        if (sidePanelOpen) {
            temporaryFloatBall = false
            if (floatBall != null || idleBarView != null) removeFloatBall()
        }
        scheduleIdleMode()
    }

    /** Restores the widget panel's outside-touch policy after edit mode changes. */
    private fun applyWidgetPanelOutsidePolicy() {
        val dialog = popupDialog ?: return
        val window = dialog.window ?: return
        val outsideMode = outsidePanelMode(OverlaySurface.WIDGETS)
        val blockOutside = popupEditMode ||
            outsideMode == AppPrefs.OUTSIDE_PANEL_CLOSE_FIRST
        window.addFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND
        )
        if (blockOutside) {
            // A focusable, touch-modal panel consumes outside taps before
            // they can reach the app underneath.
            window.clearFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            )
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            )
        }
        dialog.setCanceledOnTouchOutside(
            !popupEditMode &&
                outsideMode != AppPrefs.OUTSIDE_PANEL_CLOSE_ON_BALL
        )
    }

    /** Small floating mode box next to the ball while the panel is being edited. */
    private fun syncPanelEditToolbar() {
        if (popupEditMode && popupDialog?.isShowing == true) {
            showPanelEditToolbar()
            scheduleIdleMode()
        } else {
            removePanelEditToolbar()
            scheduleIdleMode()
        }
    }

    private fun isPanelEditActive(): Boolean =
        popupEditMode && popupDialog?.isShowing == true

    /** True while the ball is only a handle for the side panel tools. */
    private fun sidePanelToolsBallBorrowed(): Boolean =
        sidePanelOpen && popupEditMode

    /**
     * Box width equals the ball; padding, arrow and buttons scale with it so
     * the controls stay a little smaller than the ball.
     */
    private fun panelEditToolbarMetrics(): IntArray {
        val ball = floatBallParams
        val ballSize = ball?.width?.takeIf { it > 0 } ?: dp(AppPrefs.floatBallSize(this))
        val padding = (ballSize / 10).coerceAtLeast(dp(3))
        val buttonSize = (ballSize - padding * 2).coerceAtLeast(dp(28))
        val arrowSize = (buttonSize * 0.4f).toInt().coerceAtLeast(dp(12))
        val spacing = (ballSize / 18).coerceAtLeast(dp(2))
        val glyphSize = (buttonSize * 0.46f).toInt().coerceAtLeast(dp(14))
        return intArrayOf(ballSize, padding, buttonSize, arrowSize, spacing, glyphSize)
    }

    private fun showPanelEditToolbar() {
        if (!popupEditMode || popupDialog?.isShowing != true) {
            removePanelEditToolbar()
            return
        }
        if (popupEditToolbar != null) {
            refreshPanelEditToolbar()
            updatePanelEditToolbarPosition()
            return
        }
        popupEditToolbarAbove = true
        val metrics = panelEditToolbarMetrics()
        val ballSize = metrics[0]
        val padding = metrics[1]
        val buttonSize = metrics[2]
        val arrowSize = metrics[3]
        val spacing = metrics[4]
        val glyphSize = metrics[5]
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(padding, padding, padding, padding)
            background = GradientDrawable().apply {
                setColor(Color.argb(240, 10, 22, 38))
                cornerRadius = ballSize / 2f
                setStroke(dp(1), Color.argb(150, 124, 190, 255))
            }
        }
        val arrow = LucideGlyphView(this, "chevron-up", Color.WHITE).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener { togglePanelEditToolbar() }
        }
        val choices = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        popupEditToolbarButtons.clear()
        popupEditToolbarGlyphs.clear()
        val options = listOf(
            Triple(PopupEditMode.ALL, "pencil", R.string.edit_panel_items),
            Triple(PopupEditMode.DELETE, "x", R.string.remove_panel_item),
            Triple(PopupEditMode.RESIZE, "expand", R.string.resize_panel_item),
            Triple(PopupEditMode.MOVE, "move", R.string.move_panel_item),
            // Under the four tools: the icon tool, then the add button.
            Triple(PopupEditMode.ICON, "image", R.string.panel_icon_tool)
        )
        options.forEachIndexed { index, (mode, glyph, description) ->
            val glyphView = LucideGlyphView(this@FloatBallService, glyph, Color.WHITE)
            val button = FrameLayout(this).apply {
                contentDescription = getString(description)
                isClickable = true
                isFocusable = true
                addView(glyphView, FrameLayout.LayoutParams(glyphSize, glyphSize, Gravity.CENTER))
                setOnClickListener {
                    // In the icon tool the box is already down to this one
                    // button, so a tap on it changes nothing.
                    if (popupEditModeKind == PopupEditMode.ICON &&
                        !popupEditToolbarExpanded
                    ) return@setOnClickListener
                    if (!popupEditToolbarExpanded) {
                        togglePanelEditToolbar()
                        return@setOnClickListener
                    }
                    if (popupEditModeKind != mode) {
                        popupEditModeKind = mode
                        popupMoveAll = false
                        popupSelectedItemId = null
                        PanelEditDialogs.dismissMove()
                        populateWidgetList()
                    }
                    // The icon tool shows only itself and the add button, so
                    // the box folds down to two buttons.
                    popupEditToolbarExpanded = false
                    refreshPanelEditToolbar()
                    updatePanelEditToolbarPosition()
                }
            }
            popupEditToolbarButtons[mode] = button
            popupEditToolbarGlyphs[mode] = glyphView
            choices.addView(button, LinearLayout.LayoutParams(buttonSize, buttonSize).apply {
                if (index > 0) topMargin = spacing
            })
        }
        // The add button always sits below the picked tool, so adding a widget
        // and switching tools stay in one box.
        val addButton = FrameLayout(this).apply {
            contentDescription = getString(R.string.add_panel_item)
            isClickable = true
            isFocusable = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(65, 155, 240))
            }
            addView(
                LucideGlyphView(this@FloatBallService, "plus", Color.WHITE),
                FrameLayout.LayoutParams(glyphSize, glyphSize, Gravity.CENTER)
            )
            setOnClickListener {
                showPopupAddOptions(
                    popupEditCellPosition.takeIf { it >= 0 } ?: firstFreePopupCell()
                )
            }
        }
        val params = WindowManager.LayoutParams(
            ballSize,
            padding * 2 + arrowSize + spacing + buttonSize * 2 + spacing,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        try {
            windowManager.addView(column, params)
        } catch (error: Exception) {
            Log.w(TAG, "Unable to show the panel edit toolbar", error)
            return
        }
        popupEditToolbar = column
        popupEditToolbarParams = params
        popupEditToolbarArrow = arrow
        popupEditToolbarChoices = choices
        popupEditToolbarAdd = addButton
        refreshPanelEditToolbar()
        updatePanelEditToolbarPosition()
    }

    private fun togglePanelEditToolbar() {
        if (!popupEditMode || popupDialog?.isShowing != true) return
        // Opening the box again leaves the icon tool, so the four edit tools
        // are reachable and the icon button is never a dead end.
        if (!popupEditToolbarExpanded && popupEditModeKind == PopupEditMode.ICON) {
            popupEditModeKind = PopupEditMode.ALL
            popupSelectedItemId = null
            populateWidgetList()
        }
        popupEditToolbarExpanded = !popupEditToolbarExpanded
        refreshPanelEditToolbar()
        updatePanelEditToolbarPosition()
    }

    /** Collapsed shows only the active tool; expanded stacks all tools. */
    private fun refreshPanelEditToolbar() {
        val column = popupEditToolbar as? LinearLayout ?: return
        val arrow = popupEditToolbarArrow ?: return
        val choices = popupEditToolbarChoices ?: return
        if (popupEditToolbarButtons.isEmpty()) return
        val metrics = panelEditToolbarMetrics()
        val ballSize = metrics[0]
        val padding = metrics[1]
        val buttonSize = metrics[2]
        val arrowSize = metrics[3]
        val spacing = metrics[4]
        val glyphSize = metrics[5]
        column.setPadding(padding, padding, padding, padding)
        column.background = GradientDrawable().apply {
            setColor(Color.argb(240, 10, 22, 38))
            cornerRadius = ballSize / 2f
            setStroke(dp(1), Color.argb(150, 124, 190, 255))
        }
        // ICON keeps one tool only: tapping a tile then asks for its icon.
        val iconTool = popupEditModeKind == PopupEditMode.ICON
        popupEditToolbarButtons.entries.forEachIndexed { index, (mode, button) ->
            val selected = mode == popupEditModeKind
            val visible = if (iconTool) {
                mode == PopupEditMode.ICON
            } else {
                popupEditToolbarExpanded || selected
            }
            button.visibility = if (visible) View.VISIBLE else View.GONE
            button.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(
                    if (selected) Color.rgb(78, 150, 232)
                    else Color.argb(52, 224, 236, 255)
                )
                if (!selected) setStroke(dp(1), Color.argb(90, 124, 190, 255))
            }
            val lp = button.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(buttonSize, buttonSize)
            lp.width = buttonSize
            lp.height = buttonSize
            lp.topMargin = if (index > 0) spacing else 0
            button.layoutParams = lp
            popupEditToolbarGlyphs[mode]?.layoutParams =
                FrameLayout.LayoutParams(glyphSize, glyphSize, Gravity.CENTER)
        }
        val above = popupEditToolbarAbove
        arrow.setIconName(if (above) "chevron-up" else "chevron-down")
        arrow.contentDescription = getString(
            if (popupEditToolbarExpanded) R.string.panel_edit_toolbar_collapse
            else R.string.panel_edit_toolbar_expand
        )
        column.removeAllViews()
        val addButton = popupEditToolbarAdd
        val addParams = LinearLayout.LayoutParams(buttonSize, buttonSize).apply {
            topMargin = spacing
        }
        if (above) {
            column.addView(arrow, LinearLayout.LayoutParams(arrowSize, arrowSize))
            column.addView(choices, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = spacing })
            if (addButton != null) column.addView(addButton, addParams)
        } else {
            column.addView(choices, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            if (addButton != null) column.addView(addButton, addParams)
            column.addView(arrow, LinearLayout.LayoutParams(arrowSize, arrowSize).apply {
                topMargin = spacing
            })
        }
        val choiceCount = if (iconTool) 1 else popupEditToolbarButtons.size
        val choicesHeight = if (popupEditToolbarExpanded && !iconTool) {
            buttonSize * choiceCount + spacing * (choiceCount - 1).coerceAtLeast(0)
        } else {
            buttonSize
        }
        // The add button keeps its own row under the tool buttons.
        val addHeight = if (addButton != null) buttonSize + spacing else 0
        val params = popupEditToolbarParams ?: return
        params.width = ballSize
        params.height = padding * 2 + arrowSize + spacing + choicesHeight + addHeight
        try {
            windowManager.updateViewLayout(column, params)
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Panel edit toolbar was removed while resizing", error)
        }
    }

    /** Keeps the box glued above the ball; flips below it when the ball is at the top. */
    private fun updatePanelEditToolbarPosition() {
        val bar = popupEditToolbar ?: return
        val params = popupEditToolbarParams ?: return
        val ball = floatBallParams
        if (ball == null) {
            removePanelEditToolbar()
            return
        }
        val metrics = resources.displayMetrics
        val ballSize = ball.width.takeIf { it > 0 } ?: dp(AppPrefs.floatBallSize(this))
        var changed = false
        if (params.width != ballSize) {
            refreshPanelEditToolbar()
            changed = true
        }
        val barWidth = params.width.takeIf { it > 0 } ?: ballSize
        val barHeight = params.height.takeIf { it > 0 } ?: dp(72)
        val gap = dp(8)
        if (sidePanelToolsBallBorrowed()) {
            // Side panel edit: the box stands beside the ball, inside the free
            // half of the screen, so the docked panel never covers it.
            val sideX = if (AppPrefs.sidePanelEdge(this) == EDGE_SIDE_LEFT) {
                ball.x - barWidth - gap
            } else {
                ball.x + ballSize + gap
            }.coerceIn(0, (metrics.widthPixels - barWidth).coerceAtLeast(0))
            val sideY = (ball.y + ballSize / 2 - barHeight / 2).coerceIn(
                safeTop(),
                (metrics.heightPixels - barHeight).coerceAtLeast(safeTop())
            )
            if (params.x != sideX || params.y != sideY) {
                params.x = sideX
                params.y = sideY
                changed = true
            }
            if (changed) {
                try {
                    windowManager.updateViewLayout(bar, params)
                } catch (error: IllegalArgumentException) {
                    Log.w(TAG, "Panel edit toolbar was removed while moving", error)
                }
            }
            return
        }
        val centerX = ball.x + ballSize / 2
        val x = (centerX - barWidth / 2)
            .coerceIn(0, (metrics.widthPixels - barWidth).coerceAtLeast(0))
        val above = ball.y - gap - barHeight >= safeTop()
        if (above != popupEditToolbarAbove) {
            popupEditToolbarAbove = above
            refreshPanelEditToolbar()
            changed = true
        }
        val y = if (above) {
            ball.y - gap - barHeight
        } else {
            (ball.y + ballSize + gap)
                .coerceAtMost((metrics.heightPixels - barHeight).coerceAtLeast(0))
        }
        if (params.x != x || params.y != y) {
            params.x = x
            params.y = y
            changed = true
        }
        if (changed) {
            try {
                windowManager.updateViewLayout(bar, params)
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Panel edit toolbar was removed while moving", error)
            }
        }
    }

    private fun removePanelEditToolbar() {
        val bar = popupEditToolbar ?: return
        popupEditToolbar = null
        popupEditToolbarParams = null
        popupEditToolbarArrow = null
        popupEditToolbarChoices = null
        popupEditToolbarAdd = null
        popupEditToolbarButtons.clear()
        popupEditToolbarGlyphs.clear()
        try {
            windowManager.removeView(bar)
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Panel edit toolbar was already removed", error)
        }
    }

    // ------------------------------------------------- recording quick controls

    /** Shows the ball and its two-button box when a recording starts. */
    private fun enterRecordingControls(paused: Boolean) {
        recordingControlsVisible = true
        recordingPaused = paused
        recordingToolbarHidden = false
        if (floatBall == null) showFloatBall(ignoreHidden = true)
        showRecordingToolbar()
        scheduleIdleMode()
    }

    /** Gives the ball back to the user's settings when the recording ends. */
    private fun exitRecordingControls() {
        recordingControlsVisible = false
        recordingPaused = false
        recordingToolbarHidden = false
        removeRecordingToolbar()
        if (!AppPrefs.floatBallEnabled(this) && floatBall != null) removeFloatBall()
    }

    /**
     * Two-button box above the ball. It uses the same sizes, colours and rounded
     * shape as the panel edit box, with no expand arrow because there are only
     * two tools.
     */
    private fun showRecordingToolbar() {
        if (!recordingControlsVisible) return
        if (recordingToolbar != null) {
            updateRecordingPauseState()
            updateRecordingToolbarPosition()
            applyRecordingToolbarVisibility()
            return
        }
        val metrics = panelEditToolbarMetrics()
        val ballSize = metrics[0]
        val padding = metrics[1]
        val buttonSize = metrics[2]
        val spacing = metrics[4]
        val glyphSize = metrics[5]
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(padding, padding, padding, padding)
            background = GradientDrawable().apply {
                setColor(Color.argb(240, 10, 22, 38))
                cornerRadius = ballSize / 2f
                setStroke(dp(1), Color.argb(150, 124, 190, 255))
            }
        }
        val pauseGlyph = LucideGlyphView(this, "pause", Color.WHITE)
        val pauseButton = FrameLayout(this).apply {
            background = recordingButtonBackground()
            isClickable = true
            isFocusable = true
            addView(
                pauseGlyph,
                FrameLayout.LayoutParams(glyphSize, glyphSize, Gravity.CENTER)
            )
            setOnClickListener {
                ActionDispatcher.performHapticFeedback(this@FloatBallService)
                toggleRecordingPause()
            }
        }
        column.addView(pauseButton, LinearLayout.LayoutParams(buttonSize, buttonSize))
        val stopButton = FrameLayout(this).apply {
            contentDescription = getString(R.string.recording_stop)
            background = recordingButtonBackground()
            isClickable = true
            isFocusable = true
            addView(
                LucideGlyphView(this@FloatBallService, "square", Color.rgb(255, 122, 122)),
                FrameLayout.LayoutParams(glyphSize, glyphSize, Gravity.CENTER)
            )
            setOnClickListener {
                ActionDispatcher.performHapticFeedback(this@FloatBallService)
                stopRecordingFromControls()
            }
        }
        column.addView(
            stopButton,
            LinearLayout.LayoutParams(buttonSize, buttonSize).apply { topMargin = spacing }
        )
        val params = WindowManager.LayoutParams(
            ballSize,
            padding * 2 + buttonSize * 2 + spacing,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        try {
            windowManager.addView(column, params)
        } catch (error: Exception) {
            Log.w(TAG, "Unable to show the recording controls", error)
            return
        }
        recordingToolbar = column
        recordingToolbarParams = params
        recordingPauseButton = pauseButton
        recordingPauseGlyph = pauseGlyph
        updateRecordingPauseState()
        updateRecordingToolbarPosition()
    }

    private fun recordingButtonBackground(): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.argb(52, 224, 236, 255))
        setStroke(dp(1), Color.argb(90, 124, 190, 255))
    }

    /** Pause and resume share one button; its glyph and label follow the state. */
    private fun updateRecordingPauseState() {
        val glyph = recordingPauseGlyph ?: return
        val label = getString(
            if (recordingPaused) R.string.recording_resume else R.string.recording_pause
        )
        glyph.setIconName(if (recordingPaused) "play" else "pause")
        recordingPauseButton?.contentDescription = label
    }

    /** Keeps the box just above the ball, or below it near the top of the screen. */
    private fun updateRecordingToolbarPosition() {
        val bar = recordingToolbar ?: return
        val params = recordingToolbarParams ?: return
        val ball = floatBallParams ?: return
        val metrics = resources.displayMetrics
        val ballSize = ball.width.takeIf { it > 0 } ?: dp(AppPrefs.floatBallSize(this))
        val barWidth = params.width.takeIf { it > 0 } ?: ballSize
        val barHeight = params.height.takeIf { it > 0 } ?: dp(72)
        val gap = dp(8)
        val x = (ball.x + ballSize / 2 - barWidth / 2)
            .coerceIn(0, (metrics.widthPixels - barWidth).coerceAtLeast(0))
        val above = ball.y - gap - barHeight
        val y = if (above >= safeTop()) {
            above
        } else {
            (ball.y + ballSize + gap)
                .coerceAtMost((metrics.heightPixels - barHeight).coerceAtLeast(0))
        }
        if (params.x == x && params.y == y) return
        params.x = x
        params.y = y
        try {
            windowManager.updateViewLayout(bar, params)
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Recording controls were removed while moving", error)
        }
    }

    /** Hides or shows the window itself; a view flag would not hide its window. */
    private fun applyRecordingToolbarVisibility() {
        val bar = recordingToolbar ?: return
        val params = recordingToolbarParams ?: return
        params.alpha = if (recordingToolbarHidden) 0f else 1f
        params.flags = if (recordingToolbarHidden) {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        }
        try {
            windowManager.updateViewLayout(bar, params)
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Recording controls were removed while hiding", error)
        }
    }

    private fun toggleRecordingToolbar() {
        if (!recordingControlsVisible) return
        if (recordingToolbar == null) {
            recordingToolbarHidden = false
            showRecordingToolbar()
            return
        }
        recordingToolbarHidden = !recordingToolbarHidden
        applyRecordingToolbarVisibility()
        updateRecordingToolbarPosition()
    }

    /** Asks the recording service to pause or resume; the service sends the state back. */
    private fun toggleRecordingPause() {
        startService(
            Intent(this, BackgroundRecordingService::class.java)
                .setAction(BackgroundRecordingService.ACTION_TOGGLE_PAUSE)
        )
    }

    private fun stopRecordingFromControls() {
        startService(
            Intent(this, BackgroundRecordingService::class.java)
                .setAction(BackgroundRecordingService.ACTION_STOP)
        )
    }

    private fun removeRecordingToolbar() {
        val bar = recordingToolbar
        if (bar != null) {
            try {
                windowManager.removeView(bar)
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Recording controls were already removed", error)
            }
        }
        recordingToolbar = null
        recordingToolbarParams = null
        recordingPauseButton = null
        recordingPauseGlyph = null
    }

    /** Half-transparent black block with a soft white outline for the picked empty cell. */
    private fun editCellBackground(): GradientDrawable = GradientDrawable().apply {
        setColor(Color.argb(128, 0, 0, 0))
        cornerRadius = dp(8).toFloat()
        setStroke(dp(2), Color.argb(128, 255, 255, 255))
    }

    private fun applyEditCellHighlight() {
        popupBlankCells.forEach { (position, view) ->
            view.background = if (popupEditMode && position == popupEditCellPosition) {
                editCellBackground()
            } else {
                null
            }
        }
    }

    /** Picks an empty cell as the target for the next added item. */
    private fun selectPopupEditCell(position: Int) {
        if (!popupEditMode) return
        popupEditCellPosition = position
        popupSelectedItemId = null
        popupMoveAll = false
        PanelEditDialogs.dismissMove()
        applyEditCellHighlight()
        refreshPopupItemControls()
    }

    /** A tap on an existing item picks it; a picked empty cell is dropped. */
    private fun onPopupItemTapped(item: PanelItem) {
        if (!popupEditMode) return
        if (popupEditCellPosition >= 0) {
            popupEditCellPosition = -1
            applyEditCellHighlight()
        }
        popupMoveAll = false
        if (popupEditModeKind != PopupEditMode.MOVE) PanelEditDialogs.dismissMove()
        popupSelectedItemId = item.id
        refreshPopupItemControls()
    }

    private fun refreshPopupItemControls() {
        popupItemHolders.forEach { (id, holder) ->
            val item = popupItemData[id] ?: return@forEach
            applyPopupItemControls(holder, item)
        }
    }

    /**
     * Mode-only edits show every matching handle. The default pencil mode shows
     * the handles only on the picked item.
     */
    private fun applyPopupItemControls(itemView: FrameLayout, item: PanelItem) {
        itemView.findViewWithTag<View>("popup_remove")?.let { itemView.removeView(it) }
        itemView.findViewWithTag<View>("popup_resize")?.let { itemView.removeView(it) }
        itemView.findViewWithTag<View>("popup_move")?.let { itemView.removeView(it) }
        itemView.findViewWithTag<View>("popup_icon")?.let { itemView.removeView(it) }
        val mode = popupEditModeKind
        val selected = item.id == popupSelectedItemId
        // The icon tool hides the three corner handles; the picked tile shows
        // the icon button where the remove handle sits on a normal edit.
        val iconTool = mode == PopupEditMode.ICON
        val modeOnly = mode != PopupEditMode.ALL && !iconTool
        val showRemove = !iconTool &&
            (mode == PopupEditMode.DELETE || (mode == PopupEditMode.ALL && selected))
        val showResize = !iconTool &&
            (mode == PopupEditMode.RESIZE || (mode == PopupEditMode.ALL && selected))
        val showMove = !iconTool && (mode == PopupEditMode.MOVE ||
            (mode == PopupEditMode.ALL && (selected || popupMoveAll)))
        // The picked item (and the whole grid while swapping the move target)
        // draws above its neighbours so the handles are never covered. The lift
        // goes on the grid slot, not only the item inside it.
        val lift = when {
            selected -> dp(14).toFloat()
            showMove || popupMoveAll -> dp(8).toFloat()
            else -> 0f
        }
        itemView.elevation = lift
        (itemView.parent as? View)?.elevation = lift
        if (showRemove) {
            itemView.addView(popupItemControl(PopupIcon.CLOSE, R.string.remove_panel_item) {
                removePopupItem(item)
            }.apply { tag = "popup_remove" }, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.TOP or Gravity.END))
        }
        if (showResize) {
            val handle = popupItemControl(PopupIcon.RESIZE, R.string.resize_panel_item) {
                showPopupItemSizeDialog(item)
            }.apply {
                tag = "popup_resize"
            }
            itemView.addView(handle, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.BOTTOM or Gravity.END))
        }
        if (showMove) {
            val moveHandle = popupItemControl(PopupIcon.MOVE, R.string.move_panel_item) {
                onPopupMoveTap(item)
            }.apply {
                tag = "popup_move"
            }
            itemView.addView(
                moveHandle,
                FrameLayout.LayoutParams(dp(34), dp(34), Gravity.BOTTOM or Gravity.START)
            )
        }
        // A widget brings its own picture, so only apps, shortcuts and actions
        // get the icon handle.
        if (iconTool && selected && item.type != PanelItemType.WIDGET) {
            itemView.addView(
                popupIconEditControl {
                    if (!openItemIconOverride(item)) {
                        Toast.makeText(
                            this,
                            R.string.panel_item_launch_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }.apply { tag = "popup_icon" },
                FrameLayout.LayoutParams(dp(30), dp(30), Gravity.TOP or Gravity.END)
            )
        }
        itemView.foreground = if (selected || modeOnly) {
            GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = dp(12).toFloat()
                setStroke(dp(2), Color.rgb(125, 188, 255))
            }
        } else {
            null
        }
    }

    /** Corner handle of the icon tool: opens the icon and name sheet. */
    private fun popupIconEditControl(action: () -> Unit): View = FrameLayout(this).apply {
        background = roundedBackground(Color.argb(210, 7, 18, 33), dp(10))
        elevation = dp(8).toFloat()
        isClickable = true
        isFocusable = true
        contentDescription = getString(R.string.panel_icon_tool)
        addView(
            LucideGlyphView(this@FloatBallService, "image", Color.WHITE),
            FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        )
        setOnClickListener { action() }
    }

    /**
     * Move handle: in pencil mode the first tap shows every move handle so the
     * target can be swapped; a second tap on the picked item closes the box.
     */
    private fun onPopupMoveTap(item: PanelItem) {
        if (popupEditModeKind != PopupEditMode.ALL) {
            openPopupMoveDialog(item)
            return
        }
        if (!popupMoveAll) {
            popupMoveAll = true
            popupSelectedItemId = item.id
            refreshPopupItemControls()
            openPopupMoveDialog(item)
            return
        }
        if (item.id == popupSelectedItemId && PanelEditDialogs.isMoveShowing()) {
            // Closing the move box returns to the plain pencil mode.
            PanelEditDialogs.dismissMove()
            popupMoveAll = false
            refreshPopupItemControls()
            return
        }
        popupSelectedItemId = item.id
        refreshPopupItemControls()
        openPopupMoveDialog(item)
    }

    private fun openPopupMoveDialog(item: PanelItem) {
        PanelEditDialogs.showMove(this, item.label) { dx, dy ->
            movePopupItemBy(item, dx, dy)
        }
    }

    private fun popupItemControl(icon: PopupIcon, description: Int, action: () -> Unit): View =
        FrameLayout(this).apply {
            background = roundedBackground(Color.argb(210, 7, 18, 33), dp(10))
            elevation = dp(8).toFloat()
            isClickable = true
            isFocusable = true
            contentDescription = getString(description)
            addView(PopupIconView(this@FloatBallService, icon).apply {
                setIconColor(Color.WHITE)
            }, FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER))
            setOnClickListener { action() }
        }

    private fun removePopupItem(item: PanelItem) {
        val landscape = usesLandscapeLayout()
        val page = selectedPopupPage()
        AppPrefs.removePanelItem(this, landscape, page.id, item.id, sidePanelOpen)
        populateWidgetList()
        val root = popup as? FrameLayout ?: return
        PanelEditDialogs.showUndoNotice(
            root,
            getString(R.string.panel_item_removed),
            onUndo = {
                val restored = AppPrefs.restorePanelItem(this, landscape, page.id, item, sidePanelOpen)
                if (restored) populateWidgetList()
                restored
            },
            onExpire = {
                if (item.type == PanelItemType.WIDGET) {
                    val id = item.value.toIntOrNull()
                    val usedIds = AppPrefs.widgetIds(this, false) + AppPrefs.widgetIds(this, true)
                    if (id != null && id.toString() !in usedIds) widgetHost.deleteAppWidgetId(id)
                }
            }
        )
    }

    private fun showPopupItemSizeDialog(item: PanelItem) {
        val page = selectedPopupPage()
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
            AppPrefs.updatePanel(
                this,
                usesLandscapeLayout(),
                page.copy(items = items),
                sidePanelOpen
            )
            populateWidgetList()
            true
        }
    }

    private fun movePopupItemBy(item: PanelItem, dx: Float, dy: Float) {
        when (AppPrefs.movePanelItem(
            this,
            usesLandscapeLayout(),
            selectedPopupPage().id,
            item.id,
            dx,
            dy,
            sidePanelOpen
        )) {
            PanelMoveResult.MOVED -> populateWidgetList()
            PanelMoveResult.BLOCKED ->
                Toast.makeText(this, R.string.panel_move_blocked, Toast.LENGTH_SHORT).show()
            PanelMoveResult.UNCHANGED -> Unit
        }
    }

    private fun selectedPopupPage(): WidgetPanelPage {
        val landscape = usesLandscapeLayout()
        val pages = AppPrefs.panelPages(this, landscape, sidePanelOpen)
        return pages.firstOrNull {
            it.id == AppPrefs.currentPanelId(this, landscape, sidePanelOpen)
        } ?: pages.first()
    }

    /** First free grid cell, preferring one with room for a second column. */
    private fun firstFreePopupCell(): Int {
        val page = selectedPopupPage()
        val columns = page.columns.coerceIn(2, 20)
        val rows = maxOf(
            page.rows.coerceIn(1, 30),
            page.items.maxOfOrNull { item ->
                (item.position.coerceAtLeast(0) / columns) +
                    ceil(item.offsetY.coerceIn(0f, 0.95f) + item.spanY).toInt() +
                    AppPrefs.labelRows(this, item.type)
            } ?: 1
        ).coerceIn(1, 30)
        val occupied = page.items.flatMap { item ->
            val position = item.position.coerceAtLeast(0)
            val row = position / columns
            val column = position % columns
            val nameRow = AppPrefs.labelRows(this, item.type)
            (0 until (item.occupiedRows + nameRow).coerceAtMost(rows)).flatMap { dy ->
                (0 until item.occupiedColumns.coerceAtMost(columns - column)).map { dx ->
                    (row + dy) * columns + column + dx
                }
            }
        }.toSet()
        var fallback = -1
        for (position in 0 until columns * rows) {
            if (position in occupied) continue
            if (fallback < 0) fallback = position
            val column = position % columns
            if (column + 1 < columns && position + 1 !in occupied) return position
        }
        return fallback.coerceAtLeast(0)
    }

    /**
     * Long press on an empty cell puts the pencil of the edit mode in the
     * middle of that cell. Tapping it opens the panel tools with the cell
     * already picked.
     */
    private fun showInlineEditButton(cell: View, position: Int) {
        popupAddButton?.let { (it.parent as? ViewGroup)?.removeView(it) }
        popupAddButton = null
        showHoldToolbar(
            cell,
            listOf(HoldToolbarButton("pencil", getString(R.string.edit_panel_items)) {
                enterPanelEditMode(position)
            }),
            insideAnchor = true
        )
    }

    /** One round button of the hold toolbox. */
    private class HoldToolbarButton(
        val glyph: String,
        val description: String,
        val action: () -> Unit
    )

    private fun dismissHoldToolbar() {
        holdToolbarOverlay?.let { overlay ->
            (overlay.parent as? ViewGroup)?.removeView(overlay)
        }
        holdToolbarOverlay = null
    }

    /**
     * Buttons for one held app, shortcut or widget: the pencil always, the
     * icon editor for apps and shortcuts, and the window button for apps.
     */
    private fun showItemHoldToolbar(anchor: View, item: PanelItem) {
        val buttons = mutableListOf<HoldToolbarButton>()
        // The expansion panel has no edit mode, so it only gets the icon button.
        if (popupItemScope != PANEL_SCOPE_EXPANSION) {
            buttons += HoldToolbarButton("pencil", getString(R.string.edit_panel_items)) {
                enterPanelEditMode(item.position)
                popupSelectedItemId = item.id
                refreshPopupItemControls()
            }
        }
        // The widget and side panels change a tile from the edit tools (the
        // icon tool), so this box no longer carries an icon button there. The
        // expansion panel has no edit mode, so it keeps one.
        if (popupItemScope == PANEL_SCOPE_EXPANSION &&
            (item.type == PanelItemType.APP || item.type == PanelItemType.SHORTCUT ||
                item.type == PanelItemType.ACTION)
        ) {
            buttons += HoldToolbarButton("image", getString(R.string.panel_icon_tool)) {
                if (!openItemIconOverride(item)) {
                    Toast.makeText(this, R.string.panel_item_launch_failed, Toast.LENGTH_SHORT)
                        .show()
                }
            }
        }
        // The window button opens the same window type a long press would, so
        // its icon always matches the current freeform policy.
        if (item.type == PanelItemType.APP && AppPrefs.freeformApps(this)) {
            val floating = FloatingApps.shouldUseFreeform(this, longPress = true)
            buttons += HoldToolbarButton(
                if (floating) "app-window" else "fullscreen",
                if (floating) "Mở trong cửa sổ nổi" else "Mở toàn màn hình"
            ) {
                launchPanelItem(item, longPress = true)
                scheduleCloseAfterTap()
            }
        }
        showHoldToolbar(anchor, buttons)
    }

    /** Opens the small icon + name sheet on one tile; true when it started. */
    private fun openItemIconOverride(item: PanelItem): Boolean = try {
        val intent = Intent(this, ItemIconActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(ItemIconActivity.EXTRA_SCOPE, popupItemScope)
            .putExtra(ItemIconActivity.EXTRA_LANDSCAPE, usesLandscapeLayout())
            .putExtra(ItemIconActivity.EXTRA_SIDE_PANEL, sidePanelOpen)
            .putExtra(ItemIconActivity.EXTRA_TYPE, item.type)
            .putExtra(ItemIconActivity.EXTRA_VALUE, item.value)
            .putExtra(ItemIconActivity.EXTRA_LABEL, item.label)
            .putExtra(ItemIconActivity.EXTRA_EXPANSION_SLOT, popupExpansionSlot)
        popupPageId?.let { intent.putExtra(ItemIconActivity.EXTRA_PANEL_ID, it) }
        if (popupExpansionSlot < 0) {
            intent.putExtra(ItemIconActivity.EXTRA_INSTANCE_ID, item.instanceId)
        }
        // The sheet is a dialog window; the panel steps aside so it is not covered.
        if (popupDialog?.isShowing == true) {
            popupTemporarilyHidden = true
            screenBlurBackdrop?.detach()
            screenBlurBackdrop = null
            screenBlurBackdropPanel = null
            popupDialog?.hide()
            dismissHoldToolbar()
        }
        startActivity(intent)
        true
    } catch (error: Exception) {
        Log.w(TAG, "Unable to open the icon editor", error)
        false
    }

    /**
     * A widget keeps its own taps, so the long-press watch rides on every view
     * inside it. It never eats a normal tap, and it swallows the release that
     * ends a long press so the widget does not also fire.
     */
    private fun attachHoldWatch(root: View, anchor: View, item: PanelItem) {
        var fired = false
        var downX = 0f
        var downY = 0f
        val fire = Runnable {
            fired = true
            showItemHoldToolbar(anchor, item)
        }
        val listener = View.OnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    fired = false
                    downX = event.x
                    downY = event.y
                    handler.postDelayed(fire, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!fired && (kotlin.math.abs(event.x - downX) > dp(12) ||
                            kotlin.math.abs(event.y - downY) > dp(12))
                    ) {
                        handler.removeCallbacks(fire)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(fire)
            }
            if (fired) return@OnTouchListener true
            panelSwipeListener.onTouch(view, event)
            false
        }
        fun watch(view: View) {
            view.setOnTouchListener(listener)
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) watch(view.getChildAt(index))
            }
        }
        watch(root)
    }

    /**
     * Horizontal row of round buttons centred above [anchor] (inside it when
     * [insideAnchor] is set). A tap anywhere else closes the row and stops
     * there, so the item under the finger does not also launch.
     */
    private fun showHoldToolbar(
        anchor: View,
        buttons: List<HoldToolbarButton>,
        insideAnchor: Boolean = false
    ) {
        val root = popup as? FrameLayout ?: return
        if (buttons.isEmpty() || !anchor.isAttachedToWindow) return
        dismissHoldToolbar()
        val rootLocation = IntArray(2)
        val anchorLocation = IntArray(2)
        root.getLocationOnScreen(rootLocation)
        anchor.getLocationOnScreen(anchorLocation)
        val buttonSize = dp(40)
        val gap = dp(4)
        val pad = dp(6)
        val barWidth = pad * 2 + buttons.size * buttonSize + (buttons.size - 1) * gap
        val barHeight = pad * 2 + buttonSize
        val anchorLeft = anchorLocation[0] - rootLocation[0] - root.paddingLeft
        val anchorTop = anchorLocation[1] - rootLocation[1] - root.paddingTop
        val centerX = anchorLeft + anchor.width / 2
        val contentWidth = (root.width - root.paddingLeft - root.paddingRight).coerceAtLeast(0)
        val contentHeight = (root.height - root.paddingTop - root.paddingBottom).coerceAtLeast(0)
        val left = (centerX - barWidth / 2).coerceIn(0, (contentWidth - barWidth).coerceAtLeast(0))
        val top = if (insideAnchor) {
            (anchorTop + (anchor.height - barHeight) / 2)
                .coerceIn(0, (contentHeight - barHeight).coerceAtLeast(0))
        } else {
            val above = anchorTop - barHeight - dp(6)
            if (above >= 0) above else (anchorTop + anchor.height + dp(6))
                .coerceIn(0, (contentHeight - barHeight).coerceAtLeast(0))
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(pad, pad, pad, pad)
            background = roundedBackground(Color.argb(235, 9, 20, 34), dp(24))
            elevation = dp(16).toFloat()
        }
        buttons.forEachIndexed { index, button ->
            val cell = FrameLayout(this).apply {
                background = roundedBackground(Color.argb(48, 255, 255, 255), dp(20))
                isClickable = true
                isFocusable = true
                contentDescription = button.description
                addView(
                    LucideGlyphView(this@FloatBallService, button.glyph, Color.WHITE),
                    FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                )
                setOnClickListener {
                    dismissHoldToolbar()
                    button.action()
                }
            }
            bar.addView(cell, LinearLayout.LayoutParams(buttonSize, buttonSize).apply {
                if (index > 0) marginStart = gap
            })
        }
        val scrim = FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener { dismissHoldToolbar() }
        }
        val container = FrameLayout(this)
        container.addView(scrim, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        container.addView(bar, FrameLayout.LayoutParams(barWidth, barHeight).apply {
            leftMargin = left
            topMargin = top
        })
        holdToolbarOverlay = container
        root.addView(container, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
    }

    private fun showPopupAddOptions(position: Int) {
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
                "Biểu tượng ứng dụng trong bảng",
                glyph = "app-window"
            ),
            GlassDialogs.Item(
                PanelItemType.SHORTCUT,
                getString(R.string.choose_shortcut),
                "Lối tắt mở nhanh hành động hoặc ứng dụng",
                glyph = "arrow-up-right"
            )
        )
        GlassDialogs.showOverlay(
            this,
            getString(R.string.add_panel_item),
            items,
            "Chọn loại mục để thêm vào bảng",
            overlayWindowType()
        ) { item -> openWidgetPicker(item.id, position) }
    }


    private fun createPanelShortcut(
        item: PanelItem,
        touchObserver: ((View, MotionEvent) -> Boolean)? = null,
        tileWidthDp: Int = selectedCellWidth() - 6,
        tileHeightDp: Int = selectedRowHeight() - 6
    ): View {
        // Shortcut artwork already ships its own card/background, so it gets
        // to fill the cell like a launcher shortcut; app icons keep their
        // breathing room.
        val pad = if (item.type == PanelItemType.SHORTCUT) 2 else 6
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
        }
        // The icon grows with the slot: a 2x3 slot gets a 2x2 icon, a 1x1 slot a 1x1 icon.
        val iconDp = (minOf(tileWidthDp, tileHeightDp) - pad * 2).coerceIn(18, 320)
        val iconSize = dp(iconDp)
        // An action keeps its glyph unless a real picture or pack icon was chosen.
        val plate = IconPacks.plateColorOf(item.iconOverride)
        if (item.type == PanelItemType.ACTION && !hasArtworkOverride(item.iconOverride)) {
            if (plate != null) {
                // The tile has its own plate: the glyph turns white or black to
                // stay readable on every plate colour.
                cell.addView(ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    val radius = IconPacks.radiusOf(item.iconOverride)
                    val plated = IconPacks.actionPlateBitmap(
                        this@FloatBallService,
                        item.value,
                        plate,
                        radius,
                        iconSize,
                        IconPacks.glyphTintOf(item.iconOverride)
                    )
                    // The pack frame still applies over the plate, as in the editor.
                    setImageBitmap(
                        IconPacks.styleBitmap(
                            this@FloatBallService,
                            plated,
                            radius,
                            IconPacks.packStyledOf(item.iconOverride),
                            iconSize
                        )
                    )
                })
            } else {
                cell.addView(ActionGlyphView(this, item.value, GlassUi.ACCENT), LinearLayout.LayoutParams(iconSize, iconSize))
            }
        } else {
            cell.addView(ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(panelItemIconDrawable(item, iconSize))
            })
        }
        cell.setOnClickListener {
            launchPanelItem(item)
            scheduleCloseAfterTap()
        }
        // Long press shows the hold toolbox. When that is off, panels that ask
        // for it keep the "…, long-press freeform/fullscreen" launch policy.
        cell.setOnLongClickListener {
            when {
                AppPrefs.holdToolbox(this@FloatBallService) && !popupEditMode && popup != null -> {
                    showItemHoldToolbar(cell, item)
                    true
                }
                (item.type == PanelItemType.APP || item.type == PanelItemType.SHORTCUT) &&
                    FloatingApps.longPressLaunchEnabled(this) -> {
                    launchPanelItem(item, longPress = true)
                    scheduleCloseAfterTap()
                    true
                }
                else -> false
            }
        }
        cell.setOnTouchListener { view, event ->
            if (touchObserver?.invoke(view, event) == true) return@setOnTouchListener true
            panelSwipeListener.onTouch(view, event)
            false
        }
        return cell
    }

    private fun hasArtworkOverride(override: String?): Boolean =
        override != null && (override.startsWith("IMG|") || override.startsWith("PACK|"))

    private fun panelItemIconDrawable(item: PanelItem, sizePx: Int): Drawable {
        return try {
            val icon = when (item.type) {
                PanelItemType.APP -> ComponentName.unflattenFromString(item.value)
                    ?.let { packageManager.getActivityIcon(it) }
                PanelItemType.SHORTCUT -> LauncherShortcut.shortcutIcon(this, item.value)
                else -> null
            }
            val fallback = icon ?: packageManager.getDefaultActivityIcon()
            IconPacks.resolvePanel(
                this,
                popupItemScope,
                item.iconOverride,
                item.type,
                item.value,
                fallback,
                sizePx
            ) ?: fallback
        } catch (error: Exception) {
            Log.w(TAG, "Unable to load panel item icon", error)
            packageManager.getDefaultActivityIcon()
        }
    }


    private fun launchPanelItem(item: PanelItem, longPress: Boolean = false) {
        try {
            if (item.type == PanelItemType.ACTION) {
                ActionDispatcher.dispatch(this, item.value)
                return
            }
            if (item.type == PanelItemType.APP) {
                val component = ComponentName.unflattenFromString(item.value)
                    ?: throw IllegalArgumentException("Invalid app component")
                FloatingApps.open(this, component, longPress, launchTriggerPoint())
                return
            }
            if (item.type == PanelItemType.SHORTCUT &&
                LauncherShortcut.isLauncherShortcut(item.value)
            ) {
                if (FloatingApps.openPanelShortcut(
                        this,
                        item.value,
                        longPress,
                        launchTriggerPoint()
                    )
                ) return
                if (!LauncherShortcut.launch(this, item.value)) {
                    // Assistant/launcher role was revoked: open the owning app.
                    val packageName = LauncherShortcut.decode(item.value)?.first
                    val fallback = packageName?.let { packageManager.getLaunchIntentForPackage(it) }
                        ?: throw IllegalArgumentException("Shortcut host unavailable")
                    startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    Toast.makeText(
                        this,
                        R.string.shortcut_launch_fallback_hint,
                        Toast.LENGTH_LONG
                    ).show()
                }
                return
            }
            val intent = when (item.type) {
                PanelItemType.SHORTCUT -> Intent.parseUri(item.value, 0).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                else -> return
            }
            if (FloatingApps.openPanelShortcut(this, item.value, longPress, launchTriggerPoint())) return
            startActivity(intent)
        } catch (error: Exception) {
            Log.e(TAG, "Unable to launch panel item", error)
            Toast.makeText(
                this,
                if (item.type == PanelItemType.SHORTCUT) {
                    R.string.shortcut_launch_fallback_hint
                } else {
                    R.string.panel_item_launch_failed
                },
                Toast.LENGTH_LONG
            ).show()
        }
    }



    /**
     * Shared long-press handler for Expansion Panel and Radial Menu app/shortcut
     * tiles: opens apps in a floating window (or fullscreen when the policy
     * explicitly swaps long-press to fullscreen) while keeping the overlay active
     * until the launch runs.
     */
    private fun launchLongPressPanelItem(
        item: PanelItem,
        pauseAccessibility: Boolean = false,
        closeAfterLaunch: () -> Unit
    ) {
        if (item.type != PanelItemType.APP) {
            Toast.makeText(
                this,
                R.string.expansion_freeform_apps_only,
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val component = ComponentName.unflattenFromString(item.value)
        if (component == null) {
            Toast.makeText(this, R.string.panel_item_launch_failed, Toast.LENGTH_SHORT).show()
            return
        }
        if (!AppPrefs.freeformApps(this)) {
            Toast.makeText(
                this,
                R.string.expansion_freeform_disabled,
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val trigger = launchTriggerPoint()
        val longPressFullscreen =
            FloatingApps.policy(this) == FloatingApps.Policy.FREE_WINDOW_LONG_FULLSCREEN
        if (pauseAccessibility) {
            ActionDispatcher.dispatch(
                this,
                ActionDispatcher.encodeSelectedAction(
                    ActionDispatcher.OPEN_SELECTED_APP,
                    item.value,
                    item.label,
                    true
                ),
                usePanelWindowing = true,
                longPress = longPressFullscreen,
                trigger = trigger,
                forceFreeform = !longPressFullscreen
            )
            closeAfterLaunch()
            return
        }
        val launched = if (longPressFullscreen) {
            FloatingApps.open(this, component, longPress = true, trigger = trigger)
        } else {
            FloatingApps.openFreeform(this, component, trigger)
        }
        if (launched) {
            closeAfterLaunch()
        } else {
            Toast.makeText(
                this,
                R.string.expansion_freeform_disabled,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /** Centre of the floating ball: the anchor for "follow trigger position". */
    private fun launchTriggerPoint(): PointF? {
        val params = floatBallParams ?: return null
        val size = dp(AppPrefs.floatBallSize(this))
        return PointF(params.x + size / 2f, params.y + size / 2f)
    }



    private fun scheduleCloseAfterTap() {
        if (AppPrefs.closePanelAfterTap(this)) {
            handler.postDelayed({ removePopup() }, 180)
        }
    }

    /**
     * Expansion shortcuts close the panel by default. Circle search, quick
     * recording, the ball toggles and the shortcuts that open another floating
     * panel always close first; the rest can keep the panel open when the
     * switch is off.
     */
    private fun launchExpansionShortcut(shortcut: PanelItem) {
        val closesBeforeLaunch = shortcut.type == PanelItemType.ACTION &&
            (shortcut.value == ActionDispatcher.CIRCLE_SEARCH ||
                shortcut.value == ActionDispatcher.BACKGROUND_RECORDING ||
                shortcut.value == ActionDispatcher.TOGGLE_FLOAT_BALL ||
                shortcut.value == ActionDispatcher.TOGGLE_SIDEBAR ||
                shortcut.value == ActionDispatcher.WIDGET_POPUP ||
                shortcut.value == ActionDispatcher.EXPANSION_PANEL ||
                shortcut.value == ActionDispatcher.RADIAL_MENU ||
                shortcut.value == ActionDispatcher.BRIGHTNESS_SLIDER ||
                shortcut.value.startsWith(ActionDispatcher.HIDE_FLOAT_BALL) ||
                shortcut.value.startsWith(ActionDispatcher.ROTATION_360))
        if (closesBeforeLaunch) {
            // Keep a temporary ball (and the service) alive across the switch;
            // it is released once the next feature opens or stays closed.
            val keepTemporary = temporaryFloatBall && !AppPrefs.floatBallEnabled(this)
            removePopup(stopIfEmpty = !keepTemporary)
            handler.postDelayed({
                launchPanelItem(shortcut)
                if (keepTemporary) {
                    handler.postDelayed({ keepFloatBallAvailable() }, 1200L)
                }
            }, 120)
            return
        }
        if (AppPrefs.expansionAutoCloseShortcut(this)) {
            launchPanelItem(shortcut)
            handler.postDelayed({ removePopup() }, 180)
        } else {
            launchPanelItem(shortcut)
        }
    }



    /**
     * Handles one tap outside the widget panel. In edit mode the first tap
     * shows a hint and a second quick tap saves and leaves; it returns true
     * when it used the tap.
     */
    private fun handlePanelOutsideTouch(): Boolean {
        if (!isPanelEditActive()) return false
        val now = android.os.SystemClock.uptimeMillis()
        if (now - editOutsideTapAt <= ViewConfiguration.getDoubleTapTimeout()) {
            editOutsideTapAt = 0L
            exitPanelEditMode()
        } else {
            editOutsideTapAt = now
            Toast.makeText(
                this,
                R.string.panel_edit_tap_outside_hint,
                Toast.LENGTH_SHORT
            ).show()
        }
        return true
    }

    private val panelSwipeListener = View.OnTouchListener { _, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_OUTSIDE -> {
                if (handlePanelOutsideTouch()) return@OnTouchListener true
                removePopup()
                return@OnTouchListener true
            }
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
            }
            MotionEvent.ACTION_UP -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (kotlin.math.abs(dx) > dp(60) && kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                    changePanel(if (dx < 0) 1 else -1)
                }
            }
        }
        false
    }



    private fun changePanel(direction: Int) {
        val landscape = usesLandscapeLayout()
        val pages = AppPrefs.panelPages(this, landscape, sidePanelOpen)
        if (pages.size < 2) return
        val current = pages.indexOfFirst {
            it.id == AppPrefs.currentPanelId(this, landscape, sidePanelOpen)
        }.coerceAtLeast(0)
        val next = (current + direction + pages.size) % pages.size
        AppPrefs.setCurrentPanel(this, landscape, pages[next].id, sidePanelOpen)
        populateWidgetList()
        applyPanelSurface(pages[next])
        animatePanelChange(direction)
    }

    /**
     * Each panel owns its background (and may have its own geometry), so a
     * swipe repaints the window and resizes the viewport to the new page.
     */
    private fun applyPanelSurface(page: WidgetPanelPage) {
        val window = popupDialog?.window ?: return
        window.setBackgroundDrawable(popupPanelBackground(page))
        window.decorView.setPadding(0, 0, 0, 0)
        val width = minOf(
            dp(PanelViewportMetrics.panelWidthDp(page)),
            (resources.displayMetrics.widthPixels - dp(32)).coerceAtLeast(dp(1))
        )
        val height = minOf(
            dp(PanelViewportMetrics.panelHeightDp(page)),
            (resources.displayMetrics.heightPixels - dp(64)).coerceAtLeast(dp(1))
        )
        window.setLayout(width, height)
        applyPopupBlur(window, OverlaySurface.WIDGETS)
        val columns = page.columns.coerceIn(2, 20)
        val viewportWidthDp = PanelViewportMetrics.widthDp(page.areaColumns, page.cellWidthDp)
        val viewportHeightDp = PanelViewportMetrics.heightDp(page.areaRows, page.rowHeightDp)
        val surfaceWidth = dp(maxOf(
            viewportWidthDp,
            PanelViewportMetrics.widthDp(columns, page.cellWidthDp)
        ))
        popupViewport?.layoutParams = (popupViewport?.layoutParams as? FrameLayout.LayoutParams)?.apply {
            this.width = surfaceWidth
            this.height = dp(viewportHeightDp)
        }
        popupScroller?.layoutParams = (popupScroller?.layoutParams as? FrameLayout.LayoutParams)?.apply {
            val inset = dp(page.areaPaddingDp.coerceIn(0, 100))
            setMargins(inset, inset, inset, inset)
        }
        popupScroller?.post {
            val scroller = popupScroller ?: return@post
            val viewport = popupViewport ?: return@post
            scroller.scrollTo(((viewport.width - scroller.width) / 2).coerceAtLeast(0), 0)
        }
    }

    private fun animatePanelChange(direction: Int) {
        val target = popupList ?: return
        when (AppPrefs.tabTransition(this)) {
            "none" -> return
            "fade" -> {
                target.alpha = 0f
                target.animate().alpha(1f).setDuration(180L).start()
            }
            "slide" -> {
                target.translationX = dp(26) * direction.toFloat()
                target.alpha = 0.35f
                target.animate().translationX(0f).alpha(1f).setDuration(220L).start()
            }
            "flip" -> {
                target.cameraDistance = dp(8000).toFloat()
                target.rotationY = 65f * direction
                target.alpha = 0.4f
                target.animate().rotationY(0f).alpha(1f).setDuration(240L).start()
            }
        }
    }



    private fun popupIconButton(icon: PopupIcon, description: Int, action: () -> Unit) =
        FrameLayout(this).apply {
            background = roundedControlBackground()
            isClickable = true
            isFocusable = true
            contentDescription = getString(description)
            addView(PopupIconView(this@FloatBallService, icon).apply {
                setIconColor(Color.rgb(225, 232, 241))
            }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            setOnClickListener { action() }
        }



    private fun popupActionButton(label: String, action: () -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(14), 0, dp(16), 0)
            background = roundedBackground(Color.rgb(49, 87, 128), dp(14))
            isClickable = true
            isFocusable = true
            addView(
                PopupIconView(this@FloatBallService, PopupIcon.ADD).apply {
                    setIconColor(Color.WHITE)
                },
                LinearLayout.LayoutParams(dp(16), dp(16)).apply {
                    marginEnd = dp(8)
                }
            )
            addView(TextView(this@FloatBallService).apply {
                text = label
                textSize = 13f
                setTextColor(Color.WHITE)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            setOnClickListener { action() }
        }



    private fun roundedControlBackground() = GradientDrawable().apply {
        setColor(Color.rgb(35, 39, 48))
        cornerRadius = dp(18).toFloat()
        setStroke(dp(1), Color.argb(100, 91, 174, 255))
    }



    private fun frostedPanelBackground(
        radius: Int,
        color: Int = Color.rgb(19, 24, 33),
        opacity: Int = 66
    ) = GradientDrawable().apply {
        val alpha = opacity.coerceIn(0, 100) * 255 / 100
        setColor((color and 0x00FFFFFF) or (alpha shl 24))
        cornerRadius = dp(radius).toFloat()
        if (alpha > 0) setStroke(1, Color.argb((alpha * 0.42f).toInt(), 225, 235, 248))
    }



    private fun selectedCellWidth(): Int =
        AppPrefs.panelPages(this, usesLandscapeLayout(), sidePanelOpen)
            .firstOrNull {
                it.id == AppPrefs.currentPanelId(this, usesLandscapeLayout(), sidePanelOpen)
            }
            ?.cellWidthDp ?: 64

    private fun selectedRowHeight(): Int =
        AppPrefs.panelPages(this, usesLandscapeLayout(), sidePanelOpen)
            .firstOrNull {
                it.id == AppPrefs.currentPanelId(this, usesLandscapeLayout(), sidePanelOpen)
            }
            ?.rowHeightDp ?: 64


    private fun showOverlayPanel(
        view: View,
        width: Int,
        height: Int,
        dragHandle: View? = null,
        windowBackground: Drawable? = null,
        surface: OverlaySurface = OverlaySurface.NONE,
        cornerDp: Int = 24,
        windowGravity: Int = Gravity.CENTER,
        windowX: Int = 0,
        windowY: Int = 0,
        windowDimAmount: Float = 0.18f,
        touchModal: Boolean = false,
        allowFullScreen: Boolean = false,
        blurRadiusOverride: Int? = null,
        slideFromEdge: Boolean = false
    ) {
        val outsideMode = outsidePanelMode(surface)
        val effectiveTouchModal = when (outsideMode) {
            AppPrefs.OUTSIDE_PANEL_DIRECT -> touchModal
            AppPrefs.OUTSIDE_PANEL_CLOSE_ON_BALL -> false
            AppPrefs.OUTSIDE_PANEL_CLOSE_FIRST -> true
            else -> touchModal
        }
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val maxWidth = if (allowFullScreen) screenWidth else (screenWidth - dp(32)).coerceAtLeast(dp(1))
        val maxHeight = if (allowFullScreen) screenHeight else (screenHeight - dp(64)).coerceAtLeast(dp(1))
        val panelWidth = minOf(width, maxWidth)
        val panelHeight = minOf(height, maxHeight)
        // One UI and similar ROMs drop the developer blur toggle on their own;
        // Shizuku re-arms it right before the panel so the native blur works.
        if (AppPrefs.popupBlurMode(this) == AppPrefs.BLUR_MODE_SHIZUKU) {
            FloatingApps.shizukuShell("wm disable-blur 0")
        }
        // GlassOverlayDialog is translucent: DecorView only enables background
        // blur when Window.isTranslucent(), so a normal dialog theme silently
        // clamps the panel-scope blur radius to 0.
        val widgetSurface = surface == OverlaySurface.WIDGETS
        var outsideHold: Runnable? = null
        var outsideDownRawX = 0f
        var outsideDownRawY = 0f
        val dialog = object : Dialog(this@FloatBallService, R.style.GlassOverlayDialog) {
            private fun isOutsideWindow(event: MotionEvent): Boolean {
                val decor = window?.decorView ?: return false
                if (decor.width <= 0 || decor.height <= 0) return false
                val location = IntArray(2)
                decor.getLocationOnScreen(location)
                return event.rawX < location[0] ||
                    event.rawX >= location[0] + decor.width ||
                    event.rawY < location[1] ||
                    event.rawY >= location[1] + decor.height
            }

            // Child views never receive ACTION_OUTSIDE, and a modal panel gets
            // an outside tap as a normal DOWN. Both come here: one tap shows the
            // hint, a double tap or a long press saves and leaves edit mode.
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                if (widgetSurface) {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_OUTSIDE -> {
                            if (handlePanelOutsideTouch()) return true
                        }
                        MotionEvent.ACTION_DOWN -> {
                            if (isPanelEditActive() && isOutsideWindow(event)) {
                                outsideDownRawX = event.rawX
                                outsideDownRawY = event.rawY
                                outsideHold?.let { handler.removeCallbacks(it) }
                                val hold = Runnable {
                                    outsideHold = null
                                    if (isPanelEditActive()) {
                                        editOutsideTapAt = 0L
                                        exitPanelEditMode()
                                    }
                                }
                                outsideHold = hold
                                handler.postDelayed(
                                    hold,
                                    ViewConfiguration.getLongPressTimeout().toLong()
                                )
                                return true
                            }
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val hold = outsideHold ?: return super.dispatchTouchEvent(event)
                            val distance = kotlin.math.hypot(
                                (event.rawX - outsideDownRawX).toDouble(),
                                (event.rawY - outsideDownRawY).toDouble()
                            )
                            if (distance >
                                ViewConfiguration.get(this@FloatBallService).scaledTouchSlop
                            ) {
                                handler.removeCallbacks(hold)
                                outsideHold = null
                            }
                            return true
                        }
                        MotionEvent.ACTION_UP -> {
                            val hold = outsideHold ?: return super.dispatchTouchEvent(event)
                            handler.removeCallbacks(hold)
                            outsideHold = null
                            if (isPanelEditActive() && isOutsideWindow(event)) {
                                handlePanelOutsideTouch()
                            }
                            return true
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            outsideHold?.let { handler.removeCallbacks(it) }
                            outsideHold = null
                            return true
                        }
                    }
                }
                return super.dispatchTouchEvent(event)
            }
        }
        val freeformContainer = EdgeSlideContainer(this)
        // The side panel slides by translating its content: the window stays at
        // the dock, so a finger move never relayouts a window. The glass is a
        // child of the sliding view, so it travels with the panel and never
        // stays behind at the dock as a haze.
        val slideSurface = sidePanelOpen && surface == OverlaySurface.WIDGETS
        if (slideSurface) {
            popupSlideView = freeformContainer
            windowBackground?.let { glass ->
                sideGlassDrawable = glass
                freeformContainer.addView(View(this).apply {
                    background = glass
                    isClickable = false
                    isFocusable = false
                }, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ))
            }
        }
        freeformContainer.addView(view, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        // Fade the panel in so RemoteViews/widget inflation does not read as jank.
        val animateIn = (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            android.animation.ValueAnimator.areAnimatorsEnabled()) && !slideFromEdge
        val scalePanel = surface != OverlaySurface.WIDGETS
        if (animateIn) {
            freeformContainer.alpha = 0f
            if (scalePanel) {
                freeformContainer.scaleX = 0.95f
                freeformContainer.scaleY = 0.95f
            }
        }
        // The Trợ năng backdrop is a screenshot taken after show(); the panel
        // has to stay invisible until that still is in place, otherwise the
        // panel is captured inside its own backdrop and shows up as a ghost.
        var contentRevealed = false
        val revealContent = { animated: Boolean ->
            if (!contentRevealed) {
                contentRevealed = true
                if (animated && animateIn) {
                    val animation = freeformContainer.animate()
                        .alpha(1f)
                        .setDuration(200L)
                        .setInterpolator(android.view.animation.DecelerateInterpolator())
                    if (scalePanel) animation.scaleX(1f).scaleY(1f)
                    animation.start()
                } else {
                    freeformContainer.alpha = 1f
                    if (scalePanel) {
                        freeformContainer.scaleX = 1f
                        freeformContainer.scaleY = 1f
                    }
                }
            }
        }
        dialog.setContentView(freeformContainer)
        dialog.setCanceledOnTouchOutside(outsideMode != AppPrefs.OUTSIDE_PANEL_CLOSE_ON_BALL)
        val window = dialog.window
        try {
            if (window == null) {
                Toast.makeText(this, R.string.overlay_permission_required, Toast.LENGTH_LONG).show()
                return
            }
            window.setType(overlayWindowType())
            window.setFormat(PixelFormat.TRANSLUCENT)
            // The sliding side panel carries its glass as a child view, so its
            // window background stays clear: a background glass would sit still
            // at the dock while the panel slides over it.
            // The sliding side panel carries its glass as a child view, so its
            // window background stays clear: a background glass would sit still
            // at the dock while the panel slides over it. It still keeps the
            // panel's rounded outline: Android 12+ takes the background blur
            // corners from this drawable, so the blur follows the round shape
            // and leaves no haze outside the four corners.
            window.setBackgroundDrawable(
                windowBackground.takeIf { !slideSurface } ?: GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    val radius = dp(cornerDp).toFloat()
                    cornerRadius = radius
                }
            )
            // DecorView.drawableChanged() turns the window background's padding
            // into decor padding, which pushed the panel content down and made
            // the live top rim thicker than the in-settings preview.
            window.decorView.setPadding(0, 0, 0, 0)
            var windowFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND
            if (effectiveTouchModal) {
                // NOT_FOCUSABLE implicitly makes a window non-modal on Android,
                // even if NOT_TOUCH_MODAL itself is cleared. A focusable panel
                // is required here so an outside tap is consumed by this dialog
                // before it can reach the app underneath.
                windowFlags = windowFlags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
                window.clearFlags(
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                )
            } else {
                windowFlags = windowFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            }
            window.addFlags(windowFlags)
            window.attributes = window.attributes.apply { dimAmount = windowDimAmount }
            window.setLayout(panelWidth, panelHeight)
            window.attributes = window.attributes.apply {
                gravity = windowGravity
                x = windowX
                y = windowY
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            }
            // The dialog decor may inherit status-bar/nav-bar insets as padding;
            // consume them in every API level so the content starts flush with
            // the panel edge (Android 12+ otherwise still dispatches them).
            window.decorView.setOnApplyWindowInsetsListener { _, insets ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    android.view.WindowInsets.CONSUMED
                } else {
                    @Suppress("DEPRECATION")
                    insets.consumeSystemWindowInsets()
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false)
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility =
                    window.decorView.systemUiVisibility or
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            }
            // "Dùng Trợ năng" paints a real blurred backdrop. Panel scope keeps
            // it inside the window background; screen scope needs a full-screen
            // layer under the panel because there is no FLAG_BLUR_BEHIND pass.
            // The side panel keeps no backdrop blur: a window-wide blurred
            // layer would spill past its rounded corners.
            val fallbackRadius = if (slideSurface) {
                0
            } else {
                blurRadiusOverride ?: requestedPopupBlurRadius(surface)
            }
            val screenshotBackdrop = fallbackRadius > 0 && blurScreenshotFallbackNeeded()
            // While the still is being taken the window must not dim the
            // screen: otherwise the dim is baked into the capture and then
            // applied a second time on top of the backdrop (darker, muddier
            // than the default mode).
            backdropCaptureInFlight = screenshotBackdrop
            applyPopupBlur(window, surface, blurRadiusOverride)
            if (screenshotBackdrop && !slideFromEdge) {
                freeformContainer.alpha = 0f
                if (scalePanel) {
                    freeformContainer.scaleX = 0.95f
                    freeformContainer.scaleY = 0.95f
                }
            }
            val settleBackdrop = {
                backdropCaptureInFlight = false
                dialog.window?.let { applyPopupBlur(it, surface, blurRadiusOverride) }
                revealContent(true)
            }
            if (screenshotBackdrop &&
                blurScopeOf(surface) == AppPrefs.BLUR_SCOPE_SCREEN
            ) {
                prepareScreenBlurBackdrop(surface, dialog, settleBackdrop)
            } else if (screenshotBackdrop) {
                startBlurredBackdrop(
                    dialog,
                    window,
                    windowBackground,
                    panelWidth,
                    panelHeight,
                    fallbackRadius,
                    cornerDp,
                    settleBackdrop
                )
            }
            if (screenshotBackdrop) {
                // A capture that never lands must not leave an invisible panel.
                handler.postDelayed({ settleBackdrop() }, 700L)
            }
            var panelDownRawX = 0f
            var panelDownRawY = 0f
            var panelStartX = 0
            var panelStartY = 0
            dragHandle?.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        panelDownRawX = event.rawX
                        panelDownRawY = event.rawY
                        panelStartX = (resources.displayMetrics.widthPixels - panelWidth).coerceAtLeast(0) / 2
                        panelStartY = (resources.displayMetrics.heightPixels - panelHeight).coerceAtLeast(0) / 2
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val attributes = window.attributes
                        attributes.gravity = Gravity.TOP or Gravity.START
                        val currentWidth = attributes.width.takeIf { it > 0 } ?: panelWidth
                        val currentHeight = attributes.height.takeIf { it > 0 } ?: panelHeight
                        attributes.x = (panelStartX + (event.rawX - panelDownRawX).toInt())
                            .coerceIn(0, (resources.displayMetrics.widthPixels - currentWidth).coerceAtLeast(0))
                        attributes.y = (panelStartY + (event.rawY - panelDownRawY).toInt())
                            .coerceIn(0, (resources.displayMetrics.heightPixels - currentHeight).coerceAtLeast(0))
                        window.attributes = attributes
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
                    else -> false
                }
            }
            dialog.setOnDismissListener {
                backdropCaptureInFlight = false
                if (surface == OverlaySurface.RADIAL) {
                    radialMenuRoot = null
                    radialLayout = null
                    dismissRadialActionDialogs()
                    radialButtonsSeparateBlur = false
                }
                if (screenBlurBackdropPanel === dialog) {
                    screenBlurBackdrop?.detach()
                    screenBlurBackdrop = null
                    screenBlurBackdropPanel = null
                }
                if (popupDialog === dialog) {
                    crossWindowBlurListener?.let { listener ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            windowManager.removeCrossWindowBlurEnabledListener(listener)
                        }
                    }
                    crossWindowBlurListener = null
                    popupDialog = null
                    popup = null
                    popupList = null
                    popupAddButton = null
                    popupScroller = null
                    popupViewport = null
                    // A back gesture can close the panel while it is being edited.
                    val wasEditing = popupEditMode
                    sidePanelOpen = false
                    edgePanelPrepared = false
                    sidePanelPreparing = false
                    sideSlideSpring?.cancel()
                    sideSlideSpring = null
                    popupSlideView = null
                    sideSlideProgress = 1f
                    sideTouchSliding = false
                    popupEditMode = false
                    popupEditModeKind = PopupEditMode.ALL
                    popupEditCellPosition = -1
                    popupSelectedItemId = null
                    popupMoveAll = false
                    editOutsideTapAt = 0L
                    outsideHold?.let { handler.removeCallbacks(it) }
                    outsideHold = null
                    PanelEditDialogs.dismissMove()
                    removePanelEditToolbar()
                    overlaySurface = OverlaySurface.NONE
                    refreshFloatBallCloseState()
                    stopWidgetUpdates()
                    if (wasEditing) {
                        // Edit mode may have parked the ball for its tools; a fresh
                        // ball returns to the saved spot with the normal icon.
                        removeFloatBall()
                    }
                    keepFloatBallAvailable()
                    scheduleIdleMode()
                }
                if (surface == OverlaySurface.RADIAL) scheduleIdleMode()
            }
            dialog.show()
            dialog.window?.let { shown ->
                shown.setLayout(panelWidth, panelHeight)
                shown.attributes = shown.attributes.apply {
                    gravity = windowGravity
                    x = windowX
                    y = windowY
                    // The side panel never dims the screen behind it.
                    dimAmount = if (sidePanelOpen &&
                        surface == OverlaySurface.WIDGETS
                    ) 0f else windowDimAmount
                }
                shown.decorView.setPadding(0, 0, 0, 0)
                // Radius/layout only stick reliably once the window is attached.
                applyPopupBlur(shown, surface, blurRadiusOverride)
                // Some OEM compositors (One UI in particular) only start the
                // blur pass after the surface has drawn one frame, so the
                // radius is re-applied once the decor is laid out.
                shown.decorView.post {
                    if (dialog.isShowing && popupDialog === dialog) {
                        applyPopupBlur(shown, surface, blurRadiusOverride)
                    }
                }
                if (AppPrefs.popupBlurMode(this) == AppPrefs.BLUR_MODE_SHIZUKU) {
                    // The shell flip can land just after the first layout.
                    handler.postDelayed({
                        if (dialog.isShowing && popupDialog === dialog) {
                            applyPopupBlur(shown, surface, blurRadiusOverride)
                        }
                    }, 300L)
                }
            }
            if (!screenshotBackdrop) revealContent(true)
            popupDialog = dialog
            popup = view
            overlaySurface = surface
            refreshFloatBallCloseState()
            // The side panel hides the ball; the edge handle stays above it.
            // A panel only prepared by a touch down keeps the ball, because the
            // touch may still turn out to be a plain tap.
            if (sidePanelOpen && !popupEditMode && !sidePanelPreparing) {
                temporaryFloatBall = false
                if (floatBall != null || idleBarView != null) removeFloatBall()
            }
            // A rebuilt panel window lands above the handle; raise the handle
            // again. During the opening drag the finger still owns the strip.
            if (!sideDragOpening) raiseSideStripAbovePanel()
            if (outsideMode == AppPrefs.OUTSIDE_PANEL_CLOSE_ON_BALL && !sidePanelOpen) {
                bringFloatBallToFront()
            }
            // Default mode keeps the denser glass when the system blur is off
            // and asks once instead of swapping in screenshots on its own.
            if (fallbackRadius > 0 && !WindowBlur.enabled(this) &&
                AppPrefs.popupBlurMode(this) == AppPrefs.BLUR_MODE_AUTO
            ) {
                promptBlurModeFallback()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val listener = Consumer<Boolean> {
                    applyPopupBlur(window, surface, blurRadiusOverride)
                    if (surface == OverlaySurface.RADIAL) {
                        radialActionDialogs.forEach { actionDialog ->
                            actionDialog.window?.let {
                                applyPopupBlur(
                                    it,
                                    OverlaySurface.RADIAL,
                                    requestedPopupBlurRadius(OverlaySurface.RADIAL)
                                )
                            }
                        }
                    }
                }
                windowManager.addCrossWindowBlurEnabledListener(listener)
                crossWindowBlurListener = listener
            }
            bringFloatBallToFront()
        } catch (error: WindowManager.BadTokenException) {
            Log.e(TAG, "Unable to display assistive panel", error)
            backdropCaptureInFlight = false
            screenBlurBackdrop?.detach()
            screenBlurBackdrop = null
            Toast.makeText(this, R.string.overlay_permission_required, Toast.LENGTH_LONG).show()
        } catch (error: SecurityException) {
            Log.e(TAG, "Overlay permission was revoked before the panel appeared", error)
            backdropCaptureInFlight = false
            screenBlurBackdrop?.detach()
            screenBlurBackdrop = null
            AppPrefs.setFloatBallEnabled(this, false)
            stopSelf()
        }
    }



    /**
     * Radius the user asked for on this surface; 0 means blur is off. Widget
     * pages keep their own setting, everything else follows "Hiệu ứng".
     */
    private fun outsidePanelMode(surface: OverlaySurface): Int? {
        // The side panel is the widget panel docked to an edge, so it has its
        // own outside-touch choice instead of sharing the widget panel one.
        val target = when {
            surface == OverlaySurface.WIDGETS && sidePanelOpen -> "side"
            surface == OverlaySurface.WIDGETS -> "widgets"
            // The standalone light slider shares the expansion panel choice.
            surface == OverlaySurface.EXPANSION -> "expansion"
            surface == OverlaySurface.BRIGHTNESS -> "expansion"
            surface == OverlaySurface.RADIAL -> "radial"
            else -> return null
        }
        return if (AppPrefs.outsidePanelAppliesTo(this, target)) {
            AppPrefs.outsidePanelAction(this, target)
        } else null
    }

    private fun requestedPopupBlurRadius(surface: OverlaySurface): Int {
        if (surface == OverlaySurface.RADIAL) {
            return if (AppPrefs.radialMenuBlurEnabled(this) &&
                AppPrefs.popupBlurEnabled(this)
            ) {
                AppPrefs.radialMenuBlurRadius(this).coerceIn(1, 80)
            } else {
                0
            }
        }
        val widgetSurface = surface == OverlaySurface.WIDGETS
        val widgetPage = if (widgetSurface) selectedPanelPage() else null
        val widgetBlurEnabled = widgetPage?.blurEnabled ?: AppPrefs.widgetPanelBlurEnabled(this)
        val widgetBlurRadius = widgetPage?.blurRadius ?: AppPrefs.widgetPanelBlurRadius(this)
        return when {
            widgetSurface && widgetBlurEnabled -> widgetBlurRadius.coerceIn(0, 80)
            !widgetSurface && AppPrefs.popupBlurEnabled(this) ->
                AppPrefs.popupBlurRadius(this).coerceIn(0, 80)
            else -> 0
        }
    }

    /**
     * Screenshot backdrop is used only when the user explicitly picked
     * "Dùng Trợ năng". The default mode never swaps backdrops on its own:
     * it asks first ([promptBlurModeFallback]) and stays on the denser glass
     * until the system blur is available again.
     */
    private fun blurScreenshotFallbackNeeded(): Boolean =
        AppPrefs.popupBlurMode(this) == AppPrefs.BLUR_MODE_ACCESSIBILITY &&
            AccessibilityActionService.isEnabled(this)

    /**
     * Default mode only uses the system's cross-window blur. When the system
     * has blur switched off (battery saver, animations off, developer switch
     * off) the panel keeps the denser glass and the user is asked once whether
     * the Trợ năng screenshot mode should be tried instead. Declining turns
     * the blur preference off rather than switching backdrops silently.
     */
    private fun promptBlurModeFallback() {
        if (blurModePrompted) return
        blurModePrompted = true
        // The blur could not be switched on, so its switch is turned off here;
        // the user may still switch it back on by hand.
        AppPrefs.setPopupBlurEnabled(this, false)
        val sheet = GlassDialogs.sheetOverlay(
            this,
            getString(R.string.blur_fail_title),
            getString(R.string.blur_fail_auto_off),
            cancelLabel = null,
            closeButton = true
        )
        sheet.widthFraction = 0.78f
        sheet.content.addView(GlassUi.bodyText(
            this,
            getString(R.string.blur_fail_hint),
            13f,
            GlassUi.TEXT_SECONDARY
        ).apply { setPadding(0, dp(4), 0, dp(6)) })
        sheet.content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            addView(
                GlassUi.bodyText(this@FloatBallService, getString(R.string.popup_blur), 14f, GlassUi.TEXT_PRIMARY),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            addView(GlassUi.switch(
                this@FloatBallService,
                AppPrefs.popupBlurEnabled(this@FloatBallService)
            ) { enabled ->
                AppPrefs.setPopupBlurEnabled(this@FloatBallService, enabled)
                refreshPopupAppearance(this@FloatBallService)
            })
        })
        sheet.content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            isClickable = true
            isFocusable = true
            addView(
                GlassUi.bodyText(
                    this@FloatBallService,
                    getString(R.string.blur_fail_choose_mode),
                    14f,
                    GlassUi.TEXT_PRIMARY
                ),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            addView(
                LucideGlyphView(this@FloatBallService, "chevron-right", GlassUi.TEXT_MUTED),
                LinearLayout.LayoutParams(dp(18), dp(18))
            )
            setOnClickListener {
                sheet.dismiss()
                removePopup()
                runCatching {
                    startActivity(
                        Intent(this@FloatBallService, EffectsSettingsActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        })
        sheet.show(overlayWindowType())
    }

    /**
     * Captures the screen once, before the panel is on top, and paints the
     * blurred crop under the glass. The accessibility API admits one capture
     * per 333 ms, and refreshing on that cadence made the backdrop visibly
     * flicker (blur/clear/blur again) instead of looking calm like XGesture's
     * Haze blur. A single stable snapshot avoids the blinking entirely; it is
     * refreshed the next time the panel opens.
     */
    private fun startBlurredBackdrop(
        dialog: Dialog,
        window: android.view.Window,
        background: Drawable?,
        width: Int,
        height: Int,
        radius: Int,
        cornerDp: Int,
        onSettled: () -> Unit
    ) {
        installBlurredBackdrop(
            dialog,
            window,
            background,
            width,
            height,
            radius,
            cornerDp,
            onSettled
        )
    }

    /** Blur scope for a surface: widget pages and radial menus keep their own. */
    private fun blurScopeOf(surface: OverlaySurface): String =
        when (surface) {
            OverlaySurface.WIDGETS ->
                selectedPanelPage()?.blurScope ?: AppPrefs.widgetPanelBlurScope(this)
            OverlaySurface.RADIAL -> AppPrefs.radialMenuBlurScope(this)
            else -> AppPrefs.popupBlurScope(this)
        }

    /**
     * Screen scope in the Trợ năng mode: one blurred still of the whole display
     * under the panel, so the blur reaches past the panel rectangle like the
     * system FLAG_BLUR_BEHIND pass does in the other modes. The capture starts
     * before the panel is shown, so the panel never ends up in its own
     * backdrop, and the image is frozen afterwards (no flicker).
     */
    private fun prepareScreenBlurBackdrop(
        surface: OverlaySurface,
        owner: Dialog?,
        onSettled: () -> Unit
    ) {
        screenBlurBackdrop?.detach()
        screenBlurBackdrop = null
        screenBlurBackdropPanel = null
        if (!blurScreenshotFallbackNeeded()) { onSettled(); return }
        val radius = requestedPopupBlurRadius(surface)
        if (radius <= 0) { onSettled(); return }
        if (blurScopeOf(surface) != AppPrefs.BLUR_SCOPE_SCREEN) { onSettled(); return }
        val backdrop = ScreenBlurBackdrop(this)
        val attached = backdrop.attach()
        if (!attached) { onSettled(); return }
        screenBlurBackdrop = backdrop
        screenBlurBackdropPanel = owner
        AccessibilityActionService.captureScreen { shot ->
            val blurred = shot?.let { frame ->
                runCatching { blurredScreen(frame, radius) }.getOrNull()
            }
            handler.post {
                if (blurred != null && screenBlurBackdrop === backdrop) {
                    backdrop.setFrame(blurred)
                }
                onSettled()
            }
        }
    }

    /**
     * Downscale the display, then two box passes; the view upscales smoothly.
     * One pass at 1/6 read as barely blurred next to the system blur at the
     * same radius, so the still is now smoothed twice at 1/9 to match the
     * frosted look of the default mode.
     */
    private fun blurredScreen(source: Bitmap, radiusDp: Int): Bitmap {
        val smallWidth = (source.width / 9).coerceIn(16, 480)
        val smallHeight = (source.height / 9).coerceIn(16, 1024)
        val small = Bitmap.createScaledBitmap(source, smallWidth, smallHeight, true)
        val pixels = IntArray(smallWidth * smallHeight)
        small.getPixels(pixels, 0, smallWidth, 0, 0, smallWidth, smallHeight)
        val blurRadius = (radiusDp / 3).coerceIn(1, 18)
        boxBlur(pixels, smallWidth, smallHeight, blurRadius)
        boxBlur(pixels, smallWidth, smallHeight, blurRadius)
        small.setPixels(pixels, 0, smallWidth, 0, 0, smallWidth, smallHeight)
        return small
    }


    /**
     * Paints one blurred crop of the area behind the panel: a single
     * accessibility screenshot taken while the panel is not yet on screen,
     * box-blurred and layered under the same glass. Repeating that capture a
     * few times per second made the backdrop blink (the API admits one frame
     * per 333 ms), so the backdrop is intentionally a stable snapshot; it
     * refreshes on the next panel open. A miss (service off, protected screen)
     * keeps the glass.
     */
    private fun installBlurredBackdrop(
        dialog: Dialog,
        window: android.view.Window,
        background: Drawable?,
        width: Int,
        height: Int,
        radius: Int,
        cornerDp: Int,
        onSettled: () -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) { onSettled(); return }
        if (!AccessibilityActionService.isEnabled(this)) { onSettled(); return }
        val metrics = resources.displayMetrics
        val left = ((metrics.widthPixels - width) / 2).coerceAtLeast(0)
        val top = ((metrics.heightPixels - height) / 2).coerceAtLeast(0)
        AccessibilityActionService.captureScreen { shot ->
            val backdrop = shot?.let { frame ->
                runCatching {
                    val originX = left.coerceIn(0, (frame.width - 1).coerceAtLeast(0))
                    val originY = top.coerceIn(0, (frame.height - 1).coerceAtLeast(0))
                    val cropWidth = minOf(width, frame.width - originX).coerceAtLeast(1)
                    val cropHeight = minOf(height, frame.height - originY).coerceAtLeast(1)
                    val crop = Bitmap.createBitmap(frame, originX, originY, cropWidth, cropHeight)
                    BitmapDrawable(resources, blurredBackdrop(crop, radius, cornerDp))
                }.getOrNull()
            }
            handler.post {
                if (backdrop != null && dialog.isShowing && popupDialog === dialog) {
                    val layers = if (background != null) arrayOf<Drawable>(backdrop, background)
                    else arrayOf<Drawable>(backdrop)
                    val backdropLayers = LayerDrawable(layers)
                    window.setBackgroundDrawable(backdropLayers)
                    // A new background re-applies its padding to the decor view.
                    window.decorView.setPadding(0, 0, 0, 0)
                    // One soft appearance; after that the snapshot stays put.
                    val fadeIn = android.animation.ValueAnimator.ofInt(0, 255)
                    fadeIn.duration = 180L
                    fadeIn.addUpdateListener { backdropLayers.alpha = it.animatedValue as Int }
                    fadeIn.start()
                }
                onSettled()
            }
        }
    }

    /** Downscale, two box-blur passes, then draw back with the panel's corner. */
    private fun blurredBackdrop(source: Bitmap, radiusDp: Int, cornerDp: Int): Bitmap {
        val smallWidth = (source.width / 6).coerceIn(8, 512)
        val smallHeight = (source.height / 6).coerceIn(8, 512)
        val small = Bitmap.createScaledBitmap(source, smallWidth, smallHeight, true)
        val pixels = IntArray(smallWidth * smallHeight)
        small.getPixels(pixels, 0, smallWidth, 0, 0, smallWidth, smallHeight)
        // The image is downscaled 6x, so a small box radius already blurs like
        // the system slider; scale it so the intensity setting still matters.
        boxBlur(pixels, smallWidth, smallHeight, (radiusDp / 3).coerceIn(1, 24))
        small.setPixels(pixels, 0, smallWidth, 0, 0, smallWidth, smallHeight)
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val rect = RectF(0f, 0f, result.width.toFloat(), result.height.toFloat())
        canvas.clipPath(Path().apply {
            addRoundRect(rect, dp(cornerDp).toFloat(), dp(cornerDp).toFloat(), Path.Direction.CW)
        })
        canvas.drawBitmap(small, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
        // Slight scrim so the glass tint keeps text readable on bright pages.
        canvas.drawColor(Color.argb(46, 0, 0, 0))
        return result
    }

    private fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int) {
        if (radius < 1 || width < 2 || height < 2) return
        val horizontal = IntArray(pixels.size)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (offset in -radius..radius) {
                    val sample = pixels[row + (x + offset).coerceIn(0, width - 1)]
                    a += sample ushr 24 and 0xFF
                    r += sample shr 16 and 0xFF
                    g += sample shr 8 and 0xFF
                    b += sample and 0xFF
                    count++
                }
                horizontal[row + x] = ((a / count) shl 24) or ((r / count) shl 16) or
                    ((g / count) shl 8) or (b / count)
            }
        }
        for (y in 0 until height) {
            for (x in 0 until width) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (offset in -radius..radius) {
                    val sample = horizontal[(y + offset).coerceIn(0, height - 1) * width + x]
                    a += sample ushr 24 and 0xFF
                    r += sample shr 16 and 0xFF
                    g += sample shr 8 and 0xFF
                    b += sample and 0xFF
                    count++
                }
                pixels[y * width + x] = ((a / count) shl 24) or ((r / count) shl 16) or
                    ((g / count) shl 8) or (b / count)
            }
        }
    }

    private fun applyPopupBlur(
        window: android.view.Window,
        surface: OverlaySurface = overlaySurface,
        blurRadiusOverride: Int? = null
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            // Window blur does not exist before Android 12: leave the window's
            // flags untouched and keep the denser glass below.
            return
        }
        val requestedRadius = blurRadiusOverride ?: if (
            surface == OverlaySurface.RADIAL && radialButtonsSeparateBlur
        ) {
            0
        } else {
            requestedPopupBlurRadius(surface)
        }
        // isCrossWindowBlurEnabled is false on ROMs without the OEM blur
        // pipeline (several Tecno/HiOS and Galaxy A/F builds) and whenever the
        // system switches blurs off at runtime (battery saver, animations
        // disabled, developer override). The user's choice is preserved: the
        // panel simply uses the denser glass until the system allows blur
        // again, which the cross-window blur listener below picks up live.
        // "Dùng Trợ năng" makes the screenshots the backdrop, so the native
        // radius stays at zero there: composited blur would sit under an
        // opaque-in-the-middle glass and the captured frames would be lost.
        val nativeBlur = AppPrefs.popupBlurMode(this) != AppPrefs.BLUR_MODE_ACCESSIBILITY
        val blurAvailable = nativeBlur && windowManager.isCrossWindowBlurEnabled
        val sidePanelSurface = surface == OverlaySurface.WIDGETS && sidePanelOpen
        val blurEnabled = requestedRadius > 0 && blurAvailable
        // The sliding side panel honours the scope chosen in the settings, so
        // "mờ toàn màn hình" and "mờ riêng bảng" both work there. Either kind
        // is tied to the window, and the slide moves that window, so the blur
        // goes with the panel and is cut at the screen edge.
        // Panel-scope blur still needs FLAG_BLUR_BEHIND; the flag alone opts the
        // window into the blur pipeline, the radii decide what actually blurs.
        val panelOnly = blurScopeOf(surface) == AppPrefs.BLUR_SCOPE_PANEL
        // Panel scope is the exact mechanism Gboard Patches uses on Android
        // 12+: a translucent window background plus setBackgroundBlurRadius.
        // Gboard clears FLAG_BLUR_BEHIND and relies on the background radius
        // alone, so do the same here; the flag is only needed for blur behind
        // (screen scope) and some OEM compositors mishandle it next to a zero
        // behind radius.
        if (blurEnabled && !panelOnly) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
        window.setBackgroundBlurRadius(
            if (blurEnabled && panelOnly) requestedRadius else 0
        )
        val attributes = window.attributes
        attributes.setBlurBehindRadius(
            if (blurEnabled && !panelOnly) requestedRadius else 0
        )
        attributes.dimAmount = when {
            surface == OverlaySurface.RADIAL -> 0f
            backdropCaptureInFlight -> 0f
            // Opening the side panel must not darken the screen behind it.
            sidePanelOpen && surface == OverlaySurface.WIDGETS -> 0f
            blurEnabled -> 0.14f
            else -> 0.18f
        }
        window.attributes = attributes
        // Cross-window blur is composited below the window surface, so the
        // window background (our glass) has to stay translucent for the blur to
        // be visible in both scopes; AOSP's window-blur guide lowers this alpha
        // when blur is on and restores it when blur is off. DecorView
        // getBackground() returns the original drawable, not the blur layer.
        (sideGlassDrawable ?: window.decorView.background)?.let { glass ->
            glass.alpha = if (blurEnabled) 168 else 255
        }
    }

    /**
     * Window blur is OEM-gated and can be switched off by the system at any
     * time. The panel adapts by raising the window background alpha and the
     * dim amount (AOSP's window-blur guidance) instead of overwriting the
     * user's preferences, so blur returns automatically once the device or
     * the system state allows it again.
     */
    private fun removePopup(stopIfEmpty: Boolean = true) {
        popupTemporarilyHidden = false
        popupEditMode = false
        PanelEditDialogs.dismissMove()
        if (overlaySurface == OverlaySurface.RADIAL) {
            radialMenuRoot?.let { root ->
                root.animate().cancel()
                if (root is ViewGroup) {
                    for (index in 0 until root.childCount) {
                        root.getChildAt(index).animate().cancel()
                    }
                }
            }
            radialMenuRoot = null
            radialLayout = null
            dismissRadialActionDialogs()
            radialButtonsSeparateBlur = false
        }
        val dialog = popupDialog
        popupDialog = null
        popup?.let { view ->
            if (dialog != null) {
                if (dialog.isShowing) dialog.dismiss()
                return@let
            }
            try {
                windowManager.removeView(view)
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Widget popup was already removed", error)
            }
        }
        popup = null
        popupList = null
        popupSlideView = null
        sideGlassDrawable = null
        sideSlideSpring?.cancel()
        sideSlideSpring = null
        sideDragVelocity?.recycle()
        sideDragVelocity = null
        sidePanelOpen = false
        sideSlideProgress = 1f
        sidePanelDockedFromEdge = false
        sideTouchSliding = false
        removePanelEditToolbar()
        overlaySurface = OverlaySurface.NONE
        refreshFloatBallCloseState()
        stopWidgetUpdates()
        scheduleIdleMode()
        if (stopIfEmpty) keepFloatBallAvailable()
    }



    private fun keepFloatBallAvailable() {
        // While the scan is about to start, nothing may reappear on screen.
        if (screenSearchActive) return
        // The side panel owns its edge and hides the ball until it closes.
        if (sidePanelOpen && !popupEditMode) {
            temporaryFloatBall = false
            if (floatBall != null || idleBarView != null) removeFloatBall()
            return
        }
        if (AppPrefs.floatBallEnabled(this) && AppPrefs.hasOverlayPermission(this)) {
            temporaryFloatBall = false
            if (floatBallHidden() || fullscreenHidesBall()) removeFloatBall() else showFloatBall()
            return
        }
        val overlayOpen = popup != null || popupDialog?.isShowing == true || radialMenuRoot != null
        if (overlayOpen) {
            if (overlayNeedsTemporaryBall()) {
                if (floatBall == null) showBallForOverlay()
            } else {
                releaseTemporaryBallForOverlay()
            }
            return
        }
        temporaryFloatBall = false
        if (floatBall != null || idleBarView != null) removeFloatBall()
        if (!BackgroundRecordingService.isActive && !EdgeSidebarPrefs.enabled(this)) {
            stopSelf()
        }
    }

    /** Only the widget panel and ring menu need a temporary ball when the ball is off. */
    private fun overlayNeedsTemporaryBall(): Boolean =
        overlaySurface == OverlaySurface.WIDGETS || overlaySurface == OverlaySurface.RADIAL

    private fun releaseTemporaryBallForOverlay() {
        if (AppPrefs.floatBallEnabled(this) || !temporaryFloatBall) return
        temporaryFloatBall = false
        if (floatBall != null || idleBarView != null) removeFloatBall()
    }

    /**
     * Shows the ball only while a shortcut-opened feature is on screen, so the
     * ball switch can stay off. The user's setting is never changed.
     */
    private fun showBallForOverlay() {
        if (floatBall != null || !AppPrefs.hasOverlayPermission(this)) return
        if (floatBallSuppressed() || fullscreenHidesBall() || BackgroundRecordingService.isActive) return
        temporaryFloatBall = !AppPrefs.floatBallEnabled(this)
        if (floatBallHidden() && !temporaryFloatBall) return
        showFloatBall(ignoreHidden = temporaryFloatBall)
    }



    private fun bringFloatBallToFront() {
        if (floatBall == null) return
        if (!AppPrefs.floatBallEnabled(this) && !temporaryFloatBall) return
        if (floatBallSuppressed() || fullscreenHidesBall()) return
        removeFloatBall()
        showFloatBall(ignoreHidden = temporaryFloatBall)
    }

    private fun isRadialMenuShowing(): Boolean =
        overlaySurface == OverlaySurface.RADIAL && popupDialog?.isShowing == true

    /** Keeps the ball's close glyph in sync with the open overlay surface. */
    private fun refreshFloatBallCloseState() {
        // The ball only changes its own glyph. The edge handle is independent,
        // so opening a panel never hides it.
        floatBall?.setCloseState(overlaySurface != OverlaySurface.NONE)
    }



    private fun removeFloatBall() {
        cancelIdleTimer()
        cancelIdleAnimation()
        removePanelEditToolbar()
        removeIdleBarView()
        floatBall?.takeIf { floatBallAttached }?.let { view ->
            try {
                (floatBallWindowManager ?: windowManager).removeView(view)
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Floating shortcut was already removed", error)
            }
        }
        floatBall?.dispose()
        removeFloatBallBlurSurface()
        floatBallAttached = false
        floatBallWindowManager = null
        floatBall = null
        floatBallParams = null
        idleRestingX = null
        idleRestingY = null
        lastSnappedSideLeft = null
        idlePresentation = IdlePresentation.NORMAL
        floatBallDragging = false
    }

    private fun scheduleIdleMode() {
        cancelIdleTimer()
        val view = floatBall ?: return
        // Panel edit mode, the recording controls or a temporary ball for an
        // open overlay keep the ball awake.
        if (isPanelEditActive() || temporaryFloatBall || recordingControlsVisible) {
            if (idlePresentation != IdlePresentation.NORMAL) wakeFromIdle(animated = false)
            view.animate().cancel()
            view.alpha = AppPrefs.floatBallOpacity(this) / 100f
            view.setAnimationFrozen(false)
            return
        }
        if (isRadialMenuShowing()) return
        if (floatBallDragging) {
            if (idlePresentation == IdlePresentation.NORMAL) {
                view.animate().cancel()
                view.alpha = if (AppPrefs.idleModeEnabled(this)) {
                    AppPrefs.floatBallOpacity(this) / 100f
                } else {
                    1f
                }
            }
            return
        }
        if (!AppPrefs.idleModeEnabled(this)) {
            if (idlePresentation != IdlePresentation.NORMAL) wakeFromIdle(animated = false)
            view.animate().cancel()
            view.alpha = 1f
            view.setAnimationFrozen(false)
            return
        }
        if (idlePresentation != IdlePresentation.NORMAL) {
            wakeFromIdle(animated = false)
        }
        view.animate().cancel()
        view.alpha = AppPrefs.floatBallOpacity(this) / 100f
        view.setAnimationFrozen(false)
        armIdleTimer()
    }

    private fun applyIdleConfiguration() {
        cancelIdleTimer()
        val view = floatBall ?: return
        cancelIdleAnimation()
        if (floatBallDragging) {
            view.alpha = if (AppPrefs.idleModeEnabled(this)) {
                AppPrefs.floatBallOpacity(this) / 100f
            } else {
                1f
            }
            Log.d(TAG, "Idle configuration updated during drag; timer deferred")
            return
        }
        if (idlePresentation != IdlePresentation.NORMAL) {
            wakeFromIdle(animated = false)
        }
        val enabled = AppPrefs.idleModeEnabled(this)
        view.alpha = if (enabled) AppPrefs.floatBallOpacity(this) / 100f else 1f
        view.setAnimationFrozen(false)
        Log.d(
            TAG,
            "Idle configuration applied: enabled=$enabled mode=${AppPrefs.idleMode(this)}"
        )
        if (enabled) armIdleTimer()
    }

    private fun armIdleTimer() {
        cancelIdleTimer()
        if (floatBall == null || floatBallDragging || isRadialMenuShowing() ||
            isPanelEditActive() || temporaryFloatBall ||
            !screenInteractive ||
            !AppPrefs.idleModeEnabled(this)
        ) return
        val delaySeconds = AppPrefs.idleDelaySeconds(this)
        Log.d(
            TAG,
            "Idle timer started: delay=${delaySeconds}s mode=${AppPrefs.idleMode(this)}"
        )
        handler.postDelayed(
            idleModeRunnable,
            delaySeconds * 1000L
        )
    }

    private fun cancelIdleTimer() {
        handler.removeCallbacks(idleModeRunnable)
    }

    private fun cancelIdleAnimation() {
        idleAnimator?.let { animator ->
            idleAnimator = null
            animator.cancel()
        }
        floatBall?.animate()?.cancel()
        idleBarView?.animate()?.cancel()
    }

    private fun enterIdleMode() {
        if (!AppPrefs.idleModeEnabled(this) || floatBallDragging ||
            isRadialMenuShowing() || isPanelEditActive() || temporaryFloatBall
        ) return
        val view = floatBall ?: return
        if (idlePresentation != IdlePresentation.NORMAL) return
        val mode = AppPrefs.idleMode(this)
        Log.d(TAG, "Idle timer timed out: mode=$mode")
        Log.d(TAG, "Idle mode activated: $mode")
        when (mode) {
            AppPrefs.IDLE_MODE_PEEK -> moveBallToPeek(animate = true)
            AppPrefs.IDLE_MODE_EDGE_BAR -> showOrUpdateIdleBar(animateIn = true)
            else -> {
                idlePresentation = IdlePresentation.FADE
                view.animate().cancel()
                view.animate()
                    .alpha(
                        AppPrefs.floatBallOpacity(this) / 100f *
                            AppPrefs.idleOpacity(this) / 100f
                    )
                    .setDuration(IDLE_TRANSITION_MS)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }
    }

    private fun wakeFromIdle(animated: Boolean) {
        cancelIdleTimer()
        cancelIdleAnimation()
        val view = floatBall ?: return
        val params = floatBallParams ?: return
        val targetAlpha = AppPrefs.floatBallOpacity(this) / 100f
        when (idlePresentation) {
            IdlePresentation.FADE -> {
                idlePresentation = IdlePresentation.NORMAL
                view.alpha = targetAlpha
            }
            IdlePresentation.PEEK -> {
                val targetX = idleRestingX ?: params.x
                idlePresentation = IdlePresentation.NORMAL
                idleRestingX = null
                idleRestingY = null
                if (animated) {
                    animateBallX(targetX, IdlePresentation.NORMAL)
                } else {
                    params.x = targetX
                    setPeekWindowLimits(params, allowOutside = false)
                    view.alpha = targetAlpha
                    updateAttachedBallPosition()
                }
            }
            IdlePresentation.EDGE_BAR ->
                restoreBallFromIdleBar(animate = animated, resetIdleTimer = false)
            IdlePresentation.NORMAL -> {
                view.alpha = targetAlpha
                updateAttachedBallPosition()
            }
        }
    }

    private fun moveBallToPeek(animate: Boolean) {
        val view = floatBall ?: return
        val params = floatBallParams ?: return
        val size = params.width.takeIf { it > 0 } ?: dp(AppPrefs.floatBallSize(this))
        val normalX = idleRestingX ?: params.x
        val max = maxX(size)
        val nearLeftEdge = normalX <= dp(12) || normalX < 0
        val nearRightEdge = normalX >= max - dp(12) || normalX > max
        val nearEdge = nearLeftEdge || nearRightEdge
        if (!nearEdge) {
            idlePresentation = IdlePresentation.NORMAL
            idleRestingX = null
            idleRestingY = null
            Log.d(TAG, "Idle peek skipped: bubble is not near an edge x=$normalX")
            return
        }
        val leftSide = when {
            normalX < 0 -> true
            normalX > max -> false
            nearLeftEdge && nearRightEdge -> lastSnappedSideLeft ?: (normalX + size / 2 < resources.displayMetrics.widthPixels / 2)
            nearLeftEdge -> true
            nearRightEdge -> false
            lastSnappedSideLeft != null -> lastSnappedSideLeft == true
            else -> normalX + size / 2 < resources.displayMetrics.widthPixels / 2
        }
        idleRestingX = normalX
        idleRestingY = params.y
        val marginPercent = AppPrefs.idlePeekDistance(this).coerceIn(-75, 100)
        val offsetPx = size * (marginPercent / 100f)
        val targetX = (if (leftSide) offsetPx else max - offsetPx).roundToInt()
        idlePresentation = IdlePresentation.PEEK
        setPeekWindowLimits(params, allowOutside = targetX < 0 || targetX > max)
        // Peeking shares the idle opacity, so one slider controls both states.
        val targetAlpha = AppPrefs.floatBallOpacity(this) / 100f *
            AppPrefs.idleOpacity(this) / 100f
        Log.d(
            TAG,
            "Idle peek target: edge=${if (leftSide) "left" else "right"} margin=${marginPercent}% " +
                "ballSizePx=$size targetX=$targetX"
        )
        if (animate) {
            animateBallX(targetX, IdlePresentation.PEEK)
            view.animate()
                .alpha(targetAlpha)
                .setDuration(IDLE_TRANSITION_MS)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } else {
            params.x = targetX
            updateAttachedBallPosition()
            view.alpha = targetAlpha
        }
    }

    private fun animateBallX(targetX: Int, finalPresentation: IdlePresentation) {
        val view = floatBall ?: return
        val params = floatBallParams ?: return
        if (!floatBallAttached) return
        val startX = params.x
        if (startX == targetX) {
            idlePresentation = finalPresentation
            setPeekWindowLimits(
                params,
                allowOutside = finalPresentation == IdlePresentation.PEEK &&
                    (targetX < 0 || targetX > maxX(params.width))
            )
            updateAttachedBallPosition()
            return
        }
        setPeekWindowLimits(
            params,
            allowOutside = startX < 0 || startX > maxX(params.width) ||
                targetX < 0 || targetX > maxX(params.width)
        )
        val animator = ValueAnimator.ofInt(startX, targetX).apply {
            duration = IDLE_TRANSITION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { update ->
                if (floatBall !== view || !floatBallAttached) return@addUpdateListener
                params.x = update.animatedValue as Int
                updateAttachedBallPosition()
            }
        }
        idleAnimator = animator
        animator.addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
                if (idleAnimator === animator) {
                    idleAnimator = null
                    idlePresentation = finalPresentation
                    setPeekWindowLimits(
                        params,
                        allowOutside = finalPresentation == IdlePresentation.PEEK &&
                            (params.x < 0 || params.x > maxX(params.width))
                    )
                    updateAttachedBallPosition()
                }
            }
        })
        animator.start()
    }

    private fun showOrUpdateIdleBar(animateIn: Boolean) {
        val view = floatBall ?: return
        val params = floatBallParams ?: return
        val size = params.width.takeIf { it > 0 } ?: dp(AppPrefs.floatBallSize(this))
        idleBarLeftSide = params.x + size / 2 < resources.displayMetrics.widthPixels / 2
        val barWidth = dp(AppPrefs.idleBarWidth(this))
        val barHeight = dp(AppPrefs.idleBarHeight(this))
        val barParams = idleBarParams ?: WindowManager.LayoutParams(
            barWidth,
            barHeight,
            floatBallParams?.type ?: floatBallWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        barParams.width = barWidth
        barParams.height = barHeight
        barParams.x = if (idleBarLeftSide) 0 else maxX(barWidth)
        barParams.y = (params.y + size / 2 - barHeight / 2)
            .coerceIn(safeTop(), (resources.displayMetrics.heightPixels - barHeight).coerceAtLeast(safeTop()))
        val bar = idleBarView ?: IdleEdgeBarView(this).apply {
            isClickable = true
            isFocusable = true
            contentDescription = getString(R.string.idle_bar_accessibility)
            setOnClickListener {
                Log.d(TAG, "User interaction exits idle presentation=EDGE_BAR")
                restoreBallFromIdleBar(animate = true)
            }
            setOnTouchListener { touched, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> true
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (event.actionMasked == MotionEvent.ACTION_UP) touched.performClick()
                        true
                    }
                    else -> true
                }
            }
        }
        bar.updateAppearance()
        val hostManager = floatBallWindowManager ?: windowManager
        if (idleBarView == null) {
            bar.alpha = if (animateIn) 0f else AppPrefs.idleBarOpacity(this) / 100f
            try {
                hostManager.addView(bar, barParams)
                idleBarView = bar
                idleBarParams = barParams
                if (floatBallAttached) {
                    try {
                        removeFloatBallBlurSurface()
                        hostManager.removeView(view)
                    } catch (error: IllegalArgumentException) {
                        Log.w(TAG, "Floating shortcut was already removed for its idle edge bar", error)
                    } finally {
                        floatBallAttached = false
                    }
                }
            } catch (error: WindowManager.BadTokenException) {
                Log.e(TAG, "Unable to show the idle edge bar", error)
                idlePresentation = IdlePresentation.NORMAL
                view.alpha = AppPrefs.floatBallOpacity(this) / 100f
                return
            } catch (error: SecurityException) {
                Log.e(TAG, "Overlay permission was revoked before the idle edge bar appeared", error)
                idlePresentation = IdlePresentation.NORMAL
                view.alpha = AppPrefs.floatBallOpacity(this) / 100f
                return
            }
        } else {
            idleBarParams = barParams
            try {
                hostManager.updateViewLayout(bar, barParams)
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Idle edge bar was already removed", error)
            }
        }
        idlePresentation = IdlePresentation.EDGE_BAR
        view.setAnimationFrozen(true)
        if (animateIn) {
            animateIdleBarAlpha(AppPrefs.idleBarOpacity(this) / 100f)
        } else {
            bar.alpha = AppPrefs.idleBarOpacity(this) / 100f
        }
    }

    private fun animateIdleBarAlpha(targetAlpha: Float) {
        val bar = idleBarView ?: return
        val animator = ValueAnimator.ofFloat(bar.alpha, targetAlpha).apply {
            duration = IDLE_TRANSITION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { update ->
                if (idleBarView === bar) bar.alpha = update.animatedValue as Float
            }
        }
        idleAnimator = animator
        animator.addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
                if (idleAnimator === animator) idleAnimator = null
            }
        })
        animator.start()
    }

    private fun restoreBallFromIdleBar(animate: Boolean, resetIdleTimer: Boolean = true) {
        val view = floatBall ?: return
        val params = floatBallParams ?: return
        cancelIdleTimer()
        cancelIdleAnimation()
        removeIdleBarView()
        idlePresentation = IdlePresentation.NORMAL
        view.alpha = if (animate) 0f else AppPrefs.floatBallOpacity(this) / 100f
        view.setAnimationFrozen(false)
        attachOrUpdateFloatBall(view, params)
        if (!floatBallAttached) {
            Log.e(TAG, "Unable to restore the floating shortcut after idle edge bar")
            return
        }
        if (animate) {
            view.animate()
                .alpha(AppPrefs.floatBallOpacity(this) / 100f)
                .setDuration(IDLE_TRANSITION_MS)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
        view.onUserInteraction()
        if (resetIdleTimer) armIdleTimer()
    }

    private fun removeIdleBarView() {
        val bar = idleBarView ?: return
        bar.animate().cancel()
        try {
            (floatBallWindowManager ?: windowManager).removeView(bar)
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Idle edge bar was already removed", error)
        }
        idleBarView = null
        idleBarParams = null
    }

    private fun attachOrUpdateFloatBall(view: FloatBallIconView, params: WindowManager.LayoutParams) {
        val hostManager = floatBallWindowManager ?: windowManager
        try {
            val blurCreated = updateFloatBallBlurSurface(params)
            if (floatBallAttached) {
                if (blurCreated) {
                    hostManager.removeView(view)
                    floatBallAttached = false
                    hostManager.addView(view, params)
                    floatBallAttached = true
                } else {
                    hostManager.updateViewLayout(view, params)
                }
            } else {
                hostManager.addView(view, params)
                floatBallWindowManager = hostManager
                floatBallAttached = true
            }
        } catch (error: WindowManager.BadTokenException) {
            Log.e(TAG, "Unable to restore the floating shortcut window", error)
        } catch (error: SecurityException) {
            Log.e(TAG, "Overlay permission was revoked while restoring the floating shortcut", error)
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Floating shortcut disappeared while updating its position", error)
        }
    }

    private fun updateAttachedBallPosition() {
        val view = floatBall ?: return
        val params = floatBallParams ?: return
        if (!floatBallAttached) return
        val hostManager = floatBallWindowManager ?: windowManager
        try {
            val blurCreated = updateFloatBallBlurSurface(params)
            if (blurCreated) {
                hostManager.removeView(view)
                floatBallAttached = false
                hostManager.addView(view, params)
                floatBallAttached = true
            } else {
                hostManager.updateViewLayout(view, params)
            }
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Floating shortcut disappeared while updating its idle position", error)
        } catch (error: WindowManager.BadTokenException) {
            Log.w(TAG, "Unable to restore Float Ball above its blur surface", error)
        } catch (error: SecurityException) {
            Log.w(TAG, "Overlay permission was revoked while moving Float Ball", error)
        }
        updatePanelEditToolbarPosition()
        updateRecordingToolbarPosition()
    }



    /**
     * Type for ordinary overlay windows (dialogs, panels, sheets). They are
     * created with this service's own WindowManager, so they always use the
     * normal overlay permission type.
     */
    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    /**
     * The AccessibilityService's own WindowManager while the Accessibility
     * display level is active. TYPE_ACCESSIBILITY_OVERLAY needs the token of
     * that instance; this service's WindowManager throws BadTokenException.
     */
    private fun accessibilityOverlayWindowManager(): WindowManager? {
        if (!AppPrefs.floatBallUsesAccessibilityOverlay(this)) return null
        return AccessibilityActionService.overlayWindowManager()
    }

    /** Window type for the Float Ball and its idle edge bar. */
    private fun floatBallWindowType(): Int =
        if (accessibilityOverlayWindowManager() != null) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            overlayWindowType()
        }

    private fun floatBallHostWindowManager(): WindowManager =
        accessibilityOverlayWindowManager() ?: windowManager

    private inner class IdleEdgeBarView(context: Context) : View(context) {
        private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun updateAppearance() {
            backgroundPaint.color = AppPrefs.idleBarBackgroundColor(this@FloatBallService)
            borderPaint.color = AppPrefs.idleBarBorderColor(this@FloatBallService)
            borderPaint.strokeWidth = dp(AppPrefs.idleBarBorderThickness(this@FloatBallService)).toFloat()
            stripePaint.color = AppPrefs.idleBarStripeColor(this@FloatBallService)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width <= 0 || height <= 0) return
            val border = borderPaint.strokeWidth
            val bounds = RectF(
                border / 2f,
                border / 2f,
                width - border / 2f,
                height - border / 2f
            )
            val radius = minOf(width, height) / 2f
            canvas.drawRoundRect(bounds, radius, radius, backgroundPaint)
            if (border > 0f) {
                canvas.drawRoundRect(bounds, radius, radius, borderPaint)
            }
            if (AppPrefs.idleBarStripeEnabled(this@FloatBallService)) {
                val lineWidth = dp(AppPrefs.idleBarStripeThickness(this@FloatBallService))
                    .toFloat().coerceAtMost((width - border * 2f).coerceAtLeast(1f))
                val inset = (border + dp(5).toFloat()).coerceAtMost(height / 3f)
                val lineLength = dp(AppPrefs.idleBarStripeLength(this@FloatBallService))
                    .toFloat().coerceAtMost((height - inset * 2f).coerceAtLeast(1f))
                val centerX = width / 2f
                val centerY = height / 2f
                canvas.drawRoundRect(
                    RectF(
                        centerX - lineWidth / 2f,
                        centerY - lineLength / 2f,
                        centerX + lineWidth / 2f,
                        centerY + lineLength / 2f
                    ),
                    lineWidth / 2f,
                    lineWidth / 2f,
                    stripePaint
                )
            }
        }
    }

    private class FloatBallIconView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        /**
         * Default ball face. Same artwork as the launcher icon, but full-bleed
         * so the corner slider can clip it into a circle or a squircle.
         */
        private val defaultIconBitmap: Bitmap? by lazy {
            BitmapFactory.decodeResource(resources, R.drawable.panels_assistive_ball)
        }
        private val iconHandler = Handler(Looper.getMainLooper())
        private var sourceMode = AppPrefs.FloatBallIconMode.STATIC
        private var cropScale = 1f
        private var cropOffsetX = 0f
        private var cropOffsetY = 0f
        private var cropCorner = 70
        private var sourceUris: List<String> = emptyList()
        private var slideshowActive = false
        private var currentIndex = 0
        private var bitmap: Bitmap? = null
        private var animatedDrawable: AnimatedImageDrawable? = null
        private var fallbackMovie: Movie? = null
        private var animationStart = SystemClock.uptimeMillis()
        private var playing = false
        private var screenOn = true
        private var cornerPercent = 100
        private var lastInteraction = SystemClock.uptimeMillis()
        // Custom background/border around the ball, mirroring the arc menu
        // buttons; defaults keep the plain transparent default icon.
        private var backgroundEnabled = false
        private var backgroundColor = Color.TRANSPARENT
        private var borderEnabled = false
        private var borderWidthPx = 0
        // True while a panel/menu is open: the default ball swaps its ring for
        // a close glyph. A user-supplied image always wins over the glyph.
        private var closeState = false
        private var arbitraryIcon = false
        private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        private val animationTick = object : Runnable {
            override fun run() {
                if (!playing || !screenOn || sourceMode != AppPrefs.FloatBallIconMode.GIF) return
                invalidate()
                iconHandler.postDelayed(this, 100L)
            }
        }

        private val idleStopRunnable = Runnable {
            if (playing &&
                AppPrefs.floatBallGifPlayEnabled(context) &&
                AppPrefs.floatBallGifPauseWhenIdle(context) &&
                elapsedSinceInteraction() >= AppPrefs.floatBallGifIdleSeconds(context) * 1000L
            ) {
                stopGifToFirstFrame()
            }
        }

        private val slideshowRunnable = object : Runnable {
            override fun run() {
                if ((!screenOn && AppPrefs.floatBallSlideshowPauseWhenScreenOff(context)) ||
                    !slideshowActive ||
                    sourceUris.size < 2
                ) return
                currentIndex = (currentIndex + 1) % sourceUris.size
                loadStaticBitmap()
                iconHandler.postDelayed(
                    this,
                    AppPrefs.floatBallSlideshowIntervalMs(context)
                )
            }
        }

        fun setCornerPercent(percent: Int) {
            cornerPercent = percent.coerceIn(0, 100)
            invalidate()
        }

        fun setCloseState(active: Boolean) {
            if (closeState == active) return
            closeState = active
            invalidate()
        }

        fun setIconSources(context: Context) {
            stopAllPlayback()
            sourceMode = if (AppPrefs.floatBallUsesDefaultIcon(context)) {
                AppPrefs.FloatBallIconMode.STATIC
            } else AppPrefs.floatBallIconMode(context)
            val crop = AppPrefs.floatBallCrop(context, sourceMode)
            cropScale = crop.scale
            cropOffsetX = crop.x
            cropOffsetY = crop.y
            cropCorner = crop.corner
            setCornerPercent(cropCorner)
            val slideshowUris = AppPrefs.floatBallSlideshowUris(context)
            slideshowActive = sourceMode == AppPrefs.FloatBallIconMode.STATIC &&
                AppPrefs.floatBallSlideshowEnabled(context) &&
                slideshowUris.size >= 2
            sourceUris = when {
                slideshowActive -> slideshowUris
                AppPrefs.floatBallUsesDefaultIcon(context) -> emptyList()
                sourceMode == AppPrefs.FloatBallIconMode.GIF ->
                    listOfNotNull(AppPrefs.floatBallGifUri(context))
                else -> AppPrefs.floatBallStaticUris(context)
            }
            updateAppearance(context)
            arbitraryIcon = sourceUris.isNotEmpty()
            currentIndex = 0
            if (sourceMode == AppPrefs.FloatBallIconMode.GIF) {
                loadGifFirstFrame()
                if (AppPrefs.floatBallGifPlayEnabled(context)) startGifIfAllowed()
            } else {
                loadStaticBitmap()
                if (slideshowActive) startSlideshowIfAllowed()
            }
        }

        fun updateAppearance(context: Context) {
            setCornerPercent(AppPrefs.floatBallCorner(context))
            backgroundEnabled = AppPrefs.floatBallBackgroundEnabled(context)
            backgroundColor = AppPrefs.floatBallBackgroundColor(context)
            borderEnabled = AppPrefs.floatBallBorderEnabled(context)
            borderWidthPx = (AppPrefs.floatBallBorderWidth(context) *
                resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
            invalidate()
        }

        fun onUserInteraction() {
            lastInteraction = SystemClock.uptimeMillis()
            if (sourceMode == AppPrefs.FloatBallIconMode.GIF &&
                AppPrefs.floatBallGifPlayEnabled(context)
            ) {
                if (!playing) startGifIfAllowed()
                scheduleGifIdleStop()
            }
        }

        fun onScreenOff() {
            screenOn = false
            // GIF always stops on screen-off. Slideshow can be explicitly allowed
            // to continue by the user, although the battery-friendly default is ON.
            stopAnimationOnly()
            if (AppPrefs.floatBallSlideshowPauseWhenScreenOff(context)) {
                cancelSlideshow()
            } else if (slideshowActive) {
                startSlideshowIfAllowed()
            }
        }

        fun onScreenOn() {
            screenOn = true
            lastInteraction = SystemClock.uptimeMillis()
            if (sourceMode == AppPrefs.FloatBallIconMode.GIF &&
                AppPrefs.floatBallGifPlayEnabled(context)
            ) {
                loadGifFirstFrame()
            } else {
                loadStaticBitmap()
            }
            if (slideshowActive) startSlideshowIfAllowed()
        }

        fun setAnimationFrozen(frozen: Boolean) {
            if (frozen) {
                stopAnimationOnly()
            } else if (screenOn) {
                if (sourceMode == AppPrefs.FloatBallIconMode.GIF &&
                    AppPrefs.floatBallGifPlayEnabled(context)
                ) {
                    startGifIfAllowed()
                } else if (slideshowActive) {
                    startSlideshowIfAllowed()
                }
            }
        }

        private fun elapsedSinceInteraction() =
            SystemClock.uptimeMillis() - lastInteraction

        private fun scheduleGifIdleStop() {
            iconHandler.removeCallbacks(idleStopRunnable)
            if (AppPrefs.floatBallGifPauseWhenIdle(context)) {
                iconHandler.postDelayed(
                    idleStopRunnable,
                    AppPrefs.floatBallGifIdleSeconds(context) * 1000L
                )
            }
        }

        private fun startGifIfAllowed() {
            if (!screenOn ||
                sourceMode != AppPrefs.FloatBallIconMode.GIF ||
                !AppPrefs.floatBallGifPlayEnabled(context) ||
                sourceUris.isEmpty()
            ) return

            if (animatedDrawable == null && fallbackMovie == null) loadGifAnimated()
            if (animatedDrawable != null) {
                animatedDrawable?.start()
                playing = true
            } else if (fallbackMovie != null) {
                animationStart = SystemClock.uptimeMillis()
                playing = true
            }
            if (!playing) return
            iconHandler.removeCallbacks(animationTick)
            iconHandler.post(animationTick)
            scheduleGifIdleStop()
            invalidate()
        }

        private fun stopGifToFirstFrame() {
            stopAnimationOnly()
            loadGifFirstFrame()
        }

        private fun stopAnimationOnly() {
            playing = false
            iconHandler.removeCallbacks(animationTick)
            iconHandler.removeCallbacks(idleStopRunnable)
            animatedDrawable?.stop()
            animatedDrawable?.callback = null
            animatedDrawable = null
            fallbackMovie = null
            invalidate()
        }

        private fun stopAllPlayback() {
            stopAnimationOnly()
            cancelSlideshow()
            bitmap?.recycle()
            bitmap = null
        }

        private fun startSlideshowIfAllowed() {
            if ((!screenOn && AppPrefs.floatBallSlideshowPauseWhenScreenOff(context)) ||
                !slideshowActive ||
                sourceUris.size < 2
            ) return
            cancelSlideshow()
            iconHandler.postDelayed(
                slideshowRunnable,
                AppPrefs.floatBallSlideshowIntervalMs(context)
            )
        }

        private fun cancelSlideshow() {
            iconHandler.removeCallbacks(slideshowRunnable)
        }

        private fun loadStaticBitmap() {
            stopAnimationOnly()
            bitmap?.recycle()
            bitmap = null
            val uri = sourceUris.getOrNull(currentIndex) ?: return
            bitmap = decodeBitmapForView(Uri.parse(uri))
            invalidate()
        }

        private fun loadGifFirstFrame() {
            stopAnimationOnly()
            bitmap?.recycle()
            bitmap = null
            val uri = sourceUris.firstOrNull()?.let(Uri::parse) ?: return
            bitmap = decodeBitmapForView(uri)
            invalidate()
        }

        private fun loadGifAnimated() {
            val uri = sourceUris.firstOrNull()?.let(Uri::parse) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                        val target = maxOf(width, height, dp(48))
                        val size = info.size
                        val scale = minOf(
                            target.toFloat() / size.width.coerceAtLeast(1),
                            target.toFloat() / size.height.coerceAtLeast(1)
                        )
                        decoder.setTargetSize(
                            (size.width * scale).toInt().coerceAtLeast(1),
                            (size.height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                    if (drawable is AnimatedImageDrawable) {
                        drawable.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE)
                        drawable.callback = this
                        animatedDrawable = drawable
                        bitmap?.recycle()
                        bitmap = null
                        return
                    }
                } catch (error: Exception) {
                    Log.w("FloatBallIcon", "Animated GIF decode failed; using legacy decoder", error)
                }
            }
            try {
                context.contentResolver.openInputStream(uri)?.use {
                    fallbackMovie = Movie.decodeStream(it)
                }
                bitmap?.recycle()
                bitmap = null
            } catch (error: Exception) {
                Log.e("FloatBallIcon", "Cannot decode GIF", error)
                fallbackMovie = null
            }
        }

        private fun decodeBitmapForView(uri: Uri): Bitmap? {
            return try {
                val target = maxOf(width, height, dp(48))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val size = info.size
                        val scale = minOf(
                            target.toFloat() / size.width.coerceAtLeast(1),
                            target.toFloat() / size.height.coerceAtLeast(1)
                        )
                        decoder.setTargetSize(
                            (size.width * scale).toInt().coerceAtLeast(1),
                            (size.height * scale).toInt().coerceAtLeast(1)
                        )
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_LOW_RAM
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    val longest = maxOf(bounds.outWidth, bounds.outHeight)
                    var sample = 1
                    while (longest > target * sample * 2 && sample < 32) sample *= 2
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(
                            it,
                            null,
                            BitmapFactory.Options().apply {
                                inSampleSize = sample
                                inPreferredConfig = Bitmap.Config.RGB_565
                            }
                        )
                    }
                }
            } catch (error: Exception) {
                Log.e("FloatBallIcon", "Cannot decode icon", error)
                null
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            drawBallArtwork(canvas)
        }

        private fun ballShapePath(): android.graphics.Path {
            val clipRadius = width * 0.5f * cornerPercent / 100f
            return android.graphics.Path().apply {
                addRoundRect(
                    RectF(0f, 0f, width.toFloat(), height.toFloat()),
                    clipRadius,
                    clipRadius,
                    android.graphics.Path.Direction.CW
                )
            }
        }

        private fun drawBallArtwork(canvas: Canvas) {
            val saveCount = canvas.save()
            val clipPath = ballShapePath()
            canvas.clipPath(clipPath)
            if (backgroundEnabled) {
                backgroundPaint.style = Paint.Style.FILL
                backgroundPaint.color = backgroundColor
                canvas.drawPath(clipPath, backgroundPaint)
            }
            if (closeState && !arbitraryIcon) {
                drawCloseGlyph(canvas)
            } else {
                drawBallContent(canvas)
            }
            canvas.restoreToCount(saveCount)
            if (borderEnabled) drawBallBorder(canvas)
        }

        /** White X shown while a panel/menu is open, so a tap reads as "close". */
        private fun drawCloseGlyph(canvas: Canvas) {
            val inset = width * 0.36f
            glyphPaint.strokeWidth = width * 0.05f
            glyphPaint.color = Color.WHITE
            canvas.drawLine(inset, inset, width - inset, height - inset, glyphPaint)
            canvas.drawLine(width - inset, inset, inset, height - inset, glyphPaint)
        }

        private fun drawBallBorder(canvas: Canvas) {
            val radius = width * 0.5f * cornerPercent / 100f
            val half = borderWidthPx / 2f
            backgroundPaint.style = Paint.Style.STROKE
            backgroundPaint.strokeWidth = borderWidthPx.toFloat()
            backgroundPaint.color = Color.argb(200, 225, 238, 250)
            canvas.drawRoundRect(
                RectF(half, half, width - half, height - half),
                (radius - half).coerceAtLeast(0f),
                (radius - half).coerceAtLeast(0f),
                backgroundPaint
            )
        }

        private fun drawBallContent(canvas: Canvas) {
            val drawable = animatedDrawable
            if (drawable != null && playing) {
                val iw = drawable.intrinsicWidth.coerceAtLeast(1)
                val ih = drawable.intrinsicHeight.coerceAtLeast(1)
                val scale = maxOf(width.toFloat() / iw, height.toFloat() / ih) * cropScale
                val dw = iw * scale
                val dh = ih * scale
                val cx = width / 2f + cropOffsetX * width / 2f
                val cy = height / 2f + cropOffsetY * height / 2f
                canvas.save()
                canvas.translate(cx - dw / 2f, cy - dh / 2f)
                drawable.setBounds(0, 0, dw.toInt().coerceAtLeast(1), dh.toInt().coerceAtLeast(1))
                drawable.draw(canvas)
                canvas.restore()
                return
            }

            val movie = fallbackMovie
            if (movie != null && playing) {
                val duration = movie.duration().coerceAtLeast(1)
                val position =
                    ((SystemClock.uptimeMillis() - animationStart) % duration).toInt()
                movie.setTime(position)
                val scale = maxOf(
                    width.toFloat() / movie.width().coerceAtLeast(1),
                    height.toFloat() / movie.height().coerceAtLeast(1)
                ) * cropScale
                val drawWidth = movie.width() * scale
                val drawHeight = movie.height() * scale
                val cx = width / 2f + cropOffsetX * width / 2f
                val cy = height / 2f + cropOffsetY * height / 2f
                canvas.save()
                canvas.translate(cx - drawWidth / 2f, cy - drawHeight / 2f)
                canvas.scale(scale, scale)
                movie.draw(canvas, 0f, 0f, paint)
                canvas.restore()
                return
            }

            bitmap?.let { image ->
                val scale = maxOf(
                    width.toFloat() / image.width.coerceAtLeast(1),
                    height.toFloat() / image.height.coerceAtLeast(1)
                ) * cropScale
                val drawWidth = image.width * scale
                val drawHeight = image.height * scale
                val cx = width / 2f + cropOffsetX * width / 2f
                val cy = height / 2f + cropOffsetY * height / 2f
                canvas.drawBitmap(
                    image,
                    null,
                    RectF(
                        cx - drawWidth / 2f, cy - drawHeight / 2f,
                        cx + drawWidth / 2f, cy + drawHeight / 2f
                    ),
                    paint
                )
                return
            }

            // Default face: the app artwork, decoded from a real image so the
            // look can be swapped without touching code. The bitmap is
            // full-bleed, so the corner slider owns the silhouette: 100% is a
            // true circle (fresh install) and lower values round the corners
            // back into a squircle.
            val icon = defaultIconBitmap
            if (icon != null) {
                val inset = width * 0.18f
                canvas.drawBitmap(
                    icon,
                    null,
                    RectF(inset, inset, width - inset, height - inset),
                    paint
                )
            }
        }

        override fun invalidateDrawable(drawable: Drawable) {
            super.invalidateDrawable(drawable)
            invalidate()
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (sourceMode == AppPrefs.FloatBallIconMode.GIF) {
                if (AppPrefs.floatBallGifPlayEnabled(context)) startGifIfAllowed()
            } else if (slideshowActive) {
                startSlideshowIfAllowed()
            }
            invalidate()
        }

        /** Frees image memory only when the service is actually discarding this view. */
        fun dispose() {
            stopAllPlayback()
        }

        override fun onDetachedFromWindow() {
            // A blur-surface update temporarily reorders this view in WindowManager.
            // Keep its decoded bitmap so reattaching it cannot fall back to the app icon.
            stopAnimationOnly()
            cancelSlideshow()
            super.onDetachedFromWindow()
        }

        private fun dp(value: Int) =
            (value * resources.displayMetrics.density).toInt()
    }

    companion object {
        const val ACTION_STOP = "com.manh.panelsassistive.action.STOP_FLOAT_BALL"
        const val ACTION_SHOW_POPUP = "com.manh.panelsassistive.action.SHOW_WIDGET_POPUP"
        const val ACTION_HIDE_POPUP = "com.manh.panelsassistive.action.HIDE_WIDGET_POPUP"
        /** Hides the panel over a dialog activity; ACTION_REFRESH_WIDGETS restores it. */
        const val ACTION_HIDE_POPUP_TEMPORARY =
            "com.manh.panelsassistive.action.HIDE_POPUP_TEMPORARY"
        const val ACTION_REFRESH_WIDGETS = "com.manh.panelsassistive.action.REFRESH_WIDGETS"
        /** Marker item that draws a + on an empty ring-menu slot while editing. */
        const val ACTION_REFRESH_PANEL_LAYOUT =
            "com.manh.panelsassistive.action.REFRESH_PANEL_LAYOUT"
        const val ACTION_UPDATE_FLOAT_BALL = "com.manh.panelsassistive.action.UPDATE_FLOAT_BALL"
        const val ACTION_UPDATE_FLOAT_BALL_APPEARANCE = "com.manh.panelsassistive.action.UPDATE_FLOAT_BALL_APPEARANCE"
        const val ACTION_UPDATE_IDLE_MODE = "com.manh.panelsassistive.action.UPDATE_IDLE_MODE"
        const val ACTION_UPDATE_POPUP_APPEARANCE =
            "com.manh.panelsassistive.action.UPDATE_POPUP_APPEARANCE"
        private const val IDLE_TRANSITION_MS = 260L
        private const val MEDIA_VOLUME_RELEASE_DELAY_MS = 500L
        /** Small pause so the removed overlay windows are gone before the scan. */
        private const val SCREEN_SEARCH_HIDE_DELAY_MS = 120L
        /** The scan grabs its screenshot right after the trigger; restore afterwards. */
        private const val SCREEN_SEARCH_RESTORE_DELAY_MS = 2200L
        const val ACTION_SHOW_BRIGHTNESS_SLIDER = "com.manh.panelsassistive.action.SHOW_BRIGHTNESS_SLIDER"
        const val ACTION_SHOW_RADIAL_MENU = "com.manh.panelsassistive.action.SHOW_RADIAL_MENU"
        /** Starts or keeps this service only for the edge handle. */
        const val ACTION_SYNC_OVERLAYS = "com.manh.panelsassistive.action.SYNC_OVERLAYS"
        private const val ACTION_RECORDING_STARTED = "com.manh.panelsassistive.action.RECORDING_STARTED"
        private const val ACTION_RECORDING_STOPPED = "com.manh.panelsassistive.action.RECORDING_STOPPED"
        private const val ACTION_RECORDING_PAUSED = "com.manh.panelsassistive.action.RECORDING_PAUSED"
        private const val EXTRA_RECORDING_PAUSED =
            "com.manh.panelsassistive.extra.RECORDING_PAUSED"
        private const val ACTION_TOGGLE_FLASHLIGHT = "com.manh.panelsassistive.action.TOGGLE_FLASHLIGHT"
        private const val ACTION_PAUSE_ACCESSIBILITY =
            "com.manh.panelsassistive.action.PAUSE_ACCESSIBILITY"
        const val WIDGET_HOST_ID = 0x5041
        private const val TAG = "FloatBallService"
        /**
         * Side panel release spring: soft and bounce free, so the panel eases
         * back in one slow sweep instead of snapping and looking stuck. A
         * damping of 1 stops the motion exactly at the target, and the low
         * stiffness spreads the travel over a longer, even glide.
         */
        private const val SIDE_SPRING_DAMPING = 1f
        private const val SIDE_SPRING_STIFFNESS_OPEN = 170f
        private const val SIDE_SPRING_STIFFNESS_CLOSE = 220f
        /** Cap on release speed, in panel widths per second. */
        private const val MAX_SLIDE_SPEED = 6f
        private const val NOTIFICATION_ID = 41
        private const val HIDE_NOTIFICATION_ID = 42
        private const val FULLSCREEN_NOTIFICATION_ID = 43
        private const val ACTION_CANCEL_HIDE =
            "com.manh.panelsassistive.action.CANCEL_HIDE_BALL"
        private const val ACTION_FULLSCREEN_SHOW_ONCE =
            "com.manh.panelsassistive.action.FULLSCREEN_SHOW_ONCE"
        private const val ACTION_DISABLE_FULLSCREEN_HIDE =
            "com.manh.panelsassistive.action.DISABLE_FULLSCREEN_HIDE"
        @Volatile
        var running: Boolean = false
            private set

        /** Live service, so the edge handle can slide the side panel in step. */
        @Volatile
        private var instance: FloatBallService? = null

        /** Builds the side panel off screen; false when a panel is already open. */
        fun beginEdgePanelDrag(): Boolean = instance?.beginEdgePanelDragInternal() ?: false

        /**
         * Builds the side panel off screen on touch down, so the drag starts on
         * a ready panel. True when a panel is waiting at the edge.
         */
        fun prepareEdgePanel(): Boolean = instance?.prepareEdgePanelInternal() ?: false

        /**
         * Long press on the side handle: opens the side panel tools, or closes
         * them when the panel is already being edited.
         */
        fun toggleSidePanelEditMode(): Boolean =
            instance?.toggleSidePanelEditModeInternal() ?: false

        /** Slides the side panel out by [inwardPx] pixels from the edge. */
        fun dragEdgePanel(inwardPx: Float) {
            instance?.dragEdgePanelInternal(inwardPx)
        }

        /** Keeps the panel open past a third of its width, otherwise closes it. */
        fun endEdgePanelDrag(inwardPx: Float, velocityPx: Float = 0f) {
            instance?.endEdgePanelDragInternal(inwardPx, velocityPx)
        }

        fun cancelEdgePanelDrag() {
            instance?.cancelEdgePanelDragInternal()
        }

        fun closePanelsThenPauseAccessibility(context: Context) {
            if (!running || !AppPrefs.hasOverlayPermission(context)) {
                AccessibilityActionService.pauseOrOpenSettings(context)
                return
            }
            try {
                start(context, ACTION_PAUSE_ACCESSIBILITY)
            } catch (error: SecurityException) {
                Log.e(TAG, "Unable to close the panel before pausing Accessibility", error)
                AccessibilityActionService.pauseOrOpenSettings(context)
            } catch (error: IllegalStateException) {
                Log.e(TAG, "Float Ball service is unavailable while pausing Accessibility", error)
                AccessibilityActionService.pauseOrOpenSettings(context)
            }
        }

        const val ACTION_SHOW_EXPANSION_PANEL = "com.manh.panelsassistive.action.SHOW_EXPANSION_PANEL"
        const val ACTION_REFRESH_FLOAT_BALL_ICON = "com.manh.panelsassistive.action.REFRESH_FLOAT_BALL_ICON"
        const val ACTION_SCREEN_SEARCH = "com.manh.panelsassistive.action.SCREEN_SEARCH"
        const val EXTRA_PANEL_ID = "com.manh.panelsassistive.extra.PANEL_ID"
        const val EXTRA_PANEL_SIDE = "com.manh.panelsassistive.extra.PANEL_SIDE"
        /** Side panel edge values; match [AppPrefs.sidePanelEdge]. */
        const val EDGE_SIDE_LEFT = 0
        const val EXTRA_HIDE_MINUTES = "com.manh.panelsassistive.extra.HIDE_MINUTES"
        private const val ACTION_HIDE_BALL = "com.manh.panelsassistive.action.HIDE_BALL"

        fun start(
            context: Context,
            action: String? = null,
            panelId: String? = null,
            side: Boolean = false
        ) {
            if (!AppPrefs.hasOverlayPermission(context)) {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return
            }
            // Keep the main switch in sync immediately, before the service starts.
            if (action == null) AppPrefs.setFloatBallEnabled(context, true)
            val intent = Intent(context, FloatBallService::class.java).apply {
                this.action = action
                if (panelId != null) putExtra(EXTRA_PANEL_ID, panelId)
                if (side) putExtra(EXTRA_PANEL_SIDE, true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        /** Hides the running ball for [minutes]; it returns when the time is up. */
        fun hideFor(context: Context, minutes: Int) {
            if (!running || minutes <= 0) return
            context.startService(
                Intent(context, FloatBallService::class.java).apply {
                    action = ACTION_HIDE_BALL
                    putExtra(EXTRA_HIDE_MINUTES, minutes)
                }
            )
        }

        private enum class PopupIcon {
            WIDGETS,
            APPS,
            SHORTCUTS,
            ADD,
            CLOSE,
            BRIGHTNESS,
            ALARM,
            NOTIFICATION,
            RING,
            MEDIA,
            RESIZE,
            MOVE,
            CHEVRON_UP
        }

        private class PopupIconView(
            context: Context,
            private val icon: PopupIcon
        ) : LucideGlyphView(context, iconName(icon), Color.WHITE) {
            fun setIcon(expanded: Boolean) {
                setIconName(if (expanded) "chevron-up" else "chevron-down")
            }
            companion object {
                private fun iconName(icon: PopupIcon): String = when (icon) {
                    PopupIcon.WIDGETS -> "panels-top-left"
                    PopupIcon.APPS -> "grid-2x2"
                    PopupIcon.SHORTCUTS -> "corner-up-right"
                    PopupIcon.ADD -> "plus"
                    PopupIcon.CLOSE -> "x"
                    PopupIcon.BRIGHTNESS -> "sun"
                    PopupIcon.ALARM -> "alarm-clock"
                    PopupIcon.NOTIFICATION -> "bell"
                    PopupIcon.RING -> "phone"
                    PopupIcon.MEDIA -> "music-2"
                    PopupIcon.RESIZE -> "expand"
                    PopupIcon.MOVE -> "move"
                    PopupIcon.CHEVRON_UP -> "chevron-up"
                }
            }
        }

        fun stop(context: Context) {
            AppPrefs.setFloatBallEnabled(context, false)
            // The edge handle runs in this service too. Keep it while it is on.
            if (running && EdgeSidebarPrefs.enabled(context)) {
                runCatching { start(context, ACTION_STOP) }
                return
            }
            context.stopService(Intent(context, FloatBallService::class.java))
        }

        /** Rebuilds the ball when the Accessibility display level changes. */
        fun refreshOverlayLevel(context: Context) {
            if (!running) return
            try {
                val intent = Intent(context, FloatBallService::class.java).apply {
                    action = ACTION_UPDATE_FLOAT_BALL
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (error: Exception) {
                Log.w(TAG, "Unable to refresh float ball overlay level", error)
            }
        }

        /**
         * Starts or ends the recording controls. A recording also brings the
         * service up, so the ball and its box work while the ball is off.
         */
        fun setRecordingControlsVisible(
            context: Context,
            visible: Boolean,
            paused: Boolean = false
        ) {
            val intent = Intent(context, FloatBallService::class.java).apply {
                action = if (visible) ACTION_RECORDING_STARTED else ACTION_RECORDING_STOPPED
                putExtra(EXTRA_RECORDING_PAUSED, paused)
            }
            if (running) {
                context.startService(intent)
                return
            }
            if (!visible || !AppPrefs.hasOverlayPermission(context)) return
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (error: Exception) {
                Log.w(TAG, "Unable to show the recording controls", error)
            }
        }

        /** Tells the box whether the recording is paused, for the shared button. */
        fun setRecordingControlsPaused(context: Context, paused: Boolean) {
            if (!running) return
            context.startService(
                Intent(context, FloatBallService::class.java).apply {
                    action = ACTION_RECORDING_PAUSED
                    putExtra(EXTRA_RECORDING_PAUSED, paused)
                }
            )
        }

        fun toggleFlashlight(context: Context) {
            val intent = Intent(context, FloatBallService::class.java).apply {
                action = ACTION_TOGGLE_FLASHLIGHT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun refreshPopupAppearance(context: Context) {
            if (!running) return
            context.startService(
                Intent(context, FloatBallService::class.java).apply {
                    action = ACTION_UPDATE_POPUP_APPEARANCE
                }
            )
        }

        fun refreshPanelLayout(context: Context) {
            if (!running) return
            context.startService(
                Intent(context, FloatBallService::class.java).apply {
                    action = ACTION_REFRESH_PANEL_LAYOUT
                }
            )
        }
    }
}
