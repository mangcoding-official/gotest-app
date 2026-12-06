package com.gotest.app.feature.mitra.ui.classes

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ClassForm
import com.gotest.app.feature.mitra.domain.ClassRow
import com.gotest.app.feature.mitra.domain.ClassesPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.MitraRef

/** Everything Kelas can do. */
data class ClassesActions(
    val frame: PortalFrameActions,
    val onOpen: (ClassesDialog?) -> Unit = {},
    val onCreate: (ClassForm) -> Unit = {},
    val onOpenClass: (id: Long) -> Unit = {},
)

@Composable
fun ClassesRoute(
    onBack: () -> Unit,
    onOpenClass: (id: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenClass = onOpenClass)
    // Back from a class: its counts and teachers again.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    ClassesScreen(
        state = state,
        words = portalWords(viewModel.family),
        actions =
            ClassesActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onOpen = viewModel::open,
                onCreate = viewModel::create,
                onOpenClass = onOpenClass,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

@Composable
fun ClassesScreen(
    state: PortalPageState<ClassesPage, ClassesDialog>,
    words: PortalWords,
    actions: ClassesActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(R.string.classes_title),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
    ) { page ->
        if (page.canManage) {
            GotestButton(
                text = stringResource(R.string.classes_create),
                onClick = { actions.onOpen(ClassesDialog.Create) },
                size = GotestButtonSize.Small,
            )
        }
        if (page.classes.isEmpty()) {
            Body(stringResource(if (page.canManage) R.string.classes_empty else R.string.classes_empty_teacher))
        }
        page.classes.forEach { item ->
            ClassCard(item = item, words = words, onOpen = { actions.onOpenClass(item.id) })
        }
    }
    if (state.dialog == ClassesDialog.Create) {
        ClassFormSheet(
            editing = null,
            state = state,
            onSubmit = actions.onCreate,
            onDismiss = { actions.onOpen(null) },
        )
    }
}

/** One class (a row of the web's table): name, tingkat and tahun ajaran, how many students, its teachers. */
@Composable
private fun ClassCard(
    item: ClassRow,
    words: PortalWords,
    onOpen: () -> Unit,
) {
    val meta = listOfNotNull(item.gradeLevel, item.academicYear).joinToString(" · ")
    PortalItemCard(
        title = item.name,
        lines =
            listOfNotNull(
                meta.ifEmpty { null },
                stringResource(R.string.classes_students, item.studentsCount, words.student),
                stringResource(
                    R.string.classes_teachers,
                    words.teacherCap,
                    item.teachers.joinToString(", ").ifEmpty { "-" },
                ),
            ),
        onOpen = onOpen,
    )
}

/** Buat Kelas, or Ubah Kelas when [editing] is the class's form (web ClassFormModal). */
@Composable
internal fun ClassFormSheet(
    editing: ClassForm?,
    state: PortalPageState<*, *>,
    onSubmit: (ClassForm) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(editing?.name.orEmpty()) }
    var grade by rememberSaveable { mutableStateOf(editing?.gradeLevel.orEmpty()) }
    var year by rememberSaveable { mutableStateOf(editing?.academicYear.orEmpty()) }
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(if (editing != null) R.string.classes_edit else R.string.classes_create),
                submitText = stringResource(R.string.people_save),
                busyText = stringResource(R.string.people_saving),
                submitEnabled = name.isNotBlank(),
            ),
        busy = state.busy,
        onSubmit = { onSubmit(ClassForm(name, grade, year)) },
        onDismiss = onDismiss,
        formError = state.error(PortalPageState.FORM_ERROR),
    ) {
        GotestTextField(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.classes_name),
            placeholder = stringResource(R.string.classes_name_placeholder),
            supportingText = state.error("name"),
            isError = state.error("name") != null,
        )
        GotestTextField(
            value = grade,
            onValueChange = { grade = it },
            label = stringResource(R.string.classes_grade),
            placeholder = stringResource(R.string.classes_grade_placeholder),
            supportingText = state.error("grade_level"),
            isError = state.error("grade_level") != null,
        )
        GotestTextField(
            value = year,
            onValueChange = { year = it },
            label = stringResource(R.string.classes_year),
            placeholder = stringResource(R.string.classes_year_placeholder),
            supportingText = state.error("academic_year"),
            isError = state.error("academic_year") != null,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ClassesScreenPreview() {
    GotestTheme {
        ClassesScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        ClassesPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            canManage = true,
                            classes = listOf(ClassRow(1, "XI IPA 1", "XI", "2026/2027", 32, listOf("Ibu Ratna"))),
                        ),
                ),
            words = portalWords(family = false),
            actions = ClassesActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
