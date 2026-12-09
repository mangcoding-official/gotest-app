package com.gotest.app.feature.mitra.ui.build

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.domain.CreatorStats
import com.gotest.app.feature.mitra.domain.MitraPackagesRepository
import com.gotest.app.feature.mitra.domain.MitraPracticeRepository
import com.gotest.app.feature.mitra.domain.StatsSummary
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject

/**
 * Statistik pembuat of a package shared to the community (web CreatorStats, F6-5): the people and attempts in the
 * community and in the Mitra, and per question its correct and empty share. A Latihan sends it with its page
 * ([fromPractice]); a Try Out has `GET paket/{p}/statistik`.
 */
@HiltViewModel
class StatsViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val packages: MitraPackagesRepository,
        private val practice: MitraPracticeRepository,
        private val json: Json,
    ) : PortalPageViewModel<CreatorStats, Unit>() {
        private val code: String = checkNotNull(savedStateHandle["code"])
        private val packageId: Long = checkNotNull(savedStateHandle["packageId"])
        private val fromPractice: Boolean = savedStateHandle["fromPractice"] ?: false
        val name: String = savedStateHandle["name"] ?: ""

        init {
            start()
        }

        override suspend fun fetch(): Result<CreatorStats> =
            if (fromPractice) {
                practice.practicePackage(code, packageId).mapCatching { page ->
                    page.practice.stats?.let { json.decodeFromJsonElement<CreatorStats>(it) } ?: CreatorStats()
                }
            } else {
                packages.stats(code, packageId)
            }
    }

@Composable
fun StatsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    StatsScreen(
        state = state,
        name = viewModel.name,
        frame = PortalFrameActions(onBack, viewModel::retry, viewModel::pullRefresh),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** Komunitas and Mitra Anda, then Per soal (web CreatorStatsPanel on a phone). */
@Composable
fun StatsScreen(
    state: PortalPageState<CreatorStats, Unit>,
    name: String,
    frame: PortalFrameActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    PortalPageFrame(
        title =
            if (name.isBlank()) {
                stringResource(
                    R.string.content_stats,
                )
            } else {
                stringResource(R.string.stats_title, name)
            },
        state = state,
        actions = frame,
        snackbar = snackbar,
        modifier = modifier,
    ) { stats ->
        val empty = stats.community.attempts + stats.own.attempts == 0 && stats.community.people + stats.own.people == 0
        if (empty) {
            Body(stringResource(R.string.stats_empty))
            return@PortalPageFrame
        }
        SummaryCard(stringResource(R.string.stats_community), stats.community)
        SummaryCard(stringResource(R.string.stats_own), stats.own)
        if (stats.questions.isNotEmpty()) {
            Text(
                text = stringResource(R.string.stats_per_question),
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
        }
        stats.questions.forEach { row ->
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
                Text(
                    text = row.prompt.ifBlank { stringResource(R.string.bank_picture_question) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = GotestTheme.colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Body(
                    stringResource(
                        R.string.stats_row,
                        oneDecimal(row.correctRate),
                        oneDecimal(row.emptyRate),
                        GotestFormat.number(row.answered),
                    ),
                )
                if (row.needsReview) {
                    GotestChip(
                        text = stringResource(R.string.stats_review),
                        tone = GotestChipTone.Yellow,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    summary: StatsSummary,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = GotestTheme.colors.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg)) {
            Figure(stringResource(R.string.stats_people), GotestFormat.number(summary.people))
            Figure(stringResource(R.string.stats_attempts), GotestFormat.number(summary.attempts))
            Figure(stringResource(R.string.stats_average), summary.average?.let(::oneDecimal) ?: "-")
        }
    }
}

@Composable
private fun Figure(
    label: String,
    value: String,
) {
    Column {
        Body(label)
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = GotestTheme.colors.textPrimary)
    }
}

/** "72,5" as the web's `toLocaleString('id-ID')` with one decimal at most. */
private fun oneDecimal(value: Double): String =
    NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")).apply { maximumFractionDigits = 1 }.format(value)
