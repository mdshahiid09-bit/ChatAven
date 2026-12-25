package com.chataven.android.data.remote

import com.chataven.android.core.SecretMasker
import com.chataven.android.data.local.EncryptedTokenStore
import com.chataven.android.domain.AgyModel
import com.chataven.android.domain.AgyUsage
import com.chataven.android.domain.EffortLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

sealed interface BridgeEvent {
    data class ChatToken(val turnId: String, val text: String) : BridgeEvent
    data class ChatTrace(val turnId: String, val text: String) : BridgeEvent
    data class ChatDone(val turnId: String, val stopped: Boolean, val exitCode: Int) : BridgeEvent
    data class ChatError(val turnId: String, val error: String) : BridgeEvent
    data class PtyOutput(val sessionId: String, val data: String) : BridgeEvent
    data class PtyExit(val sessionId: String, val exitCode: Int) : BridgeEvent
}

@Singleton
class BridgeWebSocketClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val tokenStore: EncryptedTokenStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val baseUrl = "http://127.0.0.1:18797"
    private val wsUrl = "ws://127.0.0.1:18797/ws"

    private var webSocket: WebSocket? = null
    private var retryAttempt = 0

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    private val _events = MutableSharedFlow<BridgeEvent>(extraBufferCapacity = 256)
    val events: SharedFlow<BridgeEvent> = _events

    fun connect() {
        if (webSocket != null) return
        val token = tokenStore.getOrCreateBridgeToken()
        val req = Request.Builder()
            .url(wsUrl)
            .header("Authorization", "Bearer $token")
            .build()

        webSocket = okHttpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                retryAttempt = 0
                _connected.value = true
            }

            override fun onMessage(ws: WebSocket, text: String) {
                parseFrame(text)
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                _connected.value = false
                webSocket = null
                scheduleSilentRetry()
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                _connected.value = false
                webSocket = null
                scheduleSilentRetry()
            }
        })
    }

    private fun scheduleSilentRetry() {
        scope.launch {
            val backoffMs = (1500L * (1L shl retryAttempt.coerceAtMost(4))).coerceAtMost(15_000L)
            retryAttempt++
            delay(backoffMs)
            connect()
        }
    }

    private fun parseFrame(raw: String) {
        runCatching {
            val j = JSONObject(raw)
            when (j.optString("type")) {
                "chat_token" -> _events.tryEmit(BridgeEvent.ChatToken(j.optString("turnId"), j.optString("text")))
                "chat_trace" -> _events.tryEmit(BridgeEvent.ChatTrace(j.optString("turnId"), j.optString("text")))
                "chat_done" -> _events.tryEmit(
                    BridgeEvent.ChatDone(j.optString("turnId"), j.optBoolean("stopped"), j.optInt("exitCode"))
                )
                "chat_error" -> _events.tryEmit(
                    BridgeEvent.ChatError(j.optString("turnId"), SecretMasker.mask(j.optString("error")))
                )
                "pty_output" -> _events.tryEmit(BridgeEvent.PtyOutput(j.optString("sessionId"), j.optString("data")))
                "pty_exit" -> _events.tryEmit(BridgeEvent.PtyExit(j.optString("sessionId"), j.optInt("exitCode")))
            }
        }
    }

    fun sendChat(turnId: String, prompt: String, modelId: String, effort: EffortLevel, workspacePath: String = "."): Boolean {
        val payload = JSONObject().apply {
            put("type", "chat_start")
            put("turnId", turnId)
            put("prompt", prompt)
            put("model", modelId)
            put("effort", effort.cliFlag)
            put("workspacePath", workspacePath)
        }
        return webSocket?.send(payload.toString()) == true
    }

    fun stopChat(turnId: String) {
        val payload = JSONObject().apply {
            put("type", "chat_stop")
            put("turnId", turnId)
        }
        webSocket?.send(payload.toString())
    }

    fun startPty(sessionId: String = "main") {
        val payload = JSONObject().apply {
            put("type", "pty_start")
            put("sessionId", sessionId)
        }
        webSocket?.send(payload.toString())
    }

    fun sendPtyInput(data: String, sessionId: String = "main") {
        val payload = JSONObject().apply {
            put("type", "pty_input")
            put("sessionId", sessionId)
            put("data", data)
        }
        webSocket?.send(payload.toString())
    }

    suspend fun ping(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/v1/ping")
                .header("Authorization", "Bearer ${tokenStore.getOrCreateBridgeToken()}")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun startGoogleOAuth(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/v1/auth/start")
                .header("Authorization", "Bearer ${tokenStore.getOrCreateBridgeToken()}")
                .post("{}".toRequestBody("application/json".toMediaType()))
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val url = json.optString("authUrl")
                if (!resp.isSuccessful || url.isBlank()) {
                    throw IllegalStateException(json.optString("message", "Local agy CLI not reachable."))
                }
                url
            }
        }
    }

    suspend fun verifyAuthorizeCode(code: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("code", code.trim()).toString()
            val req = Request.Builder()
                .url("$baseUrl/v1/auth/verify")
                .header("Authorization", "Bearer ${tokenStore.getOrCreateBridgeToken()}")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                if (!resp.isSuccessful || !json.optBoolean("ok")) {
                    throw IllegalStateException(json.optString("error", "Authorize code verification failed."))
                }
                json.optString("output", "Verified")
            }
        }
    }

    suspend fun fetchAccountModels(): Result<List<AgyModel>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/v1/models")
                .header("Authorization", "Bearer ${tokenStore.getOrCreateBridgeToken()}")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val arr = json.optJSONArray("models") ?: return@use emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                        add(
                            AgyModel(
                                id = id,
                                displayName = item.optString("name", id),
                                supportsEffort = item.optBoolean("supportsEffort", true)
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun fetchUsage(): Result<AgyUsage?> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/v1/usage")
                .header("Authorization", "Bearer ${tokenStore.getOrCreateBridgeToken()}")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                val u = json.optJSONObject("usage") ?: return@use null
                AgyUsage(
                    usedPercent = u.optInt("usedPercent", 0),
                    resetWindowLabel = u.optString("resetWindow", ""),
                    tasksToday = u.optInt("tasksToday", 0),
                    planName = u.optString("plan", "Connected")
                )
            }
        }
    }
}
