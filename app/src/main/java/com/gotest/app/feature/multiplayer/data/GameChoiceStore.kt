package com.gotest.app.feature.multiplayer.data

import com.gotest.app.core.session.KeyValueStore
import com.gotest.app.feature.multiplayer.domain.GameChoice
import com.gotest.app.feature.multiplayer.domain.GameChoicePreferences

/** [GameChoicePreferences] over a [KeyValueStore]: "categoryId:subjectId" per space. */
class GameChoiceStore(
    private val store: KeyValueStore,
) : GameChoicePreferences {
    override fun last(space: String?): GameChoice? {
        val parts = store.getString(key(space))?.split(SEPARATOR) ?: return null
        val category = parts.getOrNull(0)?.toLongOrNull()
        val subject = parts.getOrNull(1)?.toLongOrNull()
        return if (category != null && subject != null) GameChoice(category, subject) else null
    }

    override fun save(
        space: String?,
        choice: GameChoice,
    ) = store.putString(key(space), "${choice.categoryId}$SEPARATOR${choice.subjectId}")

    private fun key(space: String?) = "gotest:main-bareng-pilihan:${space ?: GOTEST}"

    private companion object {
        const val SEPARATOR = ":"
        const val GOTEST = "gotest"
    }
}
