package com.chataven.android.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chataven.android.core.NetworkMonitor
import com.chataven.android.core.SecretMasker
import com.chataven.android.data.local.ChatDao
import com.chataven.android.data.local.ChatMessageEntity
import com.chataven.android.data.local.ChatSessionEntity
import com.chataven.android.data.local.CloudBuildDao
import com.chataven.android.data.local.CloudBuildEntity
import com.chataven.android.data.local.EncryptedTokenStore
import com.chataven.android.data.local.McpServerDao
import com.chataven.android.data.local.McpServerEntity
import com.chataven.android.data.local.PreferencesRepository
import com.chataven.android.data.local.UserPrefs
import com.chataven.android.data.remote.BridgeEvent
import com.chataven.android.data.remote.BridgeWebSocketClient
import com.chataven.android.data.remote.GitHubApiClient
import com.chataven.android.data.remote.ImageGenerationClient
import com.chataven.android.domain.AgyModel
import com.chataven.android.domain.AgyUsage
import com.chataven.android.domain.AppThemeMode
import com.chataven.android.domain.EffortLevel
import com.chataven.android.domain.GitHubRepo
import com.chataven.android.domain.PermissionMode
import com.chataven.android.runtime.BootstrapProgress
import com.chataven.android.runtime.ProotRuntimeManager
import com.chataven.android.service.ChatAvenForegroundService
import com.chataven.android.service.CloudBuildWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class AuthUiState(
    val isAuthenticated: Boolean = false,
    val showConfirmDialog: Boolean = false,
    val awaitingCode: Boolean = false,
    val isVerifying: Boolean = false,
    val authUrl: String = "",
    val accountName: String = "",
    val accountEmail: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChatAvenViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefsRepo: PreferencesRepository,
    private val tokenStore: EncryptedTokenStore,
    private val chatDao: ChatDao,
    private val cloudBuildDao: CloudBuildDao,
    private val mcpDao: McpServerDao,
    private val bridgeClient: BridgeWebSocketClient,
    private val gitHubApi: GitHubApiClient,
    private val imageClient: ImageGenerationClient,
    private val runtimeManager: ProotRuntimeManager,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

    val prefs: StateFlow<UserPrefs> = prefsRepo.prefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPrefs())

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val bridgeConnected: StateFlow<Boolean> = bridgeClient.connected
    val bootstrapProgress: StateFlow<BootstrapProgress> = runtimeManager.bootstrap

    val recentSessions: StateFlow<List<ChatSessionEntity>> = chatDao.observeRecentSessions(8)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSessions: StateFlow<List<ChatSessionEntity>> = chatDao.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudBuilds: StateFlow<List<CloudBuildEntity>> = cloudBuildDao.observeBuilds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mcpServers: StateFlow<List<McpServerEntity>> = mcpDao.observeServers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId

    val activeMessages: StateFlow<List<ChatMessageEntity>> = _activeSessionId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else chatDao.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _authState = MutableStateFlow(
        AuthUiState(
            isAuthenticated = tokenStore.isGoogleAuthenticated,
            accountName = tokenStore.googleAccountName,
            accountEmail = tokenStore.googleAccountEmail
        )
    )
    val authState: StateFlow<AuthUiState> = _authState

    private val _models = MutableStateFlow<List<AgyModel>>(emptyList())
    val models: StateFlow<List<AgyModel>> = _models

    private val _usage = MutableStateFlow<AgyUsage?>(null)
    val usage: StateFlow<AgyUsage?> = _usage

    private val _repos = MutableStateFlow<List<GitHubRepo>>(emptyList())
    val repos: StateFlow<List<GitHubRepo>> = _repos

    private val _reposLoading = MutableStateFlow(false)
    val reposLoading: StateFlow<Boolean> = _reposLoading

    private val _activeTurnId = MutableStateFlow<String?>(null)
    val activeTurnId: StateFlow<String?> = _activeTurnId

    private val _terminalOutput = MutableStateFlow("")
    val terminalOutput: StateFlow<String> = _terminalOutput

    private val _composerDraft = MutableStateFlow("")
    val composerDraft: StateFlow<String> = _composerDraft

    private val _attachedUris = MutableStateFlow<List<Uri>>(emptyList())
    val attachedUris: StateFlow<List<Uri>> = _attachedUris

    private var activeAssistantMsgId: String? = null
    private val assistantBuffer = StringBuilder()
    private val traceBuffer = StringBuilder()

    init {
        seedBuiltInMcpServers()
        collectBridgeEvents()
        resumeTrackedCloudBuilds()
        if (tokenStore.isGoogleAuthenticated) {
            startBridgeService()
            refreshAccountModels()
            refreshUsage()
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(context, SecretMasker.mask(message), Toast.LENGTH_SHORT).show()
    }

    private fun seedBuiltInMcpServers() {
        viewModelScope.launch {
            mcpDao.upsert(
                McpServerEntity(
                    id = "builtin_github",
                    name = "GitHub MCP",
                    transport = "built_in",
                    endpointOrCommand = "https://api.github.com",
                    enabled = tokenStore.githubToken != null,
                    builtIn = true
                )
            )
            mcpDao.upsert(
                McpServerEntity(
                    id = "builtin_fs",
                    name = "Local Filesystem",
                    transport = "built_in",
                    endpointOrCommand = runtimeManager.workspaceDir.absolutePath,
                    enabled = true,
                    builtIn = true
                )
            )
        }
    }

    private fun resumeTrackedCloudBuilds() {
        viewModelScope.launch {
            cloudBuildDao.getActiveBuilds().forEach { build ->
                CloudBuildWorker.enqueue(context, build.repoFullName, build.runId)
            }
        }
    }

    private fun collectBridgeEvents() {
        viewModelScope.launch {
            bridgeClient.events.collect { ev ->
                when (ev) {
                    is BridgeEvent.ChatToken -> {
                        if (ev.turnId == _activeTurnId.value) {
                            assistantBuffer.append(ev.text)
                            persistStreamingAssistant(stopped = false)
                        }
                    }
                    is BridgeEvent.ChatTrace -> {
                        if (ev.turnId == _activeTurnId.value) {
                            traceBuffer.append(ev.text)
                            persistStreamingAssistant(stopped = false)
                        }
                    }
                    is BridgeEvent.ChatDone -> {
                        if (ev.turnId == _activeTurnId.value) {
                            persistStreamingAssistant(stopped = ev.stopped)
                            _activeTurnId.value = null
                            activeAssistantMsgId = null
                        }
                    }
                    is BridgeEvent.ChatError -> {
                        if (ev.turnId == _activeTurnId.value) {
                            _activeTurnId.value = null
                            activeAssistantMsgId = null
                            showToast(ev.error)
                        }
                    }
                    is BridgeEvent.PtyOutput -> {
                        _terminalOutput.value = (_terminalOutput.value + ev.data).takeLast(32_000)
                    }
                    is BridgeEvent.PtyExit -> {
                        _terminalOutput.value += "\n[process exited ${ev.exitCode}]\n"
                    }
                }
            }
        }
    }

    private fun persistStreamingAssistant(stopped: Boolean) {
        val sid = _activeSessionId.value ?: return
        val mid = activeAssistantMsgId ?: return
        viewModelScope.launch {
            chatDao.upsertMessage(
                ChatMessageEntity(
                    id = mid,
                    sessionId = sid,
                    role = "assistant",
                    content = assistantBuffer.toString(),
                    toolTrace = traceBuffer.toString().takeIf { it.isNotBlank() },
                    isStopped = stopped,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun startEnvironmentBootstrap() { viewModelScope.launch { runtimeManager.runFullBootstrap() } }
    fun completeOnboarding() { viewModelScope.launch { prefsRepo.setOnboardingCompleted(true) } }

    fun requestGoogleSignInPopup() { _authState.value = _authState.value.copy(showConfirmDialog = true) }
    fun dismissGoogleSignInPopup() { _authState.value = _authState.value.copy(showConfirmDialog = false) }

    fun launchGoogleBrowserAuth(onOpenUrl: (String) -> Unit) {
        _authState.value = _authState.value.copy(showConfirmDialog = false)
        startBridgeService()
        viewModelScope.launch {
            bridgeClient.startGoogleOAuth()
                .onSuccess { url ->
                    _authState.value = _authState.value.copy(awaitingCode = true, authUrl = url)
                    onOpenUrl(url)
                }
                .onFailure { err ->
                    _authState.value = _authState.value.copy(awaitingCode = true)
                    showToast(err.message ?: "Could not reach local agy CLI.")
                }
        }
    }

    fun verifyAuthorizeCode(code: String) {
        if (code.isBlank()) { showToast("Enter your Authorize code first."); return }
        _authState.value = _authState.value.copy(isVerifying = true)
        viewModelScope.launch {
            bridgeClient.verifyAuthorizeCode(code)
                .onSuccess {
                    tokenStore.isGoogleAuthenticated = true
                    if (tokenStore.googleAccountName.isBlank()) tokenStore.googleAccountName = "Connected Account"
                    _authState.value = _authState.value.copy(
                        isAuthenticated = true,
                        awaitingCode = false,
                        isVerifying = false,
                        accountName = tokenStore.googleAccountName,
                        accountEmail = tokenStore.googleAccountEmail
                    )
                    refreshAccountModels()
                    refreshUsage()
                }
                .onFailure { err ->
                    _authState.value = _authState.value.copy(isVerifying = false)
                    showToast(err.message ?: "Verification failed.")
                }
        }
    }

    fun signOutGoogle() {
        tokenStore.signOutGoogle()
        _activeSessionId.value = null
        _authState.value = AuthUiState(isAuthenticated = false)
    }

    fun startBridgeService() {
        runCatching {
            ContextCompat.startForegroundService(context, Intent(context, ChatAvenForegroundService::class.java))
        }
        bridgeClient.connect()
    }

    fun refreshAccountModels() {
        viewModelScope.launch {
            runCatching {
                val cached = json.decodeFromString<List<AgyModel>>(prefs.value.cachedModelsJson)
                if (cached.isNotEmpty()) _models.value = cached
            }
            bridgeClient.fetchAccountModels().onSuccess { live ->
                if (live.isNotEmpty()) {
                    _models.value = live
                    prefsRepo.setCachedModelsJson(json.encodeToString(live))
                    if (prefs.value.selectedModelId.isBlank()) {
                        prefsRepo.setSelectedModel(live.first().id, live.first().displayName)
                    }
                }
            }
        }
    }

    fun selectModel(model: AgyModel) { viewModelScope.launch { prefsRepo.setSelectedModel(model.id, model.displayName) } }
    fun selectEffort(level: EffortLevel) { viewModelScope.launch { prefsRepo.setEffort(level) } }
    fun refreshUsage() { viewModelScope.launch { bridgeClient.fetchUsage().onSuccess { _usage.value = it } } }

    fun updateComposerDraft(text: String) { _composerDraft.value = text }
    fun addAttachment(uri: Uri) { _attachedUris.value = _attachedUris.value + uri }
    fun removeAttachment(uri: Uri) { _attachedUris.value = _attachedUris.value - uri }

    fun startNewChat() {
        _activeSessionId.value = null
        _composerDraft.value = ""
        _attachedUris.value = emptyList()
    }

    fun openSession(sessionId: String) { _activeSessionId.value = sessionId }

    fun sendPrompt(rawPrompt: String, generateImage: Boolean = false) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank()) return
        if (!isOnline.value) { showToast("Internet disconnected. Reconnect to send."); return }

        viewModelScope.launch {
            val sid = _activeSessionId.value ?: UUID.randomUUID().toString().also { newId ->
                chatDao.upsertSession(
                    ChatSessionEntity(
                        id = newId,
                        title = prompt.take(48),
                        repoFullName = prefs.value.activeRepoFullName,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                _activeSessionId.value = newId
            }

            chatDao.upsertMessage(
                ChatMessageEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sid,
                    role = "user",
                    content = prompt,
                    createdAt = System.currentTimeMillis()
                )
            )
            _composerDraft.value = ""
            _attachedUris.value = emptyList()

            if (generateImage || prompt.startsWith("/image ", ignoreCase = true)) {
                val imgPrompt = prompt.removePrefix("/image ").trim()
                val placeholderId = UUID.randomUUID().toString()
                chatDao.upsertMessage(
                    ChatMessageEntity(placeholderId, sid, "assistant", "Generating image...", createdAt = System.currentTimeMillis())
                )
                imageClient.generateImage(imgPrompt)
                    .onSuccess { uri ->
                        chatDao.upsertMessage(
                            ChatMessageEntity(placeholderId, sid, "assistant", imgPrompt, generatedImageUri = uri.toString(), createdAt = System.currentTimeMillis())
                        )
                    }
                    .onFailure { err ->
                        chatDao.upsertMessage(
                            ChatMessageEntity(placeholderId, sid, "assistant", err.message ?: "Image generation failed.", createdAt = System.currentTimeMillis())
                        )
                        showToast(err.message ?: "Image generation failed.")
                    }
                return@launch
            }

            val turnId = UUID.randomUUID().toString()
            val assistantId = UUID.randomUUID().toString()
            _activeTurnId.value = turnId
            activeAssistantMsgId = assistantId
            assistantBuffer.clear()
            traceBuffer.clear()

            val sent = bridgeClient.sendChat(turnId, prompt, prefs.value.selectedModelId, prefs.value.effortLevel)
            if (!sent) {
                _activeTurnId.value = null
                activeAssistantMsgId = null
                showToast("Bridge disconnected. Reconnecting...")
                bridgeClient.connect()
            }
        }
    }

    fun stopActiveGeneration() { _activeTurnId.value?.let { bridgeClient.stopChat(it) } }
    fun beginEditUserMessage(message: ChatMessageEntity) { if (message.role == "user") _composerDraft.value = message.content }

    fun saveGeneratedImageToGallery(uriString: String) {
        viewModelScope.launch {
            imageClient.saveToGallery(Uri.parse(uriString))
                .onSuccess { showToast("Saved to Pictures/ChatAven") }
                .onFailure { showToast(it.message ?: "Save failed.") }
        }
    }

    fun renameSession(sessionId: String, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch { chatDao.renameSession(sessionId, newTitle.trim(), System.currentTimeMillis()) }
    }

    fun togglePinSession(session: ChatSessionEntity) {
        viewModelScope.launch { chatDao.setPinned(session.id, !session.isPinned) }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            chatDao.deleteSession(sessionId)
            if (_activeSessionId.value == sessionId) _activeSessionId.value = null
        }
    }

    fun isGitHubConnected(): Boolean = tokenStore.githubToken != null
    fun githubUsername(): String = tokenStore.githubUsername

    fun connectGitHubPat(pat: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            gitHubApi.verifyPatAndFetchUser(pat)
                .onSuccess { login ->
                    mcpDao.setEnabled("builtin_github", true)
                    showToast("Connected GitHub as @$login")
                    refreshGitHubRepos()
                    onDone()
                }
                .onFailure { showToast(it.message ?: "GitHub connection failed.") }
        }
    }

    fun refreshGitHubRepos() {
        if (!isGitHubConnected()) return
        _reposLoading.value = true
        viewModelScope.launch {
            gitHubApi.listRepositories()
                .onSuccess { _repos.value = it }
                .onFailure { showToast(it.message ?: "Failed to load repositories.") }
            _reposLoading.value = false
        }
    }

    fun selectActiveRepo(repo: GitHubRepo) { viewModelScope.launch { prefsRepo.setActiveRepo(repo.fullName) } }

    fun createGitHubRepo(name: String, isPrivate: Boolean, autoInitReadme: Boolean, gitignore: String, license: String, onCreated: (GitHubRepo) -> Unit) {
        viewModelScope.launch {
            gitHubApi.createRepository(name, isPrivate, autoInitReadme, gitignore, license)
                .onSuccess { repo ->
                    prefsRepo.setActiveRepo(repo.fullName)
                    refreshGitHubRepos()
                    showToast("Created ${repo.fullName}")
                    onCreated(repo)
                }
                .onFailure { showToast(it.message ?: "Repository creation failed.") }
        }
    }

    fun triggerBackgroundCloudBuild(repoFullName: String, branch: String) {
        if (!isOnline.value) { showToast("Internet disconnected. Cannot trigger cloud build."); return }
        viewModelScope.launch {
            gitHubApi.triggerAndroidDebugWorkflow(repoFullName, branch)
                .onSuccess { build ->
                    cloudBuildDao.upsertBuild(build)
                    CloudBuildWorker.enqueue(context, build.repoFullName, build.runId)
                    showToast("Background cloud build started (#${build.runId})")
                }
                .onFailure { showToast(it.message ?: "Could not start cloud build.") }
        }
    }

    fun downloadBuildApk(build: CloudBuildEntity) {
        val artifactId = build.artifactId ?: return
        viewModelScope.launch {
            val outZip = File(context.filesDir, "apks/${build.repoFullName.replace("/", "_")}_${build.runId}.zip")
            gitHubApi.downloadArtifactZip(build.repoFullName, artifactId, outZip)
                .onSuccess { file ->
                    cloudBuildDao.upsertBuild(build.copy(downloadedApkPath = file.absolutePath))
                    showToast("Downloaded artifact: ${file.name}")
                }
                .onFailure { showToast(it.message ?: "Download failed.") }
        }
    }

    fun startTerminalSession() { startBridgeService(); bridgeClient.startPty("main") }
    fun sendTerminalInput(data: String) { bridgeClient.sendPtyInput(data, "main") }
    fun toggleMcpServer(id: String, enabled: Boolean) { viewModelScope.launch { mcpDao.setEnabled(id, enabled) } }

    fun addCustomMcpServer(name: String, transport: String, endpoint: String) {
        if (name.isBlank() || endpoint.isBlank()) return
        viewModelScope.launch {
            mcpDao.upsert(McpServerEntity("custom_${UUID.randomUUID()}", name.trim(), transport, endpoint.trim(), true, false))
        }
    }

    fun setPermissionMode(mode: PermissionMode) { viewModelScope.launch { prefsRepo.setPermissionMode(mode) } }
    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { prefsRepo.setThemeMode(mode) } }
    fun saveImageApiKey(key: String) { tokenStore.imageApiKey = key.trim(); showToast("Image API key saved securely.") }
    fun hasImageApiKey(): Boolean = tokenStore.imageApiKey != null
    fun isProotBundled(): Boolean = runtimeManager.isProotBundled()
}
