package com.gotest.app.feature.mitra.domain

import com.gotest.app.feature.ruang.domain.MitraRef
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.math.BigDecimal
import java.math.RoundingMode

/*
 * Buat dengan AI of the Bank Soal and of an Ujian paper or quiz (T-059, web AiGeneratePanel): the options, the
 * generation with its drafts, and the request. No price or link to buy credit is ever shown (API-K12): the credit is
 * read in credits only, `settingsUrl` and the pools' `url` are null in the API.
 */

/** `GET bank-soal/ai` (web Mitra/Bank/Ai). 403 `ai_unavailable` when the AI is not open for this person. */
@Serializable
data class AiPage(
    @SerialName("organization") val organization: MitraRef,
    @SerialName("ai") val ai: AiOptions,
    @SerialName("topics") val topics: List<TopicPath> = emptyList(),
    @SerialName("remainingSlots") val remainingSlots: Int = 0,
)

/** The options of the request form (MitraAiDrafts::baseOptions). Maps the server may send as `[]` stay raw. */
@Serializable
data class AiOptions(
    @SerialName("checkers") val checkers: AiCheckers = AiCheckers(),
    @SerialName("keys") val keys: List<AiKey> = emptyList(),
    @SerialName("credit") val credit: AiCredit = AiCredit(),
    /** `{provider: [{model, label, choiceLabel}]}`, or `[]` without keys. */
    @SerialName("models") val models: JsonElement? = null,
    /** `{value: label}`: Campur and the question types. */
    @SerialName("types") val types: JsonElement? = null,
    @SerialName("difficulties") val difficulties: JsonElement? = null,
    @SerialName("maxPerRequest") val maxPerRequest: Int = 1,
    @SerialName("withExplanation") val withExplanation: Boolean = false,
    @SerialName("mixHint") val mixHint: String = "",
    @SerialName("remainingToday") val remainingToday: Int = 0,
    @SerialName("checkerAvailable") val checkerAvailable: Boolean = false,
    /** The Ujian or quiz editor may also save drafts into the Bank Soal (spesifikasi 3.4). */
    @SerialName("bankTarget") val bankTarget: Boolean = false,
    /** Buat di latar belakang here (keputusan Ardy 9 Desember 2026); the API leaves `notices` empty. */
    @SerialName("background") val background: AiBackground? = null,
    /** Riwayat Buat dengan AI of this bank or paper (Ardy, 9 Desember 2026); null when there is none. */
    @SerialName("historyUrl") val historyUrl: String? = null,
) {
    /** Neither a key nor Kredit Gotest: nothing can be made here. */
    val closed: Boolean get() = keys.isEmpty() && !credit.available

    fun modelsOf(provider: String?): List<AiModelOption> =
        ((models as? JsonObject)?.get(provider.orEmpty()) as? JsonArray)?.mapNotNull { row ->
            val item = row as? JsonObject ?: return@mapNotNull null
            val model = item.text("model") ?: return@mapNotNull null
            AiModelOption(model, item.text("label") ?: model)
        } ?: emptyList()

    fun typeChoices(): List<Pair<String, String>> = pairs(types)

    fun difficultyChoices(): List<Pair<String, String>> = pairs(difficulties)

    private fun pairs(element: JsonElement?): List<Pair<String, String>> =
        (element as? JsonObject)?.mapNotNull { (key, value) ->
            (value as? JsonPrimitive)?.contentOrNull?.let { key to it }
        } ?: emptyList()
}

/** `background` of the options: the generation made in the background to show again, or null. */
@Serializable
data class AiBackground(
    @SerialName("current") val current: AiBackgroundRun? = null,
)

/** One generation of Buat di latar belakang, read again at [statusUrl] (`GET …/ai/{id}`). */
@Serializable
data class AiBackgroundRun(
    @SerialName("id") val id: Long,
    @SerialName("status") val status: String = "",
    @SerialName("statusUrl") val statusUrl: String? = null,
) {
    /** Still being made: no new generation starts in this place (422 from the server). */
    val running: Boolean get() = status == AiGeneration.STATUS_RUNNING || status == AiGeneration.STATUS_PAUSED
}

data class AiModelOption(
    val model: String,
    val label: String,
)

@Serializable
data class AiCheckers(
    @SerialName("own") val own: AiOwnChecker = AiOwnChecker(),
    @SerialName("gotest") val gotest: AiGotestChecker = AiGotestChecker(),
    /** `sendiri`, `gotest`, or null for no checker. */
    @SerialName("default") val default: String? = null,
)

@Serializable
data class AiOwnChecker(
    @SerialName("available") val available: Boolean = false,
    /** `{provider: model}`, or `[]`. */
    @SerialName("defaults") val defaults: JsonElement? = null,
) {
    fun defaultFor(provider: String?): String? = (defaults as? JsonObject)?.text(provider.orEmpty())
}

@Serializable
data class AiGotestChecker(
    @SerialName("available") val available: Boolean = false,
    @SerialName("label") val label: String? = null,
)

/** A key of the person or the Mitra ("Google ••••abcd (kunci pribadi)"). */
@Serializable
data class AiKey(
    @SerialName("id") val id: Long,
    @SerialName("label") val label: String,
    @SerialName("provider") val provider: String,
)

/** Kredit Gotest: the models with their cost per question, and the balances that pay (in thousandths of a credit). */
@Serializable
data class AiCredit(
    @SerialName("available") val available: Boolean = false,
    @SerialName("models") val models: List<AiCreditModel> = emptyList(),
    @SerialName("pools") val pools: List<AiPool> = emptyList(),
    @SerialName("checker") val checker: AiCreditChecker = AiCreditChecker(),
)

@Serializable
data class AiCreditModel(
    @SerialName("provider") val provider: String,
    @SerialName("model") val model: String,
    @SerialName("label") val label: String? = null,
    @SerialName("choiceLabel") val choiceLabel: String? = null,
    @SerialName("perQuestion") val perQuestion: Long = 0,
) {
    val key: String get() = "$provider|$model"
}

@Serializable
data class AiPool(
    /** `mitra` or `akun`. */
    @SerialName("type") val type: String,
    @SerialName("label") val label: String,
    @SerialName("balance") val balance: Long = 0,
)

@Serializable
data class AiCreditChecker(
    @SerialName("available") val available: Boolean = false,
    @SerialName("default") val default: Boolean = false,
    @SerialName("label") val label: String? = null,
)

/** A generation with its waiting drafts (MitraAiDrafts::payload). */
@Serializable
data class AiGeneration(
    @SerialName("id") val id: Long,
    /** `running`, `paused`, `done`, `failed`, … */
    @SerialName("status") val status: String = "",
    @SerialName("progress") val progress: String = "",
    @SerialName("requested") val requested: Int = 0,
    @SerialName("produced") val produced: Int = 0,
    @SerialName("batchSize") val batchSize: Int = 1,
    @SerialName("checking") val checking: Boolean = false,
    @SerialName("remaining") val remaining: Int = 0,
    @SerialName("message") val message: String? = null,
    @SerialName("permanent") val permanent: Boolean = false,
    @SerialName("retryAt") val retryAt: String? = null,
    /** Why it paused or stopped: `rate_limited`, `time`, `invalid_key`, … or null. */
    @SerialName("code") val code: String? = null,
    /** `cepat` (made from this screen) or `latar` (made by the server). */
    @SerialName("mode") val mode: String? = null,
    /** Where the state and drafts are read again (`GET …/ai/{id}`). */
    @SerialName("statusUrl") val statusUrl: String? = null,
    /** 0 when opened again: the app keeps the key it chose. */
    @SerialName("credentialId") val credentialId: Long = 0,
    @SerialName("credit") val credit: AiCharge? = null,
    @SerialName("items") val items: List<AiDraft> = emptyList(),
) {
    /** Another group may be made: not done, not stopped for good. */
    val canContinue: Boolean get() = remaining > 0 && status != STATUS_DONE && !permanent

    /** The loop of one group per request stops here (web useAiSteps). */
    val stops: Boolean
        get() = remaining == 0 || permanent || status == STATUS_DONE || status == STATUS_FAILED

    /** Made by the server and not done yet: the screen asks its state every few seconds. */
    val inBackground: Boolean
        get() = mode == MODE_BACKGROUND && (status == STATUS_RUNNING || status == STATUS_PAUSED) && remaining > 0

    /** A pause that is no failure (the request's time was used, or the group was made smaller): go on at once. */
    val goesOnAtOnce: Boolean get() = status == STATUS_PAUSED && code in GO_ON_CODES

    companion object {
        const val STATUS_DONE = "done"
        const val STATUS_FAILED = "failed"
        const val STATUS_PAUSED = "paused"
        const val STATUS_RUNNING = "running"
        const val MODE_QUICK = "cepat"
        const val MODE_BACKGROUND = "latar"
        private val GO_ON_CODES = setOf("time", "truncated")
    }
}

@Serializable
data class AiCharge(
    @SerialName("charged") val charged: Long = 0,
    @SerialName("balance") val balance: Long = 0,
    /** `mitra` or `akun`. */
    @SerialName("wallet") val wallet: String = "",
)

/** One draft: its check label and the question as `data` (type, prompt, content, answerKey, explanation). */
@Serializable
data class AiDraft(
    @SerialName("id") val id: Long,
    /** `aman`, `perlu_dicek`, or `kemungkinan_salah`. */
    @SerialName("label") val label: String? = null,
    @SerialName("labelText") val labelText: String = "",
    @SerialName("labelNote") val labelNote: String = "",
    @SerialName("aiChecked") val aiChecked: Boolean = false,
    @SerialName("passed") val passed: Boolean = false,
    @SerialName("cognitiveLevel") val cognitiveLevel: String? = null,
    @SerialName("versions") val versions: Int = 0,
    @SerialName("rubricSummary") val rubricSummary: String? = null,
    @SerialName("reasons") val reasons: List<String> = emptyList(),
    @SerialName("data") val data: JsonObject = JsonObject(emptyMap()),
) {
    /** The draft as a question the usual form opens with ("Ubah dulu", web `draftAsQuestion`). */
    fun asQuestion(): ExamQuestion =
        ExamQuestion(
            id = 0,
            type = data.text("type").orEmpty(),
            prompt = data.text("prompt"),
            content = data["content"],
            answerKey = data["answerKey"],
            points = (data["points"] as? JsonPrimitive)?.doubleOrNull ?: 1.0,
            explanation = data.text("explanation"),
        )

    companion object {
        const val LABEL_SAFE = "aman"
        const val LABEL_CHECK = "perlu_dicek"
        const val LABEL_WRONG = "kemungkinan_salah"
    }
}

/** `POST …/ai/{id}/simpan-banyak`: the new Bank Soal questions in the order they were saved; none for a paper. */
@Serializable
data class AiSavedReply(
    @SerialName("message") override val message: String? = null,
    @SerialName("questionIds") val questionIds: List<Long> = emptyList(),
) : PortalReply

/** Where drafts are made and saved: the Bank Soal, or an Ujian paper or quiz by its paper id. */
sealed interface AiTarget {
    data object Bank : AiTarget

    data class Paper(
        val paperId: Long,
    ) : AiTarget
}

/** A balance or cost the way people read it: "12", "11,7", "0,05" (web `formatCredits`, units of 1/1000). */
fun creditText(units: Long): String {
    val value = BigDecimal.valueOf(units).divide(BigDecimal.valueOf(CREDIT_UNIT), CREDIT_SCALE, RoundingMode.HALF_UP)
    return value.stripTrailingZeros().toPlainString().replace('.', ',')
}

private const val CREDIT_UNIT = 1000L
private const val CREDIT_SCALE = 3

private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull
