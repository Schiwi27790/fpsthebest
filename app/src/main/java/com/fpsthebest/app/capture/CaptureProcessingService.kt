package com.fpsthebest.app.capture

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.fpsthebest.app.R
import com.fpsthebest.app.data.AppPrefs

/** Consent-based MediaProjection capture feeding either the experimental Bloodframe MAKO path or the Qualcomm AFME overlay prototype. */
class CaptureProcessingService : Service() {
    private lateinit var prefs: AppPrefs
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var worker: HandlerThread? = null
    private var handler: Handler? = null
    private var captured = 0L
    private var generated = 0L
    private var dropped = 0L
    private var lastLatencyMs = 0.0
    private var lastNotifyAt = 0L
    private var lastStatsWriteAt = 0L
    private var processing = false
    private var captureStopped = true
    private var densityDpi = 0
    private var captureWidth = 0
    private var captureHeight = 0
    private var bloodframeMode = false

    private val callback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopCapture()
            stopSelf()
        }

        override fun onCapturedContentVisibilityChanged(isVisible: Boolean) {
            FrameGenerationOverlayAccessibilityService.setVisible(isVisible)
        }

        override fun onCapturedContentResize(width: Int, height: Int) {
            handler?.post { resizeCapture(width, height) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "GPU frame generation", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            stopSelf()
            return START_NOT_STICKY
        }
        val code = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = intent?.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
        if (code != Activity.RESULT_OK || data == null) {
            fail("Screen-capture permission data missing")
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundCompat()
        // One session at a time: ignore a repeated Start.
        if (captureStopped) startCapture(code, data)
        return START_NOT_STICKY
    }

    private fun startCapture(code: Int, data: Intent) {
        captureStopped = false
        generated = 0
        lastLatencyMs = 0.0
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mp = manager.getMediaProjection(code, data)
                ?: throw IllegalStateException("Screen capture permission was not granted")
            projection = mp
            mp.registerCallback(callback, Handler(mainLooper))
            bloodframeMode = AdrenoFrameMotion.isBloodframeInitialized()
            if (!FrameGenerationOverlayAccessibilityService.startOverlay(bloodframeMode)) {
                throw IllegalStateException("Enable the FPS The Best Frame Overlay accessibility service before starting frame generation")
            }

            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            val display = (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)
            densityDpi = metrics.densityDpi
            worker = HandlerThread("FpsFrameCapture").also { it.start() }
            handler = Handler(worker!!.looper)
            val initialSize = boundedCaptureSize(metrics.widthPixels, metrics.heightPixels)
            captureWidth = initialSize.first
            captureHeight = initialSize.second
            reader = createReader(captureWidth, captureHeight)
            virtualDisplay = mp.createVirtualDisplay(
                "FPSTheBestCapture",
                captureWidth,
                captureHeight,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader!!.surface,
                null,
                handler
            ) ?: throw IllegalStateException("Virtual display creation failed")

            captured = 0
            generated = 0
            dropped = 0
            prefs.captureFrames = 0
            prefs.interpolationFrames = 0
            prefs.captureDropped = 0
            prefs.captureLatencyMs = 0
            prefs.captureStatus = if (bloodframeMode) {
                "CAPTURING · Bloodframe MAKO Vulkan output layer active"
            } else {
                "CAPTURING · Qualcomm AFME overlay prototype active"
            }
            updateNotification(if (bloodframeMode) "Bloodframe Vulkan active · waiting for source frames" else "AFME overlay prototype active · waiting for source frames")
        } catch (e: Throwable) {
            fail(e.message ?: "Capture could not start")
            stopCapture()
            stopSelf()
        }
    }

    private fun boundedCaptureSize(sourceWidth: Int, sourceHeight: Int): Pair<Int, Int> {
        val scale = minOf(1f, 1280f / sourceWidth, 1280f / sourceHeight)
        return Pair(
            (sourceWidth * scale).toInt().coerceAtLeast(1),
            (sourceHeight * scale).toInt().coerceAtLeast(1)
        )
    }

    private fun createReader(width: Int, height: Int): ImageReader =
        ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3).also { newReader ->
            newReader.setOnImageAvailableListener({ processLatest(it) }, handler)
        }

    private fun resizeCapture(sourceWidth: Int, sourceHeight: Int) {
        if (sourceWidth <= 0 || sourceHeight <= 0 || virtualDisplay == null) return
        val size = boundedCaptureSize(sourceWidth, sourceHeight)
        if (size.first == captureWidth && size.second == captureHeight) return

        val newReader = createReader(size.first, size.second)
        val oldReader = reader
        try {
            virtualDisplay?.resize(size.first, size.second, densityDpi)
            virtualDisplay?.setSurface(newReader.surface)
            reader = newReader
            captureWidth = size.first
            captureHeight = size.second
            runCatching { oldReader?.setOnImageAvailableListener(null, null) }
            runCatching { oldReader?.close() }
            prefs.captureStatus = "CAPTURING · resized game capture to ${captureWidth}×${captureHeight}"
        } catch (error: Throwable) {
            runCatching { newReader.close() }
            fail("Capture resize failed: ${error.message ?: "unknown error"}")
            stopCapture()
            stopSelf()
        }
    }

    private fun processLatest(source: ImageReader) {
        val image = try { source.acquireLatestImage() } catch (_: Throwable) { null } ?: return
        if (processing) {
            dropped++
            image.close()
            return
        }
        processing = true
        try {
            val current = imageToBitmap(image)
            captured++
            if (FrameGenerationOverlayAccessibilityService.isFeedback(current)) {
                current.recycle()
                fail("Capture included the output layer. Start again and choose \"A single app\", then CODM")
                stopCapture()
                stopSelf()
                return
            }
            if (bloodframeMode) {
                val generatedBitmap = Bitmap.createBitmap(
                    current.width, current.height, Bitmap.Config.ARGB_8888
                )
                when (AdrenoFrameMotion.generateBloodframeFrame(current, generatedBitmap)) {
                    1 -> {
                        if (!FrameGenerationOverlayAccessibilityService.submitGeneratedFrame(generatedBitmap, current)) {
                            dropped++
                            fail("Bloodframe generated frame could not be submitted to the output overlay")
                            stopCapture()
                            stopSelf()
                            return
                        }
                        generated++
                    }
                    0 -> {
                        generatedBitmap.recycle()
                        if (!FrameGenerationOverlayAccessibilityService.submitFrame(current)) {
                            dropped++
                            fail("Bloodframe history frame could not be submitted to the output overlay")
                            stopCapture()
                            stopSelf()
                            return
                        }
                    }
                    else -> {
                        current.recycle()
                        generatedBitmap.recycle()
                        dropped++
                        fail("Bloodframe Vulkan frame processing failed; inspect native logcat diagnostics")
                        stopCapture()
                        stopSelf()
                        return
                    }
                }
            } else if (!FrameGenerationOverlayAccessibilityService.submitFrame(current)) {
                dropped++
                fail("Qualcomm AFME frame extrapolation is unavailable or the trusted output overlay stopped")
                stopCapture()
                stopSelf()
                return
            }

            val now = System.currentTimeMillis()
            // Throttle preference writes; the renderer reports successful GPU extrapolation separately.
            if (now - lastStatsWriteAt >= 500L) {
                lastStatsWriteAt = now
                prefs.captureFrames = captured.toInt()
                prefs.interpolationFrames = FrameGenerationOverlayAccessibilityService.generatedFrames()
                prefs.captureDropped = dropped.toInt()
                prefs.captureLatencyMs = FrameGenerationOverlayAccessibilityService.lastGpuTimeMs()
            }
            if (now - lastNotifyAt > 1000) {
                lastNotifyAt = now
                updateNotification(if (bloodframeMode) {
                    "Bloodframe Vulkan · source ${captured} · generated $generated"
                } else {
                    "AFME overlay · source ${captured} · generated ${FrameGenerationOverlayAccessibilityService.generatedFrames()}"
                })
            }
        } catch (e: Throwable) {
            fail(e.message ?: "Frame processing failed")
            stopCapture()
            stopSelf()
        } finally {
            image.close()
            processing = false
        }
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val paddedWidth = plane.rowStride / plane.pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
        plane.buffer.rewind()
        padded.copyPixelsFromBuffer(plane.buffer)
        val result = Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
        if (result !== padded) padded.recycle()
        return result
    }

    private fun stopCapture() {
        if (captureStopped) return
        captureStopped = true
        runCatching { reader?.setOnImageAvailableListener(null, null) }
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        // Close on the capture thread so a frame being copied is never freed under it.
        val oldReader = reader
        val resetBloodframe = bloodframeMode
        val release = Runnable {
            runCatching { oldReader?.close() }
            if (resetBloodframe) AdrenoFrameMotion.resetBloodframeFrameContext()
        }
        if (handler?.post(release) != true) release.run()
        reader = null
        runCatching { projection?.unregisterCallback(callback) }
        runCatching { projection?.stop() }
        projection = null
        generated = FrameGenerationOverlayAccessibilityService.generatedFrames().toLong()
        lastLatencyMs = FrameGenerationOverlayAccessibilityService.lastGpuTimeMs().toDouble()
        FrameGenerationOverlayAccessibilityService.stopOverlay()
        runCatching { worker?.quitSafely() }
        worker = null
        handler = null
        prefs.captureFrames = captured.toInt()
        prefs.interpolationFrames = generated.toInt()
        prefs.captureDropped = dropped.toInt()
        prefs.captureLatencyMs = lastLatencyMs.toInt()
        if (prefs.captureStatus.startsWith("CAPTURING")) {
            prefs.captureStatus = if (bloodframeMode) {
                "STOPPED · $generated Bloodframe MAKO frames generated in the separate overlay"
            } else {
                "STOPPED · ${generated} Qualcomm AFME overlay frames generated"
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun fail(message: String) {
        prefs.captureStatus = "ERROR · $message"
        updateNotification(message)
    }

    private fun startForegroundCompat() {
        val n = buildNotification("Preparing capture")
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else startForeground(NOTIFICATION_ID, n)
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(message))
    }

    private fun buildNotification(message: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_hud)
            .setContentTitle(if (bloodframeMode) "FPS The Best · Bloodframe Vulkan" else "FPS The Best · AFME overlay prototype")
            .setContentText(message.take(180))
            .setOngoing(prefs.captureStatus.startsWith("CAPTURING"))
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Stop", PendingIntent.getService(
                this, 821, Intent(this, CaptureProcessingService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ))
            .build()

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        stopCapture()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.fpsthebest.app.capture.STOP"
        const val EXTRA_RESULT_CODE = "capture_result_code"
        const val EXTRA_RESULT_DATA = "capture_result_data"
        private const val CHANNEL_ID = "fps_capture"
        private const val NOTIFICATION_ID = 821
        fun stop(context: Context) {
            // stopService is safe when called from the GL renderer while the app
            // is backgrounded; starting a new service for a stop request can be
            // rejected by Android's background-service restrictions.
            context.stopService(Intent(context, CaptureProcessingService::class.java))
        }
    }
}
