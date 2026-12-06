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
import com.gotest.app.feature.mitra.ui.discover.DiscoverNavigation
import com.gotest.app.feature.mitra.ui.discover.DiscoverRoute
import com.gotest.app.feature.mitra.ui.practice.PracticeDetailRoute
import com.gotest.app.feature.mitra.ui.practice.PracticeNavigation
import com.gotest.app.feature.mitra.ui.practice.PracticeRoute
import com.gotest.app.feature.mitra.ui.sessions.SessionDetailRoute
import com.gotest.app.feature.mitra.ui.sessions.SessionsNavigation
import com.gotest.app.feature.mitra.ui.sessions.SessionsRoute
import com.gotest.app.navigation.MitraDiscoverDestination
import com.gotest.app.navigation.MitraPlanDestination
import com.gotest.app.navigation.MitraPlansDestination
import com.gotest.app.navigation.MitraPracticeDestination
import com.gotest.app.navigation.MitraPracticePackageDestination
import com.gotest.app.navigation.MitraSessionDestination
import com.gotest.app.navigation.MitraSessionsDestination
import com.gotest.app.navigation.MitraSettingsDestination
import com.gotest.app.navigation.MitraStudentProgressDestination

/**
 * Try Out sekolah, Latihan sekolah, and Temukan Soal of the portal (T-058 A4-3). Building a package from the Bank Soal,
 * its community actions, and its statistics stay on gotest.id.
 */
fun NavGraphBuilder.mitraContentScreens(navController: NavController) {
    composable<MitraSessionsDestination> { entry ->
        val uriHandler = LocalUriHandler.current
        val route = entry.toRoute<MitraSessionsDestination>()
        SessionsRoute(
            navigation =
                SessionsNavigation(
                    onBack = navController::navigateUp,
                    onOpenSession = { id ->
                        navController.navigate(MitraSessionDestination(route.code, id, route.family))
                    },
                    onOpenWeb = { path -> uriHandler.openUri(webAddress(portalWebPath(route.code, path))) },
                    onOpenSettings = { navController.navigate(MitraSettingsDestination(route.code, route.family)) },
                ),
        )
    }
    composable<MitraSessionDestination> { entry ->
        val route = entry.toRoute<MitraSessionDestination>()
        SessionDetailRoute(
            onBack = navController::navigateUp,
            onOpenProgress = { userId ->
                navController.navigate(MitraStudentProgressDestination(route.code, userId, route.family))
            },
        )
    }
    mitraPracticeScreens(navController)
    composable<MitraDiscoverDestination> { entry ->
        val route = entry.toRoute<MitraDiscoverDestination>()
        val args = PortalPageArgs(route.code, route.family, route.manager)
        DiscoverRoute(
            navigation =
                DiscoverNavigation(
                    onBack = navController::navigateUp,
                    onOpenPlan = { effect ->
                        navController.navigate(
                            MitraPlanDestination(route.code, effect.id, route.family, route.manager, effect.notice),
                        )
                    },
                    onOpenPlans = {
                        navController.navigate(MitraPlansDestination(args.code, args.family, args.manager))
                    },
                    onSchedule = { id ->
                        navController.navigate(
                            MitraSessionsDestination(args.code, args.family, args.manager, schedule = id),
                        )
                    },
                    onOpenSettings = { navController.navigate(MitraSettingsDestination(route.code, route.family)) },
                ),
        )
    }
}

/** Latihan sekolah and one Latihan. */
private fun NavGraphBuilder.mitraPracticeScreens(navController: NavController) {
    composable<MitraPracticeDestination> { entry ->
        val uriHandler = LocalUriHandler.current
        val route = entry.toRoute<MitraPracticeDestination>()
        PracticeRoute(
            navigation =
                PracticeNavigation(
                    onBack = navController::navigateUp,
                    onOpenPackage = { id ->
                        navController.navigate(
                            MitraPracticePackageDestination(route.code, id, route.family, route.manager),
                        )
                    },
                    onOpenWeb = { path -> uriHandler.openUri(webAddress(portalWebPath(route.code, path))) },
                    onOpenSettings = { navController.navigate(MitraSettingsDestination(route.code, route.family)) },
                ),
        )
    }
    composable<MitraPracticePackageDestination> { entry ->
        val uriHandler = LocalUriHandler.current
        val route = entry.toRoute<MitraPracticePackageDestination>()
        PracticeDetailRoute(
            onBack = navController::navigateUp,
            onCopy = { id ->
                navController.navigate(MitraPracticeDestination(route.code, route.family, route.manager, copyFrom = id))
            },
            onOpenWeb = { path -> uriHandler.openUri(webAddress(portalWebPath(route.code, path))) },
            onOpenProgress = { userId ->
                navController.navigate(MitraStudentProgressDestination(route.code, userId, route.family))
            },
        )
    }
}

/** Opens [page] when it is one of Try Out, Latihan, or Temukan Soal; false for any other page. */
internal fun NavController.openContentPage(
    args: PortalPageArgs,
    page: PortalAppPage,
): Boolean {
    val code = args.code
    when (page) {
        PortalAppPage.Sessions -> {
            navigate(MitraSessionsDestination(code, args.family, args.manager))
        }

        is PortalAppPage.Session -> {
            navigate(MitraSessionDestination(code, page.id, args.family))
        }

        PortalAppPage.Practice -> {
            navigate(MitraPracticeDestination(code, args.family, args.manager))
        }

        is PortalAppPage.PracticePackage -> {
            navigate(MitraPracticePackageDestination(code, page.id, args.family, args.manager))
        }

        PortalAppPage.Discover -> {
            navigate(MitraDiscoverDestination(code, args.family, args.manager))
        }

        else -> {
            return false
        }
    }
    return true
}
