package com.gotest.app.feature.mitra.ui.classes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ClassDetail
import com.gotest.app.feature.mitra.domain.ClassForm
import com.gotest.app.feature.mitra.domain.ClassPage
import com.gotest.app.feature.mitra.domain.ClassPerson
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.MitraRef

/** Everything one class can do; the pengelola's actions are not offered to a pengajar. */
data class ClassActions(
    val frame: PortalFrameActions,
    val onOpen: (ClassDialog?) -> Unit = {},
    val onToggleStudent: (Long) -> Unit = {},
    val onToggleTeacher: (Long) -> Unit = {},
    val onToggleAllStudents: () -> Unit = {},
    val onSaveMembers: () -> Unit = {},
    val onUpdate: (ClassForm) -> Unit = {},
    val onArchive: () -> Unit = {},
    val onEnableCode: () -> Unit = {},
    val onDisableCode: () -> Unit = {},
    /** A student's progress, on gotest.id for now (T-058 A4-2b builds it). */
    val onOpenProgress: (userId: Long) -> Unit = {},
)

@Composable
fun ClassDetailRoute(
    onBack: () -> Unit,
    onOpenWeb: (path: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onClose = onBack)
    ClassDetailScreen(
        state = state,
        draft = draft,
        words = portalWords(viewModel.family),
        actions =
            ClassActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onOpen = viewModel::open,
                onToggleStudent = viewModel::toggleStudent,
                onToggleTeacher = viewModel::toggleTeacher,
                onToggleAllStudents = viewModel::toggleAllStudents,
                onSaveMembers = viewModel::saveMembers,
                onUpdate = viewModel::update,
                onArchive = viewModel::archive,
                onEnableCode = viewModel::enableCode,
                onDisableCode = viewModel::disableCode,
                onOpenProgress = { userId -> onOpenWeb("perkembangan/$userId") },
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

@Composable
fun ClassDetailScreen(
    state: PortalPageState<ClassPage, ClassDialog>,
    draft: MemberDraft,
    words: PortalWords,
    actions: ClassActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    val detail = page?.organizationClass
    PortalPageFrame(
        title = detail?.name ?: stringResource(R.string.classes_title),
        subtitle = detail?.let { listOfNotNull(it.gradeLevel, it.academicYear).joinToString(" · ").ifEmpty { null } },
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
    ) { loaded ->
        if (loaded.canManage) ManagerButtons(onOpen = actions.onOpen)
        loaded.classCode?.let { classCode ->
            ClassCodeCard(
                page = loaded,
                classCode = classCode,
                words = words,
                busy = state.busy,
                actions = actions,
            )
        }
        if (loaded.canManage) {
            MemberPicker(page = loaded, draft = draft, words = words, busy = state.busy, actions = actions)
        } else {
            ClassPeople(page = loaded, words = words, onOpenProgress = actions.onOpenProgress)
        }
    }
    if (detail != null) ClassDialogs(state = state, detail = detail, words = words, actions = actions)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManagerButtons(onOpen: (ClassDialog) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        GotestButton(
            text = stringResource(R.string.classes_edit),
            onClick = { onOpen(ClassDialog.Edit) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
        GotestButton(
            text = stringResource(R.string.classes_archive),
            onClick = { onOpen(ClassDialog.Archive) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
            contentColor = GotestTheme.colors.statusDanger,
        )
    }
}

/** The pengelola picks the class's students and teachers from the whole Mitra, then Simpan Anggota. */
@Composable
private fun MemberPicker(
    page: ClassPage,
    draft: MemberDraft,
    words: PortalWords,
    busy: Boolean,
    actions: ClassActions,
) {
    val detail = page.organizationClass
    val dirty = draft.students != detail.studentIds.toSet() || draft.teachers != detail.teacherIds.toSet()
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        PortalSectionHeader(title = words.studentCap)
        if (page.students.isEmpty()) {
            Body(stringResource(R.string.classes_no_students, words.student, words.studentCap))
        } else {
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.none) {
                val all = page.students.all { it.id in draft.students }
                val label = stringResource(R.string.classes_all, words.student, draft.students.size, page.students.size)
                CheckRow(label = label, checked = all, onToggle = actions.onToggleAllStudents)
                page.students.forEach { person ->
                    CheckRow(
                        label = person.name,
                        checked = person.id in draft.students,
                        onToggle = { actions.onToggleStudent(person.id) },
                    )
                }
            }
        }
        PortalSectionHeader(title = words.teacherCap)
        if (page.teachers.isEmpty()) {
            Body(stringResource(R.string.classes_no_teachers, words.teacher, words.teacherCap))
        } else {
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.none) {
                page.teachers.forEach { person ->
                    CheckRow(
                        label = person.name,
                        checked = person.id in draft.teachers,
                        onToggle = { actions.onToggleTeacher(person.id) },
                    )
                }
            }
        }
        GotestButton(
            text = stringResource(if (busy) R.string.people_saving else R.string.classes_save_members),
            onClick = actions.onSaveMembers,
            modifier = Modifier.fillMaxWidth(),
            size = GotestButtonSize.Medium,
            enabled = dirty && !busy,
        )
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = GotestTheme.sizes.buttonMedium)
                .clickable(role = Role.Checkbox, onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = GotestTheme.colors.textPrimary)
    }
}

/** A pengajar reads the class: its students (opening their progress) and its teachers. */
@Composable
private fun ClassPeople(
    page: ClassPage,
    words: PortalWords,
    onOpenProgress: (Long) -> Unit,
) {
    PortalSectionHeader(title = stringResource(R.string.classes_people_count, words.studentCap, page.students.size))
    if (page.students.isEmpty()) Body(stringResource(R.string.classes_empty_students, words.student))
    page.students.forEach { person -> PersonCard(person = person, onOpen = { onOpenProgress(person.id) }) }
    PortalSectionHeader(title = words.teacherCap)
    if (page.teachers.isEmpty()) Body(stringResource(R.string.teachers_empty, words.teacher))
    page.teachers.forEach { person -> PersonCard(person = person, onOpen = null) }
}

@Composable
private fun PersonCard(
    person: ClassPerson,
    onOpen: (() -> Unit)?,
) {
    PortalItemCard(
        title = person.name,
        lines = listOfNotNull(person.email.ifEmpty { null }),
        chips =
            listOfNotNull(
                CardChip(stringResource(R.string.people_premium), GotestChipTone.Violet).takeIf {
                    person.premium
                },
            ),
        onOpen = onOpen,
    )
}

@Composable
private fun ClassDialogs(
    state: PortalPageState<ClassPage, ClassDialog>,
    detail: ClassDetail,
    words: PortalWords,
    actions: ClassActions,
) {
    val close = { actions.onOpen(null) }
    when (state.dialog) {
        null -> {}

        ClassDialog.Edit -> {
            ClassFormSheet(
                editing = ClassForm(detail.name, detail.gradeLevel.orEmpty(), detail.academicYear.orEmpty()),
                state = state,
                onSubmit = actions.onUpdate,
                onDismiss = close,
            )
        }

        ClassDialog.Archive -> {
            PortalConfirm(
                title = stringResource(R.string.classes_archive_title, detail.name),
                message =
                    stringResource(
                        R.string.classes_archive_message,
                        words.teacher,
                        words.student,
                        words.studentCap,
                    ),
                confirmText = stringResource(R.string.classes_archive),
                onConfirm = actions.onArchive,
                onDismiss = close,
                danger = true,
            )
        }

        ClassDialog.RenewCode -> {
            PortalConfirm(
                title = stringResource(R.string.code_renew_title),
                message = stringResource(R.string.code_renew_message, words.studentCap),
                confirmText = stringResource(R.string.family_code_renew_confirm),
                onConfirm = actions.onEnableCode,
                onDismiss = close,
            )
        }

        ClassDialog.CodeOff -> {
            PortalConfirm(
                title = stringResource(R.string.code_off_title),
                message = stringResource(R.string.code_off_message, words.studentCap),
                confirmText = stringResource(R.string.code_off_confirm),
                onConfirm = actions.onDisableCode,
                onDismiss = close,
                danger = true,
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun ClassDetailScreenPreview() {
    GotestTheme {
        ClassDetailScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        ClassPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            canManage = true,
                            organizationClass = ClassDetail(1, "XI IPA 1", "XI", "2026/2027", listOf(11), listOf(21)),
                            students =
                                listOf(
                                    ClassPerson(11, "Alya", "alya@mail.com"),
                                    ClassPerson(12, "Bagas", "bagas@mail.com"),
                                ),
                            teachers = listOf(ClassPerson(21, "Ibu Ratna", "ratna@mail.com")),
                        ),
                ),
            draft = MemberDraft(setOf(11), setOf(21)),
            words = portalWords(family = false),
            actions = ClassActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
