package com.gotest.app.feature.mitra.navigation

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.R
import com.gotest.app.core.web.rememberWebOpener
import com.gotest.app.feature.auth.navigation.navigateToOnboardingClearingAll
import com.gotest.app.feature.mitra.domain.PortalAppPage
import com.gotest.app.feature.mitra.domain.portalAppPage
import com.gotest.app.feature.mitra.domain.portalWebPath
import com.gotest.app.feature.mitra.ui.PortalNavigation
import com.gotest.app.feature.mitra.ui.PortalPageArgs
import com.gotest.app.feature.mitra.ui.PortalPageClosed
import com.gotest.app.feature.mitra.ui.PortalRoute
import com.gotest.app.feature.mitra.ui.classes.ClassDetailRoute
import com.gotest.app.feature.mitra.ui.classes.ClassesRoute
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.plans.PlanDetailNavigation
import com.gotest.app.feature.mitra.ui.plans.PlanDetailRoute
import com.gotest.app.feature.mitra.ui.plans.PlansRoute
import com.gotest.app.feature.mitra.ui.plans.QuizNavigation
import com.gotest.app.feature.mitra.ui.plans.QuizPreviewRoute
import com.gotest.app.feature.mitra.ui.plans.QuizRoute
import com.gotest.app.feature.mitra.ui.progress.ProgressListRoute
import com.gotest.app.feature.mitra.ui.progress.StudentProgressNavigation
import com.gotest.app.feature.mitra.ui.progress.StudentProgressRoute
import com.gotest.app.feature.mitra.ui.settings.ActivityRoute
import com.gotest.app.feature.mitra.ui.settings.GuideNavigation
import com.gotest.app.feature.mitra.ui.settings.GuideRoute
import com.gotest.app.feature.mitra.ui.settings.SettingsNavigation
import com.gotest.app.feature.mitra.ui.settings.SettingsRoute
import com.gotest.app.feature.mitra.ui.students.StudentsNavigation
import com.gotest.app.feature.mitra.ui.students.StudentsRoute
import com.gotest.app.feature.mitra.ui.teachers.TeachersRoute
import com.gotest.app.feature.ruang.domain.PortalPages
import com.gotest.app.navigation.AiKeyDestination
import com.gotest.app.navigation.HelpDestination
import com.gotest.app.navigation.MitraActivityDestination
import com.gotest.app.navigation.MitraAiDestination
import com.gotest.app.navigation.MitraBankPickDestination
import com.gotest.app.navigation.MitraClassDestination
import com.gotest.app.navigation.MitraClassesDestination
import com.gotest.app.navigation.MitraGuideDestination
import com.gotest.app.navigation.MitraPlanDestination
import com.gotest.app.navigation.MitraPlanQuizDestination
import com.gotest.app.navigation.MitraPlanQuizPreviewDestination
import com.gotest.app.navigation.MitraPlansDestination
import com.gotest.app.navigation.MitraPortalDestination
import com.gotest.app.navigation.MitraProgressDestination
import com.gotest.app.navigation.MitraSettingsDestination
import com.gotest.app.navigation.MitraStudentProgressDestination
import com.gotest.app.navigation.MitraStudentsDestination
import com.gotest.app.navigation.MitraTeachersDestination
import com.gotest.app.navigation.MultiplayerDestination
import com.gotest.app.navigation.NoticesDestination
import com.gotest.app.navigation.RuangDestination

/**
 * The Mitra portal (T-058): Beranda, Siswa/Anak, Pengajar, Kelas, Rencana Belajar, Progres, Perkembangan, Catatan
 * Aktivitas, Pengaturan, Panduan, Try Out, Latihan, Temukan Soal, Ujian, and the Bank Soal with Buat dengan AI and
 * Susun paket (T-059) in the app.
 */
fun NavGraphBuilder.mitraPortalScreens(navController: NavController) {
    composable<MitraPortalDestination> {
        val openWeb = rememberWebOpener()
        PortalRoute(
            navigation =
                PortalNavigation(
                    onBack = navController::navigateUp,
                    onOpenAppPage = navController::openPortalPage,
                    onOpenWeb = openWeb,
                    onOpenMainBareng = { code -> navController.navigate(MultiplayerDestination(space = code)) },
                    // Pindah Mitra replaces this portal, so Back still returns to where the portal was opened.
                    onOpenPortal = { code ->
                        navController.navigate(MitraPortalDestination(code)) {
                            popUpTo<MitraPortalDestination> { inclusive = true }
                        }
                    },
                    onOpenRuang = { code -> navController.navigate(RuangDestination(code)) },
                    onOpenNotices = { navController.navigate(NoticesDestination) },
                    onSignedOut = navController::navigateToOnboardingClearingAll,
                ),
        )
    }
    mitraStudentsScreen(navController)
    composable<MitraTeachersDestination> { entry ->
        val route = entry.toRoute<MitraTeachersDestination>()
        TeachersRoute(
            onBack = navController::navigateUp,
            onOpenSettings = {
                navController.navigate(MitraSettingsDestination(route.code, route.family, route.closed))
            },
        )
    }
    mitraClassScreens(navController)
    composable<MitraProgressDestination> { entry ->
        val route = entry.toRoute<MitraProgressDestination>()
        ProgressListRoute(
            onBack = navController::navigateUp,
            onOpenStudent = { userId, planId ->
                navController.navigate(
                    MitraStudentProgressDestination(route.code, userId, route.family, planId, route.closed),
                )
            },
            // The only child of a keluarga: their page takes the place of the list, so Back leaves both.
            onOpenOnlyChild = { userId, planId ->
                navController.navigate(
                    MitraStudentProgressDestination(route.code, userId, route.family, planId, route.closed),
                ) { popUpTo<MitraProgressDestination> { inclusive = true } }
            },
        )
    }
    mitraSettingsScreens(navController)
    mitraPlanScreens(navController)
    mitraContentScreens(navController)
    mitraExamScreens(navController)
    mitraPaperEditorScreens(navController)
    mitraBankScreens(navController)
    composable<MitraStudentProgressDestination> { entry ->
        val route = entry.toRoute<MitraStudentProgressDestination>()
        StudentProgressRoute(
            navigation =
                StudentProgressNavigation(
                    onBack = navController::navigateUp,
                    onOpenPlan = { effect ->
                        val place = PortalPlace(route.code, route.family, manager = true, route.closed)
                        navController.openPlan(place, effect)
                    },
                    onGivePractice = { subject -> navController.openGivePractice(route.code, route.closed, subject) },
                    onOpenAttempt = { attempt, student -> navController.openAttempt(route, attempt, student) },
                ),
        )
    }
    mitraAttemptScreen(navController)
}

/** Siswa/Anak; a keluarga's child card also opens Latihan and Rencana Belajar. */
private fun NavGraphBuilder.mitraStudentsScreen(navController: NavController) {
    composable<MitraStudentsDestination> { entry ->
        val route = entry.toRoute<MitraStudentsDestination>()
        StudentsRoute(
            navigation =
                StudentsNavigation(
                    onBack = navController::navigateUp,
                    onOpenProgress = { userId ->
                        navController.navigate(
                            MitraStudentProgressDestination(route.code, userId, route.family, closed = route.closed),
                        )
                    },
                    onOpenSettings = {
                        navController.navigate(MitraSettingsDestination(route.code, route.family, route.closed))
                    },
                    onOpenPage = { path, manager ->
                        val args =
                            PortalPageArgs(route.code, route.family, manager, PortalPages.fromClosedFlags(route.closed))
                        portalAppPage(path)?.let { navController.openAnyPortalPage(args, it) }
                    },
                ),
        )
    }
}

private fun NavController.openPortalPage(
    args: PortalPageArgs,
    page: PortalAppPage,
) {
    openAnyPortalPage(args, page)
}

/** Opens the app's screen of [page]; false for a page the app does not have. */
internal fun NavController.openAnyPortalPage(
    args: PortalPageArgs,
    page: PortalAppPage,
): Boolean =
    openContentPage(args, page) || openExamPage(args, page) || openBankPage(args, page) || openPeoplePage(args, page)

/** Opens [page] when it is one of the people, settings, or plan pages; false for any other page. */
private fun NavController.openPeoplePage(
    args: PortalPageArgs,
    page: PortalAppPage,
): Boolean {
    val code = args.code
    val closed = args.closed
    when (page) {
        PortalAppPage.Students -> {
            navigate(MitraStudentsDestination(code, args.family, closed))
        }

        PortalAppPage.Teachers -> {
            navigate(MitraTeachersDestination(code, args.family, closed))
        }

        PortalAppPage.Classes -> {
            navigate(MitraClassesDestination(code, args.family, closed))
        }

        PortalAppPage.Progress -> {
            navigate(MitraProgressDestination(code, args.family, args.manager, closed))
        }

        is PortalAppPage.StudentProgress -> {
            navigate(MitraStudentProgressDestination(code, page.userId, args.family, page.planId, closed))
        }

        PortalAppPage.Activity -> {
            navigate(MitraActivityDestination(code, args.family, closed))
        }

        PortalAppPage.Settings -> {
            navigate(MitraSettingsDestination(code, args.family, closed))
        }

        is PortalAppPage.Guide -> {
            navigate(MitraGuideDestination(code, args.family, page.anchor, args.manager, closed))
        }

        PortalAppPage.Plans -> {
            navigate(MitraPlansDestination(code, args.family, args.manager, closed))
        }

        is PortalAppPage.Plan -> {
            navigate(MitraPlanDestination(code, page.id, args.family, args.manager, closed = closed))
        }

        else -> {
            return false
        }
    }
    return true
}

/** Kelas and one class; a link to them in a Mitra without Kelas (`pages.classes`, a keluarga) says so. */
private fun NavGraphBuilder.mitraClassScreens(navController: NavController) {
    composable<MitraClassesDestination> { entry ->
        val route = entry.toRoute<MitraClassesDestination>()
        if (!PortalPages.fromClosedFlags(route.closed).classes) {
            PortalPageClosed(title = stringResource(R.string.portal_nav_classes), onBack = navController::navigateUp)
        } else {
            ClassesRoute(
                onBack = navController::navigateUp,
                onOpenClass = { id ->
                    navController.navigate(MitraClassDestination(route.code, id, route.family, route.closed))
                },
            )
        }
    }
    composable<MitraClassDestination> { entry ->
        val route = entry.toRoute<MitraClassDestination>()
        if (!PortalPages.fromClosedFlags(route.closed).classes) {
            PortalPageClosed(title = stringResource(R.string.portal_nav_classes), onBack = navController::navigateUp)
        } else {
            ClassDetailRoute(
                onBack = navController::navigateUp,
                onOpenProgress = { userId ->
                    navController.navigate(
                        MitraStudentProgressDestination(route.code, userId, route.family, closed = route.closed),
                    )
                },
            )
        }
    }
}

/** The Mitra a page of the portal belongs to, the member's role, and the pages the Mitra does not have. */
private data class PortalPlace(
    val code: String,
    val family: Boolean,
    val manager: Boolean,
    val closed: Int,
)

/** A Rencana Belajar of the app, with the sentence and the filled-in task form it opens with. */
private fun NavController.openPlan(
    place: PortalPlace,
    effect: PortalEffect.OpenPlan,
) = navigate(
    MitraPlanDestination(
        place.code,
        effect.id,
        place.family,
        place.manager,
        effect.notice,
        effect.taskForm?.toArgument(),
        place.closed,
    ),
)

/** Rencana Belajar, one plan, and the quiz of a task with its Pratinjau (T-058 A4-5). */
private fun NavGraphBuilder.mitraPlanScreens(navController: NavController) {
    composable<MitraPlansDestination> { entry ->
        val route = entry.toRoute<MitraPlansDestination>()
        PlansRoute(
            onBack = navController::navigateUp,
            onOpenPlan = { effect ->
                navController.openPlan(PortalPlace(route.code, route.family, route.manager, route.closed), effect)
            },
        )
    }
    composable<MitraPlanDestination> { entry ->
        val route = entry.toRoute<MitraPlanDestination>()
        PlanDetailRoute(
            navigation =
                PlanDetailNavigation(
                    onBack = navController::navigateUp,
                    onOpenPlan = { effect ->
                        val place = PortalPlace(route.code, route.family, route.manager, route.closed)
                        navController.openPlan(place, effect)
                    },
                    onOpenQuiz = { taskId ->
                        navController.navigate(MitraPlanQuizDestination(route.code, route.planId, taskId, route.family))
                    },
                ),
        )
    }
    composable<MitraPlanQuizDestination> { entry ->
        val openWeb = rememberWebOpener()
        val route = entry.toRoute<MitraPlanQuizDestination>()
        val (notice, onNoticeClear) = paperNotice(entry)
        QuizRoute(
            navigation =
                QuizNavigation(
                    onBack = navController::navigateUp,
                    onOpenPreview = {
                        navController.navigate(
                            MitraPlanQuizPreviewDestination(route.code, route.planId, route.taskId, route.family),
                        )
                    },
                    onOpenWeb = { path -> openWeb(portalWebPath(route.code, path)) },
                    onOpenEditor = { paperId, target ->
                        val place = PaperPlace(route.code, paperId, route.family, route.planId, route.taskId)
                        navController.openPaperEditor(place, target)
                    },
                    onOpenBankPick = { paperId ->
                        navController.navigate(MitraBankPickDestination(route.code, paperId = paperId))
                    },
                    onOpenAi = { paperId ->
                        navController.navigate(MitraAiDestination(route.code, route.family, paperId))
                    },
                ),
            notice = notice,
            onNoticeClear = onNoticeClear,
        )
    }
    composable<MitraPlanQuizPreviewDestination> {
        QuizPreviewRoute(onBack = navController::navigateUp)
    }
}

/** Catatan Aktivitas, Pengaturan, and Panduan (T-058 A4-2b). */
private fun NavGraphBuilder.mitraSettingsScreens(navController: NavController) {
    composable<MitraActivityDestination> { entry ->
        if (!PortalPages.fromClosedFlags(entry.toRoute<MitraActivityDestination>().closed).activity) {
            PortalPageClosed(title = stringResource(R.string.portal_nav_activity), onBack = navController::navigateUp)
        } else {
            ActivityRoute(onBack = navController::navigateUp)
        }
    }
    composable<MitraSettingsDestination> { entry ->
        val route = entry.toRoute<MitraSettingsDestination>()
        SettingsRoute(
            navigation =
                SettingsNavigation(
                    onBack = navController::navigateUp,
                    onOpenStudents = {
                        navController.navigate(MitraStudentsDestination(route.code, route.family, route.closed))
                    },
                    onOpenHelp = { navController.navigate(HelpDestination) },
                    onOpenAiKeys = { navController.navigate(AiKeyDestination(route.code)) },
                ),
        )
    }
    composable<MitraGuideDestination> { entry ->
        val openWeb = rememberWebOpener()
        val route = entry.toRoute<MitraGuideDestination>()
        val args = PortalPageArgs(route.code, route.family, route.manager, PortalPages.fromClosedFlags(route.closed))
        GuideRoute(
            navigation =
                GuideNavigation(
                    onBack = navController::navigateUp,
                    // "Buka Latihan", "Buka Try Out", "Buka Temukan Soal": the app's page when it has one (A4-3).
                    onOpenWeb = { path ->
                        val page = portalAppPage(path)
                        if (page != null) {
                            navController.openPortalPage(args, page)
                        } else {
                            openWeb(portalWebPath(route.code, path))
                        }
                    },
                    onOpenHelp = { navController.navigate(HelpDestination) },
                ),
        )
    }
}
