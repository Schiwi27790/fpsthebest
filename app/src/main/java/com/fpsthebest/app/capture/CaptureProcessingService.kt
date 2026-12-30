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
import com.fpsthebest.app.data.MotionCompensatedInterpolator

/** Consent-based capture benchmark. Generated bitmaps are discarded, never injected into a game. */
class CaptureProcessingService : Service() {
    private lateinit var prefs: AppPrefs
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var worker: HandlerThread? = null
    private var handler: Handler? = null
    private var previous: Bitmap? = null
    private var captured = 0L
    private var generated = 0L
    private var dropped = 0L
    private var lastLatencyMs = 0.0
    private var lastNotifyAt = 0L
    private var lastStatsWriteAt = 0L
    private var processing = false

    private val callback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopCapture()
            stopSelf()
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Frame capture test", NotificationManager.IMPORTANCE_LOW)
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
        startCapture(code, data)
        return START_NOT_STICKY
    }

    private fun startCapture(code: Int, data: Intent) {
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mp = manager.getMediaProjection(code, data)
                ?: throw IllegalStateException("Screen capture permission was not granted")
            projection = mp
            mp.registerCallback(callback, Handler(mainLooper))

            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            val display = (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)
            worker = HandlerThread("FpsFrameCapture").also { it.start() }
            handler = Handler(worker!!.looper)
            // Bound CPU-side RGBA allocations on high-resolution devices.
            val scale = minOf(1f, 960f / metrics.widthPixels, 960f / metrics.heightPixels)
            val captureWidth = (metrics.widthPixels * scale).toInt().coerceAtLeast(1)
            val captureHeight = (metrics.heightPixels * scale).toInt().coerceAtLeast(1)
            reader = ImageReader.newInstance(captureWidth, captureHeight, PixelFormat.RGBA_8888, 3)
            reader!!.setOnImageAvailableListener({ processLatest(it) }, handler)
            virtualDisplay = mp.createVirtualDisplay(
                "FPSTheBestCapture",
                captureWidth,
                captureHeight,
                metrics.densityDpi,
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
            prefs.captureStatus = "CAPTURING · waiting for frames"
            updateNotification("Capture active · waiting for source frames")
        } catch (e: Throwable) {
            fail(e.message ?: "Capture could not start")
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
            val old = previous
            previous = current
            if (old != null) {
                try {
                    val result = MotionCompensatedInterpolator.interpolate(
                        old, current, 0.5f, maxDimension = 480, maxPixels = 200_000,
                        blockSize = 12, searchRadius = 3
                    )
                    lastLatencyMs = result.elapsedMs
                    generated++
                    result.bitmap.recycle()
                } finally {
                    if (!old.isRecycled) old.recycle()
                }
            }
            val now = System.currentTimeMillis()
            // SharedPreferences listeners drive Compose refreshes; throttle telemetry writes
            // so the benchmark does not trigger a UI recomposition for every captured frame.
            if (now - lastStatsWriteAt >= 500L) {
                lastStatsWriteAt = now
                prefs.captureFrames = captured.toInt()
                prefs.interpolationFrames = generated.toInt()
                prefs.captureDropped = dropped.toInt()
                prefs.captureLatencyMs = lastLatencyMs.toInt()
                prefs.captureStatus = "CAPTURING · ${generated} reference frames processed · not inserted"
            }
            if (now - lastNotifyAt > 1000) {
                lastNotifyAt = now
                updateNotification("Captured ${captured} · processed ${generated} · ${lastLatencyMs.toInt()} ms/frame")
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
        runCatching { reader?.setOnImageAvailableListener(null, null) }
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { reader?.close() }
        reader = null
        runCatching { projection?.unregisterCallback(callback) }
        runCatching { projection?.stop() }
        projection = null
        previous?.let { if (!it.isRecycled) it.recycle() }
        previous = null
        runCatching { worker?.quitSafely() }
        worker = null
        handler = null
        prefs.captureFrames = captured.toInt()
        prefs.interpolationFrames = generated.toInt()
        prefs.captureDropped = dropped.toInt()
        prefs.captureLatencyMs = lastLatencyMs.toInt()
        if (prefs.captureStatus.startsWith("CAPTURING")) {
            prefs.captureStatus = "STOPPED · ${generated} reference frames processed"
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
            .setContentTitle("FPS The Best · Capture test")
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
            context.startService(Intent(context, CaptureProcessingService::class.java).setAction(ACTION_STOP))
        }
    }
}
