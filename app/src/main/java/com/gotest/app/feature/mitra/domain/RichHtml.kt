package com.gotest.app.feature.mitra.domain

/** Whether a field of a question may be changed on a phone. */
enum class RichSupport {
    /** Text with basic formatting and pictures only. */
    Editable,

    /** It holds a formula: "Ubah rumus di gotest.id". */
    Formula,

    /** It holds a table or other formatting the phone does not write: changed on gotest.id. */
    Other,
}

/**
 * The HTML of a field (cleaned by the server's RichTextSanitizer) read into a [RichDoc] and written back. Reading
 * accepts only what a [RichDoc] holds without loss: paragraphs, line breaks, bulleted and numbered lists without
 * nesting, `strong`/`b`, `em`/`i`, `u`, pictures, and the character references [HtmlEntities] knows, all without
 * attributes (a picture keeps its whole tag). Anything else, such as a formula, a table, `sub`, a link, or an
 * aligned paragraph, makes it unreadable, so the field stays as it is.
 */
object RichHtml {
    private val FORMULA = Regex("""data-type\s*=\s*["'](inline|block)-math["']|data-latex""", RegexOption.IGNORE_CASE)

    /**
     * A formula still written as text, which the web's editor turns into a formula when it opens the field
     * (`migrateMathStrings`: `$...$` not around a number alone, so `$$...$$` too), or `\(...\)` and `\[...\]`. Read
     * within one run of text between tags, as the web reads one text node.
     */
    private val TEXT_FORMULA =
        Regex("""\$(?!\d+\$)[^<>]+?\$(?!\d)|\\\([^<>]+?\\\)|\\\[[^<>]+?\\]""")
    private val SOURCE = Regex("""\ssrc\s*=\s*("([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)
    private val MARK_TAGS =
        mapOf(
            "strong" to RichMark.BOLD,
            "b" to RichMark.BOLD,
            "em" to RichMark.ITALIC,
            "i" to RichMark.ITALIC,
            "u" to RichMark.UNDERLINE,
        )
    private val OPEN = listOf(RichMark.BOLD to "strong", RichMark.ITALIC to "em", RichMark.UNDERLINE to "u")

    fun support(html: String?): RichSupport =
        when {
            html.isNullOrBlank() -> RichSupport.Editable
            hasFormula(html) -> RichSupport.Formula
            parse(html) == null -> RichSupport.Other
            else -> RichSupport.Editable
        }

    /** [html] as a [RichDoc], or null when it holds anything a [RichDoc] cannot keep. */
    fun parse(html: String?): RichDoc? {
        val source = html.orEmpty()
        val nodes = if (IMAGE_CHAR in source || hasFormula(source)) null else HtmlTree.parse(source)
        return when {
            source.isBlank() -> RichDoc()
            nodes == null -> null
            else -> DocBuilder().takeIf { it.blocks(nodes) }?.build()
        }
    }

    /** A formula, as a node or as text; text is also read with its references decoded (`&#36;` is `$`). */
    private fun hasFormula(html: String): Boolean =
        FORMULA.containsMatchIn(html) ||
            TEXT_FORMULA.containsMatchIn(html) ||
            HtmlEntities.decode(html)?.let { TEXT_FORMULA.containsMatchIn(it) } == true

    /** The address in a picture's tag. */
    fun source(tag: String): String? =
        SOURCE.find(tag)?.let { match ->
            val raw =
                match.groupValues
                    .drop(2)
                    .firstOrNull { it.isNotEmpty() }
                    .orEmpty()
            HtmlEntities.decode(raw) ?: raw
        }

    /** The tag of a picture uploaded from the phone (the server answers `/storage/…`). */
    fun imageTag(url: String): String = "<img src=\"${HtmlEntities.encode(url).replace("\"", "&quot;")}\">"

    /** [doc] as the web's editor writes it: `<p>`, `<br>`, `<ul>`/`<ol>` with `<li><p>`; empty for nothing. */
    fun write(doc: RichDoc): String {
        if (doc.text.isEmpty() && doc.lines.size == 1) return ""
        val out = StringBuilder()
        var open: String? = null
        var offset = 0
        var image = 0
        doc.text.split('\n').forEachIndexed { index, line ->
            open = startLine(out, open, doc.lines.getOrElse(index) { LineKind.Paragraph })
            image = inline(out, doc, offset until offset + line.length, image)
            offset += line.length + 1
        }
        return out.append(close(open)).toString()
    }

    /** Opens a line of [kind] after the block [open]; returns the block now open. */
    private fun startLine(
        out: StringBuilder,
        open: String?,
        kind: LineKind,
    ): String {
        val list = if (kind == LineKind.Bullet) "ul" else "ol"
        return when {
            kind == LineKind.Break && open != null -> {
                out.append("<br>")
                open
            }

            kind == LineKind.Paragraph || kind == LineKind.Break -> {
                out.append(close(open)).append("<p>")
                "p"
            }

            open == list -> {
                out.append("</p></li><li><p>")
                list
            }

            else -> {
                out
                    .append(close(open))
                    .append("<")
                    .append(list)
                    .append("><li><p>")
                list
            }
        }
    }

    private fun close(open: String?): String =
        when (open) {
            null -> ""
            "p" -> "</p>"
            else -> "</p></li></$open>"
        }

    /** One line's characters with their marks; returns the index of the next picture. */
    private fun inline(
        out: StringBuilder,
        doc: RichDoc,
        range: IntRange,
        firstImage: Int,
    ): Int {
        var image = firstImage
        var current = 0
        for (index in range) {
            val mark = doc.marks.getOrElse(index) { 0 }
            if (mark != current) {
                closeMarks(out, current)
                OPEN.filter { mark and it.first != 0 }.forEach { out.append("<").append(it.second).append(">") }
                current = mark
            }
            val char = doc.text[index]
            if (char == IMAGE_CHAR) {
                out.append(doc.images.getOrElse(image) { "" })
                image++
            } else {
                out.append(HtmlEntities.encode(char.toString()))
            }
        }
        closeMarks(out, current)
        return image
    }

    private fun closeMarks(
        out: StringBuilder,
        marks: Int,
    ) {
        OPEN.reversed().filter { marks and it.first != 0 }.forEach { out.append("</").append(it.second).append(">") }
    }

    /** The mark of an inline formatting tag, or null for any other tag. */
    internal fun markOf(name: String): Int? = MARK_TAGS[name]
}

/** Builds a [RichDoc] from the tree of a field; each step answers false for what a [RichDoc] cannot keep. */
private class DocBuilder {
    private val text = StringBuilder()
    private val marks = mutableListOf<Int>()
    private val lines = mutableListOf<LineKind>()
    private val images = mutableListOf<String>()

    fun build(): RichDoc =
        if (lines.isEmpty()) RichDoc() else RichDoc(text.toString(), marks.toList(), lines.toList(), images.toList())

    private fun startLine(kind: LineKind) {
        if (lines.isNotEmpty()) {
            text.append('\n')
            marks.add(0)
        }
        lines.add(kind)
    }

    /** The top of the field: paragraphs, lists, and loose inline content, which counts as a paragraph. */
    fun blocks(nodes: List<HtmlNode>): Boolean {
        var loose = false
        // The list just before, with only spaces between: a second list of its kind would be written into it.
        var lastList: String? = null
        return nodes.all { node ->
            val block = node as? HtmlNode.Element
            when {
                node is HtmlNode.Text && node.value.isBlank() && !loose -> {
                    true
                }

                block != null && block.name == "p" -> {
                    loose = false
                    lastList = null
                    startLine(LineKind.Paragraph)
                    block.attributes.isEmpty() && block.children.all { inline(it, 0) }
                }

                block != null && (block.name == "ul" || block.name == "ol") -> {
                    loose = false
                    val follows = block.name == lastList
                    lastList = block.name
                    !follows && list(block)
                }

                else -> {
                    if (!loose) startLine(LineKind.Paragraph)
                    loose = true
                    lastList = null
                    inline(node, 0)
                }
            }
        }
    }

    private fun list(node: HtmlNode.Element): Boolean {
        if (node.attributes.isNotEmpty() || node.children.none { it is HtmlNode.Element }) return false
        val kind = if (node.name == "ul") LineKind.Bullet else LineKind.Numbered
        return node.children.all { child ->
            when {
                child is HtmlNode.Text -> child.value.isBlank()
                child is HtmlNode.Element && child.name == "li" && child.attributes.isEmpty() -> item(child, kind)
                else -> false
            }
        }
    }

    /**
     * A list item: one paragraph, or inline content with no paragraph. Two paragraphs, or a paragraph with anything
     * beside it, would be written back as one paragraph, so such an item is not read.
     */
    private fun item(
        node: HtmlNode.Element,
        kind: LineKind,
    ): Boolean {
        val content = node.children.filterNot { it is HtmlNode.Text && it.value.isBlank() }
        val paragraph = content.singleOrNull() as? HtmlNode.Element
        startLine(kind)
        return when {
            paragraph != null && paragraph.name == "p" -> {
                paragraph.attributes.isEmpty() && paragraph.children.all { inline(it, 0) }
            }

            content.any { it is HtmlNode.Element && it.name == "p" } -> {
                false
            }

            else -> {
                node.children.all { inline(it, 0) }
            }
        }
    }

    private fun inline(
        node: HtmlNode,
        mark: Int,
    ): Boolean =
        when (node) {
            is HtmlNode.Text -> {
                node.value.forEach { char ->
                    text.append(if (char == '\n' || char == '\r' || char == '\t') ' ' else char)
                    marks.add(mark)
                }
                true
            }

            is HtmlNode.Element -> {
                element(node, mark)
            }
        }

    private fun element(
        node: HtmlNode.Element,
        mark: Int,
    ): Boolean {
        val own = RichHtml.markOf(node.name)
        return when {
            node.name == "img" -> {
                text.append(IMAGE_CHAR)
                marks.add(mark)
                images.add(node.raw)
                RichHtml.source(node.raw) != null
            }

            node.name == "br" && node.attributes.isEmpty() -> {
                startLine(LineKind.Break)
                true
            }

            own != null && node.attributes.isEmpty() -> {
                node.children.all { inline(it, mark or own) }
            }

            else -> {
                false
            }
        }
    }
}
