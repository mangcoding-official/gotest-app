package com.gotest.app.feature.mitra.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.gotest.app.feature.mitra.ui.bank.PracticeReviewRoute
import com.gotest.app.navigation.MitraAiDestination
import com.gotest.app.navigation.MitraBankQuestionDestination
import com.gotest.app.navigation.MitraPracticeReviewDestination

/** Tinjau Latihan of a keluarga (T-071 D4), opened from Tulis Soal, Soal saya, and Buat dengan AI. */
internal fun NavGraphBuilder.mitraPracticeReviewScreen(navController: NavController) {
    composable<MitraPracticeReviewDestination> {
        PracticeReviewRoute(
            onBack = navController::navigateUp,
            onDone = navController::leavePracticeReview,
        )
    }
}

/** Tinjau with the Bank Soal [questions], in this order. */
internal fun NavController.openPracticeReview(
    code: String,
    questions: List<Long>,
    manager: Boolean,
    closed: Int = 0,
) = navigate(MitraPracticeReviewDestination(code, questions.joinToString(","), manager, closed))

/** The Latihan was given: Tulis Soal or Buat dengan AI under Tinjau is done too, so both leave. */
private fun NavController.leavePracticeReview() {
    val under = previousBackStackEntry?.destination
    when {
        under?.hasRoute<MitraBankQuestionDestination>() == true -> {
            popBackStack<MitraBankQuestionDestination>(inclusive = true)
        }

        under?.hasRoute<MitraAiDestination>() == true -> {
            popBackStack<MitraAiDestination>(inclusive = true)
        }

        else -> {
            popBackStack<MitraPracticeReviewDestination>(inclusive = true)
        }
    }
}
