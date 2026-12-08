package com.gotest.app.feature.mitra.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestEmptyView
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.ruang.ui.components.RuangScaffold

/**
 * Kelas, Try Out sekolah, or Catatan Aktivitas opened for a Mitra that does not have that page (`pages`, a keluarga;
 * the server answers 404): a link that still leads here says so, with Kembali, instead of an empty page.
 */
@Composable
fun PortalPageClosed(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RuangScaffold(title = title, onBack = onBack, modifier = modifier) { padding ->
        GotestEmptyView(
            icon = GotestIcons.Linear.Buildings,
            title = stringResource(R.string.portal_closed_title),
            message = stringResource(R.string.portal_closed_text),
            modifier = Modifier.fillMaxSize().padding(padding),
            actionText = stringResource(R.string.portal_back),
            onAction = onBack,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PortalPageClosedPreview() {
    GotestTheme { PortalPageClosed(title = "Kelas", onBack = {}) }
}
