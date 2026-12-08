package com.gotest.app.feature.mitra.domain

/** Panduan sections about members, the Bank Soal, and building Latihan, Try Out, and Ujian (web Mitra/Guide). */
internal object GuideTools {
    fun students(context: GuideContext): GuideSection {
        val w = context.words
        // A keluarga has no Kode event (Ardy, 8 December).
        val ways = if (context.family) "dua" else "tiga"
        return GuideSection(
            id = "siswa",
            title = "Mendaftarkan ${w.student}",
            blocks =
                listOf(
                    GuideBlock.Text("Ada $ways cara dari menu ${w.studentCap}:"),
                    GuideBlock.Steps(
                        listOfNotNull(
                            GuideItem(
                                "Masukkan email ${w.student}, lalu salin tautan undangan dan kirimkan sendiri (lewat " +
                                    "WhatsApp atau cara lain). Tautan hanya berlaku untuk email itu, sekali pakai, " +
                                    "selama 7 hari. Bila hilang atau kedaluwarsa, buat tautan baru; tautan lama " +
                                    "tidak " +
                                    "berlaku lagi.",
                                lead = "Undang satu per satu.",
                            ),
                            GuideItem(
                                "Unggah file Excel atau CSV berisi nama dan email ${w.student}, periksa " +
                                    "pratinjaunya, " +
                                    "lalu unduh daftar tautan undangannya.",
                                lead = "Unggah daftar.",
                            ),
                            GuideItem(
                                "Buat kode dengan kuota dan tanggal berakhir, lalu bagikan. ${w.studentCap} yang " +
                                    "bergabung lewat kode keluar dari ruang Mitra saat kode berakhir, tetapi " +
                                    "hasilnya " +
                                    "tetap tersimpan.",
                                lead = "Kode event.",
                            ).takeIf { !context.family },
                        ),
                    ),
                    GuideBlock.Text(
                        "Jumlah ${w.student} tidak boleh melebihi batas ${w.student} paket, dan undangan yang belum " +
                            "diterima ikut dihitung. ${w.studentCap} yang dikeluarkan mengembalikan kursinya. " +
                            "${w.studentCap} boleh tergabung di lebih dari satu Mitra dan tetap punya ruang pribadi; " +
                            "hasil di ruang Mitra tidak terlihat di ruang pribadi, dan sebaliknya.",
                    ),
                ),
        )
    }

    fun teachers(context: GuideContext): GuideSection {
        val w = context.words
        val limit =
            context.page.plan
                ?.teacherLimit
                ?.let { " (paket ini: $it ${w.teacher})" }
                .orEmpty()
        return GuideSection(
            id = "pengajar",
            title = w.teacherCap,
            blocks =
                listOf(
                    GuideBlock.Text(
                        "Dari menu ${w.teacherCap}, undang ${w.teacher} lewat tautan atau buatkan akunnya langsung " +
                            "dengan kata sandi. Jumlah ${w.teacher} mengikuti batas ${w.teacher} paket$limit; " +
                            "undangan yang belum diterima ikut dihitung, pengelola tidak.",
                    ),
                    GuideBlock.Text(teacherScope(context)),
                ),
        )
    }

    private fun teacherScope(context: GuideContext): String {
        val w = context.words
        return if (context.family) {
            "${w.teacherCap} melihat semua ${w.student}: menyusun latihan untuk mereka, membaca hasilnya, dan " +
                "hanya mengubah latihan buatannya sendiri."
        } else {
            "${w.teacherCap} hanya melihat ${w.student} di kelas yang ditugaskan kepadanya: membuat Try " +
                "Out dan latihan untuk kelas itu, membaca hasil ${w.student}nya, dan hanya mengubah Try " +
                "Out atau latihan buatannya sendiri. ${w.teacherCap} tidak menambah atau mengeluarkan " +
                "${w.student}."
        }
    }

    fun bank(context: GuideContext): GuideSection {
        val copies =
            if (context.manager) {
                "Soal buatan Anda hanya bisa dibaca ${context.words.teacher}; mereka bisa membuat salinannya untuk " +
                    "diubah."
            } else {
                "Soal buatan orang lain hanya bisa Anda baca; tekan Buat Salinan bila ingin mengubahnya."
            }
        return GuideSection(
            id = "bank-soal",
            title = "Bank Soal: menulis soal",
            blocks =
                listOf(
                    GuideBlock.Text(
                        "Bank Soal menyimpan soal buatan ${context.name}. Soal di sini hanya terlihat di Mitra ini.",
                    ),
                    steps(
                        "Buka Bank Soal, lalu tekan Tulis Soal.",
                        "Pilih bentuk soal.",
                        "Tulis pertanyaan, pilihan jawaban, dan kuncinya.",
                        "Pilih topik, atau buat topik baru dari isian Topik.",
                        "Tekan Simpan.",
                    ),
                    GuideBlock.Text(
                        "Naratif adalah teks bacaan untuk beberapa soal. Tulis naratif dari tombol ⋯ di samping " +
                            "Tulis " +
                            "Soal (pilih Naratif) atau langsung dari editor soal. $copies",
                    ),
                    GuideBlock.WebLink("Buka Bank Soal", "bank-soal"),
                ),
        )
    }

    /** "Buat soal dengan AI" (web Guide `ai`); AI stays on gotest.id, so its link opens the Bank Soal there. */
    fun ai(context: GuideContext): GuideSection {
        val where = if (context.manager) " atau Pengaturan Mitra" else ""
        return GuideSection(
            id = "ai",
            title = "Buat soal dengan AI",
            blocks =
                listOf(
                    steps(
                        "Buka Bank Soal, tekan tombol ⋯ di samping Tulis Soal, lalu pilih Buat dengan AI.",
                        "Isi permintaan soalnya. Bila diminta memilih, pakai Kredit Gotest atau Kunci sendiri, lalu " +
                            "tekan Buat soal.",
                        "Periksa setiap draf, lalu tekan Simpan ke Bank Soal, Ubah dulu, atau Buang.",
                    ),
                    GuideBlock.Text(
                        "Kunci sendiri disimpan di gotest.id, di Pengaturan akun$where. Biaya dari penyedia AI " +
                            "ditagih ke pemilik kunci.",
                    ),
                    GuideBlock.WebLink("Buka Bank Soal", "bank-soal"),
                ),
        )
    }

    fun practiceSteps(context: GuideContext): GuideSection {
        val w = context.words
        // A keluarga gives every Latihan to all its children: no class to pick (Ardy, 8 December).
        val pickClass = if (context.family) "" else " pilih kelas sasaran,"
        val random =
            listOf(
                "Isi nama latihan, pilih kategori, lalu tambahkan aturan: subtes, topik, tingkat, dan jumlah soal.",
                "Atur waktu mengerjakan,$pickClass lalu tekan Terbitkan.",
            )
        val blocks =
            if (context.bankOpen) {
                listOf(
                    GuideBlock.Text("Ada dua cara:"),
                    GuideBlock.Steps(
                        listOf(
                            GuideItem(
                                "Anda memilih soal dari Bank Soal. Semua ${w.student} mendapat soal yang sama.",
                                lead = "Pilih soal sendiri.",
                            ),
                            GuideItem(
                                "Anda memilih subtes, topik, dan tingkat. Setiap ${w.student} mendapat soal acak " +
                                    "dari " +
                                    "soal Gotest.",
                                lead = "Ambil acak dari soal Gotest.",
                            ),
                        ),
                        ordered = false,
                    ),
                    GuideBlock.Text("Pilih soal sendiri:"),
                    steps(
                        "Buka Latihan, tekan Buat Latihan, lalu pilih Pilih soal sendiri.",
                        "Isi nama latihan dan waktu mengerjakan.",
                        "Pilih soalnya: dari Bank Soal, atau tulis soal baru langsung dari penyusun.",
                        if (context.family) {
                            "Periksa susunannya, simpan, lalu tekan Terbitkan."
                        } else {
                            "Periksa susunannya, tekan Simpan & Pilih Kelas, pilih kelas sasaran, lalu tekan Terbitkan."
                        },
                    ),
                    GuideBlock.Text("Ambil acak dari soal Gotest:"),
                    steps(listOf(RANDOM_FIRST) + random),
                    GuideBlock.Text("Setelah Terbitkan ditekan, latihan langsung bisa dikerjakan ${w.student}."),
                )
            } else {
                listOf(
                    steps(
                        "Buka Latihan, lalu tekan Buat Latihan.",
                        random[0],
                        random[1] + " Latihan langsung bisa dikerjakan ${w.student}.",
                    ),
                )
            }
        val targets =
            if (context.family) {
                "Latihan diberikan ke semua ${w.student}."
            } else if (context.manager) {
                "Tanpa kelas yang dipilih, latihan diberikan ke semua ${w.student}."
            } else {
                "Pilih paling sedikit satu kelas Anda."
            }
        val short =
            "$targets Bila daftar Latihan menandai Soal tidak cukup, soal Gotest untuk latihan itu kurang dari " +
                "jumlah " +
                "yang diminta. Susun latihan baru dengan jumlah soal lebih sedikit atau topik lain."
        return GuideSection(
            id = "menyusun-latihan",
            title = "Menyusun latihan",
            blocks = blocks + GuideBlock.Text(short) + GuideBlock.WebLink("Buka Latihan", "latihan"),
        )
    }

    fun tryoutSteps(context: GuideContext): GuideSection {
        val own =
            if (context.bankOpen) {
                listOf(
                    "Bila ingin menyusun sendiri: buka Try Out, tekan Susun Try Out, atur nama dan lama tiap bagian, " +
                        "pilih soalnya, lalu tekan Simpan Paket.",
                    "Setelah paket tersimpan, tekan Jadwalkan sekarang, atau nanti dari halaman Try Out.",
                )
            } else {
                emptyList()
            }
        val schedule = "Tekan Jadwalkan Try Out, lalu pilih paket, peserta, jam mulai, dan jam selesai."
        return GuideSection(
            id = "menyusun-tryout",
            title = if (context.bankOpen) "Menyusun dan menjadwalkan Try Out" else "Menjadwalkan Try Out",
            blocks =
                listOf(
                    steps(own + schedule),
                    GuideBlock.Text(
                        "Jarak jam mulai dan jam selesai paling sedikit sepanjang total lama semua bagian. Bila " +
                            "lebih " +
                            "pendek, jadwal ditolak.",
                    ),
                    GuideBlock.WebLink("Buka Try Out", "simulasi"),
                ),
        )
    }

    fun exams(context: GuideContext): GuideSection =
        GuideSection(
            id = "ujian",
            title = "Ujian: dari naskah sampai nilai",
            blocks =
                listOf(
                    steps(
                        "Buka Ujian, lalu tekan Buat Naskah.",
                        "Tekan Tambah Soal: tulis soal baru atau pilih Ambil dari Bank Soal.",
                        "Tekan Pratinjau untuk melihat naskah seperti yang dilihat ${context.words.student}.",
                        "Kembali ke daftar Ujian, tekan Buat Jadwal, lalu pilih " +
                            (if (context.family) context.words.student else "kelas") + " dan jamnya.",
                        "Pantau pengerjaan di Rekap. Bila perlu ditutup lebih awal, kembali ke daftar Ujian, lalu " +
                            "tekan " +
                            "Tutup sekarang di jadwalnya.",
                        "Setelah jadwal ditutup, buka Rekap, lalu tekan Tampilkan Nilai.",
                    ),
                    GuideBlock.Text(
                        "Nilai baru terlihat ${context.words.student} setelah Anda menekan Tampilkan Nilai.",
                    ),
                    GuideBlock.WebLink("Buka Ujian", "ujian"),
                ),
        )

    /** A keluarga has no Try Out sekolah, so it reads only about Latihan (Ardy, 8 December). */
    fun discover(context: GuideContext): GuideSection =
        GuideSection(
            id = "temukan-soal",
            title = "Temukan Soal",
            blocks =
                listOf(
                    GuideBlock.Text(
                        if (context.family) {
                            "Temukan Soal berisi paket Latihan dari Tim Ahli Gotest dan komunitas."
                        } else {
                            "Temukan Soal berisi paket Latihan dan Try Out dari Tim Ahli Gotest dan komunitas."
                        },
                    ),
                    steps(
                        "Buka Temukan Soal, lalu cari paket dengan kata kunci atau saringan.",
                        "Buka paket untuk melihat pratinjau soalnya.",
                        if (context.family) {
                            "Tekan Tambah ke Rencana Belajar."
                        } else {
                            "Untuk Latihan, tekan Tambah ke Rencana Belajar. Untuk Try Out, tekan Jadwalkan Try Out."
                        },
                    ),
                    GuideBlock.WebLink("Buka Temukan Soal", "temukan-soal"),
                ),
        )

    fun steps(
        vararg items: String,
        ordered: Boolean = true,
    ): GuideBlock.Steps = steps(items.toList(), ordered)

    fun steps(
        items: List<String>,
        ordered: Boolean = true,
    ): GuideBlock.Steps = GuideBlock.Steps(items.map { GuideItem(it) }, ordered)

    private const val RANDOM_FIRST = "Buka Latihan, tekan Buat Latihan, lalu pilih Ambil acak dari soal Gotest."
}
