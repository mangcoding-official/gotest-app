package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.ActionReply
import com.gotest.app.feature.mitra.domain.CopyBody
import com.gotest.app.feature.mitra.domain.CreatedReply
import com.gotest.app.feature.mitra.domain.MitraPlansRepository
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PlanBody
import com.gotest.app.feature.mitra.domain.PlanDetailPage
import com.gotest.app.feature.mitra.domain.PlanDraft
import com.gotest.app.feature.mitra.domain.PlanTargets
import com.gotest.app.feature.mitra.domain.PlansPage
import com.gotest.app.feature.mitra.domain.StudyPlanRow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Debug plans of the portal (debug builds only) over [FakeMitraPlanStore], with the web's sentences. */
@Singleton
class FakeMitraPlansRepository
    @Inject
    constructor(
        private val store: FakeMitraPlanStore,
        private val people: FakeMitraPeopleStore,
    ) : MitraPlansRepository {
        override suspend fun plans(code: String): Result<PlansPage> {
            simulateLatency()
            val rows = store.list(code).map(store::row).sortedWith(compareBy({ it.archived }, { -it.id }))
            return Result.success(
                PlansPage(
                    organization = people.organization(code),
                    plans = rows,
                    canCreate = true,
                    students = store.students(code),
                    classes = store.classes(code),
                    categories = store.categories(),
                ),
            )
        }

        override suspend fun createPlan(
            code: String,
            body: PlanBody,
        ): Result<CreatedReply> {
            simulateLatency()
            invalid<CreatedReply>(code, body)?.let { return it }
            val id = people.nextId()
            store.plans[id] = FakePlan(code, rowOf(code, id, body, null), mutableListOf())
            return Result.success(CreatedReply("Rencana dibuat. Tambahkan tugas di minggu mana pun.", id))
        }

        override suspend fun plan(
            code: String,
            planId: Long,
        ): Result<PlanDetailPage> {
            simulateLatency()
            val plan = store.of(code, planId) ?: return notFound()
            return Result.success(store.page(plan))
        }

        override suspend fun updatePlan(
            code: String,
            planId: Long,
            body: PlanBody,
        ): Result<ActionReply> {
            simulateLatency()
            val plan = store.of(code, planId) ?: return notFound()
            invalid<ActionReply>(code, body)?.let { return it }
            plan.row = rowOf(code, planId, body, plan.row)
            return Result.success(ActionReply("Rencana disimpan."))
        }

        override suspend fun deletePlan(
            code: String,
            planId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val plan = store.of(code, planId) ?: return notFound()
            if (plan.tasks.any { it.hasResults }) {
                val sentence =
                    "Rencana ini sudah dikerjakan ${word(code)}. Arsipkan saja supaya hasilnya tetap tersimpan."
                return refused("plan", sentence)
            }
            store.plans.remove(planId)
            return Result.success(ActionReply("Rencana dihapus."))
        }

        override suspend fun copyPlan(
            code: String,
            planId: Long,
            body: CopyBody,
        ): Result<CreatedReply> {
            simulateLatency()
            val plan = store.of(code, planId) ?: return notFound()
            if (body.studentIds.isEmpty()) return refused("student_ids", "Pilih ${word(code)} yang menerima salinan.")
            val id = people.nextId()
            val chosen = store.students(code).filter { it.userId in body.studentIds }
            val row =
                plan.row.copy(
                    id = id,
                    examDate = body.examDate ?: plan.row.examDate,
                    targets = PlanTargets(students = chosen.map { NamedOption(it.userId, it.name) }),
                    canManage = true,
                    completionAverage = null,
                )
            store.plans[id] = FakePlan(code, row, plan.tasks.map { it.copy(hasResults = false) }.toMutableList())
            return Result.success(CreatedReply("Rencana disalin.", id))
        }

        override suspend fun archivePlan(
            code: String,
            planId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val plan = store.of(code, planId) ?: return notFound()
            plan.row = plan.row.copy(state = StudyPlanRow.STATE_ARCHIVED)
            return Result.success(ActionReply("Rencana diarsipkan. Hasil yang sudah ada tetap tersimpan."))
        }

        override suspend fun unarchivePlan(
            code: String,
            planId: Long,
        ): Result<ActionReply> {
            simulateLatency()
            val plan = store.of(code, planId) ?: return notFound()
            plan.row = plan.row.copy(state = StudyPlanRow.STATE_RUNNING)
            return Result.success(ActionReply("Arsip rencana dibuka."))
        }

        private fun <T> invalid(
            code: String,
            body: PlanBody,
        ): Result<T>? =
            when {
                body.title.isBlank() -> {
                    refused("title", "Tulis judul rencana.")
                }

                body.examDate != null && body.examDate < body.startsOn -> {
                    refused("exam_date", "Tanggal ujian tidak boleh sebelum tanggal mulai.")
                }

                body.studentIds.isEmpty() && body.classIds.isEmpty() -> {
                    refused("student_ids", "Pilih minimal satu ${word(code)} atau kelas.")
                }

                else -> {
                    null
                }
            }

        private fun rowOf(
            code: String,
            id: Long,
            body: PlanBody,
            old: StudyPlanRow?,
        ): StudyPlanRow {
            val students = store.students(code).filter { it.userId in body.studentIds }
            val classes = store.classes(code).filter { it.id in body.classIds }
            return StudyPlanRow(
                id = id,
                title = body.title.trim(),
                examTarget = body.examTarget,
                // Like the server (DEC-195): an empty exam date is 30 days after the start.
                examDate = body.examDate ?: defaultExamDate(body.startsOn),
                startsOn = body.startsOn,
                weekCount = 1,
                state = old?.state ?: StudyPlanRow.STATE_RUNNING,
                targets = PlanTargets(students.map { NamedOption(it.userId, it.name) }, classes),
                createdBy = old?.createdBy ?: "Anda",
                canManage = true,
                categoryId = body.categoryId,
                daysPerWeek = body.daysPerWeek,
            )
        }

        private fun defaultExamDate(startsOn: String) =
            LocalDate.parse(startsOn).plusDays(PlanDraft.DEFAULT_EXAM_DAYS).toString()

        private fun word(code: String) = if (code == FakeMitraPortalRepository.FAMILY_CODE) "anak" else "siswa"
    }
