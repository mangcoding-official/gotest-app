package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestButton
import com.gotest.app.core.designsystem.component.GotestButtonSize
import com.gotest.app.core.designsystem.component.GotestButtonVariant
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.IMAGE_CHAR
import com.gotest.app.feature.mitra.domain.LineKind
import com.gotest.app.feature.mitra.domain.RichDoc
import com.gotest.app.feature.mitra.domain.RichMark
import com.gotest.app.feature.mitra.ui.people.Body
import com.gotest.app.feature.ruang.ui.work.ExamImage

/**
 * Shows a [RichDoc] in its text field: the marks as bold, italic, and underline, "•" or "1." before list items, and a
 * picture's place as "[Gambar]" mark (one character, so the cursor stays where the text is).
 */
class RichTransformation(
    private val doc: RichDoc,
    private val prefixColor: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (text.text != doc.text) return TransformedText(text, OffsetMapping.Identity)
        val prefixes = prefixes(doc.lines)
        val starts = IntArray(prefixes.size)
        val out = AnnotatedString.Builder()
        var offset = 0
        doc.text.split('\n').forEachIndexed { index, line ->
            if (index > 0) out.append('\n')
            starts[index] = offset
            if (prefixes[index].isNotEmpty()) {
                out.pushStyle(SpanStyle(color = prefixColor))
                out.append(prefixes[index])
                out.pop()
            }
            appendLine(out, offset, line.length)
            offset += line.length + 1
        }
        return TransformedText(out.toAnnotatedString(), PrefixMapping(starts, prefixes.map { it.length }.toIntArray()))
    }

    private fun appendLine(
        out: AnnotatedString.Builder,
        start: Int,
        length: Int,
    ) {
        for (index in start until start + length) {
            val mark = doc.marks.getOrElse(index) { 0 }
            val char = doc.text[index]
            if (mark != 0) out.pushStyle(style(mark))
            out.append(if (char == IMAGE_CHAR) PICTURE else char)
            if (mark != 0) out.pop()
        }
    }

    override fun equals(other: Any?): Boolean = other is RichTransformation && other.doc == doc

    override fun hashCode(): Int = doc.hashCode()

    private companion object {
        const val PICTURE = '▣'

        fun style(mark: Int) =
            SpanStyle(
                fontWeight = if (mark and RichMark.BOLD != 0) FontWeight.Bold else null,
                fontStyle = if (mark and RichMark.ITALIC != 0) FontStyle.Italic else null,
                textDecoration = if (mark and RichMark.UNDERLINE != 0) TextDecoration.Underline else null,
            )

        /** "• " before a bulleted item, "1. " before a numbered one (counting on until another kind starts). */
        fun prefixes(lines: List<LineKind>): List<String> {
            var number = 0
            var list: LineKind? = null
            return lines.map { kind ->
                when (kind) {
                    LineKind.Bullet -> {
                        list = kind
                        "• "
                    }

                    LineKind.Numbered -> {
                        number = if (list == LineKind.Numbered) number + 1 else 1
                        list = kind
                        "$number. "
                    }

                    LineKind.Break -> {
                        if (list != null) "   " else ""
                    }

                    LineKind.Paragraph -> {
                        list = null
                        ""
                    }
                }
            }
        }
    }
}

/** The offsets of a text with [lengths] characters put before the lines that start at [starts]. */
private class PrefixMapping(
    private val starts: IntArray,
    private val lengths: IntArray,
) : OffsetMapping {
    override fun originalToTransformed(offset: Int): Int {
        var added = 0
        for (line in starts.indices) if (starts[line] <= offset) added += lengths[line]
        return offset + added
    }

    override fun transformedToOriginal(offset: Int): Int {
        var added = 0
        for (line in starts.indices) {
            val shown = starts[line] + added
            if (offset < shown) break
            if (offset < shown + lengths[line]) return starts[line]
            added += lengths[line]
        }
        return (offset - added).coerceAtLeast(0)
    }
}

/** The pictures of a field, in order, each with Hapus gambar. */
@Composable
fun RichPictures(
    doc: RichDoc,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sources = doc.imageSources()
    if (sources.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        sources.forEachIndexed { index, source ->
            val name = stringResource(R.string.editor_picture_n, index + 1)
            Body(name)
            ExamImage(url = source, description = name, modifier = Modifier.heightIn(max = PICTURE_HEIGHT.dp))
            GotestButton(
                text = stringResource(R.string.editor_picture_remove),
                onClick = { onRemove(index) },
                variant = GotestButtonVariant.Text,
                size = GotestButtonSize.Small,
                contentColor = GotestTheme.colors.statusDanger,
            )
        }
    }
}

private const val PICTURE_HEIGHT = 160
