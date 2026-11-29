package com.local.notedesk.android

import java.io.IOException
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import java.util.UUID
import java.util.zip.ZipFile
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateSafetyTest {
    @get:Rule val temp = TemporaryFolder()
    private val root get() = temp.root.toPath()
    private val store get() = NoteStore(root.resolve("notes"))
    private val drafts get() = DraftStore(root.resolve("pending-note"))
    private val photos get() = root.resolve("attachments")
    private val photo = UUID.randomUUID()
    private val reference get() = "![Imagem](attachments/$photo.jpg)"

    @Test fun staleEditCanBeRecoveredAfterInterruptionWithBothIdentities() {
        val original = store.save(Note(title = "Página", body = "inicial"))
        val newer = store.save(original.copy(body = "em disco"))
        val edit = original.copy(body = "no editor")
        assertThrows(NoteConflict::class.java) { store.save(edit) }
        val copy = drafts.fork(edit)
        assertNotEquals(original.id, copy.id)
        store.save(requireNotNull(drafts.read()))
        val saved = store.list().notes.associateBy { it.id }
        assertEquals(newer.body, saved.getValue(original.id).body)
        assertEquals(edit.body, saved.getValue(copy.id).body)
    }

    @Test fun identicalCheckpointSkipsSecondWriteAndClearInvalidatesCache() {
        val journal = drafts
        val note = Note(body = "teste")
        journal.write(note)
        val file = root.resolve("pending-note")
        Files.setLastModifiedTime(file, FileTime.fromMillis(2000))
        journal.write(note.copy())
        assertEquals(2000L, Files.getLastModifiedTime(file).toMillis())
        journal.clear()
        journal.write(note)
        assertEquals(note, journal.read())
    }

    @Test fun oldOrphanNeedsGracePeriodAndFreshScanIncludingDraftAndSharedLinks() {
        Files.createDirectories(photos)
        val file = Files.write(photos.resolve("$photo.jpg"), byteArrayOf(3))
        val marker = photos.resolve(".$photo.jpg.unreferenced")
        val first = store.save(Note(body = reference))
        val second = store.save(Note(body = "![legenda](attachments/$photo.jpg)"))
        store.delete(first)
        maintainAttachments(photos, store, drafts)
        assertFalse(Files.exists(marker))
        store.delete(second)
        maintainAttachments(photos, store, drafts)
        assertTrue(Files.exists(marker))
        maintainAttachments(photos, store, drafts)
        assertTrue(Files.exists(file))
        Files.setLastModifiedTime(marker, FileTime.fromMillis(1))
        drafts.write(Note(body = reference))
        maintainAttachments(photos, store, drafts)
        assertFalse(Files.exists(marker))
        assertTrue(Files.exists(file))
        drafts.clear()
        maintainAttachments(photos, store, drafts)
        Files.setLastModifiedTime(marker, FileTime.fromMillis(1))
        val broken = Files.write(store.directory.resolve("${UUID.randomUUID()}.md"), byteArrayOf(-1))
        assertThrows(IOException::class.java) { maintainAttachments(photos, store, drafts) }
        assertTrue(Files.exists(file))
        Files.delete(broken)
        val unknown = Files.write(photos.resolve("original.jpg"), byteArrayOf(5))
        maintainAttachments(photos, store, drafts)
        assertFalse(Files.exists(file))
        assertTrue(Files.exists(unknown))
    }

    @Test fun archiveReportsPartialAndDeduplicatesSharedImages() {
        val first = store.save(Note(body = reference))
        val raw = "# Título\r\n\r\n![Descrição própria](attachments/$photo.jpg)\r\n"
        Files.write(store.directory.resolve("${first.id}.md"), raw.toByteArray())
        store.save(Note(title = "Outra", body = "![Outra legenda](attachments/$photo.jpg)"))
        val broken = Files.write(store.directory.resolve("${UUID.randomUUID()}.md"), byteArrayOf(-1))
        val zip = root.resolve("export.zip")
        val partial = prepareArchive(zip, store, photos)
        assertEquals(ArchiveResult(1, 1), partial)
        Files.createDirectories(photos)
        Files.write(photos.resolve("$photo.jpg"), byteArrayOf(7))
        Files.delete(broken)
        assertFalse(prepareArchive(zip, store, photos).partial)
        ZipFile(zip.toFile()).use { archive ->
            assertEquals(3, archive.size())
            assertArrayEquals(raw.toByteArray(), archive.getInputStream(archive.getEntry("${first.id}.md")).readBytes())
            assertArrayEquals(byteArrayOf(7), archive.getInputStream(archive.getEntry("attachments/$photo.jpg")).readBytes())
        }
    }

    @Test fun incrementalFormattingAgreesWithFullParseAcrossLineEdits() {
        val parser = EditorMarkdownParser()
        val random = Random(707)
        var text = ("# Título **A**\r\n> Texto <u>🌿</u> e `x`\n").repeat(100)
        val ordering = compareBy(MarkdownSpan::start, MarkdownSpan::end, MarkdownSpan::format)
        val samples = listOf("\n", "", "~~novo~~", "\n**outra linha**\n", "*", "🌿")
        repeat(120) { i ->
            val spans = parser.parse(text)
            assertEquals(markdownSpans(text).sortedWith(ordering), spans.sortedWith(ordering))
            val start = when (i % 4) { 0 -> 0; 1 -> text.length; else -> random.nextInt(text.length) }
            val end = minOf(text.length, start + random.nextInt(20))
            text = text.replaceRange(start, end, samples.random(random))
        }
    }
}
