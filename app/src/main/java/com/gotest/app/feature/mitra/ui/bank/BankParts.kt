package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestIconButton
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PassageChoice
import com.gotest.app.feature.mitra.domain.plainText
import com.gotest.app.feature.mitra.ui.exams.questionTypeLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.PortalItemActions
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/**
 * The line on top of the Bank Soal pages after the plan has ended (D4a, web ReadOnlyNotice): the questions are kept
 * and read. The pengelola is led to Pengaturan (where the plan is renewed); a pengajar is told who renews.
 */
@Composable
fun BankReadOnlyNotice(
    manager: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        val text = stringResource(R.string.bank_read_only)
        NoticeBox(
            text = if (manager) text else text + " " + stringResource(R.string.content_ask_extend),
            tone = NoticeTone.Info,
        )
        if (manager) {
            GotestButton(
                text = stringResource(R.string.bank_open_settings),
                onClick = onOpenSettings,
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        }
    }
}

/** One question as a card of the list or the picker (web Bank/Index phone card). */
data class QuestionCardSpec(
    val prompt: String,
    val type: String,
    val topicName: String?,
    val creatorName: String?,
    val packages: Int = 0,
    val ai: Boolean = false,
    val archived: Boolean = false,
    /** A note under the line, such as "Sudah ada di paket". */
    val note: String? = null,
)

/**
 * A question card: its text on two lines, "Tipe · Topik · Pembuat", and its badges. [selected] shows the check of
 * Pilih soal; [onLongClick] starts choosing several (web long press).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun QuestionCard(
    spec: QuestionCardSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
    actions: List<CardAction> = emptyList(),
) {
    val colors = GotestTheme.colors
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
        ) {
            if (selected != null) {
                Text(
                    text = if (selected) CHECKED else UNCHECKED,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) colors.iconBrand else colors.textSecondary,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
                Text(
                    text = plainText(spec.prompt).ifEmpty { stringResource(R.string.bank_picture_question) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Body(questionMeta(spec))
                spec.note?.let { Body(it) }
            }
        }
        val chips =
            listOfNotNull(
                stringResource(R.string.bank_used_in, spec.packages).takeIf { spec.packages > 0 }?.let {
                    it to
                        GotestChipTone.Grey
                },
                stringResource(R.string.bank_ai_made).takeIf { spec.ai }?.let { it to GotestChipTone.Blue },
                stringResource(R.string.bank_archived).takeIf { spec.archived }?.let { it to GotestChipTone.Yellow },
            )
        if (chips.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
                chips.forEach { (text, tone) -> GotestChip(text = text, tone = tone) }
            }
        }
        if (actions.isNotEmpty()) PortalItemActions(actions)
    }
}

/** "Pilihan ganda · Tata Surya · Bu Rina" (web `meta`). */
@Composable
fun questionMeta(spec: QuestionCardSpec): String =
    listOfNotNull(
        questionTypeLabel(spec.type).takeIf { spec.type.isNotEmpty() },
        spec.topicName ?: stringResource(R.string.bank_no_topic),
        spec.creatorName,
    ).joinToString(" · ")

/** A passage's name (web `passageName`): its title, its start, or "Naratif bergambar". */
@Composable
fun passageName(passage: PassageChoice): String = passage.name ?: stringResource(R.string.bank_picture_passage)

/**
 * The "⋯" menu of a page or a row (web MoreMenu): [actions] with a [CardAction.danger] item in red; nothing when
 * every item is hidden.
 */
@Composable
fun MoreMenu(
    actions: List<CardAction>,
    label: String,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val colors = GotestTheme.colors
    Box(modifier = modifier) {
        GotestIconButton(icon = GotestIcons.Linear.Menu, contentDescription = label, onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (action.danger) colors.statusDanger else colors.textPrimary,
                        )
                    },
                    onClick = {
                        open = false
                        action.onClick()
                    },
                    enabled = action.enabled,
                )
            }
        }
    }
}

private const val CHECKED = "☑"
private const val UNCHECKED = "☐"
