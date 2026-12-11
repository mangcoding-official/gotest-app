package com.gotest.app.feature.mitra.domain

/** "Mendaftarkan anak" of a Mitra Keluarga (web Mitra/Guide): children join without email through Tambah anak. */
internal object GuideFamily {
    /**
     * The pengelola reads all three ways from the Anak menu; orang tua dan tutor only Tambah anak, the one way open to
     * them.
     */
    fun enrolment(manager: Boolean): List<GuideBlock> =
        if (manager) {
            listOf(
                GuideBlock.Text("Ada tiga cara dari menu Anak. Cara pertama yang paling mudah."),
                GuideBlock.Steps(listOf(ADD_CHILD, INVITE_EMAIL, UPLOAD_LIST)),
            )
        } else {
            listOf(GuideBlock.Steps(listOf(ADD_CHILD)))
        }

    private val ADD_CHILD =
        GuideItem(
            "Di menu Anak, tekan Tambah anak, lalu isi nama dan jenjang anak. Anak tidak perlu email atau nomor. " +
                "Setelah disimpan, Gotest menampilkan kode keluarga, nama, dan PIN anak. PIN tampil sekali, jadi " +
                "salin atau kirim lewat WhatsApp ke anak. Bila lupa, tekan Atur ulang PIN.",
            lead = "Tambah anak.",
        )

    private val INVITE_EMAIL =
        GuideItem(
            "Untuk anak yang sudah punya akun Gotest. Masukkan emailnya, lalu kirim tautan undangannya. Tautan " +
                "berlaku sekali pakai selama 7 hari.",
            lead = "Undang lewat email.",
        )

    private val UPLOAD_LIST =
        GuideItem(
            "Unggah file Excel atau CSV berisi nama dan email anak, lalu unduh daftar tautan undangannya. Setiap " +
                "baris perlu email. Anak tanpa email ditambahkan lewat Tambah anak.",
            lead = "Unggah daftar.",
        )
}
