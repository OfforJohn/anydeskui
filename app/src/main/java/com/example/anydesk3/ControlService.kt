package com.example.anydesk3

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.util.Log
import android.view.accessibility.AccessibilityEvent

class ControlService : AccessibilityService() {

    companion object {
        private var instance: ControlService? = null
        
        fun tap(x: Float, y: Float) {
            instance?.performTap(x, y) ?: Log.e("ControlService", "Service not running")
        }

        fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long) {
            instance?.performSwipe(x1, y1, x2, y2, duration) ?: Log.e("ControlService", "Service not running")
        }

        fun isRunning(): Boolean = instance != null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d("ControlService", "Accessibility Service Connected")
        LogManager.addLog("Control", "Remote Control Service Connected", LogType.SUCCESS)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    private fun performTap(x: Float, y: Float) {
        val windowManager = getSystemService(WINDOW_SERVICE) as android.view.WindowManager
        val display = windowManager.defaultDisplay
        val realMetrics = android.util.DisplayMetrics()
        display.getRealMetrics(realMetrics)

        val realX = x * realMetrics.widthPixels
        val realY = y * realMetrics.heightPixels

        Log.d("ControlService", "Tapping at $realX, $realY (Screen: ${realMetrics.widthPixels}x${realMetrics.heightPixels})")
        LogManager.addLog("Control", "Executing Tap at ${realX.toInt()}, ${realY.toInt()}", LogType.INFO)
        
        val path = Path()
        path.moveTo(realX, realY)
        
        val gestureBuilder = GestureDescription.Builder()
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, 50))
        
        dispatchGesture(gestureBuilder.build(), object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                super.onCompleted(gestureDescription)
                Log.d("ControlService", "Gesture completed")
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                super.onCancelled(gestureDescription)
                Log.d("ControlService", "Gesture cancelled")
            }
        }, null)
    }

    private fun performSwipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long) {
        val windowManager = getSystemService(WINDOW_SERVICE) as android.view.WindowManager
        val display = windowManager.defaultDisplay
        val realMetrics = android.util.DisplayMetrics()
        display.getRealMetrics(realMetrics)

        val startX = x1 * realMetrics.widthPixels
        val startY = y1 * realMetrics.heightPixels
        val endX = x2 * realMetrics.widthPixels
        val endY = y2 * realMetrics.heightPixels

        LogManager.addLog("Control", "Executing Swipe from (${startX.toInt()}, ${startY.toInt()}) to (${endX.toInt()}, ${endY.toInt()})", LogType.INFO)
        
        val path = Path()
        path.moveTo(startX, startY)
        path.lineTo(endX, endY)

        val gestureBuilder = GestureDescription.Builder()
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, duration))

        dispatchGesture(gestureBuilder.build(), null, null)
    }
}
