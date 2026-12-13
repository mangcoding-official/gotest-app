package com.gotest.app.feature.appupdate.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestDialog
import com.gotest.app.core.designsystem.component.GotestDialogContent
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.openLink
import com.gotest.app.feature.appupdate.domain.LatestApp

/** "Versi baru Gotest sudah ada" over whatever screen the app opened on (DEC-198). */
@Composable
fun AppUpdatePrompt(
    modifier: Modifier = Modifier,
    viewModel: AppUpdateViewModel = hiltViewModel(),
) {
    val offer by viewModel.offer.collectAsStateWithLifecycle()
    val latest = offer ?: return
    val context = LocalContext.current
    GotestDialog(
        title = stringResource(R.string.app_update_title),
        message = latest.message(),
        note = stringResource(R.string.app_update_version, latest.versionName),
        confirmText = stringResource(R.string.app_update_download),
        onConfirm = {
            context.openLink(latest.link)
            viewModel.hide()
        },
        onDismissRequest = viewModel::hide,
        dismissText = stringResource(R.string.app_update_later),
        onDismiss = viewModel::later,
        icon = GotestIcons.Linear.ArrowCircleUp,
        modifier = modifier,
    )
}

@Composable
private fun LatestApp.message(): String = notes ?: stringResource(R.string.app_update_message_default)

@Preview(showBackground = true)
@Composable
private fun AppUpdatePromptPreview() {
    val latest = LatestApp(versionCode = 42, versionName = "1.0.42", notes = null, link = "https://gotest.id/")
    GotestTheme {
        GotestDialogContent(
            title = stringResource(R.string.app_update_title),
            message = latest.message(),
            note = stringResource(R.string.app_update_version, latest.versionName),
            confirmText = stringResource(R.string.app_update_download),
            onConfirm = {},
            dismissText = stringResource(R.string.app_update_later),
            icon = GotestIcons.Linear.ArrowCircleUp,
        )
    }
}
