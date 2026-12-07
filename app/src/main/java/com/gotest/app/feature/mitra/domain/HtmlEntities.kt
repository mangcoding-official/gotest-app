package com.gotest.app.feature.mitra.domain

/**
 * Character references of the HTML the server keeps (PHP `saveHTML`): numeric ones of any character and the named ones
 * it writes. A named reference outside [NAMED] is unknown, so text holding one is never turned into plain text.
 */
object HtmlEntities {
    private val REFERENCE = Regex("""&(#[0-9]{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z][a-zA-Z0-9]{0,31});""")

    private val NAMED: Map<String, String> =
        mapOf(
            "amp" to "&",
            "lt" to "<",
            "gt" to ">",
            "quot" to "\"",
            "apos" to "'",
            "nbsp" to "\u00A0",
            "hellip" to "\u2026",
            "ndash" to "\u2013",
            "mdash" to "\u2014",
            "lsquo" to "\u2018",
            "rsquo" to "\u2019",
            "ldquo" to "\u201C",
            "rdquo" to "\u201D",
            "laquo" to "\u00AB",
            "raquo" to "\u00BB",
            "times" to "\u00D7",
            "divide" to "\u00F7",
            "deg" to "\u00B0",
            "plusmn" to "\u00B1",
            "middot" to "\u00B7",
            "bull" to "\u2022",
            "copy" to "\u00A9",
            "reg" to "\u00AE",
        )

    /** [text] with every reference decoded, or null when it holds an unknown one or a character that cannot exist. */
    fun decode(text: String): String? {
        if ('&' !in text) return text
        var known = true
        val decoded =
            REFERENCE.replace(text) { match ->
                val value = reference(match.groupValues[1])
                if (value == null) known = false
                value ?: match.value
            }
        // A bare "&" not followed by a reference stays as typed, as a browser reads it.
        return decoded.takeIf { known }
    }

    /** Text for HTML: `&`, `<`, `>` escaped, a no-break space as `&nbsp;`. */
    fun encode(text: String): String =
        buildString(text.length) {
            text.forEach { char ->
                when (char) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '\u00A0' -> append("&nbsp;")
                    else -> append(char)
                }
            }
        }

    private fun reference(name: String): String? =
        if (name.startsWith("#")) {
            val code =
                if (name.length > 1 && (name[1] == 'x' || name[1] == 'X')) {
                    name.drop(2).toIntOrNull(HEX)
                } else {
                    name.drop(1).toIntOrNull()
                }
            code?.takeIf { it in 1..MAX_CODE_POINT && it !in SURROGATES }?.let { String(Character.toChars(it)) }
        } else {
            NAMED[name]
        }

    private const val HEX = 16
    private const val MAX_CODE_POINT = 0x10FFFF
    private val SURROGATES = 0xD800..0xDFFF
}
