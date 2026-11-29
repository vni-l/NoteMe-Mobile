package com.local.notedesk.android

internal data class MarkdownMarker(
    val start: Int,
    val end: Int,
    val visibleStart: Int,
    val replacement: String,
) {
    val visibleEnd get() = visibleStart + replacement.length
}

internal fun activeMarkdownSpans(spans: List<MarkdownSpan>, start: Int, end: Int): Set<MarkdownSpan> {
    if (start < 0) return emptySet()
    return spans.filterTo(mutableSetOf()) {
        if (start == end) start in it.contentStart..it.contentEnd || (start > it.start && start < it.end)
        else start < it.end && end > it.start
    }
}

internal class MarkdownDisplay(spans: List<MarkdownSpan>, val active: Set<MarkdownSpan>) {
    constructor(spans: List<MarkdownSpan>, selectionStart: Int = -1, selectionEnd: Int = -1) :
        this(spans, activeMarkdownSpans(spans, selectionStart, selectionEnd))

    val markers = buildList<MarkdownMarker> {
        var hidden = 0
        fun replace(start: Int, end: Int, replacement: String = "") {
            if (start == end || (lastOrNull()?.end ?: 0) > start) return
            add(MarkdownMarker(start, end, start - hidden, replacement))
            hidden += end - start - replacement.length
        }
        val replacements = spans.filterNot { it in active }.flatMap { span ->
            val prefix = when (span.format) {
                MarkdownFormat.Bullet -> "• "
                MarkdownFormat.Quote -> "│ "
                else -> ""
            }
            listOf(Triple(span.start, span.contentStart, prefix), Triple(span.contentEnd, span.end, ""))
        }.sortedBy { it.first }
        for ((start, end, replacement) in replacements) replace(start, end, replacement)
    }

    fun originalToVisible(offset: Int): Int {
        val marker = markerAt(offset) { it.start } ?: return offset
        return if (offset < marker.end) marker.visibleStart + minOf(offset - marker.start, marker.replacement.length)
        else marker.visibleEnd + offset - marker.end
    }

    fun visibleToOriginal(offset: Int): Int {
        val marker = markerAt(offset) { it.visibleStart } ?: return offset
        return if (offset < marker.visibleEnd) marker.start + offset - marker.visibleStart
        else marker.end + offset - marker.visibleEnd
    }

    private inline fun markerAt(offset: Int, position: (MarkdownMarker) -> Int): MarkdownMarker? {
        var first = 0
        var last = markers.size
        while (first < last) {
            val middle = (first + last) ushr 1
            if (position(markers[middle]) <= offset) first = middle + 1 else last = middle
        }
        return markers.getOrNull(first - 1)
    }
}

// IMEs issue a deletion against the raw text. At a hidden closing marker,
// backspace should delete the preceding visible character, leaving valid Markdown.
internal fun backspaceAfterMarkdown(
    text: String,
    spans: List<MarkdownSpan>,
    cursor: Int,
    nextText: String,
    nextCursor: Int,
): MarkdownInsertion? {
    if (cursor <= 0 || nextCursor != cursor - 1 || nextText.length != text.length - 1) return null
    val span = spans.firstOrNull { !it.format.isBlock && it.end == cursor } ?: return null
    if (!nextText.regionMatches(0, text, 0, cursor - 1) ||
        !nextText.regionMatches(nextCursor, text, cursor, text.length - cursor)) return null
    if (span.contentStart == span.contentEnd) {
        return MarkdownInsertion(text.removeRange(span.start, span.end), span.start)
    }
    val deleteFrom = text.offsetByCodePoints(span.contentEnd, -1)
    return if (deleteFrom == span.contentStart) {
        MarkdownInsertion(text.removeRange(span.start, span.end), span.start)
    } else {
        MarkdownInsertion(text.removeRange(deleteFrom, span.contentEnd), deleteFrom)
    }
}
