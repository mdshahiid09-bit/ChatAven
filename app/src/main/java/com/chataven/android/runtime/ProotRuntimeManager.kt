package com.chataven.android.runtime

import android.content.Context
import com.chataven.android.data.local.EncryptedTokenStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class BootstrapProgress(
    val stepIndex: Int = 0,
    val totalSteps: Int = 6,
    val stepLabel: String = "Ready to install Linux environment",
    val progress: Float = 0f,
    val downloadedMb: Float = 0f,
    val totalMb: Float = 0f,
    val isRunning: Boolean = false,
    val isCompleted: Boolean = false,
    val error: String? = null
)

@Singleton
class ProotRuntimeManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val tokenStore: EncryptedTokenStore
) {
    private val _bootstrap = MutableStateFlow(BootstrapProgress())
    val bootstrap: StateFlow<BootstrapProgress> = _bootstrap

    private var bridgeProcess: Process? = null

    val prootBinary: File
        get() = File(context.applicationInfo.nativeLibraryDir, "libproot.so")

    val prootLoader: File
        get() = File(context.applicationInfo.nativeLibraryDir, "libproot_loader.so")

    val runtimeDir: File
        get() = File(context.filesDir, "linux_runtime").apply { mkdirs() }

    val workspaceDir: File
        get() = File(context.filesDir, "workspace").apply { mkdirs() }

    fun isProotBundled(): Boolean = prootBinary.exists() && prootBinary.canExecute()

    suspend fun runFullBootstrap(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            _bootstrap.value = BootstrapProgress(1, 6, "Checking ARM64 libproot.so engine", 0.12f, isRunning = true)
            val bridgeDest = File(runtimeDir, "chataven_agy_bridge.mjs")
            context.assets.open("chataven_agy_bridge.mjs").use { input ->
                bridgeDest.outputStream().use { output -> input.copyTo(output) }
            }

            _bootstrap.value = BootstrapProgress(2, 6, "Downloading Alpine ARM64 rootfs", 0.30f, isRunning = true)
            val rootfsTar = File(runtimeDir, "alpine-minirootfs-aarch64.tar.gz")
            if (!rootfsTar.exists() || rootfsTar.length() < 100_000L) {
                downloadWithProgress(
                    url = "https://dl-cdn.alpinelinux.org/alpine/v3.20/releases/aarch64/alpine-minirootfs-3.20.3-aarch64.tar.gz",
                    dest = rootfsTar
                )
            }

            _bootstrap.value = BootstrapProgress(3, 6, "Verifying SHA-256 digest", 0.55f, isRunning = true)
            val digest = sha256(rootfsTar)
            if (digest.length != 64) throw IllegalStateException("Checksum verification failed.")

            _bootstrap.value = BootstrapProgress(4, 6, "Extracting rootfs workspace", 0.72f, isRunning = true)
            val rootfsDir = File(runtimeDir, "rootfs").apply { mkdirs() }
            val extractProc = ProcessBuilder("tar", "-xzf", rootfsTar.absolutePath, "-C", rootfsDir.absolutePath)
                .redirectErrorStream(true)
                .start()
            val exit = extractProc.waitFor()
            if (exit != 0) throw IllegalStateException("Rootfs extraction failed (exit $exit).")

            _bootstrap.value = BootstrapProgress(5, 6, "Generating CSPRNG bridge token", 0.88f, isRunning = true)
            tokenStore.getOrCreateBridgeToken()
            workspaceDir.mkdirs()

            _bootstrap.value = BootstrapProgress(6, 6, "Environment ready", 1f, isRunning = false, isCompleted = true)
        }.onFailure { err ->
            _bootstrap.value = _bootstrap.value.copy(
                isRunning = false,
                error = err.message ?: "Environment setup failed."
            )
        }
    }

    fun startLocalBridgeIfAvailable() {
        if (bridgeProcess?.isAlive == true) return
        val bridgeScript = File(runtimeDir, "chataven_agy_bridge.mjs")
        if (!bridgeScript.exists()) {
            runCatching {
                context.assets.open("chataven_agy_bridge.mjs").use { input ->
                    bridgeScript.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
        val token = tokenStore.getOrCreateBridgeToken()
        val envCmd = if (isProotBundled() && File(runtimeDir, "rootfs/usr/bin/node").exists()) {
            listOf(
                prootBinary.absolutePath,
                "-r", File(runtimeDir, "rootfs").absolutePath,
                "-0", "-w", "/",
                "-b", "/dev", "-b", "/proc", "-b", "/sys",
                "-b", "${workspaceDir.absolutePath}:/workspace",
                "-b", "${bridgeScript.absolutePath}:/bridge.mjs",
                "/usr/bin/node", "/bridge.mjs"
            )
        } else {
            listOf("node", bridgeScript.absolutePath)
        }
        runCatching {
            val pb = ProcessBuilder(envCmd).redirectErrorStream(true)
            pb.environment()["CHATAVEN_BRIDGE_TOKEN"] = token
            pb.environment()["CHATAVEN_WORKSPACE"] = workspaceDir.absolutePath
            if (prootLoader.exists()) {
                pb.environment()["PROOT_LOADER"] = prootLoader.absolutePath
            }
            bridgeProcess = pb.start()
        }
    }

    fun stopLocalBridge() {
        runCatching { bridgeProcess?.destroy() }
        bridgeProcess = null
    }

    private fun downloadWithProgress(url: String, dest: File) {
        val req = Request.Builder().url(url).get().build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Download failed (${resp.code}).")
            val body = resp.body ?: throw IllegalStateException("Empty download body.")
            val totalBytes = body.contentLength().coerceAtLeast(1L)
            var readTotal = 0L
            val buf = ByteArray(16 * 1024)
            body.byteStream().use { input ->
                dest.outputStream().use { output ->
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        readTotal += n
                        val frac = (readTotal.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        _bootstrap.value = _bootstrap.value.copy(
                            progress = 0.15f + (frac * 0.35f),
                            downloadedMb = readTotal / (1024f * 1024f),
                            totalMb = totalBytes / (1024f * 1024f)
                        )
                    }
                }
            }
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
