package com.gotest.app.feature.mitra.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.feature.mitra.domain.ProgressStudent
import com.gotest.app.feature.mitra.ui.progress.FamilyAttempt
import com.gotest.app.feature.mitra.ui.progress.FamilyAttemptScreen
import com.gotest.app.feature.ruang.domain.ProgressAttempt
import com.gotest.app.navigation.MitraAttemptDestination
import com.gotest.app.navigation.MitraPracticeDestination
import com.gotest.app.navigation.MitraStudentProgressDestination

/** Hasil Latihan of one attempt of a child (T-071 D2), opened from Riwayat on Perkembangan. */
internal fun NavGraphBuilder.mitraAttemptScreen(navController: NavController) {
    composable<MitraAttemptDestination> { entry ->
        val route = entry.toRoute<MitraAttemptDestination>()
        val former = entry.savedStateHandle.get<Boolean>(FORMER_CHILD) == true
        FamilyAttemptScreen(
            attempt =
                FamilyAttempt(
                    studentName = route.studentName,
                    title = route.title,
                    submittedAt = route.submittedAt,
                    correct = route.correct,
                    total = route.total,
                    score = route.score,
                    wrong = route.wrong.takeIf { it >= 0 },
                    empty = route.empty.takeIf { it >= 0 },
                    durationSeconds = route.durationSeconds.takeIf { it > 0 },
                    subjectName = route.subjectName,
                    topicName = route.topicName,
                ),
            onBack = navController::navigateUp,
            onGiveSimilar = { navController.openGivePractice(route.code, route.closed) }.takeUnless { former },
        )
    }
}

/** Beri Latihan of a keluarga (T-071 D3), on [subject] when given. */
internal fun NavController.openGivePractice(
    code: String,
    closed: Int,
    subject: String? = null,
) = navigate(MitraPracticeDestination(code, family = true, closed = closed, create = true, subject = subject))

/** Opens [attempt] of [student]; the entry remembers a child who left, who gets no Beri Latihan. */
internal fun NavController.openAttempt(
    from: MitraStudentProgressDestination,
    attempt: ProgressAttempt,
    student: ProgressStudent,
) {
    navigate(
        MitraAttemptDestination(
            code = from.code,
            studentName = student.name,
            title = attempt.title,
            submittedAt = attempt.submittedAt,
            correct = attempt.correct,
            total = attempt.total,
            score = attempt.score,
            wrong = attempt.wrong ?: -1,
            empty = attempt.empty ?: -1,
            durationSeconds = attempt.durationSeconds ?: 0,
            subjectName = attempt.subjectName,
            topicName = attempt.topicName,
            closed = from.closed,
        ),
    )
    if (student.former) currentBackStackEntry?.savedStateHandle?.set(FORMER_CHILD, true)
}

private const val FORMER_CHILD = "former_child"
