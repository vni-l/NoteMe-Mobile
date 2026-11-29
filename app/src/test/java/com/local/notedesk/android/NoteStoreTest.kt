package com.local.notedesk.android

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.util.UUID

class NoteStoreTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun savesAndReopensMarkdownWithoutLosingWhitespace() {
        val directory = temp.root.toPath()
        val original = Note(title = "Ação", body = "\n# Bloco\n\n- café\n")
        val saved = NoteStore(directory).save(original)
        val listing = NoteStore(directory).list()
        assertEquals(0, listing.unreadable)
        assertEquals(original.title, listing.notes.single().title)
        assertEquals(original.body, listing.notes.single().body)
        assertEquals(saved.revision, listing.notes.single().revision)
        assertEquals("# Ação\n\n\n# Bloco\n\n- café\n", Files.readString(directory.resolve("${saved.id}.md")))
    }

    @Test fun updatesExistingPageAndRejectsStaleWrite() {
        val store = NoteStore(temp.root.toPath())
        val first = store.save(Note(title = "Primeira"))
        val updated = store.save(first.copy(title = "Atualizada", body = "Texto"))
        assertThrows(NoteConflict::class.java) { store.save(first.copy(body = "Antigo")) }
        val persisted = store.list().notes.single()
        assertEquals(first.id, persisted.id)
        assertEquals(updated.revision, persisted.revision)
        assertEquals("Texto", persisted.body)
    }

    @Test fun deleteRejectsStaleRevisionAndOnlyRemovesTheSelectedNote() {
        val store = NoteStore(temp.root.toPath())
        val earlier = store.save(Note(title = "Versão anterior"))
        val changed = store.save(earlier.copy(title = "Versão atual"))
        val unrelated = store.save(Note(title = "Outra"))
        assertThrows(java.io.IOException::class.java) { store.delete(earlier) }
        assertEquals(setOf(changed, unrelated).map { it.id }.toSet(), store.list().notes.map { it.id }.toSet())
        store.delete(changed)
        store.delete(changed)
        assertEquals(unrelated.id, store.list().notes.single().id)
    }

    @Test fun brokenMarkdownDoesNotHideReadableNotes() {
        val directory = temp.root.toPath()
        val store = NoteStore(directory)
        val saved = store.save(Note(body = "Boa"))
        Files.write(directory.resolve("${UUID.randomUUID()}.md"), byteArrayOf(0xFF.toByte()))
        val listing = store.list()
        assertEquals(1, listing.unreadable)
        assertEquals(saved.id, listing.notes.single().id)
    }

    @Test fun countsUnicodeWordsAndCodePoints() {
        assertEquals(NoteCount(3, 10), NoteCount.of("a\u00a0b\nemoji😀"))
        assertEquals(NoteCount(0, 2), NoteCount.of(" \n"))
    }
}
