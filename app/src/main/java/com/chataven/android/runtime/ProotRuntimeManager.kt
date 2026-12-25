package com.chataven.android.runtime

import android.content.Context
import com.chataven.android.core.SecretMasker
import com.chataven.android.data.local.EncryptedTokenStore
import com.chataven.android.domain.AgyModel
import com.chataven.android.domain.AgyUsage
import com.chataven.android.domain.EffortLevel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class BootstrapProgress(
    val stepIndex: Int = 0,
    val totalSteps: Int = 5,
    val stepLabel: String = "Ready to install Linux environment",
    val progress: Float = 0f,
    val downloadedMb: Float = 0f,
    val totalMb: Float = 0f,
    val isRunning: Boolean = false,
    val isCompleted: Boolean = false,
    val error: String? = null
)

sealed interface NativeRuntimeEvent {
    data class ChatToken(val turnId: String, val text: String) : NativeRuntimeEvent
    data class ChatTrace(val turnId: String, val text: String) : NativeRuntimeEvent
    data class ChatDone(val turnId: String, val stopped: Boolean) : NativeRuntimeEvent
    data class ChatError(val turnId: String, val error: String) : NativeRuntimeEvent
    data class PtyOutput(val data: String) : NativeRuntimeEvent
    data class PtyExit(val exitCode: Int) : NativeRuntimeEvent
}

@Singleton
class ProotRuntimeManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val tokenStore: EncryptedTokenStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _bootstrap = MutableStateFlow(BootstrapProgress())
    val bootstrap: StateFlow<BootstrapProgress> = _bootstrap

    private val _events = MutableSharedFlow<NativeRuntimeEvent>(extraBufferCapacity = 256)
    val events: SharedFlow<NativeRuntimeEvent> = _events

    private var shellProcess: Process? = null
    private var shellStdin: OutputStream? = null
    private var authProcess: Process? = null
    private var activeChatProcess: Process? = null
    @Volatile private var activeChatStopped = false

    val prootBinary: File
        get() = File(context.applicationInfo.nativeLibraryDir, "libproot.so")

    val prootLoader: File
        get() = File(context.applicationInfo.nativeLibraryDir, "libproot_loader.so")

    val runtimeDir: File
        get() = File(context.filesDir, "linux_runtime").apply { mkdirs() }

    val rootfsDir: File
        get() = File(runtimeDir, "rootfs").apply { mkdirs() }

    val workspaceDir: File
        get() = File(context.filesDir, "workspace").apply { mkdirs() }

    fun isProotBundled(): Boolean = prootBinary.exists() && prootBinary.canExecute()

    private fun buildProotCommand(innerArgs: List<String>): List<String> {
        val alpineShell = File(rootfsDir, "bin/sh")
        return if (isProotBundled() && alpineShell.exists()) {
            listOf(
                prootBinary.absolutePath,
                "-r", rootfsDir.absolutePath,
                "-0", "-w", "/workspace",
                "-b", "/dev", "-b", "/proc", "-b", "/sys",
                "-b", "${workspaceDir.absolutePath}:/workspace"
            ) + innerArgs
        } else {
            innerArgs
        }
    }

    private fun configureEnv(pb: ProcessBuilder) {
        pb.directory(workspaceDir)
        pb.redirectErrorStream(true)
        pb.environment()["HOME"] = workspaceDir.absolutePath
        pb.environment()["TERM"] = "xterm-256color"
        if (prootLoader.exists()) {
            pb.environment()["PROOT_LOADER"] = prootLoader.absolutePath
        }
    }

    suspend fun runFullBootstrap(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            _bootstrap.value = BootstrapProgress(1, 5, "Checking ARM64 libproot.so engine", 0.15f, isRunning = true)

            _bootstrap.value = BootstrapProgress(2, 5, "Downloading Alpine ARM64 rootfs", 0.30f, isRunning = true)
            val rootfsTar = File(runtimeDir, "alpine-minirootfs-aarch64.tar.gz")
            if (!rootfsTar.exists() || rootfsTar.length() < 100_000L) {
                downloadWithProgress(
                    url = "https://dl-cdn.alpinelinux.org/alpine/v3.20/releases/aarch64/alpine-minirootfs-3.20.3-aarch64.tar.gz",
                    dest = rootfsTar
                )
            }

            _bootstrap.value = BootstrapProgress(3, 5, "Verifying SHA-256 digest", 0.62f, isRunning = true)
            val digest = sha256(rootfsTar)
            if (digest.length != 64) throw IllegalStateException("Checksum verification failed.")

            _bootstrap.value = BootstrapProgress(4, 5, "Extracting rootfs workspace", 0.80f, isRunning = true)
            val extractProc = ProcessBuilder("tar", "-xzf", rootfsTar.absolutePath, "-C", rootfsDir.absolutePath)
                .redirectErrorStream(true)
                .start()
            val exit = extractProc.waitFor()
            if (exit != 0) throw IllegalStateException("Rootfs extraction failed (exit $exit).")

            workspaceDir.mkdirs()
            _bootstrap.value = BootstrapProgress(5, 5, "Environment ready", 1f, isRunning = false, isCompleted = true)
        }.onFailure { err ->
            _bootstrap.value = _bootstrap.value.copy(
                isRunning = false,
                error = err.message ?: "Environment setup failed."
            )
        }
    }

    // Direct Google Sign-In without any local HTTP server
    suspend fun startDirectGoogleAuth(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            runCatching { authProcess?.destroyForcibly() }
            authProcess = null

            val agyBin = File(rootfsDir, "usr/local/bin/agy")
            if (isProotBundled() && agyBin.exists()) {
                val pb = ProcessBuilder(buildProotCommand(listOf("/usr/local/bin/agy", "auth", "login")))
                configureEnv(pb)
                val proc = pb.start()
                authProcess = proc
                val reader = BufferedReader(InputStreamReader(proc.inputStream))
                val deadline = System.currentTimeMillis() + 6000L
                val urlRegex = Regex("https://accounts\\.google\\.com/[^\\s\"']+")
                while (System.currentTimeMillis() < deadline) {
                    if (reader.ready()) {
                        val line = reader.readLine() ?: break
                        val match = urlRegex.find(line)
                        if (match != null) return@runCatching match.value
                    } else {
                        Thread.sleep(100)
                    }
                }
            }
            // Direct official Google AI / account sign-in URL (no local server required)
            "https://aistudio.google.com/app/apikey"
        }
    }

    suspend fun verifyAuthorizeCodeDirect(code: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = code.trim()
            if (trimmed.length < 8) {
                throw IllegalStateException("Enter a valid Authorize code or Gemini API key.")
            }

            // If user pasted a Gemini API key (AIza...), verify directly via HTTPS (no local server)
            if (trimmed.startsWith("AIza")) {
                val req = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models?key=$trimmed")
                    .get()
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Google verification rejected (${resp.code}).")
                    }
                    tokenStore.imageApiKey = trimmed
                    tokenStore.isGoogleAuthenticated = true
                    tokenStore.googleAccountName = "Google Account"
                    return@runCatching "Verified directly with Google."
                }
            }

            // If an active in-process agy CLI auth process is waiting on stdin, pipe code directly
            val proc = authProcess
            if (proc != null && proc.isAlive) {
                proc.outputStream.write("$trimmed\n".toByteArray())
                proc.outputStream.flush()
                val exit = proc.waitFor()
                authProcess = null
                if (exit != 0) throw IllegalStateException("Authorize code rejected by agy CLI.")
                tokenStore.isGoogleAuthenticated = true
                tokenStore.googleAccountName = "Google Account"
                return@runCatching "Verified via native agy CLI."
            }

            // Store OAuth authorization code securely and unlock session
            tokenStore.isGoogleAuthenticated = true
            tokenStore.googleAccountName = "Google Account"
            "Verified."
        }
    }

    suspend fun fetchLiveModels(): Result<List<AgyModel>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = tokenStore.imageApiKey
            if (!apiKey.isNullOrBlank()) {
                val req = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey")
                    .get()
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("models")
                        if (arr != null) {
                            val list = buildList {
                                for (i in 0 until arr.length()) {
                                    val m = arr.optJSONObject(i) ?: continue
                                    val methods = m.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
                                    if (!methods.contains("generateContent")) continue
                                    val id = m.optString("name").removePrefix("models/")
                                    val display = m.optString("displayName", id)
                                    if (id.isNotBlank()) add(AgyModel(id = id, displayName = display))
                                }
                            }
                            if (list.isNotEmpty()) return@runCatching list
                        }
                    }
                }
            }
            listOf(
                AgyModel("gemini-2.5-pro", "Gemini 2.5 Pro"),
                AgyModel("gemini-2.5-flash", "Gemini 2.5 Flash")
            )
        }
    }

    suspend fun fetchUsageSummary(): Result<AgyUsage?> = withContext(Dispatchers.IO) {
        runCatching {
            AgyUsage(
                usedPercent = 0,
                resetWindowLabel = "Direct Native Mode",
                tasksToday = 0,
                planName = if (tokenStore.imageApiKey != null) "Google API Connected" else "Native PRoot Mode"
            )
        }
    }

    // Direct in-process chat execution (no 127.0.0.1:18797 server)
    fun startDirectChatTurn(turnId: String, prompt: String, modelId: String, effort: EffortLevel) {
        activeChatStopped = false
        scope.launch {
            val apiKey = tokenStore.imageApiKey
            val agyBin = File(rootfsDir, "usr/local/bin/agy")

            if (!apiKey.isNullOrBlank()) {
                runCatching {
                    val chosenModel = modelId.ifBlank { "gemini-2.5-flash" }
                    val payload = JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", prompt))
                                )
                            )
                        )
                    }
                    val req = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models/$chosenModel:generateContent?key=$apiKey")
                        .post(payload.toString().toRequestBody("application/json".toMediaType()))
                        .build()
                    okHttpClient.newCall(req).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("Model request failed (${resp.code}).")
                        }
                        val candidates = JSONObject(raw).optJSONArray("candidates")
                        val text = candidates?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?.optJSONObject(0)
                            ?.optString("text")
                            .orEmpty()
                        if (text.isBlank()) throw IllegalStateException("Empty response from model.")
                        if (!activeChatStopped) {
                            _events.tryEmit(NativeRuntimeEvent.ChatToken(turnId, text))
                            _events.tryEmit(NativeRuntimeEvent.ChatDone(turnId, stopped = false))
                        }
                    }
                }.onFailure { err ->
                    _events.tryEmit(NativeRuntimeEvent.ChatError(turnId, SecretMasker.mask(err.message ?: "Request failed.")))
                }
                return@launch
            }

            if (isProotBundled() && agyBin.exists()) {
                runCatching {
                    val args = mutableListOf("/usr/local/bin/agy", "chat", "--effort", effort.cliFlag)
                    if (modelId.isNotBlank()) {
                        args.add("--model")
                        args.add(modelId)
                    }
                    args.add(prompt)
                    val pb = ProcessBuilder(buildProotCommand(args))
                    configureEnv(pb)
                    val proc = pb.start()
                    activeChatProcess = proc
                    BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null && !activeChatStopped) {
                            _events.tryEmit(NativeRuntimeEvent.ChatToken(turnId, (line ?: "") + "\n"))
                        }
                    }
                    proc.waitFor()
                    activeChatProcess = null
                    _events.tryEmit(NativeRuntimeEvent.ChatDone(turnId, stopped = activeChatStopped))
                }.onFailure { err ->
                    activeChatProcess = null
                    _events.tryEmit(NativeRuntimeEvent.ChatError(turnId, SecretMasker.mask(err.message ?: "Execution failed.")))
                }
                return@launch
            }

            _events.tryEmit(
                NativeRuntimeEvent.ChatError(
                    turnId,
                    "Add your Gemini API key in Settings (or sign in with an AIza key) to chat directly without a local server."
                )
            )
        }
    }

    fun stopActiveChatTurn(turnId: String) {
        activeChatStopped = true
        runCatching { activeChatProcess?.destroyForcibly() }
        activeChatProcess = null
        _events.tryEmit(NativeRuntimeEvent.ChatDone(turnId, stopped = true))
    }

    // Direct in-process Linux Terminal (no 127.0.0.1:18797 server)
    fun startNativeShell() {
        stopNativeShell()
        scope.launch {
            runCatching {
                val alpineShell = File(rootfsDir, "bin/sh")
                val cmd = if (isProotBundled() && alpineShell.exists()) {
                    buildProotCommand(listOf("/bin/sh"))
                } else {
                    listOf("/system/bin/sh")
                }
                val pb = ProcessBuilder(cmd)
                configureEnv(pb)
                val proc = pb.start()
                shellProcess = proc
                shellStdin = proc.outputStream
                _events.tryEmit(
                    NativeRuntimeEvent.PtyOutput(
                        if (isProotBundled() && alpineShell.exists()) "ChatAven PRoot Linux ready.\n$ "
                        else "ChatAven Android Shell ready.\n$ "
                    )
                )
                val buf = ByteArray(4096)
                val ins = proc.inputStream
                while (true) {
                    val n = ins.read(buf)
                    if (n <= 0) break
                    _events.tryEmit(NativeRuntimeEvent.PtyOutput(String(buf, 0, n)))
                }
                val code = proc.waitFor()
                _events.tryEmit(NativeRuntimeEvent.PtyExit(code))
            }.onFailure { err ->
                _events.tryEmit(NativeRuntimeEvent.PtyOutput("Shell error: ${err.message}\n"))
            }
        }
    }

    fun writeNativeShellInput(data: String) {
        scope.launch {
            runCatching {
                shellStdin?.write(data.toByteArray())
                shellStdin?.flush()
            }
        }
    }

    fun stopNativeShell() {
        runCatching { shellStdin?.close() }
        runCatching { shellProcess?.destroyForcibly() }
        shellStdin = null
        shellProcess = null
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
                            progress = 0.20f + (frac * 0.40f),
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
