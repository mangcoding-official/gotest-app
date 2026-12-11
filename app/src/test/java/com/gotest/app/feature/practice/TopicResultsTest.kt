package com.gotest.app.feature.practice

import com.gotest.app.feature.practice.domain.ReviewItem
import com.gotest.app.feature.practice.ui.result.TopicResult
import com.gotest.app.feature.practice.ui.result.topicResults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TopicResultsTest {
    private var nextId = 1L

    private fun item(
        topic: String?,
        correct: Boolean?,
        empty: Boolean = false,
    ) = ReviewItem(
        id = nextId,
        displayOrder = (nextId++).toInt(),
        topicName = topic,
        isCorrect = correct,
        isEmpty = empty,
    )

    @Test
    fun `counts right answers per topic, lowest result first`() {
        val items =
            listOf(
                item("Deduktif", true),
                item("Induktif", false),
                item("Deduktif", true),
                item("Induktif", true),
                item("Induktif", null, empty = true),
                item("Kuantitatif", false),
            )

        val result = topicResults(items, generalTopic = "Umum")

        assertEquals(
            listOf(
                TopicResult("Kuantitatif", correct = 0, total = 1),
                TopicResult("Induktif", correct = 1, total = 3),
                TopicResult("Deduktif", correct = 2, total = 2),
            ),
            result,
        )
    }

    @Test
    fun `an empty question never counts as right`() {
        val items = listOf(item("A", true, empty = true), item("B", true))

        assertEquals(TopicResult("A", correct = 0, total = 1), topicResults(items, "Umum").first())
    }

    @Test
    fun `equal results keep the order the topics first appear in`() {
        val items = listOf(item("B", false), item("A", false), item("C", true))

        assertEquals(listOf("B", "A", "C"), topicResults(items, "Umum").map { it.topic })
    }

    @Test
    fun `questions without a topic count under the general topic`() {
        val items = listOf(item(null, true), item("  ", false), item("Aljabar", true))

        val result = topicResults(items, generalTopic = "Umum")

        assertEquals(listOf(TopicResult("Umum", 1, 2), TopicResult("Aljabar", 1, 1)), result)
    }

    @Test
    fun `hidden when there is only one topic`() {
        val items = listOf(item(" Aljabar ", true), item("Aljabar", false))

        assertTrue(topicResults(items, "Umum").isEmpty())
        assertTrue(topicResults(emptyList(), "Umum").isEmpty())
    }
}
