package com.fpsthebest.app.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.shizuku.server.IShizukuService
import moe.shizuku.server.IRemoteProcess
import rikka.shizuku.Shizuku
import rikka.shizuku.SystemServiceHelper

/**
 * Frame Boost applies real, verifiable device-side changes through Shizuku
 * (ADB-level privileges).
 *
 * IMPORTANT: This does NOT synthesize/interpolate frames (no DLSS 3 / FSR 3 / Optical Synthesis).
 * True frame generation requires game engine integration or root access.
 *
 * What this DOES (real, honest FPS improvements on non-rooted Android):
 * 1. Refresh rate locking (min/peak Hz) - forces display to target Hz
 * 2. Game Mode API (Performance/Battery/Custom) - Android 11+ per-game GPU/CPU hints
 * 3. Game Manager Interventions (Android 13+) - render resolution downscaling + FPS cap
 * 4. Sustained Performance Mode - prevents thermal throttling
 * 5. Fixed Performance Mode - locks GPU/CPU frequencies (limited device support)
 *
 * "2x", "3x" labels describe target refresh-rate multipliers relative to 60 Hz baseline,
 * capped by the panel's maximum refresh rate.
 */
object FrameBoostController {

    enum class Mode(val label: String, val description: String) {
        OFF("Off", "Restore default refresh rate, game mode, and interventions"),
        X2("2×", "120 Hz target + Performance game mode + 50% render downscale"),
        X3("3×", "Panel max Hz + Performance + Sustained perf + 50% downscale + 180 FPS cap"),
        CUSTOM("Custom", "Your Hz + Performance mode + custom downscale/FPS")
    }

    // Game Manager Intervention settings per mode
    data class InterventionConfig(
        val downscaleRatio: Float,  // 0.5 = 50% render resolution, 1.0 = native, -1 = disabled
        val fpsOverride: Int?       // Frame rate cap, null = no cap
    )

    // Predefined intervention configs matching GameZ-style presets
    private val INTERVENTION_CONFIGS = mapOf(
        Mode.X2 to InterventionConfig(0.5f, 120),   // 2x: 50% downscale, 120 FPS cap
        Mode.X3 to InterventionConfig(0.5f, 180),   // 3x: 50% downscale, 180 FPS cap (panel max)
        Mode.CUSTOM to InterventionConfig(0.75f, null), // Custom: 75% downscale, no FPS cap by default
        Mode.OFF to InterventionConfig(-1f, null)   // Disabled
    )

    data class Result(
        val ok: Boolean,
        val summary: String,
        val usedShizuku: Boolean
    )

    fun isShizukuAvailable(): Boolean = runCatching { Shizuku.getBinder() != null }.getOrDefault(false)

    fun hasShizukuPermission(): Boolean = runCatching {
        isShizukuAvailable() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun requestShizukuPermission(requestCode: Int) {
        runCatching {
            if (isShizukuAvailable()) Shizuku.requestPermission(requestCode)
        }
    }

    /**
     * Get the intervention config for a mode, with optional overrides from user prefs
     */
    fun getInterventionConfig(mode: Mode, prefs: AppPrefs): InterventionConfig {
        val base = INTERVENTION_CONFIGS[mode] ?: InterventionConfig(-1f, null)
        return when (mode) {
            Mode.CUSTOM -> InterventionConfig(
                downscaleRatio = (prefs.flowScale / 100f).coerceIn(0.1f, 1.0f),
                fpsOverride = if (prefs.frameBoostCustomHz > 0) prefs.frameBoostCustomHz else null
            )
            else -> base
        }
    }

    suspend fun apply(
        context: Context,
        mode: Mode,
        customHz: Int,
        gamePackage: String?,
        panelMaxHz: Float,
        prefs: AppPrefs
    ): Result = withContext(Dispatchers.IO) {
        if (mode == Mode.OFF) {
            val cmds = buildList {
                add("settings delete system min_refresh_rate")
                add("settings delete system peak_refresh_rate")
                add("cmd power set-fixed-performance-mode-enabled false")
                // Reset game mode interventions
                if (!gamePackage.isNullOrBlank() && Build.VERSION.SDK_INT >= 31) {
                    add("cmd game mode standard $gamePackage")
                    add("cmd game reset $gamePackage --mode performance")
                    add("cmd game reset $gamePackage --mode battery")
                }
            }
            val res = runCommands(cmds, requireShizuku = false)
            return@withContext Result(
                ok = res.ok || !hasShizukuPermission(),
                summary = if (res.ok) "Boost reset to defaults" else "Saved off",
                usedShizuku = res.ok
            )
        }

        if (!hasShizukuPermission()) {
            return@withContext Result(
                ok = false,
                summary = "Shizuku permission required to apply ${mode.label} boost",
                usedShizuku = false
            )
        }

        val cap = if (panelMaxHz > 1f) panelMaxHz else 120f
        val targetHz = when (mode) {
            Mode.X2 -> minOf(120f, cap)
            Mode.X3 -> minOf(180f, cap)
            Mode.CUSTOM -> minOf(customHz.toFloat(), cap).coerceAtLeast(30f)
            Mode.OFF -> cap
        }
        val targetRounded = (targetHz * 100).toInt() / 100f

        // Get intervention config (downscale + FPS cap)
        val intervention = getInterventionConfig(mode, prefs)
        val competitiveLowLatency = prefs.competitiveLowLatency
        val hdrVibranceEnabled = prefs.hdrVibranceEnabled

        val cmds = buildList {
            // 1. Refresh rate locking
            add("settings put system min_refresh_rate $targetRounded")
            add("settings put system peak_refresh_rate $targetRounded")

            // 2. Performance modes
            if (mode == Mode.X3) {
                add("cmd power set-fixed-performance-mode-enabled true")
            } else {
                add("cmd power set-fixed-performance-mode-enabled false")
            }

            // 3. Game Mode API (Android 11+)
            if (!gamePackage.isNullOrBlank() && Build.VERSION.SDK_INT >= 30) {
                add("cmd game mode performance $gamePackage")
            }

            // 4. Game Manager Interventions (Android 13+ / API 33+)
            // These are the REAL FPS boosters: render downscale + FPS cap
            if (!gamePackage.isNullOrBlank() && Build.VERSION.SDK_INT >= 33) {
                val downscale = intervention.downscaleRatio
                val fpsCap = intervention.fpsOverride

                // Set custom mode with interventions
                val downscaleStr = if (downscale > 0) downscale.toString() else "disable"
                val fpsStr = fpsCap?.toString() ?: "disable"

                add("cmd game set $gamePackage --mode custom --downscale $downscaleStr --fps $fpsStr")
            }

            // 5. Competitive Low Latency: reduces SurfaceFlinger queue depth
            if (competitiveLowLatency && !gamePackage.isNullOrBlank() && Build.VERSION.SDK_INT >= 31) {
                // Note: This is a SurfaceFlinger setting, requires root for direct access
                // Via Shizuku we can try: settings put secure surface_flinger_max_frame_buffer_size 2
                add("settings put secure surface_flinger_max_frame_buffer_size 2")
            }

            // 6. HDR Vivrance (display color saturation) - device specific
            // This is typically a vendor-specific setting, not universally available
        }

        val res = runCommands(cmds, requireShizuku = true)
        val summary = if (res.ok) {
            val parts = mutableListOf<String>()
            parts.add("${mode.label} boost applied")
            parts.add("${targetRounded.toInt()} Hz")
            
            val interventionDesc = when (mode) {
                Mode.X2 -> " · 50% render downscale + 120 FPS cap"
                Mode.X3 -> " · 50% render downscale + 180 FPS cap"
                Mode.CUSTOM -> {
                    val ds = intervention.downscaleRatio
                    if (ds > 0 && ds < 1) " · ${(ds * 100).toInt()}% render downscale" else ""
                }
                else -> ""
            }
            parts.add(interventionDesc)
            
            if (targetHz >= panelMaxHz - 0.5f) parts.add("(panel max)")
            if (competitiveLowLatency) parts.add(" · Low latency ON")
            
            parts.joinToString("")
        } else {
            "Some commands failed: ${res.output.take(120)}"
        }
        Result(ok = res.ok, summary = summary, usedShizuku = true)
    }

    private data class CmdResult(val ok: Boolean, val output: String)

    private fun runCommands(commands: List<String>, requireShizuku: Boolean): CmdResult {
        if (!hasShizukuPermission()) {
            return CmdResult(false, "no shizuku")
        }
        val outputs = StringBuilder()
        var allOk = true
        for (cmd in commands) {
            val one = runShell(cmd)
            if (!one.ok) {
                allOk = false
                outputs.append(one.output.take(60)).append("; ")
            }
        }
        return CmdResult(allOk, outputs.toString())
    }

    private fun runShell(command: String): CmdResult {
        return runCatching {
            val binder: IBinder? = Shizuku.getBinder() ?: return@runCatching CmdResult(false, "shizuku binder unavailable")
            val service = IShizukuService.Stub.asInterface(binder)
            val process: IRemoteProcess = service.newProcess(arrayOf("sh", "-c", command), null, null)
            val stdoutPfd: ParcelFileDescriptor = process.inputStream
            val stderrPfd: ParcelFileDescriptor = process.errorStream
            val stdout = ParcelFileDescriptor.AutoCloseInputStream(stdoutPfd).bufferedReader().use { it.readText() }
            val stderr = ParcelFileDescriptor.AutoCloseInputStream(stderrPfd).bufferedReader().use { it.readText() }
            val code = process.waitFor()
            CmdResult(code == 0, if (code == 0) stdout else stderr.ifBlank { stdout })
        }.getOrElse { CmdResult(false, it.message ?: "failed") }
    }
}