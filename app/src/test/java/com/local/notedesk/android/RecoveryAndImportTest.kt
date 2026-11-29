package com.local.notedesk.android

import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecoveryAndImportTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun pendingDraftSurvivesReopenAndKeepsBaseRevision() {
        val path = temp.root.toPath().resolve("pending")
        val note = Note(title = "Rascunho", body = "\nCom espaços\n", revision = "base")
        DraftStore(path).write(note)
        val reopened = DraftStore(path)
        assertEquals(note, reopened.read())
        reopened.clear()
        assertNull(DraftStore(path).read())
    }

    @Test fun importsDesktopMarkdownAndPlainMarkdownWithIndependentIds() {
        val desktop = "# Título\n\ncorpo\n"
        val imported = readImportedNote(desktop.byteInputStream(), "ab129-ff.md")
        assertEquals(desktop, Markdown.encode(imported))
        assertNull(imported.revision)
        val plain = "- Item"
        val untitled = readImportedNote(plain.byteInputStream(), "Lista.md")
        assertEquals("Lista", untitled.title)
        assertEquals(plain, untitled.body)
        assertNotEquals(imported.id, untitled.id)
    }

    @Test fun rejectsMalformedUtf8() {
        assertThrows(IOException::class.java) {
            readImportedNote(ByteArrayInputStream(byteArrayOf(0xFF.toByte())), "arquivo.md")
        }
    }
}
