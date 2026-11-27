package com.example.oliver.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.oliver.ui.OliverViewModel
import com.example.oliver.ui.screens.AuthScreen
import com.example.oliver.ui.screens.MemoryPrivacyScreen
import com.example.oliver.ui.screens.PerceptionScreen
import com.example.oliver.ui.screens.SettingsScreen
import com.example.oliver.ui.screens.StudioHomeScreen
import com.example.oliver.ui.theme.OliverTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable

@Serializable
data object StudioRoute

@Serializable
data object PerceptionRoute

@Serializable
data object MemoryPrivacyRoute

@Serializable
data object SettingsRoute

private data class NavDestinationItem(
    val labelRes: Int,
    val icon: ImageVector,
    val route: Any,
    val testTag: String
)

@Composable
fun OliverAppRoot(auth: FirebaseAuth = Firebase.auth) {
    var currentUser by remember(auth) { mutableStateOf(auth.currentUser) }
    var authEpoch by remember(auth) { mutableIntStateOf(0) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val nextUser = firebaseAuth.currentUser
            if (currentUser?.uid != nextUser?.uid) {
                authEpoch++
            }
            currentUser = nextUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser

    if (user == null) {
        OliverTheme(darkTheme = true) {
            AuthScreen(
                onAuthSuccess = {
                    val nextUser = auth.currentUser
                    if (nextUser != null) {
                        if (currentUser?.uid != nextUser.uid) {
                            authEpoch++
                        }
                        currentUser = nextUser
                    }
                }
            )
        }
    } else {
        val sessionKey = "${user.uid}_$authEpoch"
        val sessionStoreOwner = remember(sessionKey) {
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        }
        DisposableEffect(sessionStoreOwner) {
            onDispose { sessionStoreOwner.viewModelStore.clear() }
        }
        key(sessionKey) {
            CompositionLocalProvider(LocalViewModelStoreOwner provides sessionStoreOwner) {
                val viewModel: OliverViewModel = viewModel(
                    key = sessionKey,
                    factory = OliverViewModel.factory(
                        currentUserId = user.uid,
                        displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Friend"
                    )
                )
                val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
                OliverTheme(darkTheme = localPrefs.darkStudioTheme) {
                    AuthenticatedStudioShell(
                        viewModel = viewModel,
                        onSignedOut = {
                            if (currentUser != null) {
                                authEpoch++
                                currentUser = null
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    viewModel: OliverViewModel,
    onSignedOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val items = listOf(
        NavDestinationItem(R.string.nav_studio, Icons.Filled.AutoAwesome, StudioRoute, "nav_studio"),
        NavDestinationItem(R.string.nav_perception, Icons.Filled.Visibility, PerceptionRoute, "nav_perception"),
        NavDestinationItem(R.string.nav_memories, Icons.Filled.Psychology, MemoryPrivacyRoute, "nav_memories"),
        NavDestinationItem(R.string.nav_settings, Icons.Filled.Settings, SettingsRoute, "nav_settings")
    )

    fun navigateTo(route: Any) {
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
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        items.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        items.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = StudioRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<StudioRoute> {
                        StudioHomeScreen(viewModel = viewModel)
                    }
                    composable<PerceptionRoute> {
                        PerceptionScreen(viewModel = viewModel)
                    }
                    composable<MemoryPrivacyRoute> {
                        MemoryPrivacyScreen(viewModel = viewModel)
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            viewModel = viewModel,
                            onSignedOut = onSignedOut
                        )
                    }
                }
            }
        }
    }
}
