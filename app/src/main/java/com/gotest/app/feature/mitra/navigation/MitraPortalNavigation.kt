package com.gotest.app.feature.mitra.navigation

import androidx.compose.ui.platform.LocalUriHandler
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.feature.home.navigation.webAddress
import com.gotest.app.feature.mitra.domain.PortalAppPage
import com.gotest.app.feature.mitra.domain.portalWebPath
import com.gotest.app.feature.mitra.ui.PortalNavigation
import com.gotest.app.feature.mitra.ui.PortalPageArgs
import com.gotest.app.feature.mitra.ui.PortalRoute
import com.gotest.app.feature.mitra.ui.classes.ClassDetailRoute
import com.gotest.app.feature.mitra.ui.classes.ClassesRoute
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
import com.gotest.app.navigation.MitraPortalDestination
import com.gotest.app.navigation.MitraProgressDestination
import com.gotest.app.navigation.MitraSettingsDestination
import com.gotest.app.navigation.MitraStudentProgressDestination
import com.gotest.app.navigation.MitraStudentsDestination
import com.gotest.app.navigation.MitraTeachersDestination
import com.gotest.app.navigation.MultiplayerDestination
import com.gotest.app.navigation.RuangDestination

/**
 * The Mitra portal (T-058): Beranda, Siswa/Anak, Pengajar, Kelas, Progres, Perkembangan, Catatan Aktivitas,
 * Pengaturan, and Panduan in the app; its other pages open on gotest.id.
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
    composable<MitraClassesDestination> { entry ->
        val route = entry.toRoute<MitraClassesDestination>()
        ClassesRoute(
            onBack = navController::navigateUp,
            onOpenClass = { id -> navController.navigate(MitraClassDestination(route.code, id, route.family)) },
        )
    }
    composable<MitraClassDestination> { entry ->
        val route = entry.toRoute<MitraClassDestination>()
        ClassDetailRoute(
            onBack = navController::navigateUp,
            onOpenProgress = { userId ->
                navController.navigate(MitraStudentProgressDestination(route.code, userId, route.family))
            },
        )
    }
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
    composable<MitraStudentProgressDestination> { entry ->
        val uriHandler = LocalUriHandler.current
        val code = entry.toRoute<MitraStudentProgressDestination>().code
        StudentProgressRoute(
            onBack = navController::navigateUp,
            onOpenWeb = { path -> uriHandler.openUri(webAddress(portalWebPath(code, path))) },
        )
    }
}

private fun NavController.openPortalPage(
    args: PortalPageArgs,
    page: PortalAppPage,
) {
    val code = args.code
    when (page) {
        PortalAppPage.Students -> navigate(MitraStudentsDestination(code, args.family))
        PortalAppPage.Teachers -> navigate(MitraTeachersDestination(code, args.family))
        PortalAppPage.Classes -> navigate(MitraClassesDestination(code, args.family))
        PortalAppPage.Progress -> navigate(MitraProgressDestination(code, args.family, args.manager))
        is PortalAppPage.StudentProgress -> navigate(MitraStudentProgressDestination(code, page.userId, args.family))
        PortalAppPage.Activity -> navigate(MitraActivityDestination(code, args.family))
        PortalAppPage.Settings -> navigate(MitraSettingsDestination(code, args.family))
        is PortalAppPage.Guide -> navigate(MitraGuideDestination(code, args.family, page.anchor, args.neverHadPlan))
    }
}

/** Catatan Aktivitas, Pengaturan, and Panduan (T-058 A4-2b). */
private fun NavGraphBuilder.mitraSettingsScreens(navController: NavController) {
    composable<MitraActivityDestination> {
        ActivityRoute(onBack = navController::navigateUp)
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
        val code = entry.toRoute<MitraGuideDestination>().code
        GuideRoute(
            navigation =
                GuideNavigation(
                    onBack = navController::navigateUp,
                    onOpenWeb = { path -> uriHandler.openUri(webAddress(portalWebPath(code, path))) },
                    onOpenHelp = { navController.navigate(HelpDestination) },
                ),
        )
    }
}
