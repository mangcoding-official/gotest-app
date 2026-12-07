package com.gotest.app.feature.mitra.ui.exams

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.gotest.app.R
import com.gotest.app.core.designsystem.component.GotestFilterPill
import com.gotest.app.core.designsystem.theme.GotestTheme
import com.gotest.app.feature.mitra.domain.LineKind
import com.gotest.app.feature.mitra.domain.RichDoc
import com.gotest.app.feature.mitra.domain.RichField
import com.gotest.app.feature.mitra.domain.RichMark
import com.gotest.app.feature.mitra.ui.people.FieldError

/** What a field with formatting says: its label, placeholder, and the server's messages under it. */
data class RichFieldSpec(
    val label: String? = null,
    val placeholder: String = "",
    val errors: List<String> = emptyList(),
    /** A short field (an option, a statement) is lower. */
    val compact: Boolean = false,
)

/**
 * A text field with basic formatting (API-K11 = B): Tebal, Miring, Garis bawah, the two lists, and Gambar, which picks
 * a picture for the cursor ([onPickImage] with its place, null hides it). The text and its marks live in [field]; the
 * pictures show under the field, each with Hapus gambar. [uploading] shows "Mengunggah..." on Gambar.
 */
@Composable
fun RichTextField(
    field: RichField,
    onChange: (RichField) -> Unit,
    spec: RichFieldSpec,
    modifier: Modifier = Modifier,
    onPickImage: ((at: Int) -> Unit)? = null,
    uploading: Boolean = false,
) {
    val editor = rememberRichEditor(field.doc)
    editor.adopt(field.doc)
    val change = { doc: RichDoc -> onChange(field.with(editor.emit(doc))) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs)) {
        spec.label?.let {
            Text(text = it, style = MaterialTheme.typography.labelLarge, color = GotestTheme.colors.textPrimary)
        }
        RichToolbar(editor, change, onPickImage, uploading)
        RichBox(editor, spec, change)
        RichPictures(editor.doc, onRemove = { change(editor.doc.removeImage(it)) })
        spec.errors.forEach { FieldError(it) }
    }
}

/** The field's own copy of what is typed, so a change on its way to the page is not undone by an older one. */
private class RichEditorState(
    start: RichDoc,
) {
    var doc by mutableStateOf(start)
    var value by mutableStateOf(TextFieldValue(start.text))
    var typing by mutableIntStateOf(0)
    private val sent = ArrayDeque<RichDoc>().apply { addLast(start) }

    fun emit(next: RichDoc): RichDoc {
        doc = next
        if (value.text != next.text) value = value.copy(text = next.text, selection = clamp(value.selection, next))
        sent.addLast(next)
        if (sent.size > HISTORY) sent.removeFirst()
        return next
    }

    /** A doc the page changed itself (a picture put in after its upload) replaces what is typed. */
    fun adopt(outside: RichDoc) {
        if (outside == doc || outside in sent) return
        val grown = outside.text.length - doc.text.length
        doc = outside
        val end = (value.selection.end + grown.coerceAtLeast(0)).coerceIn(0, outside.text.length)
        value = TextFieldValue(outside.text, TextRange(end))
        sent.addLast(outside)
    }

    fun type(next: TextFieldValue): RichDoc? {
        val changed = next.text != value.text
        value = next
        if (!changed) typing = doc.marksAt(next.selection.min, next.selection.max)
        return if (changed) doc.edit(next.text, typing) else null
    }

    private fun clamp(
        selection: TextRange,
        next: RichDoc,
    ) = TextRange(selection.start.coerceAtMost(next.text.length), selection.end.coerceAtMost(next.text.length))

    private companion object {
        const val HISTORY = 8
    }
}

@Composable
private fun rememberRichEditor(start: RichDoc): RichEditorState = remember { RichEditorState(start) }

@Composable
private fun RichToolbar(
    editor: RichEditorState,
    change: (RichDoc) -> Unit,
    onPickImage: ((Int) -> Unit)?,
    uploading: Boolean,
) {
    val selection = editor.value.selection
    val doc = editor.doc
    val marks = if (selection.collapsed) editor.typing else doc.marksAt(selection.min, selection.max)
    val line = doc.lines.getOrElse(doc.lineAt(selection.min)) { LineKind.Paragraph }
    val mark = { bit: Int ->
        if (selection.collapsed) {
            editor.typing = editor.typing xor bit
        } else {
            change(doc.toggleMark(selection.min, selection.max, bit))
        }
    }
    val list = { kind: LineKind -> change(doc.setLines(selection.min, selection.max, kind)) }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(GotestTheme.spacing.xs),
    ) {
        ToolPill("B", stringResource(R.string.editor_bold), marks and RichMark.BOLD != 0) { mark(RichMark.BOLD) }
        ToolPill("I", stringResource(R.string.editor_italic), marks and RichMark.ITALIC != 0) { mark(RichMark.ITALIC) }
        ToolPill("U", stringResource(R.string.editor_underline), marks and RichMark.UNDERLINE != 0) {
            mark(RichMark.UNDERLINE)
        }
        ToolPill("•", stringResource(R.string.editor_bullets), line == LineKind.Bullet) { list(LineKind.Bullet) }
        ToolPill("1.", stringResource(R.string.editor_numbers), line == LineKind.Numbered) { list(LineKind.Numbered) }
        if (onPickImage != null) {
            val text = stringResource(if (uploading) R.string.editor_picture_uploading else R.string.editor_picture)
            ToolPill(text, stringResource(R.string.editor_picture_insert), false) {
                if (!uploading) onPickImage(selection.max)
            }
        }
    }
}

@Composable
private fun ToolPill(
    text: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    GotestFilterPill(
        text = text,
        selected = selected,
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
    )
}

@Composable
private fun RichBox(
    editor: RichEditorState,
    spec: RichFieldSpec,
    change: (RichDoc) -> Unit,
) {
    val colors = GotestTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = MaterialTheme.shapes.small
    val border =
        when {
            spec.errors.isNotEmpty() -> colors.borderDanger
            focused -> colors.borderFocus
            else -> colors.borderSubtle
        }
    val style = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary)
    val height = GotestTheme.sizes.inputHeight * if (spec.compact) 1 else 2
    BasicTextField(
        value = editor.value,
        onValueChange = { next -> editor.type(next)?.let(change) },
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = height)
                .background(colors.bgApp, shape)
                .border(GotestTheme.sizes.strokeThin, border, shape),
        textStyle = style,
        cursorBrush = SolidColor(colors.borderFocus),
        visualTransformation = RichTransformation(editor.doc, colors.textSecondary),
        interactionSource = interaction,
        decorationBox = { inner ->
            Box(modifier = Modifier.padding(GotestTheme.spacing.md)) {
                if (editor.value.text.isEmpty()) {
                    Text(text = spec.placeholder, style = style.copy(color = colors.textSecondary))
                }
                inner()
            }
        },
    )
}
