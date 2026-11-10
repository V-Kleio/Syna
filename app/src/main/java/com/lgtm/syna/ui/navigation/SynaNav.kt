package com.lgtm.syna.ui.navigation

import androidx.compose.runtime.Composable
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
import com.lgtm.syna.ui.screen.radar.FinderScreen
import com.lgtm.syna.ui.screen.settings.SettingsScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val CHAT = "chat"
    const val FINDER = "finder"
    const val SETTINGS = "settings"
}

@Composable
fun SynaNav(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.ONBOARDING) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                container = container,
                onDone = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.HOME) {
            HomeScreen(
                container = container,
                onOpenChat = { peer -> navController.navigate("${Routes.CHAT}/${peer.value}") },
                onOpenFinder = { peer -> navController.navigate("${Routes.FINDER}/${peer.value}") },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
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
                onOpenFinder = { navController.navigate("${Routes.FINDER}/${peer.value}") },
            )
        }
        composable(
            "${Routes.FINDER}/{peerId}",
            arguments = listOf(navArgument("peerId") { type = NavType.StringType }),
        ) { entry ->
            val peer = PeerId(entry.arguments?.getString("peerId") ?: error("missing peerId"))
            FinderScreen(container = container, peer = peer, onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(container = container, onBack = { navController.popBackStack() })
        }
    }
}
