package com.lgtm.syna.ui.navigation

import android.net.Uri
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lgtm.core.model.PeerId
import com.lgtm.syna.AppContainer
import com.lgtm.syna.ui.screen.chat.ChatScreen
import com.lgtm.syna.ui.screen.home.HomeScreen
import com.lgtm.syna.ui.screen.login.LoginScreen
import com.lgtm.syna.ui.screen.onboarding.OnboardingScreen
import com.lgtm.syna.ui.screen.onboarding.PairDevicesScreen
import com.lgtm.syna.ui.screen.pair.PairScreen
import com.lgtm.syna.ui.screen.peer.PeerDetailsScreen
import com.lgtm.syna.ui.screen.profile.LocalOpenLogin
import com.lgtm.syna.ui.screen.search.SearchScreen
import com.lgtm.syna.ui.screen.settings.PermissionsScreen
import com.lgtm.syna.ui.screen.settings.SettingsScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val ONBOARDING_PAIR = "onboarding-pair"
    const val ONBOARDING_PAIR_ROUTE = "onboarding-pair/{name}"
    const val LOGIN = "login"
    const val HOME = "home"
    const val CHAT = "chat"
    const val PEER = "peer"
    const val PEER_ROUTE = "peer/{peerId}"
    const val PAIR = "pair"
    const val PAIR_ROUTE = "pair?mode={mode}"
    const val SETTINGS = "settings"
    const val PERMISSIONS = "settings/permissions"
    const val SEARCH = "search"
    const val SEARCH_ROUTE = "search?q={q}"
}

@Composable
fun SynaNav(container: AppContainer) {
    val navController = rememberNavController()

    // The display name is session-scoped; rememberSaveable keeps it across process
    // death without adding a field to AppContainer. Profile may edit it.
    var displayName by rememberSaveable { mutableStateOf("") }

    // One-shot cross-screen track request: Chat asks for a peer, Home switches to
    // the Map tab, and MapTab consumes it into its own saveable state.
    var pendingTrack by rememberSaveable { mutableStateOf<String?>(null) }

    // A returning in-process session enters through the local sign-in screen; a fresh
    // install (in-memory fake identity) still starts at Onboarding. remember keeps
    // NavHost's first-composition start destination stable while onboarding creates
    // the key.
    val startDestination = remember {
        if (container.identity.hasIdentity(container.accountId)) Routes.LOGIN else Routes.ONBOARDING
    }
    val openLogin: () -> Unit = remember(navController) {
        { navController.navigate(Routes.LOGIN) { launchSingleTop = true } }
    }

    // Pair's "Enter Mesh" must work with either Onboarding or Login below it.
    fun enterMesh() {
        navController.navigate(Routes.HOME) {
            popUpTo(navController.graph.id) { inclusive = true }
        }
    }

    // Track is local Map state, so return to the single Home instance and hand it
    // the peer instead of stacking a second radar destination.
    fun openTrack(peer: PeerId) {
        pendingTrack = peer.value
        navController.navigate(Routes.HOME) {
            launchSingleTop = true
            popUpTo(Routes.HOME) { inclusive = false }
        }
    }

    CompositionLocalProvider(LocalOpenLogin provides openLogin) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            enterTransition = {
                fadeIn(tween(200)) + slideInHorizontally(tween(200)) { width -> width / 12 }
            },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = {
                fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { width -> width / 12 }
            },
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    container = container,
                    onReturning = {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    },
                    onContinue = { name ->
                        displayName = name
                        navController.navigate("${Routes.ONBOARDING_PAIR}/${Uri.encode(name)}")
                    },
                )
            }
            composable(
                Routes.ONBOARDING_PAIR_ROUTE,
                arguments = listOf(navArgument("name") { type = NavType.StringType }),
            ) { entry ->
                val name = entry.arguments?.getString("name")
                    ?.takeIf { it.isNotBlank() }
                    ?: displayName.ifBlank { "Explorer" }
                PairDevicesScreen(
                    container = container,
                    name = name,
                    onBack = { navController.popBackStack() },
                    onDone = { enterMesh() },
                )
            }
            composable(Routes.LOGIN) {
                LoginScreen(
                    identity = container.identity,
                    accountId = container.accountId,
                    displayName = displayName,
                    onNameChange = { displayName = it },
                    canGoBack = navController.previousBackStackEntry != null,
                    onBack = { navController.popBackStack() },
                    onContinue = {
                        if (navController.previousBackStackEntry != null) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.LOGIN) { inclusive = true }
                            }
                        }
                    },
                    onSignedIn = { name ->
                        displayName = name
                        navController.navigate("${Routes.ONBOARDING_PAIR}/${Uri.encode(name)}")
                    },
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    container = container,
                    displayName = displayName,
                    onNameChange = { displayName = it },
                    onOpenChat = { peer -> navController.navigate("${Routes.CHAT}/${peer.value}") },
                    onOpenPair = { mode ->
                        navController.navigate("${Routes.PAIR}?mode=$mode") { launchSingleTop = true }
                    },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenSearch = { query ->
                        navController.navigate("${Routes.SEARCH}?q=${Uri.encode(query)}") {
                            launchSingleTop = true
                        }
                    },
                    onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                    onCreateIdentity = {
                        navController.navigate(Routes.ONBOARDING) {
                            popUpTo(Routes.HOME) { inclusive = true }
                        }
                    },
                    trackRequest = pendingTrack?.let { PeerId(it) },
                    onTrackRequestConsumed = { pendingTrack = null },
                )
            }
            composable(
                "${Routes.CHAT}/{peerId}",
                arguments = listOf(navArgument("peerId") { type = NavType.StringType }),
            ) { entry ->
                val peer = PeerId(entry.arguments?.getString("peerId") ?: error("missing peerId"))
                ChatScreen(
                    container = container,
                    peer = peer,
                    onBack = { navController.popBackStack() },
                    onTrack = {
                        openTrack(peer)
                    },
                    onOpenPeerDetails = {
                        navController.navigate("${Routes.PEER}/${peer.value}") {
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(
                Routes.PEER_ROUTE,
                arguments = listOf(navArgument("peerId") { type = NavType.StringType }),
            ) { entry ->
                val peer = PeerId(entry.arguments?.getString("peerId") ?: error("missing peerId"))
                PeerDetailsScreen(
                    container = container,
                    peer = peer,
                    onBack = { navController.popBackStack() },
                    onOpenChat = {
                        navController.navigate("${Routes.CHAT}/${peer.value}")
                    },
                    onTrack = { openTrack(peer) },
                )
            }
            composable(
                Routes.PAIR_ROUTE,
                arguments = listOf(
                    navArgument("mode") {
                        type = NavType.StringType
                        defaultValue = "show"
                    },
                ),
            ) { entry ->
                PairScreen(
                    container = container,
                    initialMode = entry.arguments?.getString("mode") ?: "show",
                    displayName = displayName.ifBlank { "Explorer" },
                    onBack = { navController.popBackStack() },
                    onCreateIdentity = {
                        navController.navigate(Routes.ONBOARDING) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    container = container,
                    displayName = displayName.ifBlank { "Your Node" },
                    onBack = { navController.popBackStack() },
                    onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                    onWipeComplete = {
                        // The identity key is gone: clear the in-memory name and return to
                        // a genuinely empty onboarding state rather than a dead Settings page.
                        displayName = ""
                        navController.navigate(Routes.ONBOARDING) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.PERMISSIONS) {
                PermissionsScreen(onBack = { navController.popBackStack() })
            }
            composable(
                Routes.SEARCH_ROUTE,
                arguments = listOf(
                    navArgument("q") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) { entry ->
                SearchScreen(
                    container = container,
                    initialQuery = entry.arguments?.getString("q").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onOpenChat = { peer ->
                        navController.navigate("${Routes.CHAT}/${peer.value}")
                    },
                )
            }
        }
    }
}
