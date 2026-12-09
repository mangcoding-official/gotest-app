package com.gotest.app.feature.mitra.ui.bank

import com.gotest.app.feature.mitra.domain.AiGeneration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Buat di latar belakang on this screen (keputusan Ardy 9 Desember 2026): the state of the generation is asked
 * every 5 seconds only while the screen is shown (RESUMED). Leaving the screen stops the asking, never the work on
 * the server; coming back asks again at once. Each answer goes to [onAnswer]; a failure that ends it to [onFailed].
 */
class AiFollower(
    private val scope: CoroutineScope,
    private val runner: AiRunner,
    private val fetch: suspend (Long) -> Result<AiGeneration>,
    private val onAnswer: (AiGeneration) -> Unit,
    private val onFailed: (Throwable) -> Unit,
) {
    private var generationId: Long? = null
    private var shown = false
    private var waitFirst = false
    private var job: Job? = null

    /** Whether a generation is being followed now (the screen asks its state). */
    val asking: Boolean get() = job?.isActive == true

    /** Follows [id]; [waitFirst] when its state was just read (the answer of `POST …/ai`). */
    fun follow(
        id: Long,
        waitFirst: Boolean,
    ) {
        job?.cancel()
        job = null
        generationId = id
        this.waitFirst = waitFirst
        launch()
    }

    /** The screen is shown (RESUMED) or not. */
    fun setShown(value: Boolean) {
        shown = value
        if (value) {
            launch()
        } else {
            job?.cancel()
            job = null
        }
    }

    /** Nothing is followed any more (Buat lagi). */
    fun stop() {
        generationId = null
        job?.cancel()
        job = null
    }

    private fun launch() {
        val id = generationId
        if (id == null || !shown || job?.isActive == true) return
        val first = waitFirst
        waitFirst = false
        job =
            scope.launch {
                runner
                    .watch({ fetch(id) }, onAnswer, first)
                    .onSuccess { generationId = null }
                    .onFailure { error ->
                        generationId = null
                        onFailed(error)
                    }
            }
    }
}
