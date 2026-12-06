package com.gotest.app.feature.mitra.ui.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.SessionState
import com.gotest.app.feature.mitra.domain.SourceLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone
import com.gotest.app.feature.ruang.ui.components.formatGrade

/** The two sentences of a closed "new" button (web CreateClosedNotice `sentence`). */
@Immutable
data class ClosedSentences(
    val ended: String,
    val none: String,
)

/**
 * The sentence above a list whose "new" button the plan closed (web CreateClosedNotice, B-7). A pengajar is told who
 * can open it again; the pengelola gets Ajukan paket in Pengaturan, never a price or a way to buy (T-058 P-1).
 */
@Composable
fun CreateClosedNotice(
    planEnded: Boolean,
    manager: Boolean,
    sentences: ClosedSentences,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reason = if (planEnded) sentences.ended else sentences.none
    val ask = stringResource(if (planEnded) R.string.content_ask_extend else R.string.content_ask_choose)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        NoticeBox(text = if (manager) reason else "$reason $ask", tone = NoticeTone.Info)
        if (manager) {
            GotestButton(
                text = stringResource(R.string.settings_request),
                onClick = onOpenSettings,
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
            )
        }
    }
}

/** Classes as pills to tick (the web's class buttons); [label] gives a pill's text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClassPills(
    classes: List<NamedOption>,
    selected: Set<Long>,
    onToggle: (Long) -> Unit,
    modifier: Modifier = Modifier,
    label: (NamedOption) -> String = { it.name },
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
    ) {
        classes.forEach { item ->
            GotestFilterPill(text = label(item), selected = item.id in selected, onClick = { onToggle(item.id) })
        }
    }
}

/** One figure in a small card (the web's Stat). */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        Body(label)
        Text(text = value, style = MaterialTheme.typography.headlineSmall, color = GotestTheme.colors.textPrimary)
    }
}

/** A heading with the field's error under it, for a group of choices. */
@Composable
fun GroupLabel(
    text: String,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    Column(modifier = modifier) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = GotestTheme.colors.textPrimary)
        error?.let { FieldError(it) }
    }
}

/** Label sumber (web SourceBadge): "Tim Ahli Gotest", or "Komunitas" with "· Dibantu AI". */
@Composable
fun SourceChip(
    source: SourceLabel,
    modifier: Modifier = Modifier,
) {
    val text = if (source.ai) stringResource(R.string.content_source_ai, source.label) else source.label
    val tone = if (source.label == SourceLabel.COMMUNITY) GotestChipTone.Blue else GotestChipTone.Violet
    GotestChip(text = text, tone = tone, modifier = modifier)
}

/** The state of a Try Out (web `stateLabel`): Akan datang, Berlangsung, Selesai, Dibatalkan, Draf. */
@Composable
fun sessionStateLabel(state: String): String =
    stringResource(
        when (state) {
            SessionState.SCHEDULED -> R.string.mitra_session_state_scheduled
            SessionState.RUNNING -> R.string.mitra_session_state_running
            SessionState.CANCELLED -> R.string.mitra_session_state_cancelled
            SessionState.DRAFT -> R.string.mitra_session_state_draft
            else -> R.string.mitra_session_state_closed
        },
    )

fun sessionStateTone(state: String): GotestChipTone =
    when (state) {
        SessionState.RUNNING -> GotestChipTone.Green
        SessionState.SCHEDULED -> GotestChipTone.Violet
        SessionState.CANCELLED -> GotestChipTone.Red
        else -> GotestChipTone.Grey
    }

/** A score as the web rounds it (one decimal, Indonesian), or "-" without one. */
fun scoreText(value: Double?): String = value?.let(::formatGrade) ?: "-"

/** "1.240": a count in Indonesian. */
fun countText(value: Int): String = GotestFormat.number(value)
