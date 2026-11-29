package com.local.notedesk.android

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.MessageDigest
import java.util.UUID

data class NoteListing(val notes: List<Note>, val unreadable: Int)

class NoteConflict : IOException("O arquivo foi alterado fora do editor. Exporte esta edição para preservar seu texto.")

class NoteStore(val directory: Path) {
    fun list(): NoteListing {
        Files.createDirectories(directory)
        val notes = mutableListOf<Note>()
        var unreadable = 0
        Files.newDirectoryStream(directory, "*.md").use { paths ->
            for (path in paths) {
                try {
                    val id = UUID.fromString(path.fileName.toString().removeSuffix(".md"))
                    val bytes = Files.readAllBytes(path)
                    val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
                    notes += Markdown.decode(id, text, Files.getLastModifiedTime(path).toMillis(), revision(bytes))
                } catch (_: IOException) {
                    unreadable++
                } catch (_: IllegalArgumentException) {
                    unreadable++
                }
            }
        }
        return NoteListing(notes.sortedWith(compareByDescending<Note> { it.updatedAt }.thenBy { it.id }), unreadable)
    }

    fun save(note: Note): Note {
        Files.createDirectories(directory)
        val path = directory.resolve("${note.id}.md")
        val bytes = Markdown.encode(note).toByteArray(Charsets.UTF_8)
        writeAtomically(path, bytes) {
            val current = try {
                revision(Files.readAllBytes(path))
            } catch (_: NoSuchFileException) {
                null
            }
            if (current != note.revision) throw NoteConflict()
        }
        return note.copy(updatedAt = System.currentTimeMillis(), revision = revision(bytes))
    }

    fun delete(note: Note) {
        val path = directory.resolve("${note.id}.md")
        val bytes = try {
            Files.readAllBytes(path)
        } catch (_: NoSuchFileException) {
            return
        }
        if (revision(bytes) != note.revision) {
            throw IOException("O arquivo mudou. Atualize a lista antes de apagar a nota.")
        }
        Files.deleteIfExists(path)
    }

    private fun revision(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

internal fun writeAtomically(path: Path, bytes: ByteArray, beforeReplace: () -> Unit = {}) {
    replaceAtomically(path, beforeReplace) { temporary ->
        Files.write(temporary, bytes)
    }
}

internal fun replaceAtomically(
    path: Path,
    beforeReplace: () -> Unit = {},
    write: (Path) -> Unit,
) {
    Files.createDirectories(path.parent)
    val temporary = Files.createTempFile(path.parent, ".saving-", ".tmp")
    try {
        write(temporary)
        java.nio.channels.FileChannel.open(temporary, java.nio.file.StandardOpenOption.WRITE).use {
            it.force(true)
        }
        beforeReplace()
        Files.move(temporary, path, ATOMIC_MOVE, REPLACE_EXISTING)
    } finally {
        Files.deleteIfExists(temporary)
    }
}
