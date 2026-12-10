package com.gotest.app.feature.auth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestSegmentedControl
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme

/** Who Masuk and Daftar are for, as the tabs of the new design (Figma BankSoal-new, Login and Signup). */
enum class AuthAudience { Student, Partner }

/** "Siswa" and "Lembaga & Orang Tua" above the Masuk and Daftar forms (T-061, design 10 December). */
@Composable
fun AuthAudienceTabs(
    selected: AuthAudience,
    onSelect: (AuthAudience) -> Unit,
    modifier: Modifier = Modifier,
) {
    GotestSegmentedControl(
        options = listOf(stringResource(R.string.auth_tab_student), stringResource(R.string.auth_tab_partner)),
        selectedIndex = selected.ordinal,
        onSelect = { onSelect(AuthAudience.entries[it]) },
        modifier = modifier,
    )
}

/** "Atau" between the form's own buttons and Masuk dengan Google, as in the design. */
@Composable
fun AuthOrDivider(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.auth_or),
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.labelSmall,
        color = GotestTheme.colors.textSecondary,
        textAlign = TextAlign.Center,
    )
}

/**
 * The steps of the Mitra sign-up as circles on a line (design: done is a green tick, the current step filled), with
 * "Langkah 2 dari 3" under it. [current] counts from 1.
 */
@Composable
fun GateStepper(
    current: Int,
    total: Int,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.gate_step, current, total)
    Column(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            for (step in 1..total) {
                StepDot(state = stateOf(step, current))
                if (step < total) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(LINE)
                                .background(
                                    if (step <
                                        current
                                    ) {
                                        GotestTheme.colors.statusSuccess
                                    } else {
                                        GotestTheme.colors.borderSubtle
                                    },
                                ),
                    )
                }
            }
        }
        Text(
            text = label,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall,
            color = GotestTheme.colors.textSecondary,
            textAlign = TextAlign.End,
        )
    }
}

private enum class StepState { Done, Current, Next }

private fun stateOf(
    step: Int,
    current: Int,
): StepState =
    when {
        step < current -> StepState.Done
        step == current -> StepState.Current
        else -> StepState.Next
    }

@Composable
private fun StepDot(state: StepState) {
    val colors = GotestTheme.colors
    val shape = GotestTheme.shapes.full
    when (state) {
        StepState.Done -> {
            Icon(
                painter = painterResource(GotestIcons.Bold.TickCircle),
                contentDescription = null,
                tint = colors.statusSuccess,
                modifier = Modifier.size(DOT),
            )
        }

        StepState.Current -> {
            Box(
                modifier = Modifier.size(DOT).border(LINE, colors.bgBrandDark, shape),
                contentAlignment = Alignment.Center,
            ) {
                Box(modifier = Modifier.size(INNER).background(colors.bgBrandDark, shape))
            }
        }

        StepState.Next -> {
            Box(modifier = Modifier.size(DOT).border(LINE, colors.borderStrong, shape))
        }
    }
}

private val DOT = 18.dp
private val INNER = 10.dp
private val LINE = 2.dp

@Preview(showBackground = true)
@Composable
private fun AuthAudiencePreview() {
    GotestTheme {
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
            AuthAudienceTabs(selected = AuthAudience.Student, onSelect = {})
            GateStepper(current = 2, total = 3)
            AuthOrDivider()
        }
    }
}
