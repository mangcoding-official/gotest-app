package com.gotest.app.feature.mitra.navigation

import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.R
import com.gotest.app.feature.home.navigation.webAddress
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
import com.gotest.app.feature.mitra.ui.progress.StudentProgressRoute
import com.gotest.app.feature.mitra.ui.settings.ActivityRoute
import com.gotest.app.feature.mitra.ui.settings.GuideNavigation
import com.gotest.app.feature.mitra.ui.settings.GuideRoute
import com.gotest.app.feature.mitra.ui.settings.SettingsNavigation
import com.gotest.app.feature.mitra.ui.settings.SettingsRoute
import com.gotest.app.feature.mitra.ui.students.StudentsNavigation
import com.gotest.app.feature.mitra.ui.students.StudentsRoute
import com.gotest.app.feature.mitra.ui.teachers.TeachersRoute
import com.gotest.app.navigation.HelpDestination
import com.gotest.app.navigation.MitraActivityDestination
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
import com.gotest.app.navigation.RuangDestination

/**
 * The Mitra portal (T-058): Beranda, Siswa/Anak, Pengajar, Kelas, Rencana Belajar, Progres, Perkembangan, Catatan
 * Aktivitas, Pengaturan, Panduan, Try Out, Latihan, Temukan Soal, and Ujian in the app; the Bank Soal and the question
 * editor of Ujian open on gotest.id.
 */
fun NavGraphBuilder.mitraPortalScreens(navController: NavController) {
    composable<MitraPortalDestination> {
        val uriHandler = LocalUriHandler.current
        PortalRoute(
            navigation =
                PortalNavigation(
                    onBack = navController::navigateUp,
                    onOpenAppPage = navController::openPortalPage,
                    onOpenWeb = { href -> uriHandler.openUri(webAddress(href)) },
                    onOpenMainBareng = { code -> navController.navigate(MultiplayerDestination(space = code)) },
                    // Pindah Mitra replaces this portal, so Back still returns to where the portal was opened.
                    onOpenPortal = { code ->
                        navController.navigate(MitraPortalDestination(code)) {
                            popUpTo<MitraPortalDestination> { inclusive = true }
                        }
                    },
                    onOpenRuang = { code -> navController.navigate(RuangDestination(code)) },
                ),
        )
    }
    composable<MitraStudentsDestination> { entry ->
        val route = entry.toRoute<MitraStudentsDestination>()
        StudentsRoute(
            navigation =
                StudentsNavigation(
                    onBack = navController::navigateUp,
                    onOpenProgress = { userId ->
                        navController.navigate(MitraStudentProgressDestination(route.code, userId, route.family))
                    },
                ),
        )
    }
    composable<MitraTeachersDestination> {
        TeachersRoute(onBack = navController::navigateUp)
    }
    mitraClassScreens(navController)
    composable<MitraProgressDestination> { entry ->
        val route = entry.toRoute<MitraProgressDestination>()
        ProgressListRoute(
            onBack = navController::navigateUp,
            onOpenStudent = { userId, planId ->
                navController.navigate(MitraStudentProgressDestination(route.code, userId, route.family, planId))
            },
        )
    }
    mitraSettingsScreens(navController)
    mitraPlanScreens(navController)
    mitraContentScreens(navController)
    mitraExamScreens(navController)
    mitraPaperEditorScreens(navController)
    composable<MitraStudentProgressDestination> { entry ->
        val route = entry.toRoute<MitraStudentProgressDestination>()
        StudentProgressRoute(
            onBack = navController::navigateUp,
            onOpenPlan = { effect -> navController.openPlan(route.code, route.family, manager = true, effect) },
        )
    }
}

private fun NavController.openPortalPage(
    args: PortalPageArgs,
    page: PortalAppPage,
) {
    if (openContentPage(args, page) || openExamPage(args, page)) return
    val code = args.code
    when (page) {
        PortalAppPage.Students -> navigate(MitraStudentsDestination(code, args.family))
        PortalAppPage.Teachers -> navigate(MitraTeachersDestination(code, args.family))
        PortalAppPage.Classes -> navigate(MitraClassesDestination(code, args.family))
        PortalAppPage.Progress -> navigate(MitraProgressDestination(code, args.family, args.manager))
        is PortalAppPage.StudentProgress -> navigate(MitraStudentProgressDestination(code, page.userId, args.family))
        PortalAppPage.Activity -> navigate(MitraActivityDestination(code, args.family))
        PortalAppPage.Settings -> navigate(MitraSettingsDestination(code, args.family))
        is PortalAppPage.Guide -> navigate(MitraGuideDestination(code, args.family, page.anchor, args.manager))
        PortalAppPage.Plans -> navigate(MitraPlansDestination(code, args.family, args.manager))
        is PortalAppPage.Plan -> navigate(MitraPlanDestination(code, page.id, args.family, args.manager))
        else -> Unit
    }
}

/** Kelas and one class; a Mitra Keluarga has no Kelas (Ardy, 8 December). */
private fun NavGraphBuilder.mitraClassScreens(navController: NavController) {
    composable<MitraClassesDestination> { entry ->
        val route = entry.toRoute<MitraClassesDestination>()
        if (route.family) {
            PortalPageClosed(title = stringResource(R.string.portal_nav_classes), onBack = navController::navigateUp)
        } else {
            ClassesRoute(
                onBack = navController::navigateUp,
                onOpenClass = { id -> navController.navigate(MitraClassDestination(route.code, id, route.family)) },
            )
        }
    }
    composable<MitraClassDestination> { entry ->
        val route = entry.toRoute<MitraClassDestination>()
        if (route.family) {
            PortalPageClosed(title = stringResource(R.string.portal_nav_classes), onBack = navController::navigateUp)
        } else {
            ClassDetailRoute(
                onBack = navController::navigateUp,
                onOpenProgress = { userId ->
                    navController.navigate(MitraStudentProgressDestination(route.code, userId, route.family))
                },
            )
        }
    }
}

/** A Rencana Belajar of the app, with the sentence and the filled-in task form it opens with. */
private fun NavController.openPlan(
    code: String,
    family: Boolean,
    manager: Boolean,
    effect: PortalEffect.OpenPlan,
) = navigate(
    MitraPlanDestination(code, effect.id, family, manager, effect.notice, effect.taskForm?.toArgument()),
)

/** Rencana Belajar, one plan, and the quiz of a task with its Pratinjau (T-058 A4-5). */
private fun NavGraphBuilder.mitraPlanScreens(navController: NavController) {
    composable<MitraPlansDestination> { entry ->
        val route = entry.toRoute<MitraPlansDestination>()
        PlansRoute(
            onBack = navController::navigateUp,
            onOpenPlan = { effect -> navController.openPlan(route.code, route.family, route.manager, effect) },
        )
    }
    composable<MitraPlanDestination> { entry ->
        val route = entry.toRoute<MitraPlanDestination>()
        PlanDetailRoute(
            navigation =
                PlanDetailNavigation(
                    onBack = navController::navigateUp,
                    onOpenPlan = { effect -> navController.openPlan(route.code, route.family, route.manager, effect) },
                    onOpenQuiz = { taskId ->
                        navController.navigate(MitraPlanQuizDestination(route.code, route.planId, taskId, route.family))
                    },
                ),
        )
    }
    composable<MitraPlanQuizDestination> { entry ->
        val uriHandler = LocalUriHandler.current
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
                    onOpenWeb = { path -> uriHandler.openUri(webAddress(portalWebPath(route.code, path))) },
                    onOpenEditor = { paperId, target ->
                        val place = PaperPlace(route.code, paperId, route.family, route.planId, route.taskId)
                        navController.openPaperEditor(place, target)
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
        if (entry.toRoute<MitraActivityDestination>().family) {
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
                    onOpenStudents = { navController.navigate(MitraStudentsDestination(route.code, route.family)) },
                    onOpenHelp = { navController.navigate(HelpDestination) },
                ),
        )
    }
    composable<MitraGuideDestination> { entry ->
        val uriHandler = LocalUriHandler.current
        val route = entry.toRoute<MitraGuideDestination>()
        val args = PortalPageArgs(route.code, route.family, route.manager)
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
                            uriHandler.openUri(webAddress(portalWebPath(route.code, path)))
                        }
                    },
                    onOpenHelp = { navController.navigate(HelpDestination) },
                ),
        )
    }
}
