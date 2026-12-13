package com.gotest.app.feature.mitra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.feature.mitra.domain.PortalSeats
import com.gotest.app.feature.mitra.domain.PortalSubscription
import com.gotest.app.feature.mitra.domain.PortalTeachers
import com.gotest.app.feature.ruang.data.parseServerTime
import java.time.ZoneId

/**
 * The pengelola's numbers (web Mitra/Dashboard): Siswa against the seats with the seat state, Sisa kursi,
 * active students, Pengajar, and the plan. No Tambah kursi, order, or price: the app sells nothing.
 */
@Composable
fun ManagerStats(
    beranda: PortalBeranda,
    seats: PortalSeats,
    teachers: PortalTeachers,
    words: PortalWords,
    onOpenPage: (path: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A parent adds a child from the Anak card while a seat is free (uji ruang keluarga 13 Des, T6).
    val remaining = beranda.remainingSeats
    val seatFree = remaining == null || remaining > 0
    val addChild =
        if (words.family && beranda.page.planActive && seatFree) {
            StatAction(stringResource(R.string.students_add_child)) { onOpenPage(PATH_STUDENTS) }
        } else {
            null
        }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        StatCard(
            label = words.studentCap,
            value = (seats.active + seats.pending).toString(),
            suffix = seats.limit?.let { stringResource(R.string.portal_stat_seats_of, it) },
            action = addChild,
        ) {
            SeatLines(seats = seats, onOpenInvitations = { onOpenPage(PATH_STUDENTS) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
            StatCard(
                label = stringResource(R.string.portal_stat_remaining),
                value =
                    when {
                        seats.unlimited -> stringResource(R.string.portal_stat_unlimited)
                        else -> remaining?.toString() ?: stringResource(R.string.portal_stat_none)
                    },
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.portal_stat_active, words.studentCap),
                value = beranda.page.activeStudents.toString(),
                modifier = Modifier.weight(1f),
            )
        }
        StatCard(
            // The parent who is signed in is not counted here, so a keluarga says "lain" (T-061 P-13).
            label = if (words.family) stringResource(R.string.portal_stat_teachers_family) else words.teacherCap,
            value = teachers.used.toString(),
            suffix = teachers.limit?.let { stringResource(R.string.portal_stat_limit, it) },
        ) {
            if (teachers.pending > 0) Note(stringResource(R.string.portal_stat_teacher_pending, teachers.pending))
        }
        PlanCard(subscription = beranda.page.subscription)
    }
}

/**
 * A pengajar's numbers: their classes, the students in them, and who was active; no Kelas card in a Mitra without
 * Kelas (`pages.classes`, a keluarga), like the web.
 */
@Composable
fun TeacherStats(
    beranda: PortalBeranda,
    words: PortalWords,
    modifier: Modifier = Modifier,
) {
    val page = beranda.page
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        if (words.pages.classes) {
            StatCard(label = stringResource(R.string.portal_stat_classes), value = page.classesCount.toString())
        }
        StatCard(
            label =
                if (words.pages.classes) {
                    stringResource(R.string.portal_stat_in_classes, words.studentCap)
                } else {
                    words.studentCap
                },
            value = page.studentsCount.toString(),
        )
        StatCard(
            label = stringResource(R.string.portal_stat_active, words.studentCap),
            value = page.activeStudents.toString(),
        )
    }
}

/**
 * The seat state under the Siswa card (paket-plan 6b.3): the state's sentence, refusals of the last week when full,
 * and open invitations, which hold seats (K31).
 */
@Composable
private fun SeatLines(
    seats: PortalSeats,
    onOpenInvitations: () -> Unit,
) {
    val colors = GotestTheme.colors
    val full = seats.state == PortalSeats.STATE_FULL
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        seats.message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = if (full) colors.statusDanger else colors.statusWarning,
            )
        }
        if (full && seats.rejectedLastWeek > 0) {
            Text(
                text = stringResource(R.string.portal_seat_rejected, seats.rejectedLastWeek),
                style = MaterialTheme.typography.bodySmall,
                color = colors.statusDanger,
            )
        }
        if (seats.pending > 0) {
            Note(stringResource(R.string.portal_seat_pending, seats.pending))
            GotestButton(
                text = stringResource(R.string.portal_seat_see_invitations),
                onClick = onOpenInvitations,
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        }
    }
}

@Composable
private fun PlanCard(subscription: PortalSubscription?) {
    StatCard(
        label = stringResource(R.string.portal_stat_plan),
        value = subscription?.planName ?: stringResource(R.string.portal_stat_none),
        large = false,
    ) {
        subscription?.let { PlanPeriod(it) }
    }
}

/** The plan's period; a masa coba says so, as Pengaturan does (web PlanPeriod, T3). */
@Composable
private fun PlanPeriod(subscription: PortalSubscription) {
    when {
        subscription.noEndDate -> {
            Note(stringResource(R.string.portal_stat_no_end))
        }

        subscription.trial -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GotestChip(text = stringResource(R.string.portal_stat_trial), tone = GotestChipTone.Blue)
                Note(stringResource(R.string.portal_stat_trial_until, wibDate(subscription.endsAt)))
            }
        }

        else -> {
            Note(stringResource(R.string.portal_stat_ends, wibDate(subscription.endsAt)))
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    large: Boolean = true,
    action: StatAction? = null,
    extra: @Composable () -> Unit = {},
) {
    val colors = GotestTheme.colors
    val typography = MaterialTheme.typography
    GotestCard(modifier = modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        Text(text = label, style = typography.labelSmall, color = colors.textSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val suffixStyle = SpanStyle(fontSize = typography.bodyMedium.fontSize, color = colors.textSecondary)
            Text(
                text =
                    buildAnnotatedString {
                        append(value)
                        suffix?.let { withStyle(suffixStyle) { append(it) } }
                    },
                modifier = Modifier.weight(1f),
                style = if (large) typography.headlineSmall else typography.titleSmall,
                color = colors.textPrimary,
            )
            action?.let {
                GotestButton(
                    text = it.label,
                    onClick = it.onClick,
                    variant = GotestButtonVariant.Text,
                    size = GotestButtonSize.Small,
                )
            }
        }
        extra()
    }
}

/** A link on the right of a card's number, such as Tambah anak. */
private class StatAction(
    val label: String,
    val onClick: () -> Unit,
)

@Composable
private fun Note(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = GotestTheme.colors.textSecondary)
}

/** "21 Oktober 2026" in WIB (the web's formatDateWib). */
internal fun wibDate(iso: String): String =
    GotestFormat.longDate(parseServerTime(iso).atZone(ZoneId.of("Asia/Jakarta")).toLocalDate())

private const val PATH_STUDENTS = "siswa"
