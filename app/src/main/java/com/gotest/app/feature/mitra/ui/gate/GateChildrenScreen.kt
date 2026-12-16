package com.gotest.app.feature.mitra.ui.gate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.auth.ui.components.AuthFormCard
import com.gotest.app.feature.auth.ui.components.GateStepper
import com.gotest.app.feature.mitra.domain.ChildLogin
import com.gotest.app.feature.mitra.domain.StudentSeats
import com.gotest.app.feature.mitra.ui.people.LevelPills
import com.gotest.app.feature.mitra.ui.people.levelLabel
import com.gotest.app.feature.mitra.ui.people.rememberPortalSharing

@Composable
fun GateChildrenRoute(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GateChildrenViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    GateChildrenScreen(
        uiState = uiState,
        actions =
            GateChildrenActions(
                onName = viewModel::onName,
                onLevel = viewModel::onLevel,
                onSubmit = viewModel::submit,
                onDone = onDone,
            ),
        modifier = modifier,
    )
}

data class GateChildrenActions(
    val onName: (String) -> Unit,
    val onLevel: (String) -> Unit,
    val onSubmit: () -> Unit,
    val onDone: () -> Unit,
)

/**
 * Gerbang Mitra, langkah Tambah anak (web Mitra/Onboarding/Children): the Mitra is already made, so Back and
 * "Lewati dulu" both go to Beranda of the portal. "Anak Anda" asks for a child; once one is added the page is "Cara
 * masuk anak", with the family code and PIN to copy or send (T-071 D8).
 */
@Composable
fun GateChildrenScreen(
    uiState: GateChildrenUiState,
    actions: GateChildrenActions,
    modifier: Modifier = Modifier,
) {
    val any = uiState.added.isNotEmpty()
    val steps = uiState.steps
    // After each child the way on comes first and the next child's form opens on request (T-061 L4).
    var addMore by rememberSaveable(uiState.added.size) { mutableStateOf(false) }
    val adding = !any || addMore
    AuthFormCard(
        title = stringResource(if (adding) R.string.gate_children_title else R.string.gate_children_login_title),
        // The step is on the stepper below; the subtitle says what this step is for.
        subtitle =
            stringResource(if (adding) R.string.gate_children_subtitle else R.string.gate_children_login_subtitle),
        onBack = actions.onDone,
        modifier = modifier,
        pinned = { GateStepper(current = steps.children ?: steps.total, total = steps.total) },
    ) {
        uiState.seatsUsed?.let { (used, limit) -> GateText(stringResource(R.string.gate_children_seats, used, limit)) }
        if (any) {
            ChildrenSignIn(uiState)
            GotestButton(
                text = stringResource(R.string.gate_children_continue),
                onClick = actions.onDone,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (adding) {
            GotestCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(if (any) R.string.gate_children_more else R.string.gate_children_first),
                    style = MaterialTheme.typography.titleSmall,
                    color = GotestTheme.colors.textPrimary,
                )
                if (!any) GateText(stringResource(R.string.gate_children_how))
                ChildFields(uiState = uiState, actions = actions)
            }
        } else {
            GotestButton(
                text = stringResource(R.string.gate_children_more),
                onClick = { addMore = true },
                modifier = Modifier.fillMaxWidth(),
                variant = GotestButtonVariant.Plain,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            GateText(stringResource(R.string.gate_children_later))
            if (!any) {
                GotestButton(
                    text = stringResource(R.string.gate_children_skip),
                    onClick = actions.onDone,
                    modifier = Modifier.fillMaxWidth(),
                    variant = GotestButtonVariant.Plain,
                )
            }
        }
    }
}

/** How every child added signs in: a card with code and PIN, or only the name and the family code without a PIN. */
@Composable
private fun ChildrenSignIn(uiState: GateChildrenUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        val withoutPin = uiState.withoutPin
        if (withoutPin.isNotEmpty()) {
            AddedChildren(withoutPin)
            uiState.familyCode?.let { FamilyCodeSummary(it) }
        }
        uiState.added.drop(withoutPin.size).zip(uiState.logins).forEach { (child, login) ->
            ChildSignInCard(child = child, login = login)
        }
        if (uiState.logins.isNotEmpty()) GateText(stringResource(R.string.gate_children_pin_note))
    }
}

/** One child's family code and PIN with Salin and Kirim lewat WhatsApp; both send the steps too. */
@Composable
private fun ChildSignInCard(
    child: AddedChild,
    login: ChildLogin,
) {
    val sharing = rememberPortalSharing()
    var copied by remember(login) { mutableStateOf(false) }
    GotestCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = GotestTheme.colors.bgSubtle,
        verticalSpacing = GotestTheme.spacing.sm,
    ) {
        Text(
            text = listOfNotNull(login.name, levelLabel(child.level)).joinToString(" · "),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        SignInLine(stringResource(R.string.child_login_code), login.familyCode)
        SignInLine(stringResource(R.string.child_login_pin), login.pin)
        GotestButton(
            text = stringResource(R.string.gate_children_send),
            onClick = { sharing.share(login.message()) },
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
            size = GotestButtonSize.Medium,
        )
        GotestButton(
            text = stringResource(if (copied) R.string.people_copied else R.string.people_copy),
            onClick = {
                sharing.copySecret(login.message())
                copied = true
            },
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Medium,
        )
    }
}

@Composable
private fun SignInLine(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = GotestTheme.colors.textSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = FontFamily.Monospace,
            color = GotestTheme.colors.textPrimary,
        )
    }
}

@Composable
private fun AddedChildren(added: List<AddedChild>) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        Text(
            text = stringResource(R.string.gate_children_added),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        added.forEach { child ->
            Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
                Text(
                    text = child.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GotestTheme.colors.textPrimary,
                )
                levelLabel(child.level)?.let { GateText(it) }
            }
        }
    }
}

/** The family code under the children added: where they sign in with their own PIN. */
@Composable
private fun FamilyCodeSummary(code: String) {
    GotestCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = GotestTheme.colors.bgSubtle,
        verticalSpacing = GotestTheme.spacing.xs,
    ) {
        Text(
            text = stringResource(R.string.gate_children_code, code),
            style = MaterialTheme.typography.titleSmall,
            color = GotestTheme.colors.textPrimary,
        )
        GateText(stringResource(R.string.gate_children_code_hint))
    }
}

@Composable
private fun ChildFields(
    uiState: GateChildrenUiState,
    actions: GateChildrenActions,
) {
    val errors = uiState.problem.fields
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        GotestTextField(
            value = uiState.name,
            onValueChange = { actions.onName(it.take(CHILD_NAME_MAX)) },
            label = stringResource(R.string.child_name),
            placeholder = stringResource(R.string.child_name_placeholder),
            supportingText = errors["name"],
            isError = errors["name"] != null,
        )
        LevelPills(
            label = stringResource(R.string.child_level),
            selected = uiState.level,
            onSelect = actions.onLevel,
            error = errors["education_level"],
        )
        GateFormMessage(uiState.problem, family = true)
        GotestButton(
            text = stringResource(if (uiState.isSubmitting) R.string.people_saving else R.string.gate_children_submit),
            onClick = actions.onSubmit,
            modifier = Modifier.fillMaxWidth(),
            variant = if (uiState.added.isNotEmpty()) GotestButtonVariant.Plain else GotestButtonVariant.Filled,
            enabled = uiState.canSubmit,
        )
    }
}

private const val CHILD_NAME_MAX = 60

@Preview(showBackground = true, widthDp = 440, heightDp = 956)
@Composable
private fun GateChildrenScreenPreview() {
    GotestTheme {
        GateChildrenScreen(
            uiState =
                GateChildrenUiState(
                    code = "KELPRA",
                    added = listOf(AddedChild("Budi", "sd")),
                    guest = true,
                    seats = StudentSeats(used = 1, limit = 2),
                    familyCode = "AGXAZ5",
                    logins = listOf(ChildLogin("Budi", "AGXAZ5", "4821", "gotest.id/anak")),
                ),
            actions = GateChildrenActions({}, {}, {}, {}),
        )
    }
}
