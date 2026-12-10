package com.gotest.app.feature.mitra.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.feature.mitra.domain.AiHistoryRow
import com.gotest.app.feature.mitra.ui.bank.AiHistoryRoute
import com.gotest.app.navigation.MitraAiDestination
import com.gotest.app.navigation.MitraAiHistoryDestination

/**
 * Riwayat Buat dengan AI (Ardy, 9 Desember 2026): a row with an address opens the same review of drafts or progress as
 * a Pemberitahuan does, and Lanjutkan of a quick generation opens that review going on (T-069); Buat dengan AI of the
 * empty list goes back to the AI screen it came from, or opens it.
 */
fun NavGraphBuilder.mitraAiHistoryScreen(navController: NavController) {
    composable<MitraAiHistoryDestination> { entry ->
        val route = entry.toRoute<MitraAiHistoryDestination>()
        AiHistoryRoute(
            onBack = navController::navigateUp,
            onOpen = { row -> historyRowDestination(route, row)?.let(navController::navigate) },
            onResumeQuick = { generation -> navController.navigate(resumeDestination(route, generation)) },
            onOpenAi = {
                if (navController.previousBackStackEntry?.destination?.hasRoute<MitraAiDestination>() == true) {
                    navController.navigateUp()
                } else {
                    navController.navigate(MitraAiDestination(route.code, route.family, route.paperId))
                }
            },
        )
    }
}

/** The review of [row]'s generation in the place of [route]; null for a row without drafts to check or progress. */
fun historyRowDestination(
    route: MitraAiHistoryDestination,
    row: AiHistoryRow,
): MitraAiDestination? =
    if (row.opens) MitraAiDestination(route.code, route.family, route.paperId, generation = row.id) else null

/** Lanjutkan of a quick generation (T-069): its review in the place of [route], making the next groups. */
fun resumeDestination(
    route: MitraAiHistoryDestination,
    generation: Long,
): MitraAiDestination = MitraAiDestination(route.code, route.family, route.paperId, generation, resume = true)
