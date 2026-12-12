package com.gotest.app.feature.auth.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.feature.auth.ui.childlogin.ChildLoginRoute
import com.gotest.app.feature.auth.ui.components.MitraGateActions
import com.gotest.app.feature.auth.ui.components.MitraGateRibbon
import com.gotest.app.feature.auth.ui.consent.GuardianConsentRoute
import com.gotest.app.feature.auth.ui.emailverification.EmailVerificationRoute
import com.gotest.app.feature.auth.ui.forgotpassword.ForgotPasswordRoute
import com.gotest.app.feature.auth.ui.login.LoginRoute
import com.gotest.app.feature.auth.ui.onboarding.OnboardingRoute
import com.gotest.app.feature.auth.ui.phoneregister.PhoneRegisterRoute
import com.gotest.app.feature.auth.ui.register.RegisterRoute
import com.gotest.app.feature.auth.ui.resetpassword.ResetPasswordRoute
import com.gotest.app.feature.home.ui.home.SignInPortalViewModel
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GateProgress
import com.gotest.app.feature.mitra.navigation.continueMitraGate
import com.gotest.app.feature.mitra.navigation.leaveMitraGate
import com.gotest.app.feature.mitra.navigation.openGateStep
import com.gotest.app.feature.mitra.ui.gate.GateProgressViewModel
import com.gotest.app.feature.mitra.ui.gate.GateTypesPanel
import com.gotest.app.navigation.ChildLoginDestination
import com.gotest.app.navigation.DeleteAccountDestination
import com.gotest.app.navigation.EmailVerificationDestination
import com.gotest.app.navigation.ForgotPasswordDestination
import com.gotest.app.navigation.GuardianConsentDestination
import com.gotest.app.navigation.HomeDestination
import com.gotest.app.navigation.LoginDestination
import com.gotest.app.navigation.MitraGateTypesDestination
import com.gotest.app.navigation.OnboardingDestination
import com.gotest.app.navigation.PhoneRegisterDestination
import com.gotest.app.navigation.RegisterDestination
import com.gotest.app.navigation.ResetPasswordDestination

/** Onboarding, Masuk, Daftar and Lupa Password. */
fun NavGraphBuilder.authScreens(navController: NavController) {
    composable<OnboardingDestination> {
        OnboardingRoute(
            onSignIn = { navController.navigate(LoginDestination()) },
            onRegister = { navController.navigate(RegisterDestination()) },
            onParent = { navController.navigate(RegisterDestination(gateType = GateKind.FAMILY)) },
        )
    }
    accountScreens(navController)
    composable<ChildLoginDestination> {
        ChildLoginRoute(
            // A child account has no staff Mitra, so it stays on Beranda.
            onSignInSuccess = navController::navigateToHomeAfterSignIn,
            onOtherSignIn = {
                navController.navigate(LoginDestination()) { popUpTo<ChildLoginDestination> { inclusive = true } }
            },
            onBack = navController::navigateUp,
        )
    }
    composable<ResetPasswordDestination> {
        ResetPasswordRoute(
            onBackToLogin = {
                navController.navigate(LoginDestination()) { popUpTo<ResetPasswordDestination> { inclusive = true } }
            },
        )
    }
    composable<GuardianConsentDestination> {
        GuardianConsentRoute(
            onSignOutSuccess = navController::navigateToOnboardingClearingAll,
            onApprove = navController::navigateToHomeClearingAuth,
            onDeleteAccount = { navController.navigate(DeleteAccountDestination(awaitingConsent = true)) },
        )
    }
    composable<EmailVerificationDestination> {
        EmailVerificationRoute(
            // The Mitra the sign-up link joined opens from Beranda, as the web goes to it (DEC-154, A2a-1).
            onAccountOpen = navController::navigateToHomeClearingAuth,
            onSignOutSuccess = navController::navigateToOnboardingClearingAll,
            onDeleteAccount = { navController.navigate(DeleteAccountDestination(awaitingConsent = true)) },
        )
    }
    composable<ForgotPasswordDestination> {
        ForgotPasswordRoute(onBackToLogin = navController::navigateUp)
    }
}

/** Masuk, Daftar, and "Satu langkah lagi", each also inside the Mitra gate (Akun step). */
private fun NavGraphBuilder.accountScreens(navController: NavController) {
    composable<LoginDestination> { entry ->
        val route = entry.toRoute<LoginDestination>()
        val gate = route.gateType
        val progress = rememberGateStep(gate, route.gateLabel)
        LoginRoute(
            onSignInSuccess = { navController.afterSignIn(gate) },
            onForgotPassword = { navController.navigate(ForgotPasswordDestination) },
            onRegister = {
                navController.navigate(RegisterDestination(gate, route.gateLabel)) {
                    popUpTo<LoginDestination> { inclusive = true }
                }
            },
            onChildSignIn = { navController.navigate(ChildLoginDestination) },
            onPhoneRegister = { phone ->
                navController.navigate(PhoneRegisterDestination(phone, gateType = gate, gateLabel = route.gateLabel))
            },
            onGoogleRegister = { name, email ->
                navController.navigate(
                    PhoneRegisterDestination(email, true, name, gateType = gate, gateLabel = route.gateLabel),
                )
            },
            ribbon = MitraGateRibbon.of(gate, route.gateLabel),
            mitraActions = navController.mitraGateActions(progress::clear),
            onRegisterPartner = {
                navController.navigate(RegisterDestination(partner = true)) {
                    popUpTo<LoginDestination> { inclusive = true }
                }
            },
        )
    }
    composable<RegisterDestination> { entry ->
        val route = entry.toRoute<RegisterDestination>()
        val gate = route.gateType
        val progress = rememberGateStep(gate, route.gateLabel)
        RegisterRoute(
            onRegisterSuccess = { navController.afterSignIn(gate) },
            onSignIn = {
                navController.navigate(LoginDestination(gate, route.gateLabel)) {
                    popUpTo<RegisterDestination> { inclusive = true }
                }
            },
            onBack = navController::navigateUp,
            onPhoneRegister = { phone ->
                navController.navigate(PhoneRegisterDestination(phone, gateType = gate, gateLabel = route.gateLabel))
            },
            onGoogleRegister = { name, email ->
                navController.navigate(
                    PhoneRegisterDestination(email, true, name, gateType = gate, gateLabel = route.gateLabel),
                )
            },
            onAwaitConsent = navController::navigateToConsentClearingAuth,
            mitraActions = navController.mitraGateActions(progress::clear),
            partnerContent =
                if (gate == null) {
                    { GateTypesPanel(onEffect = navController::openGateStep) }
                } else {
                    null
                },
            startPartner = route.partner,
        )
    }
    composable<PhoneRegisterDestination> { entry ->
        val route = entry.toRoute<PhoneRegisterDestination>()
        val gate = route.gateType
        val progress = rememberGateStep(gate, route.gateLabel)
        PhoneRegisterRoute(
            onRegisterSuccess = { navController.afterSignIn(gate) },
            onChangeNumber = navController::navigateUp,
            onAwaitConsent = navController::navigateToConsentClearingAuth,
            onCancelGate = {
                progress.clear()
                navController.leaveMitraGate()
            },
        )
    }
}

/** Beranda after Masuk or Daftar, or the gate's Data dan paket step while a guest was in the Mitra gate. */
private fun NavController.afterSignIn(gateType: String?) {
    if (gateType != null) continueMitraGate(gateType) else navigateToHomeAfterSignIn()
}

/** Beranda, which then opens the newest Mitra portal of a pengelola or pengajar over it (DEC-196). */
private fun NavController.navigateToHomeAfterSignIn() {
    navigateToHomeClearingAuth()
    getBackStackEntry<HomeDestination>().savedStateHandle[SignInPortalViewModel.KEY_PENDING] = true
}

/**
 * The gate step of Masuk or Daftar with the ribbon, kept on this phone so closing the app or an email check that did
 * not go through does not lose it (Beranda offers to go on after signing in).
 */
@Composable
private fun rememberGateStep(
    gateType: String?,
    gateLabel: String,
    progress: GateProgressViewModel = hiltViewModel(),
): GateProgressViewModel {
    LaunchedEffect(gateType, gateLabel) {
        gateType?.let { progress.save(GateProgress(it, gateLabel, guest = true)) }
    }
    return progress
}

/**
 * "Daftar sebagai orang tua", "Untuk sekolah, bimbel, atau guru", and Batal on the step ribbon, which also forgets the
 * kept step ([onForget]).
 */
private fun NavController.mitraGateActions(onForget: () -> Unit): MitraGateActions =
    MitraGateActions(
        onParent = { navigate(RegisterDestination(gateType = GateKind.FAMILY)) },
        onInstitution = { navigate(MitraGateTypesDestination) },
        onCancel = {
            onForget()
            leaveMitraGate()
        },
    )

/**
 * After sign-in Home becomes the root, so Back leaves the app instead of returning to auth. The whole
 * stack goes, also when Masuk was opened by a 401 without Onboarding below it (T-018).
 */
fun NavController.navigateToHomeClearingAuth() {
    navigate(HomeDestination) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

/** An under-age account waits for the parent there, with nothing behind it (Aturan 2.15). */
fun NavController.navigateToConsentClearingAuth() {
    navigate(GuardianConsentDestination) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

/** Sign-out and account deletion return to Onboarding with an empty back stack. */
fun NavController.navigateToOnboardingClearingAll() {
    navigate(OnboardingDestination) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
