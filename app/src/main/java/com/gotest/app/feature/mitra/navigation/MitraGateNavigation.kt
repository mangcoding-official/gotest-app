package com.gotest.app.feature.mitra.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.feature.auth.navigation.navigateToHomeClearingAuth
import com.gotest.app.feature.mitra.ui.gate.GateChildrenRoute
import com.gotest.app.feature.mitra.ui.gate.GateContactRoute
import com.gotest.app.feature.mitra.ui.gate.GateDetailsNavigation
import com.gotest.app.feature.mitra.ui.gate.GateDetailsRoute
import com.gotest.app.feature.mitra.ui.gate.GateTypesEffect
import com.gotest.app.feature.mitra.ui.gate.GateTypesRoute
import com.gotest.app.navigation.HomeDestination
import com.gotest.app.navigation.MitraGateChildrenDestination
import com.gotest.app.navigation.MitraGateContactDestination
import com.gotest.app.navigation.MitraGateDetailsDestination
import com.gotest.app.navigation.MitraGateTypesDestination
import com.gotest.app.navigation.MitraPortalDestination
import com.gotest.app.navigation.RegisterDestination

/**
 * Gerbang Mitra in the app (owner direction 8 December 2026): Jenis, Akun (Daftar or Masuk with the step ribbon),
 * Data dan paket, and Tambah anak for a keluarga; a kind registered through the team goes to Hubungi tim Gotest.
 */
fun NavGraphBuilder.mitraGateScreens(navController: NavController) {
    composable<MitraGateTypesDestination> {
        GateTypesRoute(
            onEffect = { effect ->
                when (effect) {
                    is GateTypesEffect.Contact -> {
                        navController.navigate(MitraGateContactDestination(effect.type, effect.teamWhatsapp))
                    }

                    is GateTypesEffect.Account -> {
                        navController.navigate(RegisterDestination(gateType = effect.type, gateLabel = effect.label))
                    }

                    is GateTypesEffect.Details -> {
                        navController.navigate(MitraGateDetailsDestination(effect.type))
                    }
                }
            },
            onBack = navController::navigateUp,
        )
    }
    composable<MitraGateDetailsDestination> {
        GateDetailsRoute(
            navigation =
                GateDetailsNavigation(
                    onCreated = { created ->
                        if (created.addsChildren) {
                            navController.navigate(MitraGateChildrenDestination(created.code, created.guest)) {
                                popUpTo<MitraGateDetailsDestination> { inclusive = true }
                            }
                        } else {
                            navController.openNewPortal(created.code)
                        }
                    },
                    onOpenPortal = { code -> navController.navigate(MitraPortalDestination(code)) },
                    onHome = navController::navigateToHomeClearingAuth,
                    onContactTeam = { type -> navController.navigate(MitraGateContactDestination(type)) },
                    onBack = navController::navigateUp,
                ),
        )
    }
    composable<MitraGateChildrenDestination> { entry ->
        val code = entry.toRoute<MitraGateChildrenDestination>().code
        GateChildrenRoute(onDone = { navController.openNewPortal(code) })
    }
    composable<MitraGateContactDestination> {
        GateContactRoute(
            onDone = navController::leaveMitraGate,
            onBack = navController::navigateUp,
        )
    }
}

/**
 * The account goes into the gate's Data dan paket step after Daftar or Masuk with the ribbon: Beranda becomes the
 * root, as after any sign-in, with the step above it.
 */
fun NavController.continueMitraGate(type: String) {
    navigateToHomeClearingAuth()
    navigate(MitraGateDetailsDestination(type, guest = true))
}

/** Batal, or done with Hubungi tim: back to where the gate was opened (Masuk or Daftar). */
fun NavController.leaveMitraGate() {
    if (!popBackStack<MitraGateTypesDestination>(inclusive = true)) navigateUp()
}

/** The new Mitra's Beranda, above Beranda of the app; the gate's steps are left behind. */
private fun NavController.openNewPortal(code: String) {
    navigate(MitraPortalDestination(code)) {
        popUpTo<HomeDestination> { inclusive = false }
        launchSingleTop = true
    }
}
