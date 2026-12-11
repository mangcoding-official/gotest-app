package com.gotest.app.feature.auth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gotest.app.core.designsystem.component.GotestBackButton
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.theme.GotestTheme

/** The widest an auth form or illustration gets, so a tablet keeps it readable in the middle (T-061). */
internal val AuthMaxWidth = 600.dp

/**
 * Full-height card used by "Auth / Daftar" and "Auth / Lupa Password": back button and heading
 * on top, then the scrollable form.
 */
@Composable
fun AuthFormCard(
    title: String,
    subtitle: String,
    /** Null on a page with nowhere to go back to, such as "Menunggu persetujuan orang tua". */
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(GotestTheme.spacing.lg),
    /** Stays under the heading while the form scrolls, such as the Mitra gate's step ribbon (review R-5). */
    pinned: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = GotestTheme.spacing
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(GotestTheme.colors.bgSubtle)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
        // On a tablet the form keeps a readable width in the middle instead of stretching (T-061).
        contentAlignment = Alignment.TopCenter,
    ) {
        GotestCard(
            modifier = Modifier.fillMaxHeight().widthIn(max = AuthMaxWidth).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            contentPadding = contentPadding,
            verticalSpacing = spacing.xl,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) GotestBackButton(onClick = onBack)
                AuthHeading(title = title, subtitle = subtitle)
            }
            pinned?.invoke()
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.xl),
                content = content,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 440, heightDp = 600)
@Composable
private fun AuthFormCardPreview() {
    GotestTheme {
        AuthFormCard(title = "Lupa Password ?", subtitle = "Masukkan email untuk mereset password", onBack = {}) {
            AuthCopyright()
        }
    }
}
