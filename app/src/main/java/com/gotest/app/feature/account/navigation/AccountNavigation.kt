package com.gotest.app.feature.account.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.gotest.app.core.config.AppFeatures
import com.gotest.app.feature.account.ui.changepassword.ChangePasswordRoute
import com.gotest.app.feature.account.ui.components.AccountNotice
import com.gotest.app.feature.account.ui.components.AdultOnly
import com.gotest.app.feature.account.ui.deleteaccount.DeleteAccountRoute
import com.gotest.app.feature.account.ui.downloaddata.DownloadDataRoute
import com.gotest.app.feature.account.ui.editprofile.EditProfileRoute
import com.gotest.app.feature.account.ui.mainlevel.MainLevelRoute
import com.gotest.app.feature.account.ui.personaldata.PersonalDataRoute
import com.gotest.app.feature.account.ui.phone.AccountPhoneRoute
import com.gotest.app.feature.account.ui.profile.ProfileNavigation
import com.gotest.app.feature.account.ui.profile.ProfileRoute
import com.gotest.app.feature.account.ui.sessions.ActiveSessionsRoute
import com.gotest.app.feature.account.ui.settings.SettingsNavigation
import com.gotest.app.feature.account.ui.settings.SettingsRoute
import com.gotest.app.feature.account.ui.subscription.SubscriptionRoute
import com.gotest.app.feature.auth.navigation.navigateToOnboardingClearingAll
import com.gotest.app.feature.support.ui.SupportRoute
import com.gotest.app.feature.support.ui.SupportTopicRoute
import com.gotest.app.navigation.AccountPhoneDestination
import com.gotest.app.navigation.ActiveSessionsDestination
import com.gotest.app.navigation.AiKeyDestination
import com.gotest.app.navigation.ChangePasswordDestination
import com.gotest.app.navigation.DeleteAccountDestination
import com.gotest.app.navigation.DownloadAccountDataDestination
import com.gotest.app.navigation.EditProfileDestination
import com.gotest.app.navigation.HelpDestination
import com.gotest.app.navigation.HelpTopicDestination
import com.gotest.app.navigation.JoinWithCodeDestination
import com.gotest.app.navigation.MainLevelDestination
import com.gotest.app.navigation.MitraPortalDestination
import com.gotest.app.navigation.PersonalDataDestination
import com.gotest.app.navigation.ProfileDestination
import com.gotest.app.navigation.RuangDestination
import com.gotest.app.navigation.SettingsDestination
import com.gotest.app.navigation.SubscriptionDestination
import com.gotest.app.navigation.UpgradePlanDestination

/** SavedStateHandle key on the previous back-stack entry carrying an [AccountNotice] name. */
private const val ACCOUNT_NOTICE_KEY = "account_notice"

/** The same, carrying a server's own message. */
private const val ACCOUNT_TEXT_KEY = "account_notice_text"

/**
 * Profil (tab root) plus Edit Informasi Akun, Ganti Password, Hapus Akun, Pengaturan (with
 * Jenjang Utama, Data Pribadi and Unduh Data Akun), Langganan, Bantuan & Support and
 * Bantuan / Detail Topik.
 */
fun NavGraphBuilder.accountScreens(navController: NavController) {
    profileScreen(navController)
    // A child account may not open these screens, whatever leads there (Aturan 11.30, T-018 review 2).
    composable<EditProfileDestination> {
        AdultOnly(onChildAccount = navController::navigateUp) {
            EditProfileRoute(
                onBack = navController::navigateUp,
                onSaveSuccess = navController::navigateUpWithText,
            )
        }
    }
    composable<ChangePasswordDestination> {
        AdultOnly(onChildAccount = navController::navigateUp) {
            ChangePasswordRoute(
                onBack = navController::navigateUp,
                onChangeSuccess = { navController.navigateUpWithNotice(AccountNotice.PasswordChanged) },
            )
        }
    }
    composable<AccountPhoneDestination> {
        AdultOnly(onChildAccount = navController::navigateUp) {
            AccountPhoneRoute(onBack = navController::navigateUp)
        }
    }
    composable<ActiveSessionsDestination> {
        AdultOnly(onChildAccount = navController::navigateUp) {
            ActiveSessionsRoute(onBack = navController::navigateUp)
        }
    }
    composable<DeleteAccountDestination> { entry ->
        val deleteAccount =
            @Composable {
                DeleteAccountRoute(
                    onBack = navController::navigateUp,
                    onDeleteSuccess = navController::navigateToOnboardingClearingAll,
                )
            }
        // From the parental-approval page /akun answers 403, so AdultOnly is not asked (A2e review ulang 2).
        if (entry.toRoute<DeleteAccountDestination>().awaitingConsent) {
            deleteAccount()
        } else {
            AdultOnly(onChildAccount = navController::navigateUp) { deleteAccount() }
        }
    }
    if (AppFeatures.ACCOUNT_SETTINGS) settingsScreens(navController)
    if (AppFeatures.PAYMENTS) {
        composable<SubscriptionDestination> {
            SubscriptionRoute(
                onBack = navController::navigateUp,
                onUpgrade = { navController.navigate(UpgradePlanDestination) },
            )
        }
    }
    composable<HelpDestination> {
        SupportRoute(
            onBack = navController::navigateUp,
            onOpenTopic = { topicId -> navController.navigate(HelpTopicDestination(topicId)) },
        )
    }
    composable<HelpTopicDestination> {
        SupportTopicRoute(onBack = navController::navigateUp)
    }
}

/** Profil, the tab root, with its menu rows (Mitra spaces and "Gabung ke kelas" since T-026 A2b). */
private fun NavGraphBuilder.profileScreen(navController: NavController) {
    composable<ProfileDestination> { entry ->
        ProfileRoute(
            navigation =
                ProfileNavigation(
                    onOpenSettings =
                        {
                            navController.navigate(
                                SettingsDestination,
                            )
                        }.takeIf { AppFeatures.ACCOUNT_SETTINGS },
                    onUpgrade = { navController.navigate(UpgradePlanDestination) }.takeIf { AppFeatures.PAYMENTS },
                    onOpenSubscription =
                        {
                            navController.navigate(
                                SubscriptionDestination,
                            )
                        }.takeIf { AppFeatures.PAYMENTS },
                    onEditProfile = { navController.navigate(EditProfileDestination) },
                    onChangePassword = { navController.navigate(ChangePasswordDestination) },
                    onOpenHelp = { navController.navigate(HelpDestination) },
                    onDeleteAccount = { navController.navigate(DeleteAccountDestination()) },
                    onOpenPhone = { navController.navigate(AccountPhoneDestination) },
                    onOpenSessions = { navController.navigate(ActiveSessionsDestination) },
                    onOpenRuang = { code -> navController.navigate(RuangDestination(code)) },
                    onOpenPortal = { code -> navController.navigate(MitraPortalDestination(code)) },
                    onJoinWithCode = { navController.navigate(JoinWithCodeDestination) },
                    onOpenAiKeys = { navController.navigate(AiKeyDestination()) },
                ),
            notice = entry.accountNotice(),
            onNoticeConsume = entry::consumeAccountNotice,
            onSignOutSuccess = navController::navigateToOnboardingClearingAll,
            noticeText = entry.accountText(),
        )
    }
}

/** Pengaturan and the Jenjang Utama, Data Pribadi and Unduh Data Akun screens it opens. */
private fun NavGraphBuilder.settingsScreens(navController: NavController) {
    composable<SettingsDestination> { entry ->
        SettingsRoute(
            onBack = navController::navigateUp,
            navigation =
                SettingsNavigation(
                    onOpenMainLevel = { navController.navigate(MainLevelDestination) },
                    onOpenSubscription =
                        {
                            navController.navigate(
                                SubscriptionDestination,
                            )
                        }.takeIf { AppFeatures.PAYMENTS },
                    onOpenPersonalData = { navController.navigate(PersonalDataDestination) },
                    onOpenDownloadData =
                        {
                            navController.navigate(DownloadAccountDataDestination)
                        }.takeIf { AppFeatures.ACCOUNT_DATA_DOWNLOAD },
                    onOpenAiKeys = { navController.navigate(AiKeyDestination()) },
                ),
            notice = entry.accountNotice(),
            onNoticeConsume = entry::consumeAccountNotice,
        )
    }
    composable<MainLevelDestination> {
        MainLevelRoute(
            onBack = navController::navigateUp,
            onSaveSuccess = { navController.navigateUpWithNotice(AccountNotice.MainLevelSaved) },
        )
    }
    composable<PersonalDataDestination> { entry ->
        PersonalDataRoute(
            onBack = navController::navigateUp,
            onEditProfile = { navController.navigate(EditProfileDestination) },
            notice = entry.accountNotice(),
            onNoticeConsume = entry::consumeAccountNotice,
        )
    }
    if (AppFeatures.ACCOUNT_DATA_DOWNLOAD) {
        composable<DownloadAccountDataDestination> {
            DownloadDataRoute(
                onBack = navController::navigateUp,
                onRequestSuccess = { navController.navigateUpWithNotice(AccountNotice.DataCopyRequested) },
            )
        }
    }
}

/** Closes the current screen and lets the previous entry show [notice] as a snackbar. */
private fun NavController.navigateUpWithNotice(notice: AccountNotice) {
    previousBackStackEntry?.savedStateHandle?.set(ACCOUNT_NOTICE_KEY, notice.name)
    navigateUp()
}

/** Closes the current screen; a server's [message], if any, shows as a snackbar on the previous entry. */
private fun NavController.navigateUpWithText(message: String?) {
    message?.let { previousBackStackEntry?.savedStateHandle?.set(ACCOUNT_TEXT_KEY, it) }
    navigateUp()
}

@Composable
private fun NavBackStackEntry.accountText(): String? {
    val text by savedStateHandle.getStateFlow<String?>(ACCOUNT_TEXT_KEY, null).collectAsStateWithLifecycle()
    return text
}

/** The notice a closed screen left for this entry, if any. */
@Composable
private fun NavBackStackEntry.accountNotice(): AccountNotice? {
    val name by savedStateHandle.getStateFlow<String?>(ACCOUNT_NOTICE_KEY, null).collectAsStateWithLifecycle()
    return AccountNotice.entries.firstOrNull { it.name == name }
}

private fun NavBackStackEntry.consumeAccountNotice() {
    savedStateHandle[ACCOUNT_NOTICE_KEY] = null
    savedStateHandle[ACCOUNT_TEXT_KEY] = null
}
