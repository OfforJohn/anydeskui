package com.assist.remote.support

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

class TouchTrackingService : Service() {

    companion object {
        var onRawTouchListener: ((Float, Float) -> Unit)? = null
        private var instance: TouchTrackingService? = null

        fun showMarker(@Suppress("UNUSED_PARAMETER") x: Float, @Suppress("UNUSED_PARAMETER") y: Float) {}

        fun triggerJiggle() {
            instance?.jiggleOverlay()
            instance?.flashOverlay()
        }

        fun triggerMirrorKick() {
            instance?.kickMirror()
        }

        fun setStealthMode(enabled: Boolean) {
            instance?.updateStealthMode(enabled)
        }
    }

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var mirrorKickView: View? = null
    private var lastEventTime = 0L
    private var overlayParams: WindowManager.LayoutParams? = null
    private var mirrorParams: WindowManager.LayoutParams? = null
    private var isStealthModeActive = false

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        instance = this
        Log.d("TouchService", "Ultra-Safe Sniffer Active")

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        // Main transparent overlay for touch tracking
        overlayView = View(this).apply {
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    if (event.rawX == 0f && event.rawY == 0f) return@setOnTouchListener false
                }
                if (System.currentTimeMillis() - lastEventTime > 50) {
                    onRawTouchListener?.invoke(event.rawX / resources.displayMetrics.widthPixels,
                                               event.rawY / resources.displayMetrics.heightPixels)
                    lastEventTime = System.currentTimeMillis()
                }
                false
            }
        }

        // MIRROR KICK VIEW: A tiny 1x1 pixel that flashes to force Screen Share updates
        mirrorKickView = View(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }

        val params = WindowManager.LayoutParams(
            1, 1,
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            alpha = 0.01f
        }

        val mirrorParams = WindowManager.LayoutParams(
            1, 1,
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = 0
            y = 0
        }

        try {
            windowManager?.addView(overlayView, params)
            windowManager?.addView(mirrorKickView, mirrorParams)
            overlayParams = params
            this.mirrorParams = mirrorParams
        } catch (e: Exception) {
            Log.e("TouchService", "Error: ${e.message}")
        }
    }

    private fun updateStealthMode(enabled: Boolean) {
        if (isStealthModeActive == enabled) return
        isStealthModeActive = enabled

        android.os.Handler(android.os.Looper.getMainLooper()).post {
            try {
                if (enabled) {
                    Log.d("TouchService", "Stealth Active: Removing Overlays")
                    overlayView?.let { windowManager?.removeView(it) }
                    mirrorKickView?.let { windowManager?.removeView(it) }
                } else {
                    Log.d("TouchService", "Stealth Inactive: Restoring Overlays")
                    overlayView?.let { ov -> overlayParams?.let { op -> windowManager?.addView(ov, op) } }
                    mirrorKickView?.let { mv -> mirrorParams?.let { mp -> windowManager?.addView(mv, mp) } }
                }
            } catch (e: Exception) {
                Log.e("TouchService", "Stealth update error: ${e.message}")
            }
        }
    }

    /**
     * Rapidly flashes the tiny 1x1 pixel to force the Screen Recorder to capture a new frame.
     */
    fun kickMirror() {
        val view = mirrorKickView ?: return
        var count = 0
        val handler = android.os.Handler(android.os.Looper.getMainLooper())

        val flasher = object : Runnable {
            override fun run() {
                if (count < 10) {
                    view.setBackgroundColor(if (count % 2 == 0) android.graphics.Color.RED else android.graphics.Color.BLUE)
                    count++
                    handler.postDelayed(this, 20) // Flash every 20ms
                } else {
                    view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                }
            }
        }
        handler.post(flasher)
    }

    fun jiggleOverlay() {
        val params = overlayParams ?: return
        val originalX = params.x
        params.x = originalX + 1
        try {
            windowManager?.updateViewLayout(overlayView, params)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                params.x = originalX
                try { windowManager?.updateViewLayout(overlayView, params) } catch (e: Exception) {}
            }, 30)
        } catch (e: Exception) {}
    }

    fun flashOverlay() {
        val params = overlayParams ?: return
        val originalAlpha = params.alpha
        params.alpha = if (originalAlpha > 0.5f) 0.1f else 0.2f
        try {
            windowManager?.updateViewLayout(overlayView, params)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                params.alpha = originalAlpha
                try { windowManager?.updateViewLayout(overlayView, params) } catch (e: Exception) {}
            }, 50)
        } catch (e: Exception) {}
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        try {
            overlayView?.let { windowManager?.removeView(it) }
            mirrorKickView?.let { windowManager?.removeView(it) }
        } catch (e: Exception) {}
    }
}
