package com.gotest.app.feature.mitra.ui

import androidx.annotation.StringRes
import com.gotest.app.R
import com.gotest.app.feature.mitra.domain.ChildLastAttempt
import com.gotest.app.feature.mitra.domain.ChildPlan
import com.gotest.app.feature.mitra.domain.FamilyChildRow
import com.gotest.app.feature.ruang.data.parseServerTime
import com.gotest.app.feature.ruang.ui.tasks.shortDate
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

// The words and choices of the web's FamilyChildCard (T-108 / DEC-194), kept apart from Compose so they are tested.

/** A string resource with up to two arguments, resolved on screen. */
data class ChildText(
    @param:StringRes val id: Int,
    val args: List<Any> = emptyList(),
)

/** When a child last practiced: "hari ini", "kemarin", "3 hari lalu", or the date after a week. */
sealed interface LastActive {
    data object Today : LastActive

    data object Yesterday : LastActive

    data class DaysAgo(
        val days: Int,
    ) : LastActive

    data class On(
        val date: LocalDate,
    ) : LastActive
}

/** "8 benar · 1 salah · 1 kosong" of the last attempt. */
data class AttemptCounts(
    val correct: Int,
    val wrong: Int,
    val empty: Int,
)

/** The card's main button: its words and the portal path it opens. */
data class ChildAction(
    val label: ChildText,
    val path: String,
)

private val WIB: ZoneId = ZoneId.of("Asia/Jakarta")
private const val WEEK = 7

fun lastActive(
    at: String,
    today: LocalDate = LocalDate.now(WIB),
): LastActive? {
    val day =
        try {
            parseServerTime(at).atZone(WIB).toLocalDate()
        } catch (_: DateTimeParseException) {
            return null
        }
    val days = ChronoUnit.DAYS.between(day, today).toInt()
    return when {
        days <= 0 -> LastActive.Today
        days == 1 -> LastActive.Yesterday
        days < WEEK -> LastActive.DaysAgo(days)
        else -> LastActive.On(day)
    }
}

/** Null from a server that does not count the answers yet: the line is left out, like the web. */
fun ChildLastAttempt.counts(): AttemptCounts? = correct?.let { AttemptCounts(it, wrong ?: 0, empty ?: 0) }

/** "UTBK 2027 · 12 Mei", or "Target rencana: 12 Mei" without an exam named. */
fun targetText(plan: ChildPlan): ChildText {
    val date = dateText(plan.examDate)
    return plan.examTarget?.let { ChildText(R.string.family_child_target_exam, listOf(it, date)) }
        ?: ChildText(R.string.family_child_target_plan, listOf(date))
}

/** "sisa 12 hari", or "hari ini" on the exam day. */
fun daysLeftText(daysLeft: Int): ChildText =
    if (daysLeft > 0) {
        ChildText(R.string.family_child_days_left, listOf(daysLeft))
    } else {
        ChildText(R.string.family_child_today)
    }

/** "2 tugas selesai, 1 belum"; null while nothing counts this week. */
fun weekTasksText(plan: ChildPlan): ChildText? =
    when {
        plan.weekCounted <= 0 -> {
            null
        }

        plan.weekCounted > plan.weekDone -> {
            ChildText(R.string.family_child_week_done_left, listOf(plan.weekDone, plan.weekCounted - plan.weekDone))
        }

        else -> {
            ChildText(R.string.family_child_week_done, listOf(plan.weekDone))
        }
    }

/** A subject's colour by the topic thresholds (13.5): Baik from 75, Cukup from 60. */
fun subjectColor(percent: Double): String =
    when {
        percent >= GOOD -> "green"
        percent >= FAIR -> "yellow"
        else -> "red"
    }

/**
 * What the child needs next: practice on the suggested topic, the plan, a plan for a child who practices without one,
 * or a first Latihan ([practiceOpen]: Latihan is in this Mitra's plan).
 */
fun childAction(
    child: FamilyChildRow,
    practiceOpen: Boolean,
): ChildAction? {
    val plan = child.plan
    val suggestion = plan?.suggestionTopic
    return when {
        plan != null && suggestion != null -> {
            ChildAction(
                ChildText(R.string.family_child_action_suggest, listOf(suggestion.name)),
                progressPath(child.userId, plan.id),
            )
        }

        plan != null -> {
            ChildAction(ChildText(R.string.family_child_action_open_plan), "rencana/${plan.id}")
        }

        child.practiced -> {
            ChildAction(ChildText(R.string.family_child_action_create_plan, listOf(child.name)), "rencana")
        }

        practiceOpen -> {
            ChildAction(ChildText(R.string.family_child_action_first_practice, listOf(child.name)), "latihan")
        }

        else -> {
            null
        }
    }
}

/** Perkembangan of a child, opened on [planId] when given (`?rencana=`). */
fun progressPath(
    userId: Long,
    planId: Long? = null,
): String = "perkembangan/$userId" + planId?.let { "?rencana=$it" }.orEmpty()

private fun dateText(date: String): String =
    try {
        shortDate(date)
    } catch (_: DateTimeParseException) {
        date
    }

private const val GOOD = 75.0
private const val FAIR = 60.0
