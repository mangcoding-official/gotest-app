package com.gotest.app.feature.mitra.domain

/**
 * The instructions of a paper typed as plain text in the app: a paragraph a line, as the web's editor keeps them
 * (`<p>…</p>`). Instructions with formatting, images, or formulas are written on gotest.id.
 */
object ExamInstructions {
    private val PARAGRAPHS = Regex("""^(<p>[^<]*</p>)*$""")
    private val PARAGRAPH = Regex("""<p>([^<]*)</p>""")

    /**
     * The plain text of [html], or null when it holds more than paragraphs of text, or a character reference the app
     * does not know (then the instructions are sent back as they are and changed on gotest.id). Empty for none.
     */
    fun plain(html: String?): String? {
        val trimmed = html?.trim().orEmpty()
        val lines =
            if (PARAGRAPHS.matches(trimmed)) {
                PARAGRAPH.findAll(trimmed).map { HtmlEntities.decode(it.groupValues[1]) }.toList()
            } else {
                listOf(null)
            }
        // A no-break space reads as a space once typed again.
        return when {
            trimmed.isEmpty() -> ""
            lines.any { it == null } -> null
            else -> lines.joinToString("\n") { it.orEmpty().replace('\u00A0', ' ') }
        }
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
}
