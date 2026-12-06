package com.gotest.app.feature.mitra.data

import com.gotest.app.core.data.fake.simulateLatency
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.notFound
import com.gotest.app.feature.mitra.data.FakeMitraPeopleStore.Companion.refused
import com.gotest.app.feature.mitra.domain.AddToPlanBody
import com.gotest.app.feature.mitra.domain.AddToPlanReply
import com.gotest.app.feature.mitra.domain.DiscoverCard
import com.gotest.app.feature.mitra.domain.DiscoverFilters
import com.gotest.app.feature.mitra.domain.DiscoverOptions
import com.gotest.app.feature.mitra.domain.DiscoverPage
import com.gotest.app.feature.mitra.domain.DiscoverPlan
import com.gotest.app.feature.mitra.domain.DiscoverPreview
import com.gotest.app.feature.mitra.domain.MitraDiscoverRepository
import com.gotest.app.feature.mitra.domain.NamedOption
import com.gotest.app.feature.mitra.domain.PreviewPassage
import com.gotest.app.feature.mitra.domain.PreviewQuestion
import com.gotest.app.feature.mitra.domain.PreviewRule
import com.gotest.app.feature.mitra.domain.SourceLabel
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug Temukan Soal (debug builds only): Gotest and community packages filtered and sorted like CommunityCatalog,
 * a preview, and Tambah ke Rencana Belajar into the debug plans of [FakeMitraPlanStore].
 */
@Singleton
class FakeMitraDiscoverRepository
    @Inject
    constructor(
        private val people: FakeMitraPeopleStore,
        private val plans: FakeMitraPlanStore,
    ) : MitraDiscoverRepository {
        override suspend fun discover(
            code: String,
            filters: DiscoverFilters,
        ): Result<DiscoverPage> {
            simulateLatency()
            val matching =
                CARDS.filter { card ->
                    (filters.q.isEmpty() || card.name.contains(filters.q, ignoreCase = true)) &&
                        (filters.jenis.isEmpty() || card.tryout == (filters.jenis == DiscoverFilters.KIND_TRYOUT)) &&
                        (
                            filters.sumber.isEmpty() ||
                                (card.source.label == SourceLabel.COMMUNITY) ==
                                (filters.sumber == DiscoverFilters.SOURCE_COMMUNITY)
                        )
                }
            val sorted =
                if (filters.urut == DiscoverFilters.SORT_NEWEST) matching.sortedByDescending { it.id } else matching
            val shown = filters.halaman * PER_PAGE
            val open = code != FakeMitraPortalRepository.TEACHER_CODE
            return Result.success(
                DiscoverPage(
                    organization = people.organization(code),
                    packages = sorted.take(shown),
                    total = sorted.size,
                    hasMore = sorted.size > shown,
                    filters = filters,
                    options = OPTIONS,
                    plans = if (open) planOptions(code) else emptyList(),
                    canCreatePlan = open,
                    plus = code == FakeMitraPortalRepository.MANAGER_CODE,
                    isManager = code != FakeMitraPortalRepository.TEACHER_CODE,
                ),
            )
        }

        override suspend fun preview(
            code: String,
            packageId: Long,
        ): Result<DiscoverPreview> {
            simulateLatency()
            val card = CARDS.firstOrNull { it.id == packageId } ?: return notFound()
            if (card.tryout) {
                return Result.success(DiscoverPreview(card.id, rules = listOf(PreviewRule("Penalaran Umum", null, 30))))
            }
            return Result.success(DiscoverPreview(card.id, questions = QUESTIONS))
        }

        override suspend fun addToPlan(
            code: String,
            packageId: Long,
            body: AddToPlanBody,
        ): Result<AddToPlanReply> {
            simulateLatency()
            val plan =
                body.planId?.let { plans.of(code, it) } ?: return refused("plan_id", "Pilih rencana dari daftar.")
            if (body.workOn.isEmpty()) return refused("work_on", "Pilih hari pengerjaan.")
            return Result.success(AddToPlanReply("Tugas ditambahkan.", people.nextId(), plan.row.id))
        }

        private fun planOptions(code: String) =
            plans.list(code).filter { !it.row.archived }.map { DiscoverPlan(it.row.id, it.row.title, it.row.examDate) }

        private companion object {
            const val PER_PAGE = 3
            const val UTBK = 3L
            const val TOPIC = 103L

            val GOTEST = SourceLabel("Tim Ahli Gotest")

            val OPTIONS = DiscoverOptions(listOf(NamedOption(UTBK, "UTBK-SNBT")), listOf(NamedOption(TOPIC, "Aljabar")))

            val CARDS =
                listOf(
                    card(831, "Latihan Aljabar Dasar", "practice", GOTEST, 20, 1_240).copy(mainTopic = "Aljabar"),
                    card(
                        832,
                        "Latihan Trigonometri Dasar",
                        "practice",
                        SourceLabel(SourceLabel.COMMUNITY, "oleh SMA Nusantara", ai = true),
                        15,
                        312,
                    ),
                    card(833, "Try Out UTBK Premium", "tryout", GOTEST, 160, 5_400).copy(premium = true),
                    card(834, "Latihan Literasi Bahasa", "practice", GOTEST, 25, 980).copy(premium = true),
                    card(835, "Try Out Biologi Sel", "tryout", SourceLabel(SourceLabel.COMMUNITY), 40, 64),
                )

            fun card(
                id: Long,
                name: String,
                mode: String,
                source: SourceLabel,
                questions: Int,
                users: Int,
            ) = DiscoverCard(id, name, null, mode, "UTBK-SNBT", source, questionCount = questions, users = users)

            val QUESTIONS =
                listOf(
                    PreviewQuestion(
                        id = 1,
                        number = 1,
                        type = "single_choice",
                        prompt = "<p>Jika 2x + 3 = 11, maka x = …</p>",
                        content = JsonObject(mapOf("options" to JsonArray(listOf("2", "4", "6").mapIndexed(::option)))),
                    ),
                    PreviewQuestion(
                        id = 2,
                        number = 2,
                        type = "true_false",
                        prompt = "<p>Tentukan benar atau salah.</p>",
                        content =
                            JsonObject(
                                mapOf("statements" to JsonArray(listOf(entry("s1", "3 adalah bilangan prima")))),
                            ),
                        passage = PreviewPassage("Bacaan 1", "<p>Bilangan prima hanya habis dibagi 1 dan dirinya.</p>"),
                    ),
                )

            fun option(
                index: Int,
                text: String,
            ) = entry("abcde"[index].toString(), text)

            fun entry(
                id: String,
                text: String,
            ) = JsonObject(mapOf("id" to JsonPrimitive(id), "text" to JsonPrimitive(text)))
        }
    }
