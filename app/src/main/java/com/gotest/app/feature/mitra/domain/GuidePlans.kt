package com.gotest.app.feature.mitra.domain

/** Panduan sections about Rencana Belajar, Try Out and Latihan Mitra, Main Bareng, results, and help (web Guide). */
internal object GuidePlans {
    fun plans(context: GuideContext): GuideSection {
        val w = context.words
        val classes =
            if (context.family) {
                ""
            } else if (context.manager) {
                " atau kelas"
            } else {
                " di kelas Anda"
            }
        val yourClass = if (!context.family && !context.manager) " di kelas Anda" else ""
        val averages = if (context.family) "" else ", ditambah rata-rata per kelas bila Mitra punya kelas"
        val rules =
            listOfNotNull(
                "Tenggat yang dikosongkan menjadi hari Minggu di minggu itu. Nilai minimal bawaannya 70.",
                "Ulangi setiap minggu membuat tugas yang sama di setiap minggu sampai tanggal ujian. Saat mengubah " +
                    "atau " +
                    "menghapusnya, pilih Hanya minggu ini atau Minggu ini dan seterusnya.",
                "Tugas tercentang sendiri saat dikerjakan. Tugas yang lewat tenggat ditandai Terlambat dan tetap " +
                    "bisa " +
                    "diselesaikan; nilai di bawah nilai minimal tetap selesai, dengan tanda di bawah target.",
                "Nilai yang sudah ada tidak pernah terhapus. Tugas yang sudah dikerjakan tidak bisa diganti " +
                    "jenisnya, dan " +
                    "rencana yang sudah dikerjakan hanya bisa diarsipkan. Memajukan tanggal ujian menghapus tugas " +
                    "yang " +
                    "belum dikerjakan setelah tanggal itu.",
                "Rencana bisa disalin ke ${w.student} lain dengan tanggal ujian dari profilnya.",
                (
                    "Rencana buatan pengelola untuk kelas Anda hanya bisa dibaca; Anda tetap bisa mencatat tugas " +
                        "luar " +
                        "dan menyalinnya."
                ).takeIf { !context.manager && !context.family },
            )
        return GuideSection(
            id = "rencana",
            title = "Rencana Belajar",
            blocks =
                listOf(
                    GuideBlock.Text(
                        "Dari menu Rencana Belajar, buat rencana untuk ${w.student}$classes: judul, ujian tujuan, " +
                            "tanggal mulai, tanggal ujian, dan hari latihan per minggu. Minggu-minggunya terbentuk " +
                            "sendiri dari Senin sampai Minggu, sampai minggu tanggal ujian. Satu ${w.student} boleh " +
                            "punya beberapa rencana; Tugas hari ini di ruang ${w.student} diambil dari rencana " +
                            "utamanya, yang bisa Anda pilih di halaman rencana.",
                    ),
                    GuideBlock.Text("Tambahkan tugas di minggu mana pun. Ada tiga jenis:"),
                    taskKinds(context),
                    GuideTools.steps(rules, ordered = false),
                    GuideBlock.Text(
                        "Menu Progres ${w.studentCap} menampilkan setiap ${w.student}$yourClass menurut rencana " +
                            "utamanya: persen rencana selesai, status minggu ini, dan hari aktif berturut-turut" +
                            "$averages. Buka nama ${w.student} untuk melihat rinciannya:",
                    ),
                    progressRules(context),
                ),
        )
    }

    private fun taskKinds(context: GuideContext): GuideBlock.Steps {
        val w = context.words
        return GuideBlock.Steps(
            listOf(
                GuideItem(
                    ": soalnya Anda tulis sendiri, paling banyak 50 soal, dengan pembahasan per soal bila perlu. " +
                        "${w.studentCap} mengerjakannya tanpa batas waktu; nilai, kunci, dan pembahasan tampil " +
                        "begitu " +
                        "dikumpulkan.",
                    lead = "Kuis",
                ),
                GuideItem(
                    ": dari buku, LKS, atau video. ${w.studentCap} atau Anda mencatat nilainya (0–100 atau benar " +
                        "sekian dari sekian), dan nilainya diberi label dicatat manual.",
                    lead = "Tugas luar",
                ),
                GuideItem(
                    ": soal Gotest untuk topik dari daftar. Bila soal Gotest untuk topik itu belum ada, pilih kuis " +
                        "atau " +
                        "tugas luar.",
                    lead = "Latihan Gotest",
                ),
            ),
            ordered = false,
        )
    }

    private fun progressRules(context: GuideContext): GuideBlock.Steps =
        GuideTools.steps(
            "Persen rencana selesai dihitung dari tugas yang sudah jatuh tempo atau sudah selesai, jadi tugas minggu " +
                "depan tidak menurunkan angkanya. Status minggu ini hijau (Sesuai rencana) bila 80% tugas minggu ini " +
                "selesai, kuning (Agak tertinggal) mulai 50%, dan merah (Tertinggal) di bawahnya.",
            "Warna topik dihitung dari paling banyak 3 tugas terakhir per topik dengan minimal 10 soal: hijau mulai " +
                "nilai 75, kuning mulai 60, merah di bawahnya. Topik yang soalnya belum cukup ditulis Data belum " +
                "cukup.",
            "Riwayat minggu ini menyebut sumber nilainya: Gotest, buatan ${staff(context)}, dicatat manual, atau " +
                "dihapus dari rencana.",
            "Satu saran tampil untuk topik yang paling perlu latihan. Tombolnya langsung menambah Latihan Gotest ke " +
                "minggu depan, atau membuka form tugas bila soal Gotest untuk topik itu belum ada.",
            ordered = false,
        )

    private fun staff(context: GuideContext) = if (context.family) "orang tua" else "guru"

    fun tryout(context: GuideContext): GuideSection {
        val w = context.words
        val own = if (context.bankOpen) " atau paket yang Anda susun sendiri dari Bank Soal" else ""
        val fromYours = if (context.manager) "" else ", dari kelas Anda"
        return GuideSection(
            id = "simulasi",
            title = "Try Out Mitra",
            blocks =
                listOf(
                    GuideBlock.Text(
                        "Try Out Mitra memakai paket Try Out Gotest yang sudah terbit$own. Pilih paketnya, " +
                            "jadwalnya, " +
                            "dan pesertanya (semua ${w.student} atau kelas tertentu$fromYours). ${w.studentCap} " +
                            "mengerjakannya di ruang Mitra tanpa Premium pribadi, selama Paket Mitra berjalan.",
                    ),
                    GuideTools.steps(
                        "Waktu selesai paling lambat total waktu semua bagian ditambah 24 jam sejak ${w.student} " +
                            "mulai.",
                        "Seperti Try Out lain, ${w.student} tidak melihat kunci jawaban dan pembahasan.",
                        "Dari halaman Try Out Anda memantau siapa yang sudah mengerjakan, melihat peringkat dan " +
                            "rata-rata " +
                            "per subtes, serta mengunduh hasilnya.",
                        "Soal yang sudah dipakai Try Out Mitra ini dihindari pada Try Out berikutnya dari Mitra yang " +
                            "sama.",
                        ordered = false,
                    ),
                ),
        )
    }

    fun practice(context: GuideContext): GuideSection {
        val w = context.words
        val source =
            if (context.bankOpen) {
                "Latihan Mitra berisi soal yang Anda pilih sendiri dari Bank Soal, atau soal acak dari soal Gotest " +
                    "yang " +
                    "sudah terbit."
            } else {
                "Latihan Mitra berisi soal acak dari soal Gotest yang sudah terbit."
            }
        val targets =
            when {
                context.family -> "Latihan diberikan ke semua ${w.student}."
                context.manager -> "Berikan ke semua ${w.student} atau ke kelas tertentu."
                else -> "Berikan ke semua ${w.student} atau ke kelas tertentu di kelas Anda."
            }
        return GuideSection(
            id = "latihan",
            title = "Latihan Mitra",
            blocks =
                listOf(
                    GuideBlock.Text(
                        "$source Untuk soal Gotest, form menampilkan stok soal per tingkat, dan tingkat yang dipilih " +
                            "dipakai persis tanpa diganti soal yang lebih mudah. $targets",
                    ),
                    GuideBlock.Text(
                        "${w.studentCap} mengerjakannya di ruang Mitra dengan aturan Latihan biasa: pembahasan " +
                            "tampil " +
                            "setelah selesai. Latihan yang diarsipkan tidak bisa dikerjakan lagi, tetapi " +
                            "${w.student} " +
                            "yang sudah pernah menyelesaikannya tetap melihat nilai dan pembahasannya.",
                    ),
                ),
        )
    }

    fun mainBareng(context: GuideContext): GuideSection {
        val name = context.name
        return GuideSection(
            id = "main-bareng",
            title = "Main Bareng",
            blocks =
                listOf(
                    GuideBlock.Text(
                        "Menu Main Bareng membuka duel 1 lawan 1 atau room di antara anggota $name, dari peran apa " +
                            "pun. Membuat permainan butuh akses Premium, yang sudah termasuk untuk anggota Mitra " +
                            "berbayar. Anggota lain tetap bisa ikut dengan kode. Orang di luar $name tidak bisa " +
                            "ikut, " +
                            "walaupun memegang kodenya.",
                    ),
                    GuideBlock.Text(
                        "Soal diambil dari soal Gotest yang sudah terbit. Hasil dan peringkatnya hanya terlihat di " +
                            "Mitra " +
                            "ini dan tidak masuk Try Out atau latihan. Anggota yang dikeluarkan dari Mitra otomatis " +
                            "keluar dari permainan yang masih menunggu pemain.",
                    ),
                ),
        )
    }

    fun progress(context: GuideContext): GuideSection {
        val w = context.words
        val inYours = if (context.manager || context.family) "" else " di kelas Anda"
        val work = if (context.family) "latihan" else "Try Out dan latihan"
        val again = if (context.family) "latihan" else "Try Out atau latihan"
        return GuideSection(
            id = "perkembangan",
            title = "Hasil dan perkembangan ${w.student}",
            blocks =
                listOf(
                    GuideBlock.Text(
                        "Dari daftar ${w.student}$inYours, buka halaman perkembangan untuk melihat grafik nilai dari " +
                            "$work Mitra serta rata-rata per subtes. Jawaban ${w.student} per soal " +
                            "tidak " +
                            "ditampilkan. ${w.studentCap} melihat perkembangannya sendiri di ruang Mitra. " +
                            "${w.studentCap} yang sudah keluar dari Mitra tetap bisa membuka hasil lamanya, tetapi " +
                            "tidak bisa mengerjakan $again Mitra lagi.",
                    ),
                ),
        )
    }

    /** A keluarga has no Catatan Aktivitas (Ardy, 8 December), so its section is Pengaturan alone. */
    fun settings(context: GuideContext): GuideSection {
        val settings =
            "Pengaturan menampilkan profil Mitra, daftar pengelola, dan paket beserta riwayatnya. Nama Mitra, paket, " +
                "dan perpanjangannya hanya diubah oleh tim Gotest."
        return GuideSection(
            id = "pengaturan",
            title = if (context.family) "Pengaturan" else "Catatan Aktivitas dan Pengaturan",
            blocks =
                listOf(
                    GuideBlock.Text(
                        if (context.family) {
                            settings
                        } else {
                            "Catatan Aktivitas mencatat siapa melakukan apa di portal ini. $settings"
                        },
                    ),
                ),
        )
    }

    fun help(): GuideSection =
        GuideSection(
            id = "bantuan",
            title = "Butuh bantuan?",
            blocks =
                listOf(
                    GuideBlock.Text(
                        "Untuk mengubah nama Mitra, memperpanjang atau mengganti paket, menambah kursi, atau bila " +
                            "ada " +
                            "kendala lain, hubungi tim Gotest lewat halaman Bantuan.",
                    ),
                    GuideBlock.HelpLink("Bantuan"),
                ),
        )
}
