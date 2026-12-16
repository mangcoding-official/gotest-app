package com.gotest.app.feature.mitra.domain

/** One subject of a keluarga's Panduan; its [sections] open one by one. */
data class GuideTopic(
    val id: String,
    val title: String,
    val sections: List<GuideSection>,
)

/**
 * Panduan of a Mitra Keluarga (T-071 D11): the web's guide in a parent's words, under six topics instead of one long
 * list. The sections keep the web's ids, so Beranda's anchors (`bank-soal`, `menyusun-latihan`) still find them, and
 * follow the same plan, role, and AI rules as [GuideContent]. A topic without any section is left out.
 */
object GuideFamily {
    fun topics(context: GuideContext): List<GuideTopic> {
        val plans = context.has("study_plans")
        return listOf(
            GuideTopic(
                "memantau-anak",
                "Memantau anak",
                listOfNotNull(home(), progress(), planProgress().takeIf { plans }),
            ),
            GuideTopic(
                "memberi-latihan",
                "Memberi Latihan",
                listOfNotNull(
                    GuideFamilyPractice.give(context).takeIf { context.has("practice") },
                    GuideFamilyPractice.after().takeIf { context.has("practice") },
                    GuideFamilyPractice.discover().takeIf { plans },
                    GuideFamilyPractice.plans().takeIf { plans },
                    GuideFamilyPractice.exams().takeIf { context.bankOpen },
                    GuideFamilyPractice.mainBareng(),
                ),
            ),
            GuideTopic("menulis-soal", "Menulis soal", listOfNotNull(bank().takeIf { context.bankOpen })),
            GuideTopic(
                "buat-dengan-ai",
                "Buat dengan AI",
                listOfNotNull(ai(context).takeIf { context.bankOpen && context.page.aiAvailable }),
            ),
            GuideTopic("cara-masuk-anak", "Cara masuk anak", listOf(addChild(context.manager), signIn())),
            GuideTopic(
                "paket",
                "Paket",
                listOfNotNull(
                    plan(context),
                    members(context).takeIf { context.manager },
                    help(),
                ),
            ),
        ).filter { it.sections.isNotEmpty() }
    }

    /** The topic that holds the section [anchor]; null for no anchor or a section this member does not have. */
    fun topicOf(
        topics: List<GuideTopic>,
        anchor: String?,
    ): String? = topics.firstOrNull { topic -> topic.sections.any { it.id == anchor } }?.id

    /** [topics] with only the sections that hold every word of [query] in their title, text, or topic's name. */
    fun search(
        topics: List<GuideTopic>,
        query: String,
    ): List<GuideTopic> {
        val words = query.lowercase().split(" ").filter { it.isNotBlank() }
        return topics
            .map { topic ->
                topic.copy(
                    sections =
                        topic.sections.filter { section ->
                            val text = "${topic.title} ${searchText(section)}".lowercase()
                            words.all { it in text }
                        },
                )
            }.filter { it.sections.isNotEmpty() }
    }

    private fun searchText(section: GuideSection): String =
        section.blocks.joinToString(" ", prefix = "${section.title} ") { block ->
            when (block) {
                is GuideBlock.Text -> block.text
                is GuideBlock.Steps -> block.items.joinToString(" ") { "${it.lead.orEmpty()} ${it.text}" }
                is GuideBlock.WebLink -> block.label
                is GuideBlock.HelpLink -> block.label
            }
        }

    private fun help() =
        GuideSection("bantuan", "Butuh bantuan?", listOf(GuideBlock.Text(HELP), GuideBlock.HelpLink("Bantuan")))

    private fun home() =
        GuideSection(
            "mulai",
            "Mulai dari Beranda",
            listOf(
                GuideBlock.Text(
                    "Beranda menampilkan kabar setiap anak dan langkah berikutnya. Semua isinya hanya untuk keluarga " +
                        "Anda.",
                ),
            ),
        )

    private fun progress() =
        GuideSection(
            "perkembangan",
            "Hasil dan perkembangan anak",
            listOf(
                GuideBlock.Text(
                    "Di Beranda, tekan Lihat perkembangan pada kartu anak. Anda melihat jawaban benar, Latihan yang " +
                        "selesai, grafik nilai, dan pelajaran yang perlu latihan. Anak melihat hasilnya sendiri di " +
                        "ruang keluarga.",
                ),
                GuideBlock.Text(
                    "Anak yang dikeluarkan dari keluarga tetap bisa membuka hasil lamanya, tetapi tidak bisa " +
                        "mengerjakan Latihan keluarga lagi.",
                ),
            ),
        )

    private fun planProgress() =
        GuideSection(
            "progres-rencana",
            "Progres Anak menurut rencana",
            listOf(
                GuideBlock.Text(
                    "Menu Progres Anak menampilkan setiap anak menurut rencana utamanya: persen rencana selesai, " +
                        "status minggu ini, dan hari aktif berturut-turut. Buka nama anak untuk melihat rinciannya:",
                ),
                GuideTools.steps(
                    "Persen rencana dihitung dari tugas yang sudah jatuh tempo atau sudah selesai, jadi tugas minggu " +
                        "depan tidak menurunkan angkanya.",
                    "Status minggu ini hijau (Sesuai rencana) bila 80% tugas minggu ini selesai, kuning (Agak " +
                        "tertinggal) mulai 50%, dan merah (Tertinggal) di bawahnya.",
                    "Warna topik dihitung dari paling banyak 3 tugas terakhir per topik dengan minimal 10 soal: " +
                        "hijau mulai nilai 75, kuning mulai 60, merah di bawahnya.",
                    "Satu saran tampil untuk topik yang paling perlu latihan, dengan tombol untuk menambah tugasnya.",
                    ordered = false,
                ),
            ),
        )

    private fun bank() =
        GuideSection(
            "bank-soal",
            "Menulis soal sendiri",
            listOf(
                GuideBlock.Text("Bank Soal menyimpan soal buatan Anda. Soalnya hanya terlihat oleh keluarga Anda."),
                GuideTools.steps(
                    "Buka Bank Soal, lalu tekan Tulis Soal.",
                    "Tulis pertanyaan, pilihan jawaban, dan kuncinya.",
                    "Bila perlu, isi pembahasan, pelajaran dan topik, atau ganti bentuk soalnya.",
                    "Simpan soalnya.",
                ),
                GuideBlock.Text(
                    "Beberapa soal bisa memakai satu teks bacaan yang sama. Soal buatan orang lain di keluarga hanya " +
                        "bisa dibaca; buat salinannya bila ingin mengubahnya.",
                ),
                GuideBlock.WebLink("Buka Bank Soal", "bank-soal"),
            ),
        )

    private fun ai(context: GuideContext): GuideSection {
        val more = if (context.manager) ", atau Pengaturan keluarga → Kunci AI" else ""
        return GuideSection(
            "ai",
            "Membuat soal dengan AI",
            listOf(
                GuideTools.steps(
                    "Buka Bank Soal, lalu pilih Buat dengan AI.",
                    "Tulis soal yang Anda perlukan. Bila diminta memilih, pakai Kredit Gotest atau Kunci sendiri.",
                    "Periksa kunci dan pembahasan setiap soal sebelum menyimpannya.",
                ),
                GuideBlock.Text(
                    "Kunci sendiri bisa disimpan di aplikasi (Pengaturan → Kunci AI$more) atau di gotest.id. Biaya " +
                        "dari penyedia AI ditagih ke pemilik kunci.",
                ),
                GuideBlock.WebLink("Buka Bank Soal", "bank-soal"),
            ),
        )
    }

    /** Tambah anak is open to everyone; only the pengelola can invite a child by email. */
    private fun addChild(manager: Boolean) =
        GuideSection(
            "siswa",
            "Menambah anak",
            listOf(GuideBlock.Steps(listOfNotNull(ADD_CHILD, INVITE_EMAIL.takeIf { manager }), ordered = false)),
        )

    private fun signIn() =
        GuideSection(
            "masuk-anak",
            "Anak masuk di HP-nya",
            listOf(
                GuideTools.steps(
                    "Buka Gotest di HP anak, lalu tekan Masuk dengan kode keluarga.",
                    "Ketik kode keluarga.",
                    "Anak memilih namanya, lalu mengetik PIN-nya.",
                ),
                GuideBlock.Text("Lupa PIN? Buka menu Anak, lalu tekan Ganti PIN di kartu anaknya."),
            ),
        )

    private fun plan(context: GuideContext): GuideSection {
        val plan = context.page.plan
        val seats = context.page.seats
        val now =
            if (plan != null) {
                val pending = if (seats.pending > 0) ", ditambah ${seats.pending} undangan yang belum diterima" else ""
                "Paket saat ini ${plan.name}, berlaku sampai ${context.date(plan.endsAt)}. Tempat anak terisi " +
                    "${seats.used} dari ${GuideContent.seatLimit(plan.seatLimit)}$pending."
            } else if (context.page.neverHadPlan) {
                "Keluarga Anda belum punya paket. Paket diperlukan untuk menambah anak."
            } else {
                "Paket keluarga sudah berakhir. Anak tidak bisa mengerjakan Latihan keluarga sampai paket diperpanjang."
            }
        val settings =
            "Buka Pengaturan untuk melihat paket dan riwayatnya. Nama keluarga dan paket diubah oleh tim Gotest."
        return GuideSection(
            "pengaturan",
            "Paket keluarga",
            listOfNotNull(GuideBlock.Text(now), GuideBlock.Text(settings).takeIf { context.manager }),
        )
    }

    private fun members(context: GuideContext): GuideSection {
        val limit =
            context.page.plan
                ?.teacherLimit
                ?.let { " (paket ini: $it orang)" }
                .orEmpty()
        return GuideSection(
            "pengajar",
            "Orang tua dan tutor",
            listOf(
                GuideBlock.Text(
                    "Dari menu Orang tua dan tutor, undang pasangan atau tutor lewat tautan, atau buatkan akunnya " +
                        "dengan kata sandi. Mereka melihat semua anak dan boleh memberi Latihan.",
                ),
                GuideBlock.Text("Jumlahnya mengikuti paket$limit. Undangan yang belum diterima ikut dihitung."),
            ),
        )
    }

    private val ADD_CHILD =
        GuideItem(
            "Di menu Anak, tekan Tambah anak, lalu isi nama dan jenjangnya. Anak tidak perlu email atau nomor. " +
                "Setelah disimpan, kode keluarga dan PIN anak tampil. PIN hanya tampil sekali, jadi salin atau " +
                "kirim ke anak.",
            lead = "Tambah anak.",
        )

    private val INVITE_EMAIL =
        GuideItem(
            "Untuk anak yang sudah punya akun Gotest. Masukkan emailnya, lalu kirim tautan undangannya. Tautan " +
                "berlaku sekali pakai selama 7 hari.",
            lead = "Undang lewat email.",
        )

    private const val HELP =
        "Untuk mengubah nama keluarga, memperpanjang atau mengganti paket, menambah tempat anak, atau bila ada " +
            "kendala lain, hubungi tim Gotest lewat halaman Bantuan."
}
