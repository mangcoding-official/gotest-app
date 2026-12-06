package com.gotest.app.feature.mitra

import com.gotest.app.core.network.ApiError
import com.gotest.app.core.network.NetworkModule
import com.gotest.app.feature.mitra.data.ApiMitraChildrenRepository
import com.gotest.app.feature.mitra.data.ApiMitraStaffRepository
import com.gotest.app.feature.mitra.data.ApiMitraStudentsRepository
import com.gotest.app.feature.mitra.data.fileNameOf
import com.gotest.app.feature.mitra.domain.ChildForm
import com.gotest.app.feature.mitra.domain.ClassForm
import com.gotest.app.feature.mitra.domain.JoinCodeForm
import com.gotest.app.feature.mitra.domain.PortalInvitation
import com.gotest.app.feature.mitra.domain.RosterRow
import com.gotest.app.feature.mitra.domain.RosterUpload
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

/**
 * The people pages of the portal (API H2, H3, T-058 A4-2a) as StudentPortal::students, TeacherPortal::page, and
 * ClassPortal::index and show build them, with the app's Json; and the writes the app sends.
 */
class ApiMitraPeopleTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()
    private lateinit var retrofit: Retrofit

    @Before
    fun setUp() {
        server.start()
        retrofit =
            NetworkModule
                .provideRetrofit(OkHttpClient(), json)
                .newBuilder()
                .baseUrl(server.url("/"))
                .build()
    }

    @After
    fun tearDown() = server.close()

    private fun reply(
        code: Int,
        body: String,
        disposition: String? = null,
    ) = server.enqueue(
        MockResponse
            .Builder()
            .code(code)
            .body(body)
            .apply { disposition?.let { addHeader("Content-Disposition", it) } }
            .build(),
    )

    private fun students() = ApiMitraStudentsRepository(retrofit, json)

    @Test
    fun studentsPageReadsSeatsPremiumInvitationsCodesAndChildren() =
        runTest {
            reply(200, STUDENTS)
            val page = students().students("SMANUS").getOrThrow()

            assertEquals("/api/v1/mitra/SMANUS/siswa", server.takeRequest().url.encodedPath)
            assertTrue(page.canManageStudents)
            assertTrue(page.inviteByPhone)
            assertEquals(100, page.seats?.limit)
            assertEquals(110, page.seats?.entryLimit)
            assertFalse(page.full)
            assertEquals(3, page.premium?.seats)
            assertEquals(2, page.premium?.left)
            assertEquals(2, page.replacements.limit)
            val student = page.students.first()
            assertEquals(11L, student.id)
            assertEquals(511L, student.userId)
            assertTrue(student.premium)
            val child = page.students[1]
            assertTrue(child.managed)
            assertEquals("smp", child.educationLevel)
            assertEquals("2027-04-20", child.examDate)
            assertEquals(PortalInvitation.DELIVERY_FAILED, page.invitations.single().delivery)
            assertEquals(40, page.joinCodes.single().quota)
            assertTrue(page.joinCodes.single().open)
            assertEquals(9L, page.removedChildren.single().memberId)
            assertEquals("PRT482", page.familyCode)
        }

    @Test
    fun aFamilyTeacherSeesOnlyChildrenWithoutSeatsOrCodes() =
        runTest {
            reply(200, FAMILY_TEACHER)
            val page = students().students("KELPRA").getOrThrow()

            assertFalse(page.canManageStudents)
            assertNull(page.seats)
            assertNull(page.premium)
            assertTrue(page.canAddChild)
            assertFalse(page.rosterClasses)
            assertTrue(page.joinCodes.isEmpty())
        }

    @Test
    fun inviteSendsEmailAndNameAndReadsTheLink() =
        runTest {
            reply(
                201,
                """{"message":null,"invitationLink":{"email":"0812","url":"https://gotest.id/u/x",
                    "expiresDays":7,"whatsapp":true}}""",
            )
            val link = students().inviteStudent("SMANUS", " Bagas ", "0812").getOrThrow().invitationLink

            val request = server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/siswa/undang", request.url.encodedPath)
            assertEquals("""{"email":"0812","name":"Bagas"}""", request.body?.utf8())
            assertTrue(link.whatsapp)
            assertFalse(link.refreshed)
        }

    @Test
    fun aFullPlanIs422WithTheWebSentenceUnderEmail() =
        runTest {
            reply(422, """{"message":"Kursi penuh.","code":"validation","errors":{"email":["Kursi penuh."]}}""")
            val error = students().inviteStudent("SMANUS", "", "a@b.id").exceptionOrNull() as ApiError

            assertEquals(422, error.status)
            assertEquals("Kursi penuh.", error.fieldError("email"))
        }

    @Test
    fun joinCodeSendsWibDateAndOptionalQuota() =
        runTest {
            reply(
                201,
                """{"message":null,"joinCodeLink":{"label":"OSIS","url":"https://gotest.id/gabung/AB12",
                    "code":"AB12"}}""",
            )
            val link =
                students()
                    .createJoinCode(
                        "SMANUS",
                        JoinCodeForm("OSIS", "", "2026-12-31"),
                    ).getOrThrow()
                    .joinCodeLink

            assertEquals("""{"label":"OSIS","expires_on":"2026-12-31"}""", server.takeRequest().body?.utf8())
            assertEquals("AB12", link.code)
        }

    @Test
    fun rosterPreviewIsMultipartAndReadsRows() =
        runTest {
            reply(200, ROSTER_PREVIEW)
            val upload = RosterUpload("nama,email\n".toByteArray(), "daftar.csv", "text/csv")
            val preview = students().previewRoster("SMANUS", upload, "smp").getOrThrow().rosterPreview

            val request = server.takeRequest()
            assertTrue(request.headers["Content-Type"].orEmpty().startsWith("multipart/form-data"))
            val body = request.body?.utf8().orEmpty()
            assertTrue(body.contains("filename=\"daftar.csv\""))
            assertTrue(body.contains("name=\"education_level\""))
            assertEquals("tok", preview.token)
            assertEquals("XI IPA 1", preview.rows.first().className)
            assertEquals(1, preview.seatsShort)
            // 2 seat rows but 1 seat left, plus 1 into a class.
            assertEquals(2, preview.acting)
            assertTrue(preview.rows.first().goes)
            assertFalse(preview.rows.last().goes)
            assertEquals(RosterRow.OK, preview.rows.first().status)
        }

    @Test
    fun rosterResultAndThePinFileTakenWithTheToken() =
        runTest {
            reply(200, ROSTER_RESULT)
            reply(200, "xlsx-bytes", disposition = "attachment; filename=pin-akun-anak-SMANUS.xlsx")
            val result = students().confirmRoster("SMANUS", "tok").getOrThrow().rosterResult
            val file = students().rosterLogins("SMANUS", "tok").getOrThrow()

            assertEquals(2, result.created)
            assertEquals("Kursi penuh.", result.skippedReasons.single().reason)
            assertEquals("/api/v1/mitra/SMANUS/siswa/unggah/tok", server.takeRequest().url.encodedPath)
            assertEquals("/api/v1/mitra/SMANUS/siswa/unggah/tok/akun-anak", server.takeRequest().url.encodedPath)
            assertEquals("pin-akun-anak-SMANUS.xlsx", file.fileName)
        }

    @Test
    fun aPinFileTakenTwiceIs404() =
        runTest {
            reply(404, """{"message":"Data tidak ditemukan.","code":"not_found"}""")
            val error = students().rosterLogins("SMANUS", "tok").exceptionOrNull() as ApiError

            assertEquals(404, error.status)
            assertEquals("Data tidak ditemukan.", error.message)
        }

    @Test
    fun childAccountsSendTheFourFieldsAndReadThePinOnce() =
        runTest {
            reply(
                201,
                """{"message":null,"childLogin":{"name":"Budi","familyCode":"PRT482","pin":"123456",
                    "loginUrl":"https://gotest.id/masuk-anak"}}""",
            )
            reply(200, """{"message":"Data anak dihapus dan kursinya kembali."}""")
            reply(200, """{"profil":{}}""", disposition = "attachment; filename=\"data-anak-budi-2026-12-06.json\"")
            val children = ApiMitraChildrenRepository(retrofit, json)

            val login = children.addChild("KELPRA", ChildForm(" Budi ", "smp", "", "")).getOrThrow().childLogin
            val deleted = children.deleteChild("KELPRA", 7, "budi").getOrThrow()
            val file = children.downloadChild("KELPRA", 7).getOrThrow()

            assertEquals("""{"name":"Budi","education_level":"smp"}""", server.takeRequest().body?.utf8())
            val delete = server.takeRequest()
            assertEquals("DELETE", delete.method)
            assertEquals("""{"confirmation":"budi"}""", delete.body?.utf8())
            assertEquals("123456", login.pin)
            assertTrue(login.message().contains("PIN: 123456"))
            assertEquals("Data anak dihapus dan kursinya kembali.", deleted.message)
            assertEquals("data-anak-budi-2026-12-06.json", file.fileName)
        }

    @Test
    fun teachersPageAndAccount() =
        runTest {
            reply(200, TEACHERS)
            reply(201, """{"message":null,"id":91}""")
            val staff = ApiMitraStaffRepository(retrofit, json)

            val page = staff.teachers("SMANUS").getOrThrow()
            val created =
                staff
                    .createTeacher(
                        "SMANUS",
                        com.gotest.app.feature.mitra.domain
                            .TeacherAccountForm("Ratna", "r@s.id", "rahasia1", "rahasia1"),
                    ).getOrThrow()

            assertEquals(5, page.teachers.limit)
            assertFalse(page.full)
            assertEquals(2, page.members.single().classesCount)
            assertEquals(91L, created.id)
            server.takeRequest()
            assertEquals(
                """{"name":"Ratna","email":"r@s.id","password":"rahasia1","password_confirmation":"rahasia1"}""",
                server.takeRequest().body?.utf8(),
            )
        }

    @Test
    fun classesListDetailMembersAndCode() =
        runTest {
            reply(200, CLASSES)
            reply(200, CLASS)
            reply(200, """{"message":null}""")
            reply(201, """{"message":null,"id":64}""")
            val staff = ApiMitraStaffRepository(retrofit, json)

            val list = staff.classes("SMANUS").getOrThrow()
            val detail = staff.classPage("SMANUS", 61).getOrThrow()
            staff.syncMembers("SMANUS", 61, listOf(501L), emptyList()).getOrThrow()
            val created = staff.createClass("SMANUS", ClassForm("XII IPA 2", "", "")).getOrThrow()

            assertEquals(listOf("Ibu Ratna"), list.classes.single().teachers)
            assertEquals(listOf(501L, 502L), detail.organizationClass.studentIds)
            assertEquals("XIPA1K", detail.classCode?.code)
            assertTrue(detail.students.first().premium)
            server.takeRequest()
            assertEquals("/api/v1/mitra/SMANUS/kelas/61", server.takeRequest().url.encodedPath)
            assertEquals("""{"students":[501],"teachers":[]}""", server.takeRequest().body?.utf8())
            assertEquals(
                """{"name":"XII IPA 2","grade_level":"","academic_year":""}""",
                server.takeRequest().body?.utf8(),
            )
            assertEquals(64L, created.id)
        }

    @Test
    fun anEmptiedGradeAndYearAreSentSoTheServerClearsThem() =
        runTest {
            reply(200, """{"message":null}""")
            ApiMitraStaffRepository(
                retrofit,
                json,
            ).updateClass("SMANUS", 61, ClassForm(" XI IPA 1 ", " ", "")).getOrThrow()

            val request = server.takeRequest()
            assertEquals("PUT", request.method)
            assertEquals("""{"name":"XI IPA 1","grade_level":"","academic_year":""}""", request.body?.utf8())
        }

    @Test
    fun aKeluargaClassHasNoCode() =
        runTest {
            reply(200, CLASS.replace(CLASS_CODE, "null"))
            assertNull(ApiMitraStaffRepository(retrofit, json).classPage("KELPRA", 61).getOrThrow().classCode)
        }

    @Test
    fun contentDispositionNames() {
        assertEquals("a.json", fileNameOf("attachment; filename=\"a.json\""))
        assertEquals("b.csv", fileNameOf("attachment; filename=b.csv"))
        assertNull(fileNameOf("attachment"))
        assertNull(fileNameOf(null))
    }

    private companion object {
        const val STUDENTS = """
            {"organization":{"name":"SMA Nusantara","code":"SMANUS"},"canManageStudents":true,"inviteByPhone":true,
             "seats":{"used":5,"pending":2,"limit":100,"unlimited":false,"planSeats":100,"extraSeats":0,"tolerance":10,
                      "entryLimit":110},
             "seatPanel":{"plan_seats":100,"extra_seats":0,"limit":100,"entry_limit":110,"active":5,"pending":2,
                          "state":"normal","message":null,"rejected_7d":0,"can_buy_seats":true,"pending_order":null,
                          "premium":{"seats":3,"used":1,"can_buy":true,"minimum":5},"plan_name":"Paket Sekolah 100",
                          "ends_at":"2027-06-30T00:00:00+07:00"},
             "canAddChild":false,"rosterClasses":true,"rosterChildren":false,"familyCode":"PRT482",
             "childLoginUrl":"https://gotest.id/masuk-anak","replacements":{"used":1,"limit":2},
             "removedChildren":[{"memberId":9,"name":"Rafi","removedAt":"2026-10-01T10:00:00+07:00","canDownload":true,
                                 "canDelete":true}],
             "students":[
               {"id":11,"userId":511,"name":"Alya","email":"alya@mail.com","joinedAt":"2026-11-01T08:00:00+07:00",
                "canOpenProgress":true,"managed":false,"educationLevel":null,"examTarget":null,"examDate":null,"premium":true},
               {"id":12,"userId":512,"name":"Budi","email":null,"joinedAt":"2026-11-02T08:00:00+07:00",
                "canOpenProgress":true,"managed":true,"educationLevel":"smp","examTarget":"TKA SMP","examDate":"2027-04-20",
                "premium":false}],
             "joinCodes":[{"id":31,"label":"OSIS","code":"OSIS26","url":"https://gotest.id/gabung/OSIS26","quota":40,
                           "used":12,"expiresAt":"2026-12-15T16:59:59+00:00","open":true}],
             "invitations":[{"id":71,"name":null,"email":"0813 1111 2222","expiresAt":"2026-12-12T10:00:00+07:00",
                             "expired":false,"delivery":"failed"}]}
        """

        const val FAMILY_TEACHER = """
            {"organization":{"name":"Keluarga Pratama","code":"KELPRA"},"canManageStudents":false,"inviteByPhone":false,
             "seats":null,"seatPanel":null,"canAddChild":true,"rosterClasses":false,"rosterChildren":false,
             "familyCode":"PRT482","childLoginUrl":"https://gotest.id/masuk-anak","replacements":{"used":0,"limit":2},
             "removedChildren":[],"students":[],"joinCodes":[],"invitations":[]}
        """

        const val ROSTER_PREVIEW = """
            {"message":null,"rosterPreview":{"token":"tok","seatsLeft":1,"seatsShort":1,"rows":[
              {"row":2,"name":"Gilang","email":"gilang@mail.com","class":"XI IPA 1","status":"ok"},
              {"row":3,"name":"Hana","email":"hana@mail.com","class":"XI IPA 1","status":"seats_full"},
              {"row":4,"name":"Indra","email":"indra@mail.com","class":"XI IPS 2","status":"member_to_class"},
              {"row":5,"name":"Joko","email":"","class":null,"status":"ok"},
              {"row":6,"name":"","email":"x@","class":null,"status":"invalid"}]}}
        """

        const val ROSTER_RESULT = """
            {"message":null,"rosterResult":{"created":2,"skipped":1,"skippedReasons":[{"reason":"Kursi penuh.","count":1}],
             "childError":false,"toClass":0,"children":3,
             "downloadUrl":"https://gotest.id/api/v1/mitra/SMANUS/siswa/unggah/tok/tautan",
             "childLoginUrl":"https://gotest.id/api/v1/mitra/SMANUS/siswa/unggah/tok/akun-anak"}}
        """

        const val TEACHERS = """
            {"inviteByPhone":false,"organization":{"name":"SMA Nusantara","code":"SMANUS"},
             "teachers":{"used":3,"pending":1,"limit":5},
             "members":[{"id":51,"name":"Ibu Ratna","email":"ratna@s.id","joinedAt":"2026-08-01T08:00:00+07:00",
                         "classesCount":2}],
             "invitations":[]}
        """

        const val CLASSES = """
            {"organization":{"name":"SMA Nusantara","code":"SMANUS"},"canManage":true,
             "classes":[{"id":61,"name":"XI IPA 1","gradeLevel":"XI","academicYear":"2026/2027","studentsCount":32,
                         "teachers":["Ibu Ratna"]}]}
        """

        const val CLASS_CODE =
            """{"code":"XIPA1K","url":"https://gotest.id/gabung/XIPA1K",
                "updatedAt":"2026-12-01T08:00:00+07:00","canManage":true}"""

        const val CLASS = """
            {"organization":{"name":"SMA Nusantara","code":"SMANUS"},"canManage":true,
             "organizationClass":{"id":61,"name":"XI IPA 1","gradeLevel":"XI","academicYear":"2026/2027",
                                  "studentIds":[501,502],"teacherIds":[601]},
             "classCode":$CLASS_CODE,
             "students":[{"id":501,"name":"Alya","email":"alya@mail.com","premium":true},
                         {"id":502,"name":"Bagas","email":"bagas@mail.com","premium":false}],
             "teachers":[{"id":601,"name":"Ibu Ratna","email":"ratna@s.id","premium":false}]}
        """
    }
}
