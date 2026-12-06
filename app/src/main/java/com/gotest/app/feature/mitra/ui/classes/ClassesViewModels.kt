package com.gotest.app.feature.mitra.ui.classes

import androidx.lifecycle.SavedStateHandle
import com.gotest.app.feature.mitra.domain.ClassForm
import com.gotest.app.feature.mitra.domain.ClassPage
import com.gotest.app.feature.mitra.domain.ClassesPage
import com.gotest.app.feature.mitra.domain.MitraClassesRepository
import com.gotest.app.feature.mitra.ui.people.PortalEffect
import com.gotest.app.feature.mitra.ui.people.PortalPageViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** Kelas: the only sheet is Buat Kelas. */
enum class ClassesDialog { Create, }

/** The class list of the portal (web Mitra/Classes/Index, T-058 A4-2a); a pengajar sees only their classes. */
@HiltViewModel
class ClassesViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val classes: MitraClassesRepository,
    ) : PortalPageViewModel<ClassesPage, ClassesDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false

        init {
            start()
        }

        override suspend fun fetch(): Result<ClassesPage> = classes.classes(code)

        /** Buat Kelas: the new class opens, as on the web. */
        fun create(form: ClassForm) =
            write(CLASS_FIELDS, { classes.createClass(code, form) }) { reply ->
                emit(PortalEffect.OpenClass(reply.id))
                null
            }

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            val CLASS_FIELDS = setOf("name", "grade_level", "academic_year")
        }
    }

/** The sheet or dialog open over one class. */
enum class ClassDialog { Edit, Archive, RenewCode, CodeOff }

/** The members the pengelola ticks before Simpan Anggota (account ids). */
data class MemberDraft(
    val students: Set<Long> = emptySet(),
    val teachers: Set<Long> = emptySet(),
)

/**
 * One class (web Mitra/Classes/Show): the pengelola changes it, picks its members, archives it, and turns its code
 * on or off; a pengajar of the class reads it and shares its code.
 */
@HiltViewModel
class ClassDetailViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val classes: MitraClassesRepository,
    ) : PortalPageViewModel<ClassPage, ClassDialog>() {
        val code: String = checkNotNull(savedStateHandle[ARG_CODE])
        val family: Boolean = savedStateHandle[ARG_FAMILY] ?: false
        private val classId: Long = checkNotNull(savedStateHandle[ARG_CLASS_ID])

        private val mutableDraft = MutableStateFlow(MemberDraft())
        val draft: StateFlow<MemberDraft> = mutableDraft.asStateFlow()

        init {
            start()
        }

        /** The members as last loaded; ticks that differ from it are not saved yet. */
        private var saved: MemberDraft? = null

        override suspend fun fetch(): Result<ClassPage> =
            classes.classPage(code, classId).onSuccess { page ->
                // What the server holds is what the ticks start from (web useForm initial data); ticks not saved yet
                // stay through a reload, without the people who are no longer listed.
                val detail = page.organizationClass
                val server = MemberDraft(detail.studentIds.toSet(), detail.teacherIds.toSet())
                val draft = mutableDraft.value
                mutableDraft.value =
                    if (saved == null || draft == saved) {
                        server
                    } else {
                        MemberDraft(
                            students = draft.students intersect page.students.map { it.id }.toSet(),
                            teachers = draft.teachers intersect page.teachers.map { it.id }.toSet(),
                        )
                    }
                saved = server
            }

        fun toggleStudent(id: Long) = mutableDraft.update { it.copy(students = it.students.toggle(id)) }

        fun toggleTeacher(id: Long) = mutableDraft.update { it.copy(teachers = it.teachers.toggle(id)) }

        /** Semua siswa: every student, or none when all are ticked. */
        fun toggleAllStudents() {
            val all =
                state.value.page
                    ?.students
                    ?.map { it.id }
                    ?.toSet() ?: return
            mutableDraft.update { it.copy(students = if (it.students.containsAll(all)) emptySet() else all) }
        }

        fun saveMembers() {
            val draft = mutableDraft.value
            write(call = { classes.syncMembers(code, classId, draft.students.toList(), draft.teachers.toList()) })
        }

        fun update(form: ClassForm) = write(ClassesViewModel.CLASS_FIELDS, { classes.updateClass(code, classId, form) })

        fun archive() =
            write(call = { classes.archiveClass(code, classId) }) {
                emit(PortalEffect.Closed)
                null
            }

        fun enableCode() = write(call = { classes.enableClassCode(code, classId) })

        fun disableCode() = write(call = { classes.disableClassCode(code, classId) })

        private fun Set<Long>.toggle(id: Long) = if (id in this) this - id else this + id

        companion object {
            const val ARG_CODE = "code"
            const val ARG_FAMILY = "family"
            const val ARG_CLASS_ID = "classId"
        }
    }
