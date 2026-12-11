package com.gotest.app.feature.practice.ui.result

import androidx.compose.runtime.Immutable
import com.gotest.app.feature.practice.domain.ReviewItem

/** One row of "Hasil per topik": how many questions of a topic were right. */
@Immutable
data class TopicResult(
    val topic: String,
    val correct: Int,
    val total: Int,
) {
    val ratio: Float get() = if (total > 0) correct.toFloat() / total else 0f
}

/**
 * "Hasil per topik" of a Latihan (T-065 B6), counted from each question's `topic_name`, `is_correct`
 * and `is_empty`. A question without a topic counts under [generalTopic]. Lowest result first; topics
 * with the same result keep the order they first appear in. Empty when there is only one topic.
 */
fun topicResults(
    items: List<ReviewItem>,
    generalTopic: String,
): List<TopicResult> {
    val grouped = items.groupBy { it.topicName?.trim()?.takeIf(String::isNotEmpty) ?: generalTopic }
    return if (grouped.size < 2) {
        emptyList()
    } else {
        grouped
            .map { (topic, questions) ->
                TopicResult(
                    topic = topic,
                    correct = questions.count { !it.isEmpty && it.isCorrect == true },
                    total = questions.size,
                )
            }.sortedBy { it.ratio }
    }
}
