package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.data.repository.AiDirectorRepository
import com.example.data.repository.StudioRepository
import com.example.data.repository.authStateFlow
import com.example.media.VoicePreviewManager
import com.example.ui.screens.AccountAdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CharacterStudioScreen
import com.example.ui.screens.LibraryCommunityScreen
import com.example.ui.screens.StudioHomeScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.ZepiFilmTheme
import com.example.ui.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

sealed class StudioRoute(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
) {
    data object Studio : StudioRoute("studio", "Studio", Icons.Filled.AutoAwesome, "nav_studio")
    data object Characters : StudioRoute("characters", "Cast", Icons.Filled.People, "nav_characters")
    data object Editor : StudioRoute("editor", "Editor", Icons.Filled.MovieCreation, "nav_editor")
    data object Explore : StudioRoute("explore", "Library", Icons.Filled.Explore, "nav_explore")
    data object Account : StudioRoute("account", "Account", Icons.Filled.AccountCircle, "nav_account")

    companion object {
        val all = listOf(Studio, Characters, Editor, Explore, Account)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory: configure App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            ZepiFilmTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            ZepiFilmMainShell(currentUser = user)
        }
    }
}

@Composable
private fun ZepiFilmMainShell(currentUser: FirebaseUser) {
    val uid = currentUser.uid
    val studioViewModel: StudioViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StudioViewModel(
                    appContext = app,
                    studioRepo = StudioRepository(db),
                    aiRepo = AiDirectorRepository(app),
                    voiceManager = VoicePreviewManager(app),
                    currentUserId = uid,
                    firebaseUser = currentUser,
                )
            }
        }
    )

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val statusBanner by studioViewModel.statusBanner.collectAsStateWithLifecycle()

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            studioViewModel.clearStatusBanner()
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        StudioRoute.all.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        StudioRoute.all.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = StudioRoute.Studio.route,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(StudioRoute.Studio.route) {
                        StudioHomeScreen(
                            viewModel = studioViewModel,
                            onOpenEditor = { project ->
                                studioViewModel.selectProject(project.id)
                                navigateToTab(StudioRoute.Editor.route)
                            },
                        )
                    }
                    composable(StudioRoute.Characters.route) {
                        CharacterStudioScreen(viewModel = studioViewModel)
                    }
                    composable(StudioRoute.Editor.route) {
                        VideoEditorScreen(
                            viewModel = studioViewModel,
                            onBackToStudio = { navigateToTab(StudioRoute.Studio.route) },
                        )
                    }
                    composable(StudioRoute.Explore.route) {
                        LibraryCommunityScreen(
                            viewModel = studioViewModel,
                            onUseTemplateInStudio = { snippet, format ->
                                studioViewModel.applyStudioTemplate(snippet, format)
                                navigateToTab(StudioRoute.Studio.route)
                            },
                        )
                    }
                    composable(StudioRoute.Account.route) {
                        AccountAdminScreen(
                            viewModel = studioViewModel,
                            onSignedOut = {},
                        )
                    }
                }
            }
        }
    }
}
