package com.gotest.app.feature.mitra.ui.people

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestBackButton
import com.gotest.app.core.designsystem.component.GotestEmptyView
import com.gotest.app.core.designsystem.component.GotestErrorView
import com.gotest.app.core.designsystem.component.GotestLoadingView
import com.gotest.app.core.designsystem.component.GotestPullToRefresh
import com.gotest.app.core.designsystem.component.GotestTopAppBar
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.GotestFormat
import com.gotest.app.core.ui.ObserveAsEvents
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** What a people page does around its content: back, retry, and pull to refresh. */
data class PortalFrameActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onPullRefresh: () -> Unit,
)

/**
 * A people page of the portal: top bar, then loading, the server's sentence for a page that cannot be opened (404,
 * with Kembali), an error with retry, or [content] in one scrolling column with pull to refresh. [scrollState] lets
 * a page scroll to one of its parts (Panduan). [bottomBar] (T-071) shows with the content only.
 */
@Composable
fun <P : Any> PortalPageFrame(
    title: String,
    state: PortalPageState<P, *>,
    actions: PortalFrameActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    topActions: @Composable RowScope.() -> Unit = {},
    scrollState: ScrollState = rememberScrollState(),
    bottomBar: @Composable (P) -> Unit = {},
    content: @Composable ColumnScope.(P) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            GotestTopAppBar(
                title = title,
                subtitle = subtitle,
                navigationIcon = { GotestBackButton(onClick = actions.onBack) },
                actions = topActions,
            )
        },
        bottomBar = {
            state.page
                ?.takeIf { !state.isLoading && state.unavailable == null }
                ?.let { bottomBar(it) }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = GotestTheme.colors.bgSubtle,
        contentWindowInsets = WindowInsets.navigationBars,
    ) { padding ->
        val page = state.page
        val fill = Modifier.fillMaxSize().padding(padding)
        when {
            state.isLoading -> {
                GotestLoadingView(modifier = fill)
            }

            state.unavailable != null -> {
                GotestEmptyView(
                    icon = GotestIcons.Linear.Buildings,
                    title = stringResource(R.string.state_error_title),
                    message = state.unavailable,
                    modifier = fill,
                    actionText = stringResource(R.string.people_back),
                    onAction = actions.onBack,
                )
            }

            page == null -> {
                GotestErrorView(onRetry = actions.onRetry, modifier = fill)
            }

            else -> {
                GotestPullToRefresh(
                    isRefreshing = state.isRefreshing,
                    onRefresh = actions.onPullRefresh,
                    modifier = Modifier.padding(padding),
                ) {
                    val spacing = GotestTheme.spacing
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.lg),
                    ) {
                        content(page)
                    }
                }
            }
        }
    }
}

/**
 * Shows a page's one-off results in [snackbar]: the server's sentence, offline, and a saved download with Bagikan.
 * [onOpenClass] and [onClose] lead elsewhere after Buat Kelas and Arsipkan; [onOpenItem] opens a new Try Out or
 * Latihan; [onOpenWeb] opens a portal page on gotest.id; [onOpenPlan] a Rencana Belajar of the app.
 */
@Composable
fun PortalEffectsHandler(
    effects: Flow<PortalEffect>,
    snackbar: SnackbarHostState,
    onOpenClass: (Long) -> Unit = {},
    onClose: () -> Unit = {},
    onOpenWeb: (path: String) -> Unit = {},
    onOpenPlan: (PortalEffect.OpenPlan) -> Unit = {},
    onOpenItem: (Long) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val context = LocalContext.current
    ObserveAsEvents(effects) { effect ->
        when (effect) {
            is PortalEffect.OpenClass -> {
                onOpenClass(effect.id)
            }

            is PortalEffect.OpenItem -> {
                onOpenItem(effect.id)
            }

            PortalEffect.Closed -> {
                onClose()
            }

            is PortalEffect.OpenWeb -> {
                onOpenWeb(effect.path)
            }

            is PortalEffect.OpenPlan -> {
                onOpenPlan(effect)
            }

            is PortalEffect.Share -> {
                context.shareFile(effect.uri, effect.mime)
            }

            else -> {
                scope.launch {
                    when (effect) {
                        is PortalEffect.Message -> {
                            snackbar.showSnackbar(effect.text)
                        }

                        PortalEffect.Failed -> {
                            snackbar.showSnackbar(resources.getString(R.string.state_error_message))
                        }

                        PortalEffect.SaveFailed -> {
                            snackbar.showSnackbar(resources.getString(R.string.people_save_failed))
                        }

                        is PortalEffect.Saved -> {
                            val result =
                                snackbar.showSnackbar(
                                    message = resources.getString(R.string.people_saved),
                                    actionLabel = resources.getString(R.string.people_share),
                                    duration = SnackbarDuration.Long,
                                )
                            if (result == SnackbarResult.ActionPerformed) context.shareFile(effect.uri, effect.mime)
                        }

                        is PortalEffect.OpenClass, PortalEffect.Closed, is PortalEffect.OpenWeb,
                        is PortalEffect.Share, is PortalEffect.OpenPlan, is PortalEffect.OpenItem,
                        -> {}
                    }
                }
            }
        }
    }
}

/** Copy and share for links, codes, and a child's sign-in; [copySecret] for a text with a PIN or password. */
class PortalSharing internal constructor(
    val copy: (String) -> Unit,
    val copySecret: (String) -> Unit,
    val share: (String) -> Unit,
)

@Composable
fun rememberPortalSharing(): PortalSharing {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return PortalSharing(
        copy = { text -> scope.launch { clipboard.setClipEntry(ClipEntry(clipOf(text, sensitive = false))) } },
        copySecret = { text -> scope.launch { clipboard.setClipEntry(ClipEntry(clipOf(text, sensitive = true))) } },
        share = { text -> context.shareText(text) },
    )
}

/** A clip with a neutral label, never the copied text; [sensitive] hides it from clipboard previews. */
private fun clipOf(
    text: String,
    sensitive: Boolean,
): ClipData =
    ClipData.newPlainText(CLIP_LABEL, text).apply {
        if (sensitive) {
            val key =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ClipDescription.EXTRA_IS_SENSITIVE
                } else {
                    "android.content.extra.IS_SENSITIVE"
                }
            description.extras = PersistableBundle().apply { putBoolean(key, true) }
        }
    }

private const val CLIP_LABEL = "Gotest"

private fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null))
}

private fun Context.shareFile(
    uri: Uri,
    mime: String,
) {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(Intent.createChooser(send, null))
}

/** "6 Desember 2026" in WIB (the web's `formatDateWib`), from an ISO time or a `Y-m-d` date; "-" without one. */
fun wibDate(value: String?): String {
    if (value.isNullOrBlank()) return "-"
    return try {
        val date =
            if (value.length == DATE_LENGTH) {
                LocalDate.parse(value)
            } else {
                OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.of("Asia/Jakarta")).toLocalDate()
            }
        GotestFormat.longDate(date)
    } catch (_: DateTimeParseException) {
        value
    }
}

private const val DATE_LENGTH = 10
