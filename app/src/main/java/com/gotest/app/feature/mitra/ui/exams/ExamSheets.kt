package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestSegmentedControl
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ExamScheduleDraft
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PickStudent
import com.gotest.app.feature.mitra.domain.ScheduleAction
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.ClassPills
import com.gotest.app.feature.mitra.ui.content.GroupLabel
import com.gotest.app.feature.mitra.ui.content.PortalDateTimeField
import com.gotest.app.feature.mitra.ui.content.StudentPicker
import com.gotest.app.feature.mitra.ui.content.toggled
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.serverWindow
import java.time.Instant

/** What a form sheet of Ujian needs from its page: busy, the errors under its fields, and its two buttons. */
@Immutable
data class ExamFormState(
    val busy: Boolean,
    val errors: Map<String, String>,
    val onSubmit: () -> Unit,
    val onDismiss: () -> Unit,
) {
    fun error(field: String): String? = errors[field]

    val formError: String? get() = errors[PortalPageState.FORM_ERROR]
}

/** Buat Naskah Ujian ([create]) or Judul dan Petunjuk of a paper: the title, and instructions as plain text. */
@Composable
fun PaperFormSheet(
    draft: PaperDraft,
    create: Boolean,
    onChange: (PaperDraft) -> Unit,
    form: ExamFormState,
    modifier: Modifier = Modifier,
    /** The instructions have formatting, kept as they are and changed on gotest.id. */
    formatted: Boolean = false,
    /** A keluarga makes an "Ujian", not a "Naskah" (T-071 D10). */
    family: Boolean = false,
) {
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title =
                    stringResource(
                        when {
                            !create -> R.string.exam_paper_info
                            family -> R.string.exams_family_create
                            else -> R.string.exams_create_title
                        },
                    ),
                submitText = stringResource(if (create) R.string.exams_create_submit else R.string.exams_info_submit),
                busyText = stringResource(R.string.exams_busy),
                submitEnabled = draft.title.isNotBlank(),
            ),
        busy = form.busy,
        onSubmit = form.onSubmit,
        onDismiss = form.onDismiss,
        modifier = modifier,
        formError = form.formError ?: form.error("assessment"),
    ) {
        GotestTextField(
            value = draft.title,
            onValueChange = { onChange(draft.copy(title = it.take(TITLE_MAX))) },
            label = stringResource(R.string.exams_field_title),
            placeholder = stringResource(R.string.exams_field_title_placeholder),
            supportingText = form.error("title"),
            isError = form.error("title") != null,
        )
        if (formatted) {
            Body(stringResource(R.string.exams_info_formatted))
        } else {
            GotestTextField(
                value = draft.instructions,
                onValueChange = { onChange(draft.copy(instructions = it)) },
                label = stringResource(R.string.exams_field_instructions),
                supportingText = form.error("instructions"),
                isError = form.error("instructions") != null,
                singleLine = false,
            )
        }
    }
}

/** Where Buat/Ubah Jadwal picks from: the classes and students this member may schedule for. */
@Immutable
data class ScheduleChoices(
    val classes: List<NamedOption>,
    val students: List<PickStudent>,
    /**
     * A pengajar of classes picks; the pengelola, and the orang tua dan tutor of a Mitra without Kelas, may schedule
     * for everyone.
     */
    val teacher: Boolean,
)

/**
 * Buat Jadwal or Ubah Jadwal (web ExamScheduleDialog): opening, duration, and closing in WIB with the web's warning,
 * who it is for, and whether the key shows with the grades.
 */
@Composable
fun ScheduleFormSheet(
    draft: ExamScheduleDraft,
    choices: ScheduleChoices,
    words: PortalWords,
    onChange: (ExamScheduleDraft) -> Unit,
    form: ExamFormState,
    modifier: Modifier = Modifier,
    now: Instant = Instant.now(),
) {
    val editing = draft.scheduleId != null
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(if (editing) R.string.exams_schedule_edit else R.string.exams_schedule_create),
                submitText =
                    stringResource(if (editing) R.string.exams_schedule_save else R.string.exams_schedule_submit),
                busyText = stringResource(R.string.exams_busy),
                description = draft.paperTitle,
            ),
        busy = form.busy,
        onSubmit = form.onSubmit,
        onDismiss = form.onDismiss,
        modifier = modifier,
        formError = form.formError ?: form.error("schedule"),
    ) {
        ScheduleTimes(draft, words, onChange, form)
        draft.warning(now)?.let { NoticeBox(text = scheduleWarningText(it, words)) }
        ScheduleTargets(draft, choices, words, onChange)
        form.error("classIds")?.let { FieldError(it) }
        form.error("studentIds")?.let { FieldError(it) }
        PlanCheckRow(
            label = stringResource(R.string.exams_show_key, words.student),
            checked = draft.showAnswerKey,
            onToggle = { onChange(draft.copy(showAnswerKey = !draft.showAnswerKey)) },
            hint = stringResource(R.string.exams_show_key_hint, words.student),
        )
    }
}

@Composable
private fun ScheduleTimes(
    draft: ExamScheduleDraft,
    words: PortalWords,
    onChange: (ExamScheduleDraft) -> Unit,
    form: ExamFormState,
) {
    val open = !draft.timesLocked
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        PortalDateTimeField(
            label = stringResource(R.string.exams_field_opens),
            value = draft.opensAt,
            onValueChange = { onChange(draft.withOpensAt(it)) },
            error = form.error("opensAt"),
            enabled = open,
        )
        GotestTextField(
            value = draft.duration,
            onValueChange = { onChange(draft.withDuration(it)) },
            label = stringResource(R.string.exams_field_duration),
            supportingText = form.error("durationMinutes"),
            isError = form.error("durationMinutes") != null,
            enabled = open,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        PortalDateTimeField(
            label = stringResource(R.string.exams_field_closes),
            value = draft.closesAt,
            onValueChange = { onChange(draft.withClosesAt(it)) },
            error = form.error("closesAt"),
            enabled = open,
        )
        Body(
            when {
                draft.closed -> stringResource(R.string.exams_closes_closed)
                draft.timesLocked -> stringResource(R.string.exams_closes_started, words.student)
                else -> stringResource(R.string.exams_closes_auto, words.studentCap)
            },
        )
    }
}

/** Untuk: Semua siswa or Pilih sendiri (the pengelola), the classes, and students one by one. */
@Composable
private fun ScheduleTargets(
    draft: ExamScheduleDraft,
    choices: ScheduleChoices,
    words: PortalWords,
    onChange: (ExamScheduleDraft) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        GroupLabel(stringResource(R.string.exams_for))
        if (!choices.teacher) {
            GotestSegmentedControl(
                options =
                    listOf(
                        stringResource(R.string.exams_targets_all, words.student),
                        stringResource(R.string.exams_for_custom),
                    ),
                selectedIndex = if (draft.everyone) 0 else 1,
                onSelect = { onChange(draft.copy(everyone = it == 0)) },
            )
        }
        if (draft.everyone && !choices.teacher) return@Column
        // In a Mitra without Kelas (`pages.classes`, a keluarga) an Ujian is for everyone or the children picked.
        if (words.pages.classes) ScheduleClasses(draft = draft, choices = choices, onChange = onChange)
        if (choices.students.isNotEmpty()) {
            Body(stringResource(R.string.exams_for_students, words.studentCap))
            StudentPicker(
                students = choices.students,
                classes = choices.classes,
                selected = draft.studentIds,
                onChange = { onChange(draft.copy(studentIds = it)) },
                words = words,
                emptyText = "",
            )
        }
        Body(
            when {
                !words.pages.classes -> stringResource(R.string.exams_for_hint_family, words.student)
                choices.teacher -> stringResource(R.string.exams_for_hint_teacher, words.student)
                else -> stringResource(R.string.exams_for_hint, words.student)
            },
        )
    }
}

/** The class pills of Buat Jadwal, or why there are none. */
@Composable
private fun ScheduleClasses(
    draft: ExamScheduleDraft,
    choices: ScheduleChoices,
    onChange: (ExamScheduleDraft) -> Unit,
) {
    if (choices.classes.isNotEmpty()) {
        Body(stringResource(R.string.exams_for_classes))
        ClassPills(
            classes = choices.classes,
            selected = draft.classIds,
            onToggle = { onChange(draft.copy(classIds = draft.classIds.toggled(it))) },
        )
    } else {
        Body(stringResource(if (choices.teacher) R.string.exams_no_classes_teacher else R.string.exams_no_classes))
    }
}

/** Perpanjang Jadwal (web ExamExtendDialog): a later closing time. */
@Composable
fun ExtendFormSheet(
    draft: ExtendDraft,
    words: PortalWords,
    onChange: (String) -> Unit,
    form: ExamFormState,
    modifier: Modifier = Modifier,
) {
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.exams_extend_title),
                submitText = stringResource(R.string.exams_extend),
                busyText = stringResource(R.string.exams_busy),
                description =
                    stringResource(
                        R.string.exams_extend_text,
                        draft.paperTitle,
                        serverWindow(draft.closesAt),
                        words.student,
                    ),
            ),
        busy = form.busy,
        onSubmit = form.onSubmit,
        onDismiss = form.onDismiss,
        modifier = modifier,
        formError = form.formError ?: form.error("schedule"),
    ) {
        PortalDateTimeField(
            label = stringResource(R.string.exams_field_new_close),
            value = draft.newClose,
            onValueChange = onChange,
            error = form.error("closesAt"),
        )
    }
}

/** Hapus naskah, and Buka sekarang, Tutup sekarang, Hapus of a schedule, in the web's sentences. */
@Composable
fun ExamConfirmDialog(
    confirm: ExamConfirm,
    words: PortalWords,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val texts =
        when (confirm) {
            is ExamConfirm.DeletePaper -> {
                ConfirmTexts(
                    stringResource(R.string.exams_delete_title),
                    stringResource(R.string.exams_delete_text, confirm.paper.title, words.student),
                    stringResource(R.string.exams_delete_confirm),
                    danger = true,
                )
            }

            is ExamConfirm.Schedule -> {
                scheduleTexts(confirm, words)
            }
        }
    PortalConfirm(
        title = texts.title,
        message = texts.message,
        confirmText = texts.confirm,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
        danger = texts.danger,
    )
}

/** The words of a confirmation. */
data class ConfirmTexts(
    val title: String,
    val message: String,
    val confirm: String,
    val danger: Boolean = false,
)

@Composable
private fun scheduleTexts(
    confirm: ExamConfirm.Schedule,
    words: PortalWords,
): ConfirmTexts =
    when (confirm.action) {
        ScheduleAction.OpenNow -> {
            ConfirmTexts(
                stringResource(R.string.exams_open_now_title),
                stringResource(R.string.exams_open_now_text, words.studentCap, confirm.paperTitle),
                stringResource(R.string.exams_open_now_confirm),
            )
        }

        ScheduleAction.Close -> {
            closeNowTexts(words)
        }

        else -> {
            ConfirmTexts(
                stringResource(R.string.exams_schedule_delete_title),
                stringResource(
                    if (words.family) {
                        R.string.exams_family_schedule_delete_text
                    } else {
                        R.string.exams_schedule_delete_text
                    },
                ),
                stringResource(R.string.exams_schedule_delete_confirm),
                danger = true,
            )
        }
    }

/** Tutup sekarang, the same in the list and the Rekap; it cannot be undone, so it stays red. */
@Composable
fun closeNowTexts(words: PortalWords): ConfirmTexts =
    ConfirmTexts(
        stringResource(R.string.exams_close_now_title),
        stringResource(R.string.exams_close_now_text, words.student),
        stringResource(R.string.exams_close_now_confirm),
        danger = true,
    )

private const val TITLE_MAX = 255
