package com.gotest.app.feature.mitra

import com.gotest.app.feature.mitra.domain.IMAGE_CHAR
import com.gotest.app.feature.mitra.domain.LineKind
import com.gotest.app.feature.mitra.domain.RichDoc
import com.gotest.app.feature.mitra.domain.RichField
import com.gotest.app.feature.mitra.domain.RichHtml
import com.gotest.app.feature.mitra.domain.RichMark
import com.gotest.app.feature.mitra.domain.RichSupport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** The basic formatting written on a phone (API-K11 = B): read, written back without loss, and edited. */
class RichHtmlTest {
    private fun parsed(html: String): RichDoc = checkNotNull(RichHtml.parse(html)) { html }

    @Test
    fun theWebEditorsHtmlGoesBackExactlyAsItCame() {
        val html =
            "<p>Hitung <strong>luas</strong> <em>segitiga</em> <u>ABC</u> <strong><em>sekarang</em></strong>.</p>" +
                "<ul><li><p>satu</p></li><li><p>dua<br>lanjut</p></li></ul><ol><li><p>a</p></li></ol>" +
                "<p>baris<br>baru</p><p></p><p>A &amp; B &lt; C&nbsp;D</p>" +
                "<p><img src=\"/storage/ujian/1/a.png\" loading=\"lazy\" style=\"max-width: 100%\"></p>"
        assertEquals(html, RichHtml.write(parsed(html)))
        assertEquals(RichSupport.Editable, RichHtml.support(html))
    }

    @Test
    fun otherSpellingsOfTheSameFormattingKeepTheirContent() {
        val loose = "<b>x</b> <i>y</i><ul>\n<li>a</li>\n</ul>Jakarta"
        val doc = parsed(loose)
        assertEquals("x y\na\nJakarta", doc.text)
        assertEquals(listOf(LineKind.Paragraph, LineKind.Bullet, LineKind.Paragraph), doc.lines)
        assertEquals(RichMark.BOLD, doc.marks[0])
        assertEquals(RichMark.ITALIC, doc.marks[2])
        // Written the web's way, it reads back as the same field.
        assertEquals(doc, parsed(doc.toHtml()))
        assertEquals("<p><strong>x</strong> <em>y</em></p><ul><li><p>a</p></li></ul><p>Jakarta</p>", doc.toHtml())
    }

    @Test
    fun aFormulaOrOtherFormattingIsNeverReadSoItIsNeverChanged() {
        val formula = "<p>Nilai <span data-type=\"inline-math\" data-latex=\"\\frac{1}{2}\"></span></p>"
        assertEquals(RichSupport.Formula, RichHtml.support(formula))
        assertNull(RichHtml.parse(formula))
        assertNull(RichField.of(formula))
        assertEquals(RichSupport.Formula, RichHtml.support("<div data-type=\"block-math\" data-latex=\"x^2\"></div>"))
        listOf(
            "<table><tbody><tr><td>1</td></tr></tbody></table>",
            "<p style=\"text-align: center\">tengah</p>",
            "<p>H<sub>2</sub>O</p>",
            "<p><a href=\"https://gotest.id\">tautan</a></p>",
            "<ul><li><p>a</p><ul><li><p>b</p></li></ul></li></ul>",
            "<p>&zwnj;tanda</p>",
            "<p>tidak ditutup",
            "<h2>Judul</h2>",
        ).forEach { html -> assertEquals(html, RichSupport.Other, RichHtml.support(html)) }
    }

    @Test
    fun aFormulaStillWrittenAsTextIsLeftToTheWebEditor() {
        listOf(
            "<p>Nilai \$x^2\$ adalah</p>",
            "<p>\$\$\\frac{1}{2}\$\$</p>",
            "<p>Jika \\(a+b\\) maka</p>",
            "<p>\\[a^2+b^2=c^2\\]</p>",
            "<ul><li><p><strong>\$a &lt; b\$</strong></p></li></ul>",
            "<p>&#36;x&#36;</p>",
        ).forEach { html ->
            assertEquals(html, RichSupport.Formula, RichHtml.support(html))
            assertNull(html, RichHtml.parse(html))
            assertNull(html, RichField.of(html))
        }
        // Dollars around a number alone or split by tags are money, as the web reads them.
        val money = listOf("<p>Harga \$100\$ saja</p>", "<p>\$5</p><p>dan \$6</p>", "<p>\$<strong>x</strong>\$</p>")
        money.forEach { html -> assertEquals(html, RichSupport.Editable, RichHtml.support(html)) }
    }

    @Test
    fun aListTheWriterWouldReshapeIsNeverRead() {
        listOf(
            "<ul><li><p>Langkah 1</p><p>Keterangan</p></li></ul>",
            "<ol><li><p>a</p></li></ol><ol><li><p>b</p></li></ol>",
            "<ol><li><p>a</p></li></ol>\n<ol><li><p>b</p></li></ol>",
            "<ul><li><p>a</p>lanjut</li></ul>",
            "<ul><li>awal<p>a</p></li></ul>",
            "<ol></ol>",
        ).forEach { html ->
            assertEquals(html, RichSupport.Other, RichHtml.support(html))
            assertNull(html, RichHtml.parse(html))
        }
        // Lists apart or of two kinds are written back exactly as they came.
        listOf(
            "<ol><li><p>a</p></li></ol><p></p><ol><li><p>b</p></li></ol>",
            "<ol><li><p>a</p></li></ol><ul><li><p>b</p></li></ul>",
            "<ul><li><p>Langkah 1<br>Keterangan</p></li></ul>",
        ).forEach { html -> assertEquals(html, RichHtml.write(parsed(html))) }
    }

    @Test
    fun aFieldNotChangedIsSentBackAsTheServerSentIt() {
        val original = "<b>x</b>"
        val field = checkNotNull(RichField.of(original))
        assertEquals(original, field.html)
        val changed = field.with(field.doc.edit("xy", 0))
        assertEquals("<p><strong>x</strong>y</p>", changed.html)
        assertEquals("", RichField.EMPTY.html)
    }

    @Test
    fun typingKeepsMarksListsAndPicturesInTheirPlace() {
        var doc = RichDoc()
        doc = doc.edit("Halo", RichMark.BOLD)
        assertEquals("<p><strong>Halo</strong></p>", doc.toHtml())
        doc = doc.setLines(0, 0, LineKind.Bullet)
        // Enter in a list item starts another item.
        doc = doc.edit("Halo\nDunia", 0)
        assertEquals(listOf(LineKind.Bullet, LineKind.Bullet), doc.lines)
        assertEquals("<ul><li><p><strong>Halo</strong></p></li><li><p>Dunia</p></li></ul>", doc.toHtml())
        // Toggling the list off turns both lines back into paragraphs.
        assertEquals(
            listOf(LineKind.Paragraph, LineKind.Paragraph),
            doc.setLines(0, doc.text.length, LineKind.Bullet).lines,
        )
        doc = doc.toggleMark(5, 10, RichMark.UNDERLINE).toggleMark(0, 4, RichMark.BOLD)
        assertEquals("<ul><li><p>Halo</p></li><li><p><u>Dunia</u></p></li></ul>", doc.toHtml())

        doc = doc.insertImage(4, "<img src=\"/storage/ujian/1/b.png\">")
        assertEquals("Halo$IMAGE_CHAR\nDunia", doc.text)
        assertEquals(listOf("/storage/ujian/1/b.png"), doc.imageSources())
        // Deleting the picture's place deletes the picture; a pasted placeholder is dropped.
        val withoutPicture = doc.edit("Halo\nDunia", 0)
        assertEquals(emptyList<String>(), withoutPicture.images)
        assertEquals("Halo", withoutPicture.edit("Ha${IMAGE_CHAR}lo", 0).text.substringBefore('\n'))
        assertEquals("<ul><li><p>Halo</p></li><li><p><u>Dunia</u></p></li></ul>", doc.removeImage(0).toHtml())
        // Joining two lines keeps the first line's kind.
        assertEquals(listOf(LineKind.Bullet), withoutPicture.edit("HaloDunia", 0).lines)
    }

    @Test
    fun anUploadedPictureIsAPlainTagTheServerKeeps() {
        val tag = RichHtml.imageTag("/storage/ujian/1/a&b.png")
        assertEquals("<img src=\"/storage/ujian/1/a&amp;b.png\">", tag)
        assertEquals("/storage/ujian/1/a&b.png", RichHtml.source(tag))
        assertNotNull(RichHtml.parse("<p>$tag</p>"))
    }
}
