package com.gotest.app.feature.mitra.ui.family

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestDivider
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.FamilyChild
import com.gotest.app.feature.mitra.ui.people.levelLabel

/*
 * What the pages of a keluarga share (T-071): which child, the bar with the one main button, and the page after
 * something was given or made.
 */

/** "Raka · SD", or the name alone without a level. */
@Composable
fun childLabel(child: FamilyChild): String = listOfNotNull(child.name, levelLabel(child.level)).joinToString(" · ")

/** One pill per child; nothing for a single child, whose name the page already says. */
@Composable
fun FamilyChildPicker(
    children: List<FamilyChild>,
    selectedId: Long?,
    onSelect: (FamilyChild) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (children.size < 2) return
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm),
    ) {
        children.forEach { child ->
            GotestFilterPill(
                text = childLabel(child),
                selected = child.userId == selectedId,
                onClick = { onSelect(child) },
            )
        }
    }
}

/** A button of [FamilyBottomBar] or [FamilySuccessScreen]. */
@Immutable
data class FamilyAction(
    val text: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    @DrawableRes val leadingIcon: Int? = null,
)

/**
 * The fixed bar under a family page: one line of [summary], the one main button, and at most one quieter action. Give
 * it to the Scaffold's `bottomBar`.
 */
@Composable
fun FamilyBottomBar(
    primary: FamilyAction,
    modifier: Modifier = Modifier,
    summary: String? = null,
    secondary: FamilyAction? = null,
) {
    val spacing = GotestTheme.spacing
    Column(
        modifier = modifier.fillMaxWidth().background(GotestTheme.colors.bgApp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GotestDivider()
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            summary?.let {
                Text(
                    text = it,
                    modifier = Modifier.widthIn(max = ActionMaxWidth).fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = GotestTheme.colors.textSecondary,
                )
            }
            Actions(primary, secondary)
        }
    }
}

/** A line of the success page: "Isi" and "10 soal · Campur". */
@Immutable
data class FamilyDetail(
    val label: String,
    val value: String,
)

/**
 * The page after a Latihan was given or a plan was made: what happened, at most four [details], and where to go next.
 * It replaces the form, so Back (the caller's `BackHandler`) must not return to the form.
 */
@Composable
fun FamilySuccessScreen(
    title: String,
    message: String,
    details: List<FamilyDetail>,
    primary: FamilyAction,
    modifier: Modifier = Modifier,
    secondary: FamilyAction? = null,
) {
    val spacing = GotestTheme.spacing
    val colors = GotestTheme.colors
    Scaffold(
        modifier = modifier,
        bottomBar = { FamilyBottomBar(primary = primary, secondary = secondary) },
        containerColor = colors.bgSubtle,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(GotestIcons.Bold.TickCircle),
                contentDescription = null,
                modifier = Modifier.size(GotestTheme.sizes.emptyStateIcon),
                tint = colors.statusSuccess,
            )
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            if (details.isNotEmpty()) {
                GotestCard(modifier = Modifier.fillMaxWidth()) { details.forEach { DetailRow(it) } }
            }
        }
    }
}

@Composable
private fun DetailRow(detail: FamilyDetail) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.lg),
    ) {
        Text(
            text = detail.label,
            style = MaterialTheme.typography.bodyMedium,
            color = GotestTheme.colors.textSecondary,
        )
        Text(
            text = detail.value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = GotestTheme.colors.textPrimary,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun Actions(
    primary: FamilyAction,
    secondary: FamilyAction?,
) {
    val width = Modifier.widthIn(max = ActionMaxWidth).fillMaxWidth()
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        GotestButton(
            text = primary.text,
            onClick = primary.onClick,
            modifier = width,
            enabled = primary.enabled,
            leadingIcon = primary.leadingIcon,
        )
        secondary?.let {
            GotestButton(
                text = it.text,
                onClick = it.onClick,
                modifier = width,
                variant = GotestButtonVariant.Text,
                enabled = it.enabled,
                leadingIcon = it.leadingIcon,
            )
        }
    }
}

/** A main button does not stretch over a tablet. */
private val ActionMaxWidth = 360.dp

@Preview(showBackground = true, widthDp = 440, heightDp = 800)
@Composable
private fun FamilySuccessScreenPreview() {
    GotestTheme {
        FamilySuccessScreen(
            title = "Latihan terkirim ke Raka",
            message = "Latihan ini muncul di Beranda Raka.",
            details = listOf(FamilyDetail("Latihan", "Latihan Matematika"), FamilyDetail("Isi", "10 soal · Campur")),
            primary = FamilyAction("Selesai", {}),
            secondary = FamilyAction("Kabari lewat WhatsApp", {}),
        )
    }
}
