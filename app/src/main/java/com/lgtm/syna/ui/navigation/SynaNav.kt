package com.lgtm.syna.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.lgtm.syna.ui.screen.onboarding.OnboardingScreen
import com.lgtm.syna.ui.screen.onboarding.PairDevicesScreen
import com.lgtm.syna.ui.screen.pair.PairScreen
import com.lgtm.syna.ui.screen.radar.FinderScreen
import com.lgtm.syna.ui.screen.settings.SettingsScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val ONBOARDING_PAIR = "onboarding-pair"
    const val ONBOARDING_PAIR_ROUTE = "onboarding-pair/{name}"
    const val HOME = "home"
    const val CHAT = "chat"
    const val FINDER = "finder"
    const val PAIR = "pair"
    const val PAIR_ROUTE = "pair?mode={mode}"
    const val SETTINGS = "settings"
}

@Composable
fun SynaNav(container: AppContainer) {
    val navController = rememberNavController()

    // The display name is session-scoped; rememberSaveable keeps it across process
    // death without adding a field to AppContainer. Profile may edit it.
    var displayName by rememberSaveable { mutableStateOf("") }

    fun enterMesh() {
        navController.navigate(Routes.HOME) {
            popUpTo(Routes.ONBOARDING) { inclusive = true }
        }
    }

    NavHost(navController = navController, startDestination = Routes.ONBOARDING) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                container = container,
                onReturning = { enterMesh() },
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
        composable(Routes.HOME) {
            HomeScreen(
                container = container,
                displayName = displayName,
                onNameChange = { displayName = it },
                onOpenChat = { peer -> navController.navigate("${Routes.CHAT}/${peer.value}") },
                onOpenFinder = { peer -> navController.navigate("${Routes.FINDER}/${peer.value}") },
                onOpenPair = { mode ->
                    navController.navigate("${Routes.PAIR}?mode=$mode") { launchSingleTop = true }
                },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onCreateIdentity = {
                    navController.navigate(Routes.ONBOARDING) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                },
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
                onOpenFinder = {
                    navController.navigate("${Routes.FINDER}/${peer.value}") {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(
            "${Routes.FINDER}/{peerId}",
            arguments = listOf(navArgument("peerId") { type = NavType.StringType }),
        ) { entry ->
            val peer = PeerId(entry.arguments?.getString("peerId") ?: error("missing peerId"))
            FinderScreen(
                container = container,
                peer = peer,
                onBack = { navController.popBackStack() },
                onOpenChat = {
                    navController.navigate("${Routes.CHAT}/${peer.value}") {
                        launchSingleTop = true
                    }
                },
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
    }
}
