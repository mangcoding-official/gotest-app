package com.gotest.app.feature.mitra.ui.students

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.icon.GotestIcons
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.PortalStudent
import com.gotest.app.feature.mitra.domain.StudentsPage
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.CardAction
import com.gotest.app.feature.mitra.ui.people.levelLabel
import com.gotest.app.feature.mitra.ui.people.wibDate

/**
 * One child on a keluarga's Anak page (uji ruang keluarga putaran 2): who, the kabar, Lihat perkembangan, the four
 * everyday buttons, and Lainnya (closed) with Unduh data, Keluarkan, and Hapus akun with what each one does.
 */
@Composable
internal fun FamilyStudentCard(
    student: PortalStudent,
    page: StudentsPage,
    actions: StudentsActions,
) {
    val name = student.name.orEmpty()
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.md) {
        Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xxs)) {
            Text(
                text = name,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = GotestTheme.colors.textPrimary,
            )
            val detail =
                listOfNotNull(levelLabel(student.educationLevel), student.examTarget, student.examDate?.let(::wibDate))
                    .joinToString(" · ")
            if (detail.isNotEmpty()) Body(detail)
            if (!student.managed) student.email?.let { Body(it) }
            Body(stringResource(R.string.people_joined, wibDate(student.joinedAt)))
        }
        student.stats?.let { FamilyStatsBox(name = name, stats = it) }
        if (student.canOpenProgress) {
            GotestButton(
                text = stringResource(R.string.family_results_open, name),
                onClick = { actions.onOpenProgress(student.userId) },
                modifier = Modifier.fillMaxWidth(),
                size = GotestButtonSize.Medium,
            )
        }
        ButtonGrid(everydayButtons(student, actions))
        val more = moreItems(student, page, actions)
        if (more.isNotEmpty()) {
            HorizontalDivider(color = GotestTheme.colors.borderSubtle)
            MoreSection(id = student.id, items = more)
        }
    }
}

/** Beri latihan and Rencana belajar for every child; Ubah data and Ganti PIN for a child account. */
@Composable
private fun everydayButtons(
    student: PortalStudent,
    actions: StudentsActions,
): List<CardAction> =
    buildList {
        add(CardAction(stringResource(R.string.family_give_practice), { actions.onOpenPage(PATH_PRACTICE) }))
        add(CardAction(stringResource(R.string.family_plan), { actions.onOpenPage(PATH_PLANS) }))
        if (student.managed) {
            add(CardAction(stringResource(R.string.family_edit), { actions.onOpen(StudentsDialog.EditChild(student)) }))
            add(
                CardAction(
                    stringResource(R.string.family_change_pin),
                    { actions.onOpen(StudentsDialog.ResetPin(student)) },
                ),
            )
        }
    }

/** Two outlined buttons per row; a lone last one keeps half the width. */
@Composable
private fun ButtonGrid(buttons: List<CardAction>) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        buttons.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
                row.forEach { button ->
                    GotestButton(
                        text = button.label,
                        onClick = button.onClick,
                        modifier = Modifier.weight(1f),
                        variant = GotestButtonVariant.Plain,
                        size = GotestButtonSize.Medium,
                        enabled = button.enabled,
                    )
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

/** One entry of Lainnya: the action and, under it, what it does. */
private data class MoreItem(
    val action: CardAction,
    val note: String? = null,
)

/** Unduh data, Premium, Keluarkan dari keluarga (uses a replacement), and Hapus akun, as the server allows. */
@Composable
private fun moreItems(
    student: PortalStudent,
    page: StudentsPage,
    actions: StudentsActions,
): List<MoreItem> {
    val name = student.name.orEmpty()
    val open = actions.onOpen
    val premium = page.premium
    val limit = page.replacements.limit
    return buildList {
        if (student.managed) {
            val download = { actions.onChild(ChildAction.Download(student.id)) }
            add(MoreItem(CardAction(stringResource(R.string.family_download, name), download)))
        }
        if (premium != null && student.premium) {
            val release = { open(StudentsDialog.ReleasePremium(student)) }
            add(MoreItem(CardAction(stringResource(R.string.students_release), release)))
        } else if (premium != null && premium.left > 0) {
            val give = { actions.onStudent(StudentAction.GivePremium(student.id)) }
            add(MoreItem(CardAction(stringResource(R.string.students_give), give)))
        }
        if (page.canManageStudents) {
            val note =
                limit?.let { stringResource(R.string.family_remove_note, page.replacements.used, it) }
                    ?: stringResource(R.string.family_remove_note_plain)
            val remove = CardAction(stringResource(R.string.family_remove), { open(StudentsDialog.Remove(student)) })
            add(MoreItem(remove.copy(danger = true), note))
        }
        if (student.managed) {
            val delete = StudentsDialog.DeleteChild(student.id, name, removed = false)
            val action = CardAction(stringResource(R.string.family_delete, name), { open(delete) }, danger = true)
            add(MoreItem(action, stringResource(R.string.family_delete_note)))
        }
    }
}

/** "Lainnya", closed at first; it stays as left while the list reloads. */
@Composable
private fun MoreSection(
    id: Long,
    items: List<MoreItem>,
) {
    var expanded by rememberSaveable(id) { mutableStateOf(false) }
    val colors = GotestTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.sm)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(vertical = GotestTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.family_more),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Icon(
                painter = painterResource(GotestIcons.Linear.ChevronDown),
                contentDescription = null,
                modifier = Modifier.size(GotestTheme.sizes.iconSm).rotate(if (expanded) HALF_TURN else 0f),
                tint = colors.iconDefault,
            )
        }
        if (expanded) items.forEach { MoreEntry(it) }
    }
}

@Composable
private fun MoreEntry(item: MoreItem) {
    val colors = GotestTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, enabled = item.action.enabled, onClick = item.action.onClick)
                    .padding(vertical = GotestTheme.spacing.xs),
        ) {
            Text(
                text = item.action.label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (item.action.danger) colors.statusDanger else colors.textPrimary,
            )
        }
        item.note?.let { Body(it) }
    }
}

private const val PATH_PRACTICE = "latihan"
private const val PATH_PLANS = "rencana"
private const val HALF_TURN = 180f
