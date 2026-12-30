package com.fpsthebest.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.fpsthebest.app.MainActivity
import com.fpsthebest.app.R
import com.fpsthebest.app.data.AppPrefs
import com.fpsthebest.app.data.Booster
import com.fpsthebest.app.data.CrosshairConfig
import com.fpsthebest.app.data.DeviceRepository
import com.fpsthebest.app.data.DeviceSnapshot
import com.fpsthebest.app.data.GameProfile
import com.fpsthebest.app.data.GameRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max

class HudService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: AppPrefs
    private lateinit var repository: DeviceRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    private var beaconView: TextView? = null
    private var beaconParams: WindowManager.LayoutParams? = null
    private var hudView: HudView? = null
    private var hudParams: WindowManager.LayoutParams? = null
    private var crosshairView: CrosshairView? = null
    private var crosshairParams: WindowManager.LayoutParams? = null

    private var hudAttached = false
    private var crosshairAttached = false
    private var beaconAttached = false

    private var gamePackages: Set<String> = emptySet()
    private var autoForegroundGame: String? = null
    private var lastForegroundCheck = 0L
    private var lastMetricsAt = 0L
    private var lastPingAt = 0L
    private var pingInFlight = false
    private var pingMs: Int? = null
    private var lastSnapshot: DeviceSnapshot? = null
    private var currentProfile = GameProfile.BALANCED
    private var hudManuallyHidden = false
    private var lastDragSavedX = -1
    private var lastDragSavedY = -1
    private var boosting = false

    override fun onCreate() {
        super.onCreate()
        prefs = AppPrefs(this)
        repository = DeviceRepository(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs.overlayRunning = true

        if (!Settings.canDrawOverlays(this)) {
            prefs.overlayRunning = false
            stopSelf()
            return
        }

        startForegroundCompat()
        attachBeacon()
        ensureHudAttached()
        ensureCrosshairAttached()
        applyWindowVisibility()
        observePrefs()
        loadGamePackages()
        startTicker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        prefs.overlayRunning = false
        tickerJob?.cancel()
        scope.cancel()
        removeViewSafely(beaconView)
        removeViewSafely(hudView)
        removeViewSafely(crosshairView)
        beaconAttached = false
        hudAttached = false
        crosshairAttached = false
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Floating HUD & crosshair",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Keeps the FPS The Best overlay running" }
            nm.createNotificationChannel(channel)
        }
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, HudService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_hud)
            .setContentTitle("FPS The Best overlay active")
            .setContentText("HUD, crosshair and quick boost are running")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Stop", stopIntent)
            .build()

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

    private fun observePrefs() {
        scope.launch {
            prefs.revision.collect {
                crosshairView?.update(prefs.crosshairConfig())
                updateCrosshairPosition(prefs.crosshairConfig())
                applyWindowVisibility()
            }
        }
    }

    private fun loadGamePackages() {
        scope.launch {
            gamePackages = withContext(Dispatchers.IO) {
                runCatching { GameRepository.loadGamePackages(applicationContext) }.getOrDefault(emptySet())
            }
        }
    }

    private fun attachBeacon() {
        if (beaconAttached) return
        val size = dp(42)
        val metrics = resources.displayMetrics
        val savedX = prefs.beaconX
        val savedY = prefs.beaconY
        val x = if (savedX >= 0) savedX else metrics.widthPixels - size - dp(8)
        val y = if (savedY >= 0) savedY else (metrics.heightPixels * 0.28f).toInt()
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }
        val view = makeBeaconView(this)
        attachDragAndTap(view, lp)
        runCatching { windowManager.addView(view, lp) }
        beaconView = view
        beaconParams = lp
        beaconAttached = true
    }

    private fun attachDragAndTap(view: View, lp: WindowManager.LayoutParams) {
        val slop = dp(6)
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (abs(dx) > slop || abs(dy) > slop) moved = true
                    if (moved) {
                        lp.x = startX + dx
                        lp.y = startY + dy
                        runCatching { windowManager.updateViewLayout(view, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        prefs.beaconX = lp.x
                        prefs.beaconY = lp.y
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        hudManuallyHidden = !hudManuallyHidden
                        applyWindowVisibility()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun ensureHudAttached() {
        if (hudAttached) return
        val view = HudView(
            this,
            onBoost = { handleQuickBoost() },
            onHide = {
                hudManuallyHidden = true
                applyWindowVisibility()
            }
        )
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (prefs.hudX >= 0) prefs.hudX else dp(14)
            y = if (prefs.hudY >= 0) prefs.hudY else dp(96)
        }
        hudView = view
        hudParams = lp
        hudAttached = true
    }

    private fun ensureCrosshairAttached() {
        if (crosshairAttached) return
        val config = prefs.crosshairConfig()
        val side = dp(110)
        val lp = WindowManager.LayoutParams(
            side,
            side,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            x = dp(config.offsetXDp)
            y = dp(config.offsetYDp)
        }
        val view = CrosshairView(this, config)
        crosshairView = view
        crosshairParams = lp
        crosshairAttached = true
    }

    private fun updateCrosshairPosition(config: CrosshairConfig) {
        val lp = crosshairParams ?: return
        val view = crosshairView ?: return
        lp.x = dp(config.offsetXDp)
        lp.y = dp(config.offsetYDp)
        if (crosshairAttached) {
            runCatching { windowManager.updateViewLayout(view, lp) }
        }
    }

    private fun applyWindowVisibility() {
        val usageAccess = GameRepository.hasUsageAccess(this)
        val autoActive = prefs.autoMode && usageAccess
        val inGame = autoForegroundGame != null && autoForegroundGame in gamePackages &&
            prefs.autoFor(autoForegroundGame!!)
        val baseVisible = !autoActive || inGame
        val foregroundPkg = autoForegroundGame
        currentProfile = if (foregroundPkg != null) prefs.profileFor(foregroundPkg) else GameProfile.BALANCED

        val showHud = baseVisible && prefs.hudEnabled && !hudManuallyHidden
        val showCrosshair = baseVisible && prefs.crosshairEnabled && !hudManuallyHidden

        setHudVisible(showHud)
        setCrosshairVisible(showCrosshair)
        updateHudTitle()
    }

    private fun setHudVisible(visible: Boolean) {
        val view = hudView ?: return
        val lp = hudParams ?: return
        if (visible && !hudAttached) {
            ensureHudAttached()
            return
        }
        if (visible) {
            if (!hudAttachedOnScreen()) {
                runCatching { windowManager.addView(view, lp) }
                hudAttachedOnScreenFlag = true
            }
            hudView?.render(lastSnapshot, hudTitle(), pingMs, if (boosting) "..." else "BOOST")
        } else if (hudAttachedOnScreen()) {
            removeViewSafely(view)
            hudAttachedOnScreenFlag = false
        }
    }

    private var hudAttachedOnScreenFlag = false
    private var crosshairAttachedOnScreenFlag = false

    private fun hudAttachedOnScreen(): Boolean = hudAttachedOnScreenFlag

    private fun setCrosshairVisible(visible: Boolean) {
        val view = crosshairView ?: return
        val lp = crosshairParams ?: return
        if (visible) {
            if (!crosshairAttachedOnScreenFlag) {
                runCatching { windowManager.addView(view, lp) }
                crosshairAttachedOnScreenFlag = true
            }
            if (crosshairAttachedOnScreenFlag) {
                runCatching { windowManager.updateViewLayout(view, lp) }
            }
        } else if (crosshairAttachedOnScreenFlag) {
            removeViewSafely(view)
            crosshairAttachedOnScreenFlag = false
        }
    }

    private fun removeViewSafely(view: View?) {
        if (view == null) return
        runCatching { windowManager.removeView(view) }
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun hudTitle(): String {
        val prefix = if (prefs.autoMode) "AUTO" else "HUD"
        return "FPS THE BEST · $prefix · ${currentProfile.label.uppercase()}"
    }

    private fun updateHudTitle() {
        hudView?.render(lastSnapshot, hudTitle(), pingMs, if (boosting) "..." else "BOOST")
    }

    private fun startTicker() {
        tickerJob = scope.launch {
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                val interval = max(500L, currentProfile.refreshMs)

                val usageAccess = GameRepository.hasUsageAccess(this@HudService)
                if (prefs.autoMode && usageAccess && now - lastForegroundCheck >= 1000L) {
                    lastForegroundCheck = now
                    val pkg = withContext(Dispatchers.IO) {
                        runCatching { GameRepository.foregroundPackage(applicationContext) }.getOrNull()
                    }
                    if (pkg != autoForegroundGame) {
                        autoForegroundGame = pkg
                        applyWindowVisibility()
                    }
                }

                if (now - lastMetricsAt >= interval) {
                    lastMetricsAt = now
                    val snapshot = withContext(Dispatchers.IO) {
                        runCatching { repository.readSnapshot() }.getOrNull()
                    }
                    lastSnapshot = snapshot
                    if (now - lastPingAt >= 5000L && !pingInFlight) {
                        lastPingAt = now
                        pingInFlight = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { repository.tcpPing("1.1.1.1") }.getOrNull()
                            }
                            pingMs = result
                            pingInFlight = false
                        }
                    }
                    hudView?.render(snapshot, hudTitle(), pingMs, if (boosting) "..." else "BOOST")
                }
                delay(250)
            }
        }
    }

    private fun handleQuickBoost() {
        if (boosting) return
        boosting = true
        hudView?.render(lastSnapshot, hudTitle(), pingMs, "...")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { Booster.boost(applicationContext) }.getOrNull()
            }
            boosting = false
            if (result != null) {
                Toast.makeText(
                    applicationContext,
                    "Boosted · freed ${result.freedMb} MB · ${result.requestedApps} apps backgrounded",
                    Toast.LENGTH_SHORT
                ).show()
            }
            hudView?.render(lastSnapshot, hudTitle(), pingMs, "BOOST")
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val ACTION_STOP = "com.fpsthebest.app.action.STOP_HUD"
        private const val CHANNEL_ID = "fps_hud"
        private const val NOTIFICATION_ID = 4201

        fun start(context: Context) {
            val intent = Intent(context, HudService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, HudService::class.java))
        }
    }
}
