package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * The Bank Soal Mitra in the app (T-059, web Mitra/Bank pages): the props of each web page as the API sends them
 * (BankPortal, MitraTaxonomy, BankTransfer). Writes answer `{message}` or 201 `{message, id}` ([CreatedReply]).
 */

/** One page of a list: `{data, currentPage, lastPage, total}`. */
@Serializable
data class Paged<T>(
    @SerialName("data") val data: List<T> = emptyList(),
    @SerialName("currentPage") val currentPage: Int = 1,
    @SerialName("lastPage") val lastPage: Int = 1,
    @SerialName("total") val total: Int = 0,
) {
    val hasMore: Boolean get() = currentPage < lastPage
}

/** A topic of the Mitra's own taxonomy with its path (MitraTaxonomy::paths). */
@Serializable
data class TopicPath(
    @SerialName("id") val id: Long,
    /** "Kategori › Mapel › Topik". */
    @SerialName("label") val label: String,
    @SerialName("category") val category: String,
    @SerialName("subject") val subject: String,
    @SerialName("topic") val topic: String,
    @SerialName("categoryId") val categoryId: Long,
    @SerialName("subjectId") val subjectId: Long,
)

/** `GET bank-soal` (web Mitra/Bank/Index). */
@Serializable
data class BankPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("questions") val questions: Paged<BankRow> = Paged(),
    @SerialName("filters") val filters: BankFilters = BankFilters(),
    @SerialName("activeTotal") val activeTotal: Int = 0,
    @SerialName("archivedView") val archivedView: Boolean = false,
    @SerialName("topics") val topics: List<TopicPath> = emptyList(),
    @SerialName("isManager") val isManager: Boolean = false,
    /** Paket berakhir (D4a): the questions are read, nothing is written. */
    @SerialName("readOnly") val readOnly: Boolean = false,
    @SerialName("hasExams") val hasExams: Boolean = false,
    @SerialName("aiAvailable") val aiAvailable: Boolean = false,
    @SerialName("drafts") val drafts: List<DraftPackageRef> = emptyList(),
)

/** One question of the list. */
@Serializable
data class BankRow(
    @SerialName("id") val id: Long,
    /** Clean HTML. */
    @SerialName("prompt") val prompt: String = "",
    @SerialName("type") val type: String = "",
    @SerialName("topic") val topic: String? = null,
    @SerialName("topicName") val topicName: String? = null,
    @SerialName("creatorName") val creatorName: String? = null,
    @SerialName("packages") val packages: Int = 0,
    @SerialName("updatedAt") val updatedAt: String? = null,
    @SerialName("archived") val archived: Boolean = false,
    @SerialName("canEdit") val canEdit: Boolean = false,
    @SerialName("mine") val mine: Boolean = false,
    @SerialName("ai") val ai: Boolean = false,
)

/** The list's filters (web `Filters`); [status] is `aktif` or `diarsipkan`. */
@Serializable
data class BankFilters(
    @SerialName("q") val q: String = "",
    @SerialName("kategori") val kategori: Long? = null,
    @SerialName("mapel") val mapel: Long? = null,
    @SerialName("topik") val topik: Long? = null,
    @SerialName("tanpaTopik") val tanpaTopik: Boolean = false,
    @SerialName("tipe") val tipe: String = "",
    @SerialName("saya") val saya: Boolean = false,
    @SerialName("status") val status: String = ACTIVE,
) {
    val archived: Boolean get() = status == ARCHIVED

    /** The query string, empty values left out (web `query`). */
    fun query(page: Int = 1): Map<String, String> =
        buildMap {
            if (q.isNotBlank()) put("q", q)
            if (tanpaTopik) {
                put("tanpaTopik", "1")
            } else {
                kategori?.let { put("kategori", it.toString()) }
                mapel?.let { put("mapel", it.toString()) }
                topik?.let { put("topik", it.toString()) }
            }
            if (tipe.isNotEmpty()) put("tipe", tipe)
            if (saya) put("saya", "1")
            if (archived) put("status", ARCHIVED)
            if (page > 1) put("page", page.toString())
        }

    /** How many filters other than the search are on (web "Saring (n)"). */
    val count: Int
        get() =
            listOf(
                tanpaTopik,
                !tanpaTopik && kategori != null,
                !tanpaTopik && mapel != null,
                !tanpaTopik && topik != null,
                tipe.isNotEmpty(),
                saya,
                archived,
            ).count { it }

    companion object {
        const val ACTIVE = "aktif"
        const val ARCHIVED = "diarsipkan"
    }
}

/** A draft Latihan or Try Out the chosen questions may go into ("Masukkan ke paket…"). */
@Serializable
data class DraftPackageRef(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    /** `practice` or `tryout`. */
    @SerialName("mode") val mode: String,
    @SerialName("sections") val sections: List<String> = emptyList(),
)

/** `GET bank-soal/tulis` and `GET bank-soal/{q}` (web Mitra/Bank/Edit). */
@Serializable
data class BankEditorPage(
    @SerialName("organization") val organization: MitraRef,
    /** The question in the Ujian editor's shape; null for Tulis Soal. */
    @SerialName("question") val question: ExamQuestion? = null,
    @SerialName("meta") val meta: BankQuestionMeta? = null,
    @SerialName("topics") val topics: List<TopicPath> = emptyList(),
    @SerialName("readOnly") val readOnly: Boolean = false,
    /** "Tulis soal baru" from the package builder: Simpan puts the question into that draft. */
    @SerialName("returnTo") val returnTo: ReturnTo? = null,
)

@Serializable
data class BankQuestionMeta(
    @SerialName("topicId") val topicId: Long? = null,
    @SerialName("passage") val passage: PassageChoice? = null,
    @SerialName("creatorName") val creatorName: String? = null,
    @SerialName("canEdit") val canEdit: Boolean = false,
    /** Worked by a student or shared to the community: the content stays. */
    @SerialName("frozen") val frozen: Boolean = false,
    @SerialName("shared") val shared: Boolean = false,
    @SerialName("canFixKey") val canFixKey: Boolean = false,
    @SerialName("archived") val archived: Boolean = false,
    @SerialName("deletable") val deletable: Boolean = false,
)

/** The draft and section a new question goes into. */
@Serializable
data class ReturnTo(
    @SerialName("packageId") val packageId: Long,
    @SerialName("section") val section: Int = 0,
    @SerialName("name") val name: String,
)

/** A passage (Naratif) of the Mitra or a published Gotest narrative (BankPortal::passageRow). */
@Serializable
data class PassageChoice(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String? = null,
    @SerialName("excerpt") val excerpt: String = "",
    /** Clean HTML. */
    @SerialName("passage") val passage: String = "",
    @SerialName("mediaPath") val mediaPath: String? = null,
    @SerialName("mediaUrl") val mediaUrl: String? = null,
    /** `mitra` or `gotest`. */
    @SerialName("source") val source: String = SOURCE_MITRA,
    @SerialName("questions") val questions: Int = 0,
    @SerialName("creatorName") val creatorName: String? = null,
    @SerialName("archived") val archived: Boolean = false,
    /** Only on the Naratif page. */
    @SerialName("canEdit") val canEdit: Boolean = false,
) {
    val gotest: Boolean get() = source == SOURCE_GOTEST

    /** The web's `passageName`; null for a passage with a picture only ("Naratif bergambar"). */
    val name: String? get() = title?.takeIf { it.isNotBlank() } ?: excerpt.takeIf { it.isNotBlank() }

    companion object {
        const val SOURCE_MITRA = "mitra"
        const val SOURCE_GOTEST = "gotest"
    }
}

/** `GET bank-soal/naratif/pilih`. */
@Serializable
data class PassageChoices(
    @SerialName("data") val data: List<PassageChoice> = emptyList(),
    @SerialName("hasMore") val hasMore: Boolean = false,
)

/** `GET bank-soal/naratif` (web Mitra/Bank/Passages). */
@Serializable
data class PassagesPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("tab") val tab: String = PassageChoice.SOURCE_MITRA,
    @SerialName("filters") val filters: PassageFilters = PassageFilters(),
    @SerialName("passages") val passages: Paged<PassageChoice> = Paged(),
    @SerialName("readOnly") val readOnly: Boolean = false,
)

@Serializable
data class PassageFilters(
    @SerialName("q") val q: String = "",
    @SerialName("status") val status: String = BankFilters.ACTIVE,
)

/** `GET bank-soal/topik` (web Mitra/Bank/Topics). */
@Serializable
data class TopicsPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("tree") val tree: List<TopicCategory> = emptyList(),
    @SerialName("topics") val topics: List<TopicPath> = emptyList(),
    @SerialName("canManage") val canManage: Boolean = false,
    @SerialName("gotestCategories") val gotestCategories: List<NamedOption> = emptyList(),
    @SerialName("readOnly") val readOnly: Boolean = false,
)

@Serializable
data class TopicCategory(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("questions") val questions: Int = 0,
    @SerialName("subjects") val subjects: List<TopicSubject> = emptyList(),
)

@Serializable
data class TopicSubject(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("questions") val questions: Int = 0,
    @SerialName("topics") val topics: List<TopicLeaf> = emptyList(),
)

@Serializable
data class TopicLeaf(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("questions") val questions: Int = 0,
)

/** `POST bank-soal/topik`: the path found or made. */
@Serializable
data class TopicReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("id") val id: Long? = null,
    @SerialName("topic") val topic: TopicPath? = null,
) : PortalReply

/** `POST bank-soal/naratif`: the passage the editor picks. */
@Serializable
data class PassageReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("id") val id: Long,
    @SerialName("passage") val passage: PassageChoice? = null,
) : PortalReply

/** `POST bank-soal/ambil-ujian`: the new bank questions. */
@Serializable
data class IdsReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("ids") val ids: List<Long> = emptyList(),
) : PortalReply

/** A row of the question picker and of a package being built (BankPortal::pickRows). */
@Serializable
data class PickRow(
    @SerialName("id") val id: Long,
    @SerialName("prompt") val prompt: String = "",
    @SerialName("type") val type: String = "",
    @SerialName("topic") val topic: String? = null,
    @SerialName("topicName") val topicName: String? = null,
    @SerialName("creatorName") val creatorName: String? = null,
    @SerialName("archived") val archived: Boolean = false,
    @SerialName("ai") val ai: Boolean = false,
    @SerialName("hasExplanation") val hasExplanation: Boolean = false,
    @SerialName("passage") val passage: PassageChoice? = null,
    /** The passage's other active questions; a Try Out keeps a passage whole (DEC-056). */
    @SerialName("passageQuestionIds") val passageQuestionIds: List<Long> = emptyList(),
    @SerialName("editor") val editor: ExamQuestion? = null,
)

/** `GET bank-soal/ambil-ujian` (web Mitra/Bank/FromExam). */
@Serializable
data class FromExamPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("papers") val papers: List<PaperChoice> = emptyList(),
    @SerialName("paper") val paper: PaperRef? = null,
    @SerialName("groups") val groups: List<QuizGroup> = emptyList(),
    @SerialName("questions") val questions: List<ExamQuestion> = emptyList(),
    @SerialName("topics") val topics: List<TopicPath> = emptyList(),
)

@Serializable
data class PaperChoice(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
    @SerialName("questions") val questions: Int = 0,
)

@Serializable
data class PaperRef(
    @SerialName("id") val id: Long,
    @SerialName("title") val title: String,
)

/**
 * `GET ujian/{a}/sumber-soal`: Buat dengan AI and Ambil dari Bank Soal of a paper or quiz, each null when this member
 * may not change it or the feature is closed.
 */
@Serializable
data class ExamSources(
    @SerialName("ai") val ai: AiOptions? = null,
    @SerialName("bank") val bank: BankSourceOptions? = null,
)

@Serializable
data class BankSourceOptions(
    /** A quiz also saves its new questions into the Bank Soal by default (K-2). */
    @SerialName("alsoDefault") val alsoDefault: Boolean = false,
    @SerialName("topics") val topics: List<TopicPath> = emptyList(),
)
