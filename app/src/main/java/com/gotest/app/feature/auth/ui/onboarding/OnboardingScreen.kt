package com.gotest.app.feature.auth.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.auth.ui.components.AuthCopyright
import com.gotest.app.feature.auth.ui.components.AuthLogo
import com.gotest.app.feature.auth.ui.components.AuthMaxWidth

/** Onboarding has no state, so the route only forwards navigation. */
@Composable
fun OnboardingRoute(
    onSignIn: () -> Unit,
    onRegister: () -> Unit,
    onParent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnboardingScreen(onSignIn = onSignIn, onRegister = onRegister, onParent = onParent, modifier = modifier)
}

@Composable
fun OnboardingScreen(
    onSignIn: () -> Unit,
    onRegister: () -> Unit,
    onParent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(GotestTheme.colors.bgSubtle)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AuthLogo(modifier = Modifier.align(Alignment.Start))
        Image(
            painter = painterResource(R.drawable.illus_onboarding),
            contentDescription = null,
            modifier = Modifier.widthIn(max = AuthMaxWidth).fillMaxWidth(),
        )
        GotestCard(modifier = Modifier.widthIn(max = AuthMaxWidth).fillMaxWidth(), verticalSpacing = spacing.xl) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                Text(
                    text = stringResource(R.string.onboarding_headline).uppercase(),
                    style = MaterialTheme.typography.displaySmall,
                    color = GotestTheme.colors.textBrandDark,
                )
                Text(
                    text = stringResource(R.string.onboarding_body),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal),
                    color = GotestTheme.colors.textSecondary,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                GotestButton(
                    text = stringResource(R.string.onboarding_sign_in),
                    onClick = onSignIn,
                    modifier = Modifier.fillMaxWidth(),
                )
                GotestButton(
                    text = stringResource(R.string.onboarding_register),
                    onClick = onRegister,
                    modifier = Modifier.fillMaxWidth(),
                    variant = GotestButtonVariant.Plain,
                )
                // A parent has its own way in from the first screen (T-061 L1).
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_parent_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GotestTheme.colors.textSecondary,
                    )
                    GotestButton(
                        text = stringResource(R.string.onboarding_parent_action),
                        onClick = onParent,
                        variant = GotestButtonVariant.Text,
                        size = GotestButtonSize.Medium,
                    )
                }
            }
            AuthCopyright()
        }
    }
}

@Preview(showBackground = true, heightDp = 956, widthDp = 440)
@Composable
private fun OnboardingScreenPreview() {
    GotestTheme {
        OnboardingScreen(onSignIn = {}, onRegister = {}, onParent = {})
    }
}
