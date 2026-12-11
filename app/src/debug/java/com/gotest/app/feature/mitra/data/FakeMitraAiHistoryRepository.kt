package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.domain.AiGeneration
import com.gotest.app.feature.mitra.domain.AiHistoryCleared
import com.gotest.app.feature.mitra.domain.AiHistoryPage
import com.gotest.app.feature.mitra.domain.AiHistoryPaging
import com.gotest.app.feature.mitra.domain.AiHistoryRemoved
import com.gotest.app.feature.mitra.domain.AiHistoryRow
import com.gotest.app.feature.mitra.domain.AiTarget
import com.gotest.app.feature.mitra.domain.MitraAiHistoryRepository
import com.gotest.app.feature.notice.data.FakeNoticeStore
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Riwayat Buat dengan AI (debug builds only): one generation made in the background that finishes after a few
 * reads, the finished generation of the debug AI with its drafts waiting, a stopped one, and older ones over two pages.
 * Lanjutkan of the stopped one takes it out of the list; Hapus and Hapus yang sudah selesai hide rows until restart.
 */
@Singleton
class FakeMitraAiHistoryRepository
    @Inject
    constructor() : MitraAiHistoryRepository {
        private var reads = 0
        private val hidden = mutableSetOf<Long>()

        override suspend fun history(
            code: String,
            target: AiTarget,
            page: Int,
        ): Result<AiHistoryPage> {
            simulateLatency()
            reads += 1
            val made = (reads * GROUP).coerceAtMost(REQUESTED)
            val running = made < REQUESTED
            val place = if (target is AiTarget.Paper) "Ujian: Penilaian Harian" else "Bank Soal"
            val base = "https://gotest.id/api/v1/mitra/$code/${target.place()}/ai"
            val runningRow = background(place, made, running, "$base/${FakeNoticeStore.SEED_GENERATION}")
            val rest =
                (listOfNotNull(runningRow.takeUnless { running }) + older(place, base)).filter { it.id !in hidden }
            val last = (rest.size + PER_PAGE - 1) / PER_PAGE
            val current = page.coerceIn(1, last.coerceAtLeast(1))
            return Result.success(
                AiHistoryPage(
                    running = listOfNotNull(runningRow.takeIf { running }),
                    items = rest.drop((current - 1) * PER_PAGE).take(PER_PAGE),
                    page = AiHistoryPaging(current, last, rest.size),
                    clearable = rest.count { it.canDelete && it.pending == 0 },
                    clearUrl = "$base/riwayat",
                ),
            )
        }

        override suspend fun resume(
            code: String,
            target: AiTarget,
            generation: Long,
        ): Result<AiGeneration> {
            simulateLatency()
            hidden += generation
            return Result.success(
                AiGeneration(
                    id = generation,
                    status = AiGeneration.STATUS_RUNNING,
                    requested = STOPPED_REQUESTED,
                    remaining = STOPPED_REQUESTED,
                    mode = AiGeneration.MODE_BACKGROUND,
                ),
            )
        }

        override suspend fun delete(
            code: String,
            target: AiTarget,
            generation: Long,
        ): Result<AiHistoryRemoved> {
            simulateLatency()
            hidden += generation
            val drafts = if (generation == FakeNoticeStore.SEED_GENERATION) 2 else 0
            val text = if (drafts > 0) "Riwayat dihapus. $drafts draf ikut terhapus." else "Riwayat dihapus."
            return Result.success(AiHistoryRemoved(text, drafts))
        }

        override suspend fun clear(
            code: String,
            target: AiTarget,
        ): Result<AiHistoryCleared> {
            simulateLatency()
            val done = (STOPPED_ID..STOPPED_ID + OLD).filter { it !in hidden }
            hidden += done
            val text = if (done.isEmpty()) "Tidak ada riwayat yang bisa dihapus." else "${done.size} riwayat dihapus."
            return Result.success(AiHistoryCleared(text, done.size))
        }

        private fun background(
            place: String,
            made: Int,
            running: Boolean,
            url: String,
        ) = AiHistoryRow(
            id = RUNNING_ID,
            createdAt = ago(MINUTE),
            place = place,
            topic = "Biologi · Sel · Organel sel",
            mode = AiGeneration.MODE_BACKGROUND,
            modeLabel = "Di latar belakang",
            state = if (running) AiHistoryRow.STATE_RUNNING else AiHistoryRow.STATE_DONE,
            stateText = if (running) "Sedang dibuat, ${count(made)}" else "Selesai, ${count(made)} jadi",
            requested = REQUESTED,
            produced = made,
            pending = if (running) 0 else made,
            draftsText = if (running) null else "$made draf belum disimpan",
            viewUrl = url,
        )

        private fun older(
            place: String,
            base: String,
        ): List<AiHistoryRow> {
            val waiting =
                AiHistoryRow(
                    id = FakeNoticeStore.SEED_GENERATION,
                    createdAt = ago(HOUR),
                    place = place,
                    topic = "Bahasa Arab · Mufradat",
                    mode = AiGeneration.MODE_BACKGROUND,
                    modeLabel = "Di latar belakang",
                    state = AiHistoryRow.STATE_DONE,
                    stateText = "Selesai, 2 dari 2 soal jadi",
                    requested = 2,
                    produced = 2,
                    pending = 2,
                    draftsText = "2 draf belum disimpan",
                    viewUrl = "$base/${FakeNoticeStore.SEED_GENERATION}",
                    canDelete = true,
                    deleteUrl = "$base/riwayat/${FakeNoticeStore.SEED_GENERATION}",
                )
            val stopped =
                AiHistoryRow(
                    id = STOPPED_ID,
                    createdAt = ago(DAY),
                    place = place,
                    topic = "Matematika · Peluang",
                    mode = AiGeneration.MODE_BACKGROUND,
                    modeLabel = "Di latar belakang",
                    state = AiHistoryRow.STATE_STOPPED,
                    stateText = "Berhenti, 0 dari 10 soal jadi",
                    reason = "Batas pemakaian penyedia AI tercapai. Coba lagi nanti.",
                    requested = STOPPED_REQUESTED,
                    remaining = STOPPED_REQUESTED,
                    canResume = true,
                    canDelete = true,
                    resumeUrl = "$base/riwayat/$STOPPED_ID/lanjutkan",
                    deleteUrl = "$base/riwayat/$STOPPED_ID",
                )
            val done =
                (1..OLD).map { n ->
                    AiHistoryRow(
                        id = STOPPED_ID + n,
                        createdAt = ago(DAY * (n + 1)),
                        place = place,
                        topic = "Fisika · Gerak lurus",
                        mode = AiGeneration.MODE_QUICK,
                        modeLabel = "Buat cepat",
                        state = AiHistoryRow.STATE_DONE,
                        stateText = "Selesai, 5 dari 5 soal jadi",
                        requested = 5,
                        produced = 5,
                        draftsText = "Semua draf sudah diproses",
                        canDelete = true,
                        deleteUrl = "$base/riwayat/${STOPPED_ID + n}",
                    )
                }
            return listOf(waiting, stopped) + done
        }

        private fun count(made: Int) = "$made dari $REQUESTED soal"

        private fun ago(seconds: Long): String = Instant.now().minusSeconds(seconds).toString()

        private companion object {
            const val RUNNING_ID = 900_100L
            const val STOPPED_ID = 900_200L
            const val REQUESTED = 20
            const val STOPPED_REQUESTED = 10
            const val GROUP = 5
            const val PER_PAGE = 20
            const val OLD = 22
            const val MINUTE = 60L
            const val HOUR = 3_600L
            const val DAY = 86_400L
        }
    }
