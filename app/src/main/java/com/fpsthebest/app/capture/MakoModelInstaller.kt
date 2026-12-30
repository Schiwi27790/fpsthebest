package com.fpsthebest.app.capture

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads the externally licensed MAKO-FG V1.24 model into private app storage.
 *
 * Every file is pinned to an immutable Hugging Face revision and SHA-256 digest.
 * A file is only moved into its final location after its digest has been verified.
 * The model is not bundled in the APK and is restricted to non-commercial use.
 */
object MakoModelInstaller {
    private const val REVISION = "18d7d690515a658c993f84029b245cb710cb83f2"
    private const val REPOSITORY = "eugeniosegala/MAKO-FG"
    private const val ATTRIBUTION = "MAKO FG by Eugenio Segala"
    private const val LICENSE_NOTICE =
        "CC BY-NC 4.0; non-commercial research and educational use only."

    private val installMutex = Mutex()

    private val files = linkedMapOf(
        "LICENSE" to "e990112837dcd5af880065d292f22f394f87c69912f957eabc54dc0285c6a7fc",
        "model/mixture.spv" to "f5395a370e03783273c68295c1b11215e8c0c7c978e07299b68d7e843d6c0e8e",
        "model/ops.spv" to "431ec6d0224111435a62e9e1235d844cc9180083e9e5c79461b47d46a2b950ea",
        "model/transport.spv" to "d2285a08b046fcb40ef63254589df3e1defa43e11e8f1026dd9a10c922db992d",
        "model/weights.bin" to "08ed3acfefa71a6d29a208e9a64c73d6593bfc2e83eb0230fe4f8d62ff7ea781"
    )

    /** Returns the verified model directory expected by bb_lsfg_init_v2. */
    suspend fun install(context: Context): File = installMutex.withLock {
        withContext(Dispatchers.IO) {
            val root = File(context.applicationContext.filesDir, "mako-fg")
            if (!root.exists() && !root.mkdirs()) {
                throw IllegalStateException("Cannot create private MAKO model directory")
            }

            val baseUrl =
                "https://huggingface.co/$REPOSITORY/resolve/$REVISION/"
            files.forEach { (relativePath, expectedHash) ->
                val destination = File(root, relativePath)
                if (destination.isFile && sha256(destination) == expectedHash) {
                    return@forEach
                }

                destination.parentFile?.let {
                    if (!it.exists() && !it.mkdirs()) {
                        throw IllegalStateException("Cannot create model directory")
                    }
                }

                val temporary = File(destination.parentFile, destination.name + ".part")
                if (temporary.exists() && !temporary.delete()) {
                    throw IllegalStateException("Cannot clear incomplete model download")
                }

                try {
                    downloadAndVerify(
                        URL(baseUrl + relativePath),
                        temporary,
                        expectedHash
                    )
                    if (destination.exists() && !destination.delete()) {
                        throw IllegalStateException("Cannot replace old model file")
                    }
                    if (!temporary.renameTo(destination)) {
                        throw IllegalStateException("Cannot atomically install verified model file")
                    }
                } catch (error: Throwable) {
                    temporary.delete()
                    throw error
                }
            }

            File(root, "bloodframe-model.json").writeText(
                """{
  "version": "1.24",
  "repository": "$REPOSITORY",
  "revision": "$REVISION",
  "attribution": "$ATTRIBUTION",
  "license": "$LICENSE_NOTICE",
  "verified": true
}
"""
            )

            val modelDirectory = File(root, "model")
            val missing = listOf("mixture.spv", "ops.spv", "transport.spv", "weights.bin")
                .filter { name ->
                    val file = File(modelDirectory, name)
                    val relative = "model/$name"
                    !file.isFile || sha256(file) != files.getValue(relative)
                }
            if (missing.isNotEmpty()) {
                throw IllegalStateException("MAKO model verification failed: ${missing.joinToString()}")
            }
            modelDirectory
        }
    }

    private fun downloadAndVerify(url: URL, destination: File, expectedHash: String) {
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "FPS-The-Best/1.1 MAKO-model-installer")
        }
        try {
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("Model server returned HTTP $status")
            }
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output, DEFAULT_BUFFER_SIZE)
                    output.fd.sync()
                }
            }
            val actualHash = sha256(destination)
            if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                throw SecurityException("MAKO model SHA-256 mismatch; rejected downloaded file")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
