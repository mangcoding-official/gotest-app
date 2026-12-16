package com.gotest.app.feature.mitra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestEmptyView
import com.gotest.app.core.designsystem.component.GotestErrorView
import com.gotest.app.core.designsystem.component.GotestIconButton
import com.gotest.app.core.designsystem.component.GotestLoadingView
import com.gotest.app.core.designsystem.component.GotestPullToRefresh
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.core.ui.ObserveAsEvents
import com.gotest.app.feature.mitra.domain.CommunityNews
import com.gotest.app.feature.mitra.domain.FamilyResults
import com.gotest.app.feature.mitra.domain.MitraPortalPage
import com.gotest.app.feature.mitra.domain.PortalAppPage
import com.gotest.app.feature.mitra.domain.PortalMenu
import com.gotest.app.feature.mitra.domain.PortalMenuItem
import com.gotest.app.feature.mitra.domain.PortalSeats
import com.gotest.app.feature.mitra.domain.PortalSubscription
import com.gotest.app.feature.mitra.domain.PortalTeachers
import com.gotest.app.feature.mitra.domain.StartChecklist
import com.gotest.app.feature.mitra.domain.portalAppPage
import com.gotest.app.feature.mitra.domain.portalWebPath
import com.gotest.app.feature.notice.ui.NoticeBell
import com.gotest.app.feature.notice.ui.NoticeBellViewModel
import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.MitraRef
import com.gotest.app.feature.ruang.domain.PortalPages
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone
import com.gotest.app.feature.ruang.ui.components.RuangScaffold

/**
 * What a portal page of the app is opened with, from Beranda: its Mitra, the Mitra's words, the member's role, and the
 * portal pages the Mitra has ([closed] in the route).
 */
data class PortalPageArgs(
    val code: String,
    val family: Boolean,
    val manager: Boolean,
    val pages: PortalPages = PortalPages(),
) {
    val closed: Int get() = pages.closedFlags()
}

/** Where the portal leads. Pages the app does not have yet open on gotest.id. */
data class PortalNavigation(
    val onBack: () -> Unit,
    /** A portal page in the app (A4-2, A4-5): Siswa/Anak, Pengajar, Kelas, Rencana Belajar, Progres, and the rest. */
    val onOpenAppPage: (args: PortalPageArgs, page: PortalAppPage) -> Unit,
    /** A gotest.id path such as `/mitra/{code}/kelas`. */
    val onOpenWeb: (href: String) -> Unit,
    val onOpenMainBareng: (code: String) -> Unit,
    val onOpenPortal: (code: String) -> Unit,
    val onOpenRuang: (code: String) -> Unit,
    /** Pemberitahuan (Buat di latar belakang finished or stopped). */
    val onOpenNotices: () -> Unit = {},
    /** After Keluar in the menu: the first screen, as from Profil. */
    val onSignedOut: () -> Unit = {},
)

@Composable
fun PortalRoute(
    navigation: PortalNavigation,
    modifier: Modifier = Modifier,
    viewModel: PortalViewModel = hiltViewModel(),
    bell: NoticeBellViewModel = hiltViewModel(),
    signOut: PortalSignOutViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val unread by bell.unread.collectAsStateWithLifecycle()
    val signOutState by signOut.state.collectAsStateWithLifecycle()
    ObserveAsEvents(signOut.signedOut) { navigation.onSignedOut() }
    // Back from a page on gotest.id: the numbers again, as the web reloads Beranda; the Pemberitahuan not read too.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        bell.refresh()
        onPauseOrDispose { }
    }
    val code = viewModel.code
    val openPage: (String) -> Unit = { path ->
        val appPage = portalAppPage(path)
        val beranda = uiState.beranda
        if (appPage != null && beranda != null) {
            val args = PortalPageArgs(code, beranda.family, beranda.manager, beranda.pages)
            navigation.onOpenAppPage(args, appPage)
        } else {
            navigation.onOpenWeb(portalWebPath(code, path))
        }
    }
    PortalScreen(
        uiState = uiState,
        actions =
            PortalActions(
                onBack = navigation.onBack,
                onRetry = viewModel::retry,
                onPullRefresh = viewModel::pullRefresh,
                onMenuOpenChange = viewModel::setMenuOpen,
                onStartHiddenChange = viewModel::setStartHidden,
                onOpenPage = openPage,
                onRetryFamilyResults = viewModel::retryFamilyResults,
                onMenuItem = { item ->
                    viewModel.setMenuOpen(false)
                    when {
                        item == PortalMenuItem.MainBareng -> navigation.onOpenMainBareng(code)
                        item.webPath != null -> openPage(item.webPath)
                    }
                },
                onOpenPortal = navigation.onOpenPortal,
                onOpenRuang = navigation.onOpenRuang,
                onOpenNotices = navigation.onOpenNotices,
                onSignOut = {
                    viewModel.setMenuOpen(false)
                    signOut.ask()
                },
            ),
        modifier = modifier,
        unreadNotices = unread,
    )
    if (signOutState.showDialog) {
        PortalSignOutDialog(
            onConfirm = signOut::confirm,
            onDismiss = signOut::dismiss,
            family = uiState.beranda?.family == true,
        )
    }
}

data class PortalActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onPullRefresh: () -> Unit = {},
    val onMenuOpenChange: (Boolean) -> Unit = {},
    val onStartHiddenChange: (Boolean) -> Unit = {},
    /** A page of this Mitra's portal on gotest.id, by its path under `/mitra/{code}`. */
    val onOpenPage: (path: String) -> Unit = {},
    val onMenuItem: (PortalMenuItem) -> Unit = {},
    val onOpenPortal: (code: String) -> Unit = {},
    val onOpenRuang: (code: String) -> Unit = {},
    /** Null: no bell. */
    val onOpenNotices: (() -> Unit)? = null,
    /** Coba Lagi on a parent's "Hasil terbaru anak". */
    val onRetryFamilyResults: () -> Unit = {},
    /** Keluar at the end of the menu (T1); null: no Keluar. */
    val onSignOut: (() -> Unit)? = null,
)

@Composable
fun PortalScreen(
    uiState: PortalUiState,
    actions: PortalActions,
    modifier: Modifier = Modifier,
    unreadNotices: Int = 0,
) {
    val beranda = uiState.beranda
    val words = portalWords(beranda?.family == true, beranda?.pages ?: PortalPages())
    RuangScaffold(
        title = beranda?.page?.organization?.name ?: stringResource(R.string.portal_role_manager),
        subtitle = beranda?.let { portalRoleLabel(it.manager, words, it.family) },
        onBack = actions.onBack,
        modifier = modifier,
        actions = {
            actions.onOpenNotices?.let { NoticeBell(unreadNotices, it) }
            if (beranda != null) {
                GotestIconButton(
                    icon = GotestIcons.Linear.Menu,
                    contentDescription = stringResource(R.string.portal_menu),
                    onClick = { actions.onMenuOpenChange(true) },
                )
            }
        },
    ) { padding ->
        when {
            uiState.isLoading -> {
                GotestLoadingView(modifier = Modifier.fillMaxSize().padding(padding))
            }

            uiState.unavailable != null -> {
                GotestEmptyView(
                    icon = GotestIcons.Linear.Buildings,
                    title = stringResource(R.string.state_error_title),
                    message = uiState.unavailable,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    actionText = stringResource(R.string.portal_back),
                    onAction = actions.onBack,
                )
            }

            beranda == null -> {
                GotestErrorView(onRetry = actions.onRetry, modifier = Modifier.fillMaxSize().padding(padding))
            }

            else -> {
                GotestPullToRefresh(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = actions.onPullRefresh,
                    modifier = Modifier.padding(padding),
                ) {
                    PortalContent(
                        beranda = beranda,
                        words = words,
                        startHidden = uiState.startHidden,
                        actions = actions,
                        familyResults = uiState.familyResults,
                    )
                }
            }
        }
    }
    if (beranda != null && uiState.menuOpen) {
        PortalMenuSheet(
            title = beranda.page.organization.name,
            beranda = uiState.menu,
            words = words,
            actions =
                PortalMenuActions(
                    onItem = actions.onMenuItem,
                    onOpenPortal = actions.onOpenPortal,
                    onOpenRuang = actions.onOpenRuang,
                    onDismiss = { actions.onMenuOpenChange(false) },
                    onSignOut = actions.onSignOut,
                ),
        )
    }
}

/** Beranda on a phone, one column, in the web's order (Mitra/Dashboard). */
@Composable
private fun PortalContent(
    beranda: PortalBeranda,
    words: PortalWords,
    startHidden: Boolean,
    actions: PortalActions,
    familyResults: FamilyResults? = null,
) {
    val spacing = GotestTheme.spacing
    val page = beranda.page
    val seats = page.seats
    val teachers = page.teachers
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        if (!page.planActive) {
            PlanNotice(page = page, words = words, onRequestPlan = { actions.onOpenPage(PATH_SETTINGS) })
        }
        beranda.teacherSeatsFull?.let { message ->
            NoticeBox(text = message, tone = NoticeTone.Danger)
        }
        // A parent's first question is how the children are doing (T-061 L6, T-108).
        familyResults?.let { results ->
            FamilyResultsCard(
                results = results,
                practiceOpen = page.publishedPracticeCount != null,
                onOpenPage = actions.onOpenPage,
                onRetry = actions.onRetryFamilyResults,
            )
        }
        if (beranda.noClass) {
            NoClassCard(practiceOpen = page.publishedPracticeCount != null, examsOpen = beranda.member.exams)
        }
        if (beranda.startOpen) {
            PortalStartChecklist(
                checklist = beranda.checklist,
                words = words,
                hidden = startHidden,
                onHiddenChange = actions.onStartHiddenChange,
                onOpenPage = actions.onOpenPage,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (beranda.manager && seats != null && teachers != null) {
            ManagerStats(beranda, seats, teachers, words, onOpenPage = actions.onOpenPage)
        } else {
            TeacherStats(beranda = beranda, words = words)
        }
        if (beranda.showsNoStudents(startHidden)) {
            NoStudentsCard(words = words, onInvite = { actions.onOpenPage(PATH_STUDENTS) })
        }
        // Without Try Out sekolah (`pages.sessions`, a keluarga) there is no Try Out terdekat (web Mitra/Dashboard).
        if (page.upcomingSessions.isNotEmpty() && beranda.pages.sessions) {
            UpcomingSessions(sessions = page.upcomingSessions, onOpen = { actions.onOpenPage("simulasi/${it.id}") })
        }
        if (page.communityNews.isNotEmpty()) {
            CommunityNewsList(
                news = page.communityNews,
                onOpen = { item -> newsPath(item, beranda.pages)?.let(actions.onOpenPage) },
            )
        }
    }
}

/**
 * A Latihan shared to the Komunitas opens its page; anything else the Try Out list, or nothing (Beranda stays) when the
 * Mitra has no Try Out sekolah (web Mitra/Dashboard).
 */
internal fun newsPath(
    news: CommunityNews,
    pages: PortalPages,
): String? {
    val packageId = news.packageId
    return when {
        news.mode == CommunityNews.MODE_PRACTICE && packageId != null -> "latihan/$packageId"
        pages.sessions -> "simulasi"
        else -> null
    }
}

private const val PATH_STUDENTS = "siswa"
private const val PATH_SETTINGS = "pengaturan"

private val previewMember =
    MitraMembership(code = "SMANUS", name = "SMA Nusantara", type = "sekolah", role = "pengelola", exams = true)

private val previewPage =
    MitraPortalPage(
        organization = MitraRef("SMA Nusantara", "SMANUS"),
        role = "pengelola",
        seats =
            PortalSeats(
                limit = 100,
                active = 88,
                pending = 4,
                state = PortalSeats.STATE_NEAR,
                message = "Kuota siswa hampir penuh: 92 dari 100.",
                used = 88,
            ),
        teachers = PortalTeachers(used = 3, pending = 1, limit = 5),
        subscription = PortalSubscription("Paket Sekolah 100", "2027-06-30T00:00:00+07:00"),
        planActive = true,
        classesCount = 4,
        studentsCount = 88,
        activeStudents = 61,
        bankQuestionsCount = 0,
        publishedPracticeCount = 2,
    )

@Preview(showBackground = true, heightDp = 1400)
@Composable
private fun PortalScreenPreview() {
    GotestTheme {
        PortalScreen(
            uiState =
                PortalUiState(
                    isLoading = false,
                    beranda =
                        PortalBeranda(
                            page = previewPage,
                            member = previewMember,
                            menu = PortalMenu.sections(previewMember),
                            checklist = StartChecklist.of(previewPage, family = false),
                        ),
                ),
            actions = PortalActions(onBack = {}, onRetry = {}),
        )
    }
}
