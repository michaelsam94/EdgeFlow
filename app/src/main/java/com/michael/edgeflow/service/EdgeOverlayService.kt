package com.michael.edgeflow.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.media.AudioManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Vibrator
import android.os.VibrationEffect
import android.util.DisplayMetrics
import android.view.*
import android.view.accessibility.AccessibilityEvent
import com.michael.edgeflow.EdgeFlowApplication
import com.michael.edgeflow.data.EdgeFlowRepository
import com.michael.edgeflow.model.EdgeZone
import com.michael.edgeflow.model.GestureAction
import com.michael.edgeflow.model.PieMenuItem
import com.michael.edgeflow.model.ScreenEdge
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flowOn
import kotlin.math.*

class EdgeOverlayService : AccessibilityService() {

    private lateinit var repository: EdgeFlowRepository
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var windowManager: WindowManager? = null

    private var leftHandle: EdgeHandleView? = null
    private var rightHandle: EdgeHandleView? = null
    private var pieMenuLayout: PieMenuLayout? = null

    // Dedicated thread for gesture calculations to avoid main thread lag
    private lateinit var gestureThread: HandlerThread
    private lateinit var gestureHandler: Handler

    private var cachedZones = listOf<EdgeZone>()
    private var cachedPieItems = listOf<PieMenuItem>()

    override fun onCreate() {
        super.onCreate()
        repository = EdgeFlowApplication.getRepository()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        gestureThread = HandlerThread("EdgeGestureCalcThread").apply { start() }
        gestureHandler = Handler(gestureThread.looper)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository.setServiceActive(true)

        serviceScope.launch(Dispatchers.IO) {
            repository.ensureDefaultEdgeConfiguration()
        }

        // Draw handles
        recreateHandles()

        // Reactive stream subscription for configuration updates
        serviceScope.launch {
            repository.observeZones
                .flowOn(Dispatchers.IO)
                .collect { zones ->
                    cachedZones = zones
                    leftHandle?.updateZones(zones.filter { it.edge == ScreenEdge.LEFT })
                    rightHandle?.updateZones(zones.filter { it.edge == ScreenEdge.RIGHT })
                }
        }

        serviceScope.launch {
            repository.observePieItems
                .flowOn(Dispatchers.IO)
                .collect { items ->
                    cachedPieItems = items
                }
        }
    }

    private fun recreateHandles() {
        // Remove existing if any
        removeHandles()

        val wm = windowManager ?: return

        val lh = EdgeHandleView(this, ScreenEdge.LEFT).apply {
            updateZones(cachedZones.filter { it.edge == ScreenEdge.LEFT })
        }
        val rh = EdgeHandleView(this, ScreenEdge.RIGHT).apply {
            updateZones(cachedZones.filter { it.edge == ScreenEdge.RIGHT })
        }

        leftHandle = lh
        rightHandle = rh

        val handleWidth = repository.getHandleWidth()
        val leftParams = WindowManager.LayoutParams(
            handleWidth,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.FILL_VERTICAL
        }

        val rightParams = WindowManager.LayoutParams(
            handleWidth,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.FILL_VERTICAL
        }

        runCatching {
            wm.addView(lh, leftParams)
            wm.addView(rh, rightParams)
        }
    }

    private fun removeHandles() {
        val wm = windowManager ?: return
        leftHandle?.let { runCatching { wm.removeView(it) } }
        rightHandle?.let { runCatching { wm.removeView(it) } }
        leftHandle = null
        rightHandle = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        repository.setServiceActive(false)
        removeHandles()
        pieMenuLayout?.dismiss()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        repository.setServiceActive(false)
        removeHandles()
        pieMenuLayout?.dismiss()
        gestureThread.quitSafely()
        super.onDestroy()
    }

    // Handles trigger resolution
    fun handleTriggerAction(edge: ScreenEdge, yFraction: Float, startX: Float, startY: Float, swipeAndHold: Boolean) {
        val matchingZone = cachedZones.firstOrNull { zone ->
            zone.edge == edge && yFraction >= zone.startFraction && yFraction <= zone.endFraction
        }

        val resolvedAction = matchingZone?.action ?: when {
            // default fallback if zones don't cover it
            edge == ScreenEdge.LEFT -> GestureAction.Back
            else -> GestureAction.Home
        }

        if (swipeAndHold) {
            // Trigger circular pie menu if that is what the zone suggests or as a powerful default
            triggerPieMenu(startX, startY, edge)
        } else {
            // Direct Action Launch
            executeAction(resolvedAction)
            // Log it in database back-channel off-thread
            serviceScope.launch(Dispatchers.IO) {
                repository.logGesture(edge, yFraction, 0f, resolvedAction)
            }
        }
    }

    private fun triggerPieMenu(anchorX: Float, anchorY: Float, edge: ScreenEdge) {
        serviceScope.launch(Dispatchers.Main) {
            pieMenuLayout?.dismiss()

            val menuItems = cachedPieItems.ifEmpty {
                // compile-safe default items in case db init is slow
                listOf(
                    PieMenuItem("back", "Back", GestureAction.Back, 0f),
                    PieMenuItem("home", "Home", GestureAction.Home, 45f),
                    PieMenuItem("recents", "Recents", GestureAction.Recents, 90f),
                    PieMenuItem("shade", "Notifications", GestureAction.Notifications, 135f),
                    PieMenuItem("volume_up", "Vol +", GestureAction.VolumeUp, 180f)
                )
            }

            pieMenuLayout = PieMenuLayout(this@EdgeOverlayService, anchorX, anchorY, edge, menuItems) { selectedItem ->
                executeAction(selectedItem.action)
                serviceScope.launch(Dispatchers.IO) {
                    repository.logGesture(edge, anchorY / resources.displayMetrics.heightPixels, 0f, selectedItem.action)
                }
            }
            pieMenuLayout?.show()
        }
    }

    private fun executeAction(action: GestureAction) {
        // Haptic pulse
        if (repository.isHapticEnabled()) {
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.let {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    it.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    it.vibrate(35)
                }
            }
        }

        when (action) {
            is GestureAction.Back -> performGlobalAction(GLOBAL_ACTION_BACK)
            is GestureAction.Home -> performGlobalAction(GLOBAL_ACTION_HOME)
            is GestureAction.Recents -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            is GestureAction.Notifications -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            is GestureAction.QuickSettings -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            is GestureAction.SplitScreen -> {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                }
            }
            is GestureAction.VolumeUp -> {
                val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            }
            is GestureAction.VolumeDown -> {
                val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            }
            is GestureAction.OpenPieMenu -> {
                // If direct zone mapped open pie menu immediately
                val metrics = resources.displayMetrics
                val edgeCenterY = metrics.heightPixels / 2f
                triggerPieMenu(if (action.menuId == "RIGHT") metrics.widthPixels.toFloat() else 0f, edgeCenterY, if (action.menuId == "RIGHT") ScreenEdge.RIGHT else ScreenEdge.LEFT)
            }
            is GestureAction.LaunchApp -> {
                val launchIntent = packageManager.getLaunchIntentForPackage(action.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launchIntent)
                }
            }
        }
    }

    // -------------------------------------------------------------
    // CLASS: EdgeHandleView - Transparent sidebar drag handlers
    // -------------------------------------------------------------
    @SuppressLint("ViewConstructor")
    inner class EdgeHandleView(context: Context, val edge: ScreenEdge) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var activeZones = listOf<EdgeZone>()
        private var downX = 0f
        private var downY = 0f
        private var isGestureActive = false
        private var isHoldTriggered = false

        private val swipeThresholdPx = 40f
        private val holdTimeoutMs = 280L

        private val holdRunnable = Runnable {
            isHoldTriggered = true
            // Trigger feedback
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.let {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    it.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    it.vibrate(50)
                }
            }
            val yFrac = downY / height.toFloat().coerceAtLeast(1f)
            handleTriggerAction(edge, yFrac, downX, downY, swipeAndHold = true)
        }

        init {
            paint.style = Paint.Style.FILL
        }

        fun updateZones(zones: List<EdgeZone>) {
            activeZones = zones
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!repository.isVisualFeedbackEnabled()) return

            val alpha = (repository.getHandleAlpha() * 255).toInt()
            val colorStr = repository.getHandleColorHex()
            val parsedColor = runCatching { Color.parseColor(colorStr) }.getOrElse { Color.BLUE }

            paint.color = parsedColor
            paint.alpha = alpha

            // Draw handles over configured zones
            activeZones.forEach { zone ->
                val startY = zone.startFraction * height
                val endY = zone.endFraction * height
                canvas.drawRect(0f, startY, width.toFloat(), endY, paint)
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val rawX = event.rawX
            val rawY = event.rawY

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = rawX
                    downY = rawY
                    isGestureActive = true
                    isHoldTriggered = false
                    gestureHandler.postDelayed(holdRunnable, holdTimeoutMs)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!isGestureActive) return true

                    val dx = rawX - downX
                    val dy = rawY - downY

                    // If they swipe inside substantially, we can cancel hold timer and trigger immediate action on release
                    // or if they hold past thresholds, it was triggered.
                    val didExeedThreshold = if (edge == ScreenEdge.LEFT) {
                        dx > swipeThresholdPx
                    } else {
                        dx < -swipeThresholdPx
                    }

                    if (didExeedThreshold && !isHoldTriggered) {
                        // Swipe triggered early, cancel hold wait
                        gestureHandler.removeCallbacks(holdRunnable)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    gestureHandler.removeCallbacks(holdRunnable)
                    if (isGestureActive && !isHoldTriggered) {
                        val dx = rawX - downX
                        val dy = rawY - downY
                        val didSwipe = if (edge == ScreenEdge.LEFT) dx > swipeThresholdPx else dx < -swipeThresholdPx

                        if (didSwipe) {
                            val yFrac = downY / height.toFloat().coerceAtLeast(1f)
                            handleTriggerAction(edge, yFrac, downX, downY, swipeAndHold = false)
                        }
                    }
                    isGestureActive = false
                    isHoldTriggered = false
                }
            }
            return true
        }
    }

    // -------------------------------------------------------------
    // CLASS: PieMenuLayout - Full screen overlay showing radial dial
    // -------------------------------------------------------------
    inner class PieMenuLayout(
        context: Context,
        private val anchorX: Float,
        private val anchorY: Float,
        private val edge: ScreenEdge,
        private val items: List<PieMenuItem>,
        private val onSelect: (PieMenuItem) -> Unit
    ) {

        private val layoutInflater = context.getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        private var overlayView: FullScreenPieMenuView? = null

        fun show() {
            val wm = windowManager ?: return

            overlayView = FullScreenPieMenuView(this@EdgeOverlayService)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )

            runCatching {
                wm.addView(overlayView, params)
            }
        }

        fun dismiss() {
            val wm = windowManager ?: return
            overlayView?.let {
                runCatching { wm.removeView(it) }
            }
            overlayView = null
            pieMenuLayout = null
        }

        // Inside layout: view rendering of Custom Spring Physics + Arc circles
        inner class FullScreenPieMenuView(ctx: Context) : View(ctx) {

            private val backgroundPaint = Paint().apply {
                color = Color.argb(130, 10, 10, 18) // Slate translucent background scrim
            }
            private val centerAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(45, 255, 255, 255)
            }
            private val itemCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }
            private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 36f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            private var animationProgress = 0f
            private val animDurationMs = 200L
            private val animStartMillis = System.currentTimeMillis()
            private var isAnimating = true

            // Touch selection helper
            private var currentFingerX = -1f
            private var currentFingerY = -1f
            private var selectedItemIndex = -1

            private val maxRadius = 320f // Pixels radius from anchor point
            private val itemRadius = 68f
            private val centerRadius = 80f

            init {
                // Keep animating the radial pop-in spring using simple handler ticks
                postInvalidateOnAnimation()
            }

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)

                // Scrim
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)

                // Calculate progress
                val elapsed = System.currentTimeMillis() - animStartMillis
                animationProgress = (elapsed.toFloat() / animDurationMs).coerceAtIn(0f, 1f)
                if (animationProgress < 1f) {
                    isAnimating = true
                    postInvalidateOnAnimation()
                } else {
                    isAnimating = false
                }

                // Spring Ease Out Cubic animation
                val progressEased = 1f - (1f - animationProgress).pow(3)
                val layout = calculateMenuLayout()
                val activeRadius = layout.radius * progressEased

                // Draw central visual anchor circle
                canvas.drawCircle(layout.centerX, layout.centerY, centerRadius * progressEased, centerAccentPaint)

                // Render options
                items.forEachIndexed { index, item ->
                    val itemCenter = calculateItemCenter(index, layout, activeRadius)
                    val itemX = itemCenter.x
                    val itemY = itemCenter.y

                    val isHighlighted = index == selectedItemIndex && !isAnimating

                    // Accent styling
                    val baseColor = repository.getHandleColorHex()
                    val colorInt = runCatching { Color.parseColor(baseColor) }.getOrElse { Color.BLUE }

                    itemCirclePaint.color = if (isHighlighted) {
                        // Intense bright contrast for selected item
                        colorInt
                    } else {
                        // Classic dark M3-slate bubble
                        Color.argb(200, 30, 41, 59)
                    }

                    // Draw option capsule
                    canvas.drawCircle(itemX, itemY, itemRadius, itemCirclePaint)

                    // Draw text label centered below or inside option bubble
                    textPaint.color = if (isHighlighted) Color.WHITE else Color.argb(240, 255, 255, 255)
                    textPaint.textSize = if (isHighlighted) 38f else 32f
                    canvas.drawText(item.label, itemX, itemY + 12f, textPaint)
                }
            }

            @SuppressLint("ClickableViewAccessibility")
            override fun onTouchEvent(event: MotionEvent): Boolean {
                currentFingerX = event.x
                currentFingerY = event.y

                when (event.actionMasked) {
                    MotionEvent.ACTION_MOVE -> {
                        // Determine closest active option item
                        val currentIdx = calculateClosestItem(event.x, event.y)
                        if (currentIdx != selectedItemIndex) {
                            selectedItemIndex = currentIdx
                            invalidate()
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        val finalIndex = calculateClosestItem(event.x, event.y)
                        if (finalIndex != -1) {
                            onSelect(items[finalIndex])
                        }
                        dismiss()
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        dismiss()
                    }
                }
                return true
            }

            private fun calculateClosestItem(touchX: Float, touchY: Float): Int {
                var bestIndex = -1
                var bestDistance = Float.MAX_VALUE

                // Highlight threshold
                val triggerThreshold = 180f

                val layout = calculateMenuLayout()

                items.forEachIndexed { index, _ ->
                    val itemCenter = calculateItemCenter(index, layout, layout.radius)
                    val itemX = itemCenter.x
                    val itemY = itemCenter.y

                    val dist = hypot(touchX - itemX, touchY - itemY)
                    if (dist < triggerThreshold && dist < bestDistance) {
                        bestDistance = dist
                        bestIndex = index
                    }
                }

                // If touch drag didn't reach any item substantially, dismiss safely
                return bestIndex
            }

            private fun calculateMenuLayout(): MenuLayout {
                val horizontalInset = itemRadius + 8f
                val verticalInset = itemRadius + 8f
                val availableRadius = min(
                    maxRadius,
                    ((height.toFloat() - verticalInset * 2f) / 2f).coerceAtLeast(itemRadius)
                )
                val centerX = when (edge) {
                    ScreenEdge.LEFT -> horizontalInset
                    ScreenEdge.RIGHT -> width.toFloat() - horizontalInset
                }
                val minCenterY = verticalInset + availableRadius
                val maxCenterY = height.toFloat() - verticalInset - availableRadius
                val centerY = if (minCenterY <= maxCenterY) {
                    anchorY.coerceAtIn(minCenterY, maxCenterY)
                } else {
                    height.toFloat() / 2f
                }

                return MenuLayout(centerX, centerY, availableRadius)
            }

            private fun calculateItemCenter(index: Int, layout: MenuLayout, radius: Float): PointF {
                val angleFraction = if (items.size > 1) {
                    index.toFloat() / (items.size - 1)
                } else {
                    0.5f
                }

                val angleOffsetRadians = if (edge == ScreenEdge.LEFT) {
                    -Math.PI / 2 + angleFraction * Math.PI
                } else {
                    Math.PI / 2 + angleFraction * Math.PI
                }

                return PointF(
                    layout.centerX + cos(angleOffsetRadians).toFloat() * radius,
                    layout.centerY + sin(angleOffsetRadians).toFloat() * radius
                )
            }
        }
    }
}

private data class MenuLayout(
    val centerX: Float,
    val centerY: Float,
    val radius: Float
)

// Float helper clamp extensions
private fun Float.coerceAtIn(minimumValue: Float, maximumValue: Float): Float {
    return if (this < minimumValue) minimumValue else if (this > maximumValue) maximumValue else this
}
