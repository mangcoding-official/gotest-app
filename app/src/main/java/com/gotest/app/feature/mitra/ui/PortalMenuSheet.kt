package com.gotest.app.feature.mitra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBottomSheet
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestLoadingView
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PortalMenuItem
import com.gotest.app.feature.ruang.domain.MitraMembership

/** Where the menu leads: a portal page, another Mitra's portal, or a student space. */
data class PortalMenuActions(
    val onItem: (PortalMenuItem) -> Unit,
    val onOpenPortal: (code: String) -> Unit,
    val onOpenRuang: (code: String) -> Unit,
    val onDismiss: () -> Unit,
    /** Keluar under the menu (uji ruang keluarga 13 Des, T1); null: none. */
    val onSignOut: (() -> Unit)? = null,
)

/**
 * The portal menu on a phone (MitraShell M3b): the Mitra's name, the items in groups with Beranda current, the
 * account's other Mitra, then Keluar: a family phone is shared with the child (T1).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalMenuSheet(
    title: String,
    /** The menu as it was when the sheet opened; null while the Mitra's Isi paket is still loading (review R-3). */
    beranda: PortalBeranda?,
    words: PortalWords,
    actions: PortalMenuActions,
    modifier: Modifier = Modifier,
) {
    val spacing = GotestTheme.spacing
    GotestBottomSheet(onDismissRequest = actions.onDismiss, modifier = modifier) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = spacing.lg)
                    // Room under the last item, so Panduan is whole above the system bar (review R-7).
                    .padding(bottom = spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            SheetHeader(
                role = beranda?.let { portalRoleLabel(it.manager, words, it.family) }.orEmpty(),
                name = beranda?.page?.organization?.name ?: title,
                onClose = actions.onDismiss,
            )
            if (beranda == null) {
                GotestLoadingView(modifier = Modifier.fillMaxWidth().height(GotestTheme.sizes.emptyStateIcon))
                return@Column
            }
            beranda.menu.forEach { section ->
                MenuGroup(title = section.group?.let { menuGroupTitle(it, words) }) {
                    section.items.forEach { item ->
                        MenuRow(
                            label = menuLabel(item, words),
                            current = item == PortalMenuItem.Dashboard,
                            onClick = { actions.onItem(item) },
                        )
                    }
                }
            }
            OtherMitra(beranda.otherPortals, beranda.studentSpaces, actions)
            actions.onSignOut?.let { onSignOut ->
                GotestButton(
                    text = stringResource(R.string.account_sign_out_confirm),
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth(),
                    variant = GotestButtonVariant.Plain,
                    size = GotestButtonSize.Medium,
                )
            }
        }
    }
}

@Composable
private fun SheetHeader(
    role: String,
    name: String,
    onClose: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = role, style = MaterialTheme.typography.labelSmall, color = GotestTheme.colors.textSecondary)
            Text(
                text = name,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        GotestButton(
            text = stringResource(R.string.portal_menu_close),
            onClick = onClose,
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
        )
    }
}

@Composable
private fun OtherMitra(
    portals: List<MitraMembership>,
    spaces: List<MitraMembership>,
    actions: PortalMenuActions,
) {
    if (portals.isEmpty() && spaces.isEmpty()) return
    MenuGroup(title = stringResource(R.string.portal_group_switch)) {
        portals.forEach { mitra ->
            MenuRow(
                label = stringResource(R.string.ruang_menu_portal, mitra.name),
                current = false,
                onClick = { actions.onOpenPortal(mitra.code) },
            )
        }
        spaces.forEach { mitra ->
            MenuRow(
                label = stringResource(R.string.ruang_menu_space, mitra.name),
                current = false,
                onClick = { actions.onOpenRuang(mitra.code) },
            )
        }
    }
}

@Composable
private fun MenuGroup(
    title: String?,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xxs)) {
        title?.let {
            Text(
                text = it,
                modifier = Modifier.padding(horizontal = GotestTheme.spacing.md).semantics { heading() },
                style = MaterialTheme.typography.labelSmall,
                color = GotestTheme.colors.textSecondary,
            )
        }
        content()
    }
}

@Composable
private fun MenuRow(
    label: String,
    current: Boolean,
    onClick: () -> Unit,
) {
    val colors = GotestTheme.colors
    Text(
        text = label,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = GotestTheme.sizes.minTouchTarget)
                .background(if (current) colors.bgBrand else colors.bgApp, MaterialTheme.shapes.small)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { selected = current }
                .wrapContentHeight(Alignment.CenterVertically)
                .padding(horizontal = GotestTheme.spacing.md, vertical = GotestTheme.spacing.sm),
        style = MaterialTheme.typography.bodyMedium,
        color = if (current) colors.textOnBrand else colors.textSecondary,
    )
}
