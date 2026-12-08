package com.gotest.app.feature.auth.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.auth.domain.MitraSignUpLinks

/** "Mendaftarkan Mitra?" under the Masuk and Daftar forms: both open the web's Mitra sign-up (DEC-174). */
@Composable
fun MitraSignUpSection(
    links: MitraSignUpLinks,
    onOpen: (href: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        Text(
            text = stringResource(R.string.auth_mitra_sign_up_title),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            color = GotestTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        GotestButton(
            text = stringResource(R.string.auth_mitra_sign_up_parent),
            onClick = { onOpen(links.parent) },
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
        )
        GotestButton(
            text = stringResource(R.string.auth_mitra_sign_up_institution),
            onClick = { onOpen(links.institution) },
            modifier = Modifier.fillMaxWidth(),
            variant = GotestButtonVariant.Plain,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MitraSignUpSectionPreview() {
    GotestTheme { MitraSignUpSection(links = MitraSignUpLinks(), onOpen = {}) }
}
