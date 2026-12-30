package com.fpsthebest.app.capture

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.fpsthebest.app.data.AppPrefs

/**
 * Full-display, non-touchable output layer.
 *
 * The layer is opaque so only one game image is visible. This requires
 * single-app capture: a full-display capture would include this layer, which
 * [FeedbackMarker] detects so the session can stop. This is not insertion into
 * the game's own swapchain.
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

    private fun attachOutput(bloodframeMode: Boolean): Boolean {
        if (outputView != null) return true
        return runCatching {
            val glView = GLSurfaceView(this).apply {
                setEGLContextClientVersion(3)
                setEGLConfigChooser(8, 8, 8, 8, 0, 0)
                setPreserveEGLContextOnPause(true)
                setZOrderOnTop(true)
                holder.setFormat(PixelFormat.TRANSLUCENT)
            }
            val frameRenderer = FrameGenerationRenderer(bloodframeMode) { status, source, generated, latency, _ ->
                prefs.captureFrames = source
                prefs.interpolationFrames = generated
                prefs.captureLatencyMs = latency
                // A late stats update must not replace a stop or error message.
                val previous = prefs.captureStatus
                if (!status.startsWith("CAPTURING") ||
                    !(previous.startsWith("ERROR") || previous.startsWith("STOPPED"))
                ) {
                    prefs.captureStatus = status
                }
                if (status.startsWith("UNSUPPORTED") || status.contains("ERROR")) {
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
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 0
                y = 0
                // Opaque: any transparency shows the live game as a second image.
                alpha = 1f
                // Cover the whole display, including system bar and cutout areas,
                // and follow rotation.
                if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
                if (Build.VERSION.SDK_INT >= 28) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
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

    private fun setOutputVisible(visible: Boolean) {
        val view = outputView ?: return
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        params.alpha = if (visible) 1f else 0f
        runCatching { windowManager.updateViewLayout(view, params) }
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
        fun startOverlay(bloodframeMode: Boolean = false): Boolean = instance?.attachOutput(bloodframeMode) == true

        @JvmStatic
        fun stopOverlay() {
            instance?.detachOutput()
        }

        /** Hides the output while the captured app is off screen. Main thread only. */
        @JvmStatic
        fun setVisible(visible: Boolean) {
            instance?.setOutputVisible(visible)
        }

        @JvmStatic
        fun isFeedback(frame: android.graphics.Bitmap): Boolean =
            instance?.renderer?.isFeedback(frame) == true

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
        fun submitGeneratedFrame(
            bitmap: android.graphics.Bitmap,
            source: android.graphics.Bitmap
        ): Boolean {
            val currentRenderer = instance?.renderer
            if (currentRenderer == null) {
                if (!bitmap.isRecycled) bitmap.recycle()
                if (!source.isRecycled) source.recycle()
                return false
            }
            return currentRenderer.submitGeneratedFrame(bitmap, source)
        }

        @JvmStatic
        fun isFrameGenerationSupported(): Boolean = instance?.renderer?.isSupported() == true

        @JvmStatic
        fun generatedFrames(): Int = instance?.renderer?.generatedFrames ?: 0

        @JvmStatic
        fun lastGpuTimeMs(): Int = instance?.renderer?.lastGpuTimeMs ?: 0
    }
}
