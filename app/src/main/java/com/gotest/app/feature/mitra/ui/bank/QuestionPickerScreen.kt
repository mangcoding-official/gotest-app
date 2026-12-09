package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.feature.mitra.domain.Paged
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.ui.exams.questionTypeLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanSelectField
import com.gotest.app.feature.mitra.ui.plans.SelectOption

/** Where the picker leads: back, the questions picked for the builder, and Tulis soal baru (the builder's only). */
data class QuestionPickerNavigation(
    val onBack: () -> Unit,
    val onPicked: (List<Long>) -> Unit,
    /** Done for a paper: back to it with the server's sentence; it loads again. */
    val onDone: (notice: String?) -> Unit,
    val onWrite: (() -> Unit)? = null,
)

@Composable
fun QuestionPickerRoute(
    navigation: QuestionPickerNavigation,
    modifier: Modifier = Modifier,
    viewModel: QuestionPickerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker by viewModel.picker.collectAsStateWithLifecycle()
    val picked by viewModel.picked.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onClose = { navigation.onDone(viewModel.notice) })
    LaunchedEffect(picked) { picked?.let(navigation.onPicked) }
    QuestionPickerScreen(
        state = state,
        picker = picker,
        exclude = viewModel.exclude,
        wholePassages = viewModel.wholePassages,
        frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
        actions =
            PickerActions(
                onFilter = viewModel::filter,
                onLoadMore = viewModel::loadMore,
                onToggle = viewModel::toggle,
                onSubmit = viewModel::submit,
                onWrite = navigation.onWrite,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** What the picker does. */
data class PickerActions(
    val onFilter: ((PickerState) -> PickerState) -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onToggle: (PickRow) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onWrite: (() -> Unit)? = null,
)

/** Pilih soal (web QuestionPicker): search, Tipe and Topik, the active questions to tick, and "Tambah N soal". */
@Composable
fun QuestionPickerScreen(
    state: PortalPageState<Paged<PickRow>, Unit>,
    picker: PickerState,
    exclude: Set<Long>,
    wholePassages: Boolean,
    frame: PortalFrameActions,
    actions: PickerActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(R.string.picker_title),
        state = state,
        actions = frame,
        snackbar = snackbar,
        modifier = modifier,
    ) { page ->
        actions.onWrite?.let { write ->
            GotestButton(
                text = stringResource(R.string.picker_write),
                onClick = write,
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
            )
        }
        PickerFilters(picker, actions)
        val rows = page.data + picker.more
        if (rows.isEmpty()) {
            Body(stringResource(if (picker.query(1).isEmpty()) R.string.picker_bank_empty else R.string.bank_no_match))
        }
        rows.forEach { row ->
            PickerRow(row, row.id in exclude, wholePassages, row.id in picker.selected, actions.onToggle)
        }
        if (page.lastPage > picker.lastPage) {
            GotestButton(
                text = stringResource(R.string.bank_load_more),
                onClick = actions.onLoadMore,
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
            )
        }
        state.errors.values
            .firstOrNull()
            ?.let { FieldError(it) }
        GotestButton(
            text =
                if (state.busy) {
                    stringResource(R.string.picker_adding)
                } else {
                    stringResource(R.string.picker_add, picker.selected.size)
                },
            onClick = actions.onSubmit,
            modifier = Modifier.fillMaxWidth(),
            size = GotestButtonSize.Medium,
            enabled = !state.busy && picker.selected.isNotEmpty(),
        )
    }
}

/** One question to tick: "Sudah ada di paket", or the passage it comes with. */
@Composable
private fun PickerRow(
    row: PickRow,
    used: Boolean,
    wholePassages: Boolean,
    chosen: Boolean,
    onToggle: (PickRow) -> Unit,
) {
    val others = row.passageQuestionIds.count { it != row.id }
    val note =
        when {
            used -> stringResource(R.string.picker_used)
            wholePassages && row.passage != null && others > 0 -> stringResource(R.string.picker_whole, others)
            else -> row.passage?.let { stringResource(R.string.bank_passage_line, passageName(it)) }
        }
    QuestionCard(
        spec = QuestionCardSpec(row.prompt, row.type, row.topicName, row.creatorName, ai = row.ai, note = note),
        onClick = { onToggle(row) },
        selected = if (used) null else chosen,
    )
}

@Composable
private fun PickerFilters(
    picker: PickerState,
    actions: PickerActions,
) {
    var text by rememberSaveable(picker.q) { mutableStateOf(picker.q) }
    GotestTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = stringResource(R.string.bank_search),
        leadingIcon = GotestIcons.Linear.SearchNormal,
        onClear = {
            text = ""
            actions.onFilter { it.copy(q = "") }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { actions.onFilter { it.copy(q = text.trim()) } }),
    )
    val all = stringResource(R.string.bank_filter_all)
    PlanSelectField(
        label = stringResource(R.string.editor_type),
        options = listOf(SelectOption("", all)) + QuestionDraft.TYPES.map { SelectOption(it, questionTypeLabel(it)) },
        selected = picker.type,
        onSelect = { type -> actions.onFilter { it.copy(type = type) } },
    )
    if (picker.topics.isNotEmpty()) {
        PlanSelectField(
            label = stringResource(R.string.bank_topic),
            options = listOf(SelectOption("", all)) + picker.topics.map { SelectOption(it.id.toString(), it.label) },
            selected = picker.topicId?.toString().orEmpty(),
            onSelect = { id -> actions.onFilter { it.copy(topicId = id.toLongOrNull()) } },
        )
    }
}
