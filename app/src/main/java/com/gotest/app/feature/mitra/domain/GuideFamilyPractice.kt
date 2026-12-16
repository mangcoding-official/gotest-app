package com.gotest.app.feature.mitra.domain

/** "Memberi Latihan" of a keluarga's Panduan (T-071 D11): Latihan, packages, Rencana Belajar, Ujian, Main Bareng. */
internal object GuideFamilyPractice {
    fun give(context: GuideContext): GuideSection {
        val ways =
            listOfNotNull(
                GuideItem(
                    "Pilih pelajaran dan jumlah soal. Soal diambil acak dari soal Gotest.",
                    lead = "Pilih dari soal Gotest.",
                ),
                GuideItem("Latihan yang disusun Tim Ahli Gotest.", lead = "Paket siap pakai.")
                    .takeIf { context.has("study_plans") },
                GuideItem("Semua anak mendapat soal yang sama.", lead = "Tulis soal sendiri.")
                    .takeIf { context.bankOpen },
                GuideItem("Ketik permintaan, AI membuatkan soalnya.", lead = "Buat dengan AI.")
                    .takeIf { context.bankOpen && context.page.aiAvailable },
            )
        return GuideSection(
            "menyusun-latihan",
            "Memberi Latihan pertama",
            listOf(
                GuideTools.steps(
                    "Buka Latihan, lalu tekan Beri Latihan.",
                    "Pilih caranya.",
                    "Pilih isinya, lalu tekan Berikan.",
                ),
                GuideBlock.Text("Cara yang bisa dipilih:"),
                GuideBlock.Steps(ways, ordered = false),
                GuideBlock.Text(
                    "Latihan langsung bisa dikerjakan anak. Bila soal untuk pilihan Anda kurang, kurangi jumlahnya " +
                        "atau ganti topiknya.",
                ),
                GuideBlock.WebLink("Buka Latihan", "latihan"),
            ),
        )
    }

    fun after() =
        GuideSection(
            "latihan",
            "Setelah Latihan diberikan",
            listOf(
                GuideBlock.Text(
                    "Anak mengerjakannya di ruang keluarga. Nilai dan pembahasan tampil setelah selesai.",
                ),
                GuideTools.steps(
                    "Tekan Beri lagi untuk memberi Latihan yang mirip.",
                    "Tekan Hentikan Latihan bila tidak dipakai lagi. Anak tidak bisa mengerjakannya, tetapi hasilnya " +
                        "tetap tersimpan.",
                    ordered = false,
                ),
            ),
        )

    fun discover() =
        GuideSection(
            "temukan-soal",
            "Temukan Soal",
            listOf(
                GuideBlock.Text("Temukan Soal berisi paket dari Tim Ahli Gotest dan komunitas."),
                GuideTools.steps(
                    "Buka Temukan Soal, lalu cari paket dengan kata kunci atau saringan.",
                    "Buka paket untuk melihat contoh soalnya.",
                    "Masukkan paket Latihan ke Rencana Belajar anak.",
                ),
                GuideBlock.WebLink("Buka Temukan Soal", "temukan-soal"),
            ),
        )

    fun plans() =
        GuideSection(
            "rencana",
            "Rencana Belajar",
            listOf(
                GuideBlock.Text(
                    "Dari menu Rencana Belajar, buat rencana untuk anak, lalu isi tugas di setiap minggu. Satu anak " +
                        "boleh punya beberapa rencana; tugas hari ini diambil dari rencana utamanya. Ada tiga jenis " +
                        "tugas:",
                ),
                GuideBlock.Steps(
                    listOf(
                        GuideItem(
                            ": soalnya Anda tulis sendiri, paling banyak 50 soal. Anak mengerjakannya " +
                                "tanpa batas waktu.",
                            lead = "Kuis",
                        ),
                        GuideItem(
                            ": dari buku, LKS, atau video. Anak atau Anda mencatat nilainya.",
                            lead = "Tugas luar",
                        ),
                        GuideItem(": soal Gotest untuk topik dari daftar.", lead = "Latihan Gotest"),
                    ),
                    ordered = false,
                ),
                GuideTools.steps(
                    "Tenggat yang dikosongkan menjadi hari Minggu di minggu itu. Nilai minimal bawaannya 70.",
                    "Ulangi setiap minggu membuat tugas yang sama di setiap minggu sampai tanggal ujian.",
                    "Tugas tercentang sendiri saat dikerjakan. Tugas yang lewat tenggat tetap bisa diselesaikan.",
                    "Rencana yang sudah dikerjakan hanya bisa diarsipkan. Nilainya tidak terhapus.",
                    "Rencana bisa disalin ke anak lain.",
                    ordered = false,
                ),
            ),
        )

    fun exams() =
        GuideSection(
            "ujian",
            "Ujian: dari soal sampai nilai",
            listOf(
                GuideTools.steps(
                    "Buka Ujian, lalu tekan Buat Ujian.",
                    "Tekan Tambah Soal: tulis soal baru atau pilih Ambil dari Bank Soal.",
                    "Tekan Pratinjau untuk melihat Ujian seperti yang dilihat anak.",
                    "Kembali ke daftar Ujian, tekan Buat Jadwal, lalu pilih jamnya.",
                    "Pantau pengerjaan di Rekap. Untuk menutup lebih awal, tekan Tutup sekarang di jadwalnya.",
                    "Setelah jadwal ditutup, buka Rekap, lalu tekan Tampilkan Nilai.",
                ),
                GuideBlock.Text("Nilai baru terlihat anak setelah Anda menekan Tampilkan Nilai."),
                GuideBlock.WebLink("Buka Ujian", "ujian"),
            ),
        )

    fun mainBareng() =
        GuideSection(
            "main-bareng",
            "Main Bareng",
            listOf(
                GuideBlock.Text(
                    "Main Bareng membuka duel 1 lawan 1 atau room di antara anggota keluarga. Membuat permainan " +
                        "butuh akses Premium, yang sudah termasuk di paket berbayar. Anggota lain tetap bisa ikut " +
                        "dengan kode. Orang di luar keluarga tidak bisa ikut, walaupun memegang kodenya.",
                ),
                GuideBlock.Text(
                    "Soal diambil dari soal Gotest. Hasil dan peringkatnya hanya terlihat di keluarga ini dan tidak " +
                        "masuk ke nilai Latihan.",
                ),
            ),
        )
}
