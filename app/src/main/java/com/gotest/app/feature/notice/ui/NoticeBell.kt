package com.gotest.app.feature.notice.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestIconButton
import com.gotest.app.core.designsystem.icon.GotestIcons

/** The bell that opens Pemberitahuan, with its dot and the number not read yet in its description. */
@Composable
fun NoticeBell(
    unread: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GotestIconButton(
        icon = GotestIcons.Linear.Notification,
        contentDescription =
            if (unread > 0) {
                stringResource(R.string.notice_bell_unread, unread)
            } else {
                stringResource(R.string.notice_bell)
            },
        onClick = onClick,
        modifier = modifier,
        showBadge = unread > 0,
    )
}
