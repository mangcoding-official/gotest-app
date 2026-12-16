package com.gotest.app.feature.mitra.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.richtext.RichText
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PracticeDetail
import com.gotest.app.feature.mitra.domain.PracticeDetailPage
import com.gotest.app.feature.mitra.domain.PracticeRule
import com.gotest.app.feature.mitra.domain.PracticeTimer
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.ClassPills
import com.gotest.app.feature.mitra.ui.content.StatTile
import com.gotest.app.feature.mitra.ui.content.scoreText
import com.gotest.app.feature.mitra.ui.exams.NoticeEffect
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.people.PortalConfirm
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.people.wibDate
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.mitra.ui.sessions.communityLine
import com.gotest.app.feature.mitra.ui.sessions.communityPath
import com.gotest.app.feature.mitra.ui.sessions.copyPath
import com.gotest.app.feature.mitra.ui.sessions.packagePath
import com.gotest.app.feature.mitra.ui.sessions.statsPath
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.ui.components.NoticeBox

/** Everything one Latihan does; changing it is for the member who may manage it, while it is not archived. */
data class PracticeDetailActions(
    val frame: PortalFrameActions,
    val onOpen: (PracticeDetailDialog?) -> Unit = {},
    val onToggleTarget: (Long) -> Unit = {},
    val onSaveTargets: () -> Unit = {},
    val onArchive: () -> Unit = {},
    /** Buat Salinan of a Latihan from Gotest topics: the list with the rule form filled in. */
    val onCopy: () -> Unit = {},
    val onOpenWeb: (path: String) -> Unit = {},
    val onOpenProgress: (userId: Long) -> Unit = {},
)

@Composable
fun PracticeDetailRoute(
    onBack: () -> Unit,
    onCopy: (packageId: Long) -> Unit,
    onOpenWeb: (path: String) -> Unit,
    onOpenProgress: (userId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PracticeDetailViewModel = hiltViewModel(),
    notice: String? = null,
    onNoticeClear: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val targets by viewModel.targets.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    NoticeEffect(notice, snackbar, onNoticeClear)
    PortalEffectsHandler(viewModel.effects, snackbar, onOpenWeb = onOpenWeb)
    // Back from Ubah Soal, Komunitas, or gotest.id: the Latihan again.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    val words = portalWords(viewModel.family, viewModel.pages)
    val teacher = !viewModel.manager
    val actions =
        PracticeDetailActions(
            frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
            onOpen = viewModel::open,
            onToggleTarget = viewModel::toggleTarget,
            onSaveTargets = viewModel::saveTargets,
            onArchive = viewModel::archive,
            onCopy = { onCopy(viewModel.packageId) },
            onOpenWeb = viewModel::openWeb,
            onOpenProgress = onOpenProgress,
        )
    if (viewModel.family) {
        FamilyPracticeDetailScreen(state, words, teacher, actions, snackbar, modifier)
    } else {
        PracticeDetailScreen(state, targets, words, teacher, actions, snackbar, modifier)
    }
}

/** One Latihan (web Mitra/Practice/Show): its rules or questions, who gets it, and how the students did. */
@Composable
fun PracticeDetailScreen(
    state: PortalPageState<PracticeDetailPage, PracticeDetailDialog>,
    targets: Set<Long>,
    words: PortalWords,
    teacher: Boolean,
    actions: PracticeDetailActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val practice = state.page?.practice
    PortalPageFrame(
        title = practice?.name ?: stringResource(R.string.portal_nav_practice),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle = practice?.let { kindText(it) },
    ) { page ->
        val detail = page.practice
        Body(factsText(detail))
        DetailButtons(page, actions)
        if (detail.stockShort) {
            val copyable = detail.built == null && page.canCreate
            val next = stringResource(if (copyable) R.string.practice_stock_copy else R.string.practice_stock_new)
            NoticeBox(text = stringResource(R.string.practice_stock_text, words.student, next))
        }
        QuestionsCard(detail, words, teacher)
        // In a Mitra without Kelas (`pages.classes`, a keluarga) every Latihan is for every child.
        if (words.pages.classes) {
            TargetsCard(page, targets, words, teacher, state, actions)
        } else {
            FamilyTargetsCard(words)
        }
        Results(page, words, actions.onOpenProgress)
    }
    if (practice != null && state.dialog == PracticeDetailDialog.Archive) {
        PortalConfirm(
            title = stringResource(R.string.practice_archive_title, practice.name),
            message = stringResource(R.string.practice_archive_text),
            confirmText = stringResource(R.string.practice_archive),
            onConfirm = actions.onArchive,
            onDismiss = { actions.onOpen(null) },
            danger = true,
        )
    }
}

/** What kind of Latihan it is (web `kind`). */
@Composable
internal fun kindText(detail: PracticeDetail): String =
    stringResource(
        when {
            detail.built != null && detail.rules.isNotEmpty() -> R.string.practice_kind_mixed
            detail.built != null -> R.string.practice_kind_bank
            else -> R.string.practice_kind_gotest
        },
    )

/** Category · questions · time · Diarsipkan (web `facts`). */
@Composable
internal fun factsText(
    detail: PracticeDetail,
    archivedText: String = stringResource(R.string.practice_archived),
): String {
    val timer =
        when {
            detail.timerMode == PracticeTimer.PACKAGE && detail.durationSeconds != null -> {
                stringResource(R.string.practice_timer_minutes, detail.durationSeconds / SECONDS_PER_MINUTE)
            }

            detail.timerMode == PracticeTimer.PER_QUESTION && detail.perQuestionDurationSeconds != null -> {
                stringResource(R.string.practice_timer_seconds, detail.perQuestionDurationSeconds)
            }

            else -> {
                stringResource(R.string.practice_timer_none)
            }
        }
    return listOfNotNull(
        detail.categoryName,
        stringResource(R.string.content_questions, detail.questionTotal),
        timer,
        archivedText.takeIf { detail.archived },
    ).joinToString(" · ")
}

private const val SECONDS_PER_MINUTE = 60

/**
 * Ubah Soal and Buat Salinan of a Latihan from the Bank Soal open the builder, Statistik and the community actions
 * their own screens (T-059); Buat Salinan of a Latihan from Gotest topics opens the rule form here (N2a).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailButtons(
    page: PracticeDetailPage,
    actions: PracticeDetailActions,
) {
    val detail = page.practice
    detail.built
        ?.community
        ?.let { communityLine(it) }
        ?.let { Body(it) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        EditQuestionsButton(detail, actions)
        if (detail.built?.canCopy == true) {
            PlainButton(stringResource(R.string.content_copy)) { actions.onOpenWeb(copyPath(detail.id)) }
        }
        if (detail.built == null && page.canCreate) {
            PlainButton(stringResource(R.string.content_copy), actions.onCopy)
        }
        StatsAndCommunityButtons(detail, actions)
        if (detail.editable) ArchiveButton(stringResource(R.string.practice_archive), actions)
    }
}

/** Ubah Soal of a Latihan from the Bank Soal, until it was worked. */
@Composable
internal fun EditQuestionsButton(
    detail: PracticeDetail,
    actions: PracticeDetailActions,
) {
    val built = detail.built ?: return
    if (!detail.editable || built.frozen) return
    PlainButton(stringResource(R.string.practice_edit_questions)) {
        actions.onOpenWeb(packagePath(detail.id) + "?langkah=soal")
    }
}

/** Statistik and the community actions of a Latihan from the Bank Soal. */
@Composable
internal fun RowScope.StatsAndCommunityButtons(
    detail: PracticeDetail,
    actions: PracticeDetailActions,
) {
    val community = detail.built?.community
    if (detail.stats != null) {
        PlainButton(stringResource(R.string.content_stats)) {
            actions.onOpenWeb(statsPath(detail.id, practice = true))
        }
    }
    if (community?.canShare == true) {
        val label = if (community.live) R.string.community_new_version else R.string.community_share
        PlainButton(stringResource(label)) { actions.onOpenWeb(communityPath(detail.id, community, share = true)) }
    }
    if (community?.canWithdraw == true) {
        PlainButton(stringResource(R.string.community_withdraw)) {
            actions.onOpenWeb(communityPath(detail.id, community, share = false))
        }
    }
}

/** Arsipkan, or Hentikan Latihan in a keluarga: asks first. */
@Composable
internal fun ArchiveButton(
    text: String,
    actions: PracticeDetailActions,
) {
    GotestButton(
        text = text,
        onClick = { actions.onOpen(PracticeDetailDialog.Archive) },
        variant = GotestButtonVariant.Plain,
        size = GotestButtonSize.Small,
        contentColor = GotestTheme.colors.statusDanger,
    )
}

@Composable
private fun PlainButton(
    text: String,
    onClick: () -> Unit,
) {
    GotestButton(text = text, onClick = onClick, variant = GotestButtonVariant.Plain, size = GotestButtonSize.Small)
}

/** Soal of a built Latihan, then the rules of the questions Gotest draws; who may work it again. */
@Composable
internal fun QuestionsCard(
    detail: PracticeDetail,
    words: PortalWords,
    teacher: Boolean,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        val built = detail.built
        Title(
            stringResource(
                when {
                    words.family -> R.string.family_practice_content
                    built != null -> R.string.practice_questions
                    else -> R.string.practice_rules
                },
            ),
        )
        built?.questions?.forEachIndexed { index, question ->
            Text(
                text = "${index + 1}.",
                style = MaterialTheme.typography.labelMedium,
                color = GotestTheme.colors.textSecondary,
            )
            RichText(content = question.prompt, isHtml = true, style = MaterialTheme.typography.bodySmall)
            questionType(question.type)?.let { Body(it) }
        }
        detail.rules.forEach { rule ->
            val text = ruleText(rule)
            Body(if (built != null) stringResource(R.string.practice_rule_random, text) else text)
        }
        Body(
            stringResource(
                if (detail.allowRetry) R.string.practice_retry_yes else R.string.practice_retry_no,
                words.studentCap,
            ),
        )
        if (built == null && !teacher) Body(stringResource(R.string.practice_no_community))
    }
}

@Composable
private fun Title(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, color = GotestTheme.colors.textPrimary)
}

/** Subtes · topik · level — N soal. */
@Composable
private fun ruleText(rule: PracticeRule): String {
    val level =
        when (rule.difficultyLevel) {
            "easy" -> stringResource(R.string.practice_level_easy)
            "medium" -> stringResource(R.string.practice_level_medium)
            "hard" -> stringResource(R.string.practice_level_hard)
            else -> null
        }
    val name = listOfNotNull(rule.subject, rule.topic, level).joinToString(" · ")
    return "$name · ${stringResource(R.string.content_questions, rule.questionCount)}"
}

/** The Ujian type of a Bank Soal question (web EXAM_TYPE_LABELS). */
@Composable
private fun questionType(type: String): String? =
    when (type) {
        "single_choice" -> stringResource(R.string.plans_qtype_single)
        "multiple_select" -> stringResource(R.string.plans_qtype_multiple)
        "true_false" -> stringResource(R.string.plans_qtype_true_false)
        "matching" -> stringResource(R.string.plans_qtype_matching)
        "short_answer" -> stringResource(R.string.plans_qtype_short)
        else -> null
    }

/** Untuk: the classes, ticked and saved by the member who may change it, read by everyone else. */
@Composable
private fun TargetsCard(
    page: PracticeDetailPage,
    targets: Set<Long>,
    words: PortalWords,
    teacher: Boolean,
    state: PortalPageState<PracticeDetailPage, PracticeDetailDialog>,
    actions: PracticeDetailActions,
) {
    val detail = page.practice
    val archivedText = stringResource(R.string.practice_targets_archived_text, words.student)
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        Title(stringResource(R.string.practice_form_for))
        if (detail.editable && page.classes.isNotEmpty()) {
            ClassPills(classes = page.classes, selected = targets, onToggle = actions.onToggleTarget)
            Body(
                if (detail.targetsArchived && targets.isEmpty()) {
                    archivedText
                } else {
                    classesHint(targets.isNotEmpty(), teacher, words)
                },
            )
            state.error(PracticeDetailViewModel.FIELD_CLASSES)?.let { FieldError(it) }
            val changed = detail.targetsArchived || targets != detail.targetIds.toSet()
            GotestButton(
                text = stringResource(if (state.busy) R.string.people_saving else R.string.people_save),
                onClick = actions.onSaveTargets,
                size = GotestButtonSize.Small,
                enabled = !state.busy && changed && !(teacher && targets.isEmpty()),
            )
        } else {
            Body(
                when {
                    detail.targetsArchived -> archivedText
                    detail.targets.isNotEmpty() -> detail.targets.joinToString(", ")
                    else -> stringResource(R.string.content_all_students, words.student)
                },
            )
        }
    }
}

/** Untuk of a keluarga's Latihan: every child. */
@Composable
internal fun FamilyTargetsCard(words: PortalWords) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
        Title(stringResource(R.string.practice_form_for))
        Body(stringResource(R.string.content_all_students, words.student))
    }
}

/** The figures and each student's results (never their answers, K4); a name opens Perkembangan. */
@Composable
private fun Results(
    page: PracticeDetailPage,
    words: PortalWords,
    onOpenProgress: (Long) -> Unit,
) {
    val summary = page.summary
    // "{Siswa} yang sudah mengerjakan" gets the whole width: in a third of a phone it broke inside a word (review R-4).
    StatTile(stringResource(R.string.practice_stat_students, words.studentCap), "${summary.students}")
    Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        val tile = Modifier.weight(1f)
        StatTile(stringResource(R.string.practice_stat_attempts), "${summary.attempts}", tile)
        StatTile(stringResource(R.string.practice_stat_average), scoreText(summary.averageScore), tile)
    }
    PortalSectionHeader(title = stringResource(R.string.practice_results, words.student))
    if (page.students.isEmpty()) Body(stringResource(R.string.practice_results_empty, words.student))
    page.students.forEach { student ->
        PortalItemCard(
            title = student.name,
            onOpen = { onOpenProgress(student.userId) },
            lines =
                listOfNotNull(
                    student.email.ifEmpty { null },
                    stringResource(
                        R.string.practice_student_line,
                        student.attempts,
                        scoreText(student.lastScore),
                        scoreText(student.bestScore),
                    ),
                    student.lastSubmittedAt?.let { stringResource(R.string.practice_student_last, wibDate(it)) },
                ),
        )
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun PracticeDetailScreenPreview() {
    GotestTheme {
        PracticeDetailScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        PracticeDetailPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            practice =
                                PracticeDetail(
                                    id = 1,
                                    name = "Latihan Penalaran Umum",
                                    categoryName = "UTBK-SNBT",
                                    canManage = true,
                                    allowRetry = true,
                                    rules = listOf(PracticeRule("Penalaran Umum", "Deduktif", "medium", 10)),
                                ),
                            canCreate = true,
                        ),
                ),
            targets = emptySet(),
            words = portalWords(family = false),
            teacher = false,
            actions = PracticeDetailActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
