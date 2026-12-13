package com.gotest.app.feature.mitra.ui.students

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestProgressBar
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.ChildStats
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.people.rememberPortalSharing
import com.gotest.app.feature.mitra.ui.resolve
import com.gotest.app.feature.ruang.ui.components.formatGrade

/**
 * A child's kabar in three columns: Aktif minggu ini (seven segments), Latihan terakhir, and Perlu latihan or Paling
 * kuat; "{nama} belum mulai latihan." before the first attempt.
 */
@Composable
internal fun FamilyStatsBox(
    name: String,
    stats: ChildStats,
) {
    val box =
        Modifier
            .fillMaxWidth()
            .background(GotestTheme.colors.bgBlueSoft, MaterialTheme.shapes.medium)
            .padding(GotestTheme.spacing.md)
    val attempt = stats.lastAttempt
    if (attempt == null) {
        Box(modifier = box) { Body(stringResource(R.string.family_stats_not_started, name)) }
        return
    }
    Row(modifier = box, horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        val days = activeDays(stats)
        val active = stringResource(R.string.family_stats_active_days, days)
        StatColumn(stringResource(R.string.family_stats_active), active) { DaySegments(days) }
        val last = lastResult(attempt)
        StatColumn(stringResource(R.string.family_stats_last), last.text.resolve()) { StatBar(last.percent) }
        val subject = subjectStat(stats)
        val shown = subject.subject
        StatColumn(
            label = stringResource(subject.label),
            value = shown?.name ?: stringResource(R.string.family_stats_subjects_empty),
            note = shown?.let { stringResource(R.string.family_stats_subject_percent, formatGrade(it.percent)) },
        ) {
            shown?.let { StatBar(it.percent) }
        }
    }
}

@Composable
private fun RowScope.StatColumn(
    label: String,
    value: String,
    note: String? = null,
    bar: @Composable () -> Unit,
) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = GotestTheme.colors.textSecondary)
        Text(text = value, style = MaterialTheme.typography.titleSmall, color = GotestTheme.colors.textPrimary)
        bar()
        note?.let { Body(it) }
    }
}

/** Seven segments, the first [days] in the brand colour: how many days, not which. */
@Composable
private fun DaySegments(days: Int) {
    val colors = GotestTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xxs)) {
        repeat(WEEK_DAYS) { index ->
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(GotestTheme.sizes.progressBarHeight)
                        .background(if (index < days) colors.bgBrand else colors.bgGrey, GotestTheme.shapes.full),
            )
        }
    }
}

@Composable
private fun StatBar(percent: Double) {
    GotestProgressBar(
        progress = (percent / PERCENT).toFloat(),
        modifier = Modifier.fillMaxWidth(),
        color = toneColor(statTone(percent)),
        trackColor = GotestTheme.colors.bgGrey,
    )
}

@Composable
private fun toneColor(tone: StatTone): Color =
    when (tone) {
        StatTone.Success -> GotestTheme.colors.statusSuccess
        StatTone.Warning -> GotestTheme.colors.statusWarning
        StatTone.Danger -> GotestTheme.colors.statusDanger
    }

/**
 * Cara anak masuk: open the child sign-in page, type the family code (with Salin), pick the name and type the PIN;
 * then Lupa PIN and Buat kode keluarga baru (web FamilyCodeCard, uji ruang keluarga putaran 2).
 */
@Composable
internal fun FamilyLoginCard(
    page: StudentsPage,
    onRenew: () -> Unit,
) {
    val familyCode = page.familyCode
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.md) {
        PortalSectionHeader(title = stringResource(R.string.family_login_title))
        val site = page.childLoginUrl.substringAfter("://").trimEnd('/')
        val open = stringResource(R.string.family_login_open, site)
        LoginStep(1) {
            val start = if (site.isEmpty()) -1 else open.indexOf(site)
            Text(
                text =
                    buildAnnotatedString {
                        if (start < 0) {
                            append(open)
                        } else {
                            append(open.substring(0, start))
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(site) }
                            append(open.substring(start + site.length))
                        }
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = GotestTheme.colors.textPrimary,
            )
        }
        LoginStep(2) {
            StepText(stringResource(R.string.family_login_code))
            if (familyCode == null) Body(stringResource(R.string.family_code_none)) else CodeRow(familyCode)
        }
        LoginStep(STEP_PICK) { StepText(stringResource(R.string.family_login_pick)) }
        Body(stringResource(R.string.family_login_forgot))
        if (familyCode != null) {
            GotestButton(
                text = stringResource(R.string.family_code_new),
                onClick = onRenew,
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
            )
        }
    }
}

@Composable
private fun CodeRow(familyCode: String) {
    val sharing = rememberPortalSharing()
    var copied by remember(familyCode) { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = familyCode,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = FontFamily.Monospace,
            color = GotestTheme.colors.textPrimary,
        )
        GotestButton(
            text = stringResource(if (copied) R.string.people_copied else R.string.people_copy),
            onClick = {
                sharing.copy(familyCode)
                copied = true
            },
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Small,
        )
    }
}

@Composable
private fun LoginStep(
    number: Int,
    content: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        Box(
            modifier =
                Modifier
                    .size(GotestTheme.sizes.avatarXs)
                    .background(GotestTheme.colors.bgSubtle, GotestTheme.shapes.full),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "$number", style = MaterialTheme.typography.labelSmall, color = GotestTheme.colors.textPrimary)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
            content()
        }
    }
}

@Composable
private fun StepText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = GotestTheme.colors.textPrimary)
}

private const val PERCENT = 100.0

private const val STEP_PICK = 3
