package com.local.notedesk.android

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun EmbeddedEditor(
    draft: Note,
    notes: List<Note>,
    model: NotesViewModel,
    readOnly: Boolean,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val sections = remember(draft.body) { editorSections(draft.body) }
    val list = rememberLazyListState()
    var focusAt by remember { mutableStateOf<Int?>(null) }
    val focusIndex = if (focusAt == null) -1 else sections.indexOfFirst { it.text.start == focusAt || it.task?.textStart == focusAt }
    val contextAboveCursor = with(LocalDensity.current) { 96.dp.roundToPx() }
    LaunchedEffect(focusIndex, focusAt) {
        if (focusIndex >= 0 && focusAt != null && list.layoutInfo.visibleItemsInfo.none { it.index == focusIndex }) {
            list.scrollToItem(focusIndex, scrollOffset = -contextAboveCursor)
        }
    }

    fun replace(start: Int, end: Int, expected: String, replacement: String): Boolean {
        val current = model.ui.value.draft ?: return false
        if (current.id != draft.id || end > current.body.length ||
            !current.body.regionMatches(start, expected, 0, expected.length)) return false
        model.edit(body = current.body.replaceRange(start, end, replacement))
        return true
    }
    // A field may receive several IME events before Compose emits a new section.
    // Keep its latest text so those events continue editing the same range.
    LazyColumn(modifier, state = list, contentPadding = PaddingValues(bottom = 18.dp)) {
        sections.forEachIndexed { index, section ->
            val text = section.text
            item(key = text.key) {
                val source = draft.body.substring(text.start, text.end)
                var lastApplied by remember(source, text.start) { mutableStateOf(source) }
                MarkdownField(
                    text = source,
                    onChange = { replacement ->
                        val end = text.start + lastApplied.length
                        val body = model.ui.value.draft?.body
                        val needsSeparator = section.hasBlock && replacement.isNotEmpty() &&
                            body?.getOrNull(end) != '\n'
                        val safeReplacement = if (needsSeparator) "$replacement\n" else replacement
                        if (replace(text.start, end, lastApplied, safeReplacement)) lastApplied = replacement
                    },
                    readOnly = readOnly,
                    style = style,
                    modifier = Modifier.fillMaxWidth(),
                    notes = notes,
                    showPlaceholder = index == sections.lastIndex,
                    requestFocus = index == focusIndex && focusAt == text.start,
                    onFocusHandled = { focusAt = null },
                    onEmbedInserted = { edit ->
                        if (replace(text.start, text.start + lastApplied.length, lastApplied, edit.text)) {
                            focusAt = text.start + edit.cursor
                        }
                    },
                    importAttachment = { uri, done ->
                        val before = model.ui.value.draft
                        model.importAttachment(uri) { embed ->
                            val current = model.ui.value.draft
                            if (current?.id == before?.id && current?.body == before?.body) done(embed)
                            else done(null)
                        }
                    },
                )
                section.task?.let { task ->
                    val taskText = draft.body.substring(task.textStart, task.textEnd)
                    val fullTask = draft.body.substring(task.start, task.end)
                    var applied by remember(taskText, task.textStart) { mutableStateOf(taskText) }
                    TaskRow(
                        text = taskText, checked = task.checked, enabled = !readOnly, style = style,
                        requestFocus = index == focusIndex && focusAt == task.textStart,
                        onFocusHandled = { focusAt = null },
                        onNext = { focusAt = task.end },
                        onChecked = { checked ->
                            replace(task.checkOffset, task.checkOffset + 1,
                                draft.body.substring(task.checkOffset, task.checkOffset + 1),
                                if (checked) "x" else " ")
                        },
                        onEdit = { value ->
                            val clean = value.replace('\n', ' ').replace('\r', ' ')
                            if (replace(task.textStart, task.textStart + applied.length, applied, clean)) applied = clean
                        },
                        onRemove = { replace(task.start, task.end, fullTask, "") },
                    )
                }
                section.attachment?.let { block ->
                    val original = draft.body.substring(block.start, block.end)
                    val linked = if (block.embed.kind == EmbedKind.Note) {
                        notes.firstOrNull { it.id == block.embed.id }
                    } else null
                    AttachmentCard(
                        block.embed, linked, model, !readOnly,
                        remove = { replace(block.start, block.end, original, "") },
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskRow(
    text: String,
    checked: Boolean,
    enabled: Boolean,
    style: TextStyle,
    requestFocus: Boolean,
    onFocusHandled: () -> Unit,
    onNext: () -> Unit,
    onChecked: (Boolean) -> Unit,
    onEdit: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            if (focus.requestFocus()) keyboard?.show()
            onFocusHandled()
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChecked, enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "Concluir tarefa" })
        BasicTextField(
            value = text, onValueChange = onEdit, singleLine = true, readOnly = !enabled,
            modifier = Modifier.weight(1f).focusRequester(focus)
                .semantics { contentDescription = "Texto da tarefa" },
            textStyle = style.copy(
                color = if (checked) colors.onSurfaceVariant else colors.onSurface,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
            ),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            decorationBox = { field ->
                Box {
                    if (text.isEmpty()) Text("Nova tarefa", color = colors.onSurfaceVariant, style = style)
                    field()
                }
            },
        )
        IconButton(onClick = onRemove, enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "Remover tarefa" }) {
            Text("×", color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun FeaturedTasks(body: String) {
    val tasks by produceState(emptyList<String>(), body) {
        value = withContext(Dispatchers.Default) { latestPendingTasks(body) }
    }
    if (tasks.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        HorizontalDivider(color = colors.onSurface.copy(alpha = 0.12f))
        for (task in tasks) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("□", color = colors.primary, style = MaterialTheme.typography.labelLarge)
                Text(task, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun AttachmentCard(
    embed: NoteEmbed,
    linked: Note?,
    model: NotesViewModel,
    enabled: Boolean,
    remove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var menu by remember(embed) { mutableStateOf(false) }
    var preview by remember(embed) { mutableStateOf(false) }

    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(18.dp)
        val actions = Modifier.clip(shape).combinedClickable(
            enabled = enabled,
            role = Role.Button,
            onClickLabel = linked?.let { "Ver prévia da nota" },
            onClick = {
                if (linked != null) {
                    focus.clearFocus()
                    keyboard?.hide()
                    preview = true
                }
            },
            onLongClickLabel = "Mostrar opção Remover",
            onLongClick = { menu = true },
        )
        if (embed.kind == EmbedKind.Image) {
            EmbeddedPhoto(embed, model, actions)
        } else {
            val excerpt = remember(linked?.body) { linked?.body?.let { noteExcerpt(it, 240) }.orEmpty() }
            Surface(actions.fillMaxWidth(), shape = shape, color = colors.surfaceContainer) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("NOTA VINCULADA", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    Text(linked?.displayTitle ?: "Nota indisponível",
                        style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (excerpt.isNotBlank()) {
                        Text(rememberMarkdownPreview(excerpt),
                            maxLines = 3, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
        DropdownMenu(expanded = menu && enabled, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Remover", color = colors.error) },
                onClick = { menu = false; remove() },
            )
        }
    }
    if (preview && linked != null) {
        LinkedNotePreview(linked, model, close = { preview = false }, open = {
            preview = false
            model.open(linked)
        })
    }
}

@Composable
private fun EmbeddedPhoto(embed: NoteEmbed, model: NotesViewModel, modifier: Modifier = Modifier) {
    val bitmap = rememberAttachment(embed, model, 2)
    if (bitmap == null) {
        Text("Foto anexada", modifier.padding(14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val ratio = bitmap.width.toFloat() / bitmap.height
        val width = minOf(maxWidth, 320.dp * ratio)
        Image(
            remember(bitmap) { bitmap.asImageBitmap() },
            contentDescription = "Foto anexada",
            modifier = Modifier.width(width).aspectRatio(ratio).then(modifier)
                .clip(RoundedCornerShape(16.dp)),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun LinkedNotePreview(note: Note, model: NotesViewModel, close: () -> Unit, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val latestOpen by rememberUpdatedState(open)
    val sections by produceState(emptyList<EditorSection>(), note.body) {
        value = withContext(Dispatchers.Default) { editorSections(note.body) }
    }
    Dialog(onDismissRequest = close) {
        Surface(
            Modifier.widthIn(max = 500.dp).fillMaxWidth()
                .pointerInput(note.id) { detectTapGestures(onDoubleTap = { latestOpen() }) }
                .semantics { onClick(label = "Abrir nota completa") { latestOpen(); true } },
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text("PRÉVIA", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                Spacer(Modifier.height(4.dp))
                Text(note.displayTitle, style = MaterialTheme.typography.titleLarge,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp, max = 350.dp),
                    contentPadding = PaddingValues(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sections.size, key = { sections[it].text.key }) { index ->
                        val section = sections[index]
                        val part = section.text
                        if (part.start < part.end) {
                            val text = remember(note.body, part) { note.body.substring(part.start, part.end) }
                            Text(rememberMarkdownPreview(text),
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        section.task?.let { task ->
                            val marker = if (task.checked) "☑" else "☐"
                            Text("$marker ${note.body.substring(task.textStart, task.textEnd)}",
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (task.checked) TextDecoration.LineThrough else null)
                        }
                        section.attachment?.embed?.let { embed ->
                            if (embed.kind == EmbedKind.Image) EmbeddedPhoto(embed, model)
                            else Text("Nota vinculada", color = colors.primary,
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (note.body.isBlank()) item { Text("Nota vazia", color = colors.onSurfaceVariant) }
                }
                HorizontalDivider()
                Text("Toque duas vezes para abrir", Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun rememberMarkdownPreview(text: String): androidx.compose.ui.text.AnnotatedString {
    val colors = MaterialTheme.colorScheme
    return remember(text, colors) {
        val spans = markdownSpans(text)
        presentMarkdown(text, spans, MarkdownDisplay(spans), colors)
    }
}

@Composable
internal fun FeaturedPhotos(body: String, model: NotesViewModel) {
    val images by produceState(emptyList<NoteEmbed>(), body) {
        value = withContext(Dispatchers.Default) { latestImageEmbeds(body) }
    }
    if (images.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (image in images) key(image.id) {
            val bitmap = rememberAttachment(image, model, 8)
            if (bitmap != null) {
                Surface(Modifier.size(32.dp), shape = RoundedCornerShape(8.dp)) {
                    Image(remember(bitmap) { bitmap.asImageBitmap() }, contentDescription = null,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }
    }
}

@Composable
private fun rememberAttachment(embed: NoteEmbed, model: NotesViewModel, sampleSize: Int): Bitmap? {
    val bitmap by produceState<Bitmap?>(null, embed.id, sampleSize) {
        value = model.attachmentPreview(embed.id, sampleSize)
    }
    return bitmap
}
