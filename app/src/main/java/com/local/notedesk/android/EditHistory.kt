package com.local.notedesk.android

internal data class NoteEdit(val title: String, val body: String) {
    companion object {
        fun of(note: Note) = NoteEdit(note.title, note.body)
    }
}

/** Five editing actions for the current page. Only text is restored, never disk revisions. */
internal class EditHistory {
    private val past = ArrayDeque<NoteEdit>()
    private val future = ArrayDeque<NoteEdit>()
    private var lastAfter: NoteEdit? = null
    private var lastKind: String? = null
    private var lastAt: Long = 0
    private var lastEdge: Int = -1
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()

    fun clear() {
        past.clear()
        future.clear()
        endGroup()
    }

    fun endGroup() {
        lastAfter = null
        lastKind = null
        lastEdge = -1
    }

    fun record(before: NoteEdit, after: NoteEdit, now: Long) {
        if (before == after) return
        val titleChanged = before.title != after.title
        val bodyChanged = before.body != after.body
        val old = if (titleChanged) before.title else before.body
        val new = if (titleChanged) after.title else after.body
        val common = minOf(old.length, new.length)
        var start = 0
        while (start < common && old[start] == new[start]) start++
        var suffix = 0
        while (suffix < common - start && old[old.lastIndex - suffix] == new[new.lastIndex - suffix]) suffix++
        val removed = old.length - start - suffix
        val inserted = new.length - start - suffix
        val kind = when {
            titleChanged && bodyChanged -> null
            removed == 0 && inserted in 1..2 -> if (titleChanged) "title-insert" else "body-insert"
            inserted == 0 && removed in 1..2 -> if (titleChanged) "title-delete" else "body-delete"
            else -> null
        }
        val changed = if (inserted > 0) new.substring(start, start + inserted) else old.substring(start, start + removed)
        val boundary = changed.any { it.isWhitespace() }
        val adjacent = if (inserted > 0) start == lastEdge else start == lastEdge || start + removed == lastEdge
        val extend = !boundary && kind != null && kind == lastKind && before == lastAfter &&
            now - lastAt in 0..750 && adjacent && future.isEmpty()
        if (!extend) {
            if (past.size == 5) past.removeFirst()
            past.addLast(before)
        }
        future.clear()
        lastAfter = after
        lastKind = if (boundary) null else kind
        lastAt = now
        lastEdge = start + inserted
    }

    fun undo(current: NoteEdit): NoteEdit? {
        if (past.isEmpty()) return null
        future.addLast(current)
        endGroup()
        return past.removeLast()
    }

    fun redo(current: NoteEdit): NoteEdit? {
        if (future.isEmpty()) return null
        past.addLast(current)
        endGroup()
        return future.removeLast()
    }
}
