package com.gotest.app.feature.mitra.domain

import javax.inject.Inject

/** One child of a keluarga as the family pages name them: "Raka · SD" (T-071). */
data class FamilyChild(
    /** The account id, as Perkembangan and Rencana Belajar go by it. */
    val userId: Long,
    val name: String,
    /** The level code (`educationLevel` of the API), or null. */
    val level: String? = null,
)

/** The children of a keluarga for "Untuk siapa" and the child picker, read from the Anak page. */
class FamilyChildren
    @Inject
    constructor(
        private val students: MitraStudentsRepository,
    ) {
        suspend fun of(code: String): Result<List<FamilyChild>> =
            students.students(code).map { page ->
                page.students.map { FamilyChild(it.userId, it.name.orEmpty(), it.educationLevel) }
            }
    }
