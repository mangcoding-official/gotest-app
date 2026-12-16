package com.gotest.app.feature.mitra.ui.gate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestChip
import com.gotest.app.core.designsystem.component.GotestChipTone
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.auth.ui.components.parentMessage

// Shared bits of the gate screens (web Components/Mitra/Onboarding/OnboardingParts).

/** A radio card: the whole card is the target (web ChoiceCard). */
@Composable
internal fun GateChoiceCard(
    title: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    badge: String? = null,
) {
    val colors = GotestTheme.colors
    GotestCard(
        modifier =
            modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        containerColor = if (selected) colors.bgBrandSoft else colors.bgApp,
        contentPadding = PaddingValues(GotestTheme.spacing.sm),
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xxs),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                hint?.let { GateText(it) }
                badge?.let { GotestChip(text = it, tone = GotestChipTone.Grey) }
            }
        }
    }
}

/** A grey note (web Note). */
@Composable
internal fun GateNote(
    text: String,
    modifier: Modifier = Modifier,
) {
    GotestCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = GotestTheme.colors.bgSubtle,
        contentPadding = PaddingValues(GotestTheme.spacing.sm),
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = GotestTheme.colors.textPrimary)
    }
}

/** A red note (web Alert): a refusal, or a message for the whole form. */
@Composable
internal fun GateAlert(
    text: String,
    modifier: Modifier = Modifier,
) {
    GotestCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = GotestTheme.colors.statusDangerSoft,
        contentPadding = PaddingValues(GotestTheme.spacing.sm),
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = GotestTheme.colors.statusDanger)
    }
}

/** The form's own message, the server's or the app's, as a red note; nothing when there is none. */
@Composable
internal fun GateFormMessage(
    problem: GateProblem,
    modifier: Modifier = Modifier,
    /** A parent reads "Anda" (T-071 D8). */
    family: Boolean = false,
) {
    val text = problem.form ?: problem.formRes?.let { stringResource(parentMessage(it, family)) }
    if (text != null) GateAlert(text = text, modifier = modifier)
}

@Composable
internal fun GateText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = GotestTheme.colors.textSecondary,
    )
}

@Preview(showBackground = true)
@Composable
private fun GateChoiceCardPreview() {
    GotestTheme {
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            GateChoiceCard("Saya orang tua", true, {}, hint = "Pantau belajar anak-anak di rumah.")
            GateChoiceCard("Sekolah", false, {}, hint = "Untuk kelas dan siswa sekolah Anda.", badge = "Lewat tim")
            GateNote("Ajukan paket di Pengaturan setelah Mitra dibuat.")
            GateAlert("Akun anak tidak bisa mendaftarkan Mitra.")
        }
    }
}
