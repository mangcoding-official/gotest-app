package com.gotest.app.feature.mitra.ui.bank

import androidx.compose.runtime.Immutable
import com.gotest.app.core.network.ApiError
import com.gotest.app.feature.mitra.domain.AiGeneration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.format.DateTimeParseException

/** One line of the progress: what is being done, done, or failed. */
@Immutable
data class AiStep(
    val label: String,
    val state: StepState,
)

enum class StepState { Active, Done, Error }

/** The progress of Buat dengan AI while it runs (web AiProgressView), or of Perbaiki/Buat ulang ([revising]). */
@Immutable
data class AiRunState(
    val running: Boolean = false,
    val steps: List<AiStep> = emptyList(),
    val produced: Int = 0,
    val requested: Int = 0,
    val elapsed: Int = 0,
    val revising: String? = null,
)

/**
 * Runs Buat dengan AI one group per request (web useAiSteps, Ardy 29 November): each group is a step, a provider's
 * short limit is waited out (up to 90 seconds), and Batal stops before the next group; what was made stays as drafts.
 * Perbaiki and Buat ulang go in groups of the batch size (web reviseInGroups).
 */
class AiRunner(
    private val scope: CoroutineScope,
    private val now: () -> Instant = Instant::now,
) {
    private val mutable = MutableStateFlow(AiRunState())
    val state: StateFlow<AiRunState> = mutable.asStateFlow()
    private var cancelled = false
    private var clock: Job? = null

    fun cancel() {
        cancelled = true
    }

    fun reset() = mutable.update { AiRunState() }

    /**
     * Starts with [first] and continues with [next] while the generation runs; [onStep] gets every answer (the credit
     * after each group). The last answer, or the failure that stopped it.
     */
    suspend fun run(
        firstStep: String,
        first: suspend () -> Result<AiGeneration>,
        next: suspend (AiGeneration) -> Result<AiGeneration>,
        onStep: (AiGeneration) -> Unit,
    ): Result<AiGeneration> {
        cancelled = false
        mutable.value = AiRunState(running = true, steps = listOf(AiStep(firstStep, StepState.Active)))
        startClock()
        var result = first()
        var generation = result.getOrNull()
        while (generation != null && goesOn(generation, onStep)) {
            replaceActive(groupLabel(generation))
            result = next(generation)
            generation = result.getOrNull()
        }
        result.onFailure { markError() }
        if (cancelled && result.isSuccess) addStep(CANCELLED)
        stopClock()
        return result
    }

    /** One answer shown; whether another group follows (not cancelled, not stopped, a short limit waited out). */
    private suspend fun goesOn(
        generation: AiGeneration,
        onStep: (AiGeneration) -> Unit,
    ): Boolean {
        finishActive()
        mutable.update { it.copy(produced = generation.produced, requested = generation.requested) }
        onStep(generation)
        return when {
            cancelled || generation.stops -> false
            generation.status == AiGeneration.STATUS_PAUSED -> waitOut(generation)
            else -> true
        }
    }

    /** Perbaiki or Buat ulang [ids] in groups of [size]; the last answer, or the failure that stopped it. */
    suspend fun revise(
        ids: List<Long>,
        regenerate: Boolean,
        size: Int,
        call: suspend (List<Long>) -> Result<AiGeneration>,
    ): Result<AiGeneration>? {
        cancelled = false
        var last: Result<AiGeneration>? = null
        val verb = if (regenerate) "Membuat ulang" else "Memperbaiki"
        val chunks = ids.chunked(size.coerceAtLeast(1))
        var index = 0
        while (index < chunks.size && !cancelled && last?.isFailure != true) {
            val chunk = chunks[index]
            val from = ids.indexOf(chunk.first()) + 1
            val range = if (chunk.size > 1) "$from–${from + chunk.size - 1}" else "$from"
            mutable.update { it.copy(revising = "$verb soal $range dari ${ids.size}, lalu memeriksanya") }
            last = call(chunk)
            index++
        }
        mutable.update { it.copy(revising = null) }
        return last
    }

    /** Waits out a provider's limit up to 90 seconds; false when it is longer, unknown, or cancelled. */
    private suspend fun waitOut(generation: AiGeneration): Boolean {
        val wait = secondsUntil(generation.retryAt)
        if (wait == null || wait > AUTO_WAIT_SECONDS) return false
        var left = wait.coerceAtLeast(1)
        while (left > 0 && !cancelled) {
            replaceActive("Menunggu batas penyedia… $left detik")
            delay(SECOND)
            left--
        }
        if (!cancelled) finishActive("Menunggu batas penyedia")
        return !cancelled
    }

    /** Whole seconds until [time] (ISO), or null when it cannot be read. */
    private fun secondsUntil(time: String?): Int? {
        val retry =
            try {
                time?.let(Instant::parse)
            } catch (_: DateTimeParseException) {
                null
            }
        return retry?.let { ((it.toEpochMilli() - now().toEpochMilli() + SECOND - 1) / SECOND).toInt() }
    }

    private fun groupLabel(generation: AiGeneration): String {
        val from = generation.produced + 1
        val to = minOf(generation.produced + generation.batchSize, generation.requested)
        val range =
            if (from ==
                to
            ) {
                "soal $from dari ${generation.requested}"
            } else {
                "soal $from–$to dari ${generation.requested}"
            }
        return "Membuat $range" + if (generation.checking) ", lalu memeriksanya" else ""
    }

    private fun replaceActive(label: String) =
        mutable.update { state ->
            state.copy(
                steps =
                    state.steps.filter { it.state != StepState.Active } + AiStep(label, StepState.Active),
            )
        }

    private fun finishActive(label: String? = null) =
        mutable.update { state ->
            state.copy(
                steps =
                    state.steps.map {
                        if (it.state ==
                            StepState.Active
                        ) {
                            AiStep(label ?: it.label, StepState.Done)
                        } else {
                            it
                        }
                    },
            )
        }

    private fun markError() =
        mutable.update { state ->
            state.copy(
                steps =
                    state.steps.map {
                        if (it.state ==
                            StepState.Active
                        ) {
                            it.copy(state = StepState.Error)
                        } else {
                            it
                        }
                    },
            )
        }

    private fun addStep(label: String) =
        mutable.update { state ->
            state.copy(
                steps =
                    state.steps.filter { it.state != StepState.Active } + AiStep(label, StepState.Done),
            )
        }

    private fun startClock() {
        clock?.cancel()
        val started = now()
        clock =
            scope.launch {
                while (isActive) {
                    mutable.update {
                        it.copy(
                            elapsed = ((now().toEpochMilli() - started.toEpochMilli()) / SECOND).toInt(),
                        )
                    }
                    delay(SECOND)
                }
            }
    }

    private fun stopClock() {
        clock?.cancel()
        mutable.update { it.copy(running = false) }
    }

    companion object {
        private const val AUTO_WAIT_SECONDS = 90
        private const val SECOND = 1000L
        private const val CANCELLED = "Dibatalkan; soal yang sudah jadi tetap tersimpan sebagai draf"
        private const val TOO_OFTEN = 429
        private const val SERVER = 500

        /** The sentence of a failed request (web `errorMessage`). */
        fun errorText(error: Throwable): String {
            val api = error as? ApiError
            val field =
                api
                    ?.fieldErrors
                    ?.values
                    ?.firstOrNull()
                    ?.firstOrNull()
            return when {
                api == null -> FAILED
                field != null -> field
                api.status == TOO_OFTEN -> "Terlalu sering. Tunggu sebentar lalu coba lagi."
                api.status != SERVER && api.status != 0 -> api.message
                else -> FAILED
            }
        }

        private const val FAILED = "Pembuatan soal belum berhasil. Coba lagi."
    }
}
