package com.gotest.app.feature.mitra.navigation

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.R
import com.gotest.app.core.web.rememberWebOpener
import com.gotest.app.feature.mitra.domain.PortalAppPage
import com.gotest.app.feature.mitra.domain.portalWebPath
import com.gotest.app.feature.mitra.ui.PortalPageArgs
import com.gotest.app.feature.mitra.ui.PortalPageClosed
import com.gotest.app.feature.mitra.ui.discover.DiscoverNavigation
import com.gotest.app.feature.mitra.ui.discover.DiscoverRoute
import com.gotest.app.feature.mitra.ui.practice.PracticeDetailRoute
import com.gotest.app.feature.mitra.ui.practice.PracticeNavigation
import com.gotest.app.feature.mitra.ui.practice.PracticeRoute
import com.gotest.app.feature.mitra.ui.sessions.SessionDetailRoute
import com.gotest.app.feature.mitra.ui.sessions.SessionsNavigation
import com.gotest.app.feature.mitra.ui.sessions.SessionsRoute
import com.gotest.app.feature.ruang.domain.PortalPages
import com.gotest.app.navigation.MitraDiscoverDestination
import com.gotest.app.navigation.MitraDiscoverPackageDestination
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
 * its community actions, and its statistics open the app's screens (T-059).
 */
fun NavGraphBuilder.mitraContentScreens(navController: NavController) {
    mitraSessionScreens(navController)
    mitraPracticeScreens(navController)
    familyDiscoverPackageScreen(navController)
    composable<MitraDiscoverDestination> { entry ->
        val route = entry.toRoute<MitraDiscoverDestination>()
        val args = PortalPageArgs(route.code, route.family, route.manager, PortalPages.fromClosedFlags(route.closed))
        DiscoverRoute(
            navigation =
                DiscoverNavigation(
                    onBack = navController::navigateUp,
                    onOpenPlan = { effect ->
                        navController.navigate(
                            MitraPlanDestination(
                                route.code,
                                effect.id,
                                route.family,
                                route.manager,
                                effect.notice,
                                closed = route.closed,
                            ),
                        )
                    },
                    onOpenPlans = {
                        navController.navigate(
                            MitraPlansDestination(args.code, args.family, args.manager, closed = args.closed),
                        )
                    },
                    onSchedule = { id ->
                        navController.navigate(
                            MitraSessionsDestination(
                                args.code,
                                args.family,
                                args.manager,
                                schedule = id,
                                closed = args.closed,
                            ),
                        )
                    },
                    onOpenSettings = {
                        navController.navigate(MitraSettingsDestination(route.code, route.family, route.closed))
                    },
                    onOpenPackage = { id ->
                        navController.navigate(
                            MitraDiscoverPackageDestination(route.code, id, route.manager, route.closed),
                        )
                    },
                ),
        )
    }
}

/** Try Out sekolah and one Try Out; a link to them in a Mitra without Try Out sekolah (`pages.sessions`) says so. */
private fun NavGraphBuilder.mitraSessionScreens(navController: NavController) {
    composable<MitraSessionsDestination> { entry ->
        val openWeb = rememberWebOpener()
        val route = entry.toRoute<MitraSessionsDestination>()
        if (!PortalPages.fromClosedFlags(route.closed).sessions) {
            PortalPageClosed(title = stringResource(R.string.portal_nav_sessions), onBack = navController::navigateUp)
        } else {
            val args =
                PortalPageArgs(route.code, route.family, route.manager, PortalPages.fromClosedFlags(route.closed))
            val (notice, onNoticeClear) = paperNotice(entry)
            SessionsRoute(
                notice = notice,
                onNoticeClear = onNoticeClear,
                navigation =
                    SessionsNavigation(
                        onBack = navController::navigateUp,
                        onOpenSession = { id ->
                            navController.navigate(MitraSessionDestination(route.code, id, route.family, route.closed))
                        },
                        // Susun Try Out, Ubah, Buat Salinan, Statistik, and Komunitas: the app's screens (T-059).
                        onOpenWeb = { path -> navController.openPortalPath(args, path, openWeb) },
                        onOpenSettings = {
                            navController.navigate(MitraSettingsDestination(route.code, route.family, route.closed))
                        },
                    ),
            )
        }
    }
    composable<MitraSessionDestination> { entry ->
        val route = entry.toRoute<MitraSessionDestination>()
        if (!PortalPages.fromClosedFlags(route.closed).sessions) {
            PortalPageClosed(title = stringResource(R.string.portal_nav_sessions), onBack = navController::navigateUp)
        } else {
            SessionDetailRoute(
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

/** Latihan sekolah and one Latihan. */
private fun NavGraphBuilder.mitraPracticeScreens(navController: NavController) {
    composable<MitraPracticeDestination> { entry ->
        val openWeb = rememberWebOpener()
        val route = entry.toRoute<MitraPracticeDestination>()
        val args = PortalPageArgs(route.code, route.family, route.manager, PortalPages.fromClosedFlags(route.closed))
        PracticeRoute(
            navigation =
                PracticeNavigation(
                    onBack = navController::navigateUp,
                    onOpenPackage = { id ->
                        navController.navigate(
                            MitraPracticePackageDestination(route.code, id, route.family, route.manager, route.closed),
                        )
                    },
                    onOpenWeb = { path -> navController.openPortalPath(args, path, openWeb) },
                    onOpenSettings = {
                        navController.navigate(MitraSettingsDestination(route.code, route.family, route.closed))
                    },
                ),
        )
    }
    composable<MitraPracticePackageDestination> { entry ->
        val openWeb = rememberWebOpener()
        val route = entry.toRoute<MitraPracticePackageDestination>()
        val args = PortalPageArgs(route.code, route.family, route.manager, PortalPages.fromClosedFlags(route.closed))
        val (notice, onNoticeClear) = paperNotice(entry)
        PracticeDetailRoute(
            notice = notice,
            onNoticeClear = onNoticeClear,
            onBack = navController::navigateUp,
            onCopy = { id ->
                val copy = MitraPracticeDestination(route.code, route.family, route.manager, id, route.closed)
                navController.navigate(copy)
            },
            onOpenWeb = { path -> navController.openPortalPath(args, path, openWeb) },
            onOpenProgress = { userId ->
                navController.navigate(
                    MitraStudentProgressDestination(route.code, userId, route.family, closed = route.closed),
                )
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
            navigate(MitraSessionsDestination(code, args.family, args.manager, closed = args.closed))
        }

        is PortalAppPage.Session -> {
            navigate(MitraSessionDestination(code, page.id, args.family, args.closed))
        }

        PortalAppPage.Practice -> {
            navigate(MitraPracticeDestination(code, args.family, args.manager, closed = args.closed))
        }

        is PortalAppPage.PracticePackage -> {
            navigate(MitraPracticePackageDestination(code, page.id, args.family, args.manager, args.closed))
        }

        PortalAppPage.Discover -> {
            navigate(MitraDiscoverDestination(code, args.family, args.manager, args.closed))
        }

        else -> {
            return false
        }
    }
    return true
}
