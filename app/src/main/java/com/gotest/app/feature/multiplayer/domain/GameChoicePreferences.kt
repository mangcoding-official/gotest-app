package com.gotest.app.feature.multiplayer.domain

/** The category and subtest last used for "Buat permainan" in one space. */
data class GameChoice(
    val categoryId: Long,
    val subjectId: Long,
)

/** The last "Buat permainan" choice per space ([space] null is Gotest.id), kept on this phone (T-065 B9). */
interface GameChoicePreferences {
    fun last(space: String?): GameChoice?

    fun save(
        space: String?,
        choice: GameChoice,
    )
}
