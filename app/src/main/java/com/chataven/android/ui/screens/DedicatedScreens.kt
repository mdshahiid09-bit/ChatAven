package com.chataven.android.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.chataven.android.BuildConfig
import com.chataven.android.data.local.ChatSessionEntity
import com.chataven.android.domain.AppThemeMode
import com.chataven.android.domain.DiffFileChange
import com.chataven.android.domain.PermissionMode
import com.chataven.android.ui.ChatAvenViewModel
import com.chataven.android.ui.icons.ChatAvenIcons
import com.chataven.android.ui.sheets.CreateRepoBottomSheet
import com.chataven.android.ui.sheets.DestructiveConfirmDialog
import com.chataven.android.ui.theme.NebulaBackdrop
import com.chataven.android.ui.theme.NebulaColors

@Composable
private fun ScreenTopBar(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(ChatAvenIcons.ArrowLeft, contentDescription = "Back")
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        trailing()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
    viewModel: ChatAvenViewModel,
    onOpenSession: (String) -> Unit,
    onBack: () -> Unit
) {
    val prefs by viewModel.prefs.collectAsState()
    val sessions by viewModel.allSessions.collectAsState()
    var search by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<ChatSessionEntity?>(null) }
    var deleting by remember { mutableStateOf<ChatSessionEntity?>(null) }

    val filtered = remember(sessions, search) {
        if (search.isBlank()) sessions else sessions.filter { it.title.contains(search, ignoreCase = true) }
    }

    NebulaBackdrop(themeMode = prefs.themeMode) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenTopBar("Chat History", onBack)
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search chats") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(10.dp))
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No saved conversations.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { session ->
                        var menuOpen by remember { mutableStateOf(false) }
                        Box {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                    .combinedClickable(
                                        onClick = { onOpenSession(session.id) },
                                        onLongClick = { menuOpen = true }
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(session.title, fontWeight = FontWeight.SemiBold)
                                    if (session.isPinned) {
                                        Text("Pinned", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                if (!session.repoFullName.isNullOrBlank()) {
                                    Text(session.repoFullName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(text = { Text("Open") }, onClick = { menuOpen = false; onOpenSession(session.id) })
                                DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; renaming = session })
                                DropdownMenuItem(text = { Text(if (session.isPinned) "Unpin" else "Pin") }, onClick = { menuOpen = false; viewModel.togglePinSession(session) })
                                DropdownMenuItem(text = { Text("Delete", color = NebulaColors.Danger) }, onClick = { menuOpen = false; deleting = session })
                            }
                        }
                    }
                }
            }
        }
    }

    renaming?.let { s ->
        var draft by remember(s.id) { mutableStateOf(s.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename Chat") },
            text = { OutlinedTextField(value = draft, onValueChange = { draft = it }, singleLine = true) },
            confirmButton = { Button(onClick = { viewModel.renameSession(s.id, draft); renaming = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } }
        )
    }

    deleting?.let { s ->
        DestructiveConfirmDialog(
            title = "Delete Chat",
            body = "Delete \"${s.title}\" permanently?",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteSession(s.id) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
fun TerminalScreen(viewModel: ChatAvenViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs by viewModel.prefs.collectAsState()
    val output by viewModel.terminalOutput.collectAsState()
    var cmdInput by remember { mutableStateOf("") }
    var ctrlArmed by remember { mutableStateOf(false) }
    var altArmed by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()

    LaunchedEffect(Unit) { viewModel.startTerminalSession() }
    LaunchedEffect(output.length) { scroll.animateScrollTo(scroll.maxValue) }

    NebulaBackdrop(themeMode = prefs.themeMode) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            ScreenTopBar("Linux Terminal", onBack) {
                TextButton(onClick = { viewModel.startTerminalSession() }) { Text("Restart PTY") }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0A0714))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                    .verticalScroll(scroll)
                    .padding(12.dp)
            ) {
                Text(
                    text = output.ifBlank { "Starting local Linux PTY session..." },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    color = Color(0xFFE9E4FF)
                )
            }

            Spacer(Modifier.height(8.dp))

            // Termux-style Extra Keys Bar
            val extraKeys = listOf("ESC", "CTRL", "ALT", "TAB", "/", "-", "UP", "DOWN", "LEFT", "RIGHT", "PASTE")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                extraKeys.forEach { key ->
                    val highlighted = (key == "CTRL" && ctrlArmed) || (key == "ALT" && altArmed)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                            .clickable {
                                when (key) {
                                    "ESC" -> viewModel.sendTerminalInput("\u001B")
                                    "CTRL" -> ctrlArmed = !ctrlArmed
                                    "ALT" -> altArmed = !altArmed
                                    "TAB" -> viewModel.sendTerminalInput("\t")
                                    "/" -> viewModel.sendTerminalInput("/")
                                    "-" -> viewModel.sendTerminalInput("-")
                                    "UP" -> viewModel.sendTerminalInput("\u001B[A")
                                    "DOWN" -> viewModel.sendTerminalInput("\u001B[B")
                                    "RIGHT" -> viewModel.sendTerminalInput("\u001B[C")
                                    "LEFT" -> viewModel.sendTerminalInput("\u001B[D")
                                    "PASTE" -> {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val txt = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                        if (txt.isNotEmpty()) viewModel.sendTerminalInput(txt)
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            key,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            color = if (highlighted) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = cmdInput,
                    onValueChange = { cmdInput = it },
                    placeholder = { Text("Command...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                )
                Button(
                    onClick = {
                        val payload = if (ctrlArmed && cmdInput.length == 1) {
                            ctrlArmed = false
                            ((cmdInput[0].uppercaseChar().code) and 0x1F).toChar().toString()
                        } else if (altArmed && cmdInput.isNotEmpty()) {
                            altArmed = false
                            "\u001B$cmdInput"
                        } else {
                            "$cmdInput\n"
                        }
                        viewModel.sendTerminalInput(payload)
                        cmdInput = ""
                    },
                    shape = RoundedCornerShape(13.dp)
                ) { Text("Run") }
            }
        }
    }
}

@Composable
fun PluginsScreen(viewModel: ChatAvenViewModel, onBack: () -> Unit) {
    val prefs by viewModel.prefs.collectAsState()
    val servers by viewModel.mcpServers.collectAsState()
    var showGitHubDialog by remember { mutableStateOf(false) }
    var showAddMcpDialog by remember { mutableStateOf(false) }

    NebulaBackdrop(themeMode = prefs.themeMode) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenTopBar("Plugins & MCP", onBack) {
                TextButton(onClick = { showAddMcpDialog = true }) { Text("Add MCP") }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("GitHub Connection", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (viewModel.isGitHubConnected()) "Connected as @${viewModel.githubUsername()}"
                            else "Connect GitHub to manage repositories and run background Cloud APK builds.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showGitHubDialog = true },
                            shape = RoundedCornerShape(13.dp)
                        ) {
                            Text(if (viewModel.isGitHubConnected()) "Update GitHub Token" else "Connect GitHub")
                        }
                    }
                }

                items(servers, key = { it.id }) { server ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(server.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${server.transport.uppercase()} · ${server.endpointOrCommand}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = server.enabled,
                            onCheckedChange = { viewModel.toggleMcpServer(server.id, it) }
                        )
                    }
                }
            }
        }
    }

    if (showGitHubDialog) {
        var pat by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGitHubDialog = false },
            title = { Text("Connect GitHub (Encrypted PAT)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Token is stored exclusively in Android Keystore EncryptedSharedPreferences and auto-masked in all logs.")
                    OutlinedTextField(
                        value = pat,
                        onValueChange = { pat = it },
                        label = { Text("Personal Access Token (repo, workflow)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.connectGitHubPat(pat) { showGitHubDialog = false }
                }, enabled = pat.isNotBlank()) { Text("Connect") }
            },
            dismissButton = { TextButton(onClick = { showGitHubDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddMcpDialog) {
        var name by remember { mutableStateOf("") }
        var transport by remember { mutableStateOf("stdio") }
        var endpoint by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMcpDialog = false },
            title = { Text("Add Custom MCP Server") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = transport, onValueChange = { transport = it }, label = { Text("Transport (stdio / sse / http)") }, singleLine = true)
                    OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Command or URL") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addCustomMcpServer(name, transport, endpoint)
                    showAddMcpDialog = false
                }, enabled = name.isNotBlank() && endpoint.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddMcpDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun PermissionsScreen(viewModel: ChatAvenViewModel, onBack: () -> Unit) {
    val prefs by viewModel.prefs.collectAsState()
    NebulaBackdrop(themeMode = prefs.themeMode) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenTopBar("Permissions & Safety", onBack)
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PermissionMode.entries.forEach { mode ->
                    val selected = prefs.permissionMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                            .clickable { viewModel.setPermissionMode(mode) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(selected = selected, onClick = { viewModel.setPermissionMode(mode) })
                        Column {
                            Text(mode.label, fontWeight = FontWeight.SemiBold)
                            Text(mode.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text(
                    "Destructive actions (deleting repositories, force-pushing, or wiping files) always require explicit confirmation regardless of permission mode.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MyProjectsScreen(
    viewModel: ChatAvenViewModel,
    onConnectGitHub: () -> Unit,
    onBack: () -> Unit
) {
    val prefs by viewModel.prefs.collectAsState()
    val repos by viewModel.repos.collectAsState()
    val reposLoading by viewModel.reposLoading.collectAsState()
    val builds by viewModel.cloudBuilds.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    var showCreate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refreshGitHubRepos() }

    NebulaBackdrop(themeMode = prefs.themeMode) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenTopBar("My Projects & Cloud Builds", onBack) {
                if (viewModel.isGitHubConnected()) {
                    TextButton(onClick = { showCreate = true }) { Text("New Repo") }
                }
            }

            if (!isOnline) {
                Text(
                    "Internet disconnected. Reconnect to refresh repositories or trigger cloud APK builds.",
                    color = NebulaColors.Danger,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!viewModel.isGitHubConnected()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("GitHub Not Connected", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Connect your GitHub account to list repositories and run persistent background Android APK builds on GitHub Actions servers.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onConnectGitHub, shape = RoundedCornerShape(13.dp)) {
                                Text("Connect GitHub Plugin")
                            }
                        }
                    }
                } else {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("GitHub Repositories", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { viewModel.refreshGitHubRepos() }) {
                                Text(if (reposLoading) "Loading..." else "Refresh")
                            }
                        }
                    }

                    if (repos.isEmpty() && !reposLoading) {
                        item {
                            Text("No repositories found on your GitHub account.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(repos, key = { it.id }) { repo ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(repo.fullName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${repo.defaultBranch} · ${if (repo.isPrivate) "Private" else "Public"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { viewModel.selectActiveRepo(repo); onBack() },
                                        shape = RoundedCornerShape(13.dp)
                                    ) { Text("Set Active") }
                                    Button(
                                        onClick = { viewModel.triggerBackgroundCloudBuild(repo.fullName, repo.defaultBranch) },
                                        enabled = isOnline,
                                        shape = RoundedCornerShape(13.dp)
                                    ) {
                                        Icon(ChatAvenIcons.Cloud, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Build APK")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Background Cloud Builds", style = MaterialTheme.typography.titleMedium)
                }

                if (builds.isEmpty()) {
                    item {
                        Text(
                            "No cloud builds yet. Builds continue on GitHub servers even when ChatAven is closed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(builds, key = { it.runId }) { build ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("${build.repoFullName} · #${build.runId}", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Status: ${build.status}${build.conclusion?.let { " ($it)" } ?: ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (build.conclusion == "success") NebulaColors.Success else MaterialTheme.colorScheme.primary
                            )
                            Text(build.currentStep, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!build.errorLogExcerpt.isNullOrBlank()) {
                                Text(build.errorLogExcerpt, style = MaterialTheme.typography.labelMedium, color = NebulaColors.Danger)
                            }
                            if (build.artifactId != null) {
                                Button(
                                    onClick = { viewModel.downloadBuildApk(build) },
                                    shape = RoundedCornerShape(13.dp)
                                ) {
                                    Icon(ChatAvenIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (build.downloadedApkPath != null) "Re-download APK" else "Download APK")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateRepoBottomSheet(
            onCreate = { name, isPrivate, readme, gitignore, license ->
                viewModel.createGitHubRepo(name, isPrivate, readme, gitignore, license) {}
            },
            onDismiss = { showCreate = false }
        )
    }
}

@Composable
fun DiffReviewScreen(
    themeMode: AppThemeMode,
    changes: List<DiffFileChange>,
    onBack: () -> Unit
) {
    NebulaBackdrop(themeMode = themeMode) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenTopBar("Diff Review", onBack)
            if (changes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No uncommitted diff changes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(changes, key = { it.filePath }) { file ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("${file.filePath} (+${file.additions} / -${file.deletions})", fontWeight = FontWeight.SemiBold)
                            file.lines.forEach { line ->
                                val color = when (line.prefix) {
                                    '+' -> NebulaColors.Success
                                    '-' -> NebulaColors.Danger
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Text(
                                    "${line.lineNumber} ${line.prefix} ${line.text}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                    color = color
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(viewModel: ChatAvenViewModel, onBack: () -> Unit) {
    val prefs by viewModel.prefs.collectAsState()
    var apiKeyInput by remember { mutableStateOf("") }

    NebulaBackdrop(themeMode = prefs.themeMode) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenTopBar("Settings", onBack)
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Nebula Synth Dark Mode", fontWeight = FontWeight.SemiBold)
                        Text("Switch between Dark and matched Light theme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = prefs.themeMode == AppThemeMode.DARK,
                        onCheckedChange = { dark ->
                            viewModel.setThemeMode(if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT)
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Image Generation API Key", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (viewModel.hasImageApiKey()) "Key stored in Android Keystore."
                        else "Required for real /image generation (saved to Pictures/ChatAven).",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        placeholder = { Text("Paste Gemini API key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp)
                    )
                    Button(
                        onClick = { viewModel.saveImageApiKey(apiKeyInput); apiKeyInput = "" },
                        enabled = apiKeyInput.isNotBlank(),
                        shape = RoundedCornerShape(13.dp)
                    ) { Text("Save Key") }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Built-In Linux Runtime", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (viewModel.isProotBundled()) "ARM64 libproot.so bundled and ready."
                        else "ARM64 libproot.so will be bundled by GitHub Actions CI.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { viewModel.startEnvironmentBootstrap() },
                        shape = RoundedCornerShape(13.dp)
                    ) { Text("Re-run Environment Bootstrap") }
                }

                Text(
                    "ChatAven v${BuildConfig.VERSION_NAME} · MIT License · 10 Nebula Synth",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
