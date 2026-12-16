package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * Temukan Soal of the portal (DEC-171; T-058 A4-3): `GET temukan-soal` as DiscoverPortal and CommunityCatalog::page
 * build the props of Mitra/Discover/Index, `GET temukan-soal/{package}/pratinjau` (CommunityCatalog::preview), and
 * `POST temukan-soal/{package}/rencana` (DiscoverController::addToPlan).
 */

@Serializable
data class DiscoverPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("packages") val packages: List<DiscoverCard> = emptyList(),
    /** Every package matching the filters; [packages] holds the first pages of them. */
    @SerialName("total") val total: Int = 0,
    @SerialName("hasMore") val hasMore: Boolean = false,
    /** The filters as the server read them. */
    @SerialName("filters") val filters: DiscoverFilters = DiscoverFilters(),
    @SerialName("options") val options: DiscoverOptions = DiscoverOptions(),
    /** The plans this member may add a task to, running or ahead; empty when no new task may be made. */
    @SerialName("plans") val plans: List<DiscoverPlan> = emptyList(),
    @SerialName("canCreatePlan") val canCreatePlan: Boolean = false,
    /** Mitra Plus: only then a Premium package can be given or scheduled. */
    @SerialName("plus") val plus: Boolean = false,
    @SerialName("isManager") val isManager: Boolean = false,
)

@Serializable
data class DiscoverCard(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("description") val description: String? = null,
    /** `practice` or `tryout`. */
    @SerialName("mode") val mode: String,
    @SerialName("categoryName") val categoryName: String? = null,
    @SerialName("source") val source: SourceLabel,
    @SerialName("premium") val premium: Boolean = false,
    @SerialName("questionCount") val questionCount: Int = 0,
    @SerialName("mainTopic") val mainTopic: String? = null,
    @SerialName("mainSubject") val mainSubject: String? = null,
    /** People who worked it, in any space. */
    @SerialName("users") val users: Int = 0,
) {
    val tryout: Boolean get() = mode == MODE_TRYOUT

    companion object {
        const val MODE_PRACTICE = "practice"
        const val MODE_TRYOUT = "tryout"
    }
}

/** The query of the list, with the web's names: q, ujian, mapel, topik, jenjang, jenis, sumber, urut, halaman. */
@Serializable
data class DiscoverFilters(
    @SerialName("q") val q: String = "",
    @SerialName("ujian") val ujian: Long? = null,
    @SerialName("topik") val topik: Long? = null,
    /** A subject, and a level code (`educationLevel`): a keluarga picks both on the page itself. */
    @SerialName("mapel") val mapel: Long? = null,
    @SerialName("jenjang") val jenjang: String? = null,
    /** Empty, `latihan`, or `tryout`. */
    @SerialName("jenis") val jenis: String = "",
    /** Empty, `gotest`, or `komunitas`. */
    @SerialName("sumber") val sumber: String = "",
    /** `dipakai` or `terbaru`. */
    @SerialName("urut") val urut: String = SORT_USED,
    @SerialName("halaman") val halaman: Int = 1,
) {
    /** The address query the web sends (only what is set). */
    fun query(): Map<String, String> =
        buildMap {
            if (q.isNotEmpty()) put("q", q)
            ujian?.let { put("ujian", it.toString()) }
            mapel?.let { put("mapel", it.toString()) }
            jenjang?.let { put("jenjang", it) }
            topik?.let { put("topik", it.toString()) }
            if (jenis.isNotEmpty()) put("jenis", jenis)
            if (sumber.isNotEmpty()) put("sumber", sumber)
            if (urut == SORT_NEWEST) put("urut", SORT_NEWEST)
            if (halaman > 1) put("halaman", halaman.toString())
        }

    /** How many filters other than the search are set ("Saring (2)"). */
    val chipCount: Int
        get() = listOf(ujian != null, topik != null, jenis.isNotEmpty(), sumber.isNotEmpty()).count { it }

    /** The same without the exam, which a keluarga picks on the page itself (T-071 D6). */
    val countWithoutExam: Int get() = chipCount - if (ujian != null) 1 else 0

    val filtered: Boolean get() = q.isNotEmpty() || chipCount > 0 || mapel != null || jenjang != null

    companion object {
        const val SORT_USED = "dipakai"
        const val SORT_NEWEST = "terbaru"
        const val KIND_PRACTICE = "latihan"
        const val KIND_TRYOUT = "tryout"
        const val SOURCE_GOTEST = "gotest"
        const val SOURCE_COMMUNITY = "komunitas"
    }
}

@Serializable
data class DiscoverOptions(
    @SerialName("categories") val categories: List<NamedOption> = emptyList(),
    @SerialName("subjects") val subjects: List<NamedOption> = emptyList(),
    @SerialName("topics") val topics: List<NamedOption> = emptyList(),
)

@Serializable
data class DiscoverPlan(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @SerialName("examDate") val examDate: String? = null,
)

/** Pratinjau: the first questions without key or pembahasan, or what a drawing package draws from. */
@Serializable
data class DiscoverPreview(
    @SerialName("id") val id: Long,
    @SerialName("questions") val questions: List<PreviewQuestion> = emptyList(),
    @SerialName("rules") val rules: List<PreviewRule> = emptyList(),
)

/** One question in the Ujian editor's shape (BankQuestionFormat::editor), read with ExamContent. */
@Serializable
data class PreviewQuestion(
    @SerialName("id") val id: Long,
    @SerialName("number") val number: Int,
    @SerialName("type") val type: String,
    /** Clean HTML. */
    @SerialName("prompt") val prompt: String = "",
    @SerialName("mediaUrl") val mediaUrl: String? = null,
    @SerialName("content") val content: JsonElement = JsonObject(emptyMap()),
    @SerialName("passage") val passage: PreviewPassage? = null,
) {
    val contentObject: JsonObject get() = content as? JsonObject ?: JsonObject(emptyMap())
}

@Serializable
data class PreviewPassage(
    @SerialName("title") val title: String? = null,
    @SerialName("text") val text: String = "",
    @SerialName("mediaUrl") val mediaUrl: String? = null,
)

@Serializable
data class PreviewRule(
    @SerialName("subject") val subject: String = "",
    @SerialName("topic") val topic: String? = null,
    @SerialName("questionCount") val questionCount: Int = 0,
)

/** Tambah ke Rencana Belajar: the plan and the task's dates; an empty title takes the package's name. */
@Serializable
data class AddToPlanBody(
    @SerialName("plan_id") val planId: Long? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("work_on") val workOn: String,
    @SerialName("due_on") val dueOn: String? = null,
)

/** 201: the task made, in [planId]. */
@Serializable
data class AddToPlanReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("id") val id: Long,
    @SerialName("plan_id") val planId: Long,
) : PortalReply
