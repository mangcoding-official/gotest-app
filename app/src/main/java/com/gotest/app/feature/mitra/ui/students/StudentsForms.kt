package com.gotest.app.feature.mitra.ui.students

import androidx.annotation.StringRes
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.feature.mitra.domain.ChildForm
import com.gotest.app.feature.mitra.domain.JoinCodeForm
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.LevelPills
import com.gotest.app.feature.mitra.ui.people.PortalDateField
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import java.time.LocalDate
import java.time.ZoneId

/** The form sheets over Siswa/Anak (web InviteStudentModal, UploadRosterModal, JoinCodeModal, child modals). */
@Composable
internal fun StudentsForms(
    state: PortalPageState<StudentsPage, StudentsDialog>,
    page: StudentsPage,
    words: PortalWords,
    actions: StudentsActions,
) {
    val close = { actions.onOpen(null) }
    when (val dialog = state.dialog) {
        StudentsDialog.Invite -> {
            InviteSheet(
                byPhone = page.inviteByPhone,
                words = words,
                state = state,
                onSubmit = { name, contact -> actions.onStudent(StudentAction.Invite(name, contact)) },
                onDismiss = close,
            )
        }

        is StudentsDialog.Upload -> {
            UploadSheet(page, words, dialog.problem, state, onPick = actions.onPickRoster, onDismiss = close)
        }

        StudentsDialog.NewJoinCode -> {
            JoinCodeSheet(
                state = state,
                onSubmit = { actions.onStudent(StudentAction.CreateCode(it)) },
                onDismiss = close,
            )
        }

        StudentsDialog.AddChild -> {
            ChildSheet(null, ChildForm(), state, words.family, onSubmit = {
                actions.onChild(ChildAction.Add(it))
            }, onDismiss = close)
        }

        is StudentsDialog.EditChild -> {
            val student = dialog.student
            val form =
                ChildForm(
                    student.name.orEmpty(),
                    student.educationLevel.orEmpty(),
                    student.examTarget.orEmpty(),
                    student.examDate.orEmpty(),
                )
            ChildSheet(student.name.orEmpty(), form, state, words.family, onSubmit = {
                actions.onChild(ChildAction.Edit(student.id, it))
            }, onDismiss = close)
        }

        is StudentsDialog.DeleteChild -> {
            DeleteChildSheet(dialog, state, words.family, onSubmit = {
                actions.onChild(ChildAction.Delete(dialog.memberId, it))
            }, onDismiss = close)
        }

        else -> {}
    }
}

/** Undang siswa: a name and an email or, when the server allows it, a WhatsApp number (DEC-125). */
@Composable
internal fun InviteSheet(
    byPhone: Boolean,
    words: PortalWords,
    state: PortalPageState<*, *>,
    onSubmit: (name: String, contact: String) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.students_invite, words.studentCap),
    who: String = words.student,
    header: @Composable () -> Unit = {},
) {
    var name by rememberSaveable { mutableStateOf("") }
    var contact by rememberSaveable { mutableStateOf("") }
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = title,
                submitText = stringResource(R.string.people_create_invitation),
                busyText = stringResource(R.string.people_saving),
                submitEnabled = contact.isNotBlank(),
            ),
        busy = state.busy,
        onSubmit = { onSubmit(name, contact) },
        onDismiss = onDismiss,
        formError = state.error(PortalPageState.FORM_ERROR) ?: state.error("invitation"),
    ) {
        header()
        GotestTextField(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.people_name),
            supportingText = state.error("name"),
            isError = state.error("name") != null,
        )
        GotestTextField(
            value = contact,
            onValueChange = { contact = it },
            label =
                stringResource(
                    if (byPhone) R.string.people_contact_or_phone else R.string.people_contact_email,
                    who,
                ),
            placeholder = if (byPhone) stringResource(R.string.people_contact_placeholder) else null,
            supportingText =
                state.error("email") ?: if (byPhone) stringResource(R.string.people_contact_phone_hint) else null,
            isError = state.error("email") != null,
            keyboardOptions = KeyboardOptions(keyboardType = if (byPhone) KeyboardType.Text else KeyboardType.Email),
        )
    }
}

/** Unggah Daftar: a Mitra Guru picks the level of child accounts first, then the file is picked and checked. */
@Composable
private fun UploadSheet(
    page: StudentsPage,
    words: PortalWords,
    problem: UploadProblem?,
    state: PortalPageState<StudentsPage, StudentsDialog>,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var level by rememberSaveable { mutableStateOf("") }
    val text = stringResource(R.string.roster_text)
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.roster_title, words.studentCap),
                submitText = stringResource(R.string.roster_pick),
                busyText = stringResource(R.string.roster_checking),
                description =
                    if (page.rosterClasses && words.pages.classes) {
                        stringResource(
                            R.string.roster_text_classes,
                            text,
                            words.student,
                        )
                    } else {
                        text
                    },
            ),
        busy = state.busy,
        onSubmit = { onPick(level.ifEmpty { null }) },
        onDismiss = onDismiss,
        formError =
            when (problem) {
                UploadProblem.TooLarge -> stringResource(R.string.roster_too_large)
                UploadProblem.Unreadable -> stringResource(R.string.roster_unreadable)
                null -> state.error("file") ?: state.error(PortalPageState.FORM_ERROR)
            },
    ) {
        if (page.rosterChildren) {
            Body(stringResource(R.string.roster_children))
            LevelPills(
                label = stringResource(R.string.roster_level),
                selected = level,
                onSelect = { level = it },
                error = state.error("education_level"),
            )
            Body(stringResource(R.string.roster_level_hint))
        }
    }
}

/** Buat Kode Event: a name, an optional quota, and the last day (today in WIB at the earliest). */
@Composable
private fun JoinCodeSheet(
    state: PortalPageState<StudentsPage, StudentsDialog>,
    onSubmit: (JoinCodeForm) -> Unit,
    onDismiss: () -> Unit,
) {
    var label by rememberSaveable { mutableStateOf("") }
    var quota by rememberSaveable { mutableStateOf("") }
    var expires by rememberSaveable { mutableStateOf(LocalDate.now(ZoneId.of("Asia/Jakarta")).toString()) }
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.codes_form_title),
                submitText = stringResource(R.string.codes_create),
                busyText = stringResource(R.string.people_saving),
                submitEnabled = label.isNotBlank(),
            ),
        busy = state.busy,
        onSubmit = { onSubmit(JoinCodeForm(label, quota, expires)) },
        onDismiss = onDismiss,
        formError = state.error(PortalPageState.FORM_ERROR),
    ) {
        GotestTextField(
            value = label,
            onValueChange = { label = it },
            label = stringResource(R.string.codes_form_label),
            placeholder = stringResource(R.string.codes_form_label_placeholder),
            supportingText = state.error("label"),
            isError = state.error("label") != null,
        )
        GotestTextField(
            value = quota,
            onValueChange = { typed -> quota = typed.filter(Char::isDigit) },
            label = stringResource(R.string.codes_form_quota),
            supportingText = state.error("seat_quota") ?: stringResource(R.string.codes_form_quota_hint),
            isError = state.error("seat_quota") != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        PortalDateField(
            label = stringResource(R.string.codes_form_expires),
            value = expires,
            onValueChange = { expires = it },
            error = state.error("expires_on"),
        )
    }
}

/**
 * Tambah anak, or Ubah data {name} when [editing] names the child (web ChildFields). A keluarga's exam example follows
 * the level (uji ruang keluarga putaran 2).
 */
@Composable
private fun ChildSheet(
    editing: String?,
    initial: ChildForm,
    state: PortalPageState<StudentsPage, StudentsDialog>,
    family: Boolean,
    onSubmit: (ChildForm) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var level by rememberSaveable { mutableStateOf(initial.educationLevel) }
    var target by rememberSaveable { mutableStateOf(initial.examTarget) }
    var date by rememberSaveable { mutableStateOf(initial.examDate) }
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title =
                    editing?.let { stringResource(R.string.child_edit_title, it) }
                        ?: stringResource(R.string.child_add_title),
                submitText = stringResource(childSubmit(editing != null, family)),
                busyText = stringResource(R.string.people_saving),
                description = if (editing == null) stringResource(R.string.child_add_text) else null,
                submitEnabled = name.isNotBlank() && level.isNotEmpty(),
            ),
        busy = state.busy,
        onSubmit = { onSubmit(ChildForm(name, level, target, date)) },
        onDismiss = onDismiss,
        formError = state.error("child") ?: state.error(PortalPageState.FORM_ERROR),
    ) {
        GotestTextField(
            value = name,
            onValueChange = { name = it.take(CHILD_NAME_MAX) },
            label = stringResource(R.string.child_name),
            placeholder = stringResource(R.string.child_name_placeholder),
            supportingText = state.error("name"),
            isError = state.error("name") != null,
        )
        LevelPills(stringResource(R.string.child_level), level, { level = it }, error = state.error("education_level"))
        GotestTextField(
            value = target,
            onValueChange = { target = it.take(CHILD_NAME_MAX) },
            label = stringResource(R.string.child_target),
            placeholder = stringResource(targetExample(level, family)),
            supportingText = state.error("exam_target"),
            isError = state.error("exam_target") != null,
        )
        PortalDateField(stringResource(R.string.child_date), date, {
            date = it
        }, error = state.error("exam_date"), clearable = true)
    }
}

/** Hapus data: the account is anonymised at once, so the child's name is typed to confirm (web DeleteChildModal). */
@Composable
private fun DeleteChildSheet(
    dialog: StudentsDialog.DeleteChild,
    state: PortalPageState<StudentsPage, StudentsDialog>,
    family: Boolean,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    val matches = typed.trim().equals(dialog.name.trim(), ignoreCase = true)
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.child_delete_title, dialog.name),
                submitText = stringResource(R.string.child_delete_submit),
                busyText = stringResource(R.string.child_deleting),
                description =
                    stringResource(
                        when {
                            dialog.removed -> R.string.child_delete_removed
                            family -> R.string.child_delete_active_family
                            else -> R.string.child_delete_active
                        },
                    ),
                submitEnabled = matches,
            ),
        busy = state.busy,
        onSubmit = { onSubmit(typed) },
        onDismiss = onDismiss,
    ) {
        GotestTextField(
            value = typed,
            onValueChange = { typed = it },
            label = stringResource(R.string.child_delete_type, dialog.name),
            supportingText = state.error(StudentsViewModel.FIELD_CONFIRMATION),
            isError = state.error(StudentsViewModel.FIELD_CONFIRMATION) != null,
        )
        state.error(PortalPageState.FORM_ERROR)?.let { FieldError(it) }
    }
}

@StringRes
private fun childSubmit(
    editing: Boolean,
    family: Boolean,
): Int =
    when {
        editing -> R.string.people_save
        family -> R.string.child_add_submit_family
        else -> R.string.child_add_submit
    }

/** "Contoh: TKA SD 2027" for SD, "Contoh: TKA SMP 2027" for SMP in a keluarga; "Contoh: UTBK 2027" otherwise. */
@StringRes
internal fun targetExample(
    level: String,
    family: Boolean,
): Int =
    when {
        family && level == "sd" -> R.string.child_target_placeholder_sd
        family && level == "smp" -> R.string.child_target_placeholder_smp
        else -> R.string.child_target_placeholder
    }

/** A child's nickname and exam goal: at most 60 letters, as the server takes. */
private const val CHILD_NAME_MAX = 60
