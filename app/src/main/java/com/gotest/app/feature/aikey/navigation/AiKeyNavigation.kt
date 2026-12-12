package com.gotest.app.feature.aikey.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.gotest.app.feature.aikey.ui.AiKeyRoute
import com.gotest.app.navigation.AiKeyDestination

/** Kunci AI of the account (Pengaturan) or of a Mitra (Pengaturan Mitra, Buat dengan AI). */
fun NavGraphBuilder.aiKeyScreens(navController: NavController) {
    composable<AiKeyDestination> {
        AiKeyRoute(onBack = navController::navigateUp)
    }
}
