package com.gotest.app.feature.mitra.domain

/**
 * The instructions of a paper typed as plain text in the app: a paragraph a line, as the web's editor keeps them
 * (`<p>…</p>`). Instructions with formatting, images, or formulas are written on gotest.id, where the editor keeps them.
 */
object ExamInstructions {
    private val PARAGRAPHS = Regex("""^(<p>[^<]*</p>)*$""")
    private val PARAGRAPH = Regex("""<p>([^<]*)</p>""")

    /** The plain text of [html], or null when it holds more than paragraphs of text. Empty for none. */
    fun plain(html: String?): String? {
        val trimmed = html?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        if (!PARAGRAPHS.matches(trimmed)) return null
        return PARAGRAPH.findAll(trimmed).joinToString("\n") { unescape(it.groupValues[1]) }
    }

    /** Typed text as paragraphs; null for nothing, which the server keeps as no instructions. */
    fun html(text: String): String? =
        text
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .takeIf { it.isNotEmpty() }
            ?.joinToString("") { "<p>${escape(it)}</p>" }

    private fun escape(text: String): String =
        text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

    private fun unescape(text: String): String =
        text
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&amp;", "&")
}
