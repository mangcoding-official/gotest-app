package com.gotest.app.feature.mitra.navigation

import androidx.compose.ui.platform.LocalUriHandler
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.feature.home.navigation.webAddress
import com.gotest.app.feature.mitra.domain.PortalAppPage
import com.gotest.app.feature.mitra.domain.portalWebPath
import com.gotest.app.feature.mitra.ui.PortalPageArgs
import com.gotest.app.feature.mitra.ui.exams.ExamAnswersRoute
import com.gotest.app.feature.mitra.ui.exams.ExamPaperNavigation
import com.gotest.app.feature.mitra.ui.exams.ExamPaperRoute
import com.gotest.app.feature.mitra.ui.exams.ExamPreviewRoute
import com.gotest.app.feature.mitra.ui.exams.ExamRecapRoute
import com.gotest.app.feature.mitra.ui.exams.ExamsNavigation
import com.gotest.app.feature.mitra.ui.exams.ExamsRoute
import com.gotest.app.navigation.MitraExamAnswersDestination
import com.gotest.app.navigation.MitraExamDestination
import com.gotest.app.navigation.MitraExamPreviewDestination
import com.gotest.app.navigation.MitraExamRecapDestination
import com.gotest.app.navigation.MitraExamsDestination
import com.gotest.app.navigation.MitraSettingsDestination

/**
 * Ujian of the portal (T-058 A4-4a, A4-4b): the papers and their schedules, a paper with its questions and their
 * editors, Pratinjau, the Rekap of a schedule, and one student's answers.
 */
fun NavGraphBuilder.mitraExamScreens(navController: NavController) {
    composable<MitraExamsDestination> { entry ->
        val route = entry.toRoute<MitraExamsDestination>()
        ExamsRoute(
            navigation =
                ExamsNavigation(
                    onBack = navController::navigateUp,
                    onOpenPaper = { id ->
                        navController.navigate(
                            MitraExamDestination(route.code, id, route.family, route.manager, route.closed),
                        )
                    },
                    onOpenPreview = { id -> navController.navigate(MitraExamPreviewDestination(route.code, id)) },
                    onOpenRecap = { target ->
                        navController.navigate(
                            MitraExamRecapDestination(route.code, target.paperId, target.scheduleId, route.family),
                        )
                    },
                    onOpenSettings = {
                        navController.navigate(MitraSettingsDestination(route.code, route.family, route.closed))
                    },
                ),
        )
    }
    composable<MitraExamDestination> { entry ->
        val uriHandler = LocalUriHandler.current
        val route = entry.toRoute<MitraExamDestination>()
        val (notice, onNoticeClear) = paperNotice(entry)
        ExamPaperRoute(
            navigation =
                ExamPaperNavigation(
                    onBack = navController::navigateUp,
                    onOpenPreview = { navController.navigate(MitraExamPreviewDestination(route.code, route.paperId)) },
                    onOpenPaper = { id ->
                        navController.navigate(
                            MitraExamDestination(route.code, id, route.family, route.manager, route.closed),
                        )
                    },
                    onOpenList = {
                        // Back to the list when the paper was opened from it, else the list opens.
                        if (!navController.popBackStack<MitraExamsDestination>(inclusive = false)) {
                            navController.navigate(
                                MitraExamsDestination(route.code, route.family, route.manager, route.closed),
                            )
                        }
                    },
                    onOpenWeb = { path -> uriHandler.openUri(webAddress(portalWebPath(route.code, path))) },
                    onOpenSettings = {
                        navController.navigate(MitraSettingsDestination(route.code, route.family, route.closed))
                    },
                    onOpenEditor = { target ->
                        navController.openPaperEditor(PaperPlace(route.code, route.paperId, route.family), target)
                    },
                ),
            notice = notice,
            onNoticeClear = onNoticeClear,
        )
    }
    composable<MitraExamPreviewDestination> {
        ExamPreviewRoute(onBack = navController::navigateUp)
    }
    composable<MitraExamRecapDestination> { entry ->
        val route = entry.toRoute<MitraExamRecapDestination>()
        ExamRecapRoute(
            onBack = navController::navigateUp,
            onOpenAnswers = { attemptId ->
                navController.navigate(
                    MitraExamAnswersDestination(route.code, route.paperId, route.scheduleId, attemptId, route.family),
                )
            },
        )
    }
    composable<MitraExamAnswersDestination> {
        ExamAnswersRoute(onBack = navController::navigateUp)
    }
}

/** Opens [page] when it is Ujian or one paper; false for any other page. */
internal fun NavController.openExamPage(
    args: PortalPageArgs,
    page: PortalAppPage,
): Boolean {
    when (page) {
        PortalAppPage.Exams -> {
            navigate(MitraExamsDestination(args.code, args.family, args.manager, args.closed))
        }

        is PortalAppPage.Exam -> {
            navigate(MitraExamDestination(args.code, page.id, args.family, args.manager, args.closed))
        }

        else -> {
            return false
        }
    }
    return true
}
