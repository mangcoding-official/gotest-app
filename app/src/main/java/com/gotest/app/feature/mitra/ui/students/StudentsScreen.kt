package com.gotest.app.feature.mitra.ui.students

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.gotest.app.feature.mitra.data.MIME_CSV
import com.gotest.app.feature.mitra.data.MIME_XLSX
import com.gotest.app.feature.mitra.domain.PortalStudent
import com.gotest.app.feature.mitra.domain.PremiumSeats
import com.gotest.app.feature.mitra.domain.StudentSeatPanel
import com.gotest.app.feature.mitra.domain.StudentSeats
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.content.ClosedSentences
import com.gotest.app.feature.mitra.ui.content.CreateClosedNotice
import com.gotest.app.feature.mitra.ui.people.PortalEffectsHandler
import com.gotest.app.feature.mitra.ui.people.PortalFrameActions
import com.gotest.app.feature.mitra.ui.people.PortalNote
import com.gotest.app.feature.mitra.ui.people.PortalPageFrame
import com.gotest.app.feature.mitra.ui.people.PortalPageState
import com.gotest.app.feature.mitra.ui.portalWords
import com.gotest.app.feature.ruang.domain.MitraRef

/** Where Siswa/Anak leads: back, and a student's Perkembangan (by account id). */
data class StudentsNavigation(
    val onBack: () -> Unit,
    val onOpenProgress: (userId: Long) -> Unit,
    /** Ajukan paket: the app's Pengaturan. */
    val onOpenSettings: () -> Unit = {},
    /** A portal page by its web path (`latihan`, `rencana`); [manager] as the page says of this member. */
    val onOpenPage: (path: String, manager: Boolean) -> Unit = { _, _ -> },
)

/** Everything Siswa/Anak can do; the dialogs are opened through [onOpen]. */
data class StudentsActions(
    val frame: PortalFrameActions,
    val onOpen: (StudentsDialog?) -> Unit = {},
    val onStudent: (StudentAction) -> Unit = {},
    val onChild: (ChildAction) -> Unit = {},
    val onRoster: (RosterAction) -> Unit = {},
    val onFilter: (PremiumFilter) -> Unit = {},
    /** Opens the file picker for Unggah Daftar, then checks the file with this level. */
    val onPickRoster: (educationLevel: String?) -> Unit = {},
    val onOpenProgress: (userId: Long) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    /** Beri latihan and Rencana belajar on a keluarga's child card. */
    val onOpenPage: (path: String) -> Unit = {},
)

@Composable
fun StudentsRoute(
    navigation: StudentsNavigation,
    modifier: Modifier = Modifier,
    viewModel: StudentsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    PortalEffectsHandler(viewModel.effects, snackbar)
    // Back from a student's progress: the list again, as the web reloads it.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    var pickLevel by rememberSaveable { mutableStateOf<String?>(null) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.onRosterAction(RosterAction.Check(it.toString(), pickLevel)) }
        }
    StudentsScreen(
        state = state,
        filter = filter,
        words = portalWords(viewModel.family, viewModel.pages),
        actions =
            StudentsActions(
                frame = PortalFrameActions(navigation.onBack, viewModel::retry, viewModel::pullRefresh),
                onOpen = viewModel::open,
                onStudent = viewModel::onStudentAction,
                onChild = viewModel::onChildAction,
                onRoster = viewModel::onRosterAction,
                onFilter = viewModel::setFilter,
                onPickRoster = { level ->
                    pickLevel = level
                    picker.launch(ROSTER_TYPES)
                },
                onOpenProgress = navigation.onOpenProgress,
                onOpenSettings = navigation.onOpenSettings,
                onOpenPage = { path -> navigation.onOpenPage(path, state.page?.canManageStudents == true) },
            ),
        snackbar = snackbar,
        modifier = modifier,
    )
}

/** The types the picker offers: Excel and CSV, as some phones name CSV files. */
private val ROSTER_TYPES =
    arrayOf(MIME_XLSX, MIME_CSV, "text/comma-separated-values", "application/vnd.ms-excel", "text/plain")

@Composable
fun StudentsScreen(
    state: PortalPageState<StudentsPage, StudentsDialog>,
    filter: PremiumFilter,
    words: PortalWords,
    actions: StudentsActions,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val page = state.page
    PortalPageFrame(
        title = words.studentCap,
        subtitle = page?.let { if (words.family) familySeatsLine(it) else seatsLine(it, words) },
        state = state,
        actions = actions.frame,
        snackbar = snackbar,
        modifier = modifier,
        topActions = { if (words.family && page != null) AddChildAction(page, actions.onOpen) },
    ) { loaded ->
        if (words.family) {
            FamilyStudents(page = loaded, filter = filter, words = words, actions = actions)
            return@PortalPageFrame
        }
        StudentsHeaderButtons(page = loaded, words = words, onOpen = actions.onOpen)
        if (loaded.noPlan && loaded.canManageStudents) {
            val closed = stringResource(R.string.students_closed, words.studentCap)
            CreateClosedNotice(
                planEnded = false,
                manager = true,
                sentences = ClosedSentences(ended = closed, none = closed),
                onOpenSettings = actions.onOpenSettings,
            )
        }
        if (loaded.full) PortalNote(stringResource(R.string.students_full, words.student))
        StudentsList(page = loaded, filter = filter, words = words, actions = actions)
        RemovedChildren(rows = loaded.removedChildren, actions = actions)
        // No Kode event in a Mitra without them (`pages.event_codes`, a keluarga), like the web.
        if (loaded.canManageStudents && words.pages.eventCodes) {
            JoinCodes(codes = loaded.joinCodes, onOpen = actions.onOpen)
        }
    }
    if (page != null) {
        StudentsDialogs(state = state, page = page, words = words, actions = actions)
    }
}

/**
 * A keluarga's Anak (uji ruang keluarga putaran 2): no Unggah Daftar, Tambah anak in the top bar, Undang as a link,
 * one card per child, the removed children, and Cara anak masuk.
 */
@Composable
private fun FamilyStudents(
    page: StudentsPage,
    filter: PremiumFilter,
    words: PortalWords,
    actions: StudentsActions,
) {
    if (page.noPlan && page.canManageStudents) {
        val closed = stringResource(R.string.students_closed, words.studentCap)
        CreateClosedNotice(
            planEnded = false,
            manager = true,
            sentences = ClosedSentences(ended = closed, none = closed),
            onOpenSettings = actions.onOpenSettings,
        )
    }
    if (page.full) PortalNote(stringResource(R.string.family_full))
    if (page.canManageStudents) {
        GotestButton(
            text = stringResource(R.string.family_invite_link),
            onClick = { actions.onOpen(StudentsDialog.Invite) },
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
            enabled = !page.full && !page.noPlan,
        )
    }
    StudentsList(page = page, filter = filter, words = words, actions = actions)
    RemovedChildren(rows = page.removedChildren, actions = actions)
    if (page.canAddChild) FamilyLoginCard(page = page, onRenew = { actions.onOpen(StudentsDialog.NewFamilyCode) })
}

/** Tambah anak, the only button over a keluarga's Anak; closed while every place is taken or no plan runs. */
@Composable
private fun AddChildAction(
    page: StudentsPage,
    onOpen: (StudentsDialog) -> Unit,
) {
    if (!page.canAddChild) return
    GotestButton(
        text = stringResource(R.string.students_add_child),
        onClick = { onOpen(StudentsDialog.AddChild) },
        variant = GotestButtonVariant.Text,
        size = GotestButtonSize.Small,
        enabled = !page.full && !page.noPlan,
    )
}

/** "2 dari 2 tempat anak terisi": a keluarga counts places for children, not kursi. */
@Composable
private fun familySeatsLine(page: StudentsPage): String? {
    val seats = page.seats ?: return null
    val limit = seats.limit
    return when {
        seats.unlimited -> stringResource(R.string.family_seats_unlimited, seats.used + seats.pending)
        limit == null -> null
        else -> stringResource(R.string.family_seats, seats.used + seats.pending, limit)
    }
}

/** Unggah Daftar, Undang, and Tambah anak (the web's header buttons); closed while seats are full or no plan runs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentsHeaderButtons(
    page: StudentsPage,
    words: PortalWords,
    onOpen: (StudentsDialog) -> Unit,
) {
    val open = !page.full && !page.noPlan
    if (!page.canManageStudents && !page.canAddChild) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        if (page.canManageStudents) {
            GotestButton(
                text = stringResource(R.string.students_upload),
                onClick = { onOpen(StudentsDialog.Upload()) },
                variant = GotestButtonVariant.Plain,
                size = GotestButtonSize.Small,
                enabled = open,
            )
            GotestButton(
                text = stringResource(R.string.students_invite, words.studentCap),
                onClick = { onOpen(StudentsDialog.Invite) },
                variant = if (page.canAddChild) GotestButtonVariant.Plain else GotestButtonVariant.Filled,
                size = GotestButtonSize.Small,
                enabled = open,
            )
        }
        if (page.canAddChild) {
            GotestButton(
                text = stringResource(R.string.students_add_child),
                onClick = { onOpen(StudentsDialog.AddChild) },
                size = GotestButtonSize.Small,
                enabled = open,
            )
        }
    }
}

/** "92 dari 100 kursi terpakai (88 siswa, 4 undangan)" (the web's subtitle); null for a pengajar or without a plan. */
@Composable
private fun seatsLine(
    page: StudentsPage,
    words: PortalWords,
): String? {
    val seats = page.seats ?: return null
    val limit = seats.limit
    return when {
        seats.unlimited -> {
            stringResource(R.string.students_seats_unlimited, seats.used, words.student)
        }

        limit == null -> {
            null
        }

        seats.pending > 0 -> {
            stringResource(
                R.string.students_seats_pending,
                seats.used + seats.pending,
                limit,
                seats.used,
                words.student,
                seats.pending,
            )
        }

        else -> {
            stringResource(R.string.students_seats, seats.used, limit)
        }
    }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun StudentsScreenPreview() {
    GotestTheme {
        StudentsScreen(
            state =
                PortalPageState(
                    isLoading = false,
                    page =
                        StudentsPage(
                            organization = MitraRef("SMA Nusantara", "SMANUS"),
                            canManageStudents = true,
                            seats = StudentSeats(used = 5, pending = 2, limit = 100, entryLimit = 110),
                            seatPanel = StudentSeatPanel(PremiumSeats(3, 1)),
                            rosterClasses = true,
                            students =
                                listOf(
                                    PortalStudent(1, 11, "Alya", "alya@mail.com", "2026-11-01T08:00:00+07:00"),
                                ),
                        ),
                ),
            filter = PremiumFilter.All,
            words = portalWords(family = false),
            actions = StudentsActions(PortalFrameActions({}, {}, {})),
            snackbar = remember { SnackbarHostState() },
        )
    }
}
