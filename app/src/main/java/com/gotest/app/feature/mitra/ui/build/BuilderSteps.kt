package com.gotest.app.feature.mitra.ui.build

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.component.GotestCard
import com.gotest.app.core.designsystem.component.GotestTextField
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.BuilderDraft
import com.gotest.app.feature.mitra.domain.BuilderPage
import com.gotest.app.feature.mitra.domain.Draw
import com.gotest.app.feature.mitra.domain.PickRow
import com.gotest.app.feature.mitra.domain.PracticeTimer
import com.gotest.app.feature.mitra.domain.SectionDraft
import com.gotest.app.feature.mitra.domain.passageUnits
import com.gotest.app.feature.mitra.domain.plainText
import com.gotest.app.feature.mitra.ui.PortalWords
import com.gotest.app.feature.mitra.ui.bank.passageName
import com.gotest.app.feature.mitra.ui.exams.ExamQuestionBody
import com.gotest.app.feature.mitra.ui.exams.QuestionShown
import com.gotest.app.feature.mitra.ui.exams.questionTypeLabel
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.mitra.ui.people.FieldError
import com.gotest.app.feature.mitra.ui.plans.PlanCheckRow
import com.gotest.app.feature.mitra.ui.plans.PlanPills
import com.gotest.app.feature.mitra.ui.plans.SelectOption
import com.gotest.app.feature.ruang.ui.components.NoticeBox
import com.gotest.app.feature.ruang.ui.components.NoticeTone

/** Isi dasar: the name, and for a Latihan its note, time, and whether it may be done again. */
@Composable
internal fun BasicsStep(
    draft: BuilderDraft,
    page: BuilderPage,
    words: PortalWords,
    errors: Map<String, String>,
    actions: BuilderActions,
) {
    val enabled = !page.frozen
    GotestTextField(
        value = draft.name,
        onValueChange = { name -> actions.onEdit { it.copy(name = name.take(NAME_MAX)) } },
        label = stringResource(if (draft.tryout) R.string.build_name_tryout else R.string.build_name_practice),
        supportingText = errors["name"],
        isError = errors["name"] != null,
        enabled = enabled,
    )
    if (draft.tryout) return
    GotestTextField(
        value = draft.description,
        onValueChange = { text -> actions.onEdit { it.copy(description = text.take(NAME_MAX)) } },
        label = stringResource(R.string.build_description, words.student),
        supportingText = errors["description"],
        isError = errors["description"] != null,
        enabled = enabled,
    )
    PlanPills(
        label = stringResource(R.string.build_timer),
        options =
            listOf(
                SelectOption(PracticeTimer.NONE, stringResource(R.string.build_timer_none)),
                SelectOption(PracticeTimer.PACKAGE, stringResource(R.string.build_timer_package)),
                SelectOption(PracticeTimer.PER_QUESTION, stringResource(R.string.build_timer_question)),
            ),
        selected = draft.timerMode,
        onSelect = { mode -> if (enabled) actions.onEdit { it.copy(timerMode = mode) } },
        error = errors["timer_mode"],
    )
    when (draft.timerMode) {
        PracticeTimer.PACKAGE -> {
            Body(stringResource(R.string.build_timer_package_hint))
            NumberField(
                draft.durationMinutes,
                stringResource(R.string.build_minutes),
                stringResource(R.string.build_minutes_hint),
                errors["duration_minutes"],
            ) { typed ->
                actions.onEdit { it.copy(durationMinutes = typed) }
            }
        }

        PracticeTimer.PER_QUESTION -> {
            Body(stringResource(R.string.build_timer_question_hint, words.student))
            NumberField(
                draft.perQuestionSeconds,
                stringResource(R.string.build_seconds),
                stringResource(R.string.build_seconds_hint),
                errors["per_question_seconds"],
            ) { typed ->
                actions.onEdit { it.copy(perQuestionSeconds = typed) }
            }
        }

        else -> {
            Body(stringResource(R.string.build_timer_none_hint, words.studentCap))
        }
    }
    PlanCheckRow(
        label = stringResource(R.string.build_retry, words.studentCap),
        checked = draft.allowRetry,
        onToggle = { if (enabled) actions.onEdit { it.copy(allowRetry = !it.allowRetry) } },
    )
}

@Composable
private fun NumberField(
    value: String,
    label: String,
    hint: String,
    error: String?,
    onChange: (String) -> Unit,
) {
    GotestTextField(
        value = value,
        onValueChange = { typed -> onChange(typed.filter(Char::isDigit).take(DIGITS)) },
        label = label,
        supportingText = error ?: hint,
        isError = error != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

/** Soal: each section with its questions (a passage moves as one block) and Gotest draws, and how to add more. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuestionsStep(
    draft: BuilderDraft,
    page: BuilderPage,
    errors: Map<String, String>,
    actions: BuilderActions,
) {
    val editable = !page.frozen
    draft.sections.forEachIndexed { index, section ->
        GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.sm) {
            if (draft.tryout) SectionHead(draft, index, section, errors, actions)
            if (section.questions.isEmpty() &&
                section.draws.isEmpty()
            ) {
                Body(stringResource(R.string.build_no_questions))
            }
            val units = passageUnits(section.questions)
            units.forEachIndexed {
                unitIndex,
                unit,
                ->
                UnitRows(unit, index, unitIndex to units.size, editable, actions)
            }
            section.draws.forEachIndexed { drawIndex, draw ->
                Body(drawLabel(page, draft.categoryId, draw))
                if (editable) {
                    SmallButton(stringResource(R.string.build_remove)) {
                        actions.onEdit {
                            it.section(index) { part ->
                                part.copy(
                                    draws =
                                        part.draws.filterIndexed { at, _ ->
                                            at !=
                                                drawIndex
                                        },
                                )
                            }
                        }
                    }
                }
            }
            if (editable) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
                    val full = draft.total >= page.max && page.max > 0
                    PlainButton(stringResource(R.string.build_add_questions), !full) {
                        actions.navigation.onPick(index, draft.questionIds, draft.tryout)
                    }
                    PlainButton(
                        stringResource(R.string.build_gotest),
                        !full,
                    ) { actions.onDialog(BuilderDialog.Gotest(index)) }
                    PlainButton(stringResource(R.string.picker_write), true) {
                        actions.onSaveThen { id -> actions.navigation.onWrite(id, index) }
                    }
                }
            }
        }
    }
    if (draft.tryout && editable) {
        PlainButton(stringResource(R.string.build_add_section), true) { actions.onEdit { it.addSection() } }
    }
}

/** Nama bagian, Lama (menit), and Hapus bagian of a Try Out section. */
@Composable
private fun SectionHead(
    draft: BuilderDraft,
    index: Int,
    section: SectionDraft,
    errors: Map<String, String>,
    actions: BuilderActions,
) {
    GotestTextField(
        value = section.title,
        onValueChange = { title ->
            actions.onEdit { it.section(index) { part -> part.copy(title = title.take(NAME_MAX)) } }
        },
        label = stringResource(R.string.build_section_name),
        isError = errors["sections.$index.title"] != null,
    )
    GotestTextField(
        value = section.minutes,
        onValueChange = { typed ->
            actions.onEdit {
                it.section(
                    index,
                ) { part -> part.copy(minutes = typed.filter(Char::isDigit).take(DIGITS)) }
            }
        },
        label = stringResource(R.string.build_section_minutes),
        isError = errors["sections.$index.duration_minutes"] != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    (errors["sections.$index.title"] ?: errors["sections.$index.duration_minutes"])?.let { FieldError(it) }
    if (draft.sections.size > 1) {
        SmallButton(stringResource(R.string.build_remove_section)) { actions.onEdit { it.removeSection(index) } }
    }
}

/** One unit of a section: a question, or a passage with its questions, with Naikkan, Turunkan, and Keluarkan. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitRows(
    unit: List<PickRow>,
    section: Int,
    place: Pair<Int, Int>,
    editable: Boolean,
    actions: BuilderActions,
) {
    val (unitIndex, count) = place
    unit.first().passage?.let { Body(stringResource(R.string.bank_passage_line, passageName(it))) }
    unit.forEach { row ->
        Text(
            text = plainText(row.prompt).ifEmpty { stringResource(R.string.bank_picture_question) },
            style = MaterialTheme.typography.bodyMedium,
            color = GotestTheme.colors.textPrimary,
            maxLines = 2,
        )
        val meta = listOf(questionTypeLabel(row.type), row.topicName ?: stringResource(R.string.bank_no_topic))
        Body((meta + listOfNotNull(stringResource(R.string.bank_archived).takeIf { row.archived })).joinToString(" · "))
    }
    if (!editable) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        PlainButton(stringResource(R.string.exam_paper_up), unitIndex > 0) {
            actions.onEdit { it.section(section) { part -> part.move(unitIndex, -1) } }
        }
        PlainButton(stringResource(R.string.exam_paper_down), unitIndex < count - 1) {
            actions.onEdit { it.section(section) { part -> part.move(unitIndex, 1) } }
        }
        SmallButton(stringResource(if (unit.size > 1) R.string.build_remove_passage else R.string.build_remove)) {
            actions.onEdit { it.section(section) { part -> part.without(unit.map { row -> row.id }.toSet()) } }
        }
    }
}

/** "10 soal Gotest acak · Penalaran › Aritmetika · Mudah" (web `drawLabel`). */
@Composable
internal fun drawLabel(
    page: BuilderPage,
    categoryId: Long?,
    draw: Draw,
): String {
    val subject =
        page.gotest
            .firstOrNull { it.id == categoryId }
            ?.subjects
            ?.firstOrNull { it.id == draw.subjectId }
    val topic = subject?.topics?.firstOrNull { it.id == draw.topicId }
    val path =
        listOfNotNull(subject?.name, topic?.name).joinToString(" › ").ifEmpty {
            stringResource(R.string.build_gotest_subject)
        }
    val level = draw.difficultyLevel?.let { levelLabel(it) }
    return listOfNotNull(stringResource(R.string.build_draw, draw.questionCount), path, level).joinToString(" · ")
}

@Composable
internal fun levelLabel(level: String): String =
    stringResource(
        when (level) {
            LEVEL_EASY -> R.string.build_level_easy
            LEVEL_HARD -> R.string.build_level_hard
            else -> R.string.build_level_medium
        },
    )

/** Periksa & Terbitkan / Simpan: a Latihan's classes, what holds it back, and the questions as students see them. */
@Composable
internal fun CheckStep(
    draft: BuilderDraft,
    page: BuilderPage,
    words: PortalWords,
    teacher: Boolean,
    noClass: Boolean,
    errors: Map<String, String>,
    actions: BuilderActions,
) {
    if (!draft.tryout && !noClass) ClassesField(draft, page, words, teacher, errors, actions)
    if (draft.archived >
        0
    ) {
        NoticeBox(text = stringResource(R.string.build_archived, draft.archived), tone = NoticeTone.Danger)
    }
    if (!draft.tryout && draft.withoutExplanation > 0) {
        NoticeBox(
            text = stringResource(R.string.build_without_explanation, draft.withoutExplanation),
            tone = NoticeTone.Warning,
        )
    }
    val summary =
        if (draft.tryout) {
            stringResource(R.string.build_summary_tryout, draft.total, draft.sections.size, draft.minutes)
        } else {
            stringResource(R.string.content_questions, draft.total)
        }
    Body(summary)
    var number = 0
    draft.sections.forEachIndexed { index, section ->
        if (draft.tryout) {
            Text(
                text =
                    stringResource(
                        R.string.build_section_line,
                        section.title.ifBlank {
                            stringResource(
                                R.string.build_section_n,
                                index + 1,
                            )
                        },
                        section.minutes.toIntOrNull() ?: 0,
                    ),
                style = MaterialTheme.typography.titleSmall,
                color = GotestTheme.colors.textPrimary,
            )
        }
        section.questions.forEach { row ->
            number += 1
            val editor = row.editor
            GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
                row.passage?.let { Body(stringResource(R.string.bank_passage_line, passageName(it))) }
                ExamQuestionBody(
                    QuestionShown(number, row.type, editor?.prompt ?: row.prompt, editor?.mediaUrl, editor?.content),
                )
            }
        }
        section.draws.forEach { Body(drawLabel(page, draft.categoryId, it)) }
    }
}

/** Untuk: the classes of a Latihan (web fieldset); a pengajar picks at least one of theirs. */
@Composable
private fun ClassesField(
    draft: BuilderDraft,
    page: BuilderPage,
    words: PortalWords,
    teacher: Boolean,
    errors: Map<String, String>,
    actions: BuilderActions,
) {
    GotestCard(modifier = Modifier.fillMaxWidth(), verticalSpacing = GotestTheme.spacing.xs) {
        Text(
            text = stringResource(R.string.build_for),
            style = MaterialTheme.typography.labelLarge,
            color = GotestTheme.colors.textPrimary,
        )
        if (page.classes.isEmpty()) {
            val family = words.student == stringResource(R.string.portal_word_student_family)
            Body(stringResource(if (family) R.string.build_for_all_family else R.string.build_for_all, words.student))
        } else {
            page.classes.forEach { item ->
                PlanCheckRow(item.name, item.id in draft.classIds, {
                    actions.onEdit {
                        it.copy(
                            classIds =
                                if (item.id in
                                    it.classIds
                                ) {
                                    it.classIds - item.id
                                } else {
                                    it.classIds + item.id
                                },
                        )
                    }
                })
            }
            Body(
                when {
                    draft.classIds.isNotEmpty() -> stringResource(R.string.build_for_classes, words.student)
                    teacher -> stringResource(R.string.build_for_pick)
                    else -> stringResource(R.string.build_for_everyone, words.student)
                },
            )
        }
        errors["class_ids"]?.let { FieldError(it) }
    }
}

@Composable
private fun PlainButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    GotestButton(
        text = text,
        onClick = onClick,
        variant = GotestButtonVariant.Plain,
        size = GotestButtonSize.Small,
        enabled = enabled,
    )
}

@Composable
private fun SmallButton(
    text: String,
    onClick: () -> Unit,
) {
    Row {
        GotestButton(
            text = text,
            onClick = onClick,
            variant = GotestButtonVariant.Text,
            size = GotestButtonSize.Small,
            contentColor = GotestTheme.colors.statusDanger,
        )
    }
}

private const val NAME_MAX = 255
private const val DIGITS = 3
internal const val LEVEL_EASY = "easy"
internal const val LEVEL_MEDIUM = "medium"
internal const val LEVEL_HARD = "hard"
