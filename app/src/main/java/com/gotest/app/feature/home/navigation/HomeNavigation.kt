package com.gotest.app.feature.home.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.gotest.app.core.config.AppFeatures
import com.gotest.app.core.web.rememberWebOpener
import com.gotest.app.feature.home.ui.home.HomeActions
import com.gotest.app.feature.home.ui.home.HomeRoute
import com.gotest.app.feature.home.ui.home.SignInPortalLanding
import com.gotest.app.feature.home.ui.notification.NotificationRoute
import com.gotest.app.feature.home.ui.search.SearchActions
import com.gotest.app.feature.home.ui.search.SearchRoute
import com.gotest.app.feature.multiplayer.ui.MainBarengViewModel
import com.gotest.app.feature.notice.ui.NoticesRoute
import com.gotest.app.navigation.HelpTopicDestination
import com.gotest.app.navigation.HistoryDetailDestination
import com.gotest.app.navigation.HomeDestination
import com.gotest.app.navigation.MitraAiDestination
import com.gotest.app.navigation.MitraAiHistoryDestination
import com.gotest.app.navigation.MitraGateDetailsDestination
import com.gotest.app.navigation.MitraPortalDestination
import com.gotest.app.navigation.MultiplayerDestination
import com.gotest.app.navigation.NoticesDestination
import com.gotest.app.navigation.NotificationDestination
import com.gotest.app.navigation.PracticeDetailDestination
import com.gotest.app.navigation.PracticeResultDestination
import com.gotest.app.navigation.PracticeRunnerDestination
import com.gotest.app.navigation.PromoDestination
import com.gotest.app.navigation.RuangDestination
import com.gotest.app.navigation.SearchDestination
import com.gotest.app.navigation.TopLevelDestination
import com.gotest.app.navigation.TryoutResultDestination
import com.gotest.app.navigation.TryoutRunnerDestination
import com.gotest.app.navigation.UpgradePlanDestination
import com.gotest.app.navigation.navigateToTab

/** Beranda (Dashboard tab), Pencarian, Pemberitahuan, and the hidden Notifikasi. */
fun NavGraphBuilder.homeScreens(navController: NavController) {
    composable<HomeDestination> { entry ->
        SignInPortalLanding(entry, onOpenPortal = { code -> navController.openPortal(code) })
        val openWeb = rememberWebOpener()
        HomeRoute(
            actions =
                HomeActions(
                    onSearch = { navController.navigate(SearchDestination) },
                    onNotifications = { navController.navigate(NoticesDestination) },
                    onBrowsePackages = { navController.openTab(TopLevelDestination.StudyPackage) },
                    onSeeAllActivity = { navController.openTab(TopLevelDestination.History) },
                    onOpenPracticeRunner = { id, name -> navController.navigate(PracticeRunnerDestination(id, name)) },
                    onOpenPracticeResult = { id, name -> navController.navigate(PracticeResultDestination(id, name)) },
                    onOpenTryoutRunner = { id, name -> navController.navigate(TryoutRunnerDestination(id, name)) },
                    onOpenTryoutResult = { id -> navController.navigate(TryoutResultDestination(id)) },
                    onOpenRuang = { code -> navController.navigate(RuangDestination(code)) },
                    onOpenPortal = navController::openPortal,
                    onOpenLink = openWeb,
                    onJoinGame = { navController.openMainBareng(MainBarengViewModel.ACTION_JOIN) },
                    onCreateGame = { navController.openMainBareng(MainBarengViewModel.ACTION_CREATE) },
                    onOpenPromo =
                        { promoId: String -> navController.navigate(PromoDestination(promoId)) }
                            .takeIf { AppFeatures.PAYMENTS },
                    onContinueMitraGate = { gate ->
                        navController.navigate(MitraGateDetailsDestination(gate.type, gate.guest))
                    },
                    onOpenProfile = { navController.openTab(TopLevelDestination.Profile) },
                    onOpenLeaderboard = { navController.openTab(TopLevelDestination.Leaderboard) },
                ),
        )
    }
    composable<SearchDestination> {
        SearchRoute(
            actions =
                SearchActions(
                    onBack = navController::navigateUp,
                    onOpenPracticeRunner = { id, name -> navController.navigate(PracticeRunnerDestination(id, name)) },
                    onOpenPracticeResult = { id, name -> navController.navigate(PracticeResultDestination(id, name)) },
                    onOpenTryoutRunner = { id, name -> navController.navigate(TryoutRunnerDestination(id, name)) },
                    onOpenTryoutResult = { id -> navController.navigate(TryoutResultDestination(id)) },
                    onOpenHelpTopic = { slug -> navController.navigate(HelpTopicDestination(slug)) },
                ),
        )
    }
    if (AppFeatures.NOTIFICATION_INBOX) notificationScreen(navController)
    composable<NoticesDestination> {
        NoticesRoute(
            onBack = navController::navigateUp,
            onOpenGeneration = { generation ->
                val code = generation.organizationCode ?: return@NoticesRoute
                navController.navigate(
                    MitraAiDestination(code, paperId = generation.paperId, generation = generation.id),
                )
            },
            onOpenHistory = { generation ->
                val code = generation.organizationCode ?: return@NoticesRoute
                navController.navigate(MitraAiHistoryDestination(code, paperId = generation.paperId))
            },
        )
    }
}

private fun NavGraphBuilder.notificationScreen(navController: NavController) {
    composable<NotificationDestination> {
        NotificationRoute(
            onBack = navController::navigateUp,
            onOpenResult = { attemptId -> navController.navigate(HistoryDetailDestination(attemptId)) },
            onOpenPracticePackage = { packageId -> navController.navigate(PracticeDetailDestination(packageId)) },
            onOpenLeaderboard = { navController.openTab(TopLevelDestination.Leaderboard) },
            onUpgrade = { navController.navigate(UpgradePlanDestination) },
        )
    }
}

private fun NavController.openTab(tab: TopLevelDestination) = navigateToTab(tab)

private fun NavController.openPortal(code: String) = navigate(MitraPortalDestination(code))

/** Main Bareng of Gotest.id with its join or create dialog open, as the web's `?aksi=gabung|buat`. */
private fun NavController.openMainBareng(action: String) = navigate(MultiplayerDestination(action = action))
