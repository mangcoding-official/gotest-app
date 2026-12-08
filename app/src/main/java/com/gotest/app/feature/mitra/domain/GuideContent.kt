package com.gotest.app.feature.mitra.domain

import java.text.NumberFormat
import java.util.Locale

/** The Mitra's words (K6): "siswa"/"Siswa" and "pengajar"/"Pengajar", or "anak" and "orang tua dan tutor". */
data class GuideWords(
    val student: String,
    val studentCap: String,
    val teacher: String,
    val teacherCap: String,
)

/**
 * What the guide is written for: the page, the member's Mitra in `GET /akun` ([features], [bankOpen] from `exams`),
 * and [date] that writes an ISO time as "6 Desember 2026".
 */
data class GuideContext(
    val page: GuidePage,
    val words: GuideWords,
    val family: Boolean,
    val features: Map<String, Boolean>,
    val bankOpen: Boolean,
    val date: (String) -> String,
) {
    val manager: Boolean get() = page.isManager
    val name: String get() = page.organization.name

    fun has(feature: String): Boolean = features[feature] != false

    /** Try Out sekolah: in the plan, and never for a keluarga. */
    val schoolTryout: Boolean get() = !family && has("tryout")
}

/** One part of a guide section. */
sealed interface GuideBlock {
    data class Text(
        val text: String,
    ) : GuideBlock

    /** A numbered or bulleted list; an item may start with a bold [GuideItem.lead]. */
    data class Steps(
        val items: List<GuideItem>,
        val ordered: Boolean = true,
    ) : GuideBlock

    /** "Buka Latihan": the page it explains, on gotest.id (a path under `/mitra/{code}`). */
    data class WebLink(
        val label: String,
        val path: String,
    ) : GuideBlock

    /** The Bantuan page of the app. */
    data class HelpLink(
        val label: String,
    ) : GuideBlock
}

data class GuideItem(
    val text: String,
    val lead: String? = null,
)

data class GuideSection(
    /** The web's anchor (`#bank-soal`), which Beranda's "Mulai dari sini" opens. */
    val id: String,
    val title: String,
    val blocks: List<GuideBlock>,
)

/**
 * Panduan portal (web Mitra/Guide, DEC-101): the sections in the web's order, left out like the web when outside the
 * plan (6a.5) or the pengelola's only. "Buat soal dengan AI" shows when the server says AI is open to this member. A
 * Mitra Keluarga reads nothing about Kelas, Try Out sekolah, Kode event, or Catatan Aktivitas (Ardy, 8 December).
 */
object GuideContent {
    fun sections(context: GuideContext): List<GuideSection> =
        listOfNotNull(
            start(context),
            GuideTools.students(context).takeIf { context.manager },
            GuideTools.teachers(context).takeIf { context.manager },
            classes(context).takeIf { !context.family },
            GuideTools.bank(context).takeIf { context.bankOpen },
            GuideTools.ai(context).takeIf { context.bankOpen && context.page.aiAvailable },
            GuideTools.practiceSteps(context).takeIf { context.has("practice") },
            GuideTools.tryoutSteps(context).takeIf { context.schoolTryout },
            GuideTools.exams(context).takeIf { context.bankOpen },
            GuideTools.discover(context).takeIf { context.has("study_plans") },
            GuidePlans.plans(context).takeIf { context.has("study_plans") },
            GuidePlans.tryout(context).takeIf { context.schoolTryout },
            GuidePlans.practice(context).takeIf { context.has("practice") },
            GuidePlans.mainBareng(context),
            GuidePlans.progress(context),
            GuidePlans.settings(context).takeIf { context.manager },
            GuidePlans.help(),
        )

    /** "Cara memakai portal Mitra sebagai ..." under the title. */
    fun subtitle(context: GuideContext): String =
        if (context.manager) {
            "Cara memakai portal Mitra sebagai pengelola."
        } else {
            "Cara memakai portal Mitra sebagai ${context.words.teacher}."
        }

    fun footer(context: GuideContext): String = "Portal untuk ${context.name} (kode ${context.page.organization.code})."

    /** A plan without a seat limit is Tak terbatas (DEC-097); others are written the Indonesian way ("1.000"). */
    fun seatLimit(limit: Int?): String =
        limit?.let { NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID")).format(it) } ?: "Tak terbatas"

    private fun start(context: GuideContext): GuideSection {
        val w = context.words
        val plan = context.page.plan
        val seats = context.page.seats
        val planText =
            if (plan != null) {
                val pending = if (seats.pending > 0) ", termasuk ${seats.pending} undangan yang belum diterima" else ""
                "Paket saat ini ${plan.name}, berlaku sampai ${context.date(plan.endsAt)}. Kursi ${w.student} " +
                    "terpakai ${seats.used} dari ${seatLimit(plan.seatLimit)}$pending."
            } else if (context.page.neverHadPlan) {
                "Paket ${context.name} belum ada. Pilih paket di Pengaturan untuk mulai menambah ${w.student}."
            } else {
                val work = if (context.family) "latihan" else "Try Out dan latihan"
                "Paket ${context.name} sudah berakhir. ${w.studentCap} tidak bisa mengerjakan $work " +
                    "Mitra sampai paket diperpanjang. Perpanjang paket di Pengaturan."
            }
        return GuideSection(
            id = "mulai",
            title = "Mulai dari Beranda",
            blocks =
                listOf(
                    GuideBlock.Text(
                        "Beranda menampilkan jumlah ${w.student}, sisa kursi, masa berlaku paket, dan ${w.student} " +
                            "yang aktif dalam 7 hari terakhir. Semua halaman portal hanya berlaku untuk " +
                            "${context.name}; bila Anda tergabung di Mitra lain, buka portalnya dari Dashboard Gotest.",
                    ),
                    GuideBlock.Text(planText),
                    GuideBlock.Text(roleText(context)),
                ),
        )
    }

    private fun roleText(context: GuideContext): String {
        val w = context.words
        return when {
            context.family && context.manager -> {
                "Sebagai pengelola, Anda mengatur ${w.student}, ${w.teacher}, dan latihan Mitra."
            }

            context.family -> {
                "Sebagai ${w.teacher}, Anda menyusun latihan untuk ${w.student} dan membaca hasil mereka."
            }

            context.manager -> {
                "Sebagai pengelola, Anda mengatur ${w.student}, ${w.teacher}, kelas, Try Out, dan latihan Mitra."
            }

            else -> {
                "Sebagai ${w.teacher}, Anda membuat Try Out dan latihan untuk kelas Anda dan membaca hasil " +
                    "${w.student} di kelas itu. Menambah atau mengeluarkan ${w.student} dilakukan pengelola."
            }
        }
    }

    private fun classes(context: GuideContext): GuideSection {
        val w = context.words
        val text =
            if (context.manager) {
                "Buat kelas dari menu Kelas, pilih ${w.student}nya, dan tugaskan ${w.teacher}. Kelas memudahkan " +
                    "memilih peserta Try Out dan penerima latihan. ${w.studentCap} atau ${w.teacher} yang keluar " +
                    "dari Mitra otomatis dilepas dari kelasnya."
            } else {
                "Menu Kelas menampilkan kelas yang ditugaskan kepada Anda beserta ${w.student}nya. Pengelola yang " +
                    "membuat kelas, memilih ${w.student}, dan menugaskan ${w.teacher}."
            }
        return GuideSection("kelas", "Kelas", listOf(GuideBlock.Text(text)))
    }
}
