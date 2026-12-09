package com.gotest.app.feature.notice.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.notice.domain.Notice
import com.gotest.app.feature.notice.domain.NoticeGeneration
import com.gotest.app.feature.notice.domain.NoticePage
import com.gotest.app.feature.notice.domain.NoticeRepository
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Pemberitahuan (debug builds only): one finished generation of the Bank Soal of SMANUS that is not opened yet,
 * one stopped one that is read, and every Buat di latar belakang of the debug AI that finishes.
 */
@Singleton
class FakeNoticeStore
    @Inject
    constructor() {
        private val rows = mutableListOf(seedDone(), seedStopped())

        val notices: List<Notice> get() = rows.sortedByDescending { it.createdAt }

        /** A background generation of the Bank Soal Mitra ([paperId] 0) or of a paper finished or stopped. */
        fun add(
            code: String,
            paperId: Long,
            generationId: Long,
            title: String,
            stopped: Boolean,
        ) {
            val place = if (paperId > 0) "ujian/$paperId" else "bank-soal"
            rows +=
                Notice(
                    id = UUID.randomUUID().toString(),
                    kind = Notice.KIND_AI,
                    state = if (stopped) Notice.STATE_STOPPED else Notice.STATE_DONE,
                    title = title,
                    body = if (stopped) "Coba lagi nanti." else null,
                    createdAt = Instant.now().toString(),
                    generation = generation(code, paperId, generationId, "https://gotest.id/api/v1/mitra/$code/$place"),
                )
        }

        fun markRead(id: String): Boolean {
            val index = rows.indexOfFirst { it.id == id }
            if (index >= 0) rows[index] = rows[index].copy(read = true)
            return index >= 0
        }

        /** Opening the state of a generation counts as reading its notices (AiBackgroundRuns::markSeen). */
        fun seen(generationId: Long) {
            rows.replaceAll { if (it.generation?.id == generationId) it.copy(read = true) else it }
        }

        companion object {
            const val SEED_CODE = "SMANUS"

            /** The finished generation the debug AI keeps with its drafts. */
            const val SEED_GENERATION = 900_001L

            private fun generation(
                code: String,
                paperId: Long,
                id: Long,
                base: String,
            ) = NoticeGeneration(
                id = id,
                place = "ujian_mitra",
                organizationCode = code,
                assessmentId = paperId.takeIf { it > 0 },
                mitraBank = paperId == 0L,
                statusUrl = "$base/ai/$id",
                historyUrl = "$base/ai/riwayat",
            )

            private fun seedDone() =
                Notice(
                    id = "notice-done",
                    kind = Notice.KIND_AI,
                    state = Notice.STATE_DONE,
                    title = "2 soal selesai dibuat. Periksa draf.",
                    createdAt = Instant.now().minusSeconds(MINUTES_AGO).toString(),
                    generation =
                        generation(
                            SEED_CODE,
                            0,
                            SEED_GENERATION,
                            "https://gotest.id/api/v1/mitra/$SEED_CODE/bank-soal",
                        ),
                )

            private fun seedStopped() =
                Notice(
                    id = "notice-stopped",
                    kind = Notice.KIND_AI,
                    state = Notice.STATE_STOPPED,
                    title = "Pembuatan soal berhenti. Belum ada soal yang jadi.",
                    body = "Kunci AI yang dipakai sudah dihapus atau tidak bisa dipakai lagi.",
                    read = true,
                    createdAt = Instant.now().minusSeconds(DAY_AGO).toString(),
                    generation = null,
                )

            private const val MINUTES_AGO = 600L
            private const val DAY_AGO = 90_000L
        }
    }

@Singleton
class FakeNoticeRepository
    @Inject
    constructor(
        private val store: FakeNoticeStore,
    ) : NoticeRepository {
        override suspend fun notices(): Result<NoticePage> {
            simulateLatency()
            val all = store.notices
            return Result.success(NoticePage(all, all.count { !it.read }))
        }

        override suspend fun markRead(id: String): Result<Unit> {
            simulateLatency()
            store.markRead(id)
            return Result.success(Unit)
        }
    }
