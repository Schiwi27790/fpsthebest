package com.fpsthebest.app.data

import android.graphics.Bitmap
import android.graphics.Bitmap.Config
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * CPU reference implementation of block-matching, motion-compensated frame interpolation.
 *
 * This synthesizes an intermediate bitmap from two consecutive source frames. It is not a
 * system-wide game frame-generation backend: an ordinary Android overlay cannot replace another
 * application's SurfaceFlinger output with this bitmap.
 *
 * Call from Dispatchers.Default/IO, never from the main thread. Input bitmaps remain caller-owned.
 */
object MotionCompensatedInterpolator {
    data class Result(
        val bitmap: Bitmap,
        val processingWidth: Int,
        val processingHeight: Int,
        val elapsedMs: Double,
        val motionBlocks: Int,
        val averageMotionPixels: Float,
        val fraction: Float
    )

    private data class Motion(val dx: Int, val dy: Int)

    /**
     * Generates an intermediate frame at fraction between previous and next.
     * Uses coarse luma block matching and bidirectional warping. This is a baseline algorithm,
     * not neural optical flow; occlusions, scene cuts, blur and large motion can create artifacts.
     */
    fun interpolate(
        previous: Bitmap,
        next: Bitmap,
        fraction: Float = 0.5f,
        maxDimension: Int = 640,
        maxPixels: Int = 600_000,
        blockSize: Int = 12,
        searchRadius: Int = 4
    ): Result {
        require(!previous.isRecycled && !next.isRecycled) { "Input frame has been recycled" }
        require(previous.width > 0 && previous.height > 0 && next.width > 0 && next.height > 0) {
            "Input frame is empty"
        }
        require(maxDimension >= 32 && maxPixels >= 1024) { "Processing limits are too small" }
        require(blockSize >= 4 && searchRadius in 0..16) { "Invalid motion-search parameters" }

        val t = fraction.coerceIn(0.01f, 0.99f)
        val started = System.nanoTime()
        val sourceWidth = min(previous.width, next.width)
        val sourceHeight = min(previous.height, next.height)
        val scale = min(
            1f,
            min(
                maxDimension.toFloat() / max(sourceWidth, sourceHeight),
                sqrt(maxPixels.toFloat() / (sourceWidth.toFloat() * sourceHeight))
            )
        )
        val width = max(1, (sourceWidth * scale).toInt())
        val height = max(1, (sourceHeight * scale).toInt())

        val aBitmap = if (previous.width == width && previous.height == height) previous
            else Bitmap.createScaledBitmap(previous, width, height, true)
        val bBitmap = if (next.width == width && next.height == height) next
            else Bitmap.createScaledBitmap(next, width, height, true)

        try {
            val count = width * height
            val a = IntArray(count)
            val b = IntArray(count)
            aBitmap.getPixels(a, 0, width, 0, 0, width, height)
            bBitmap.getPixels(b, 0, width, 0, 0, width, height)

            val columns = ceil(width.toDouble() / blockSize).toInt()
            val rows = ceil(height.toDouble() / blockSize).toInt()
            val vectors = Array(rows * columns) { Motion(0, 0) }
            var motionTotal = 0.0
            var motionBlocks = 0

            for (by in 0 until rows) {
                for (bx in 0 until columns) {
                    val left = bx * blockSize
                    val top = by * blockSize
                    val right = min(width, left + blockSize)
                    val bottom = min(height, top + blockSize)
                    var bestDx = 0
                    var bestDy = 0
                    var bestSad = Long.MAX_VALUE

                    for (dy in -searchRadius..searchRadius) {
                        for (dx in -searchRadius..searchRadius) {
                            var sad = 0L
                            var samples = 0
                            var y = top
                            while (y < bottom) {
                                var x = left
                                while (x < right) {
                                    val nx = (x + dx).coerceIn(0, width - 1)
                                    val ny = (y + dy).coerceIn(0, height - 1)
                                    sad += kotlin.math.abs(luma(a[y * width + x]) - luma(b[ny * width + nx]))
                                    samples++
                                    x += 2
                                }
                                y += 2
                            }
                            if (samples > 0 && sad < bestSad) {
                                bestSad = sad
                                bestDx = dx
                                bestDy = dy
                            }
                        }
                    }
                    vectors[by * columns + bx] = Motion(bestDx, bestDy)
                    motionTotal += sqrt((bestDx * bestDx + bestDy * bestDy).toDouble())
                    motionBlocks++
                }
            }

            val output = IntArray(count)
            for (y in 0 until height) {
                val by = min(rows - 1, y / blockSize)
                for (x in 0 until width) {
                    val motion = vectors[by * columns + min(columns - 1, x / blockSize)]
                    val ax = (x - motion.dx * t).toInt().coerceIn(0, width - 1)
                    val ay = (y - motion.dy * t).toInt().coerceIn(0, height - 1)
                    val nx = (x + motion.dx * (1f - t)).toInt().coerceIn(0, width - 1)
                    val ny = (y + motion.dy * (1f - t)).toInt().coerceIn(0, height - 1)
                    output[y * width + x] = mix(a[ay * width + ax], b[ny * width + nx], t)
                }
            }

            val bitmap = Bitmap.createBitmap(width, height, Config.ARGB_8888)
            bitmap.setPixels(output, 0, width, 0, 0, width, height)
            return Result(
                bitmap = bitmap,
                processingWidth = width,
                processingHeight = height,
                elapsedMs = (System.nanoTime() - started) / 1_000_000.0,
                motionBlocks = motionBlocks,
                averageMotionPixels = if (motionBlocks == 0) 0f else (motionTotal / motionBlocks).toFloat(),
                fraction = t
            )
        } finally {
            if (aBitmap !== previous && !aBitmap.isRecycled) aBitmap.recycle()
            if (bBitmap !== next && bBitmap !== aBitmap && !bBitmap.isRecycled) bBitmap.recycle()
        }
    }

    private fun luma(pixel: Int): Int {
        val r = (pixel ushr 16) and 0xff
        val g = (pixel ushr 8) and 0xff
        val b = pixel and 0xff
        return (77 * r + 150 * g + 29 * b) shr 8
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        val u = 1f - t
        val alpha = (((a ushr 24) and 0xff) * u + ((b ushr 24) and 0xff) * t).toInt()
        val red = (((a ushr 16) and 0xff) * u + ((b ushr 16) and 0xff) * t).toInt()
        val green = (((a ushr 8) and 0xff) * u + ((b ushr 8) and 0xff) * t).toInt()
        val blue = ((a and 0xff) * u + (b and 0xff) * t).toInt()
        return (alpha.coerceIn(0, 255) shl 24) or
            (red.coerceIn(0, 255) shl 16) or
            (green.coerceIn(0, 255) shl 8) or blue.coerceIn(0, 255)
    }
}
