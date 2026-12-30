package com.fpsthebest.app.capture

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.opengl.GLSurfaceView
import android.view.accessibility.AccessibilityEvent
import com.fpsthebest.app.data.AppPrefs

/**
 * Provides a trusted, non-touchable full-screen output layer. Android 12+ blocks
 * opaque pass-through touches for ordinary application overlays, so this layer
 * must be created by an explicitly user-enabled AccessibilityService.
 *
 * This service does not inspect windows, read screen text, retrieve node content,
 * inject gestures, or modify game input.
 */
class FrameGenerationOverlayAccessibilityService : AccessibilityService() {
    private lateinit var windowManager: WindowManager
    private lateinit var prefs: AppPrefs
    private var outputView: GLSurfaceView? = null
    private var renderer: FrameGenerationRenderer? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = AppPrefs(this)
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    private fun attachOutput(): Boolean {
        if (outputView != null) return true
        return runCatching {
            val glView = GLSurfaceView(this).apply {
                setEGLContextClientVersion(3)
                preserveEGLContextOnPause = true
                setZOrderOnTop(true)
                holder.setFormat(PixelFormat.OPAQUE)
            }
            val frameRenderer = FrameGenerationRenderer(this) { status, source, generated, latency, drawHz ->
                prefs.captureFrames = source
                prefs.interpolationFrames = generated
                prefs.captureLatencyMs = latency
                prefs.captureStatus = status
                if (status.startsWith("UNSUPPORTED") || status.contains("AFME ERROR")) {
                    CaptureProcessingService.stop(this)
                }
            }
            glView.setRenderer(frameRenderer)
            glView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.OPAQUE
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                alpha = 1f
            }
            windowManager.addView(glView, params)
            renderer = frameRenderer
            outputView = glView
            true
        }.getOrElse {
            prefs.captureStatus = "OVERLAY ERROR · ${it.message ?: "could not attach trusted output layer"}"
            false
        }
    }

    private fun detachOutput() {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { detachOutput() }
            return
        }
        renderer?.releasePending()
        outputView?.let { view -> runCatching { windowManager.removeView(view) } }
        outputView = null
        renderer = null
    }

    override fun onDestroy() {
        detachOutput()
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile private var instance: FrameGenerationOverlayAccessibilityService? = null

        @JvmStatic
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            val expected = ComponentName(
                context, FrameGenerationOverlayAccessibilityService::class.java
            ).flattenToString()
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }

        @JvmStatic
        fun isConnected(): Boolean = instance != null

        @JvmStatic
        fun startOverlay(): Boolean = instance?.attachOutput() == true

        @JvmStatic
        fun stopOverlay() {
            instance?.detachOutput()
        }

        @JvmStatic
        fun submitFrame(bitmap: android.graphics.Bitmap): Boolean {
            val service = instance
            val currentRenderer = service?.renderer
            if (currentRenderer == null) {
                if (!bitmap.isRecycled) bitmap.recycle()
                return false
            }
            return currentRenderer.submitFrame(bitmap)
        }

        @JvmStatic
        fun isFrameGenerationSupported(): Boolean = instance?.renderer?.isSupported() == true

        @JvmStatic
        fun generatedFrames(): Int = instance?.renderer?.generatedFrames ?: 0

        @JvmStatic
        fun lastGpuTimeMs(): Int = instance?.renderer?.lastGpuTimeMs ?: 0
    }
}
