package com.fpsthebest.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AppPrefs(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("fps_the_best", Context.MODE_PRIVATE)

    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision

    private val listener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            _revision.value = _revision.value + 1
        }

    init {
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    var hudEnabled: Boolean
        get() = sp.getBoolean("hud_enabled", true)
        set(value) {
            sp.edit().putBoolean("hud_enabled", value).apply()
        }

    var crosshairEnabled: Boolean
        get() = sp.getBoolean("crosshair_enabled", true)
        set(value) {
            sp.edit().putBoolean("crosshair_enabled", value).apply()
        }

    var autoMode: Boolean
        get() = sp.getBoolean("auto_mode", false)
        set(value) {
            sp.edit().putBoolean("auto_mode", value).apply()
        }

    var overlayWanted: Boolean
        get() = sp.getBoolean("overlay_wanted", false)
        set(value) {
            sp.edit().putBoolean("overlay_wanted", value).apply()
        }

    var overlayRunning: Boolean
        get() = sp.getBoolean("overlay_running", false)
        set(value) {
            sp.edit().putBoolean("overlay_running", value).apply()
        }

    var beaconX: Int
        get() = sp.getInt("beacon_x", -1)
        set(value) {
            sp.edit().putInt("beacon_x", value).apply()
        }

    var beaconY: Int
        get() = sp.getInt("beacon_y", -1)
        set(value) {
            sp.edit().putInt("beacon_y", value).apply()
        }

    var hudX: Int
        get() = sp.getInt("hud_x", -1)
        set(value) {
            sp.edit().putInt("hud_x", value).apply()
        }

    var hudY: Int
        get() = sp.getInt("hud_y", -1)
        set(value) {
            sp.edit().putInt("hud_y", value).apply()
        }

    var crosshairShape: String
        get() = sp.getString("crosshair_shape", CrosshairShape.CROSS.name) ?: CrosshairShape.CROSS.name
        set(value) {
            sp.edit().putString("crosshair_shape", value).apply()
        }

    var crosshairColor: Int
        get() = sp.getInt("crosshair_color", 0xFFB8FF2C.toInt())
        set(value) {
            sp.edit().putInt("crosshair_color", value).apply()
        }

    var crosshairSize: Int
        get() = sp.getInt("crosshair_size", 10)
        set(value) {
            sp.edit().putInt("crosshair_size", value).apply()
        }

    var crosshairGap: Int
        get() = sp.getInt("crosshair_gap", 4)
        set(value) {
            sp.edit().putInt("crosshair_gap", value).apply()
        }

    var crosshairThickness: Int
        get() = sp.getInt("crosshair_thickness", 2)
        set(value) {
            sp.edit().putInt("crosshair_thickness", value).apply()
        }

    var crosshairAlpha: Float
        get() = sp.getFloat("crosshair_alpha", 0.9f)
        set(value) {
            sp.edit().putFloat("crosshair_alpha", value).apply()
        }

    var crosshairOutline: Boolean
        get() = sp.getBoolean("crosshair_outline", true)
        set(value) {
            sp.edit().putBoolean("crosshair_outline", value).apply()
        }

    var crosshairOffsetX: Int
        get() = sp.getInt("crosshair_offset_x", 0)
        set(value) {
            sp.edit().putInt("crosshair_offset_x", value).apply()
        }

    var crosshairOffsetY: Int
        get() = sp.getInt("crosshair_offset_y", 0)
        set(value) {
            sp.edit().putInt("crosshair_offset_y", value).apply()
        }

    fun crosshairConfig(): CrosshairConfig = CrosshairConfig(
        shape = CrosshairShape.values().firstOrNull { it.name == crosshairShape } ?: CrosshairShape.CROSS,
        color = crosshairColor,
        sizeDp = crosshairSize,
        gapDp = crosshairGap,
        thicknessDp = crosshairThickness,
        alpha = crosshairAlpha,
        outline = crosshairOutline,
        offsetXDp = crosshairOffsetX,
        offsetYDp = crosshairOffsetY
    )

    fun resetCrosshair() {
        setCrosshairConfig(CrosshairConfig())
    }

    fun setCrosshairConfig(c: CrosshairConfig) {
        sp.edit()
            .putString("crosshair_shape", c.shape.name)
            .putInt("crosshair_color", c.color)
            .putInt("crosshair_size", c.sizeDp)
            .putInt("crosshair_gap", c.gapDp)
            .putInt("crosshair_thickness", c.thicknessDp)
            .putFloat("crosshair_alpha", c.alpha)
            .putBoolean("crosshair_outline", c.outline)
            .putInt("crosshair_offset_x", c.offsetXDp)
            .putInt("crosshair_offset_y", c.offsetYDp)
            .apply()
    }

    fun profileFor(pkg: String): GameProfile =
        GameProfile.fromKey(sp.getString("profile_$pkg", null))

    fun setProfile(pkg: String, profile: GameProfile) {
        sp.edit().putString("profile_$pkg", profile.name).apply()
    }

    fun autoFor(pkg: String): Boolean = sp.getBoolean("auto_$pkg", true)

    fun setAutoFor(pkg: String, value: Boolean) {
        sp.edit().putBoolean("auto_$pkg", value).apply()
    }

    var frameBoostMode: String
        get() = sp.getString("frame_boost_mode", "OFF") ?: "OFF"
        set(value) {
            sp.edit().putString("frame_boost_mode", value).apply()
        }

    var frameBoostCustomHz: Int
        get() = sp.getInt("frame_boost_custom_hz", 120)
        set(value) {
            sp.edit().putInt("frame_boost_custom_hz", value).apply()
        }

    var lastGamePackage: String?
        get() = sp.getString("last_game_package", null)
        set(value) {
            sp.edit().putString("last_game_package", value).apply()
        }

    var captureStatus: String
        get() = sp.getString("capture_status", "IDLE · capture not started") ?: "IDLE · capture not started"
        set(value) { sp.edit().putString("capture_status", value).apply() }

    var captureFrames: Int
        get() = sp.getInt("capture_frames", 0)
        set(value) { sp.edit().putInt("capture_frames", value).apply() }

    var interpolationFrames: Int
        get() = sp.getInt("interpolation_frames", 0)
        set(value) { sp.edit().putInt("interpolation_frames", value).apply() }

    var captureDropped: Int
        get() = sp.getInt("capture_dropped", 0)
        set(value) { sp.edit().putInt("capture_dropped", value).apply() }

    var captureLatencyMs: Int
        get() = sp.getInt("capture_latency_ms", 0)
        set(value) { sp.edit().putInt("capture_latency_ms", value).apply() }

    // GameZ Engine settings
    var frameGenMode: String
        get() = sp.getString("frame_gen_mode", "OFF") ?: "OFF"
        set(value) {
            sp.edit().putString("frame_gen_mode", value).apply()
        }

    var competitiveLowLatency: Boolean
        get() = sp.getBoolean("competitive_low_latency", true)
        set(value) {
            sp.edit().putBoolean("competitive_low_latency", value).apply()
        }

    var flowScale: Int
        get() = sp.getInt("flow_scale", 100)
        set(value) {
            sp.edit().putInt("flow_scale", value).apply()
        }

    var spatialSharpness: Int
        get() = sp.getInt("spatial_sharpness", 0)
        set(value) {
            sp.edit().putInt("spatial_sharpness", value).apply()
        }

    var hdrVibranceEnabled: Boolean
        get() = sp.getBoolean("hdr_vibrance_enabled", false)
        set(value) {
            sp.edit().putBoolean("hdr_vibrance_enabled", value).apply()
        }

    var hdrVibrance: Int
        get() = sp.getInt("hdr_vibrance", 100)
        set(value) {
            sp.edit().putInt("hdr_vibrance", value).apply()
        }

    var visualFilter: String
        get() = sp.getString("visual_filter", "OFF") ?: "OFF"
        set(value) {
            sp.edit().putString("visual_filter", value).apply()
        }

    // GameZ Booster/Recorder settings
    var recordingFps: Int
        get() = sp.getInt("recording_fps", 60)
        set(value) {
            sp.edit().putInt("recording_fps", value).apply()
        }

    var recordingCodec: String
        get() = sp.getString("recording_codec", "H264") ?: "H264"
        set(value) {
            sp.edit().putString("recording_codec", value).apply()
        }

    var recordingSource: String
        get() = sp.getString("recording_source", "Z_FG_FPS") ?: "Z_FG_FPS"
        set(value) {
            sp.edit().putString("recording_source", value).apply()
        }

    var recordingAudio: String
        get() = sp.getString("recording_audio", "GAME") ?: "GAME"
        set(value) {
            sp.edit().putString("recording_audio", value).apply()
        }

    var cleanGameplayRecording: Boolean
        get() = sp.getBoolean("clean_gameplay_recording", true)
        set(value) {
            sp.edit().putBoolean("clean_gameplay_recording", value).apply()
        }

    var autoBitrate: Boolean
        get() = sp.getBoolean("auto_bitrate", true)
        set(value) {
            sp.edit().putBoolean("auto_bitrate", value).apply()
        }

    var refreshRateLock: String
        get() = sp.getString("refresh_rate_lock", "AUTO") ?: "AUTO"
        set(value) {
            sp.edit().putString("refresh_rate_lock", value).apply()
        }

    var overlayEdge: String
        get() = sp.getString("overlay_edge", "LEFT") ?: "LEFT"
        set(value) {
            sp.edit().putString("overlay_edge", value).apply()
        }

    var beaconOpacity: Int
        get() = sp.getInt("beacon_opacity", 60)
        set(value) {
            sp.edit().putInt("beacon_opacity", value).apply()
        }

    var allForegroundApps: Boolean
        get() = sp.getBoolean("all_foreground_apps", false)
        set(value) {
            sp.edit().putBoolean("all_foreground_apps", value).apply()
        }

    var focusShieldSilence: Boolean
        get() = sp.getBoolean("focus_shield_silence", false)
        set(value) {
            sp.edit().putBoolean("focus_shield_silence", value).apply()
        }

    var focusShieldAutoBrightness: Boolean
        get() = sp.getBoolean("focus_shield_auto_brightness", true)
        set(value) {
            sp.edit().putBoolean("focus_shield_auto_brightness", value).apply()
        }
}
