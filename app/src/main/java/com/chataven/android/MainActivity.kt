package com.chataven.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.chataven.android.ui.ChatAvenViewModel
import com.chataven.android.ui.screens.DiffReviewScreen
import com.chataven.android.ui.screens.HistoryScreen
import com.chataven.android.ui.screens.HomeAndChatScreen
import com.chataven.android.ui.screens.MyProjectsScreen
import com.chataven.android.ui.screens.OnboardingScreen
import com.chataven.android.ui.screens.PermissionsScreen
import com.chataven.android.ui.screens.PluginsScreen
import com.chataven.android.ui.screens.SettingsScreen
import com.chataven.android.ui.screens.TerminalScreen
import com.chataven.android.ui.theme.ChatAvenTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChatAvenRoot()
        }
    }
}

@Composable
private fun ChatAvenRoot(viewModel: ChatAvenViewModel = hiltViewModel()) {
    val prefs by viewModel.prefs.collectAsState()
    val bootstrap by viewModel.bootstrapProgress.collectAsState()
    val navController = rememberNavController()

    ChatAvenTheme(themeMode = prefs.themeMode) {
        if (!prefs.onboardingCompleted) {
            OnboardingScreen(
                themeMode = prefs.themeMode,
                bootstrap = bootstrap,
                onStartBootstrap = { viewModel.startEnvironmentBootstrap() },
                onComplete = { viewModel.completeOnboarding() }
            )
        } else {
            NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                    HomeAndChatScreen(
                        viewModel = viewModel,
                        onNavigateHistory = { navController.navigate("history") },
                        onNavigateTerminal = { navController.navigate("terminal") },
                        onNavigatePlugins = { navController.navigate("plugins") },
                        onNavigatePermissions = { navController.navigate("permissions") },
                        onNavigateProjects = { navController.navigate("projects") },
                        onNavigateSettings = { navController.navigate("settings") }
                    )
                }
                composable("history") {
                    HistoryScreen(
                        viewModel = viewModel,
                        onOpenSession = { id ->
                            viewModel.openSession(id)
                            navController.popBackStack()
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("terminal") {
                    TerminalScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("plugins") {
                    PluginsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("permissions") {
                    PermissionsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("projects") {
                    MyProjectsScreen(
                        viewModel = viewModel,
                        onConnectGitHub = { navController.navigate("plugins") },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("diff") {
                    DiffReviewScreen(
                        themeMode = prefs.themeMode,
                        changes = emptyList(),
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
