package com.local.notedesk.android

import java.util.UUID

/** O UUID identifica o arquivo e os vínculos. Títulos podem se repetir e mudar. */
data class Note(
    val id: UUID = UUID.randomUUID(),
    val title: String = "",
    val body: String = "",
    val updatedAt: Long = 0,
    val revision: String? = null,
    val createdAt: Long? = null,
) {
    val hasContent get() = title.isNotBlank() || body.isNotBlank()
    val displayTitle get() = title.trim().ifEmpty { "Sem título" }
    val exportName get() = displayTitle.replace(Regex("""[\p{Cntrl}/\\:*?"<>|]"""), "_").take(80) + ".md"
}

object Markdown {
    private val breaks = Regex("[\\r\\n]")
    fun encode(note: Note): String = "# ${note.title.replace(breaks, " ")}\n\n${note.body}"

    fun decode(id: UUID, text: String, updatedAt: Long, revision: String): Note {
        val newline = text.indexOf('\n')
        val heading = text.substring(0, if (newline < 0) text.length else newline).removeSuffix("\r")
        var start = if (newline < 0) text.length else newline + 1
        if (text.startsWith("\r\n", start)) start += 2 else if (text.getOrNull(start) == '\n') start++
        val body = text.substring(start)
        return Note(id, heading.removePrefix("# "), body, updatedAt, revision)
    }
}

data class NoteCount(val words: Int, val characters: Int) {
    companion object {
        private val word = Regex("[^\\s\\p{Z}]+")
        fun of(body: String) = NoteCount(word.findAll(body).count(), body.codePointCount(0, body.length))
    }
}
