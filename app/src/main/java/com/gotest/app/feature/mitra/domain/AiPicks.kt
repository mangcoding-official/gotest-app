package com.gotest.app.feature.mitra.domain

/*
 * The drafts of Buat dengan AI that a keluarga ticks to become one Latihan (T-071 D5), and the shortest way to save
 * them: the server saves every draft or those that passed at once, any other choice goes one by one.
 */

/** A draft opens ticked: with a checker when it passed, else unless its key is probably wrong. */
fun AiGeneration.startsTicked(draft: AiDraft): Boolean =
    if (checking) draft.passed else draft.label != AiDraft.LABEL_WRONG

/** The ticked drafts; [toggled] are the ones tapped since they were shown. */
fun AiGeneration.ticked(toggled: Set<Long>): List<AiDraft> = items.filter { startsTicked(it) != (it.id in toggled) }

enum class AiSaveWay { All, Passed, Each }

/** How the drafts with [ids] are saved to the Bank Soal. */
fun AiGeneration.saveWay(ids: Set<Long>): AiSaveWay =
    when (ids) {
        items.map { it.id }.toSet() -> AiSaveWay.All
        items.filter { it.passed }.map { it.id }.toSet() -> AiSaveWay.Passed
        else -> AiSaveWay.Each
    }
