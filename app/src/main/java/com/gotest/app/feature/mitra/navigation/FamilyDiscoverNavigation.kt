package com.gotest.app.feature.mitra.navigation

import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.feature.mitra.ui.discover.DiscoverPackageNavigation
import com.gotest.app.feature.mitra.ui.discover.DiscoverPackageRoute
import com.gotest.app.feature.mitra.ui.discover.DiscoverViewModel
import com.gotest.app.navigation.MitraDiscoverDestination
import com.gotest.app.navigation.MitraDiscoverPackageDestination
import com.gotest.app.navigation.MitraPlanDestination
import com.gotest.app.navigation.MitraSettingsDestination

/**
 * One package of Temukan Soal of a keluarga (T-071 D6). It is only opened from the list and shares the list's view
 * model, which knows the package and the plans.
 */
internal fun NavGraphBuilder.familyDiscoverPackageScreen(navController: NavController) {
    composable<MitraDiscoverPackageDestination> { entry ->
        val route = entry.toRoute<MitraDiscoverPackageDestination>()
        val list = remember(entry) { navController.getBackStackEntry<MitraDiscoverDestination>() }
        DiscoverPackageRoute(
            viewModel = hiltViewModel<DiscoverViewModel>(list),
            navigation =
                DiscoverPackageNavigation(
                    onBack = navController::navigateUp,
                    onOpenPlan = { effect ->
                        navController.navigate(
                            MitraPlanDestination(
                                code = route.code,
                                planId = effect.id,
                                family = true,
                                manager = route.manager,
                                notice = effect.notice,
                                closed = route.closed,
                            ),
                        )
                    },
                    onOpenSettings = {
                        navController.navigate(MitraSettingsDestination(route.code, true, route.closed))
                    },
                ),
        )
    }
}
