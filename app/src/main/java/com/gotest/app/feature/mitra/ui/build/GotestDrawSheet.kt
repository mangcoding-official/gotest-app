package com.gotest.app.feature.mitra.ui.build

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.BuilderDraft
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.Draw
import com.gotest.app.feature.mitra.domain.PracticeCategory
import com.gotest.app.feature.mitra.domain.PracticeSubject
import com.gotest.app.feature.mitra.domain.PracticeTopic
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.PortalFormSheet
import com.gotest.app.feature.mitra.ui.people.PortalFormSpec
import com.gotest.app.feature.mitra.ui.plans.PlanSelectField
import com.gotest.app.feature.mitra.ui.plans.SelectOption

/**
 * "Soal Gotest" of a section (web GotestDraw): Gotest questions are never picked one by one; a number of them is drawn
 * at random per subtes, topic, and level (K-4). One package uses one Gotest category.
 */
@Composable
internal fun GotestDrawSheet(
    page: BuilderPage,
    draft: BuilderDraft,
    dialog: BuilderDialog.Gotest,
    actions: BuilderActions,
) {
    val pick = DrawPick.of(page, draft, dialog)
    val category = pick.category
    val subject = pick.subject
    val take = pick.take
    PortalFormSheet(
        spec =
            PortalFormSpec(
                title = stringResource(R.string.build_gotest),
                submitText = stringResource(if (pick.short) R.string.build_take else R.string.build_take_random, take),
                busyText = "",
                submitEnabled = subject != null && take >= 1 && category != null,
            ),
        busy = false,
        onSubmit = {
            val chosen = category ?: return@PortalFormSheet
            val picked = subject ?: return@PortalFormSheet
            actions.onAddDraw(chosen.id, Draw(picked.id, pick.topic?.id, dialog.level, take))
        },
        onDismiss = { actions.onDialog(null) },
    ) {
        DrawFields(page, dialog, pick, actions)
        if (subject != null && pick.short) Body(stringResource(R.string.build_only_stock, pick.stock))
    }
}

/** Kategori, Subtes, Topik, Tingkat, and Jumlah soal of a draw, each with what Gotest has. */
@Composable
private fun DrawFields(
    page: BuilderPage,
    dialog: BuilderDialog.Gotest,
    pick: DrawPick,
    actions: BuilderActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.md)) {
        if (page.gotest.isEmpty()) {
            Body(stringResource(R.string.build_gotest_none))
            return@Column
        }
        PlanSelectField(
            label = stringResource(R.string.bank_topic_category),
            options = page.gotest.map { SelectOption(it.id.toString(), it.name) },
            selected = pick.category?.id?.toString(),
            onSelect = { id ->
                if (!pick.locked) {
                    actions.onEdit { it.copy(categoryId = id.toLongOrNull()) }
                    actions.onEditGotest(dialog.copy(subjectId = null, topicId = null))
                }
            },
            placeholder = stringResource(R.string.build_pick_category),
        )
        if (pick.locked) Body(stringResource(R.string.build_one_category))
        PlanSelectField(
            label = stringResource(R.string.build_subtest),
            options =
                pick.category?.subjects.orEmpty().map {
                    SelectOption(it.id.toString(), stringResource(R.string.build_stock, it.name, it.available))
                },
            selected = dialog.subjectId?.toString(),
            onSelect = { actions.onEditGotest(dialog.copy(subjectId = it.toLongOrNull(), topicId = null)) },
            placeholder = stringResource(R.string.build_pick_subtest),
        )
        PlanSelectField(
            label = stringResource(R.string.bank_topic),
            options =
                listOf(SelectOption("", stringResource(R.string.build_all_topics))) +
                    pick.subject?.topics.orEmpty().map {
                        SelectOption(it.id.toString(), stringResource(R.string.build_stock, it.name, it.available))
                    },
            selected = dialog.topicId?.toString().orEmpty(),
            onSelect = { actions.onEditGotest(dialog.copy(topicId = it.toLongOrNull())) },
        )
        val levelOptions =
            listOf(LEVEL_EASY, LEVEL_MEDIUM, LEVEL_HARD).map { level ->
                val name = levelLabel(level)
                SelectOption(
                    level,
                    if (pick.levels != null) {
                        stringResource(R.string.build_stock, name, pick.levels[level] ?: 0)
                    } else {
                        name
                    },
                )
            }
        PlanSelectField(
            label = stringResource(R.string.build_level),
            options = listOf(SelectOption("", stringResource(R.string.build_all_levels))) + levelOptions,
            selected = dialog.level.orEmpty(),
            onSelect = { actions.onEditGotest(dialog.copy(level = it.ifEmpty { null })) },
        )
        GotestTextField(
            value = dialog.count,
            onValueChange = { typed ->
                actions.onEditGotest(dialog.copy(count = typed.filter(Char::isDigit).take(COUNT_DIGITS)))
            },
            label = stringResource(R.string.build_count),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}

/** What a draw picks and how many questions it can take: [take] is the count, within the room and the stock. */
private data class DrawPick(
    val category: PracticeCategory?,
    val subject: PracticeSubject?,
    val topic: PracticeTopic?,
    val levels: Map<String, Int>?,
    val stock: Int,
    val wanted: Int,
    val locked: Boolean,
) {
    val take: Int get() = minOf(wanted, stock)
    val short: Boolean get() = wanted > stock

    companion object {
        fun of(
            page: BuilderPage,
            draft: BuilderDraft,
            dialog: BuilderDialog.Gotest,
        ): DrawPick {
            val category = page.gotest.firstOrNull { it.id == draft.categoryId }
            val subject = category?.subjects?.firstOrNull { it.id == dialog.subjectId }
            val topic = subject?.topics?.firstOrNull { it.id == dialog.topicId }
            val levels = topic?.levels ?: subject?.levels
            val available = topic?.available ?: subject?.available ?: 0
            val stock = dialog.level?.let { levels?.get(it) ?: 0 } ?: available
            val room = (page.max - draft.total).coerceAtLeast(0)
            val wanted = minOf(dialog.count.toIntOrNull() ?: 0, room)
            return DrawPick(category, subject, topic, levels, stock, wanted, draft.drawCount > 0)
        }
    }
}

private const val COUNT_DIGITS = 3
