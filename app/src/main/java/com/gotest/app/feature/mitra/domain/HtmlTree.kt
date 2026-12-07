package com.gotest.app.feature.mitra.domain

/** A node of a field's HTML: text with its references decoded, or an element with its tag kept as written. */
sealed interface HtmlNode {
    data class Text(
        val value: String,
    ) : HtmlNode

    data class Element(
        val name: String,
        val attributes: Map<String, String>,
        /** The opening tag exactly as written, so a picture goes back unchanged. */
        val raw: String,
        val children: List<HtmlNode> = emptyList(),
    ) : HtmlNode
}

/**
 * A small reader of the HTML the server keeps: tags, attributes, text, and comments, nothing guessed. It answers null
 * for a tag that does not close in order, an unknown character reference, or a broken tag, so a field it cannot read
 * exactly is never changed.
 */
object HtmlTree {
    private val VOID = setOf("br", "img", "hr", "col", "wbr")
    private const val ATTRIBUTE_SOURCE = """\s+[^\s"'>/=]+(?:\s*=\s*(?:"[^"]*"|'[^']*'|[^\s"'=<>`]+))?"""
    private val TAG = Regex("""<(/?)([a-zA-Z][a-zA-Z0-9]*)((?:$ATTRIBUTE_SOURCE)*)\s*(/?)>""")
    private val ATTRIBUTE = Regex("""([^\s"'>/=]+)(?:\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+)))?""")

    private class Open(
        val name: String,
        val attributes: Map<String, String>,
        val raw: String,
        val children: MutableList<HtmlNode> = mutableListOf(),
    )

    fun parse(html: String): List<HtmlNode>? {
        val root = Open("", emptyMap(), "")
        val stack = ArrayDeque<Open>().apply { addLast(root) }
        var at = 0
        while (at < html.length) {
            at =
                when {
                    html.startsWith("<!--", at) -> html.indexOf("-->", at).takeIf { it >= 0 }?.plus(COMMENT_END)
                    html[at] == '<' -> tag(html, at, stack)
                    else -> text(html, at, stack.last())
                } ?: return null
        }
        return if (stack.size == 1) root.children.toList() else null
    }

    private fun text(
        html: String,
        at: Int,
        parent: Open,
    ): Int? {
        val end = html.indexOf('<', at).let { if (it < 0) html.length else it }
        val value = HtmlEntities.decode(html.substring(at, end)) ?: return null
        parent.children.add(HtmlNode.Text(value))
        return end
    }

    /** One tag at [at]: the offset after it, or null when it is broken or closes out of order. */
    private fun tag(
        html: String,
        at: Int,
        stack: ArrayDeque<Open>,
    ): Int? {
        val match = TAG.matchAt(html, at)
        val parts = match?.groups
        val name = parts?.get(NAME)?.value?.lowercase()
        val read =
            when {
                match == null || name == null -> {
                    false
                }

                parts[CLOSING]?.value == "/" -> {
                    close(name, stack)
                }

                else -> {
                    open(
                        name,
                        parts[ATTRIBUTES]?.value.orEmpty(),
                        match.value,
                        parts[SELF_CLOSING]?.value == "/",
                        stack,
                    )
                }
            }
        return if (read && match != null) at + match.value.length else null
    }

    private fun close(
        name: String,
        stack: ArrayDeque<Open>,
    ): Boolean {
        if (stack.size == 1 || stack.last().name != name) return false
        val done = stack.removeLast()
        stack.last().children.add(HtmlNode.Element(done.name, done.attributes, done.raw, done.children.toList()))
        return true
    }

    private fun open(
        name: String,
        source: String,
        raw: String,
        selfClosing: Boolean,
        stack: ArrayDeque<Open>,
    ): Boolean {
        val attributes = attributes(source) ?: return false
        if (name in VOID || selfClosing) {
            stack.last().children.add(HtmlNode.Element(name, attributes, raw))
        } else {
            stack.addLast(Open(name, attributes, raw))
        }
        return true
    }

    private fun attributes(source: String): Map<String, String>? {
        val found = mutableMapOf<String, String>()
        for (match in ATTRIBUTE.findAll(source)) {
            val raw =
                match.groupValues
                    .drop(2)
                    .firstOrNull { it.isNotEmpty() }
                    .orEmpty()
            found[match.groupValues[1].lowercase()] = HtmlEntities.decode(raw) ?: return null
        }
        return found
    }

    private const val COMMENT_END = 3
    private const val CLOSING = 1
    private const val NAME = 2
    private const val ATTRIBUTES = 3
    private const val SELF_CLOSING = 4
}
