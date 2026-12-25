package com.chataven.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.chataven.android.data.local.ChatMessageEntity
import com.chataven.android.data.local.ChatSessionEntity
import com.chataven.android.ui.AuthUiState
import com.chataven.android.ui.ChatAvenViewModel
import com.chataven.android.ui.icons.ChatAvenIcons
import com.chataven.android.ui.icons.ChatAvenRibbonMark
import com.chataven.android.ui.sheets.AttachBottomSheet
import com.chataven.android.ui.sheets.CreateRepoBottomSheet
import com.chataven.android.ui.sheets.DestructiveConfirmDialog
import com.chataven.android.ui.sheets.EffortsBottomSheet
import com.chataven.android.ui.sheets.GitHubProjectsBottomSheet
import com.chataven.android.ui.sheets.ModelPickerBottomSheet
import com.chataven.android.ui.sheets.ProfileUsageBottomSheet
import com.chataven.android.ui.theme.NebulaBackdrop
import com.chataven.android.ui.theme.NebulaColors
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeAndChatScreen(
    viewModel: ChatAvenViewModel,
    onNavigateHistory: () -> Unit,
    onNavigateTerminal: () -> Unit,
    onNavigatePlugins: () -> Unit,
    onNavigatePermissions: () -> Unit,
    onNavigateProjects: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.prefs.collectAsState()
    val auth by viewModel.authState.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val bridgeConnected by viewModel.bridgeConnected.collectAsState()
    val recentSessions by viewModel.recentSessions.collectAsState()
    val activeMessages by viewModel.activeMessages.collectAsState()
    val models by viewModel.models.collectAsState()
    val usage by viewModel.usage.collectAsState()
    val repos by viewModel.repos.collectAsState()
    val reposLoading by viewModel.reposLoading.collectAsState()
    val activeTurnId by viewModel.activeTurnId.collectAsState()
    val composerDraft by viewModel.composerDraft.collectAsState()
    val attachedUris by viewModel.attachedUris.collectAsState()

    // Pre-auth gate: ONLY centered glass card; header & chrome appear strictly after auth
    if (!auth.isAuthenticated) {
        PreAuthScreen(
            themeMode = prefs.themeMode,
            auth = auth,
            isOnline = isOnline,
            onRequestSignIn = { viewModel.requestGoogleSignInPopup() },
            onDismissConfirm = { viewModel.dismissGoogleSignInPopup() },
            onConfirmLaunchBrowser = {
                viewModel.launchGoogleBrowserAuth { url ->
                    runCatching {
                        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
                    }
                }
            },
            onVerifyCode = { code -> viewModel.verifyAuthorizeCode(code) }
        )
        return
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var showAttachSheet by remember { mutableStateOf(false) }
    var showModelSheet by remember { mutableStateOf(false) }
    var showEffortsSheet by remember { mutableStateOf(false) }
    var showProjectsSheet by remember { mutableStateOf(false) }
    var showCreateRepoSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var fullscreenImageUri by remember { mutableStateOf<String?>(null) }
    var renamingSession by remember { mutableStateOf<ChatSessionEntity?>(null) }
    var deletingSession by remember { mutableStateOf<ChatSessionEntity?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.addAttachment(uri)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.addAttachment(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) pendingCameraUri?.let { viewModel.addAttachment(it) }
    }

    LaunchedEffect(activeMessages.size) {
        if (activeMessages.isNotEmpty()) {
            listState.animateScrollToItem(activeMessages.lastIndex)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(304.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ChatAvenRibbonMark(width = 30.dp, height = 19.dp, strokeWidthDp = 3.dp)
                            Text("ChatAven", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { scope.launch { drawerState.close() } }) {
                            Icon(ChatAvenIcons.Close, contentDescription = "Close drawer")
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    DrawerNavItem("Plugins", ChatAvenIcons.Plug) {
                        scope.launch { drawerState.close() }
                        onNavigatePlugins()
                    }
                    DrawerNavItem("Permissions", ChatAvenIcons.Shield) {
                        scope.launch { drawerState.close() }
                        onNavigatePermissions()
                    }
                    DrawerNavItem("My Projects", ChatAvenIcons.Folder) {
                        scope.launch { drawerState.close() }
                        onNavigateProjects()
                    }
                    DrawerNavItem("Linux Terminal", ChatAvenIcons.Terminal) {
                        scope.launch { drawerState.close() }
                        onNavigateTerminal()
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Recent History",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = {
                            scope.launch { drawerState.close() }
                            onNavigateHistory()
                        }) {
                            Text("View all")
                        }
                    }

                    if (recentSessions.isEmpty()) {
                        Text(
                            "No recent chats yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(recentSessions, key = { it.id }) { session ->
                                var menuOpen by remember { mutableStateOf(false) }
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .combinedClickable(
                                                onClick = {
                                                    viewModel.openSession(session.id)
                                                    scope.launch { drawerState.close() }
                                                },
                                                onLongClick = { menuOpen = true }
                                            )
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = session.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (session.isPinned) {
                                            Text(
                                                "Pinned",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        DropdownMenuItem(text = { Text("Open") }, onClick = {
                                            menuOpen = false
                                            viewModel.openSession(session.id)
                                            scope.launch { drawerState.close() }
                                        })
                                        DropdownMenuItem(text = { Text("Rename") }, onClick = {
                                            menuOpen = false
                                            renamingSession = session
                                        })
                                        DropdownMenuItem(text = { Text(if (session.isPinned) "Unpin" else "Pin") }, onClick = {
                                            menuOpen = false
                                            viewModel.togglePinSession(session)
                                        })
                                        DropdownMenuItem(text = { Text("Delete", color = NebulaColors.Danger) }, onClick = {
                                            menuOpen = false
                                            deletingSession = session
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        NebulaBackdrop(themeMode = prefs.themeMode) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Post-auth Top Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left square-card Menu button
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(13.dp))
                            .clickable { scope.launch { drawerState.open() } },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(ChatAvenIcons.Menu, contentDescription = "Open menu", modifier = Modifier.size(20.dp))
                    }

                    // Active Repository Selector Pill
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(horizontal = 10.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(13.dp))
                            .clickable {
                                viewModel.refreshGitHubRepos()
                                showProjectsSheet = true
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(ChatAvenIcons.Folder, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = prefs.activeRepoFullName.orEmpty().ifBlank { "Select Repo" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Icon(ChatAvenIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(14.dp))
                    }

                    // Right: conditional Pencil (ONLY when active chat has 1+ messages) + Profile avatar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (activeMessages.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(13.dp))
                                    .clickable { viewModel.startNewChat() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(ChatAvenIcons.Pencil, contentDescription = "New chat", modifier = Modifier.size(19.dp))
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(NebulaColors.VioletCore, NebulaColors.NovaRose))
                                )
                                .clickable {
                                    viewModel.refreshUsage()
                                    showProfileSheet = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val initial = auth.accountName.firstOrNull()?.uppercaseChar()?.toString() ?: "C"
                            Text(initial, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Offline / Disconnected status bar
                if (!isOnline || !bridgeConnected) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(NebulaColors.Danger.copy(alpha = 0.16f))
                            .border(1.dp, NebulaColors.Danger.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (!isOnline) "Internet disconnected. Cloud builds and chat paused."
                            else "Local agy bridge disconnected.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (isOnline && !bridgeConnected) {
                            TextButton(onClick = { viewModel.startBridgeService() }) {
                                Text("Reconnect")
                            }
                        }
                    }
                }

                // Main Chat Area or Empty State
                if (activeMessages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        ChatAvenRibbonMark(width = 72.dp, height = 45.dp, strokeWidthDp = 6.dp)
                        Spacer(Modifier.height(16.dp))
                        Text("What are we building?", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Connected to local agy CLI and GitHub Actions Cloud Builder.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(22.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickActionChip("Cloud APK Build", ChatAvenIcons.Cloud, onNavigateProjects)
                            QuickActionChip("Pick Repository", ChatAvenIcons.Folder) {
                                viewModel.refreshGitHubRepos()
                                showProjectsSheet = true
                            }
                            QuickActionChip("Generate Image", ChatAvenIcons.Photo) {
                                viewModel.updateComposerDraft("/image ")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(activeMessages, key = { it.id }) { msg ->
                            if (msg.role == "user") {
                                UserMessageBubble(
                                    message = msg,
                                    onEdit = { viewModel.beginEditUserMessage(msg) },
                                    onCopy = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Message", msg.content))
                                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            } else {
                                AssistantMessageCard(
                                    message = msg,
                                    onOpenImage = { uri -> fullscreenImageUri = uri }
                                )
                            }
                        }
                    }
                }

                // 2-Row Nebula Glass Composer (28dp radius)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(28.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (attachedUris.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            attachedUris.forEach { uri ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        uri.lastPathSegment?.takeLast(18) ?: "attachment",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Icon(
                                        ChatAvenIcons.Close,
                                        contentDescription = "Remove attachment",
                                        modifier = Modifier.size(14.dp).clickable { viewModel.removeAttachment(uri) }
                                    )
                                }
                            }
                        }
                    }

                    // Row 1: Prompt input
                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
                        if (composerDraft.isEmpty()) {
                            Text(
                                "Ask ChatAven to code, build, or /image ...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = composerDraft,
                            onValueChange = { viewModel.updateComposerDraft(it) },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Row 2: Frameless + | Ribbon Model + Effort Pill | Send / Stop
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { showAttachSheet = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(ChatAvenIcons.Plus, contentDescription = "Attach", modifier = Modifier.size(20.dp))
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.refreshAccountModels()
                                        showModelSheet = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ChatAvenRibbonMark(width = 18.dp, height = 11.dp, strokeWidthDp = 2.dp)
                                Text(
                                    text = "${prefs.selectedModelLabel} · ${prefs.effortLevel.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 170.dp)
                                )
                                Icon(ChatAvenIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        }

                        val isStreaming = activeTurnId != null
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isStreaming) NebulaColors.Danger
                                    else MaterialTheme.colorScheme.primary
                                )
                                .clickable {
                                    if (isStreaming) viewModel.stopActiveGeneration()
                                    else viewModel.sendPrompt(composerDraft)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isStreaming) ChatAvenIcons.StopSquare else ChatAvenIcons.SendArrow,
                                contentDescription = if (isStreaming) "Stop generation" else "Send prompt",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheets & Dialogs
    if (showAttachSheet) {
        AttachBottomSheet(
            onDismiss = { showAttachSheet = false },
            onPickPhotos = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onOpenCamera = {
                val photoFile = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            },
            onPickFiles = { filePicker.launch(arrayOf("*/*")) }
        )
    }

    if (showModelSheet) {
        ModelPickerBottomSheet(
            models = models,
            selectedModelId = prefs.selectedModelId,
            currentEffort = prefs.effortLevel,
            onSelectModel = { viewModel.selectModel(it) },
            onOpenEfforts = {
                showModelSheet = false
                showEffortsSheet = true
            },
            onRefreshModels = { viewModel.refreshAccountModels() },
            onDismiss = { showModelSheet = false }
        )
    }

    if (showEffortsSheet) {
        EffortsBottomSheet(
            selected = prefs.effortLevel,
            onSelect = { viewModel.selectEffort(it) },
            onDismiss = { showEffortsSheet = false }
        )
    }

    if (showProjectsSheet) {
        GitHubProjectsBottomSheet(
            isGitHubConnected = viewModel.isGitHubConnected(),
            repos = repos,
            isLoading = reposLoading,
            onConnectGitHub = onNavigatePlugins,
            onRefresh = { viewModel.refreshGitHubRepos() },
            onSelectRepo = { viewModel.selectActiveRepo(it) },
            onOpenCreateRepo = {
                showProjectsSheet = false
                showCreateRepoSheet = true
            },
            onDismiss = { showProjectsSheet = false }
        )
    }

    if (showCreateRepoSheet) {
        CreateRepoBottomSheet(
            onCreate = { name, isPrivate, readme, gitignore, license ->
                viewModel.createGitHubRepo(name, isPrivate, readme, gitignore, license) {}
            },
            onDismiss = { showCreateRepoSheet = false }
        )
    }

    if (showProfileSheet) {
        ProfileUsageBottomSheet(
            accountName = auth.accountName,
            accountEmail = auth.accountEmail,
            usage = usage,
            onSwitchAccount = { viewModel.signOutGoogle() },
            onSignOut = { viewModel.signOutGoogle() },
            onOpenSettings = onNavigateSettings,
            onDismiss = { showProfileSheet = false }
        )
    }

    renamingSession?.let { session ->
        var titleDraft by remember(session.id) { mutableStateOf(session.title) }
        AlertDialog(
            onDismissRequest = { renamingSession = null },
            title = { Text("Rename Chat") },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp)
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameSession(session.id, titleDraft)
                    renamingSession = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingSession = null }) { Text("Cancel") }
            }
        )
    }

    deletingSession?.let { session ->
        DestructiveConfirmDialog(
            title = "Delete Chat",
            body = "Delete \"${session.title}\" permanently from local history?",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteSession(session.id) },
            onDismiss = { deletingSession = null }
        )
    }

    fullscreenImageUri?.let { uri ->
        Dialog(
            onDismissRequest = { fullscreenImageUri = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = NebulaColors.VelvetVoid) {
                Column(
                    modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        IconButton(onClick = { fullscreenImageUri = null }) {
                            Icon(ChatAvenIcons.Close, contentDescription = "Close", tint = Color.White)
                        }
                        Button(
                            onClick = { viewModel.saveGeneratedImageToGallery(uri) },
                            shape = RoundedCornerShape(13.dp)
                        ) {
                            Icon(ChatAvenIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save")
                        }
                    }
                    AsyncImage(
                        model = Uri.parse(uri),
                        contentDescription = "Generated image",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun PreAuthScreen(
    themeMode: com.chataven.android.domain.AppThemeMode,
    auth: AuthUiState,
    isOnline: Boolean,
    onRequestSignIn: () -> Unit,
    onDismissConfirm: () -> Unit,
    onConfirmLaunchBrowser: () -> Unit,
    onVerifyCode: (String) -> Unit
) {
    var codeInput by remember { mutableStateOf("") }

    NebulaBackdrop(themeMode = themeMode) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ChatAvenRibbonMark(width = 74.dp, height = 46.dp, strokeWidthDp = 6.dp)
                Text("Sign in to ChatAven", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Authenticate with Google via your local agy CLI to unlock your live account models, workspace, and cloud builds.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isOnline) {
                    Text(
                        "Internet connection required for Google Sign-In.",
                        style = MaterialTheme.typography.labelMedium,
                        color = NebulaColors.Danger
                    )
                }

                Button(
                    onClick = onRequestSignIn,
                    enabled = isOnline && !auth.isVerifying,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text("Continue with Google")
                }

                if (auth.awaitingCode) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        label = { Text("Paste Authorize code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp)
                    )
                    Button(
                        onClick = { onVerifyCode(codeInput) },
                        enabled = codeInput.isNotBlank() && !auth.isVerifying,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        if (auth.isVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Verifying...")
                        } else {
                            Text("Verify")
                        }
                    }
                }
            }
        }
    }

    if (auth.showConfirmDialog) {
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            title = { Text("Continue with Google") },
            text = {
                Text("ChatAven will open Google Sign-In in Chrome Custom Tabs. Copy the Authorize code shown after sign-in, return here, and paste it to verify with your local agy CLI.")
            },
            confirmButton = {
                Button(onClick = onConfirmLaunchBrowser) { Text("Open Browser") }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirm) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DrawerNavItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun QuickActionChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UserMessageBubble(
    message: ChatMessageEntity,
    onEdit: () -> Unit,
    onCopy: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Box {
            Column(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { menuOpen = true }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(message.content, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
            // Locked Q25 rule: Sent user message press-and-hold popup has Edit & Copy ONLY
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Edit") }, onClick = { menuOpen = false; onEdit() })
                DropdownMenuItem(text = { Text("Copy") }, onClick = { menuOpen = false; onCopy() })
            }
        }
    }
}

@Composable
private fun AssistantMessageCard(
    message: ChatMessageEntity,
    onOpenImage: (String) -> Unit
) {
    var showTrace by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!message.toolTrace.isNullOrBlank()) {
            Text(
                text = if (showTrace) "Hide tool trace" else "Show tool trace",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.clickable { showTrace = !showTrace }
            )
            if (showTrace) {
                Text(
                    text = message.toolTrace,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (message.content.isNotBlank()) {
            Text(message.content, style = MaterialTheme.typography.bodyMedium)
        }

        if (!message.generatedImageUri.isNullOrBlank()) {
            AsyncImage(
                model = Uri.parse(message.generatedImageUri),
                contentDescription = "Generated image",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenImage(message.generatedImageUri) }
            )
        }

        if (message.isStopped) {
            Text(
                "Generation stopped",
                style = MaterialTheme.typography.labelMedium,
                color = NebulaColors.Danger
            )
        }
    }
}
