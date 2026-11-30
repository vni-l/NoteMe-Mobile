package com.local.notedesk.android

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

internal data class RecentPreview(
    val text: AnnotatedString,
    val photos: PhotoSummary = PhotoSummary(),
    val tasks: List<String> = emptyList(),
)

/** Bounded, in-memory display data. The stored revision identifies the source Markdown. */
internal class RecentPreviewCache(private val capacity: Int = 48) {
    data class Key(
        val id: UUID,
        val revision: String,
        val expanded: Boolean,
        val includeDetails: Boolean,
        val colors: ColorScheme,
    )

    private val previews = LinkedHashMap<Key, RecentPreview>(capacity, 0.75f, true)

    @Synchronized
    operator fun get(key: Key): RecentPreview? = previews[key]

    @Synchronized
    operator fun set(key: Key, preview: RecentPreview) {
        previews[key] = preview
        if (previews.size > capacity) previews.remove(previews.entries.iterator().next().key)
    }
}

@Composable
internal fun rememberRecentPreview(
    note: Note,
    expanded: Boolean,
    includeDetails: Boolean,
    cache: RecentPreviewCache,
): RecentPreview? {
    val colors = MaterialTheme.colorScheme
    val key = note.revision?.let { RecentPreviewCache.Key(note.id, it, expanded, includeDetails, colors) }
    val unsavedBody = if (key == null) note.body else null
    // A new revision gets a new state instead of briefly showing the previous content.
    var preview by remember(cache, key, unsavedBody, expanded, includeDetails, colors) {
        mutableStateOf(key?.let { cache[it] })
    }
    LaunchedEffect(cache, key, unsavedBody, expanded, includeDetails, colors) {
        if (preview != null) return@LaunchedEffect
        val body = note.body
        val prepared = withContext(Dispatchers.Default) {
            val text = renderMarkdownExcerpt(body, if (expanded) 640 else 160, !expanded, colors)
            if (includeDetails) {
                RecentPreview(text, featuredPhotoSummary(body), latestPendingTasks(body))
            } else {
                RecentPreview(text)
            }
        }
        // A pasted multi-megabyte task may appear in the card without staying in the cache.
        if (key != null && prepared.tasks.all { it.length <= 1024 }) cache[key] = prepared
        preview = prepared
    }
    return preview
}
