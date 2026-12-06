package com.gotest.app.feature.mitra.domain

/** One rule of Buat Latihan as typed: subtes, topik (or all), level (empty = all), and how many questions. */
data class RuleDraft(
    val subjectId: Long? = null,
    val topicId: Long? = null,
    val difficulty: String = "",
    val count: String = DEFAULT_COUNT,
) {
    fun body(): RuleBody =
        RuleBody(
            subjectId = subjectId,
            topicId = topicId,
            difficultyLevel = difficulty.ifEmpty { null },
            questionCount = count.trim().toIntOrNull(),
        )

    companion object {
        const val DEFAULT_COUNT = "10"
    }
}

/**
 * Buat Latihan "Ambil acak dari soal Gotest" as typed (web CreatePracticeForm). [source] is the Latihan of Buat
 * Salinan, kept for the names of a rule Gotest no longer offers; [copyCategoryGone] when its category cannot be used
 * again.
 */
data class PracticeDraft(
    val name: String = "",
    val description: String = "",
    val categoryId: Long? = null,
    val timerMode: String = PracticeTimer.NONE,
    val durationMinutes: String = DEFAULT_MINUTES,
    val perQuestionSeconds: String = DEFAULT_SECONDS,
    val allowRetry: Boolean = true,
    val rules: List<RuleDraft> = listOf(RuleDraft()),
    val classIds: Set<Long> = emptySet(),
    val source: PracticeCopy? = null,
    val copyCategoryGone: Boolean = false,
) {
    val total: Int get() = rules.sumOf { it.count.trim().toIntOrNull() ?: 0 }

    /** A new category starts its rules again, as the web's select does. */
    fun withCategory(id: Long): PracticeDraft = copy(categoryId = id, rules = listOf(RuleDraft()))

    fun withRule(
        index: Int,
        change: (RuleDraft) -> RuleDraft,
    ): PracticeDraft =
        copy(rules = rules.mapIndexed { position, rule -> if (position == index) change(rule) else rule })

    fun addRule(): PracticeDraft = if (rules.size >= MAX_RULES) this else copy(rules = rules + RuleDraft())

    fun removeRule(index: Int): PracticeDraft =
        if (rules.size <= 1) this else copy(rules = rules.filterIndexed { position, _ -> position != index })

    fun toggleClass(id: Long): PracticeDraft = copy(classIds = if (id in classIds) classIds - id else classIds + id)

    fun body(): PracticeBody =
        PracticeBody(
            name = name.trim(),
            description = description.trim().ifEmpty { null },
            categoryId = categoryId,
            timerMode = timerMode,
            durationMinutes = durationMinutes.trim().toIntOrNull().takeIf { timerMode == PracticeTimer.PACKAGE },
            perQuestionSeconds =
                perQuestionSeconds.trim().toIntOrNull().takeIf { timerMode == PracticeTimer.PER_QUESTION },
            allowRetry = allowRetry,
            rules = rules.map { it.body() },
            classIds = classIds.toList(),
        )

    companion object {
        const val MAX_RULES = 20
        private const val DEFAULT_MINUTES = "30"
        private const val DEFAULT_SECONDS = "90"

        /**
         * A new form on the first category, or Buat Salinan filled in from [copy]: its category only while Gotest still
         * offers it (else its rules are chosen again), and only the classes this member may give to.
         */
        fun of(
            categories: List<PracticeCategory>,
            classes: List<NamedOption>,
            copy: PracticeCopy? = null,
        ): PracticeDraft {
            if (copy == null) return PracticeDraft(categoryId = categories.firstOrNull()?.id)
            val category = copy.categoryId?.takeIf { id -> categories.any { it.id == id } }
            val rules =
                copy.rules
                    .takeIf { category != null && it.isNotEmpty() }
                    ?.map { RuleDraft(it.subjectId, it.topicId, it.difficultyLevel.orEmpty(), "${it.questionCount}") }
            return PracticeDraft(
                name = copy.name,
                description = copy.description.orEmpty(),
                categoryId = category ?: categories.firstOrNull()?.id,
                timerMode = copy.timerMode,
                durationMinutes = copy.durationMinutes?.toString() ?: DEFAULT_MINUTES,
                perQuestionSeconds = copy.perQuestionSeconds?.toString() ?: DEFAULT_SECONDS,
                allowRetry = copy.allowRetry,
                rules = rules ?: listOf(RuleDraft()),
                classIds = copy.classIds.filter { id -> classes.any { it.id == id } }.toSet(),
                source = copy,
                copyCategoryGone = category == null,
            )
        }
    }
}

/** What Gotest holds for one rule (web `stock`), and how the form reads it. */
data class RuleStock(
    /** The subtes or topik of a copied rule that Gotest no longer offers. */
    val subjectGone: Boolean,
    val topicGone: Boolean,
    /** Questions per level of the chosen topik, else of the subtes; null for a gone subtes or topik. */
    val levels: Map<String, Int>?,
    /** Questions for the rule as chosen; null before a subtes is picked. */
    val stock: Int?,
) {
    /** The rule asks for more than Gotest has: 0 → none at all, else that many. */
    fun shortBy(count: String): Int? {
        val asked = count.trim().toIntOrNull()
        val available = stock
        return if (asked == null || available == null) null else available.takeIf { asked > it }
    }

    companion object {
        fun of(
            rule: RuleDraft,
            category: PracticeCategory?,
        ): RuleStock {
            val subject = category?.subjects?.firstOrNull { it.id == rule.subjectId }
            val topic = subject?.topics?.firstOrNull { it.id == rule.topicId }
            val subjectGone = rule.subjectId != null && subject == null
            val topicGone = rule.topicId != null && topic == null
            val gone = subjectGone || topicGone
            val levels = if (gone) null else (topic?.levels ?: subject?.levels)
            val stock =
                when {
                    rule.subjectId == null -> null
                    gone -> 0
                    rule.difficulty.isNotEmpty() && levels != null -> levels[rule.difficulty] ?: 0
                    else -> topic?.available ?: subject?.available
                }
            return RuleStock(subjectGone, topicGone, levels, stock)
        }
    }
}

/** The levels of a school rule, in the web's order (DIFFICULTY_LABELS). */
object PracticeLevel {
    const val EASY = "easy"
    const val MEDIUM = "medium"
    const val HARD = "hard"
    val ALL = listOf(EASY, MEDIUM, HARD)
}
