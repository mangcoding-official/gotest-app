package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestSegmentedControl
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.BankFilters
import com.gotest.app.feature.mitra.domain.GroupDraft
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.PassagesPage
import com.gotest.app.feature.mitra.ui.exams.EditorState
import com.gotest.app.feature.mitra.ui.exams.ImageErrorEffect
import com.gotest.app.feature.mitra.ui.exams.ImageTarget
import com.gotest.app.feature.mitra.ui.exams.PassageFields
import com.gotest.app.feature.mitra.ui.exams.PassageForm
import com.gotest.app.feature.mitra.ui.exams.rememberImagePicker
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/** Everything the passages page does. */
data class PassagesActions(
    val frame: PortalFrameActions,
    val onFilter: ((PassageQuery) -> PassageQuery) -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onChoose: (PassageChoice) -> Unit = {},
    val onForm: (PassageChoice?) -> Unit = {},
    val onEditForm: (GroupDraft) -> Unit = {},
    val onPick: (ImageTarget) -> Unit = {},
    val onSave: () -> Unit = {},
    val onRestore: (Long) -> Unit = {},
    val onDialog: (PassageDialog?) -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onOpenWeb: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

@Composable
fun PassagesRoute(
    onBack: () -> Unit,
    onPick: (PassageChoice) -> Unit,
    onOpenWeb: (path: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PassagesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val picked by viewModel.picked.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenWeb = onOpenWeb)
    val handBack by rememberUpdatedState(onPick)
    LaunchedEffect(picked) { picked?.let(handBack) }
    ImageErrorEffect(editor.imageError, snackbar, viewModel::clearImageError)
    val pick = rememberImagePicker { target, uri -> viewModel.upload(uri, target) }
    PassagesScreen(
        state = state,
        query = query,
        editor = editor,
        picking = viewModel.picking,
        manager = viewModel.manager,
        actions =
            PassagesActions(
                frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
                onFilter = viewModel::filter,
                onLoadMore = viewModel::loadMore,
                onChoose = viewModel::choose,
                onForm = viewModel::startForm,
                onEditForm = viewModel::editForm,
                onPick = pick,
                onSave = viewModel::saveForm,
                onRestore = viewModel::restore,
                onDialog = viewModel::open,
                onConfirm = viewModel::confirm,
                onOpenWeb = viewModel::openWeb,
                onOpenSettings = onOpenSettings,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/**
 * Naratif (web Mitra/Bank/Passages and the editor's PassagePicker): Naratif Mitra and Naratif Gotest, search, and for
 * the Mitra's own Aktif or Diarsipkan; Tulis Naratif, Ubah, Arsipkan, Pulihkan, and Hapus. Opened to pick, a tap picks.
 */
@Composable
fun PassagesScreen(
    state: PortalPageState<PassagesPage, PassageDialog>,
    query: PassageQuery,
    editor: EditorState<GroupDraft>,
    picking: Boolean,
    manager: Boolean,
    actions: PassagesActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title = stringResource(if (picking) R.string.bank_passage_pick else R.string.bank_passages),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = state.page?.let { stringResource(R.string.bank_passages_subtitle, it.passages.total) },
    ) { page ->
        if (page.readOnly) BankReadOnlyNotice(manager, actions.onOpenSettings)
        if (!page.readOnly) {
            GotestButton(
                text = stringResource(if (picking) R.string.bank_passage_write_new else R.string.bank_passage_write),
                onClick = { actions.onForm(null) },
                size = GotestButtonSize.Small,
            )
        }
        val tabs = listOf(PassageChoice.SOURCE_MITRA, PassageChoice.SOURCE_GOTEST)
        if (!page.readOnly) {
            GotestSegmentedControl(
                options =
                    listOf(
                        stringResource(R.string.bank_passages_mitra),
                        stringResource(R.string.bank_passages_gotest),
                    ),
                selectedIndex = tabs.indexOf(query.tab).coerceAtLeast(0),
                onSelect = { index -> actions.onFilter { it.copy(tab = tabs[index]) } },
            )
        }
        PassageSearch(query, picking, actions)
        val rows = page.passages.data + query.more
        if (rows.isEmpty()) Body(stringResource(emptyText(query)))
        rows.forEach { passage -> PassageCard(passage, picking, actions) }
        if (page.passages.lastPage > query.lastPage) {
            GotestButton(
                text = stringResource(R.string.bank_load_more),
                onClick = actions.onLoadMore,
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Medium,
            )
        }
    }
    PassageDialogs(state, editor, actions)
}

private fun emptyText(query: PassageQuery): Int =
    when {
        query.q.isNotBlank() -> R.string.bank_passages_no_match
        query.tab == PassageChoice.SOURCE_GOTEST -> R.string.bank_passages_no_gotest
        query.status == BankFilters.ARCHIVED -> R.string.bank_passages_no_archived
        else -> R.string.bank_passages_empty
    }

@Composable
private fun PassageSearch(
    query: PassageQuery,
    picking: Boolean,
    actions: PassagesActions,
) {
    var text by rememberSaveable(query.q) { mutableStateOf(query.q) }
    Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        GotestTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = stringResource(R.string.bank_passages_search),
            leadingIcon = GotestIcons.Linear.SearchNormal,
            onClear = {
                text = ""
                actions.onFilter { it.copy(q = "") }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { actions.onFilter { it.copy(q = text.trim()) } }),
        )
        if (!picking && query.tab == PassageChoice.SOURCE_MITRA) {
            val archived = query.status == BankFilters.ARCHIVED
            GotestButton(
                text = stringResource(if (archived) R.string.bank_archived else R.string.bank_status_active),
                onClick = {
                    actions.onFilter { it.copy(status = if (archived) BankFilters.ACTIVE else BankFilters.ARCHIVED) }
                },
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
            )
        }
    }
}

@Composable
private fun PassageCard(
    passage: PassageChoice,
    picking: Boolean,
    actions: PassagesActions,
) {
    val count = stringResource(R.string.content_questions, passage.questions)
    PortalItemCard(
        title = passageName(passage),
        onOpen = { actions.onChoose(passage) }.takeIf { picking },
        lines =
            listOfNotNull(
                passage.excerpt.takeIf {
                    passage.title != null && it.isNotBlank()
                },
                listOfNotNull(count, passage.creatorName).joinToString(" · "),
            ),
        chips =
            listOfNotNull(
                CardChip(stringResource(R.string.bank_passages_gotest_chip), GotestChipTone.Blue).takeIf {
                    passage.gotest
                },
            ),
        actions =
            if (picking || !passage.canEdit) {
                emptyList()
            } else {
                listOfNotNull(
                    CardAction(
                        stringResource(R.string.content_edit),
                        { actions.onForm(passage) },
                    ).takeIf { !passage.archived },
                    CardAction(stringResource(R.string.bank_archive), {
                        actions.onDialog(PassageDialog.Archive(passage.id))
                    }).takeIf { !passage.archived },
                    CardAction(
                        stringResource(R.string.bank_restore),
                        { actions.onRestore(passage.id) },
                    ).takeIf { passage.archived },
                    CardAction(stringResource(R.string.editor_delete), {
                        actions.onDialog(PassageDialog.Delete(passage.id))
                    }, danger = true),
                )
            },
    )
}

/** Tulis or Ubah Naratif as a sheet, and the confirmations. */
@Composable
private fun PassageDialogs(
    state: PortalPageState<PassagesPage, PassageDialog>,
    editor: EditorState<GroupDraft>,
    actions: PassagesActions,
) {
    val close = { actions.onDialog(null) }
    when (val dialog = state.dialog) {
        is PassageDialog.Form -> {
            PortalFormSheet(
                spec =
                    PortalFormSpec(
                        title =
                            stringResource(
                                if (dialog.id ==
                                    null
                                ) {
                                    R.string.bank_passage_write
                                } else {
                                    R.string.bank_passage_edit
                                },
                            ),
                        submitText = stringResource(R.string.people_save),
                        busyText = stringResource(R.string.editor_saving),
                        submitEnabled = editor.draft != null && editor.uploading == null,
                    ),
                busy = state.busy,
                onSubmit = actions.onSave,
                onDismiss = close,
                formError = state.errors[PortalPageState.FORM_ERROR] ?: state.errors["plan"],
            ) {
                val draft = editor.draft
                if (draft == null) {
                    NoticeBox(text = stringResource(R.string.editor_unsupported), tone = NoticeTone.Info)
                    GotestButton(
                        text = stringResource(R.string.editor_formula_web),
                        onClick = actions.onOpenWeb,
                        variant = GotestButtonVariant.Plain,
                        size = GotestButtonSize.Small,
                    )
                } else {
                    PassageFields(
                        PassageForm(draft, state.errors, editor.uploading),
                        actions.onEditForm,
                        actions.onPick,
                    )
                }
            }
        }

        is PassageDialog.Archive -> {
            PortalConfirm(
                title = stringResource(R.string.bank_passage_archive_title),
                message = stringResource(R.string.bank_passage_archive_text),
                confirmText = stringResource(R.string.bank_archive),
                onConfirm = actions.onConfirm,
                onDismiss = close,
                danger = true,
            )
        }

        is PassageDialog.Delete -> {
            PortalConfirm(
                title = stringResource(R.string.bank_passage_delete_title),
                message = stringResource(R.string.bank_passage_delete_text),
                confirmText = stringResource(R.string.editor_delete),
                onConfirm = actions.onConfirm,
                onDismiss = close,
                danger = true,
            )
        }

        null -> {
            Unit
        }
    }
}
