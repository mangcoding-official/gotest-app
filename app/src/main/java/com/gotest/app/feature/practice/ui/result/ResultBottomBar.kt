package com.gotest.app.feature.practice.ui.result

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestDivider
import com.gotest.app.core.designsystem.theme.GotestTheme

/**
 * The fixed bar under a Latihan or Try Out result (T-065 B6, B7): "Ke Beranda" first, then the
 * page's own next step ([trailing], each button with `Modifier.weight(1f)`), if any.
 */
@Composable
fun ResultBottomBar(
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val spacing = GotestTheme.spacing
    Column(modifier = modifier.fillMaxWidth().background(GotestTheme.colors.bgApp)) {
        GotestDivider()
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            GotestButton(
                text = stringResource(R.string.result_go_home),
                onClick = onGoHome,
                modifier = Modifier.weight(1f),
                variant = GotestButtonVariant.Plain,
            )
            trailing()
        }
    }
}
