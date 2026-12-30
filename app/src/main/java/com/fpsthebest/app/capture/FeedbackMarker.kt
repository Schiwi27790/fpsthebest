package com.fpsthebest.app.capture

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES30
import kotlin.math.abs

/**
 * Small magenta/green block in the top-left corner of the output layer. If it
 * shows up in a captured frame, the capture includes our own output.
 */
object FeedbackMarker {
    private const val SIZE = 32

    fun draw(surfaceHeight: Int) {
        GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
        fill(0, surfaceHeight, 1f, 0f, 1f)
        fill(SIZE / 2, surfaceHeight, 0f, 1f, 0f)
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
    }

    private fun fill(x: Int, surfaceHeight: Int, r: Float, g: Float, b: Float) {
        GLES30.glScissor(x, surfaceHeight - SIZE, SIZE / 2, SIZE)
        GLES30.glClearColor(r, g, b, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
    }

    fun isPresent(frame: Bitmap, surfaceWidth: Int, surfaceHeight: Int): Boolean {
        if (surfaceWidth <= 0 || surfaceHeight <= 0) return false
        fun sample(x: Int): Int = frame.getPixel(
            (x * frame.width / surfaceWidth).coerceIn(0, frame.width - 1),
            (SIZE / 2 * frame.height / surfaceHeight).coerceIn(0, frame.height - 1)
        )
        return isNear(sample(SIZE / 4), 255, 0, 255) && isNear(sample(SIZE * 3 / 4), 0, 255, 0)
    }

    private fun isNear(color: Int, r: Int, g: Int, b: Int): Boolean =
        abs(Color.red(color) - r) < 64 && abs(Color.green(color) - g) < 64 && abs(Color.blue(color) - b) < 64
}
