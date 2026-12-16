package com.gotest.app.navigation

import kotlinx.serialization.Serializable

// Type-safe navigation keys for every destination found in the design audit (Phase 1).

// Auth
@Serializable data object OnboardingDestination

/**
 * Masuk and Daftar. [gateType] is set while a guest is in the Mitra gate (Akun step): the step ribbon shows with
 * [gateLabel] (the kind's label, as `GET /daftar-mitra/pilihan` names it), and the account goes on to
 * [MitraGateDetailsDestination] instead of Beranda.
 */
@Serializable data class LoginDestination(
    val gateType: String? = null,
    val gateLabel: String = "",
)

@Serializable data class RegisterDestination(
    val gateType: String? = null,
    val gateLabel: String = "",
    /** Opens on the "Lembaga & Orang Tua" tab (Daftar from that tab on Masuk, T-061). */
    val partner: Boolean = false,
)

@Serializable data object ForgotPasswordDestination

/** "Buat kata sandi baru" from the reset email link (T-018). */
@Serializable data class ResetPasswordDestination(
    val token: String,
    val email: String? = null,
)

/**
 * "Satu langkah lagi" for a new number after its WhatsApp code (T-018), or for a new Google account
 * ([viaGoogle], T-026 A2a): [phoneDisplay] is then the Google email and [name] the name Google gave.
 */
@Serializable data class PhoneRegisterDestination(
    val phoneDisplay: String,
    val viaGoogle: Boolean = false,
    val name: String = "",
    val gateType: String? = null,
    val gateLabel: String = "",
)

/** Masuk Anak: family code, name, PIN (T-018). */
@Serializable data object ChildLoginDestination

/** "Menunggu persetujuan orang tua" for an under-age account (Aturan 2.15). */
@Serializable data object GuardianConsentDestination

/** "Menunggu verifikasi email" for an account made while its sign-up code could not be sent (DEC-154). */
@Serializable data object EmailVerificationDestination

// Top-level tabs

@Serializable data object HomeDestination

@Serializable data object StudyPackageDestination

@Serializable data object HistoryDestination

@Serializable data object LeaderboardDestination

@Serializable data object ProfileDestination

// Home
@Serializable data object SearchDestination

@Serializable data object NotificationDestination

/** A promo opened from Beranda's banner (e.g. "Semangat Merdeka"). */
@Serializable data class PromoDestination(
    val promoId: String,
)

// Study packages ("Paket")
@Serializable data class PackageListDestination(
    val categoryId: String? = null,
)

@Serializable data class SubjectListDestination(
    val categoryId: String,
)

@Serializable data class TopicListDestination(
    val subjectId: String,
)

@Serializable data class PracticeDetailDestination(
    val packageId: String,
)

@Serializable data class TryoutDetailDestination(
    val packageId: String,
)

@Serializable data object SavedPackagesDestination

// Exam ("Ujian")
@Serializable data class ExamDestination(
    val packageId: String,
)

@Serializable data class ExamResultDestination(
    val attemptId: String,
)

@Serializable data class DiscussionDestination(
    val attemptId: String,
    val questionNumber: Int = 1,
)

@Serializable data class DiscussionSummaryDestination(
    val attemptId: String,
)

// History
@Serializable data class HistoryDetailDestination(
    val attemptId: String,
)

// Leaderboard
@Serializable data class PackageLeaderboardDestination(
    val packageId: String,
    /** A Latihan package's board (`GET /leaderboard/latihan/{id}`); otherwise a Try Out's. */
    val practice: Boolean = false,
)

// Account
@Serializable data object EditProfileDestination

@Serializable data object ChangePasswordDestination

/**
 * Hapus Akun. [awaitingConsent]: opened from a waiting page (parental approval, or email verification), where the
 * server refuses /akun with 403 but still allows DELETE /profil (API-K6 = B, DEC-154), so the child-account check
 * is skipped.
 */
@Serializable data class DeleteAccountDestination(
    val awaitingConsent: Boolean = false,
)

/** "Nomor WhatsApp" on Profil (DEC-123). */
@Serializable data object AccountPhoneDestination

/** "Sesi Aktif" on Profil (DEC-102). */
@Serializable data object ActiveSessionsDestination

@Serializable data object SettingsDestination

@Serializable data object MainLevelDestination

@Serializable data object PersonalDataDestination

@Serializable data object DownloadAccountDataDestination

@Serializable data object SubscriptionDestination

@Serializable data object HelpDestination

@Serializable data class HelpTopicDestination(
    val topicId: String,
)

// Upgrade
@Serializable data object UpgradePlanDestination

/** [promoId] applies a promo's discount (e.g. from [PromoDestination]). */
@Serializable data class CheckoutDestination(
    val planId: String,
    val promoId: String? = null,
)

@Serializable data class PaymentPendingDestination(
    val orderId: String,
)

@Serializable data class PaymentSuccessDestination(
    val orderId: String,
)

// AI assistant
@Serializable data object AssistantDestination

// Main Bareng (multiplayer)

/**
 * Main Bareng of one space (web MainBareng/Index): [space] is the Mitra code, or null for Gotest.id. [action] is
 * the web's `aksi` (`gabung`, `buat`, `lanjut`); [joinCode] fills "Gabung dengan kode" from a
 * `gotest.id/main-bareng?kode=…` link (T-018). Every step of a game lives on this one screen, like the web page.
 */
@Serializable data class MultiplayerDestination(
    val space: String? = null,
    val action: String? = null,
    val joinCode: String? = null,
)

// Latihan (T-026 A2c, API module C): a category, its subtest, the runner, and the pembahasan.
@Serializable data class PracticeCategoryDestination(
    val categoryId: Long,
)

@Serializable data class PracticeSubjectDestination(
    val categoryId: Long,
    val subjectId: Long,
)

/** [packageName] is shown in the runner's head; the attempt itself does not carry it. */
@Serializable data class PracticeRunnerDestination(
    val attemptId: Long,
    val packageName: String = "",
)

@Serializable data class PracticeResultDestination(
    val attemptId: Long,
    val packageName: String = "",
)

// Try Out (T-026 A2c, API module D): a category, a session, the runner, and the result.
@Serializable data class TryoutCategoryDestination(
    val categoryId: Long,
)

@Serializable data class TryoutSessionDestination(
    val sessionId: Long,
)

/** [packageName] is shown in the runner's head; the attempt itself does not carry it. */
@Serializable data class TryoutRunnerDestination(
    val attemptId: Long,
    val packageName: String = "",
)

@Serializable data class TryoutResultDestination(
    val attemptId: Long,
)

// Ruang Mitra and Ujian for students (T-026 A2b, API module G).
@Serializable data class RuangDestination(
    val code: String,
)

@Serializable data class UjianListDestination(
    val code: String,
)

@Serializable data class UjianDetailDestination(
    val code: String,
    val scheduleId: Long,
)

/** [quiz]: a Rencana Belajar quiz, which runs on the Ujian engine at its own address (T-031). */
@Serializable data class UjianWorkDestination(
    val code: String,
    val attemptId: Long,
    val quiz: Boolean = false,
)

@Serializable data class UjianResultDestination(
    val code: String,
    val attemptId: Long,
    val quiz: Boolean = false,
)

/** The child's Rencana Belajar in a Mitra space (web: Ruang/Plan, T-031). */
@Serializable data class RencanaDestination(
    val code: String,
)

/** "Gabung ke kelas": type a class or event code. */
@Serializable data object JoinWithCodeDestination

/** The page of one class or event code (web `/gabung/{code}`). */
@Serializable data class JoinCodeDestination(
    val code: String,
)

/** An invitation link (web `/undangan/{token}`). */
@Serializable data class InvitationDestination(
    val token: String,
)

/*
 * The portal pages below carry `closed`: the pages of `pages` in `GET /akun` the Mitra does not have, as
 * `PortalPages.closedFlags` (0 = all open), so each screen leaves them out like the web.
 */

/** Gerbang Mitra, langkah Jenis (web /daftar-mitra): who will use Gotest. */
@Serializable data object MitraGateTypesDestination

/** Gerbang Mitra, langkah Data dan paket for the signed-in account; [guest] counts the Akun step. */
@Serializable data class MitraGateDetailsDestination(
    val type: String,
    val guest: Boolean = false,
)

/** Gerbang Mitra, langkah Tambah anak of a new Mitra Keluarga ([code]); [guest] counts the Akun step. */
@Serializable data class MitraGateChildrenDestination(
    val code: String,
    val guest: Boolean = false,
)

/** Hubungi tim Gotest for a kind registered through the team; [teamWhatsapp] is the team's `62…` number. */
@Serializable data class MitraGateContactDestination(
    val type: String,
    val teamWhatsapp: String? = null,
)

/** Beranda of the Mitra portal for a pengelola or pengajar (web Mitra/Dashboard, T-058). */
@Serializable data class MitraPortalDestination(
    val code: String,
)

/** Siswa/Anak of the portal (web Mitra/Students, T-058 A4-2a); [family] words it for a Mitra Keluarga. */
@Serializable data class MitraStudentsDestination(
    val code: String,
    val family: Boolean = false,
    val closed: Int = 0,
)

/** Pengajar of the portal (web Mitra/Teachers). */
@Serializable data class MitraTeachersDestination(
    val code: String,
    val family: Boolean = false,
    val closed: Int = 0,
)

/** Kelas of the portal (web Mitra/Classes/Index). */
@Serializable data class MitraClassesDestination(
    val code: String,
    val family: Boolean = false,
    val closed: Int = 0,
)

/** One class of the portal (web Mitra/Classes/Show). */
@Serializable data class MitraClassDestination(
    val code: String,
    val classId: Long,
    val family: Boolean = false,
    val closed: Int = 0,
)

/** Progres Siswa or Anak (web Mitra/Progress/Index); [manager] words the empty page for a pengajar. */
@Serializable data class MitraProgressDestination(
    val code: String,
    val family: Boolean = false,
    val manager: Boolean = true,
    val closed: Int = 0,
)

/** Catatan Aktivitas of the portal, the pengelola's (web Mitra/Activity). */
@Serializable data class MitraActivityDestination(
    val code: String,
    val family: Boolean = false,
    val closed: Int = 0,
)

/** Pengaturan of the portal, the pengelola's (web Mitra/Settings). */
@Serializable data class MitraSettingsDestination(
    val code: String,
    val family: Boolean = false,
    val closed: Int = 0,
)

/**
 * Panduan of the portal (web Mitra/Guide), scrolled to [anchor] (`bank-soal`) when given; [manager] for the pages its
 * links open in the app.
 */
@Serializable data class MitraGuideDestination(
    val code: String,
    val family: Boolean = false,
    val anchor: String? = null,
    val manager: Boolean = true,
    val closed: Int = 0,
)

/** Rencana Belajar of the portal (web Mitra/Plans/Index, T-058 A4-5); [manager] words the plan form for a pengajar. */
@Serializable data class MitraPlansDestination(
    val code: String,
    val family: Boolean = false,
    val manager: Boolean = true,
    val closed: Int = 0,
    /** Opens "Mulai cepat" of a keluarga at once (T-071 D7), for [studentId] when not 0. */
    val create: Boolean = false,
    val studentId: Long = 0,
)

/**
 * One plan of the portal (web Mitra/Plans/Show): [notice] is the server's sentence after Buat Rencana or Salin, and
 * [taskForm] the filled-in task form of a suggestion (StudyTaskForm.toArgument), opened once loaded.
 */
@Serializable data class MitraPlanDestination(
    val code: String,
    val planId: Long,
    val family: Boolean = false,
    val manager: Boolean = true,
    val notice: String? = null,
    val taskForm: String? = null,
    val closed: Int = 0,
)

/** The quiz of a plan task (web Mitra/Exams/Edit in quiz mode, read here; written on gotest.id). */
@Serializable data class MitraPlanQuizDestination(
    val code: String,
    val planId: Long,
    val taskId: Long,
    val family: Boolean = false,
)

/** Pratinjau of a quiz (web Mitra/Exams/Preview in quiz mode). */
@Serializable data class MitraPlanQuizPreviewDestination(
    val code: String,
    val planId: Long,
    val taskId: Long,
    val family: Boolean = false,
)

/** Perkembangan of one student (web Mitra/Students/Progress, T-058 A4-2b); [planId] is `?rencana=`. */
@Serializable data class MitraStudentProgressDestination(
    val code: String,
    val studentId: Long,
    val family: Boolean = false,
    val planId: Long? = null,
    val closed: Int = 0,
)

/**
 * Try Out sekolah of the portal (web Mitra/Sessions/Index, T-058 A4-3); [manager] words the form for a pengajar, and
 * [schedule] opens Jadwalkan Try Out with that package (web `?jadwalkan=`, from Temukan Soal).
 */
@Serializable data class MitraSessionsDestination(
    val code: String,
    val family: Boolean = false,
    val manager: Boolean = true,
    val schedule: Long? = null,
    val closed: Int = 0,
)

/** One Try Out sekolah (web Mitra/Sessions/Show). */
@Serializable data class MitraSessionDestination(
    val code: String,
    val sessionId: Long,
    val family: Boolean = false,
    val closed: Int = 0,
)

/** Latihan sekolah (web Mitra/Practice/Index); [copyFrom] opens Buat Salinan of that Latihan (web `?salin=`). */
@Serializable data class MitraPracticeDestination(
    val code: String,
    val family: Boolean = false,
    val manager: Boolean = true,
    val copyFrom: Long? = null,
    val closed: Int = 0,
    /** Opens "Beri Latihan" of a keluarga at once (T-071 D3), on [subject] (its name) when Gotest has it. */
    val create: Boolean = false,
    val subject: String? = null,
)

/**
 * "Hasil Latihan" of one attempt of a child, opened from Riwayat on Perkembangan (T-071 D2). What the row already
 * knows comes along, since the server has no page for one attempt yet.
 */
@Serializable data class MitraAttemptDestination(
    val code: String,
    val studentName: String,
    val title: String,
    val submittedAt: String? = null,
    val correct: Int = 0,
    val total: Int = 0,
    val score: Double = 0.0,
    /** -1 when the server did not send it: a route has no nullable number. */
    val wrong: Int = -1,
    val empty: Int = -1,
    val durationSeconds: Long = 0,
    val subjectName: String? = null,
    val topicName: String? = null,
    val manager: Boolean = true,
    val closed: Int = 0,
)

/** "Tinjau Latihan" of a keluarga (T-071 D4): the Bank Soal [questions] (ids, comma separated) as one new Latihan. */
@Serializable data class MitraPracticeReviewDestination(
    val code: String,
    val questions: String,
    val manager: Boolean = true,
    val closed: Int = 0,
)

/** One Latihan sekolah (web Mitra/Practice/Show). */
@Serializable data class MitraPracticePackageDestination(
    val code: String,
    val packageId: Long,
    val family: Boolean = false,
    val manager: Boolean = true,
    val closed: Int = 0,
)

/** Temukan Soal of the portal (web Mitra/Discover/Index). */
@Serializable data class MitraDiscoverDestination(
    val code: String,
    val family: Boolean = false,
    val manager: Boolean = true,
    val closed: Int = 0,
)

/** One package of Temukan Soal on its own page, for a keluarga (T-071 D6). */
@Serializable data class MitraDiscoverPackageDestination(
    val code: String,
    val packageId: Long,
    val manager: Boolean = true,
    val closed: Int = 0,
)

/** Ujian of the portal (web Mitra/Exams/Index, T-058 A4-4a); [manager] words the schedule form for a pengajar. */
@Serializable data class MitraExamsDestination(
    val code: String,
    val family: Boolean = false,
    val manager: Boolean = true,
    val closed: Int = 0,
)

/** One Ujian paper (web Mitra/Exams/Edit, without its question editor). */
@Serializable data class MitraExamDestination(
    val code: String,
    val paperId: Long,
    val family: Boolean = false,
    val manager: Boolean = true,
    val closed: Int = 0,
)

/**
 * Tambah Soal ([questionId] 0, in the passage [groupId] when not 0) or Ubah Soal of the paper [paperId] (web
 * ExamQuestionForm, T-058 A4-4b). A quiz's paper names its plan and task ([planId], [taskId]) so the editor reads it
 * from the quiz page; an Ujian paper leaves them 0.
 */
@Serializable data class MitraPaperQuestionDestination(
    val code: String,
    val paperId: Long,
    val family: Boolean = false,
    val questionId: Long = 0,
    val groupId: Long = 0,
    val planId: Long = 0,
    val taskId: Long = 0,
)

/** Tambah Naratif ([groupId] 0) or Ubah Naratif of a paper or quiz (web ExamGroupForm). */
@Serializable data class MitraPaperGroupDestination(
    val code: String,
    val paperId: Long,
    val family: Boolean = false,
    val groupId: Long = 0,
    val planId: Long = 0,
    val taskId: Long = 0,
)

/** Perbaiki kunci of soal [number] of a worked paper or quiz (web ExamKeyForm). */
@Serializable data class MitraPaperKeyDestination(
    val code: String,
    val paperId: Long,
    val questionId: Long,
    val number: Int,
    val family: Boolean = false,
    val planId: Long = 0,
    val taskId: Long = 0,
)

/** Pratinjau of an Ujian paper (web Mitra/Exams/Preview). */
@Serializable data class MitraExamPreviewDestination(
    val code: String,
    val paperId: Long,
)

/** The Rekap of one Ujian schedule (web Mitra/Exams/Recap). */
@Serializable data class MitraExamRecapDestination(
    val code: String,
    val paperId: Long,
    val scheduleId: Long,
    val family: Boolean = false,
)

/** One student's answers in an Ujian schedule (web Mitra/Exams/StudentAnswers). */
@Serializable data class MitraExamAnswersDestination(
    val code: String,
    val paperId: Long,
    val scheduleId: Long,
    val attemptId: Long,
    val family: Boolean = false,
)

/** Bank Soal Mitra (web Mitra/Bank/Index, T-059); [manager] words the read-only line after the plan ended. */
@Serializable data class MitraBankDestination(
    val code: String,
    val family: Boolean = false,
    val manager: Boolean = true,
    val closed: Int = 0,
)

/**
 * Tulis Soal ([questionId] 0) or one question of the Bank Soal (web Mitra/Bank/Edit); "Tulis soal baru" of the builder
 * names its draft and section ([packageId], [section]).
 */
@Serializable data class MitraBankQuestionDestination(
    val code: String,
    val family: Boolean = false,
    val manager: Boolean = true,
    val questionId: Long = 0,
    val packageId: Long = 0,
    val section: Int = 0,
)

/** Naratif of the Bank Soal (web Mitra/Bank/Passages); [pick] picks one for the question editor. */
@Serializable data class MitraBankPassagesDestination(
    val code: String,
    val manager: Boolean = true,
    val pick: Boolean = false,
)

/** Kategori & Topik of the Bank Soal (web Mitra/Bank/Topics). */
@Serializable data class MitraBankTopicsDestination(
    val code: String,
    val manager: Boolean = true,
)

/** Ambil dari Ujian (web Mitra/Bank/FromExam). */
@Serializable data class MitraBankFromExamDestination(
    val code: String,
)

/**
 * Buat dengan AI of the Bank Soal ([paperId] 0) or of an Ujian paper or quiz (web AiGeneratePanel); [generation] opens
 * that generation (a Pemberitahuan), 0 the form.
 */
@Serializable data class MitraAiDestination(
    val code: String,
    val family: Boolean = false,
    val paperId: Long = 0,
    val generation: Long = 0,
    /** Lanjutkan from the Riwayat (T-069): the quick [generation] goes on with its next groups once opened. */
    val resume: Boolean = false,
    /** A pengelola: "Pakai kunci sendiri" opens the Mitra's Kunci AI. */
    val manager: Boolean = false,
)

/**
 * Riwayat Buat dengan AI of the Bank Soal Mitra ([paperId] 0) or of one Ujian paper or quiz (Ardy, 9 Desember 2026).
 */
@Serializable data class MitraAiHistoryDestination(
    val code: String,
    val family: Boolean = false,
    val paperId: Long = 0,
)

/** Kunci AI (Ardy, 12 Desember 2026): the account's own keys with an empty [code], else the Mitra's (pengelola). */
@Serializable data class AiKeyDestination(
    val code: String = "",
)

/** Pemberitahuan: Buat di latar belakang finished or stopped (keputusan Ardy 9 Desember 2026). */
@Serializable data object NoticesDestination

/**
 * Pilih soal from the Bank Soal (web QuestionPicker): for the builder ([whole] for a Try Out, [exclude] the ids in the
 * package), or "Ambil dari Bank Soal" into the paper [paperId].
 */
@Serializable data class MitraBankPickDestination(
    val code: String,
    val paperId: Long = 0,
    val whole: Boolean = false,
    val exclude: String = "",
)

/**
 * Susun paket (web Mitra/Packages/Build): a new Latihan or Try Out ([tryout], with [questions] chosen in the Bank
 * Soal), a draft [packageId] ([atQuestions] opens at the Soal step), or a copy of [copyOf].
 */
@Serializable data class MitraPackageBuildDestination(
    val code: String,
    val family: Boolean = false,
    val manager: Boolean = true,
    val packageId: Long = 0,
    val tryout: Boolean = false,
    val questions: String = "",
    val atQuestions: Boolean = false,
    val copyOf: Long = 0,
    val closed: Int = 0,
)

/** Bagikan ke Komunitas and Tarik dari Komunitas of a package (web CommunityShare). */
@Serializable data class MitraCommunityDestination(
    val code: String,
    val packageId: Long,
    val live: Boolean = false,
    val canShare: Boolean = true,
    val canWithdraw: Boolean = false,
)

/** Statistik pembuat of a package (web CreatorStats); a Latihan reads it from its page ([fromPractice]). */
@Serializable data class MitraPackageStatsDestination(
    val code: String,
    val packageId: Long,
    val fromPractice: Boolean = false,
    val name: String = "",
)
