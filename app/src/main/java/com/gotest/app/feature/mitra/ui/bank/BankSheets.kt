package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.feature.mitra.domain.BankFilters
import com.gotest.app.feature.mitra.domain.BankPage
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.ui.exams.questionTypeLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import com.gotest.app.feature.mitra.ui.plans.PlanPills
import com.gotest.app.feature.mitra.ui.plans.PlanRadioRow
import com.gotest.app.feature.mitra.ui.plans.PlanSelectField
import com.gotest.app.feature.mitra.ui.plans.SelectOption

/** The sheet or confirmation open over the list. */
@Composable
fun BankDialogs(
    state: PortalPageState<BankPage, BankDialog>,
    list: BankListState,
    maker: TopicMakerState,
    family: Boolean,
    actions: BankActions,
) {
    val page = state.page ?: return
    val close = { actions.onDialog(null) }
    when (val dialog = state.dialog) {
        is BankDialog.Filter -> {
            FilterSheet(page, dialog.draft, family, actions)
        }

        is BankDialog.Archive -> {
            PortalConfirm(
                title =
                    if (dialog.ids.size == 1 && !list.selecting) {
                        stringResource(R.string.bank_archive_title)
                    } else {
                        stringResource(R.string.bank_archive_many_title, dialog.ids.size)
                    },
                message = stringResource(R.string.bank_archive_text),
                confirmText = stringResource(R.string.bank_archive),
                onConfirm = actions.onConfirmArchive,
                onDismiss = close,
                danger = true,
            )
        }

        BankDialog.Move -> {
            TopicPickerSheet(
                topics = maker.with(page.topics),
                selected = null,
                maker = maker,
                actions = TopicPickerActions(actions.onMove, actions.onCreateTopic, close),
                title = stringResource(R.string.bank_move_title, list.selected.size),
            )
        }

        is BankDialog.Place -> {
            PlaceSheet(page, dialog, state, actions)
        }

        null -> {
            Unit
        }
    }
}

/** Saring soal (web): kategori, mata pelajaran, topik, tipe, pembuat, status, and Tanpa topik. */
@Composable
private fun FilterSheet(
    page: BankPage,
    draft: BankFilters,
    family: Boolean,
    actions: BankActions,
) {
    val edit = { next: BankFilters -> actions.onDialog(BankDialog.Filter(next)) }
    val all = stringResource(R.string.bank_filter_all)
    val everyone = if (family) R.string.family_bank_everyone else R.string.bank_filter_everyone
    PortalFormSheet(
        spec = PortalFormSpec(stringResource(R.string.bank_filter_title), stringResource(R.string.bank_apply), ""),
        busy = false,
        onSubmit = { actions.onApply(draft) },
        onDismiss = { actions.onDialog(null) },
    ) {
        if (!draft.tanpaTopik) TopicFilters(page, draft, edit)
        val types = QuestionDraft.TYPES.map { SelectOption(it, questionTypeLabel(it)) }
        PlanSelectField(
            label = stringResource(R.string.editor_type),
            options = listOf(SelectOption("", all)) + types,
            selected = draft.tipe,
            onSelect = { edit(draft.copy(tipe = it)) },
        )
        PlanPills(
            label = stringResource(R.string.bank_filter_creator),
            options =
                listOf(
                    SelectOption("", stringResource(everyone)),
                    SelectOption(MINE, stringResource(R.string.bank_filter_me)),
                ),
            selected = if (draft.saya) MINE else "",
            onSelect = { edit(draft.copy(saya = it == MINE)) },
        )
        PlanPills(
            label = stringResource(R.string.bank_filter_status),
            options =
                listOf(
                    SelectOption(BankFilters.ACTIVE, stringResource(R.string.bank_status_active)),
                    SelectOption(BankFilters.ARCHIVED, stringResource(R.string.bank_archived)),
                ),
            selected = draft.status,
            onSelect = { edit(draft.copy(status = it)) },
        )
        PlanCheckRow(
            label = stringResource(R.string.bank_no_topic),
            checked = draft.tanpaTopik,
            onToggle = {
                edit(
                    draft.copy(tanpaTopik = !draft.tanpaTopik, kategori = null, mapel = null, topik = null),
                )
            },
        )
        GotestButton(
            text = stringResource(R.string.bank_filter_reset),
            onClick = { edit(BankFilters(q = draft.q)) },
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
    }
}

/** Kategori, Mata pelajaran, and Topik of Saring soal, each narrowed by the one above it. */
@Composable
private fun TopicFilters(
    page: BankPage,
    draft: BankFilters,
    edit: (BankFilters) -> Unit,
) {
    val topics = page.topics
    val all = stringResource(R.string.bank_filter_all)
    val categories =
        topics.distinctBy { it.categoryId }.map {
            SelectOption(
                it.categoryId.toString(),
                it.category,
            )
        }
    PlanSelectField(
        label = stringResource(R.string.bank_topic_category),
        options = listOf(SelectOption("", all)) + categories,
        selected = draft.kategori?.toString().orEmpty(),
        onSelect = { edit(draft.copy(kategori = it.toLongOrNull(), mapel = null, topik = null)) },
    )
    val subjects =
        topics
            .filter { draft.kategori == null || it.categoryId == draft.kategori }
            .distinctBy { it.subjectId }
            .map { SelectOption(it.subjectId.toString(), it.subject) }
    PlanSelectField(
        label = stringResource(R.string.bank_topic_subject),
        options = listOf(SelectOption("", all)) + subjects,
        selected = draft.mapel?.toString().orEmpty(),
        onSelect = { edit(draft.copy(mapel = it.toLongOrNull(), topik = null)) },
    )
    val leaves =
        topics
            .filter {
                (draft.kategori == null || it.categoryId == draft.kategori) &&
                    (draft.mapel == null || it.subjectId == draft.mapel)
            }.map { SelectOption(it.id.toString(), it.topic) }
    PlanSelectField(
        label = stringResource(R.string.bank_topic),
        options = listOf(SelectOption("", all)) + leaves,
        selected = draft.topik?.toString().orEmpty(),
        onSelect = { edit(draft.copy(topik = it.toLongOrNull())) },
    )
}

/**
 * "Masukkan ke paket…" (web PlaceDialog): a draft Latihan or Try Out (a Try Out: its section), or a new package with
 * these questions.
 */
@Composable
private fun PlaceSheet(
    page: BankPage,
    dialog: BankDialog.Place,
    state: PortalPageState<BankPage, BankDialog>,
    actions: BankActions,
) {
    val chosen = page.drafts.firstOrNull { it.id == dialog.packageId }
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.bank_place_title, dialog.ids.size),
                submitText = stringResource(R.string.bank_place_submit),
                busyText = stringResource(R.string.bank_placing),
                submitEnabled = chosen != null,
            ),
        busy = state.busy,
        onSubmit = actions.onPlace,
        onDismiss = { actions.onDialog(null) },
        formError = state.errors.values.firstOrNull(),
    ) {
        if (page.drafts.isEmpty()) Body(stringResource(R.string.bank_place_none))
        page.drafts.forEach { draft ->
            val kind =
                stringResource(
                    if (draft.mode ==
                        BuilderPage.MODE_TRYOUT
                    ) {
                        R.string.content_mode_tryout
                    } else {
                        R.string.content_mode_practice
                    },
                )
            PlanRadioRow("${draft.name} · $kind", draft.id == dialog.packageId, {
                actions.onEditPlace(dialog.copy(packageId = draft.id, section = 0))
            })
        }
        if (chosen?.mode == BuilderPage.MODE_TRYOUT && chosen.sections.isNotEmpty()) {
            PlanPills(
                label = stringResource(R.string.build_section),
                options = chosen.sections.mapIndexed { index, title -> SelectOption(index.toString(), title) },
                selected = dialog.section.toString(),
                onSelect = { actions.onEditPlace(dialog.copy(section = it.toIntOrNull() ?: 0)) },
            )
        }
        Body(stringResource(R.string.bank_place_new))
        GotestButton(
            text = stringResource(R.string.content_mode_practice),
            onClick = {
                actions.onDialog(null)
                actions.navigation.onBuild(false, dialog.ids)
            },
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
        GotestButton(
            text = stringResource(R.string.content_mode_tryout),
            onClick = {
                actions.onDialog(null)
                actions.navigation.onBuild(true, dialog.ids)
            },
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
    }
}

private const val MINE = "saya"
