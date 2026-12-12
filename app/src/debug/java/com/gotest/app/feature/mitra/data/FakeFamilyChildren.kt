package com.gotest.app.feature.mitra.data

import com.gotest.app.feature.mitra.domain.ChildLastAttempt
import com.gotest.app.feature.mitra.domain.ChildPlan
import com.gotest.app.feature.mitra.domain.ChildSubject
import com.gotest.app.feature.mitra.domain.ChildTopic
import com.gotest.app.feature.mitra.domain.ChildTopicRef
import com.gotest.app.feature.mitra.domain.FamilyChildRow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * `children[]` of Keluarga Pratama's Beranda (debug builds only, T-108): Budi on track with a plan, Sari behind on
 * hers, Rani practicing without a plan, and Tono who never practiced. Ids match FakeMitraPeopleStore's anak.
 */
internal fun fakeFamilyChildren(): List<FamilyChildRow> =
    listOf(
        FamilyChildRow(
            userId = 1_201,
            name = "Budi",
            educationLevel = "smp",
            educationLevelLabel = "SMP",
            lastAttempt = attempt("Latihan Bilangan Bulat", 80.0, hoursAgo = 3, correct = 8, wrong = 1, empty = 1),
            openPracticeCount = 2,
            plan =
                ChildPlan(
                    id = 31,
                    title = "Persiapan TKA SMP",
                    examTarget = "TKA SMP 2027",
                    examDate = date(daysFromNow = 128),
                    daysLeft = 128,
                    percentDone = 42.0,
                    weekStatus = "on_track",
                    weekDone = 3,
                    weekCounted = 3,
                    topics =
                        listOf(
                            ChildTopic("mat.pecahan", "Pecahan", "red"),
                            ChildTopic("ipa.gaya", "Gaya dan Gerak", "red"),
                            ChildTopic("mat.bilangan", "Bilangan Bulat", "green"),
                        ),
                    suggestionTopic = ChildTopicRef("mat.pecahan", "Pecahan"),
                ),
            activeDays7 = 5,
            lastActiveAt = ago(hours = 3),
        ),
        FamilyChildRow(
            userId = 1_202,
            name = "Sari",
            educationLevel = "sd",
            educationLevelLabel = "SD",
            lastAttempt = attempt("Latihan Membaca Pemahaman", 55.0, hoursAgo = 96, correct = 11, wrong = 7, empty = 2),
            plan =
                ChildPlan(
                    id = 32,
                    title = "Latihan rutin semester 2",
                    examDate = date(daysFromNow = 40),
                    daysLeft = 40,
                    weekStatus = "behind",
                    weekDone = 1,
                    weekCounted = 4,
                ),
            activeDays7 = 1,
            lastActiveAt = ago(hours = 96),
        ),
        FamilyChildRow(
            userId = 1_203,
            name = "Rani",
            educationLevel = "sma",
            educationLevelLabel = "SMA",
            lastAttempt = attempt("Latihan Trigonometri", 72.5, hoursAgo = 26, correct = 29, wrong = 9, empty = 2),
            activeDays7 = 3,
            lastActiveAt = ago(hours = 26),
            weakestSubject = ChildSubject("Fisika", 48.0, 25),
            strongestSubject = ChildSubject("Matematika", 81.0, 64),
        ),
        FamilyChildRow(
            userId = 1_204,
            name = "Tono",
            educationLevel = "sd",
            educationLevelLabel = "SD",
            activeDays7 = 0,
        ),
    )

private val WIB: ZoneId = ZoneId.of("Asia/Jakarta")

private fun attempt(
    name: String,
    score: Double,
    hoursAgo: Long,
    correct: Int,
    wrong: Int,
    empty: Int,
) = ChildLastAttempt(name, score, scale = 100.0, ago(hoursAgo), correct, wrong, empty)

private fun ago(hours: Long): String = Instant.now().minus(hours, ChronoUnit.HOURS).toString()

private fun date(daysFromNow: Long): String = LocalDate.now(WIB).plusDays(daysFromNow).toString()
