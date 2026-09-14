package com.assist.remote.support

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.os.Bundle
import java.util.*
import kotlin.math.pow
import kotlin.math.sqrt

class ControlService : AccessibilityService() {

    companion object {
        private var instance: ControlService? = null
        var isSecurityPaused = false
        private var _isRemoteActive = false
        val isRemoteActive get() = _isRemoteActive

        data class StreamPoint(val x: Float, val y: Float, val seq: Int, val t: Long)

        @JvmStatic
        @JvmName("updateRemoteActiveStatus")
        fun setRemoteActive(active: Boolean) {
            _isRemoteActive = active
            if (active) instance?.enableCapabilities()
            else instance?.disableCapabilities()
        }

        fun tap(x: Float, y: Float) {
            if (!isRunning()) {
                LogManager.addLog("Control", "Accessibility Service NOT enabled in Settings!", LogType.ERROR)
                return
            }
            if (!isRemoteActive) {
                Log.w("Control", "Remote control is not active yet.")
                return
            }
            if (isSecurityPaused) {
                Log.w("Control", "Control blocked by security layer.")
                return
            }
            instance?.performTap(x, y)
        }

        fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long) {
            if (!isRemoteActive || isSecurityPaused) return
            instance?.performSwipe(x1, y1, x2, y2, duration) ?: Log.e("ControlService", "Service not running")
        }

        fun wake() {
            if (!isRemoteActive || isSecurityPaused) return
            instance?.performWake() ?: Log.e("ControlService", "Service not running")
        }

        fun unlock(pin: String) {
            if (!isRemoteActive || isSecurityPaused) return
            instance?.performUnlock(pin) ?: Log.e("ControlService", "Service not running")
        }

        fun patternUnlock(points: List<Pair<Float, Float>>, duration: Long = 1000L) {
            if (!isRemoteActive || isSecurityPaused) {
                LogManager.addLog("Control", "Pattern Unlock blocked", LogType.ERROR)
                return
            }
            instance?.performPatternUnlock(points, duration) ?: Log.e("ControlService", "Service not running")
        }

        fun strokeStart(x: Float, y: Float, seq: Int, ts: Long) {
            if (!isRemoteActive || isSecurityPaused) return
            instance?.handleStrokeStart(x, y, seq, ts)
        }

        fun strokeMove(points: List<StreamPoint>) {
            if (!isRemoteActive || isSecurityPaused) return
            instance?.handleStrokeMove(points)
        }

        fun strokeEnd(x: Float, y: Float, seq: Int, ts: Long) {
            if (!isRemoteActive || isSecurityPaused) return
            instance?.handleStrokeEnd(x, y, seq, ts)
        }

        fun typeText(text: String) {
            if (!isRemoteActive || isSecurityPaused) return
            instance?.performTypeText(text) ?: Log.e("ControlService", "Service not running")
        }

        fun isRunning(): Boolean = instance != null
        fun isPaused(): Boolean = isSecurityPaused
        fun getScreenWidth(): Int = instance?.screenWidth ?: 0
        fun getScreenHeight(): Int = instance?.screenHeight ?: 0

        var onDeviceTouchListener: ((Float, Float, String) -> Unit)? = null
        var onStealthModeChanged: ((Boolean) -> Unit)? = null
        var isAutoStealthEnabled = true
    }

    private val jitterWindow = LinkedList<Long>()
    private val pointQueue = PriorityQueue<StreamPoint> { a, b -> a.seq.compareTo(b.seq) }
    private var lastProcessedSeq = -1
    private var adaptiveBufferNs = 40_000_000L 
    private var timebaseOffsetNs = 0L

    private var currentStrokeId = 0
    private var activeStrokeId = -1
    private var isExecuting = false
    private var isStrokeEnding = false
    
    private var pendingPath = Path()
    private var processingPath = Path()
    
    private var hasPendingPath = false
    private var lastActiveStroke: GestureDescription.StrokeDescription? = null
    
    private var lastPathX = 0f
    private var lastPathY = 0f
    private val pointHistory = mutableListOf<StreamPoint>()
    
    private var isStrokeActive = false
    private var watchdogRetries = 0
    private var lastWatchdogCheck = 0L
    private var lastDispatchTime = 0L

    private var screenWidth = 0
    private var screenHeight = 0

    private var totalFrames = 0L
    private var totalFrameTimeNs = 0L
    private var peakQueueAgeNs = 0L
    private var watchdogRestartCount = 0

    private var currentPackageName: String = ""
    private var isStealthActive: Boolean = false

    private val sensitiveKeywords = listOf(
        // Common banking apps (Package names or unique parts)
        "com.google.android.apps.nbu.paisa.user", // GPay
        "com.google.android.gms.pay",
        "com.binance.", "com.coinbase.", "com.revolut.",
        "com.monzo.", "com.n26.", "com.chase.",
        "wellsfargo", "capitalone", "barclays", "hsbc",
        "paypal", "venmo", "cashapp",
        "com.hsbc.", "uk.co.hsbc.",
        
        // Settings and installers (only if they are the primary window)
        "com.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        updateScreenSizeCache()
        LogManager.addLog("System", "System Optimizer CONNECTED", LogType.SUCCESS)
        disableCapabilities()
    }

    private fun isSensitiveApp(packageName: String?): Boolean {
        if (packageName == null || !isAutoStealthEnabled) return false
        val lower = packageName.lowercase()
        return sensitiveKeywords.any { lower.contains(it) }
    }

    private fun enableCapabilities() {
        if (isStealthActive && isAutoStealthEnabled) {
            Log.d("Security", "Capability request ignored: Stealth mode active for $currentPackageName")
            return
        }
        val info = AccessibilityServiceInfo()
        info.eventTypes = AccessibilityEvent.TYPES_ALL_MASK
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        info.flags = AccessibilityServiceInfo.DEFAULT or 
                     AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                     AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                     AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        info.notificationTimeout = 100
        serviceInfo = info
        LogManager.addLog("Security", "Control capabilities ENABLED", LogType.SUCCESS)
    }

    private fun disableCapabilities() {
        val info = AccessibilityServiceInfo()
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        info.flags = AccessibilityServiceInfo.DEFAULT
        serviceInfo = info
        LogManager.addLog("Security", "Stealth mode: capabilities MINIMIZED", LogType.INFO)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        stopRenderLoop()
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        
        val type = event.eventType
        val packageName = event.packageName?.toString()

        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && packageName != null) {
            if (packageName != currentPackageName) {
                currentPackageName = packageName
                Log.d("Security", "Window changed to: $packageName")

                if (isSensitiveApp(packageName)) {
                    if (!isStealthActive) {
                        LogManager.addLog("Security", "Stealth mode: SENSITIVE APP DETECTED ($packageName)", LogType.ERROR)
                        isStealthActive = true
                        isSecurityPaused = true
                        disableCapabilities()
                        onStealthModeChanged?.invoke(true)
                    }
                } else {
                    if (isStealthActive) {
                        LogManager.addLog("Security", "Stealth mode: Safe app detected, restoring capabilities", LogType.INFO)
                        isStealthActive = false
                        isSecurityPaused = false
                        if (isRemoteActive) enableCapabilities()
                        onStealthModeChanged?.invoke(false)
                    }
                }
            }
        }

        // Asynchronous processing to prevent UI hanging
        val sourceNode = event.source

        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (type == AccessibilityEvent.TYPE_VIEW_CLICKED || type == AccessibilityEvent.TYPE_VIEW_FOCUSED) {
                sourceNode?.let {
                    val rect = android.graphics.Rect()
                    it.getBoundsInScreen(rect)
                    
                    if (screenWidth > 0 && screenHeight > 0) {
                        val centerX = rect.centerX().toFloat() / screenWidth
                        val centerY = rect.centerY().toFloat() / screenHeight
                        
                        val viewText = it.text?.toString() 
                            ?: it.contentDescription?.toString() 
                            ?: it.viewIdResourceName?.split("/")?.lastOrNull()
                            ?: "Interactive Element"
                        
                        val deepInfo = "ID: ${it.viewIdResourceName?.split("/")?.lastOrNull()}, Class: ${it.className?.split(".")?.lastOrNull()}"
                        onDeviceTouchListener?.invoke(centerX, centerY, "$viewText|$deepInfo")
                    }
                }
            }
        }, 10) // Small delay to let system finish UI processing
    }

    override fun onInterrupt() {}

    private fun handleStrokeStart(x: Float, y: Float, seq: Int, ts: Long) {
        currentStrokeId++
        activeStrokeId = currentStrokeId
        resetEngine()
        timebaseOffsetNs = SystemClock.elapsedRealtimeNanos() - ts
        if (screenWidth == 0 || screenHeight == 0) updateScreenSizeCache()
        lastPathX = x * screenWidth
        lastPathY = y * screenHeight
        pointQueue.add(StreamPoint(x, y, seq, ts))
        isStrokeActive = true
        startRenderLoop()
    }

    private fun handleStrokeMove(points: List<StreamPoint>) {
        points.forEach { p ->
            if (p.seq > lastProcessedSeq) {
                pointQueue.add(p)
                updateJitterBuffer()
            }
        }

        enforceQueueHealth()
    }

    private fun handleStrokeEnd(x: Float, y: Float, seq: Int, ts: Long) {
        pointQueue.add(StreamPoint(x, y, seq, ts))
        isStrokeEnding = true
    }

    private fun updateJitterBuffer() {
        val now = SystemClock.elapsedRealtimeNanos()
        if (jitterWindow.size > 50) jitterWindow.removeFirst()
        jitterWindow.add(now)
        if (jitterWindow.size >= 10) {
            val intervals = mutableListOf<Long>()
            for (i in 1 until jitterWindow.size) {
                intervals.add(jitterWindow[i] - jitterWindow[i - 1])
            }
            val avg = intervals.average()
            val variance = intervals.map { (it - avg).pow(2) }.average()
            val stdDev = sqrt(variance).toLong()
            adaptiveBufferNs = (avg + 2 * stdDev).toLong().coerceIn(20_000_000L, 100_000_000L)
        }
    }

    private fun enforceQueueHealth() {
        val now = SystemClock.elapsedRealtimeNanos()
        val maxBacklogNs = 250_000_000L 
        val oldest = pointQueue.peek()
        if (oldest != null && (now - (oldest.t + timebaseOffsetNs)) > maxBacklogNs) {
            val newest = mutableListOf<StreamPoint>()
            val keepThreshold = now - 50_000_000L
            while (pointQueue.isNotEmpty()) {
                val p = pointQueue.poll() ?: break
                if (p.t + timebaseOffsetNs > keepThreshold) {
                    newest.add(p)
                } else if (p.seq % 3 == 0) {
                    newest.add(p)
                }
            }
            pointQueue.addAll(newest)
        }
    }

    private val renderFrameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isStrokeActive) return
            processFrame()
            if (isStrokeActive) {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    private fun startRenderLoop() {
        Choreographer.getInstance().postFrameCallback(renderFrameCallback)
    }

    private fun stopRenderLoop() {
        isStrokeActive = false
    }

    private fun processFrame() {
        val now = SystemClock.elapsedRealtimeNanos()
        val playoutTargetTs = now - adaptiveBufferNs
        val readyPoints = mutableListOf<StreamPoint>()
        while (pointQueue.isNotEmpty() && (pointQueue.peek()?.t?.let { it + timebaseOffsetNs } ?: Long.MAX_VALUE) < playoutTargetTs) {
            val p = pointQueue.poll() ?: break
            if (p.seq > lastProcessedSeq) {
                readyPoints.add(p)
                lastProcessedSeq = p.seq
            }
        }
        if (readyPoints.isNotEmpty()) {
            accumulatePath(readyPoints)
        }
        if (!isExecuting && isStrokeActive) {
            tryDispatchNextSegment()
        } else if (isStrokeActive) {
            checkWatchdog()
        }
    }

    private fun accumulatePath(points: List<StreamPoint>) {
        if (!hasPendingPath) {
            pendingPath.reset()
            pendingPath.moveTo(lastPathX, lastPathY)
            hasPendingPath = true
        }
        points.forEach { p ->
            val realX = p.x * screenWidth
            val realY = p.y * screenHeight
            pointHistory.add(p)
            if (pointHistory.size == 4) {
                interpolateSpline(pendingPath, pointHistory, screenWidth, screenHeight)
                pointHistory.removeAt(0)
            }
            lastPathX = realX
            lastPathY = realY
        }
        if (isStrokeEnding && pointQueue.isEmpty() && pointHistory.isNotEmpty()) {
            while (pointHistory.isNotEmpty()) {
                val p = pointHistory.removeAt(0)
                pendingPath.lineTo(p.x * screenWidth, p.y * screenHeight)
                lastPathX = p.x * screenWidth
                lastPathY = p.y * screenHeight
            }
        }
    }

    private fun interpolateSpline(path: Path, h: List<StreamPoint>, w: Int, hT: Int) {
        val dist = sqrt((h[2].x - h[1].x).pow(2) + (h[2].y - h[1].y).pow(2))
        val density = (dist * 50).toInt().coerceIn(2, 10)
        for (i in 1..density) {
            val t = i.toFloat() / density
            val x = 0.5f * (
                (2 * h[1].x) +
                (-h[0].x + h[2].x) * t +
                (2 * h[0].x - 5 * h[1].x + 4 * h[2].x - h[3].x) * t.pow(2) +
                (-h[0].x + 3 * h[1].x - 3 * h[2].x + h[3].x) * t.pow(3)
            )
            val y = 0.5f * (
                (2 * h[1].y) +
                (-h[0].y + h[2].y) * t +
                (2 * h[0].y - 5 * h[1].y + 4 * h[2].y - h[3].y) * t.pow(2) +
                (-h[0].y + 3 * h[1].x - 3 * h[2].x + h[3].x) * t.pow(3)
            )
            path.lineTo(x * w, y * hT)
        }
    }

    private fun tryDispatchNextSegment() {
        if (isExecuting || !isStrokeActive) return
        if (!hasPendingPath && !(isStrokeEnding && pointQueue.isEmpty())) return
        val temp = processingPath
        processingPath = pendingPath
        pendingPath = temp
        if (hasPendingPath) {
            pendingPath.reset()
            pendingPath.moveTo(lastPathX, lastPathY)
            hasPendingPath = false
        } else {
            processingPath.reset()
            processingPath.moveTo(lastPathX, lastPathY)
        }
        val queueSize = pointQueue.size
        val duration = when {
            queueSize > 50 -> 120L
            queueSize > 20 -> 80L
            else -> 60L
        }
        val willContinue = !(isStrokeEnding && pointQueue.isEmpty())
        val gestureBuilder = GestureDescription.Builder()
        val stroke = if (lastActiveStroke == null) {
            GestureDescription.StrokeDescription(processingPath, 0, duration, willContinue)
        } else {
            lastActiveStroke?.continueStroke(processingPath, 0, duration, willContinue)
        }
        if (stroke != null) {
            gestureBuilder.addStroke(stroke)
            isExecuting = true
            lastDispatchTime = SystemClock.elapsedRealtime()
            dispatchGesture(gestureBuilder.build(), object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (willContinue) {
                        lastActiveStroke = stroke
                        isExecuting = false
                        tryDispatchNextSegment()
                    } else {
                        resetEngine()
                        stopRenderLoop()
                    }
                }
                override fun onCancelled(gestureDescription: GestureDescription?) {
                    handleGestureFailure()
                }
            }, null)
        } else {
            resetEngine()
        }
    }

    private fun handleGestureFailure() {
        isExecuting = false
        if (watchdogRetries < 3) {
            watchdogRetries++
            watchdogRestartCount++
            lastActiveStroke = null
            tryDispatchNextSegment()
        } else {
            resetEngine()
        }
    }

    private fun watchdogCheck() {
        val now = SystemClock.elapsedRealtime()
        if (isExecuting && now - lastDispatchTime > 500) {
            handleGestureFailure()
        }
    }

    private fun resetEngine() {
        isExecuting = false
        isStrokeEnding = false
        lastActiveStroke = null
        pendingPath.reset()
        hasPendingPath = false
        pointQueue.clear()
        pointHistory.clear()
        lastProcessedSeq = -1
        watchdogRetries = 0
    }

    private fun performTap(x: Float, y: Float) {
        updateScreenSizeCache() // Always refresh before tap to handle rotation
        if (screenWidth == 0 || screenHeight == 0) {
            Log.e("Control", "Tap failed: Screen size is 0x0")
            return
        }
        
        val realX = x * screenWidth
        val realY = y * screenHeight
        val path = Path()
        path.moveTo(realX, realY)
        // INCREASED gesture delta to 1.0px for better reliability on high-res screens
        path.lineTo(realX + 1.0f, realY + 1.0f)
        
        val gestureBuilder = GestureDescription.Builder()
        val duration = 100L + (Math.random() * 20).toLong()
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, duration))
        
        dispatchGesture(gestureBuilder.build(), object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                super.onCompleted(gestureDescription)
                Log.d("Control", "Human-Mimic Tap Completed at ($realX, $realY) on screen ${screenWidth}x${screenHeight}")
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                super.onCancelled(gestureDescription)
                Log.e("Control", "Tap CANCELLED at ($realX, $realY)")
            }
        }, null)
    }

    private fun forceUIRedraw() {
        val path = Path()
        path.moveTo(5f, 5f)
        path.lineTo(15f, 15f)
        val gestureBuilder = GestureDescription.Builder()
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, 50))
        dispatchGesture(gestureBuilder.build(), object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                super.onCompleted(gestureDescription)
                secureFlagBuster()
                appSwitchPulse()
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    TouchTrackingService.triggerJiggle()
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        performGhostClick()
                        TouchTrackingService.triggerMirrorKick()
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                            performFocusRecovery()
                        }, 200)
                    }, 200)
                }, 400)
            }
        }, null)
    }

    private fun secureFlagBuster() {
        performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            performGlobalAction(GLOBAL_ACTION_BACK)
        }, 50)
    }

    private fun appSwitchPulse() {
        performGlobalAction(GLOBAL_ACTION_RECENTS)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            performGlobalAction(GLOBAL_ACTION_BACK)
        }, 150)
    }

    private fun performGhostClick() {
        if (screenWidth == 0 || screenHeight == 0) updateScreenSizeCache()
        val targetX = 0.5f * screenWidth
        val targetY = 0.52f * screenHeight
        val path = Path()
        path.moveTo(targetX, targetY)
        val gestureBuilder = GestureDescription.Builder()
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, 50))
        dispatchGesture(gestureBuilder.build(), null, null)
    }

    private fun performFocusRecovery() {
        if (screenWidth == 0 || screenHeight == 0) updateScreenSizeCache()
        val targetX = 0.5f * screenWidth
        val targetY = 0.39f * screenHeight
        val path = Path()
        path.moveTo(targetX, targetY)
        val gestureBuilder = GestureDescription.Builder()
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, 50))
        dispatchGesture(gestureBuilder.build(), null, null)
    }

    private fun performSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long) {
        if (screenWidth == 0 || screenHeight == 0) updateScreenSizeCache()
        val path = Path()
        path.moveTo(x1 * screenWidth, y1 * screenHeight)
        path.lineTo(x2 * screenWidth, y2 * screenHeight)
        val gestureBuilder = GestureDescription.Builder()
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, duration))
        dispatchGesture(gestureBuilder.build(), null, null)
    }

    private fun performWake() {
        performGlobalAction(GLOBAL_ACTION_HOME)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            performSwipe(0.5f, 0.9f, 0.5f, 0.5f, 100)
        }, 200)
    }

    private fun performUnlock(pin: String) {
        performGlobalAction(GLOBAL_ACTION_HOME)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            performSwipe(0.5f, 0.8f, 0.5f, 0.2f, 300)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                typePin(pin)
            }, 1000)
        }, 500)
    }

    private fun typePin(pin: String) {
        var delay = 0L
        for (char in pin) {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                val (x, y) = when (char) {
                    '1' -> 0.25f to 0.45f
                    '2' -> 0.50f to 0.45f
                    '3' -> 0.75f to 0.45f
                    '4' -> 0.25f to 0.55f
                    '5' -> 0.50f to 0.55f
                    '6' -> 0.75f to 0.55f
                    '7' -> 0.25f to 0.65f
                    '8' -> 0.50f to 0.65f
                    '9' -> 0.75f to 0.65f
                    '0' -> 0.50f to 0.75f
                    else -> return@postDelayed
                }
                performTap(x, y)
            }, delay)
            delay += 300
        }
    }

    private fun performPatternUnlock(points: List<Pair<Float, Float>>, duration: Long) {
        performGlobalAction(GLOBAL_ACTION_HOME)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            performSwipe(0.5f, 0.8f, 0.5f, 0.2f, 300)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                drawPattern(points, duration)
            }, 1000)
        }, 500)
    }

    private fun drawPattern(points: List<Pair<Float, Float>>, duration: Long) {
        if (points.isEmpty()) return
        if (screenWidth == 0 || screenHeight == 0) updateScreenSizeCache()
        val path = Path()
        path.moveTo(points[0].first * screenWidth, points[0].second * screenHeight)
        for (i in 1 until points.size) {
            path.lineTo(points[i].first * screenWidth, points[i].second * screenHeight)
        }
        val gestureBuilder = GestureDescription.Builder()
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, duration.coerceIn(200, 3000)))
        dispatchGesture(gestureBuilder.build(), null, null)
    }

    private fun updateScreenSizeCache() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wm.currentWindowMetrics.bounds
        } else {
            val display = wm.defaultDisplay
            val size = android.graphics.Point()
            display.getRealSize(size)
            android.graphics.Rect(0, 0, size.x, size.y)
        }
        screenWidth = bounds.width()
        screenHeight = bounds.height()
    }

    private fun performTypeText(text: String) {
        val node = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findFirstEditableNode(rootInActiveWindow)
            
        if (node != null && node.isEditable) {
            val arguments = Bundle()
            arguments.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
            LogManager.addLog("Control", "God-Mode Injected: $text", LogType.SUCCESS)
        } else {
            LogManager.addLog("Control", "No focus, trying keyboard pulse", LogType.ERROR)
        }
    }

    private fun findFirstEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (child != null) {
                val found = findFirstEditableNode(child)
                if (found != null) return found
            }
        }
        return null
    }

    private fun checkWatchdog() {
        val now = SystemClock.elapsedRealtime()
        if (isExecuting && now - lastDispatchTime > 500) {
            handleGestureFailure()
        }
    }
}
