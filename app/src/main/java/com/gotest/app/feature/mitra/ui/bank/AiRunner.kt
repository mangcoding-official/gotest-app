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
import java.io.IOException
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
    /** A group was asked again after a passing failure (web `retried`). */
    val retried: Boolean = false,
    /** Following a generation the server makes (Buat di latar belakang): no Batal. */
    val watching: Boolean = false,
)

/**
 * Runs Buat dengan AI one group per request (web useAiSteps, Ardy 29 November): each group is a step, a provider's
 * short limit is waited out (up to 90 seconds), and Batal stops before the next group; what was made stays as drafts.
 * A group that meets a passing failure (no answer, a server error, 429, or 422 `busy`) is asked again up to twice
 * (keputusan Ardy 9 Desember 2026). Perbaiki and Buat ulang go in groups of the batch size (web reviseInGroups), and
 * [watch] follows a generation made in the background.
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
        begin(firstStep, watching = false)
        var result = first()
        var generation = result.getOrNull()
        while (generation != null && goesOn(generation, onStep)) {
            val label = groupLabel(generation)
            replaceActive(label)
            val last: AiGeneration = generation
            result = retrying(label.removePrefix(MAKING).removeSuffix(CHECKING)) { next(last) }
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
            generation.goesOnAtOnce -> true
            generation.status == AiGeneration.STATUS_PAUSED -> waitOut(generation)
            else -> true
        }
    }

    /**
     * [call] again after a passing failure, up to [AUTO_RETRIES] times, with the steps saying so (web `ask`); the
     * server never makes a group twice (it holds a lock per generation).
     */
    private suspend fun retrying(
        label: String,
        call: suspend () -> Result<AiGeneration>,
    ): Result<AiGeneration> {
        var result = call()
        var wait = passingWait(result.exceptionOrNull())
        var tries = 0
        while (wait != null && tries < AUTO_RETRIES && !cancelled) {
            tries++
            val attempt = "(percobaan ${tries + 1} dari ${AUTO_RETRIES + 1})"
            mutable.update { it.copy(retried = true) }
            markError("$label: belum berhasil")
            var left = wait
            while (left > 0 && !cancelled) {
                replaceActive("Mengulang $label dalam $left detik $attempt")
                delay(SECOND)
                left--
            }
            if (!cancelled) {
                replaceActive("Mengulang $label $attempt")
                result = call()
                wait = passingWait(result.exceptionOrNull())
            }
        }
        return result
    }

    /**
     * Buat di latar belakang: asks [fetch] every 5 seconds (after one wait when [waitFirst]) until the generation is
     * done or stops; the last answer, or the failure that ended it. Cancelling the caller stops only the asking.
     */
    suspend fun watch(
        fetch: suspend () -> Result<AiGeneration>,
        onStep: (AiGeneration) -> Unit,
        waitFirst: Boolean,
    ): Result<AiGeneration> {
        begin(WATCHING, watching = true)
        try {
            if (waitFirst) delay(POLL)
            var last: Result<AiGeneration>? = null
            var misses = 0
            while (last == null) {
                val result = fetch()
                misses = if (result.isSuccess) 0 else misses + 1
                last = watchOnce(result, misses, onStep)
            }
            return last
        } finally {
            stopClock()
        }
    }

    /** One answer while watching: null to ask again in 5 seconds, else the answer that ends the watching. */
    private suspend fun watchOnce(
        result: Result<AiGeneration>,
        misses: Int,
        onStep: (AiGeneration) -> Unit,
    ): Result<AiGeneration>? {
        val generation = result.getOrNull()
        return when {
            generation != null -> {
                mutable.update { it.copy(produced = generation.produced, requested = generation.requested) }
                onStep(generation)
                if (generation.inBackground) watchStep(generation) else watched(generation, result)
            }

            passingWait(result.exceptionOrNull()) != null && misses <= MAX_MISSES -> {
                delay(POLL)
                null
            }

            else -> {
                markError()
                result
            }
        }
    }

    private suspend fun watchStep(generation: AiGeneration): Result<AiGeneration>? {
        val waiting = generation.status == AiGeneration.STATUS_PAUSED && generation.retryAt != null
        replaceActive(if (waiting) WAITING_PROVIDER else "${groupLabel(generation)} di latar belakang")
        delay(POLL)
        return null
    }

    private fun watched(
        generation: AiGeneration,
        result: Result<AiGeneration>,
    ): Result<AiGeneration> {
        finishActive(if (generation.status == AiGeneration.STATUS_FAILED) STOPPED else MADE_IN_BACKGROUND)
        return result
    }

    private fun begin(
        label: String,
        watching: Boolean,
    ) {
        cancelled = false
        mutable.value =
            AiRunState(running = true, steps = listOf(AiStep(label, StepState.Active)), watching = watching)
        startClock()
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
        return MAKING + range + if (generation.checking) CHECKING else ""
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

    private fun markError(label: String? = null) =
        mutable.update { state ->
            state.copy(
                steps =
                    state.steps.map {
                        if (it.state == StepState.Active) AiStep(label ?: it.label, StepState.Error) else it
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
        private const val POLL = 5_000L
        private const val AUTO_RETRIES = 2
        private const val MAX_MISSES = 5
        private const val NO_ANSWER_WAIT = 5
        private const val TOO_OFTEN_WAIT = 20
        private const val BUSY_WAIT = 15
        private const val TIMEOUT = 408
        private const val REFUSED = 422
        private const val BUSY = "busy"
        private const val MAKING = "Membuat "
        private const val CHECKING = ", lalu memeriksanya"
        private const val WATCHING = "Dibuat di latar belakang"
        private const val WAITING_PROVIDER = "Menunggu batas penyedia AI. Dilanjutkan otomatis."
        private const val MADE_IN_BACKGROUND = "Selesai dibuat di latar belakang"
        private const val STOPPED = "Pembuatan berhenti"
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

        /**
         * Seconds before asking again after a failure that may pass (web `passing`): no answer or a server error 5,
         * a limit of requests 20, a group still being made (422 `busy`) 15; null for any other failure.
         */
        fun passingWait(error: Throwable?): Int? {
            val api = error as? ApiError
            return when {
                error is IOException -> NO_ANSWER_WAIT
                api == null -> null
                api.status == 0 || api.status >= SERVER || api.status == TIMEOUT -> NO_ANSWER_WAIT
                api.status == TOO_OFTEN -> TOO_OFTEN_WAIT
                api.status == REFUSED && api.code == BUSY -> BUSY_WAIT
                else -> null
            }
        }
    }
}
