package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.BankSentences
import com.gotest.app.feature.mitra.domain.MitraBankLibraryRepository
import com.gotest.app.feature.mitra.domain.TopicsPage
import com.gotest.app.feature.mitra.domain.said
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import com.gotest.app.feature.mitra.ui.plans.PlanSelectField
import com.gotest.app.feature.mitra.ui.plans.SelectOption
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** A row of the tree: its level (`kategori`, `mapel`, `topik`), id, name, and questions. */
data class TopicRow(
    val level: String,
    val id: Long,
    val name: String,
    val questions: Int,
)

/** Ganti nama, Gabungkan ke…, Hapus, and Salin topik Gotest, with what is typed or picked. */
sealed interface TopicDialog {
    data class Rename(
        val row: TopicRow,
        val name: String,
    ) : TopicDialog

    data class Merge(
        val row: TopicRow,
        val target: Long?,
    ) : TopicDialog

    data class Delete(
        val row: TopicRow,
    ) : TopicDialog

    data class Copy(
        val categoryId: Long?,
    ) : TopicDialog
}

/**
 * Kategori & Topik (web Mitra/Bank/Topics, T-059): the Mitra's categories, subjects, and topics with their questions.
 * The pengelola renames, merges a topic, deletes an empty row, and copies a Gotest category's topics (K-3).
 */
@HiltViewModel
class TopicsViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val library: MitraBankLibraryRepository,
    ) : PortalPageViewModel<TopicsPage, TopicDialog>() {
        val code: String = checkNotNull(savedStateHandle["code"])
        val manager: Boolean = savedStateHandle["manager"] ?: true

        init {
            start()
        }

        override suspend fun fetch(): Result<TopicsPage> = library.topics(code)

        fun edit(dialog: TopicDialog) = updateState { it.copy(dialog = dialog) }

        /** The confirmed or submitted dialog. */
        fun submit() {
            when (val dialog = state.value.dialog) {
                is TopicDialog.Rename -> {
                    rename(dialog)
                }

                is TopicDialog.Merge -> {
                    dialog.target?.let { target ->
                        write(FIELDS, { library.mergeTopic(code, dialog.row.id, target) })
                    }
                }

                is TopicDialog.Delete -> {
                    remove(dialog.row)
                }

                is TopicDialog.Copy -> {
                    dialog.categoryId?.let { category ->
                        write(FIELDS, { library.copyGotestTopics(code, category) })
                    }
                }

                null -> {
                    Unit
                }
            }
        }

        private fun rename(dialog: TopicDialog.Rename) {
            val row = dialog.row
            write(
                FIELDS,
                { library.renameTopic(code, row.level, row.id, dialog.name.trim()).said(BankSentences.RENAMED) },
            )
        }

        private fun remove(row: TopicRow) =
            write(FIELDS, { library.deleteTopic(code, row.level, row.id).said(BankSentences.REMOVED) })

        private companion object {
            val FIELDS = setOf("name", "target", "categoryId", "plan")
        }
    }

@Composable
fun TopicsRoute(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TopicsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    TopicsScreen(
        state = state,
        manager = viewModel.manager,
        frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
        onDialog = viewModel::open,
        onEdit = viewModel::edit,
        onSubmit = viewModel::submit,
        onOpenSettings = onOpenSettings,
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** Kategori & Topik as a tree of cards: each category with its subjects, each subject with its topics. */
@Composable
fun TopicsScreen(
    state: PortalPageState<TopicsPage, TopicDialog>,
    manager: Boolean,
    frame: PortalFrameActions,
    onDialog: (TopicDialog?) -> Unit,
    onEdit: (TopicDialog) -> Unit,
    onSubmit: () -> Unit,
    onOpenSettings: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = stringResource(R.string.bank_topics),
        state = state,
        actions = frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = page?.takeIf { !it.canManage && !it.readOnly }?.let { stringResource(R.string.bank_topics_teacher) },
    ) { loaded ->
        if (loaded.readOnly) BankReadOnlyNotice(manager, onOpenSettings)
        if (loaded.canManage && loaded.gotestCategories.isNotEmpty()) {
            GotestButton(
                text = stringResource(R.string.bank_topics_copy),
                onClick = { onDialog(TopicDialog.Copy(null)) },
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
            )
        }
        if (loaded.tree.isEmpty()) Body(stringResource(R.string.bank_topics_empty))
        loaded.tree.forEach { category ->
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
                TopicLine(
                    TopicRow(LEVEL_CATEGORY, category.id, category.name, category.questions),
                    loaded.canManage,
                    onDialog,
                    strong = true,
                )
                category.subjects.forEach { subject ->
                    TopicLine(
                        TopicRow(LEVEL_SUBJECT, subject.id, subject.name, subject.questions),
                        loaded.canManage,
                        onDialog,
                    )
                    Column(modifier = Modifier.padding(start = GotestTheme.spacing.lg)) {
                        subject.topics.forEach { topic ->
                            TopicLine(
                                TopicRow(LEVEL_TOPIC, topic.id, topic.name, topic.questions),
                                loaded.canManage,
                                onDialog,
                            )
                        }
                    }
                }
            }
        }
    }
    if (page != null) TopicDialogs(state, onDialog, onEdit, onSubmit)
}

@Composable
private fun TopicLine(
    row: TopicRow,
    canManage: Boolean,
    onDialog: (TopicDialog?) -> Unit,
    strong: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
    ) {
        Text(
            text = row.name,
            modifier = Modifier.weight(1f),
            style = if (strong) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = GotestTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.content_questions, row.questions),
            style = MaterialTheme.typography.bodySmall,
            color = GotestTheme.colors.textSecondary,
        )
        if (canManage) {
            MoreMenu(
                actions =
                    listOfNotNull(
                        CardAction(
                            stringResource(R.string.bank_topics_rename),
                            { onDialog(TopicDialog.Rename(row, row.name)) },
                        ),
                        CardAction(
                            stringResource(R.string.bank_topics_merge),
                            { onDialog(TopicDialog.Merge(row, null)) },
                        ).takeIf { row.level == LEVEL_TOPIC },
                        CardAction(
                            stringResource(R.string.editor_delete),
                            { onDialog(TopicDialog.Delete(row)) },
                            danger = true,
                        ),
                    ),
                label = stringResource(R.string.bank_topics_actions, row.name),
            )
        }
    }
}

@Composable
private fun TopicDialogs(
    state: PortalPageState<TopicsPage, TopicDialog>,
    onDialog: (TopicDialog?) -> Unit,
    onEdit: (TopicDialog) -> Unit,
    onSubmit: () -> Unit,
) {
    val page = state.page ?: return
    val sheet = TopicSheet(state, onEdit, onSubmit) { onDialog(null) }
    when (val dialog = state.dialog) {
        is TopicDialog.Rename -> RenameSheet(dialog, sheet)
        is TopicDialog.Merge -> MergeSheet(page, dialog, sheet)
        is TopicDialog.Delete -> DeleteConfirm(dialog, sheet)
        is TopicDialog.Copy -> CopySheet(page, dialog, sheet)
        null -> Unit
    }
}

/** What every sheet of the topics page shares: its state, edits, the submit, and the close. */
private class TopicSheet(
    val state: PortalPageState<TopicsPage, TopicDialog>,
    val onEdit: (TopicDialog) -> Unit,
    val onSubmit: () -> Unit,
    val close: () -> Unit,
) {
    val error: String? get() = state.errors.values.firstOrNull()
}

/** Ganti nama of a category, subject, or topic. */
@Composable
private fun RenameSheet(
    dialog: TopicDialog.Rename,
    sheet: TopicSheet,
) {
    PortalFormSheet(
        spec =
            PortalFormSpec(
                stringResource(R.string.bank_topics_rename_title, levelWord(dialog.row.level)),
                stringResource(R.string.people_save),
                stringResource(R.string.editor_saving),
            ),
        busy = sheet.state.busy,
        onSubmit = sheet.onSubmit,
        onDismiss = sheet.close,
    ) {
        GotestTextField(
            value = dialog.name,
            onValueChange = { sheet.onEdit(dialog.copy(name = it.take(NAME_MAX))) },
            label = stringResource(R.string.bank_topics_name),
            supportingText = sheet.error,
            isError = sheet.error != null,
        )
        if (dialog.row.questions > 0) Body(stringResource(R.string.bank_topics_rename_hint, dialog.row.questions))
    }
}

/** Gabungkan ke…: the topic's questions move to another topic, then it goes. */
@Composable
private fun MergeSheet(
    page: TopicsPage,
    dialog: TopicDialog.Merge,
    sheet: TopicSheet,
) {
    PortalFormSheet(
        spec =
            PortalFormSpec(
                stringResource(R.string.bank_topics_merge_title, dialog.row.name),
                stringResource(R.string.bank_topics_merge_submit),
                stringResource(R.string.editor_saving),
                submitEnabled = dialog.target != null,
            ),
        busy = sheet.state.busy,
        onSubmit = sheet.onSubmit,
        onDismiss = sheet.close,
    ) {
        Body(stringResource(R.string.bank_topics_merge_text, dialog.row.questions))
        PlanSelectField(
            label = stringResource(R.string.bank_topics_target),
            options = page.topics.filter { it.id != dialog.row.id }.map { SelectOption(it.id.toString(), it.label) },
            selected = dialog.target?.toString(),
            onSelect = { sheet.onEdit(dialog.copy(target = it.toLongOrNull())) },
            placeholder = stringResource(R.string.bank_topic_pick),
            error = sheet.error,
        )
    }
}

/** Hapus of an empty row; one with questions says to move them first, with Tutup only. */
@Composable
private fun DeleteConfirm(
    dialog: TopicDialog.Delete,
    sheet: TopicSheet,
) {
    val used = dialog.row.questions > 0
    val text =
        if (used) {
            stringResource(R.string.bank_topics_delete_used, dialog.row.questions)
        } else {
            stringResource(R.string.bank_topics_delete_text)
        }
    PortalConfirm(
        title = stringResource(R.string.bank_topics_delete_title, levelWord(dialog.row.level), dialog.row.name),
        message = sheet.error ?: text,
        confirmText = stringResource(if (used) R.string.content_close else R.string.editor_delete),
        onConfirm = if (used) sheet.close else sheet.onSubmit,
        onDismiss = sheet.close,
        danger = !used,
    )
}

/** Salin topik Gotest (K-3): one Gotest category's subjects and topics become the Mitra's own. */
@Composable
private fun CopySheet(
    page: TopicsPage,
    dialog: TopicDialog.Copy,
    sheet: TopicSheet,
) {
    PortalFormSheet(
        spec =
            PortalFormSpec(
                stringResource(R.string.bank_topics_copy),
                stringResource(R.string.bank_topics_copy_submit),
                stringResource(R.string.bank_topics_copying),
                description = stringResource(R.string.bank_topics_copy_text),
                submitEnabled = dialog.categoryId != null,
            ),
        busy = sheet.state.busy,
        onSubmit = sheet.onSubmit,
        onDismiss = sheet.close,
    ) {
        PlanSelectField(
            label = stringResource(R.string.bank_topics_gotest_category),
            options = page.gotestCategories.map { SelectOption(it.id.toString(), it.name) },
            selected = dialog.categoryId?.toString(),
            onSelect = { sheet.onEdit(dialog.copy(categoryId = it.toLongOrNull())) },
            placeholder = stringResource(R.string.bank_topics_pick_category),
            error = sheet.error,
        )
    }
}

@Composable
private fun levelWord(level: String): String =
    stringResource(
        when (level) {
            LEVEL_CATEGORY -> R.string.bank_level_category
            LEVEL_SUBJECT -> R.string.bank_level_subject
            else -> R.string.bank_level_topic
        },
    )

private const val LEVEL_CATEGORY = "kategori"
private const val LEVEL_SUBJECT = "mapel"
private const val LEVEL_TOPIC = "topik"
private const val NAME_MAX = 100
