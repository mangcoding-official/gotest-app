package com.gotest.app.feature.mitra.ui.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBottomSheet
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.component.richtext.RichText
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.DiscoverFilters
import com.gotest.app.feature.mitra.domain.DiscoverPage
import com.gotest.app.feature.mitra.domain.DiscoverPlan
import com.gotest.app.feature.mitra.domain.DiscoverPreview
import com.gotest.app.feature.mitra.domain.PreviewQuestion
import com.gotest.app.feature.mitra.ui.content.SourceChip
import com.gotest.app.feature.mitra.ui.content.countText
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.DialogHeading
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalDateField
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanSelectField
import com.gotest.app.feature.mitra.ui.plans.SelectOption
import com.gotest.app.feature.ruang.domain.ExamContent
import com.gotest.app.feature.ruang.ui.work.ExamAnswerArea
import com.gotest.app.feature.ruang.ui.work.ExamImage

/**
 * The sheet open over Temukan Soal: Saring, a pratinjau, or the task of Tambah ke Rencana Belajar. In a keluarga
 * ([family]) the exams are pills on the page, so Saring leaves them out.
 */
@Composable
fun DiscoverSheets(
    state: PortalPageState<DiscoverPage, DiscoverDialog>,
    page: DiscoverPage,
    actions: DiscoverActions,
    family: Boolean = false,
) {
    when (val dialog = state.dialog) {
        is DiscoverDialog.Filter -> FilterSheet(page, dialog.draft, actions, showExam = !family)
        is DiscoverDialog.Preview -> PreviewSheet(page, dialog, actions)
        is DiscoverDialog.Add -> AddSheet(dialog, state, actions)
        null -> Unit
    }
}

/** Saring paket (web filter panel): Ujian, Topik, Jenis, Sumber; Atur ulang keeps the search and the order. */
@Composable
private fun FilterSheet(
    page: DiscoverPage,
    draft: DiscoverFilters,
    actions: DiscoverActions,
    showExam: Boolean,
) {
    val edit = actions.onEditFilter
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.discover_filter_title),
                submitText = stringResource(R.string.discover_apply),
                busyText = stringResource(R.string.discover_apply),
            ),
        busy = false,
        onSubmit = { actions.onApply(draft) },
        onDismiss = actions.onDismiss,
    ) {
        if (showExam) {
            PlanSelectField(
                label = stringResource(R.string.discover_exam),
                options =
                    listOf(SelectOption("", stringResource(R.string.discover_exam_all))) +
                        page.options.categories.map { SelectOption(it.id.toString(), it.name) },
                selected = draft.ujian?.toString() ?: "",
                onSelect = { edit(draft.copy(ujian = it.toLongOrNull(), topik = null)) },
            )
        }
        PlanSelectField(
            label = stringResource(R.string.discover_topic),
            options =
                listOf(SelectOption("", stringResource(R.string.discover_topic_all))) +
                    page.options.topics.map { SelectOption(it.id.toString(), it.name) },
            selected = draft.topik?.toString() ?: "",
            onSelect = { edit(draft.copy(topik = it.toLongOrNull())) },
        )
        // Without Try Out sekolah (a keluarga) the list holds Latihan only and has no Jenis (web Discover).
        if (actions.onSchedule != null) {
            PlanSelectField(
                label = stringResource(R.string.discover_kind),
                options =
                    listOf(
                        SelectOption("", stringResource(R.string.discover_kind_all)),
                        SelectOption(DiscoverFilters.KIND_PRACTICE, stringResource(R.string.content_mode_practice)),
                        SelectOption(DiscoverFilters.KIND_TRYOUT, stringResource(R.string.content_mode_tryout)),
                    ),
                selected = draft.jenis,
                onSelect = { edit(draft.copy(jenis = it)) },
            )
        }
        PlanSelectField(
            label = stringResource(R.string.discover_source),
            options =
                listOf(
                    SelectOption("", stringResource(R.string.discover_source_all)),
                    SelectOption(DiscoverFilters.SOURCE_GOTEST, stringResource(R.string.discover_source_gotest)),
                    SelectOption(DiscoverFilters.SOURCE_COMMUNITY, stringResource(R.string.discover_source_community)),
                ),
            selected = draft.sumber,
            onSelect = { edit(draft.copy(sumber = it)) },
        )
        GotestButton(
            text = stringResource(R.string.discover_reset),
            onClick = {
                val exam = draft.ujian.takeUnless { showExam }
                edit(
                    DiscoverFilters(
                        q = draft.q,
                        ujian = exam,
                        mapel = draft.mapel,
                        jenjang = draft.jenjang,
                        urut = draft.urut,
                    ),
                )
            },
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
    }
}

/**
 * Pratinjau of one package (web PreviewPanel): what it is, its first questions without key, or what a drawing package
 * draws from; then one main action — a Latihan to Rencana Belajar, a Try Out to Try Out sekolah.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PreviewSheet(
    page: DiscoverPage,
    dialog: DiscoverDialog.Preview,
    actions: DiscoverActions,
) {
    val card = dialog.card
    val spacing = GotestTheme.spacing
    GotestBottomSheet(onDismissRequest = actions.onDismiss) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = spacing.lg)
                    .padding(bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            DialogHeading(card.name)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                SourceChip(card.source)
                card.source.byline?.let { Body(it) }
                if (card.premium) {
                    GotestChip(text = stringResource(R.string.people_premium), tone = GotestChipTone.Yellow)
                }
            }
            val facts =
                listOfNotNull(
                    card.categoryName,
                    stringResource(R.string.content_questions, card.questionCount),
                    modeLabel(card),
                    stringResource(R.string.content_people, countText(card.users)),
                )
            Body(facts.joinToString(" · "))
            card.description?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
            PreviewBody(dialog.preview, dialog.failed)
            PreviewFooter(page, dialog, actions)
        }
    }
}

/** The first questions of a package, or what a drawing package draws from. */
@Composable
internal fun PreviewBody(
    preview: DiscoverPreview?,
    failed: Boolean,
) {
    when {
        failed -> {
            FieldError(stringResource(R.string.discover_preview_error))
        }

        preview == null -> {
            Body(stringResource(R.string.discover_preview_loading))
        }

        else -> {
            preview.questions.forEach { question -> PreviewItem(question) }
            if (preview.rules.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.discover_preview_rules),
                    style = MaterialTheme.typography.titleSmall,
                    color = GotestTheme.colors.textPrimary,
                )
                preview.rules.forEach { rule ->
                    val name = listOfNotNull(rule.subject, rule.topic).joinToString(" · ")
                    Body("$name · ${stringResource(R.string.content_questions, rule.questionCount)}")
                }
            }
        }
    }
}

/** One question as the student sees it, locked: its passage, prompt, image, and choices (web ExamQuestionView). */
@Composable
private fun PreviewItem(question: PreviewQuestion) {
    val content = remember(question) { ExamContent.of(question.type, question.contentObject) }
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        question.passage?.let { passage ->
            GotestCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = GotestTheme.colors.bgBlueSoft,
                showBorder = false,
            ) {
                passage.title?.let {
                    Text(text = it, style = MaterialTheme.typography.labelLarge, color = GotestTheme.colors.bgBlueDark)
                }
                RichText(content = passage.text, isHtml = true, style = MaterialTheme.typography.bodySmall)
                passage.mediaUrl?.let { ExamImage(url = it, description = stringResource(R.string.work_passage_image)) }
            }
        }
        GotestCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.discover_question, question.number),
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
            RichText(content = question.prompt, isHtml = true, style = MaterialTheme.typography.bodyMedium)
            question.mediaUrl?.let {
                ExamImage(url = it, description = stringResource(R.string.work_question_image, question.number))
            }
            ExamAnswerArea(content = content, answer = null, onAnswer = null)
        }
    }
}

/**
 * The main action (web footer): Mitra Plus for a Premium package (Ajukan paket in Pengaturan for the pengelola, never a
 * price, T-058 P-1), Jadwalkan Try Out, or the plan to add a Latihan to.
 */
@Composable
private fun PreviewFooter(
    page: DiscoverPage,
    dialog: DiscoverDialog.Preview,
    actions: DiscoverActions,
) {
    val card = dialog.card
    when {
        card.premium && !page.plus -> {
            Body(stringResource(R.string.discover_plus_text))
            if (page.isManager) {
                FooterButton(stringResource(R.string.settings_request), actions.onOpenSettings, plain = true)
            }
        }

        card.tryout -> {
            actions.onSchedule?.let { schedule ->
                FooterButton(stringResource(R.string.sessions_schedule), { schedule(card.id) })
            }
        }

        page.plans.isEmpty() -> {
            if (page.canCreatePlan) {
                Body(stringResource(R.string.discover_no_plan))
                FooterButton(stringResource(R.string.discover_open_plans), actions.onOpenPlans, plain = true)
            } else {
                Body(stringResource(R.string.discover_plan_closed))
            }
        }

        else -> {
            if (page.plans.size > 1) {
                PlanSelectField(
                    label = stringResource(R.string.discover_plan),
                    options = page.plans.map { SelectOption(it.id.toString(), it.title) },
                    selected = dialog.planId?.toString(),
                    onSelect = { actions.onPickPlan(it.toLongOrNull()) },
                    placeholder = stringResource(R.string.discover_plan_pick),
                )
            }
            FooterButton(stringResource(R.string.discover_add), actions.onOpenAdd, enabled = dialog.planId != null)
        }
    }
    FooterButton(stringResource(R.string.content_close), actions.onDismiss, plain = true)
}

@Composable
private fun FooterButton(
    text: String,
    onClick: () -> Unit,
    plain: Boolean = false,
    enabled: Boolean = true,
) {
    GotestButton(
        text = text,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        variant = if (plain) GotestButtonVariant.Plain else GotestButtonVariant.Filled,
        size = GotestButtonSize.Medium,
        enabled = enabled,
    )
}

/**
 * The task a Latihan package becomes: its title, the day to work it, and its due date (empty = that Sunday). With more
 * than one of [plans] the plan is chosen here too (a keluarga).
 */
@Composable
internal fun AddSheet(
    dialog: DiscoverDialog.Add,
    state: PortalPageState<DiscoverPage, DiscoverDialog>,
    actions: DiscoverActions,
    plans: List<DiscoverPlan> = emptyList(),
) {
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.discover_add),
                submitText = stringResource(R.string.discover_add_submit),
                busyText = stringResource(R.string.people_saving),
                description = dialog.card.name,
            ),
        busy = state.busy,
        onSubmit = actions.onSubmitAdd,
        onDismiss = actions.onDismiss,
        formError =
            state.error("plan_id")
                ?: state.error("package_id")
                ?: state.error("type")
                ?: state.error("min_score")
                ?: state.error(PortalPageState.FORM_ERROR),
    ) {
        if (plans.size > 1) {
            PlanSelectField(
                label = stringResource(R.string.discover_plan),
                options = plans.map { SelectOption(it.id.toString(), it.title) },
                selected = dialog.planId.toString(),
                onSelect = { actions.onEditAdd(dialog.copy(planId = it.toLong())) },
            )
        }
        GotestTextField(
            value = dialog.title,
            onValueChange = { actions.onEditAdd(dialog.copy(title = it.take(TITLE_MAX))) },
            label = stringResource(R.string.plans_task_title),
            supportingText = state.error("title"),
            isError = state.error("title") != null,
        )
        PortalDateField(
            label = stringResource(R.string.plans_task_work),
            value = dialog.workOn,
            onValueChange = { actions.onEditAdd(dialog.copy(workOn = it)) },
            error = state.error("work_on"),
        )
        PortalDateField(
            label = stringResource(R.string.plans_task_due),
            value = dialog.dueOn,
            onValueChange = { actions.onEditAdd(dialog.copy(dueOn = it)) },
            error = state.error("due_on"),
            clearable = true,
        )
        Body(stringResource(R.string.plans_task_due_hint))
    }
}

private const val TITLE_MAX = 120
