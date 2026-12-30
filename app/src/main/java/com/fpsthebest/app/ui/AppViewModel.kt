package com.fpsthebest.app.ui

import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fpsthebest.app.capture.AdrenoFrameMotion
import com.fpsthebest.app.capture.MakoModelInstaller
import com.fpsthebest.app.data.AppPrefs
import com.fpsthebest.app.data.Booster
import com.fpsthebest.app.data.BoostResult
import com.fpsthebest.app.data.DeviceInfo
import com.fpsthebest.app.data.DeviceRepository
import com.fpsthebest.app.data.DeviceSnapshot
import com.fpsthebest.app.data.DisplayModeSummary
import com.fpsthebest.app.data.FrameBoostController
import com.fpsthebest.app.data.GameApp
import com.fpsthebest.app.data.GameProfile
import com.fpsthebest.app.data.GameRepository
import com.fpsthebest.app.data.PermissionSnapshot
import com.fpsthebest.app.data.PlatformUtils
import com.fpsthebest.app.overlay.HudService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class AppViewModel(application: Application) : AndroidViewModel(application) {

    val prefs = AppPrefs(application)
    val revision: StateFlow<Int> = prefs.revision

    private val repository = DeviceRepository(application)

    private val _snapshot = MutableStateFlow<DeviceSnapshot?>(null)
    val snapshot: StateFlow<DeviceSnapshot?> = _snapshot.asStateFlow()

    private val _deviceInfo = MutableStateFlow<DeviceInfo?>(null)
    val deviceInfo: StateFlow<DeviceInfo?> = _deviceInfo.asStateFlow()

    private val _displayModes = MutableStateFlow<List<DisplayModeSummary>>(emptyList())
    val displayModes: StateFlow<List<DisplayModeSummary>> = _displayModes.asStateFlow()

    private val _games = MutableStateFlow<List<GameApp>>(emptyList())
    val games: StateFlow<List<GameApp>> = _games.asStateFlow()

    private val _gamesLoaded = MutableStateFlow(false)
    val gamesLoaded: StateFlow<Boolean> = _gamesLoaded.asStateFlow()

    private val _permissions = MutableStateFlow(
        PermissionSnapshot(
            overlay = Settings.canDrawOverlays(application),
            usage = GameRepository.hasUsageAccess(application),
            notifications = PlatformUtils.notificationsGranted(application),
            batteryOptimizationIgnored = PlatformUtils.isIgnoringBatteryOptimizations(application)
        )
    )
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _boosting = MutableStateFlow(false)
    val boosting: StateFlow<Boolean> = _boosting.asStateFlow()

    private val _boostResult = MutableStateFlow<BoostResult?>(null)
    val boostResult: StateFlow<BoostResult?> = _boostResult.asStateFlow()

    private val _pingResults = MutableStateFlow<Map<String, Int?>>(emptyMap())
    val pingResults: StateFlow<Map<String, Int?>> = _pingResults.asStateFlow()

    private val _pingingHosts = MutableStateFlow<Set<String>>(emptySet())
    val pingingHosts: StateFlow<Set<String>> = _pingingHosts.asStateFlow()

    private val _frameBoostBusy = MutableStateFlow(false)
    val frameBoostBusy: StateFlow<Boolean> = _frameBoostBusy.asStateFlow()

    private val _frameBoostStatus = MutableStateFlow("")
    val frameBoostStatus: StateFlow<String> = _frameBoostStatus.asStateFlow()

    private val _makoModelStatus = MutableStateFlow("MAKO model not installed")
    val makoModelStatus: StateFlow<String> = _makoModelStatus.asStateFlow()

    private val _shizukuAvailable = MutableStateFlow(false)
    val shizukuAvailable: StateFlow<Boolean> = _shizukuAvailable.asStateFlow()

    private val _shizukuGranted = MutableStateFlow(false)
    val shizukuGranted: StateFlow<Boolean> = _shizukuGranted.asStateFlow()

    private val _selectedGame = MutableStateFlow<String?>(null)
    val selectedGame: StateFlow<String?> = _selectedGame.asStateFlow()

    private val binderListener = Shizuku.OnBinderReceivedListener { refreshShizuku() }
    private val deadListener = Shizuku.OnBinderDeadListener { refreshShizuku() }
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
        if (requestCode == SHIZUKU_REQUEST_CODE) refreshShizuku()
    }

    init {
        refreshStatic()
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderListener)
            Shizuku.addBinderDeadListener(deadListener)
            Shizuku.addRequestPermissionResultListener(permissionListener)
        }
        refreshShizuku()

        viewModelScope.launch {
            _games.value = withContext(Dispatchers.IO) {
                runCatching { GameRepository.loadGames(application) }.getOrDefault(emptyList())
            }
            _gamesLoaded.value = true
        }

        viewModelScope.launch {
            while (isActive) {
                _snapshot.value = withContext(Dispatchers.IO) {
                    runCatching { repository.readSnapshot() }.getOrNull()
                }
                refreshPermissions()
                delay(1500)
            }
        }

        viewModelScope.launch {
            val saved = prefs.frameBoostMode
            if (saved != FrameBoostController.Mode.OFF.name) {
                _frameBoostStatus.value = "Boost ${saved} saved — re-apply after reboot"
            }
        }
    }

    override fun onCleared() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderListener)
            Shizuku.removeBinderDeadListener(deadListener)
            Shizuku.removeRequestPermissionResultListener(permissionListener)
        }
        super.onCleared()
    }

    fun refreshStatic() {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { runCatching { repository.readDeviceInfo() }.getOrNull() }
            _deviceInfo.value = info
            _displayModes.value = withContext(Dispatchers.IO) {
                runCatching { repository.supportedModes() }.getOrDefault(emptyList())
            }
            refreshPermissions()
            refreshShizuku()
        }
    }

    fun refreshPermissions() {
        val app = getApplication<Application>()
        _permissions.value = PermissionSnapshot(
            overlay = Settings.canDrawOverlays(app),
            usage = GameRepository.hasUsageAccess(app),
            notifications = PlatformUtils.notificationsGranted(app),
            batteryOptimizationIgnored = PlatformUtils.isIgnoringBatteryOptimizations(app)
        )
    }

    fun refreshShizuku() {
        val available = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        _shizukuAvailable.value = available
        _shizukuGranted.value = runCatching {
            available && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun installMakoModel() {
        if (_makoModelStatus.value.startsWith("DOWNLOADING")) return
        _makoModelStatus.value = "DOWNLOADING · verifying pinned MAKO-FG V1.24 files"
        viewModelScope.launch {
            runCatching {
                val directory = MakoModelInstaller.install(getApplication())
                val runtimeResult = withContext(Dispatchers.IO) {
                    AdrenoFrameMotion.initializeBloodframe(directory.absolutePath)
                }
                if (!runtimeResult.startsWith("READY|")) {
                    throw IllegalStateException(runtimeResult.removePrefix("ERROR|"))
                }
                runtimeResult
            }.onSuccess { diagnostics ->
                _makoModelStatus.value =
                    "VULKAN BACKEND INITIALIZED · $diagnostics · ready for capture-session AHardwareBuffers"
            }.onFailure { error ->
                _makoModelStatus.value =
                    "VULKAN INIT ERROR · ${error.message ?: "model verification or runtime initialization failed"}"
            }
        }
    }

    fun requestShizukuPermission() {
        refreshShizuku()
        if (!_shizukuAvailable.value) {
            _frameBoostStatus.value = "Shizuku is not running. Open Shizuku and start it first."
            return
        }
        if (_shizukuGranted.value) {
            _frameBoostStatus.value = "Shizuku access already granted"
            return
        }
        runCatching { Shizuku.requestPermission(SHIZUKU_REQUEST_CODE) }
            .onFailure { _frameBoostStatus.value = "Could not request Shizuku permission" }
    }

    fun startOverlay() {
        val app = getApplication<Application>()
        if (!Settings.canDrawOverlays(app)) {
            _frameBoostStatus.value = "Grant overlay permission first"
            return
        }
        prefs.overlayWanted = true
        runCatching { HudService.start(app) }
            .onFailure {
                prefs.overlayWanted = false
                _frameBoostStatus.value = "Could not start overlay service: ${it.message ?: "unknown error"}"
            }
    }

    fun stopOverlay() {
        prefs.overlayWanted = false
        runCatching { HudService.stop(getApplication()) }
    }

    fun boostNow() {
        if (_boosting.value) return
        _boosting.value = true
        _boostResult.value = null
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { Booster.boost(getApplication()) }
            }.onSuccess { result ->
                _boostResult.value = result
                _frameBoostStatus.value =
                    "Cleanup finished · app cache cleared ${result.cacheClearedBytes / (1024 * 1024)} MB · available RAM ${result.beforeAvailMb} → ${result.afterAvailMb} MB"
            }.onFailure { error ->
                _boostResult.value = null
                _frameBoostStatus.value = "Cleanup failed: ${error.message ?: "unknown error"}"
            }
            _boosting.value = false
        }
    }

    fun ping(hosts: List<String>) {
        if (_pingingHosts.value.isNotEmpty()) return
        _pingingHosts.value = hosts.toSet()
        _pingResults.value = _pingResults.value - hosts.toSet()
        viewModelScope.launch {
            for (host in hosts) {
                val ms = withContext(Dispatchers.IO) { repository.tcpPing(host, timeoutMs = 1200) }
                _pingResults.value = _pingResults.value + (host to ms)
                _pingingHosts.value = _pingingHosts.value - host
            }
            _pingingHosts.value = emptySet()
        }
    }

    fun applyFrameBoost(mode: FrameBoostController.Mode) {
        if (_frameBoostBusy.value) return
        _frameBoostBusy.value = true
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val gamePkg = _selectedGame.value ?: prefs.lastGamePackage ?: _games.value.firstOrNull()?.packageName
                val panelMax = _deviceInfo.value?.peakRefreshRate ?: _snapshot.value?.refreshRateHz ?: 120f
                runCatching {
                    FrameBoostController.apply(
                        context = app,
                        mode = mode,
                        customHz = prefs.frameBoostCustomHz,
                        gamePackage = gamePkg,
                        panelMaxHz = panelMax,
                        prefs = prefs
                    )
                }.onSuccess { result ->
                    if (result.ok) {
                        prefs.frameBoostMode = mode.name
                        prefs.frameGenMode = mode.name
                        prefs.refreshRateLock = if (mode == FrameBoostController.Mode.OFF) {
                            "AUTO"
                        } else {
                            prefs.frameBoostCustomHz.toString()
                        }
                    }
                    _frameBoostStatus.value = result.summary
                }.onFailure { error ->
                    _frameBoostStatus.value = "Display request failed: ${error.message ?: "unknown error"}"
                }
            } finally {
                _frameBoostBusy.value = false
                refreshShizuku()
            }
        }
    }

    fun selectGame(pkg: String) {
        _selectedGame.value = pkg
        prefs.lastGamePackage = pkg
    }

    fun launchGame(pkg: String) {
        selectGame(pkg)
        val mode = FrameBoostController.Mode.values().firstOrNull { it.name == prefs.frameBoostMode }
            ?: FrameBoostController.Mode.OFF
        if (mode != FrameBoostController.Mode.OFF) {
            applyFrameBoost(mode)
        }
        GameRepository.launchGame(getApplication(), pkg)
    }

    fun setProfile(pkg: String, profile: GameProfile) {
        prefs.setProfile(pkg, profile)
    }

    fun setGameAuto(pkg: String, enabled: Boolean) {
        prefs.setAutoFor(pkg, enabled)
    }

    fun setAutoMode(enabled: Boolean) {
        val app = getApplication<Application>()
        if (enabled && !GameRepository.hasUsageAccess(app)) {
            _frameBoostStatus.value = "Usage access is required for automatic game detection."
            PlatformUtils.openUsageAccessSettings(app)
            return
        }
        prefs.autoMode = enabled
        _frameBoostStatus.value = if (enabled) "Automatic game detection enabled" else "Automatic game detection disabled"
    }

    fun applyCustomHz(hz: Int) {
        prefs.frameBoostCustomHz = hz
    }

    fun openHelp() {
        PlatformUtils.openUrl(getApplication(), "https://github.com/Schiwi27790/fpsthebest/wiki")
    }

    fun consumeStatusMessage() {
        _frameBoostStatus.value = ""
    }

    companion object {
        private const val SHIZUKU_REQUEST_CODE = 4242
    }
}
