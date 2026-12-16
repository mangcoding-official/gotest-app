package com.gotest.app.feature.mitra.ui.teachers

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestPasswordField
import com.gotest.app.core.designsystem.component.GotestSegmentedControl
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PortalTeacher
import com.gotest.app.feature.mitra.domain.PortalTeachers
import com.gotest.app.feature.mitra.domain.TeacherAccountForm
import com.gotest.app.feature.mitra.domain.TeachersPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.ClosedSentences
import com.gotest.app.feature.mitra.ui.content.CreateClosedNotice
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalLinkDialog
import com.gotest.app.feature.mitra.ui.people.PortalNote
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.people.wibDate
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.mitra.ui.students.InviteSheet
import com.gotest.app.feature.mitra.ui.students.invitationChip
import com.gotest.app.feature.mitra.ui.students.invitationText
import com.gotest.app.feature.ruang.domain.MitraRef

/** Everything Pengajar can do. */
data class TeachersActions(
    val frame: PortalFrameActions,
    val onOpen: (TeachersDialog?) -> Unit = {},
    val onInvite: (name: String, contact: String) -> Unit = { _, _ -> },
    val onCreateAccount: (TeacherAccountForm) -> Unit = {},
    val onRemove: (memberId: Long) -> Unit = {},
    val onRevoke: (invitationId: Long) -> Unit = {},
    val onRenew: (invitationId: Long) -> Unit = {},
    /** Ajukan paket: the app's Pengaturan. */
    val onOpenSettings: () -> Unit = {},
)

@Composable
fun TeachersRoute(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TeachersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    TeachersScreen(
        state = state,
        words = portalWords(viewModel.family, viewModel.pages),
        actions =
            TeachersActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onOpen = viewModel::open,
                onInvite = viewModel::invite,
                onCreateAccount = viewModel::createAccount,
                onRemove = viewModel::remove,
                onRevoke = viewModel::revoke,
                onRenew = viewModel::renew,
                onOpenSettings = onOpenSettings,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

@Composable
fun TeachersScreen(
    state: PortalPageState<TeachersPage, TeachersDialog>,
    words: PortalWords,
    actions: TeachersActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = words.teacherCap,
        subtitle = page?.let { teachersLine(it.teachers, words) },
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
    ) { loaded ->
        val inviteFirst = words.family && loaded.members.isEmpty() && loaded.invitations.isEmpty()
        if (inviteFirst) {
            FamilyInviteCard(
                enabled = !loaded.full && loaded.planActive,
                onInvite = { actions.onOpen(TeachersDialog.Add) },
            )
        } else {
            GotestButton(
                text = addTitle(words),
                onClick = { actions.onOpen(TeachersDialog.Add) },
                size = GotestButtonSize.Small,
                enabled = !loaded.full && loaded.planActive,
            )
        }
        if (!loaded.planActive) {
            val closed =
                if (words.family) {
                    stringResource(R.string.teachers_family_closed)
                } else {
                    stringResource(R.string.teachers_closed, words.teacherCap)
                }
            CreateClosedNotice(
                planEnded = false,
                manager = true,
                sentences = ClosedSentences(ended = closed, none = closed),
                onOpenSettings = actions.onOpenSettings,
            )
        } else if (loaded.full) {
            val text =
                if (loaded.teachers.limit == 0) R.string.teachers_full_none else R.string.teachers_full
            PortalNote(stringResource(text, words.teacher))
        }
        if (!inviteFirst) TeachersList(page = loaded, words = words, onOpen = actions.onOpen)
    }
    if (page != null) TeachersDialogs(state = state, page = page, words = words, actions = actions)
}

/** "Tambah Pengajar", or "Undang orang tua atau tutor" in a keluarga (T-071 D9). */
@Composable
private fun addTitle(words: PortalWords): String =
    if (words.family) {
        stringResource(R.string.teachers_family_add)
    } else {
        stringResource(R.string.teachers_add, words.teacherCap)
    }

/** Who is asked in: "pengajar", or "orang tua atau tutor", as one person is one of the two. */
@Composable
private fun inviteWho(words: PortalWords): String =
    if (words.family) stringResource(R.string.teachers_family_who) else words.teacher

/** A keluarga without a second parent or tutor: what they can do, and Undang (T-071 D9). */
@Composable
private fun FamilyInviteCard(
    enabled: Boolean,
    onInvite: () -> Unit,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        PortalSectionHeader(title = stringResource(R.string.teachers_family_empty_title))
        Body(stringResource(R.string.teachers_family_empty_text))
        GotestButton(
            text = stringResource(R.string.teachers_family_invite),
            onClick = onInvite,
            size = GotestButtonSize.Medium,
            enabled = enabled,
        )
    }
}

/** "3 dari 5 pengajar" (the web's subtitle); null without a limit. */
@Composable
private fun teachersLine(
    teachers: PortalTeachers,
    words: PortalWords,
): String? {
    val limit = teachers.limit ?: return null
    return if (limit == 0) {
        stringResource(R.string.teachers_none_in_plan, words.teacher)
    } else {
        stringResource(R.string.teachers_count, teachers.used, limit, words.teacher)
    }
}

@Composable
private fun TeachersList(
    page: TeachersPage,
    words: PortalWords,
    onOpen: (TeachersDialog) -> Unit,
) {
    if (page.members.isEmpty() && page.invitations.isEmpty()) {
        Body(stringResource(R.string.teachers_empty, words.teacher))
        return
    }
    page.invitations.forEach { invitation ->
        PortalItemCard(
            title = invitation.name ?: invitation.email,
            lines = listOfNotNull(invitation.email.takeIf { invitation.name != null }),
            chips = listOf(invitationChip(invitation)),
            actions =
                listOf(
                    CardAction(
                        stringResource(R.string.people_renew_link),
                        { onOpen(TeachersDialog.Renew(invitation)) },
                    ),
                    CardAction(stringResource(R.string.people_revoke), { onOpen(TeachersDialog.Revoke(invitation)) }),
                ),
        )
    }
    page.members.forEach { teacher ->
        val classes =
            if (teacher.classesCount == 0) {
                stringResource(R.string.teachers_no_class)
            } else {
                stringResource(R.string.teachers_classes, teacher.classesCount)
            }
        PortalItemCard(
            title = teacher.name.orEmpty(),
            // No class count in a Mitra without Kelas (`pages.classes`, a keluarga).
            lines = listOfNotNull(teacher.email, classes.takeIf { words.pages.classes }),
            chips =
                listOf(
                    CardChip(stringResource(R.string.people_joined, wibDate(teacher.joinedAt)), GotestChipTone.Green),
                ),
            actions =
                listOf(
                    CardAction(
                        stringResource(R.string.people_remove),
                        { onOpen(TeachersDialog.Remove(teacher)) },
                        danger = true,
                    ),
                ),
        )
    }
}

@Composable
private fun TeachersDialogs(
    state: PortalPageState<TeachersPage, TeachersDialog>,
    page: TeachersPage,
    words: PortalWords,
    actions: TeachersActions,
) {
    val close = { actions.onOpen(null) }
    when (val dialog = state.dialog) {
        null -> {}

        TeachersDialog.Add -> {
            AddTeacherSheet(page.inviteByPhone, words, state, actions)
        }

        is TeachersDialog.LinkShown -> {
            PortalLinkDialog(
                title = stringResource(R.string.people_invitation_title, inviteWho(words)),
                description = invitationText(dialog.link),
                url = dialog.link.url,
                onDismiss = close,
            )
        }

        is TeachersDialog.Remove -> {
            PortalConfirm(
                title = stringResource(R.string.people_remove_title, dialog.teacher.name.orEmpty()),
                message =
                    if (words.pages.classes) {
                        stringResource(R.string.teachers_remove_message, words.teacherCap)
                    } else {
                        stringResource(R.string.teachers_remove_message_family, words.teacherCap)
                    },
                confirmText = stringResource(R.string.people_remove),
                onConfirm = { actions.onRemove(dialog.teacher.id) },
                onDismiss = close,
                danger = true,
            )
        }

        is TeachersDialog.Revoke -> {
            PortalConfirm(
                title = stringResource(R.string.people_revoke_title),
                message = stringResource(R.string.teachers_revoke_message, dialog.invitation.email, words.teacher),
                confirmText = stringResource(R.string.people_revoke_confirm),
                onConfirm = { actions.onRevoke(dialog.invitation.id) },
                onDismiss = close,
                danger = true,
            )
        }

        is TeachersDialog.Renew -> {
            PortalConfirm(
                title = stringResource(R.string.people_renew_title),
                message = stringResource(R.string.people_renew_message, dialog.invitation.email),
                confirmText = stringResource(R.string.people_renew_link),
                onConfirm = { actions.onRenew(dialog.invitation.id) },
                onDismiss = close,
            )
        }
    }
}

/** Tambah pengajar (web AddTeacherModal): Kirim undangan, or Buat akun with a password the pengelola hands over. */
@Composable
private fun AddTeacherSheet(
    byPhone: Boolean,
    words: PortalWords,
    state: PortalPageState<TeachersPage, TeachersDialog>,
    actions: TeachersActions,
) {
    var withPassword by rememberSaveable { mutableStateOf(false) }
    val title = addTitle(words)
    val modes = listOf(stringResource(R.string.teachers_mode_invite), stringResource(R.string.teachers_mode_account))
    if (!withPassword) {
        InviteSheet(
            byPhone = byPhone,
            words = words,
            state = state,
            onSubmit = actions.onInvite,
            onDismiss = { actions.onOpen(null) },
            title = title,
            who = inviteWho(words),
            header = {
                if (words.family) Body(stringResource(R.string.teachers_family_access))
                GotestSegmentedControl(
                    options = modes,
                    selectedIndex = 0,
                    onSelect = { withPassword = it == 1 },
                )
            },
        )
        return
    }
    AccountSheet(title, words, state, actions) {
        if (words.family) Body(stringResource(R.string.teachers_family_access))
        GotestSegmentedControl(options = modes, selectedIndex = 1, onSelect = { withPassword = it == 1 })
    }
}

@Composable
private fun AccountSheet(
    title: String,
    words: PortalWords,
    state: PortalPageState<TeachersPage, TeachersDialog>,
    actions: TeachersActions,
    header: @Composable () -> Unit,
) {
    var form by remember { mutableStateOf(TeacherAccountForm()) }
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = title,
                submitText = stringResource(R.string.teachers_create_account),
                busyText = stringResource(R.string.people_saving),
                submitEnabled = form.name.isNotBlank() && form.email.isNotBlank() && form.password.isNotEmpty(),
            ),
        busy = state.busy,
        onSubmit = { actions.onCreateAccount(form) },
        onDismiss = { actions.onOpen(null) },
        formError = state.error(PortalPageState.FORM_ERROR),
    ) {
        header()
        GotestTextField(
            value = form.name,
            onValueChange = { form = form.copy(name = it) },
            label = stringResource(R.string.people_name),
            supportingText = state.error("name"),
            isError = state.error("name") != null,
        )
        GotestTextField(
            value = form.email,
            onValueChange = { form = form.copy(email = it) },
            label = stringResource(R.string.people_contact_email, inviteWho(words)),
            supportingText = state.error("email"),
            isError = state.error("email") != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        GotestPasswordField(
            value = form.password,
            onValueChange = { form = form.copy(password = it) },
            label = stringResource(R.string.teachers_password),
            supportingText =
                state.error("password") ?: stringResource(R.string.teachers_password_hint, inviteWho(words)),
            isError = state.error("password") != null,
        )
        GotestPasswordField(
            value = form.passwordConfirmation,
            onValueChange = { form = form.copy(passwordConfirmation = it) },
            label = stringResource(R.string.teachers_password_again),
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun TeachersScreenPreview() {
    GotestTheme {
        TeachersScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        TeachersPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            teachers = PortalTeachers(used = 2, pending = 0, limit = 5),
                            members =
                                listOf(
                                    PortalTeacher(1, "Ibu Ratna", "ratna@mail.com", "2026-10-01T08:00:00+07:00", 2),
                                ),
                        ),
                ),
            words = portalWords(family = false),
            actions = TeachersActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
