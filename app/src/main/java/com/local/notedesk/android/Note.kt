package com.local.notedesk.android

import java.util.UUID

data class Note(
    val id: UUID = UUID.randomUUID(),
    val title: String = "",
    val body: String = "",
    val updatedAt: Long = 0,
    val revision: String? = null,
) {
    val displayTitle get() = title.trim().ifEmpty { "Sem título" }
    val exportName get() = displayTitle.replace(Regex("""[\p{Cntrl}/\\:*?"<>|]"""), "_").take(80) + ".md"
}

object Markdown {
    private val breaks = Regex("[\\r\\n]")
    fun encode(note: Note): String = "# ${note.title.replace(breaks, " ")}\n\n${note.body}"

    fun decode(id: UUID, text: String, updatedAt: Long, revision: String): Note {
        val heading = text.substringBefore('\n').removeSuffix("\r")
        val body = text.substringAfter('\n', "").let {
            if (it.startsWith("\r\n")) it.drop(2) else it.removePrefix("\n")
        }
        return Note(id, heading.removePrefix("# "), body, updatedAt, revision)
    }
}

data class NoteCount(val words: Int, val characters: Int) {
    companion object {
        private val word = Regex("[^\\s\\p{Z}]+")
        fun of(body: String) = NoteCount(word.findAll(body).count(), body.codePointCount(0, body.length))
    }
}
