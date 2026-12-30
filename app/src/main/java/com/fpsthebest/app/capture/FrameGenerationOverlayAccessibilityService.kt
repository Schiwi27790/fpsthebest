package com.fpsthebest.app.capture

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.fpsthebest.app.data.AppPrefs

/**
 * Trusted, non-touchable picture-in-picture output.
 *
 * Keeping this as a small floating preview leaves the original game visible
 * underneath it, so users can compare the live game with the captured AFME
 * output. The transparent surface must never cover the display with black.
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
            val metrics = resources.displayMetrics
            val previewWidth = (metrics.widthPixels * 0.42f).toInt()
                .coerceIn(1, metrics.widthPixels)
            val previewHeight = (metrics.heightPixels * 0.42f).toInt()
                .coerceIn(1, metrics.heightPixels)

            val glView = GLSurfaceView(this).apply {
                setEGLContextClientVersion(3)
                setEGLConfigChooser(8, 8, 8, 8, 0, 0)
                setPreserveEGLContextOnPause(true)
                setZOrderOnTop(true)
                holder.setFormat(PixelFormat.TRANSLUCENT)
            }
            val frameRenderer = FrameGenerationRenderer { status, source, generated, latency, _ ->
                prefs.captureFrames = source
                prefs.interpolationFrames = generated
                prefs.captureLatencyMs = latency
                prefs.captureStatus = status
                if (status.startsWith("UNSUPPORTED") || status.contains("ERROR")) {
                    CaptureProcessingService.stop(this)
                }
            }
            glView.setRenderer(frameRenderer)
            glView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

            val params = WindowManager.LayoutParams(
                previewWidth,
                previewHeight,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                val margin = (12f * metrics.density).toInt()
                x = margin
                y = margin
                alpha = 1f
            }
            // Save references before addView so the failure path can always detach.
            renderer = frameRenderer
            outputView = glView
            windowManager.addView(glView, params)
            true
        }.getOrElse {
            detachOutput()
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
