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
import com.gotest.app.feature.mitra.ui.PortalRoute
import com.gotest.app.feature.mitra.ui.classes.ClassDetailRoute
import com.gotest.app.feature.mitra.ui.classes.ClassesRoute
import com.gotest.app.feature.mitra.ui.students.StudentsNavigation
import com.gotest.app.feature.mitra.ui.students.StudentsRoute
import com.gotest.app.feature.mitra.ui.teachers.TeachersRoute
import com.gotest.app.navigation.MitraClassDestination
import com.gotest.app.navigation.MitraClassesDestination
import com.gotest.app.navigation.MitraPortalDestination
import com.gotest.app.navigation.MitraStudentsDestination
import com.gotest.app.navigation.MitraTeachersDestination
import com.gotest.app.navigation.MultiplayerDestination
import com.gotest.app.navigation.RuangDestination

/**
 * The Mitra portal (T-058): Beranda, Siswa/Anak, Pengajar, and Kelas in the app; its other pages open on gotest.id
 * for now.
 */
fun NavGraphBuilder.mitraPortalScreens(navController: NavController) {
    composable<MitraPortalDestination> {
        val uriHandler = LocalUriHandler.current
        PortalRoute(
            navigation =
                PortalNavigation(
                    onBack = navController::navigateUp,
                    onOpenAppPage = { code, family, page -> navController.openPortalPage(code, family, page) },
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
        val uriHandler = LocalUriHandler.current
        val code = entry.toRoute<MitraStudentsDestination>().code
        StudentsRoute(
            navigation =
                StudentsNavigation(
                    onBack = navController::navigateUp,
                    onOpenWeb = { path -> uriHandler.openUri(webAddress(portalWebPath(code, path))) },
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
        val uriHandler = LocalUriHandler.current
        val code = entry.toRoute<MitraClassDestination>().code
        ClassDetailRoute(
            onBack = navController::navigateUp,
            onOpenWeb = { path -> uriHandler.openUri(webAddress(portalWebPath(code, path))) },
        )
    }
}

private fun NavController.openPortalPage(
    code: String,
    family: Boolean,
    page: PortalAppPage,
) {
    when (page) {
        PortalAppPage.Students -> navigate(MitraStudentsDestination(code, family))
        PortalAppPage.Teachers -> navigate(MitraTeachersDestination(code, family))
        PortalAppPage.Classes -> navigate(MitraClassesDestination(code, family))
    }
}
