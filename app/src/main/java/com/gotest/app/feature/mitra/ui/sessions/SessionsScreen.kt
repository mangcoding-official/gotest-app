package com.gotest.app.feature.mitra.ui.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.CommunityState
import com.gotest.app.feature.mitra.domain.OwnTryout
import com.gotest.app.feature.mitra.domain.SessionDraft
import com.gotest.app.feature.mitra.domain.SessionRow
import com.gotest.app.feature.mitra.domain.SessionState
import com.gotest.app.feature.mitra.domain.SessionsPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.ClosedSentences
import com.gotest.app.feature.mitra.ui.content.CreateClosedNotice
import com.gotest.app.feature.mitra.ui.content.countText
import com.gotest.app.feature.mitra.ui.content.sessionStateLabel
import com.gotest.app.feature.mitra.ui.content.sessionStateTone
import com.gotest.app.feature.mitra.ui.exams.NoticeEffect
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.CardChip
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalItemCard
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.people.PortalSectionHeader
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.ui.components.serverWindow

/** Where the Try Out list leads: a session, a part on gotest.id, and Pengaturan for Ajukan paket. */
data class SessionsNavigation(
    val onBack: () -> Unit,
    val onOpenSession: (Long) -> Unit,
    val onOpenWeb: (path: String) -> Unit,
    val onOpenSettings: () -> Unit,
)

/** Everything the Try Out list does. */
data class SessionsActions(
    val frame: PortalFrameActions,
    val onCreate: (packageId: Long?) -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onEditDraft: (SessionDraft) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onOpenSession: (Long) -> Unit = {},
    val onOpenWeb: (path: String) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

@Composable
fun SessionsRoute(
    navigation: SessionsNavigation,
    modifier: Modifier = Modifier,
    viewModel: SessionsViewModel = hiltViewModel(),
    notice: String? = null,
    onNoticeClear: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    NoticeEffect(notice, snackbar, onNoticeClear)
    PortalEffectsHandler(
        viewModel.effects,
        snackbar,
        onOpenWeb = navigation.onOpenWeb,
        onOpenItem = navigation.onOpenSession,
    )
    // Back from a session or from gotest.id: the list again.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    SessionsScreen(
        state = state,
        words = portalWords(viewModel.family),
        manager = viewModel.manager,
        actions =
            SessionsActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onCreate = viewModel::openCreate,
                onDismiss = { viewModel.open(null) },
                onEditDraft = { draft -> viewModel.editDraft { draft } },
                onSubmit = viewModel::submit,
                onOpenSession = navigation.onOpenSession,
                onOpenWeb = viewModel::openWeb,
                onOpenSettings = navigation.onOpenSettings,
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The Mitra's Try Outs (web Mitra/Sessions/Index), Jadwalkan Try Out, and the Try Outs it built itself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionsScreen(
    state: PortalPageState<SessionsPage, SessionsDialog>,
    words: PortalWords,
    manager: Boolean,
    actions: SessionsActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = stringResource(R.string.portal_nav_sessions),
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        subtitle =
            page?.let {
                stringResource(if (it.bankOpen) R.string.sessions_subtitle_bank else R.string.sessions_subtitle)
            },
    ) { loaded ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
            GotestButton(
                text = stringResource(R.string.sessions_schedule),
                onClick = { actions.onCreate(null) },
                size = GotestButtonSize.Small,
                enabled = loaded.canCreate,
            )
            if (loaded.bankOpen) {
                GotestButton(
                    text = stringResource(R.string.sessions_build),
                    onClick = { actions.onOpenWeb(BUILD_PATH) },
                    variant = GotestButtonVariant.Plain,
                    size = GotestButtonSize.Small,
                )
            }
        }
        if (!loaded.canCreate) {
            CreateClosedNotice(
                planEnded = loaded.planEnded,
                manager = manager,
                sentences =
                    ClosedSentences(
                        ended = stringResource(R.string.sessions_closed_ended),
                        none = stringResource(R.string.sessions_closed_none),
                    ),
                onOpenSettings = actions.onOpenSettings,
            )
        }
        if (loaded.drafts.isNotEmpty() || loaded.ownPackages.isNotEmpty()) OwnTryouts(loaded, actions)
        if (loaded.sessions.isEmpty()) Body(stringResource(R.string.sessions_empty))
        loaded.sessions.forEach { session -> SessionCard(session, onOpen = { actions.onOpenSession(session.id) }) }
    }
    val dialog = state.dialog as? SessionsDialog.Create
    if (page != null && dialog != null) {
        SessionFormSheet(
            page = page,
            draft = dialog.draft,
            state = state,
            words = words,
            teacher = !manager,
            actions = actions,
        )
    }
}

/** "Paket Try Out Mitra" (F6-3): drafts and Try Outs built from the Bank Soal, in the app's builder (T-059). */
@Composable
private fun OwnTryouts(
    page: SessionsPage,
    actions: SessionsActions,
) {
    PortalSectionHeader(title = stringResource(R.string.sessions_own_title))
    page.drafts.forEach { draft ->
        PortalItemCard(
            title = draft.name,
            lines = listOf(stringResource(R.string.sessions_draft_line, draft.questionCount)),
            actions =
                listOf(
                    CardAction(stringResource(R.string.content_continue), { actions.onOpenWeb(packagePath(draft.id)) }),
                ),
        )
    }
    page.ownPackages.forEach { pack -> OwnTryoutCard(pack, page.canCreate, actions) }
}

@Composable
private fun OwnTryoutCard(
    pack: OwnTryout,
    canCreate: Boolean,
    actions: SessionsActions,
) {
    val line = stringResource(R.string.sessions_own_line, pack.questionCount, pack.sections, pack.durationMinutes)
    val people = pack.people?.let { stringResource(R.string.content_people, countText(it)) }
    val community = pack.community
    PortalItemCard(
        title = pack.name,
        lines = listOfNotNull(listOfNotNull(line, people).joinToString(" · "), community?.let { communityLine(it) }),
        actions =
            listOfNotNull(
                CardAction(
                    stringResource(R.string.sessions_schedule_row),
                    { actions.onCreate(pack.id) },
                    enabled = canCreate,
                ),
                CardAction(stringResource(R.string.content_edit), { actions.onOpenWeb(packagePath(pack.id)) })
                    .takeIf { pack.canManage && !pack.frozen },
                CardAction(
                    stringResource(R.string.content_copy),
                    { actions.onOpenWeb(copyPath(pack.id)) },
                    enabled = canCreate,
                ).takeIf { pack.frozen },
                // The web list shows the plan's buy link while creating is closed (P-1): Statistik only while open.
                CardAction(stringResource(R.string.content_stats), { actions.onOpenWeb(statsPath(pack.id)) })
                    .takeIf { pack.hasStats && canCreate },
                community?.takeIf { it.canShare }?.let {
                    val label = if (it.live) R.string.community_new_version else R.string.community_share
                    CardAction(stringResource(label), { actions.onOpenWeb(communityPath(pack.id, it, share = true)) })
                },
                community?.takeIf { it.canWithdraw }?.let {
                    CardAction(stringResource(R.string.community_withdraw), {
                        actions.onOpenWeb(communityPath(pack.id, it, share = false))
                    }, danger = true)
                },
            ),
    )
}

@Composable
private fun SessionCard(
    session: SessionRow,
    onOpen: () -> Unit,
) {
    PortalItemCard(
        title = session.title,
        onOpen = onOpen,
        lines =
            listOfNotNull(
                session.packageName,
                stringResource(R.string.sessions_window, serverWindow(session.startsAt), serverWindow(session.endsAt)),
                stringResource(R.string.sessions_finished, session.finishedCount, session.participantsCount),
            ),
        chips = listOf(CardChip(sessionStateLabel(session.state), sessionStateTone(session.state))),
    )
}

/** Susun Try Out Sendiri, the app's builder (web `mitra.packages.create` with `jenis=tryout`). */
private const val BUILD_PATH = "paket/susun?jenis=tryout"

/** A package built from the Bank Soal in the app's builder (web `mitra.packages.edit`). */
internal fun packagePath(id: Long): String = "paket/$id/susun"

/** Buat Salinan of a built package: the copy opens in the builder. */
internal fun copyPath(id: Long): String = "paket/$id/salin"

/** Statistik pembuat of a shared package; a Latihan reads it from its own page ([practice]). */
internal fun statsPath(
    id: Long,
    practice: Boolean = false,
): String = "paket/$id/statistik" + if (practice) "?latihan=1" else ""

/** Bagikan ke Komunitas ([share]) or Tarik dari Komunitas of a package, with what its state allows. */
internal fun communityPath(
    id: Long,
    community: CommunityState,
    share: Boolean,
): String {
    val live = if (community.live) 1 else 0
    val send = if (share) 1 else 0
    val withdraw = if (!share && community.canWithdraw) 1 else 0
    return "paket/$id/komunitas?live=$live&kirim=$send&tarik=$withdraw"
}

/** The badge line of a shared package (web CommunityBadge), or null when it was never shared. */
@Composable
internal fun communityLine(community: CommunityState): String? {
    val state = community.state ?: return null
    val badge =
        when (state) {
            CommunityState.PENDING -> stringResource(R.string.community_state_pending)
            CommunityState.NEW_VERSION -> stringResource(R.string.community_state_new_version)
            CommunityState.APPROVED -> stringResource(R.string.community_state_approved)
            else -> stringResource(R.string.community_state_rejected)
        }
    val reason =
        community.reason
            ?.takeIf {
                state == CommunityState.REJECTED
            }?.let { stringResource(R.string.community_reason, it) }
    return listOfNotNull(badge, reason).joinToString(" · ")
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun SessionsScreenPreview() {
    GotestTheme {
        SessionsScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        SessionsPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            sessions =
                                listOf(
                                    SessionRow(
                                        1,
                                        "Try Out UTBK Gelombang 2",
                                        "Try Out UTBK-SNBT Lengkap",
                                        SessionState.RUNNING,
                                        "2026-12-08T01:00:00Z",
                                        "2026-12-09T01:00:00Z",
                                        30,
                                        12,
                                    ),
                                ),
                            ownPackages = listOf(OwnTryout(2, "Try Out Fisika", 30, 2, 60, canManage = true)),
                            bankOpen = true,
                            canCreate = false,
                        ),
                ),
            words = portalWords(family = false),
            manager = true,
            actions = SessionsActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
