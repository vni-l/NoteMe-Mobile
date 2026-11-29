package com.local.notedesk.android

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun presentMarkdown(
    text: String,
    spans: List<MarkdownSpan>,
    display: MarkdownDisplay,
    colors: ColorScheme,
): AnnotatedString = buildAnnotatedString {
    var from = 0
    for (marker in display.markers) {
        append(text, from, marker.start)
        append(marker.replacement)
        from = marker.end
    }
    append(text, from, text.length)

    fun style(style: SpanStyle, start: Int, end: Int) {
        val a = display.originalToVisible(start)
        val b = display.originalToVisible(end)
        if (a < b) addStyle(style, a, b)
    }
    val markerStyle = SpanStyle(color = colors.onSurfaceVariant.copy(alpha = 0.55f))
    for (span in spans) {
        val emphasis = when (span.format) {
            MarkdownFormat.Bold -> SpanStyle(fontWeight = FontWeight.Bold)
            MarkdownFormat.Heading -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 1.17.em)
            MarkdownFormat.Italic, MarkdownFormat.Quote -> SpanStyle(fontStyle = FontStyle.Italic)
            MarkdownFormat.Underline -> SpanStyle(textDecoration = TextDecoration.Underline)
            MarkdownFormat.Strike -> SpanStyle(textDecoration = TextDecoration.LineThrough)
            MarkdownFormat.Code -> SpanStyle(fontFamily = FontFamily.Monospace, background = colors.surfaceContainer)
            MarkdownFormat.Bullet -> SpanStyle()
        }
        style(emphasis, span.contentStart, span.contentEnd)
        style(markerStyle, span.start, span.contentStart)
        style(markerStyle, span.contentEnd, span.end)
    }
}

internal fun renderMarkdownInReadingMode(text: String, colors: ColorScheme): AnnotatedString {
    val spans = markdownSpans(text)
    return presentMarkdown(text, spans, MarkdownDisplay(spans), colors)
}

internal fun renderMarkdownExcerpt(
    body: String,
    limit: Int,
    firstLineOnly: Boolean,
    colors: ColorScheme,
): AnnotatedString {
    val source = noteExcerpt(body, limit, completeLastLine = true)
    val preview = renderMarkdownInReadingMode(if (firstLineOnly) source.substringBefore('\n') else source, colors)
    if (preview.length <= limit) return preview
    val end = if (preview[limit].isLowSurrogate() && preview[limit - 1].isHighSurrogate()) limit - 1 else limit
    return preview.subSequence(0, end)
}

@Composable
internal fun rememberMarkdownExcerpt(body: String, limit: Int, firstLineOnly: Boolean = false): AnnotatedString {
    val colors = MaterialTheme.colorScheme
    val preview by produceState(AnnotatedString(""), body, limit, firstLineOnly, colors) {
        value = withContext(Dispatchers.Default) { renderMarkdownExcerpt(body, limit, firstLineOnly, colors) }
    }
    return preview
}

@Composable
internal fun rememberMarkdownPreview(text: String): AnnotatedString {
    val colors = MaterialTheme.colorScheme
    return remember(text, colors) { renderMarkdownInReadingMode(text, colors) }
}
