package com.gotest.app.feature.mitra.domain

/*
 * The basic formatting a question may be written with on a phone (API-K11 = B, Ardy 15 November 2026): bold, italic,
 * underline, bulleted and numbered lists, and pictures. Formulas, tables, and any other formatting stay on gotest.id;
 * a field holding them is never turned into a [RichDoc] (see [RichHtml.support]), so it is never changed here.
 */

/** How a line of a [RichDoc] starts: a new paragraph, a line break in the one above, or an item of a list. */
enum class LineKind { Paragraph, Break, Bullet, Numbered }

/** The marks of a character, as bits. */
object RichMark {
    const val BOLD = 1
    const val ITALIC = 2
    const val UNDERLINE = 4
}

/** Where a picture sits in [RichDoc.text]; its `<img>` tag is kept in [RichDoc.images]. */
const val IMAGE_CHAR = '\uFFFC'

/**
 * A field as the phone edits it: the text with one `\n` between lines, the marks of each character, the kind of each
 * line, and the pictures as their tags exactly as the server keeps them (one [IMAGE_CHAR] each, in order).
 */
data class RichDoc(
    val text: String = "",
    val marks: List<Int> = emptyList(),
    val lines: List<LineKind> = listOf(LineKind.Paragraph),
    val images: List<String> = emptyList(),
) {
    /** Nothing written and no picture. */
    val isEmpty: Boolean get() = text.all { it == '\n' || it.isWhitespace() }

    /** The line of the character at [index]. */
    fun lineAt(index: Int): Int = (0 until index.coerceIn(0, text.length)).count { text[it] == '\n' }

    /**
     * The field after the text field changed to [typed]: the changed part is found by what stays the same at both ends,
     * new characters take [typing], new lines the kind of the line they split (a list stays a list), and a picture
     * keeps its tag while its mark stays. A pasted [IMAGE_CHAR] is dropped.
     */
    fun edit(
        typed: String,
        typing: Int,
    ): RichDoc {
        val next = typed.replace("\r\n", "\n").replace('\r', '\n')
        if (next == text) return this
        val shortest = minOf(text.length, next.length)
        var prefix = 0
        while (prefix < shortest && text[prefix] == next[prefix]) prefix++
        var suffix = 0
        while (suffix < shortest - prefix && text[text.length - 1 - suffix] == next[next.length - 1 - suffix]) suffix++
        val before = text.substring(0, prefix)
        val removed = text.substring(prefix, text.length - suffix)
        val inserted = next.substring(prefix, next.length - suffix).filter { it != IMAGE_CHAR }
        val line = before.count { it == '\n' }
        val split = lines[line].let { if (it == LineKind.Break) LineKind.Paragraph else it }
        val imagesBefore = before.count { it == IMAGE_CHAR }
        return RichDoc(
            text = before + inserted + text.substring(text.length - suffix),
            marks = marks.take(prefix) + inserted.map { if (it == '\n') 0 else typing } + marks.takeLast(suffix),
            lines =
                lines.take(line + 1) + List(inserted.count { it == '\n' }) { split } +
                    lines.drop(line + 1 + removed.count { it == '\n' }),
            images = images.take(imagesBefore) + images.drop(imagesBefore + removed.count { it == IMAGE_CHAR }),
        )
    }

    /** The marks every character from [start] to [end] has; at a cursor, those of the character before it. */
    fun marksAt(
        start: Int,
        end: Int,
    ): Int {
        if (start >= end) {
            val before = start - 1
            return if (before in text.indices && text[before] != '\n') marks[before] else 0
        }
        val chosen = (start until end.coerceAtMost(text.length)).filter { text[it] != '\n' }
        return if (chosen.isEmpty()) 0 else chosen.fold(ALL_MARKS) { all, index -> all and marks[index] }
    }

    /** Bold, italic, or underline on from [start] to [end], or off when all of it has [mark] already. */
    fun toggleMark(
        start: Int,
        end: Int,
        mark: Int,
    ): RichDoc {
        if (start >= end) return this
        val on = marksAt(start, end) and mark == 0
        val range = start until end.coerceAtMost(text.length)
        return copy(
            marks =
                marks.mapIndexed { index, value ->
                    when {
                        index !in range || text[index] == '\n' -> value
                        on -> value or mark
                        else -> value and mark.inv()
                    }
                },
        )
    }

    /** The lines from [start] to [end] become [kind], or paragraphs again when they all are [kind] already. */
    fun setLines(
        start: Int,
        end: Int,
        kind: LineKind,
    ): RichDoc {
        val range = lineAt(start)..lineAt(maxOf(start, end))
        val target = if (range.all { lines[it] == kind }) LineKind.Paragraph else kind
        return copy(lines = lines.mapIndexed { index, value -> if (index in range) target else value })
    }

    /** A picture at [at], kept as [tag]. */
    fun insertImage(
        at: Int,
        tag: String,
    ): RichDoc {
        val place = at.coerceIn(0, text.length)
        val before = text.substring(0, place).count { it == IMAGE_CHAR }
        return copy(
            text = text.substring(0, place) + IMAGE_CHAR + text.substring(place),
            marks = marks.take(place) + 0 + marks.drop(place),
            images = images.take(before) + tag + images.drop(before),
        )
    }

    /** Without its [index]th picture. */
    fun removeImage(index: Int): RichDoc {
        val at = text.indices.filter { text[it] == IMAGE_CHAR }.getOrNull(index) ?: return this
        return copy(
            text = text.removeRange(at, at + 1),
            marks = marks.take(at) + marks.drop(at + 1),
            images = images.filterIndexed { position, _ -> position != index },
        )
    }

    /** The addresses of the pictures, in order, to show them under the field. */
    fun imageSources(): List<String> = images.map { RichHtml.source(it).orEmpty() }

    fun toHtml(): String = RichHtml.write(this)

    companion object {
        private const val ALL_MARKS = RichMark.BOLD or RichMark.ITALIC or RichMark.UNDERLINE
    }
}
