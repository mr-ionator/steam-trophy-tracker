package io.github.mrionator.trophytracker.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.mrionator.trophytracker.AppContainer
import io.github.mrionator.trophytracker.ui.achievement.AchievementScreen
import io.github.mrionator.trophytracker.ui.achievement.AchievementViewModel
import io.github.mrionator.trophytracker.ui.game.GameScreen
import io.github.mrionator.trophytracker.ui.game.GameViewModel
import io.github.mrionator.trophytracker.ui.library.LibraryScreen
import io.github.mrionator.trophytracker.ui.library.LibraryViewModel
import io.github.mrionator.trophytracker.ui.settings.SettingsScreen
import io.github.mrionator.trophytracker.ui.settings.SettingsViewModel
import io.github.mrionator.trophytracker.ui.signin.SignInScreen
import io.github.mrionator.trophytracker.ui.signin.SignInViewModel
import kotlinx.serialization.Serializable

@Serializable object LibraryRoute
@Serializable data class GameRoute(val appId: Long)
@Serializable data class AchievementRoute(val appId: Long, val apiName: String)
@Serializable object SettingsRoute

/** An achievement to open, for example from a notification tap. */
data class OpenTarget(val appId: Long, val apiName: String)

@Composable
fun TrackerRoot(container: AppContainer, openTarget: OpenTarget?, onTargetHandled: () -> Unit) {
    val settings by container.repository.settings.collectAsStateWithLifecycle(initialValue = null)
    Surface(Modifier.fillMaxSize()) {
        val s = settings
        when {
            s == null -> Box(Modifier.fillMaxSize())
            !s.isSignedIn -> SignInScreen(viewModel { SignInViewModel(container) })
            else -> SignedInNavHost(container, openTarget, onTargetHandled)
        }
    }
}

@Composable
private fun SignedInNavHost(container: AppContainer, openTarget: OpenTarget?, onTargetHandled: () -> Unit) {
    val nav = rememberNavController()

    LaunchedEffect(openTarget) {
        if (openTarget != null) {
            nav.navigate(GameRoute(openTarget.appId)) { launchSingleTop = true }
            nav.navigate(AchievementRoute(openTarget.appId, openTarget.apiName))
            onTargetHandled()
        }
    }

    NavHost(navController = nav, startDestination = LibraryRoute) {
        composable<LibraryRoute> {
            LibraryScreen(
                viewModel = viewModel { LibraryViewModel(container) },
                onOpenGame = { nav.navigate(GameRoute(it)) },
                onOpenAchievement = { appId, apiName -> nav.navigate(AchievementRoute(appId, apiName)) },
                onOpenSettings = { nav.navigate(SettingsRoute) },
            )
        }
        composable<GameRoute> { entry ->
            val route = entry.toRoute<GameRoute>()
            GameScreen(
                viewModel = viewModel { GameViewModel(container, route.appId) },
                onBack = { nav.popBackStack() },
                onOpenAchievement = { nav.navigate(AchievementRoute(route.appId, it)) },
            )
        }
        composable<AchievementRoute> { entry ->
            val route = entry.toRoute<AchievementRoute>()
            AchievementScreen(
                viewModel = viewModel { AchievementViewModel(container, route.appId, route.apiName) },
                onBack = { nav.popBackStack() },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(viewModel = viewModel { SettingsViewModel(container) }, onBack = { nav.popBackStack() })
        }
    }
}
