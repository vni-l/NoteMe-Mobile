package com.local.notedesk.android

import android.app.Application
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.OpenableColumns
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

data class NotesState(
    val notes: List<Note> = emptyList(),
    val draft: Note? = null,
    val busy: Boolean = true,
    val dirty: Boolean = false,
    val saving: Boolean = false,
    val dark: Boolean = false,
    val unreadable: Int = 0,
    val error: String? = null,
    val workspaceName: String = "",
    val workspaceReady: Boolean = false,
    val workspacePhoto: Bitmap? = null,
    val loadingPhoto: Boolean = false,
    val pinnedNoteId: UUID? = null,
)

class NotesViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store = NoteStore(app.filesDir.resolve("notes").toPath())
    private val drafts = DraftStore(app.filesDir.resolve("pending-note").toPath())
    private val exportFile = app.filesDir.resolve("pending-export").toPath()
    private val preferences = app.getSharedPreferences("appearance", 0)
    private val notePreferences = app.getSharedPreferences("notes", 0)
    private val attachments = app.filesDir.resolve("attachments")
    private val photoPath = app.filesDir.resolve("workspace-photo.jpg").toPath()
    private val state = MutableStateFlow(
        NotesState(
            dark = preferences.getBoolean("dark", false),
            workspaceName = preferences.getString("workspaceName", "").orEmpty(),
            workspaceReady = preferences.getBoolean("workspaceReady", false),
            pinnedNoteId = notePreferences.getString("pinnedNoteId", null)?.let {
                runCatching { UUID.fromString(it) }.getOrNull()
            },
        ),
    )
    val ui = state.asStateFlow()
    val location get() = store.directory.toString()
    private val writes = Mutex()
    private var timer: Job? = null
    private var checkpoint: Job? = null
    private var exporting = false

    init {
        reload(restore = true)
        viewModelScope.launch {
            val photo = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(photoPath.toString()) }
            state.update { if (it.workspacePhoto == null) it.copy(workspacePhoto = photo) else it }
        }
    }

    fun pinNote(id: UUID?) {
        if (id != null && state.value.notes.none { it.id == id }) return
        notePreferences.edit().putString("pinnedNoteId", id?.toString()).apply()
        state.update { it.copy(pinnedNoteId = id) }
    }

    fun deleteNote(note: Note) {
        if (state.value.busy || state.value.draft != null) return
        state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                writes.withLock {
                    withContext(Dispatchers.IO) {
                        // A leftover checkpoint for this page must not resurrect it on launch.
                        if (drafts.read()?.id == note.id) drafts.clear()
                        store.delete(note)
                    }
                    if (state.value.pinnedNoteId == note.id) pinNote(null)
                    state.update { current ->
                        current.copy(notes = current.notes.filterNot { it.id == note.id }, error = null)
                    }
                }
            } catch (error: IOException) {
                state.update { it.copy(error = "Não foi possível apagar a nota. ${error.message.orEmpty()}") }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }

    internal fun importAttachment(uri: Uri, completed: (NoteEmbed?) -> Unit) {
        viewModelScope.launch {
            val id = java.util.UUID.randomUUID()
            val saved = withContext(Dispatchers.IO) {
                try {
                    storeWorkspacePhoto(app.contentResolver, uri, attachments.resolve("$id.jpg").toPath(), maxSize = 1200)
                    NoteEmbed(EmbedKind.Image, id)
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
            completed(saved)
        }
    }

    suspend fun attachmentPreview(id: java.util.UUID, sampleSize: Int): Bitmap? = withContext(Dispatchers.IO) {
        BitmapFactory.decodeFile(attachments.resolve("$id.jpg").path, BitmapFactory.Options().apply { inSampleSize = sampleSize })
    }

    fun saveWorkspace(name: String) {
        val label = name.trim().ifEmpty { "Meu espaço" }
        preferences.edit().putString("workspaceName", label).putBoolean("workspaceReady", true).apply()
        state.update { it.copy(workspaceName = label, workspaceReady = true) }
    }

    fun chooseWorkspacePhoto(uri: Uri, failed: () -> Unit) {
        if (state.value.loadingPhoto) return
        state.update { it.copy(loadingPhoto = true) }
        viewModelScope.launch {
            try {
                val photo = withContext(Dispatchers.IO) { storeWorkspacePhoto(app.contentResolver, uri, photoPath) }
                state.update { it.copy(workspacePhoto = photo) }
            } catch (_: IOException) {
                failed()
            } catch (_: SecurityException) {
                failed()
            } catch (_: IllegalArgumentException) {
                failed()
            } finally {
                state.update { it.copy(loadingPhoto = false) }
            }
        }
    }

    fun reload(restore: Boolean = false) = viewModelScope.launch {
        state.update { it.copy(busy = true, error = null) }
        try {
            val listing = withContext(Dispatchers.IO) { store.list() }
            state.update { it.copy(notes = listing.notes, unreadable = listing.unreadable) }
            if (restore) {
                val pending = withContext(Dispatchers.IO) { drafts.read() }
                if (pending != null) {
                    val saved = listing.notes.find { it.id == pending.id }
                    if (saved != null && Markdown.encode(saved) == Markdown.encode(pending)) {
                        withContext(Dispatchers.IO) { drafts.clear() }
                    } else {
                        state.update { it.copy(draft = pending, dirty = true) }
                    }
                }
            }
        } catch (error: IOException) {
            state.update { it.copy(error = "Não foi possível abrir as páginas. ${error.message.orEmpty()}") }
        } finally {
            state.update { it.copy(busy = false) }
        }
    }

    fun theme(dark: Boolean) {
        preferences.edit().putBoolean("dark", dark).apply()
        state.update { it.copy(dark = dark) }
    }

    fun edit(title: String? = null, body: String? = null) {
        val current = state.value
        val draft = current.draft ?: return
        if (current.busy) return
        val changed = draft.copy(title = title ?: draft.title, body = body ?: draft.body)
        if (changed == draft) return
        state.value = current.copy(draft = changed, dirty = true, error = null)
        scheduleCheckpoint()
        timer?.cancel()
        timer = viewModelScope.launch {
            delay(500)
            flush()
        }
    }

    private fun scheduleCheckpoint() {
        if (checkpoint?.isActive == true) return
        checkpoint = viewModelScope.launch {
            delay(150)
            var captured: Note? = null
            try {
                writes.withLock {
                    val current = state.value
                    if (current.dirty) {
                        val note = current.draft ?: return@withLock
                        captured = note
                        withContext(Dispatchers.IO) { drafts.write(note) }
                    }
                }
            } catch (error: IOException) {
                state.update { it.copy(error = "Falha ao proteger o rascunho. ${error.message.orEmpty()}") }
            } finally {
                checkpoint = null
                if (captured != null && state.value.dirty && state.value.draft != captured) scheduleCheckpoint()
            }
        }
    }

    fun flush() {
        timer?.cancel()
        viewModelScope.launch { writes.withLock { savePending() } }
    }

    fun open(note: Note?) {
        if (state.value.busy) return
        state.update { it.copy(busy = true) }
        timer?.cancel()
        viewModelScope.launch {
            try {
                writes.withLock {
                    if (savePending()) {
                        val latest = state.value.notes.firstOrNull { it.id == note?.id } ?: note
                        state.update { it.copy(draft = latest, error = null) }
                    }
                }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }

    fun returnToListKeepingDiskVersion() {
        if (state.value.busy) return
        timer?.cancel()
        state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                writes.withLock {
                    withContext(Dispatchers.IO) { drafts.clear() }
                    state.update { it.copy(draft = null, dirty = false, error = null) }
                }
                reload()
            } catch (error: IOException) {
                state.update { it.copy(busy = false, error = "Falha ao descartar. ${error.message.orEmpty()}") }
            }
        }
    }

    private suspend fun savePending(): Boolean {
        if (!state.value.dirty) return true
        while (state.value.dirty) {
            val draft = state.value.draft ?: return false
            state.update { it.copy(saving = true) }
            try {
                val saved = withContext(Dispatchers.IO) {
                    drafts.write(draft)
                    store.save(draft)
                }
                state.update { latest ->
                    val edited = latest.draft ?: draft
                    latest.copy(
                        notes = listOf(saved) + latest.notes.filterNot { it.id == saved.id },
                        draft = edited.copy(revision = saved.revision, updatedAt = saved.updatedAt),
                        dirty = edited.title != draft.title || edited.body != draft.body,
                        error = null,
                    )
                }
            } catch (error: IOException) {
                state.update { it.copy(error = "Falha ao salvar. ${error.message.orEmpty()}") }
                return false
            } finally {
                state.update { it.copy(saving = false) }
            }
        }
        try {
            withContext(Dispatchers.IO) {
                // A committed draft is safe to recover if cleanup was interrupted.
                drafts.clear()
            }
        } catch (_: IOException) {
            // Opening the app compares the checkpoint against the committed document.
        }
        return true
    }

    fun importPage(uri: Uri, completed: (String) -> Unit) {
        if (state.value.busy) return
        state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val imported = writes.withLock {
                    withContext(Dispatchers.IO) {
                        val name = app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { if (it.moveToFirst()) it.getString(0) else null }
                        val input = app.contentResolver.openInputStream(uri) ?: throw IOException("Arquivo inacessível.")
                        store.save(input.use { readImportedNote(it, name) })
                    }
                }
                state.update { it.copy(notes = listOf(imported) + it.notes, draft = imported, error = null) }
                completed("Página importada")
            } catch (error: IOException) {
                completed("Não foi possível importar. ${error.message.orEmpty()}")
            } catch (_: SecurityException) {
                completed("Sem acesso ao arquivo selecionado.")
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }

    fun prepareExport(note: Note?, ready: (String, Boolean) -> Unit, failed: () -> Unit) {
        val notes = if (note == null) state.value.notes else listOf(note)
        if (exporting || notes.isEmpty()) return
        exporting = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (note != null) {
                        writeAtomically(exportFile, Markdown.encode(note).toByteArray(Charsets.UTF_8))
                    } else {
                        replaceAtomically(exportFile) { temporary ->
                            ZipOutputStream(Files.newOutputStream(temporary).buffered()).use { zip ->
                                notes.forEach { page ->
                                    zip.putNextEntry(ZipEntry("${page.id}.md"))
                                    zip.write(Markdown.encode(page).toByteArray(Charsets.UTF_8))
                                    zip.closeEntry()
                                }
                                notes.asSequence().flatMap { noteEmbeds(it.body) }
                                    .filter { it.kind == EmbedKind.Image }.map { it.id }.distinct().forEach { id ->
                                        val path = attachments.resolve("$id.jpg").toPath()
                                        if (Files.isRegularFile(path)) {
                                            zip.putNextEntry(ZipEntry("attachments/$id.jpg"))
                                            Files.copy(path, zip)
                                            zip.closeEntry()
                                        }
                                    }
                            }
                        }
                    }
                }
                ready(note?.exportName ?: "NoteMe.zip", note == null)
            } catch (_: IOException) {
                exporting = false
                failed()
            }
        }
    }

    fun finishExport(uri: Uri?, completed: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                try {
                    if (uri == null) {
                        Files.deleteIfExists(exportFile)
                        return@withContext false
                    }
                    Files.newInputStream(exportFile).use { input ->
                        val output = app.contentResolver.openOutputStream(uri, "wt") ?: throw IOException()
                        output.use { input.copyTo(it) }
                    }
                    Files.deleteIfExists(exportFile)
                    true
                } catch (_: IOException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
            }
            exporting = false
            if (uri != null) completed(success)
        }
    }
}
