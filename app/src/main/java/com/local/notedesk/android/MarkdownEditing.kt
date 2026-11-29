package com.local.notedesk.android

internal enum class MarkdownFormat(val label: String, val opening: String, val closing: String = "") {
    Bold("Negrito", "**", "**"),
    Italic("Itálico", "*", "*"),
    Underline("Sublinhado", "<u>", "</u>"),
    Strike("Riscado", "~~", "~~"),
    Code("Código", "`", "`"),
    Heading("Título", "# "),
    Quote("Citação", "> "),
    Bullet("Lista", "- ");

    val isBlock get() = closing.isEmpty()
}

internal data class MarkdownInsertion(val text: String, val cursor: Int)

/** Substitui a barra e devolve o cursor entre os delimitadores do estilo escolhido. */
internal fun insertMarkdown(text: String, slash: Int, format: MarkdownFormat): MarkdownInsertion? {
    if (text.getOrNull(slash) != '/') return null
    val lineStart = text.lastIndexOf('\n', slash - 1) + 1
    val needsLine = format.isBlock && text.substring(lineStart, slash).isNotBlank()
    val opening = (if (needsLine) "\n" else "") + format.opening
    return MarkdownInsertion(text.replaceRange(slash, slash + 1, opening + format.closing), slash + opening.length)
}

internal data class MarkdownSpan(
    val format: MarkdownFormat,
    val start: Int,
    val contentStart: Int,
    val contentEnd: Int,
    val end: Int,
)

private val inline = listOf(
    MarkdownFormat.Code to Regex("`([^`\\n]*)`"),
    MarkdownFormat.Bold to Regex("(?<![\\\\*])\\*\\*([^*\\n]*)\\*\\*(?!\\*)"),
    MarkdownFormat.Italic to Regex("(?<![\\\\*])\\*([^*\\n]*)\\*(?!\\*)"),
    MarkdownFormat.Underline to Regex("<u>([^<\\n]*)</u>"),
    MarkdownFormat.Strike to Regex("(?<![\\\\~])~~([^~\\n]*)~~(?!~)"),
)
private val block = Regex("^(#{1,6} |> |[-*+] |[0-9]+\\. )(.*)$", RegexOption.MULTILINE)

internal fun markdownSpans(text: String): List<MarkdownSpan> = buildList {
    for (match in block.findAll(text)) {
        val prefix = match.groups[1] ?: continue
        val format = when (prefix.value.first()) {
            '#' -> MarkdownFormat.Heading
            '>' -> MarkdownFormat.Quote
            else -> MarkdownFormat.Bullet
        }
        add(MarkdownSpan(format, match.range.first, prefix.range.last + 1, match.range.last + 1, match.range.last + 1))
    }
    val code = inline.first().second.findAll(text).toList()
    val bold = inline[1].second.findAll(text).toList()
    for ((format, pattern) in inline) {
        var codeIndex = 0
        var boldIndex = 0
        val matches = when (format) {
            MarkdownFormat.Code -> code.asSequence()
            MarkdownFormat.Bold -> bold.asSequence()
            else -> pattern.findAll(text)
        }
        for (match in matches) {
            while (codeIndex < code.size && code[codeIndex].range.last < match.range.first) codeIndex++
            if (format != MarkdownFormat.Code && codeIndex < code.size && code[codeIndex].range.first <= match.range.last) continue
            if (format == MarkdownFormat.Italic) {
                while (boldIndex < bold.size && bold[boldIndex].range.last < match.range.first) boldIndex++
                if (boldIndex < bold.size && bold[boldIndex].range.first <= match.range.last) continue
            }
            val content = match.groups[1] ?: continue
            add(MarkdownSpan(format, match.range.first, content.range.first, content.range.last + 1, match.range.last + 1))
        }
    }
}
