package com.local.notedesk.android

import java.io.IOException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.util.UUID

internal class DraftStore(private val path: Path) {
    fun write(note: Note) {
        val content = "${note.id}\n${note.revision.orEmpty()}\n${Markdown.encode(note)}"
        writeAtomically(path, content.toByteArray(Charsets.UTF_8))
    }

    fun read(): Note? {
        val content = try {
            String(Files.readAllBytes(path), Charsets.UTF_8)
        } catch (_: NoSuchFileException) {
            return null
        }
        val fields = content.split('\n', limit = 3)
        if (fields.size != 3) throw IOException("Rascunho inválido.")
        val id = try {
            UUID.fromString(fields[0])
        } catch (error: IllegalArgumentException) {
            throw IOException("Identificador do rascunho inválido.", error)
        }
        return Markdown.decode(id, fields[2], 0, fields[1]).copy(revision = fields[1].ifEmpty { null })
    }

    fun clear() {
        Files.deleteIfExists(path)
    }
}
