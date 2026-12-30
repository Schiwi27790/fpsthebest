package com.fpsthebest.app.capture

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.os.SystemClock
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Full-screen mirror renderer. It uses Qualcomm's driver-provided AFME extension
 * when exposed by the active GLES driver. It never claims to replace CODM's own
 * SurfaceFlinger layer.
 */
class FrameGenerationRenderer(
    private val onStatus: (String, Int, Int, Int, Int) -> Unit
) : GLSurfaceView.Renderer {
    private val pendingLock = Any()
    private var pendingBitmap: Bitmap? = null

    private val textures = IntArray(3)
    private var latestIndex = -1
    private var previousIndex = -1
    private var width = 0
    private var height = 0
    private var program = 0
    private var vertexArray = 0
    private var samplerLocation = -1
    private var extrapolationPending = false

    @Volatile private var supportState = SUPPORT_UNKNOWN
    @Volatile var sourceFrames: Int = 0
        private set
    @Volatile var generatedFrames: Int = 0
        private set
    @Volatile var lastGpuTimeMs: Int = 0
        private set

    private var drawsInWindow = 0
    private var lastStatsAt = SystemClock.elapsedRealtime()

    fun submitFrame(bitmap: Bitmap): Boolean {
        if (supportState == SUPPORT_UNSUPPORTED) {
            bitmap.recycle()
            return false
        }
        synchronized(pendingLock) {
            pendingBitmap?.let { if (!it.isRecycled) it.recycle() }
            pendingBitmap = bitmap
        }
        return true
    }

    fun isSupported(): Boolean = supportState == SUPPORT_SUPPORTED

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        latestIndex = -1
        previousIndex = -1
        width = 0
        height = 0
        extrapolationPending = false
        program = 0
        GLES30.glClearColor(0f, 0f, 0f, 1f)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        val extensionCount = IntArray(1)
        GLES30.glGetIntegerv(GLES30.GL_NUM_EXTENSIONS, extensionCount, 0)
        val extensionListed = (0 until extensionCount[0]).any {
            GLES30.glGetStringi(GLES30.GL_EXTENSIONS, it) == "GL_QCOM_frame_extrapolation"
        }
        val entryPointAvailable = runCatching {
            AdrenoFrameMotion.hasFrameExtrapolation()
        }.getOrDefault(false)
        supportState = if (extensionListed && entryPointAvailable) {
            SUPPORT_SUPPORTED
        } else {
            SUPPORT_UNSUPPORTED
        }
        if (supportState == SUPPORT_UNSUPPORTED) {
            onStatus(
                "UNSUPPORTED · Qualcomm GL_QCOM_frame_extrapolation is not exposed by this driver",
                sourceFrames, generatedFrames, lastGpuTimeMs, 0
            )
            return
        }

        try {
            program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            samplerLocation = GLES30.glGetUniformLocation(program, "uTexture")
            val vao = IntArray(1)
            GLES30.glGenVertexArrays(1, vao, 0)
            vertexArray = vao[0]
            GLES30.glGenTextures(3, textures, 0)
        } catch (error: Throwable) {
            supportState = SUPPORT_UNSUPPORTED
            onStatus(
                "AFME INIT ERROR · ${error.message ?: "OpenGL setup failed"}",
                sourceFrames, generatedFrames, lastGpuTimeMs, 0
            )
            return
        }
        for (texture in textures) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        }
        onStatus(
            "CAPTURING · AFME READY · Qualcomm frame extrapolation extension verified",
            sourceFrames, generatedFrames, lastGpuTimeMs, 0
        )
    }

    override fun onSurfaceChanged(gl: GL10?, surfaceWidth: Int, surfaceHeight: Int) {
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (supportState != SUPPORT_SUPPORTED || program == 0) {
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
            return
        }

        val incoming = synchronized(pendingLock) {
            val frame = pendingBitmap
            pendingBitmap = null
            frame
        }

        if (incoming != null) {
            uploadSource(incoming)
            if (!incoming.isRecycled) incoming.recycle()
            drawTexture(textures[latestIndex])
        } else if (extrapolationPending && previousIndex >= 0 && latestIndex >= 0) {
            val started = SystemClock.elapsedRealtimeNanos()
            val success = AdrenoFrameMotion.extrapolate(
                textures[previousIndex], textures[latestIndex], textures[2], 0.5f
            )
            lastGpuTimeMs = ((SystemClock.elapsedRealtimeNanos() - started) / 1_000_000L).toInt()
            extrapolationPending = false
            if (success) {
                generatedFrames++
                drawTexture(textures[2])
            } else {
                onStatus(
                    "CAPTURING · AFME ERROR · driver rejected extrapolation command",
                    sourceFrames, generatedFrames, lastGpuTimeMs, 0
                )
                drawTexture(textures[latestIndex])
            }
        } else if (latestIndex >= 0) {
            drawTexture(textures[latestIndex])
        } else {
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        }

        drawsInWindow++
        val now = SystemClock.elapsedRealtime()
        if (now - lastStatsAt >= 1000L) {
            val outputDrawHz = drawsInWindow * 1000 / (now - lastStatsAt).toInt().coerceAtLeast(1)
            onStatus(
                "CAPTURING · AFME ACTIVE · source $sourceFrames · generated $generatedFrames · overlay draw $outputDrawHz Hz",
                sourceFrames, generatedFrames, lastGpuTimeMs, outputDrawHz
            )
            drawsInWindow = 0
            lastStatsAt = now
        }
    }

    private fun uploadSource(bitmap: Bitmap) {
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
        }

        val targetIndex = if (latestIndex == 0) 1 else 0
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[targetIndex])
        GLUtils.texSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, bitmap)

        previousIndex = latestIndex
        latestIndex = targetIndex
        sourceFrames++
        extrapolationPending = previousIndex >= 0
    }

    private fun drawTexture(texture: Int) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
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
                vUv = p * 0.5;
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
