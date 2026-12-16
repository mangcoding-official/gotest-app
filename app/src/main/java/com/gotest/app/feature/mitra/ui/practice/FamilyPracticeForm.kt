package com.gotest.app.feature.mitra.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestIconButton
import com.gotest.app.core.designsystem.component.GotestTopAppBar
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.domain.PracticeCategory
import com.gotest.app.feature.mitra.domain.PracticeDraft
import com.gotest.app.feature.mitra.domain.PracticePage
import com.gotest.app.feature.mitra.domain.PracticeSubject
import com.gotest.app.feature.mitra.domain.RuleDraft
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.family.FamilyAction
import com.gotest.app.feature.mitra.ui.family.FamilyBottomBar
import com.gotest.app.feature.mitra.ui.family.FamilyTarget
import com.gotest.app.feature.mitra.ui.family.giveLabel
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.ui.components.NoticeBox

/**
 * "Latihan dari soal Gotest" of a keluarga on one page (T-071 D3): who gets it, the pelajaran with topik, number and
 * level, and the rest closed under Pengaturan lain. Only the pelajaran has to be chosen.
 */
@Composable
internal fun FamilyPracticeForm(
    page: PracticePage,
    draft: PracticeDraft,
    state: PortalPageState<PracticePage, PracticeDialog>,
    children: List<FamilyChild>,
    words: PortalWords,
    actions: PracticeActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    val category = page.categories.firstOrNull { it.id == draft.categoryId }
    BackHandler(onBack = actions.onDismiss)
    Scaffold(
        modifier = modifier.imePadding(),
        topBar = {
            GotestTopAppBar(
                title = stringResource(R.string.family_practice_form_title),
                navigationIcon = {
                    GotestIconButton(
                        icon = GotestIcons.Linear.CloseCircle,
                        contentDescription = stringResource(R.string.content_close),
                        onClick = actions.onDismiss,
                    )
                },
            )
        },
        bottomBar = { GiveBar(draft, category, state, children, actions.onSubmit) },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = GotestTheme.colors.bgSubtle,
        contentWindowInsets = WindowInsets.navigationBars,
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            FamilyTarget(children)
            state.error("class_ids")?.let { FieldError(it) }
            if (draft.source != null && draft.copyCategoryGone) {
                NoticeBox(text = stringResource(R.string.family_practice_category_gone))
            }
            draft.rules.forEachIndexed { index, rule ->
                FamilyRuleCard(index, rule, draft, category, state.errors, onChange = actions.onEditDraft)
            }
            if (draft.rules.size < PracticeDraft.MAX_RULES) {
                GotestButton(
                    text = stringResource(R.string.family_practice_add_subject),
                    onClick = { actions.onEditDraft(draft.addRule()) },
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Medium,
                    leadingIcon = GotestIcons.Linear.Add,
                )
            }
            FamilyOtherSettings(page, draft, category, state, words, onChange = actions.onEditDraft)
        }
    }
}

/** The bar under the form: a refusal, what will be sent, and "Berikan ke Raka" once the Latihan can be made. */
@Composable
private fun GiveBar(
    draft: PracticeDraft,
    category: PracticeCategory?,
    state: PortalPageState<PracticePage, PracticeDialog>,
    children: List<FamilyChild>,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    val refusal =
        state.error(PortalPageState.FORM_ERROR)
            ?: state.error("rules")
            ?: stringResource(R.string.family_practice_check_fields).takeIf { state.errors.isNotEmpty() }
    val summary =
        if (draft.rules.all { it.subjectId == null }) {
            stringResource(R.string.family_practice_pick_first)
        } else {
            stringResource(
                R.string.family_practice_summary,
                stringResource(R.string.content_questions, draft.total),
                timeText(draft).replaceFirstChar { it.lowercase() },
            )
        }
    Column(modifier = modifier.fillMaxWidth().background(GotestTheme.colors.bgApp)) {
        refusal?.let {
            FieldError(
                it,
                Modifier.padding(horizontal = spacing.screenHorizontal).padding(top = spacing.md),
            )
        }
        FamilyBottomBar(
            primary =
                FamilyAction(
                    text = if (state.busy) stringResource(R.string.people_saving) else giveLabel(children),
                    onClick = onSubmit,
                    enabled = !state.busy && draft.ready(category),
                ),
            summary = summary,
        )
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 900)
@Composable
private fun FamilyPracticeFormPreview() {
    val subjects = listOf(PracticeSubject(1, "Matematika", available = 12), PracticeSubject(2, "IPA", available = 40))
    val categories = listOf(PracticeCategory(1, "SD", subjects))
    val page = PracticePage(MitraRef("Keluarga Raka", "KELRAKA"), categories = categories)
    val draft = PracticeDraft(categoryId = 1, rules = listOf(RuleDraft(subjectId = 1)))
    GotestTheme {
        FamilyPracticeForm(
            page = page,
            draft = draft,
            state = PortalPageState(isLoading = false, page = page, dialog = PracticeDialog.Form(draft)),
            children = listOf(FamilyChild(1, "Raka", "sd")),
            words = portalWords(family = true),
            actions = PracticeActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
