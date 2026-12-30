package com.fpsthebest.app.capture

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.os.SystemClock
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Full-screen mirror renderer. The alpha-capable EGL surface remains transparent
 * until the first valid source frame is ready.
 */
class FrameGenerationRenderer(
    private val bloodframeMode: Boolean = false,
    private val onStatus: (String, Int, Int, Int, Int) -> Unit
) : GLSurfaceView.Renderer {
    private val pendingLock = Any()
    private var pendingBitmap: Bitmap? = null
    private var pendingIsGenerated = false
    /** Real frame to show on the draw after its generated in-between frame. */
    private var followUpBitmap: Bitmap? = null
    private val textures = IntArray(3)
    private var latestIndex = -1
    private var previousIndex = -1
    private var width = 0
    private var height = 0
    @Volatile private var surfaceWidth = 0
    @Volatile private var surfaceHeight = 0
    private var program = 0
    private var vertexArray = 0
    private var samplerLocation = -1
    private var extrapolationPending = false
    private var lastOutputWasExtrapolated = false

    @Volatile private var supportState = SUPPORT_UNKNOWN
    @Volatile private var failed = false
    @Volatile var sourceFrames: Int = 0
        private set
    @Volatile var generatedFrames: Int = 0
        private set
    @Volatile var lastGpuTimeMs: Int = 0
        private set

    private var drawsInWindow = 0
    private var lastStatsAt = SystemClock.elapsedRealtime()

    fun submitFrame(bitmap: Bitmap): Boolean {
        if (supportState == SUPPORT_UNSUPPORTED || failed) {
            bitmap.recycle()
            return false
        }
        synchronized(pendingLock) {
            pendingBitmap?.let { if (!it.isRecycled) it.recycle() }
            pendingBitmap = bitmap
            pendingIsGenerated = false
            followUpBitmap?.recycle()
            followUpBitmap = null
        }
        return true
    }

    fun submitGeneratedFrame(bitmap: Bitmap, source: Bitmap): Boolean {
        if (!bloodframeMode || failed) {
            bitmap.recycle()
            source.recycle()
            return false
        }
        synchronized(pendingLock) {
            pendingBitmap?.let { if (!it.isRecycled) it.recycle() }
            pendingBitmap = bitmap
            pendingIsGenerated = true
            followUpBitmap?.recycle()
            followUpBitmap = source
        }
        return true
    }

    fun isFeedback(frame: Bitmap): Boolean =
        FeedbackMarker.isPresent(frame, surfaceWidth, surfaceHeight)

    fun isSupported(): Boolean = supportState == SUPPORT_SUPPORTED && !failed

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        latestIndex = -1
        previousIndex = -1
        width = 0
        height = 0
        extrapolationPending = false
        lastOutputWasExtrapolated = false
        program = 0
        // Critical safety behavior: an empty/error frame is transparent, not black.
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)

        if (bloodframeMode) {
            supportState = SUPPORT_SUPPORTED
        } else {
            val extensionCount = IntArray(1)
            GLES30.glGetIntegerv(GLES30.GL_NUM_EXTENSIONS, extensionCount, 0)
            val extensionListed = (0 until extensionCount[0]).any {
                GLES30.glGetStringi(GLES30.GL_EXTENSIONS, it) == "GL_QCOM_frame_extrapolation"
            }
            val entryPointAvailable = runCatching {
                AdrenoFrameMotion.hasFrameExtrapolation()
            }.getOrDefault(false)
            supportState = if (extensionListed && entryPointAvailable) SUPPORT_SUPPORTED else SUPPORT_UNSUPPORTED
        }
        if (supportState == SUPPORT_UNSUPPORTED) {
            reportFailure("UNSUPPORTED · Qualcomm GL_QCOM_frame_extrapolation is not exposed by this driver")
            return
        }

        try {
            program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            samplerLocation = GLES30.glGetUniformLocation(program, "uTexture")
            val vao = IntArray(1)
            GLES30.glGenVertexArrays(1, vao, 0)
            vertexArray = vao[0]
            GLES30.glGenTextures(3, textures, 0)
            for (texture in textures) {
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            }
        } catch (error: Throwable) {
            supportState = SUPPORT_UNSUPPORTED
            reportFailure("AFME INIT ERROR · ${error.message ?: "OpenGL setup failed"}")
            return
        }
        onStatus(
            if (bloodframeMode) "BLOODFRAME READY · transparent output waiting for generated frames"
            else "AFME READY · transparent output waiting for first captured frame",
            sourceFrames, generatedFrames, lastGpuTimeMs, 0
        )
    }

    override fun onSurfaceChanged(gl: GL10?, surfaceWidth: Int, surfaceHeight: Int) {
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        this.surfaceWidth = surfaceWidth
        this.surfaceHeight = surfaceHeight
    }

    override fun onDrawFrame(gl: GL10?) {
        // Never expose an uninitialized or failed opaque buffer to the user.
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        if (supportState != SUPPORT_SUPPORTED || program == 0 || failed) return

        try {
            val pending = synchronized(pendingLock) {
                val frame = pendingBitmap ?: followUpBitmap.also { followUpBitmap = null }
                val generated = pendingIsGenerated
                pendingBitmap = null
                pendingIsGenerated = false
                frame to generated
            }
            val incoming = pending.first

            if (incoming != null) {
                val generatedInput = pending.second
                try {
                    uploadSource(incoming, isSource = !generatedInput)
                } finally {
                    if (!incoming.isRecycled) incoming.recycle()
                }
                if (bloodframeMode && generatedInput) {
                    generatedFrames++
                    lastOutputWasExtrapolated = true
                } else {
                    lastOutputWasExtrapolated = false
                }
                if (latestIndex >= 0) drawTexture(textures[latestIndex])
            } else if (!bloodframeMode && extrapolationPending && previousIndex >= 0 && latestIndex >= 0) {
                val started = SystemClock.elapsedRealtimeNanos()
                val success = AdrenoFrameMotion.extrapolate(
                    textures[previousIndex], textures[latestIndex], textures[2], 0.5f
                )
                lastGpuTimeMs = ((SystemClock.elapsedRealtimeNanos() - started) / 1_000_000L).toInt()
                extrapolationPending = false
                if (!success) {
                    reportFailure("AFME ERROR · driver rejected extrapolation command")
                    return
                }
                generatedFrames++
                lastOutputWasExtrapolated = true
                drawTexture(textures[2])
            } else if (lastOutputWasExtrapolated) {
                // Hold the synthesized frame until the next source frame arrives.
                // This is essential for a 60 Hz capture feeding a 120 Hz preview.
                drawTexture(textures[2])
            } else if (latestIndex >= 0) {
                drawTexture(textures[latestIndex])
            }

            if (latestIndex >= 0) FeedbackMarker.draw(surfaceHeight)

            drawsInWindow++
            val now = SystemClock.elapsedRealtime()
            if (now - lastStatsAt >= 1000L) {
                val outputDrawHz = drawsInWindow * 1000 / (now - lastStatsAt).toInt().coerceAtLeast(1)
                onStatus(
                    if (bloodframeMode) "CAPTURING · BLOODFRAME MAKO ACTIVE · source $sourceFrames · generated $generatedFrames · overlay draw $outputDrawHz Hz"
                    else "CAPTURING · AFME ACTIVE · source $sourceFrames · generated $generatedFrames · overlay draw $outputDrawHz Hz",
                    sourceFrames, generatedFrames, lastGpuTimeMs, outputDrawHz
                )
                drawsInWindow = 0
                lastStatsAt = now
            }
        } catch (error: Throwable) {
            reportFailure("AFME RENDER ERROR · ${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun reportFailure(message: String) {
        if (failed) return
        failed = true
        supportState = SUPPORT_UNSUPPORTED
        releasePending()
        onStatus(message, sourceFrames, generatedFrames, lastGpuTimeMs, 0)
    }

    private fun uploadSource(bitmap: Bitmap, isSource: Boolean) {
        if (bitmap.width <= 0 || bitmap.height <= 0) {
            throw IllegalArgumentException("Captured frame has invalid dimensions")
        }
        if (bitmap.width != width || bitmap.height != height) {
            width = bitmap.width
            height = bitmap.height
            for (texture in textures) {
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
                GLES30.glTexImage2D(
                    GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
                    width, height, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null
                )
            }
            latestIndex = -1
            previousIndex = -1
            extrapolationPending = false
            lastOutputWasExtrapolated = false
        }

        val targetIndex = if (latestIndex == 0) 1 else 0
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[targetIndex])
        GLUtils.texSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, bitmap)
        previousIndex = latestIndex
        latestIndex = targetIndex
        if (isSource) sourceFrames++
        extrapolationPending = previousIndex >= 0
    }

    private fun drawTexture(texture: Int) {
        // The extrapolation call can leave its texture-sized viewport or framebuffer
        // bound, which shrinks the output into a corner. Restore both on every draw.
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES30.glUseProgram(program)
        GLES30.glBindVertexArray(vertexArray)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glUniform1i(samplerLocation, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glBindVertexArray(0)
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertex = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fragment = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        val result = GLES30.glCreateProgram()
        GLES30.glAttachShader(result, vertex)
        GLES30.glAttachShader(result, fragment)
        GLES30.glLinkProgram(result)
        val status = IntArray(1)
        GLES30.glGetProgramiv(result, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(result)
            GLES30.glDeleteProgram(result)
            throw IllegalStateException("Frame overlay shader link failed: $log")
        }
        GLES30.glDeleteShader(vertex)
        GLES30.glDeleteShader(fragment)
        return result
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            throw IllegalStateException("Frame overlay shader compile failed: $log")
        }
        return shader
    }

    fun releasePending() {
        synchronized(pendingLock) {
            pendingBitmap?.let { if (!it.isRecycled) it.recycle() }
            pendingBitmap = null
            followUpBitmap?.recycle()
            followUpBitmap = null
        }
    }

    companion object {
        private const val SUPPORT_UNKNOWN = 0
        private const val SUPPORT_SUPPORTED = 1
        private const val SUPPORT_UNSUPPORTED = 2

        private const val VERTEX_SHADER = """
            #version 300 es
            out vec2 vUv;
            void main() {
                vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
                vUv = p;
                gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 300 es
            precision highp float;
            uniform sampler2D uTexture;
            in vec2 vUv;
            out vec4 outColor;
            void main() {
                outColor = texture(uTexture, vec2(vUv.x, 1.0 - vUv.y));
            }
        """
    }
}
