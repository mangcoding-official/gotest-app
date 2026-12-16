package com.gotest.app.feature.mitra.domain

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** How the AI is paid: Kredit Gotest or the person's own key (or the Mitra's). */
enum class AiSource(
    val value: String,
) {
    Credit("kredit"),
    Key("kunci"),
}

/** The request form of Buat dengan AI as typed (web AiGeneratePanel `form`). */
data class AiForm(
    val source: AiSource = AiSource.Key,
    val credentialId: Long = 0,
    val model: String = "",
    /** `provider|model` of Kredit Gotest. */
    val creditModel: String = "",
    val type: String = MIXED,
    val difficulty: String = MIXED,
    val style: String = STYLE_CONTEXT,
    val count: String = "",
    val topic: String = "",
    val note: String = "",
    val check: Boolean = false,
    /** `sendiri` or `gotest`. */
    val checker: String = CHECKER_OWN,
    val checkerModel: String = "",
    val creditCheck: Boolean = false,
    /** Buat cepat or Buat di latar belakang as chosen; null follows the count ([runModeOf]). */
    val runMode: String? = null,
) {
    val countValue: Int get() = count.trim().toIntOrNull() ?: 0

    /** The way it is made: the one chosen, else in the background for more than 10 questions (web defaultRunMode). */
    fun runModeOf(): String =
        runMode ?: if (countValue > BACKGROUND_FROM) AiGeneration.MODE_BACKGROUND else AiGeneration.MODE_QUICK

    val inBackground: Boolean get() = runModeOf() == AiGeneration.MODE_BACKGROUND

    /** Both ways to pay exist, so the form offers the choice. */
    fun choosesSource(options: AiOptions): Boolean = options.keys.isNotEmpty() && options.credit.available

    /** The way that applies: the chosen one when both exist, else the only one. */
    fun sourceFor(options: AiOptions): AiSource =
        when {
            choosesSource(options) -> source
            options.keys.isNotEmpty() -> AiSource.Key
            else -> AiSource.Credit
        }

    fun creditModelOf(options: AiOptions): AiCreditModel? =
        options.credit.models.firstOrNull { it.key == creditModel } ?: options.credit.models.firstOrNull()

    /** The cost of the request in credit units, and the balance that pays: the first with enough, else the first. */
    fun estimate(options: AiOptions): Long = (creditModelOf(options)?.perQuestion ?: 0L) * countValue

    fun pool(
        options: AiOptions,
        pools: List<AiPool>,
    ): AiPool? = pools.firstOrNull { it.balance >= estimate(options) } ?: pools.firstOrNull()

    /** Not enough credit for the request. */
    fun short(
        options: AiOptions,
        pools: List<AiPool>,
    ): Boolean =
        sourceFor(options) == AiSource.Credit &&
            pool(options, pools).let { it == null || it.balance < estimate(options) }

    /**
     * Kredit Gotest is the only way to pay and does not cover one question: nothing can be asked for until there is
     * credit again. A person with a key is never held back by the credit.
     */
    fun outOfCredit(
        options: AiOptions,
        pools: List<AiPool>,
    ): Boolean {
        val perQuestion = creditModelOf(options)?.perQuestion ?: 0L
        val onlyCredit = options.keys.isEmpty() && options.credit.available
        return onlyCredit && perQuestion > 0 && pools.none { it.balance >= perQuestion }
    }

    /** The model the own checker uses: the one chosen, the provider's default, or the first. */
    fun ownCheckerModel(options: AiOptions): String {
        val provider = options.keys.firstOrNull { it.id == credentialId }?.provider
        val models = options.modelsOf(provider).map { it.model }
        return when {
            checkerModel in models -> {
                checkerModel
            }

            options.checkers.own.defaultFor(provider) in models -> {
                options.checkers.own
                    .defaultFor(provider)
                    .orEmpty()
            }

            else -> {
                models.firstOrNull().orEmpty()
            }
        }
    }

    /** Buat soal may be pressed. */
    fun ready(
        options: AiOptions,
        pools: List<AiPool>,
    ): Boolean =
        topic.isNotBlank() &&
            if (sourceFor(options) ==
                AiSource.Key
            ) {
                model.isNotEmpty()
            } else {
                creditModelOf(options) != null && !short(options, pools)
            }

    /** The body of `POST …/ai` (web `request()`); [count] replaces the typed number ("Buat N soal saja"). */
    fun body(
        options: AiOptions,
        count: Int = countValue,
    ): JsonObject =
        buildJsonObject {
            val credit = sourceFor(options) == AiSource.Credit
            put("source", sourceFor(options).value)
            put("type", type)
            put("difficulty", difficulty)
            put("style", style)
            put("count", count)
            put("topic", topic.trim())
            put("note", note)
            put("run_mode", runModeOf())
            if (credit) {
                val chosen = creditModelOf(options)
                put("provider", chosen?.provider?.let(::JsonPrimitive) ?: JsonNull)
                put("model", chosen?.model?.let(::JsonPrimitive) ?: JsonNull)
                put("periksa", creditCheck && options.credit.checker.available)
            } else {
                val checkers = options.checkers
                put("credential_id", credentialId)
                put("model", model)
                put("periksa", check && (checkers.own.available || checkers.gotest.available))
                put("sumber_pemeriksa", checker)
                val own = check && checker == CHECKER_OWN
                put("model_pemeriksa", if (own) JsonPrimitive(ownCheckerModel(options)) else JsonNull)
            }
        }

    companion object {
        private val COUNTS = listOf(5, 10, 20, 30)

        /** The counts offered as pills: the usual ones up to [max], and the [current] one when it is another. */
        fun countChoices(
            max: Int,
            current: Int,
        ): List<Int> = (COUNTS.filter { it <= max } + current).filter { it > 0 }.distinct().sorted()

        const val MIXED = "mixed"
        const val STYLE_CONTEXT = "contextual"
        const val STYLE_DRILL = "drilling"
        const val CHECKER_OWN = "sendiri"
        const val CHECKER_GOTEST = "gotest"
        private const val DEFAULT_COUNT = 20
        private const val BACKGROUND_FROM = 10

        /** The form as it opens (web `useState` of `form`): the first key and model, the remembered way to pay. */
        fun start(
            options: AiOptions,
            remainingSlots: Int,
            remembered: AiSource?,
        ): AiForm {
            val key = options.keys.firstOrNull()
            val both = options.keys.isNotEmpty() && options.credit.available
            val source =
                when {
                    both && remembered != null -> remembered
                    options.keys.isNotEmpty() -> AiSource.Key
                    else -> AiSource.Credit
                }
            val count = maxOf(1, minOf(DEFAULT_COUNT, options.maxPerRequest, remainingSlots))
            return AiForm(
                source = source,
                credentialId = key?.id ?: 0,
                model =
                    options
                        .modelsOf(key?.provider)
                        .firstOrNull()
                        ?.model
                        .orEmpty(),
                creditModel =
                    options.credit.models
                        .firstOrNull()
                        ?.key
                        .orEmpty(),
                count = count.toString(),
                check = options.checkers.default != null,
                checker = options.checkers.default ?: CHECKER_OWN,
                creditCheck = options.credit.checker.available && options.credit.checker.default,
            )
        }
    }
}
