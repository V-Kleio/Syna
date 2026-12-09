package com.lgtm.syna.ui.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lgtm.core.data.repository.AccountSession
import com.lgtm.core.model.PeerId
import com.lgtm.syna.AppContainer
import com.lgtm.syna.pairing.PairingUiState
import com.lgtm.syna.radio.RadioState
import com.lgtm.syna.ui.components.SynaBeaconMark
import com.lgtm.syna.ui.pairing.PairingOverlay
import com.lgtm.syna.ui.pairing.PairingWaitingChip
import com.lgtm.syna.ui.debug.DebugGalleryScreen
import com.lgtm.syna.ui.debug.MockChatScreen
import com.lgtm.syna.ui.theme.SynaBg
import com.lgtm.syna.ui.theme.SynaTextHi
import com.lgtm.syna.ui.theme.SynaType
import com.lgtm.syna.ui.screen.chat.ChatScreen
import com.lgtm.syna.ui.screen.home.HomeScreen
import com.lgtm.syna.ui.screen.login.LoginScreen
import com.lgtm.syna.ui.screen.onboarding.OnboardingScreen
import com.lgtm.syna.ui.screen.onboarding.PairDevicesScreen
import com.lgtm.syna.ui.screen.pair.PairScreen
import com.lgtm.syna.ui.screen.peer.PeerDetailsScreen
import com.lgtm.syna.ui.screen.search.SearchScreen
import com.lgtm.syna.ui.screen.settings.PermissionsScreen
import com.lgtm.syna.ui.screen.settings.SettingsScreen
import com.lgtm.syna.ui.util.isDebuggable
import java.util.UUID
import kotlinx.coroutines.launch

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val ONBOARDING_PAIR = "onboarding-pair"
    const val ONBOARDING_PAIR_ROUTE = "onboarding-pair/{name}"
    const val LOGIN = "login"
    const val HOME = "home"
    const val CHAT = "chat/{friendId}?messageId={messageId}"
    const val PEER = "peer"
    const val PEER_ROUTE = "peer/{peerId}"
    const val PAIR = "pair"
    const val PAIR_ROUTE = "pair?mode={mode}"
    const val SETTINGS = "settings"
    const val DEBUG = "debug/states"
    const val DEBUG_CHAT = "debug/chat"
    const val PERMISSIONS = "settings/permissions"
    const val SEARCH = "search"
    const val SEARCH_ROUTE = "search?q={q}"

    fun chat(friendId: UUID, messageId: String? = null): String =
        "chat/$friendId" + if (messageId.isNullOrBlank()) "" else "?messageId=$messageId"
}

@Composable
fun SynaNav(
    container: AppContainer,
    session: AccountSession,
    openChatId: String? = null,
    onChatOpened: () -> Unit = {},
) {
    val navController = rememberNavController()
    val pairingScope = rememberCoroutineScope()

    // The display name comes from the unlocked profile. A local override keeps the
    // existing in-session rename affordance until real renaming lands.
    val sessionName = (session as? AccountSession.Unlocked)?.profile?.displayName.orEmpty()
    var nameOverride by rememberSaveable { mutableStateOf("") }
    val displayName = nameOverride.ifBlank { sessionName }

    // One-shot cross-screen track request: Chat asks for a peer, Home switches to
    // the Map tab, and MapTab consumes it into its own saveable state.
    var pendingTrack by rememberSaveable { mutableStateOf<String?>(null) }

    // The repository owns the access state. Splash covers the initial Loading query;
    // once the state resolves, the matching entry screen replaces it.
    LaunchedEffect(session) {
        when (session) {
            AccountSession.Loading -> Unit
            AccountSession.Unregistered -> {
                nameOverride = ""
                if (navController.currentDestination?.route != Routes.ONBOARDING) {
                    navController.navigate(Routes.ONBOARDING) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            AccountSession.Locked, AccountSession.MissingIdentity -> {
                if (navController.currentDestination?.route != Routes.LOGIN) {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            is AccountSession.Unlocked -> {
                val route = navController.currentDestination?.route
                // Profile edits also emit Unlocked. Only routes outside the signed-in
                // graph may be redirected, so changing a setting never leaves its screen.
                val signedInRoutes = setOf(
                    Routes.HOME,
                    Routes.ONBOARDING_PAIR_ROUTE,
                    Routes.CHAT,
                    Routes.PEER_ROUTE,
                    Routes.PAIR_ROUTE,
                    Routes.SETTINGS,
                    Routes.PERMISSIONS,
                    Routes.SEARCH_ROUTE,
                    Routes.DEBUG,
                    Routes.DEBUG_CHAT,
                )
                if (route !in signedInRoutes) {
                    navController.navigate(Routes.HOME) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                }
            }
        }
    }

    // A notification tap carries a friend id. Wait for the account to unlock, then
    // build a Home base under the chat so back never returns to the splash/login.
    LaunchedEffect(session, openChatId) {
        if (session !is AccountSession.Unlocked || openChatId == null) return@LaunchedEffect
        val friendId = runCatching { UUID.fromString(openChatId) }.getOrNull()
        if (friendId == null) {
            onChatOpened()
            return@LaunchedEffect
        }
        val route = navController.currentDestination?.route
        if (route != Routes.HOME && route != Routes.CHAT && route != Routes.ONBOARDING_PAIR_ROUTE) {
            navController.navigate(Routes.HOME) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
        navController.navigate(Routes.chat(friendId)) {
            launchSingleTop = true
            popUpTo(Routes.HOME) { inclusive = false }
        }
        onChatOpened()
    }

    // Pair's "Enter Mesh" must work with either Onboarding or Login below it.
    fun enterMesh() {
        navController.navigate(Routes.HOME) {
            popUpTo(navController.graph.id) { inclusive = true }
        }
    }

    // Track is local Map state, so return to the single Home instance and hand it
    // the friend instead of stacking a second radar destination.
    fun openTrack(friendId: UUID) {
        pendingTrack = friendId.toString()
        navController.navigate(Routes.HOME) {
            launchSingleTop = true
            popUpTo(Routes.HOME) { inclusive = false }
        }
    }

    Box(Modifier.fillMaxSize()) {
    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
            enterTransition = {
                fadeIn(tween(200)) + slideInHorizontally(tween(200)) { width -> width / 12 }
            },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = {
                fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { width -> width / 12 }
            },
        ) {
            composable(Routes.SPLASH) {
                SplashScreen()
            }
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    container = container,
                    onContinue = { name ->
                        // Keep the name as a local override, then hand the new account
                        // to the pair step; "Enter Mesh" finishes onboarding.
                        nameOverride = name
                        navController.navigate("${Routes.ONBOARDING_PAIR}/${Uri.encode(name)}") {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                            launchSingleTop = true
                        }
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
                    onDone = { enterMesh() },
                )
            }
            composable(Routes.LOGIN) {
                LoginScreen(
                    profile = container.profile,
                    session = session,
                    canGoBack = false,
                    onBack = {},
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    container = container,
                    displayName = displayName,
                    onNameChange = { nameOverride = it },
                    onOpenChat = { friendId -> navController.navigate(Routes.chat(friendId)) },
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
                    trackRequest = pendingTrack?.let { runCatching { UUID.fromString(it) }.getOrNull() },
                    onTrackRequestConsumed = { pendingTrack = null },
                )
            }
            composable(
                Routes.CHAT,
                arguments = listOf(
                    navArgument("friendId") { type = NavType.StringType },
                    navArgument("messageId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                val friendId = entry.arguments
                    ?.getString("friendId")
                    ?.let { raw -> runCatching { UUID.fromString(raw) }.getOrNull() }
                val initialMessageId = entry.arguments?.getString("messageId")
                if (friendId == null) {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                } else {
                    ChatScreen(
                        container = container,
                        friendId = friendId,
                        initialMessageId = initialMessageId,
                        onBack = { navController.popBackStack() },
                        onTrack = { trackingFriendId -> openTrack(trackingFriendId) },
                        onOpenPeerDetails = { peer ->
                            navController.navigate("${Routes.PEER}/${peer.value}") {
                                launchSingleTop = true
                            }
                        },
                    )
                }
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
                    onBack = { navController.popBackStack() },
                    onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                    onOpenDebug = { navController.navigate(Routes.DEBUG) },
                    onWipeComplete = {
                        // The identity key is gone: clear the in-memory name and return to
                        // a genuinely empty onboarding state rather than a dead Settings page.
                        nameOverride = ""
                        navController.navigate(Routes.ONBOARDING) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.DEBUG) {
                val context = LocalContext.current
                if (context.isDebuggable()) {
                    DebugGalleryScreen(
                        onBack = { navController.popBackStack() },
                        onOpenMockChat = {
                            navController.navigate(Routes.DEBUG_CHAT) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
            }
            composable(Routes.DEBUG_CHAT) {
                val context = LocalContext.current
                if (context.isDebuggable()) {
                    MockChatScreen(onBack = { navController.popBackStack() })
                }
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
                    onOpenChat = { friendId, messageId ->
                        navController.navigate(Routes.chat(friendId, messageId))
                    },
                )
            }
        }

        val pairingState by container.pairing.state.collectAsState()
        val pairingVisible by container.pairing.dialogVisible.collectAsState()
        val radioState by container.radio.state.collectAsState()
        PairingOverlay(
            state = pairingState,
            visible = pairingVisible,
            radioState = radioState,
            onDismiss = { container.pairing.dismiss() },
            onRadioRefresh = { container.radio.refresh() },
            onAccept = {
                (pairingState as? PairingUiState.Incoming)?.let { incoming ->
                    pairingScope.launch { container.pairing.accept(incoming.request) }
                }
            },
            onDecline = {
                (pairingState as? PairingUiState.Incoming)?.let { incoming ->
                    pairingScope.launch { container.pairing.decline(incoming.request) }
                }
            },
            onCancel = {
                pairingScope.launch { container.pairing.cancel() }
            },
            onCloseStatus = { container.pairing.clear() },
            onChat = { friendId ->
                container.pairing.clear()
                if (navController.currentDestination?.route != Routes.HOME) {
                    navController.navigate(Routes.HOME) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
                navController.navigate(Routes.chat(friendId)) {
                    launchSingleTop = true
                    popUpTo(Routes.HOME) { inclusive = false }
                }
            },
            onHome = {
                container.pairing.clear()
                enterMesh()
            },
        )
        if (!pairingVisible &&
            radioState is RadioState.Ready &&
            (pairingState is PairingUiState.Waiting || pairingState is PairingUiState.Incoming)
        ) {
            PairingWaitingChip(
                state = pairingState,
                onClick = { container.pairing.open() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp),
            )
        }
    }
}
@Composable
private fun SplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(SynaBg),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SynaBeaconMark(size = 88.dp)
            Spacer(Modifier.height(16.dp))
            Text(text = "Syna", style = SynaType.Title, color = SynaTextHi)
        }
    }
}
