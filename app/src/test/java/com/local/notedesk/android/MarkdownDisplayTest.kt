package com.local.notedesk.android

import org.junit.Assert.*
import org.junit.Test

class MarkdownDisplayTest {
    @Test fun hidesOnlyMarkersOutsideTheActiveRangeAndPreservesCursorOffsets() {
        val raw = "a **forte** e <u>ação</u>."
        val spans = markdownSpans(raw)
        val closed = MarkdownDisplay(spans)
        assertEquals("a forte e ação.", visible(raw, closed))
        assertEquals(4, closed.visibleToOriginal(2))
        assertEquals(11, closed.visibleToOriginal(7))
        for (offset in 0.."a forte e ação.".length) {
            assertEquals(offset, closed.originalToVisible(closed.visibleToOriginal(offset)))
        }
        assertEquals("a **forte** e ação.", visible(raw, MarkdownDisplay(spans, 5, 5)))
        assertEquals("a forte e <u>ação</u>.", visible(raw, MarkdownDisplay(spans, 15, 17)))
    }

    @Test fun blockFormattingAndEmptyInlineInsertionMapWithoutLosingText() {
        val raw = "# Título\n- lista\n> frase"
        assertEquals("Título\n• lista\n│ frase", visible(raw, MarkdownDisplay(markdownSpans(raw))))

        val italic = requireNotNull(insertMarkdown("/", 0, MarkdownFormat.Italic))
        val spans = markdownSpans(italic.text)
        assertEquals("**", visible(italic.text, MarkdownDisplay(spans, italic.cursor, italic.cursor)))
        assertEquals("", visible(italic.text, MarkdownDisplay(spans)))
    }

    @Test fun backspaceAfterHiddenClosingMarkerKeepsMarkdownWellFormed() {
        assertEquals(MarkdownInsertion("**a**", 3),
            backspaceAfterMarkdown("**ab**", markdownSpans("**ab**"), 6, "**ab*", 5))
        assertEquals(MarkdownInsertion("", 0),
            backspaceAfterMarkdown("**😀**", markdownSpans("**😀**"), 6, "**😀*", 5))
    }

    private fun visible(text: String, display: MarkdownDisplay) = buildString {
        var from = 0
        for (marker in display.markers) {
            append(text, from, marker.start)
            append(marker.replacement)
            from = marker.end
        }
        append(text, from, text.length)
    }
}
