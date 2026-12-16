package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestSegmentedControl
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.ObserveAsEvents
import com.gotest.app.feature.mitra.domain.AiDraft
import com.gotest.app.feature.mitra.domain.AiForm
import com.gotest.app.feature.mitra.domain.AiOptions
import com.gotest.app.feature.mitra.domain.AiSource
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.QuestionDraft
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.exams.ImageErrorEffect
import com.gotest.app.feature.mitra.ui.exams.ImageTarget
import com.gotest.app.feature.mitra.ui.exams.rememberImagePicker
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import com.gotest.app.feature.mitra.ui.plans.PlanRadioRow
import com.gotest.app.feature.mitra.ui.plans.PlanSelectField
import com.gotest.app.feature.mitra.ui.plans.SelectOption
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/** Everything Buat dengan AI does. */
data class AiActions(
    val frame: PortalFrameActions,
    val onSettings: ((AiSettings) -> AiSettings) -> Unit = {},
    val onGenerate: (Int?) -> Unit = {},
    val onProceed: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onRevise: (List<Long>, Boolean) -> Unit = { _, _ -> },
    val onSave: (AiDraft) -> Unit = {},
    val onSaveMany: (Boolean) -> Unit = {},
    val onDiscard: (AiDraft) -> Unit = {},
    val onEdit: (AiDraft?) -> Unit = {},
    val onEditDraft: (QuestionDraft) -> Unit = {},
    val onSaveEdit: () -> Unit = {},
    val onPick: (ImageTarget) -> Unit = {},
    val onAgain: () -> Unit = {},
    val onCreateTopic: (TopicFields) -> Unit = {},
    /** Lihat or Lihat perkembangan: follows a generation made in the background. */
    val onFollow: (Long) -> Unit = {},
    /** Riwayat Buat dengan AI of this bank or paper. */
    val onOpenHistory: () -> Unit = {},
    /** "Pakai kunci sendiri": the Mitra's Kunci AI, for a pengelola. */
    val onOpenAiKeys: () -> Unit = {},
    /** "Jadikan Latihan" of a keluarga, with the ids of the ticked drafts (T-071 D5). */
    val onMakePractice: (Set<Long>) -> Unit = {},
    /** The other ways to give a Latihan when the credit is out: from Gotest's questions, or written. */
    val onGiveGotest: () -> Unit = {},
    val onWrite: () -> Unit = {},
)

/** Where Buat dengan AI of a keluarga leads besides the pages every Mitra has (T-071 D5). */
data class FamilyAiNavigation(
    val onReview: (List<Long>) -> Unit = {},
    val onGiveGotest: () -> Unit = {},
    val onWrite: () -> Unit = {},
)

/** What the AI page shows besides its options. */
data class AiView(
    val settings: AiSettings,
    val work: AiWork,
    val run: AiRunState,
    val maker: TopicMakerState,
    val target: AiTarget,
    val words: PortalWords,
    /** A pengelola, who may open the Mitra's Kunci AI. */
    val manager: Boolean = false,
    /** The questions already saved from here for the Latihan of a keluarga. */
    val saved: Int = 0,
) {
    val toBank: Boolean get() = target == AiTarget.Bank || settings.toBank

    /** A keluarga at its own Bank Soal: written like a message, with "Jadikan Latihan" (T-071 D5). */
    val familyBank: Boolean get() = words.family && target == AiTarget.Bank
}

@Composable
fun AiRoute(
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAiKeys: () -> Unit = {},
    familyNavigation: FamilyAiNavigation = FamilyAiNavigation(),
    viewModel: AiViewModel = hiltViewModel(),
    childrenViewModel: FamilyChildrenViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val work by viewModel.work.collectAsStateWithLifecycle()
    val run by viewModel.runner.state.collectAsStateWithLifecycle()
    val maker by viewModel.topicMaker.state.collectAsStateWithLifecycle()
    val saved by viewModel.practice.basket.ids
        .collectAsStateWithLifecycle()
    val children by childrenViewModel.children.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    ObserveAsEvents(viewModel.practice.basket.review, familyNavigation.onReview)
    ImageErrorEffect(work.editor.imageError, snackbar, viewModel::clearImageError)
    val pick = rememberImagePicker { target, uri -> viewModel.upload(uri, target) }
    // Buat di latar belakang: its state is asked only while this screen is shown.
    LifecycleResumeEffect(viewModel) {
        viewModel.follower.setShown(true)
        onPauseOrDispose { viewModel.follower.setShown(false) }
    }
    val view =
        AiView(
            settings,
            work,
            run,
            maker,
            viewModel.target,
            portalWords(viewModel.family),
            viewModel.manager,
            saved.size,
        )
    val frame =
        PortalFrameActions(
            { if (work.editing != null) viewModel.startEdit(null) else onBack() },
            viewModel::retry,
            viewModel::pullRefresh,
        )
    val actions =
        aiActions(viewModel, frame, pick).copy(
            onOpenHistory = onOpenHistory,
            onOpenAiKeys = onOpenAiKeys,
            onGiveGotest = familyNavigation.onGiveGotest,
            onWrite = familyNavigation.onWrite,
        )
    if (view.familyBank) {
        FamilyAiScreen(state, view, children, actions, snackbar, modifier)
    } else {
        AiScreen(state, view, actions, snackbar, modifier)
    }
}

/** What the page does through its view model. */
private fun aiActions(
    viewModel: AiViewModel,
    frame: PortalFrameActions,
    pick: (ImageTarget) -> Unit,
) = AiActions(
    frame = frame,
    onSettings = viewModel::settings,
    onGenerate = viewModel::generate,
    onProceed = viewModel::proceed,
    onCancel = viewModel.runner::cancel,
    onRevise = viewModel::revise,
    onSave = viewModel::saveAsIs,
    onSaveMany = viewModel::saveMany,
    onDiscard = viewModel::discard,
    onEdit = viewModel::startEdit,
    onEditDraft = viewModel::editDraft,
    onSaveEdit = viewModel::saveEdit,
    onPick = pick,
    onAgain = viewModel::again,
    onCreateTopic = { fields ->
        viewModel.topicMaker.make(fields) { topic -> viewModel.settings { it.copy(topicId = topic.id) } }
    },
    onFollow = { id -> viewModel.follower.follow(id, waitFirst = false) },
    onMakePractice = viewModel.practice::make,
)

/**
 * Buat dengan AI (web Mitra/Bank/Ai and AiGeneratePanel): where the drafts go, the request form, the steps while it
 * runs, and the drafts to save, change, fix, or throw away.
 */
@Composable
fun AiScreen(
    state: PortalPageState<AiWorkPage, Unit>,
    view: AiView,
    actions: AiActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val subtitle = if (view.target == AiTarget.Bank) R.string.bank_title else R.string.ai_subtitle_paper
    PortalPageFrame(
        title = stringResource(R.string.bank_ai),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = stringResource(subtitle),
        topActions = { AiHistoryButton(state.page, view, actions) },
    ) { page ->
        if (view.work.editing != null) {
            AiEditForm(view, state.busy, actions)
        } else {
            AiWorkArea(page, view, state.busy, actions) { picking = true }
        }
    }
    state.page?.takeIf { picking }?.let { page -> AiTopicSheet(page, view, actions) { picking = false } }
}

/** "Riwayat" in the top bar, when this place has one and no draft is being changed. */
@Composable
internal fun AiHistoryButton(
    page: AiWorkPage?,
    view: AiView,
    actions: AiActions,
) {
    if (page?.ai?.historyUrl == null || view.work.editing != null) return
    GotestButton(
        text = stringResource(R.string.ai_history),
        onClick = actions.onOpenHistory,
        variant = GotestButtonVariant.Text,
        size = GotestButtonSize.Small,
    )
}

/** The topic the drafts are saved under. */
@Composable
internal fun AiTopicSheet(
    page: AiWorkPage,
    view: AiView,
    actions: AiActions,
    onClose: () -> Unit,
) {
    TopicPickerSheet(
        topics = view.maker.with(page.topics),
        selected = view.settings.topicId,
        maker = view.maker,
        actions =
            TopicPickerActions(
                onPick = { id ->
                    actions.onSettings { it.copy(topicId = id) }
                    onClose()
                },
                onCreate = { fields ->
                    actions.onCreateTopic(fields)
                    onClose()
                },
                onDismiss = onClose,
            ),
    )
}

/** Where the drafts go, then the form, the steps, or the drafts. */
@Composable
private fun AiWorkArea(
    page: AiWorkPage,
    view: AiView,
    busy: Boolean,
    actions: AiActions,
    onPickTopic: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
        if (view.target is AiTarget.Paper && page.ai.bankTarget) {
            Body(stringResource(R.string.ai_save_to))
            GotestSegmentedControl(
                options = listOf(stringResource(R.string.ai_to_paper), stringResource(R.string.ai_to_bank)),
                selectedIndex = if (view.settings.toBank) 1 else 0,
                onSelect = { index -> actions.onSettings { it.copy(toBank = index == 1) } },
            )
        }
        if (page.ai.closed) {
            NoticeBox(text = stringResource(R.string.ai_no_key), tone = NoticeTone.Info)
            if (view.manager) AiOwnKeyButton(actions.onOpenAiKeys)
            return@Column
        }
        val retryNote = stringResource(retryNote(view.settings.form.sourceFor(page.ai)))
        if (view.run.running || view.run.steps.isNotEmpty()) AiProgress(view.run, retryNote, actions.onCancel)
        val generation = view.work.generation
        // The bank topic is only used when saving, so it is chosen with the drafts (T-063 B4, peta A-04).
        if (view.toBank && generation != null && !view.run.running) {
            TopicFieldRow(
                topics = view.maker.with(page.topics),
                value = view.settings.topicId,
                onOpen = onPickTopic,
                label = stringResource(R.string.ai_save_topic),
                hint = stringResource(R.string.ai_save_topic_hint),
            )
        }
        when {
            view.run.running -> Unit
            generation == null -> AiRequestForm(page, view, actions)
            else -> AiDrafts(generation, view, busy, actions)
        }
    }
}

/**
 * The request form (web AiGeneratePanel `form`), in the order of T-063 B2: the credit, what the questions are about,
 * how many and which form, Pengaturan lanjutan (closed), how to wait, then Buat soal with why it cannot be pressed yet.
 */
@Composable
private fun AiRequestForm(
    page: AiWorkPage,
    view: AiView,
    actions: AiActions,
) {
    val options = page.ai
    val form = view.settings.form
    val edit = { next: AiForm -> actions.onSettings { it.copy(form = next) } }
    val source = form.sourceFor(options)
    if (source == AiSource.Credit) AiCreditCard(options, view.settings)
    if (view.manager) AiOwnKeyButton(actions.onOpenAiKeys)
    GotestTextField(
        value = form.topic,
        onValueChange = { edit(form.copy(topic = it.take(TOPIC_MAX))) },
        label = stringResource(R.string.ai_ask),
        placeholder = stringResource(R.string.ai_topic_placeholder),
    )
    AiAmountFields(page, form, edit)
    var advanced by rememberSaveable { mutableStateOf(false) }
    AiAdvancedToggle(open = advanced, onToggle = { advanced = !advanced })
    if (advanced) AiAdvancedFields(page, view, actions)
    AiRunModeChoice(form, edit)
    if (options.remainingToday < form.countValue) Body(stringResource(R.string.ai_today, options.remainingToday))
    val place = stringResource(if (view.toBank) R.string.bank_title else R.string.ai_place_paper)
    val explained = options.withExplanation || view.toBank
    Body(stringResource(if (explained) R.string.ai_intro_explained else R.string.ai_intro, place))
    AiFormEnd(page, view, actions)
}

/** The fields of Pengaturan lanjutan: what pays and the model, the style, and the check. */
@Composable
internal fun AiAdvancedFields(
    page: AiWorkPage,
    view: AiView,
    actions: AiActions,
) {
    val form = view.settings.form
    val source = form.sourceFor(page.ai)
    val edit = { next: AiForm -> actions.onSettings { it.copy(form = next) } }
    AiSourceFields(page.ai, form, source, edit)
    AiStyleFields(page.ai, form, edit)
    AiCheckFields(page, view, source, edit)
}

/** Kredit Gotest or one's own key, and the model or key (inside Pengaturan lanjutan). */
@Composable
private fun AiSourceFields(
    options: AiOptions,
    form: AiForm,
    source: AiSource,
    edit: (AiForm) -> Unit,
) {
    if (form.choosesSource(options)) {
        val sources = listOf(AiSource.Credit, AiSource.Key)
        GotestSegmentedControl(
            options = listOf(stringResource(R.string.ai_credit), stringResource(R.string.ai_key)),
            selectedIndex = sources.indexOf(source),
            onSelect = { edit(form.copy(source = sources[it])) },
        )
    } else if (source == AiSource.Key) {
        Body(stringResource(R.string.ai_using_key))
    }
    if (source == AiSource.Credit && options.credit.models.size == 1) {
        // One choice is shown as text, not as a field that opens nothing (peta A-05).
        val only = options.credit.models.first()
        val name = only.label ?: only.choiceLabel ?: stringResource(R.string.ai_choice_n, 1)
        Body(stringResource(R.string.ai_model_only, name))
    } else if (source == AiSource.Credit) {
        PlanSelectField(
            label = stringResource(R.string.ai_model),
            options =
                options.credit.models.mapIndexed { index, model ->
                    SelectOption(
                        model.key,
                        model.label ?: model.choiceLabel ?: stringResource(R.string.ai_choice_n, index + 1),
                    )
                },
            selected = form.creditModelOf(options)?.key,
            onSelect = { edit(form.copy(creditModel = it)) },
        )
    } else {
        PlanSelectField(
            label = stringResource(R.string.ai_key_field),
            options = options.keys.map { SelectOption(it.id.toString(), it.label) },
            selected = form.credentialId.toString(),
            onSelect = { id ->
                val key = options.keys.firstOrNull { it.id.toString() == id }
                edit(
                    form.copy(
                        credentialId = key?.id ?: 0,
                        model =
                            options
                                .modelsOf(key?.provider)
                                .firstOrNull()
                                ?.model
                                .orEmpty(),
                    ),
                )
            },
        )
        val provider = options.keys.firstOrNull { it.id == form.credentialId }?.provider
        PlanSelectField(
            label = stringResource(R.string.ai_model),
            options = options.modelsOf(provider).map { SelectOption(it.model, it.label) },
            selected = form.model,
            onSelect = { edit(form.copy(model = it)) },
        )
    }
}

/** What holds Buat soal back or went wrong, then Buat soal. */
@Composable
private fun AiFormEnd(
    page: AiWorkPage,
    view: AiView,
    actions: AiActions,
) {
    val running = page.runningInBackground
    AiRequestNotices(page, view, actions)
    if (running == null) aiBlockReason(page.ai, view.settings)?.let { FieldError(it) }
    GotestButton(
        text = stringResource(R.string.ai_generate),
        onClick = { actions.onGenerate(null) },
        modifier = Modifier.fillMaxWidth(),
        size = GotestButtonSize.Medium,
        enabled = running == null && view.settings.form.ready(page.ai, view.settings.pools),
    )
    AiCostLine(page.ai, view.settings.form)
}

/** The error with Coba lagi or "Buat N soal saja", and the generation still made in the background. */
@Composable
internal fun AiRequestNotices(
    page: AiWorkPage,
    view: AiView,
    actions: AiActions,
) {
    val allowed = view.work.allowed
    view.work.error?.let { FieldError(it) }
    if (view.work.error != null && allowed == null) {
        GotestButton(
            text = stringResource(R.string.ai_try_again),
            onClick = { actions.onGenerate(null) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
    }
    allowed?.takeIf { it > 0 }?.let {
        GotestButton(
            text = stringResource(R.string.ai_only, it),
            onClick = { actions.onGenerate(it) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
    }
    val running = page.runningInBackground
    if (running != null) {
        NoticeBox(text = stringResource(R.string.ai_background_running), tone = NoticeTone.Info)
        GotestButton(
            text = stringResource(R.string.ai_background_see),
            onClick = { actions.onFollow(running.id) },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
    }
}

/** Jumlah soal and Bentuk soal, right under what the questions are about. */
@Composable
private fun AiAmountFields(
    page: AiWorkPage,
    form: AiForm,
    edit: (AiForm) -> Unit,
) {
    val options = page.ai
    val max = maxOf(1, minOf(options.maxPerRequest, page.remainingSlots))
    GotestTextField(
        value = form.count,
        onValueChange = { typed -> edit(form.copy(count = typed.filter(Char::isDigit).take(COUNT_DIGITS))) },
        label = stringResource(R.string.ai_count, max),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    PlanSelectField(
        label = stringResource(R.string.ai_type),
        options = options.typeChoices().map { SelectOption(it.first, it.second) },
        selected = form.type,
        onSelect = { edit(form.copy(type = it)) },
    )
}

/** Gaya soal, Tingkat kesulitan (with the mix only when Campur), and Catatan (inside Pengaturan lanjutan). */
@Composable
private fun AiStyleFields(
    options: AiOptions,
    form: AiForm,
    edit: (AiForm) -> Unit,
) {
    PlanSelectField(
        label = stringResource(R.string.ai_style),
        options =
            listOf(
                SelectOption(AiForm.STYLE_CONTEXT, stringResource(R.string.ai_style_context)),
                SelectOption(AiForm.STYLE_DRILL, stringResource(R.string.ai_style_drill)),
            ),
        selected = form.style,
        onSelect = { edit(form.copy(style = it)) },
    )
    PlanSelectField(
        label = stringResource(R.string.ai_difficulty),
        options = options.difficultyChoices().map { SelectOption(it.first, it.second) },
        selected = form.difficulty,
        onSelect = { edit(form.copy(difficulty = it)) },
        error = null,
    )
    if (form.difficulty == AiForm.MIXED && options.mixHint.isNotBlank()) Body(options.mixHint)
    GotestTextField(
        value = form.note,
        onValueChange = { edit(form.copy(note = it.take(NOTE_MAX))) },
        label = stringResource(R.string.ai_note),
        singleLine = false,
    )
}

/** Periksa dengan AI and, for Kredit Gotest, what the request costs and which balance pays it. */
@Composable
private fun AiCheckFields(
    page: AiWorkPage,
    view: AiView,
    source: AiSource,
    edit: (AiForm) -> Unit,
) {
    if (source ==
        AiSource.Key
    ) {
        KeyCheckFields(page.ai, view.settings.form, edit)
    } else {
        CreditCheckFields(page.ai, view.settings, edit)
    }
}

/** Periksa dengan AI with one's own key: the checker's source and model (web `Check` for `kunci`). */
@Composable
private fun KeyCheckFields(
    options: AiOptions,
    form: AiForm,
    edit: (AiForm) -> Unit,
) {
    val checkers = options.checkers
    val available = checkers.own.available || checkers.gotest.available
    PlanCheckRow(
        label = stringResource(R.string.ai_check),
        checked = form.check && available,
        onToggle = { if (available) edit(form.copy(check = !form.check)) },
        hint = stringResource(if (available) R.string.ai_check_hint_key else R.string.ai_check_none),
    )
    if (!form.check) return
    if (checkers.own.available && checkers.gotest.available) {
        PlanRadioRow(stringResource(R.string.ai_key), form.checker == AiForm.CHECKER_OWN, {
            edit(form.copy(checker = AiForm.CHECKER_OWN))
        })
        PlanRadioRow(stringResource(R.string.ai_checker_gotest), form.checker == AiForm.CHECKER_GOTEST, {
            edit(form.copy(checker = AiForm.CHECKER_GOTEST))
        })
    }
    if (form.checker == AiForm.CHECKER_GOTEST && checkers.gotest.available) {
        Body(stringResource(R.string.ai_checked_by, checkers.gotest.label.orEmpty()))
    }
    if (form.checker == AiForm.CHECKER_OWN && checkers.own.available) {
        val provider = options.keys.firstOrNull { it.id == form.credentialId }?.provider
        PlanSelectField(
            label = stringResource(R.string.ai_checker_model),
            options = options.modelsOf(provider).map { SelectOption(it.model, it.label) },
            selected = form.ownCheckerModel(options),
            onSelect = { edit(form.copy(checkerModel = it)) },
        )
        Body(stringResource(R.string.ai_checker_quota))
    }
}

/** Periksa dengan AI with Kredit Gotest, the cost in credits, and the balance that pays (no price, API-K12). */
@Composable
private fun CreditCheckFields(
    options: AiOptions,
    settings: AiSettings,
    edit: (AiForm) -> Unit,
) {
    val form = settings.form
    val checker = options.credit.checker
    PlanCheckRow(
        label = stringResource(R.string.ai_check),
        checked = form.creditCheck && checker.available,
        onToggle = { if (checker.available) edit(form.copy(creditCheck = !form.creditCheck)) },
        hint = stringResource(if (checker.available) R.string.ai_check_hint_credit else R.string.ai_check_none_gotest),
    )
}

/** What the steps say once a group was asked again (web `retryNote`). */
internal fun retryNote(source: AiSource): Int =
    if (source == AiSource.Credit) R.string.ai_retry_note_credit else R.string.ai_retry_note_key

internal const val TOPIC_MAX = 200
private const val NOTE_MAX = 1000
private const val COUNT_DIGITS = 3
