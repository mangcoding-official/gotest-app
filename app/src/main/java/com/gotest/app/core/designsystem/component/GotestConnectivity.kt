package com.gotest.app.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.gotest.app.R
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme

/**
 * Whether the phone has a network (`ConnectivityMonitor`), provided once by the app shell. Previews
 * and tests have no shell, so the default is online.
 */
val LocalIsOnline = compositionLocalOf { true }

/** The strip at the top of every screen while the phone has no network; the screen moves down under it. */
@Composable
fun GotestOfflineStrip(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(GotestTheme.colors.textPrimary)
                    .statusBarsPadding()
                    .padding(vertical = GotestTheme.spacing.xs, horizontal = GotestTheme.spacing.screenHorizontal)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(GotestIcons.Linear.InfoCircle),
                contentDescription = null,
                tint = GotestTheme.colors.textOnBrand,
                modifier = Modifier.size(GotestTheme.sizes.iconSm),
            )
            Text(
                text = stringResource(R.string.state_offline_strip),
                style = MaterialTheme.typography.labelMedium,
                color = GotestTheme.colors.textOnBrand,
                modifier = Modifier.padding(start = GotestTheme.spacing.sm),
            )
        }
    }
}

/**
 * Pull down to reload a page that is already shown. [isRefreshing] is true only for a reload the user
 * started by pulling; a first load keeps the screen's own loading view. The indicator comes down from the
 * top of [modifier]'s area, so a screen drawn under the status bar pads it first. With [enabled] false the
 * page does not react to pulling (a step that reads itself, such as a game in progress).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GotestPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val state = rememberPullToRefreshState()
    Box(
        modifier =
            modifier.pullToRefresh(
                isRefreshing = isRefreshing,
                state = state,
                enabled = enabled,
                onRefresh = onRefresh,
            ),
    ) {
        content()
        PullToRefreshDefaults.Indicator(
            state = state,
            isRefreshing = isRefreshing,
            containerColor = GotestTheme.colors.bgApp,
            color = GotestTheme.colors.iconBrand,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}
