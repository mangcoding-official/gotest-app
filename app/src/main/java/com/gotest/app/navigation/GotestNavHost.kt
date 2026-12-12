package com.gotest.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.gotest.app.core.config.AppFeatures
import com.gotest.app.feature.account.navigation.accountScreens
import com.gotest.app.feature.aikey.navigation.aiKeyScreens
import com.gotest.app.feature.assistant.navigation.assistantScreens
import com.gotest.app.feature.auth.navigation.authScreens
import com.gotest.app.feature.exam.navigation.examScreens
import com.gotest.app.feature.history.navigation.historyScreens
import com.gotest.app.feature.home.navigation.homeScreens
import com.gotest.app.feature.leaderboard.navigation.leaderboardScreens
import com.gotest.app.feature.mitra.navigation.mitraGateScreens
import com.gotest.app.feature.mitra.navigation.mitraPortalScreens
import com.gotest.app.feature.multiplayer.navigation.multiplayerScreens
import com.gotest.app.feature.practice.navigation.practiceScreens
import com.gotest.app.feature.ruang.navigation.ruangScreens
import com.gotest.app.feature.studypackage.navigation.studyPackageScreens
import com.gotest.app.feature.tryout.navigation.tryoutScreens
import com.gotest.app.feature.upgrade.navigation.upgradeScreens

/** Every destination from the design audit, registered by its feature's `xxxScreens()` builder. */
@Composable
fun GotestNavHost(
    navController: NavHostController,
    startDestination: Any,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { gotestEnter() },
        exitTransition = { gotestExit() },
        popEnterTransition = { gotestPopEnter() },
        popExitTransition = { gotestPopExit() },
        // The phone's back gesture (predictive back) plays the same slide, not Android's shrink and fade.
        predictivePopEnterTransition = { gotestPopEnter() },
        predictivePopExitTransition = { gotestPopExit() },
    ) {
        authScreens(navController)
        accountScreens(navController)
        aiKeyScreens(navController)
        homeScreens(navController)
        // The old runner, result, Pembahasan, and Ringkasan Pembahasan of T-018 (A2c-2 = a).
        if (AppFeatures.OLD_STUDY_SCREENS) examScreens(navController)
        studyPackageScreens(navController)
        practiceScreens(navController)
        tryoutScreens(navController)
        historyScreens(navController)
        leaderboardScreens(navController)
        // Hidden until the web has them (AppFeatures): not in the graph at all.
        if (AppFeatures.PAYMENTS) upgradeScreens(navController)
        if (AppFeatures.ASSISTANT) assistantScreens(navController)
        multiplayerScreens(navController)
        ruangScreens(navController)
        mitraPortalScreens(navController)
        mitraGateScreens(navController)
    }
}
