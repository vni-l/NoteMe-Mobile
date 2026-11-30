package com.local.notedesk.android

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.util.UUID

class RecentPreviewTest {
    private val colors = lightColorScheme()
    private val image = "![Imagem](attachments/00000000-0000-0000-0000-000000000001.jpg)"

    @Test fun normalCutoffRetainsClosingMarkupWithAnAttachmentLaterInTheNote() {
        val line = "**uma linha formatada**"
        val source = "$line\nmais texto\n$image"
        assertEquals(line, noteExcerpt(source, 12, completeLastLine = true))
        assertEquals(
            renderMarkdownInReadingMode(line, colors).subSequence(0, 12),
            renderMarkdownExcerpt(source, 12, firstLineOnly = true, colors),
        )
    }

    @Test fun earlyAttachmentAndTaskDoNotLeakIntoTheExcerpt() {
        val source = "$image\n- [ ] tarefa\n**conteúdo**\nmais texto"
        assertEquals("conteúdo", renderMarkdownExcerpt(source, 8, firstLineOnly = true, colors).text)
        assertEquals(listOf("tarefa"), latestPendingTasks(source))
    }

    @Test fun longLineKeepsFormattingThatClosesBeyondTheFastPath() {
        val plain = "palavra ".repeat(2000).trimEnd()
        val source = "**$plain**\nrestante"
        val expected = renderMarkdownInReadingMode("**$plain**", colors).subSequence(0, 160)
        assertEquals(expected, renderMarkdownExcerpt(source, 160, firstLineOnly = true, colors))
    }

    @Test fun cacheSeparatesRevisionsAndKeepsMostRecentlyUsedEntry() {
        val cache = RecentPreviewCache(capacity = 2)
        val key = RecentPreviewCache.Key(UUID.randomUUID(), "first", false, false, colors)
        val other = key.copy(id = UUID.randomUUID())
        val updated = key.copy(revision = "second")
        val original = RecentPreview(AnnotatedString("primeira versão"))
        cache[key] = original
        cache[other] = RecentPreview(AnnotatedString("outra nota"))
        assertNull(cache[updated])
        assertNull(cache[key.copy(expanded = true)])
        assertNull(cache[key.copy(includeDetails = true)])
        assertNull(cache[key.copy(colors = lightColorScheme())])
        assertSame(original, cache[key])
        cache[updated] = RecentPreview(AnnotatedString("segunda versão"))
        assertNull(cache[other])
        assertSame(original, cache[key])
        assertEquals("segunda versão", cache[updated]?.text?.text)
    }
}
