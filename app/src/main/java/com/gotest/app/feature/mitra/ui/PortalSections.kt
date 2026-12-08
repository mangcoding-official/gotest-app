package com.gotest.app.feature.mitra.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.CommunityNews
import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.UpcomingSession
import com.gotest.app.feature.mitra.ui.content.ClosedSentences
import com.gotest.app.feature.mitra.ui.content.CreateClosedNotice
import com.gotest.app.feature.ruang.ui.components.serverWindow

/**
 * The plan has ended or never started (web Mitra/Dashboard), as plain information rather than an error (review T-13).
 * The pengelola gets Ajukan paket, which opens Pengaturan, with no price or pointer to buying outside the app (Play
 * rules, T-058 P-1); a pengajar is told to ask the pengelola.
 */
@Composable
fun PlanNotice(
    page: MitraPortalPage,
    words: PortalWords,
    onRequestPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CreateClosedNotice(
        planEnded = !page.neverHadPlan,
        manager = page.isManager,
        sentences =
            ClosedSentences(
                ended = stringResource(R.string.portal_plan_ended, page.organization.name),
                none = stringResource(R.string.portal_plan_none, words.student),
            ),
        onOpenSettings = onRequestPlan,
        modifier = modifier,
    )
}

/** M5: "Anda belum punya kelas", with what the pengajar waits for. */
@Composable
fun NoClassCard(
    practiceOpen: Boolean,
    examsOpen: Boolean,
    modifier: Modifier = Modifier,
) {
    val practice = stringResource(R.string.portal_wait_practice)
    val exams = stringResource(R.string.portal_wait_exam)
    val waitsFor =
        when {
            practiceOpen && examsOpen -> stringResource(R.string.portal_wait_both, practice, exams)
            practiceOpen -> practice
            examsOpen -> exams
            else -> null
        }
    GotestCard(modifier = modifier.fillMaxWidth(), containerColor = GotestTheme.colors.bgSubtle) {
        Text(
            text = stringResource(R.string.portal_no_class_title),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        Text(
            text =
                waitsFor?.let { stringResource(R.string.portal_no_class_text_for, it) }
                    ?: stringResource(R.string.portal_no_class_text),
            style = MaterialTheme.typography.bodySmall,
            color = GotestTheme.colors.textSecondary,
        )
    }
}

/** "Belum ada {siswa}" with Undang {Siswa}, which opens the Siswa page on gotest.id. */
@Composable
fun NoStudentsCard(
    words: PortalWords,
    onInvite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GotestCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.portal_empty_students, words.student),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        GotestButton(
            text = stringResource(R.string.portal_invite_students, words.studentCap),
            onClick = onInvite,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Try Out terdekat: up to three published sessions that have not ended. */
@Composable
fun UpcomingSessions(
    sessions: List<UpcomingSession>,
    onOpen: (UpcomingSession) -> Unit,
    modifier: Modifier = Modifier,
) {
    ListSection(title = stringResource(R.string.portal_upcoming_title), modifier = modifier) {
        sessions.forEachIndexed { index, session ->
            if (index > 0) HorizontalDivider(color = GotestTheme.colors.borderSubtle)
            Row(
                modifier = Modifier.listRow(rowPadding()) { onOpen(session) },
                horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = session.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GotestTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        if (session.isRunning) {
                            stringResource(R.string.portal_upcoming_running)
                        } else {
                            serverWindow(session.startsAt)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = GotestTheme.colors.textSecondary,
                )
            }
        }
    }
}

/** Kabar dari tim konten Gotest: results of Pemeriksaan Komunitas (F6-4). */
@Composable
fun CommunityNewsList(
    news: List<CommunityNews>,
    onOpen: (CommunityNews) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GotestTheme.colors
    ListSection(title = stringResource(R.string.portal_news_title), modifier = modifier) {
        news.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = colors.borderSubtle)
            Column(modifier = Modifier.listRow(rowPadding()) { onOpen(item) }) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        when {
                            item.approved -> stringResource(R.string.portal_news_approved)
                            item.reason != null -> stringResource(R.string.portal_news_rejected, item.reason)
                            else -> stringResource(R.string.portal_news_rejected_plain)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.approved) colors.statusSuccess else colors.statusDanger,
                )
            }
        }
    }
}

@Composable
private fun ListSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        GotestCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(),
            verticalSpacing = GotestTheme.spacing.none,
        ) {
            content()
        }
    }
}

@Composable
private fun rowPadding(): PaddingValues =
    PaddingValues(horizontal = GotestTheme.spacing.lg, vertical = GotestTheme.spacing.md)

/** One tappable row of a list card, padded like the card's content. */
private fun Modifier.listRow(
    padding: PaddingValues,
    onClick: () -> Unit,
): Modifier =
    fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick)
        .padding(padding)
