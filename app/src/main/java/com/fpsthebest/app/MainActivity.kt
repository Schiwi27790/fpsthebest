package com.fpsthebest.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.provider.Settings
import android.media.projection.MediaProjectionManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.compose.setContent
import com.fpsthebest.app.capture.CaptureProcessingService
import com.fpsthebest.app.capture.FrameGenerationOverlayAccessibilityService
import com.fpsthebest.app.data.AppPrefs
import com.fpsthebest.app.ui.AppRoot
import com.fpsthebest.app.ui.theme.FpsTheBestTheme

class MainActivity : ComponentActivity() {
    private val captureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val service = Intent(this, CaptureProcessingService::class.java)
                .putExtra(CaptureProcessingService.EXTRA_RESULT_CODE, result.resultCode)
                .putExtra(CaptureProcessingService.EXTRA_RESULT_DATA, data)
            ContextCompat.startForegroundService(this, service)
        } else {
            AppPrefs(this).captureStatus = "CANCELLED · screen-capture permission was not granted"
        }
    }

    private fun requestCapture() {
        if (!FrameGenerationOverlayAccessibilityService.isEnabled(this)) {
            AppPrefs(this).captureStatus =
                "SETUP REQUIRED · enable FPS The Best Frame Output in Android Accessibility settings, then tap Start again"
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        if (!FrameGenerationOverlayAccessibilityService.isConnected()) {
            AppPrefs(this).captureStatus =
                "SETUP REQUIRED · wait for the frame-output service to connect, then tap Start again"
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        captureLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun stopCapture() {
        CaptureProcessingService.stop(this)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
        setContent {
            FpsTheBestTheme {
                AppRoot(onCaptureRequest = ::requestCapture, onCaptureStop = ::stopCapture)
            }
        }
    }
}
