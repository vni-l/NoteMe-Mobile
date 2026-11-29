package com.local.notedesk.android

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.window.PopupProperties

private enum class SlashCategory(val label: String) { Format("Formatação"), Attach("Anexo") }

@Composable
internal fun MarkdownField(
    text: String,
    onChange: (String) -> Unit,
    readOnly: Boolean,
    style: TextStyle,
    modifier: Modifier = Modifier,
    notes: List<Note>,
    showPlaceholder: Boolean,
    requestFocus: Boolean,
    onFocusHandled: () -> Unit,
    onEmbedInserted: (MarkdownInsertion) -> Unit,
    importAttachment: (android.net.Uri, (NoteEmbed?) -> Unit) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var editor by remember { mutableStateOf(TextFieldValue(text)) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(text) {
        if (editor.text != text) {
            editor = TextFieldValue(text, selection = TextRange(editor.selection.end.coerceAtMost(text.length)))
        }
    }
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            if (focusRequester.requestFocus()) keyboard?.show()
            onFocusHandled()
        }
    }
    var slash by remember { mutableStateOf<Int?>(null) }
    var category by remember(slash) { mutableStateOf<SlashCategory?>(null) }
    var focused by remember { mutableStateOf(false) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var pendingImage by rememberSaveable { mutableIntStateOf(-1) }
    var pendingLink by rememberSaveable { mutableIntStateOf(-1) }
    var imageError by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }

    fun insertReference(index: Int, embed: NoteEmbed) {
        val edit = insertEmbed(editor.text, index, embed) ?: return
        onEmbedInserted(edit)
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val index = pendingImage
        pendingImage = -1
        if (uri != null && index >= 0) {
            importing = true
            importAttachment(uri) { embed ->
                importing = false
                if (embed == null) imageError = true
                else insertReference(index, embed)
            }
        }
    }
    if (pendingLink >= 0) {
        AlertDialog(
            onDismissRequest = { pendingLink = -1 },
            title = { Text("Vincular uma nota") },
            text = {
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(notes, key = { it.id.toString() }) { note ->
                        TextButton(onClick = {
                            insertReference(pendingLink, NoteEmbed(EmbedKind.Note, note.id))
                            pendingLink = -1
                        }) { Text(note.displayTitle) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pendingLink = -1 }) { Text("Cancelar") } },
        )
    }
    if (imageError) {
        AlertDialog(
            onDismissRequest = { imageError = false },
            title = { Text("Não foi possível importar a imagem") },
            confirmButton = { TextButton(onClick = { imageError = false }) { Text("Fechar") } },
        )
    }
    val raw = editor.text
    val spans = remember(raw) { markdownSpans(raw) }
    val range = if (focused) editor.composition ?: editor.selection else null
    val display = remember(spans, range) { MarkdownDisplay(spans, range?.min ?: -1, range?.max ?: -1) }
    val transformation = remember(raw, display, colors) {
        VisualTransformation { original ->
            if (original.text != raw) {
                return@VisualTransformation TransformedText(original, OffsetMapping.Identity)
            }
            TransformedText(
                presentMarkdown(original.text, spans, display, colors),
                object : OffsetMapping {
                    override fun originalToTransformed(offset: Int) = display.originalToVisible(offset)
                    override fun transformedToOriginal(offset: Int) = display.visibleToOriginal(offset)
                },
            )
        }
    }
    Box(modifier.fillMaxWidth()) {
        BasicTextField(
            value = editor,
            onValueChange = { next ->
                val previous = editor
                val cursor = next.selection.end
                if (previous.selection.collapsed && next.selection.collapsed &&
                    previous.composition == null && next.composition == null &&
                    next.text.length == previous.text.length - 1
                ) {
                    val previousSpans = if (previous.text == raw) spans else markdownSpans(previous.text)
                    val deletion = backspaceAfterMarkdown(
                        previous.text, previousSpans, previous.selection.end, next.text, cursor,
                    )
                    if (deletion != null) {
                        slash = null
                        editor = TextFieldValue(deletion.text, selection = TextRange(deletion.cursor))
                        onChange(deletion.text)
                        return@BasicTextField
                    }
                }
                val insertedSlash = next.composition == null && next.selection.collapsed &&
                    next.text.length == previous.text.length + 1 && next.text.getOrNull(cursor - 1) == '/' &&
                    next.text.getOrNull(cursor - 2) != '\\'
                slash = if (insertedSlash) cursor - 1 else null
                editor = next
                if (next.text != previous.text) onChange(next.text)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp)
                .focusRequester(focusRequester).onFocusChanged {
                    focused = it.isFocused
                    if (!focused) slash = null
                }.semantics { contentDescription = "Corpo da nota" },
            textStyle = style.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            readOnly = readOnly || importing,
            visualTransformation = transformation,
            onTextLayout = { layout = it },
            decorationBox = { field ->
                Box(Modifier.fillMaxWidth()) {
                    if (showPlaceholder && editor.text.isEmpty()) {
                        Text("Comece a escrever…", color = colors.onSurfaceVariant.copy(alpha = 0.48f), style = style)
                    }
                    field()
                }
            },
        )
        // The menu does not take input focus from the editor or close the IME.
        Box(Modifier.align(Alignment.TopStart).offset {
            val result = layout
            val cursor = slash
            if (result == null || cursor == null) IntOffset.Zero else {
                val index = display.originalToVisible(cursor).coerceIn(0, result.layoutInput.text.length)
                val rect = result.getCursorRect(index)
                IntOffset(rect.left.toInt(), rect.bottom.toInt())
            }
        }) {
            DropdownMenu(
                expanded = slash != null && !readOnly,
                onDismissRequest = { slash = null },
                properties = PopupProperties(focusable = false),
            ) {
                val selected = category
                if (selected == null) {
                    for (entry in SlashCategory.entries) {
                        DropdownMenuItem(
                            text = { Text(entry.label) },
                            trailingIcon = { Text("›") },
                            onClick = { category = entry },
                        )
                    }
                } else {
                    DropdownMenuItem(
                        text = { Text(selected.label, color = colors.primary) },
                        leadingIcon = { Text("‹") },
                        onClick = { category = null },
                    )
                    when (selected) {
                        SlashCategory.Attach -> {
                            DropdownMenuItem(text = { Text("Adicionar imagem") }, enabled = !importing, onClick = {
                                pendingImage = slash ?: -1
                                slash = null
                                photoPicker.launch("image/*")
                            })
                            DropdownMenuItem(text = { Text("Prévia de outra nota") }, enabled = notes.isNotEmpty(), onClick = {
                                pendingLink = slash ?: -1
                                slash = null
                            })
                        }
                        SlashCategory.Format -> {
                            for (format in MarkdownFormat.entries) {
                                DropdownMenuItem(text = { Text(format.label) }, onClick = {
                                    val index = slash
                                    slash = null
                                    val edit = index?.let { insertMarkdown(editor.text, it, format) }
                                    if (edit != null) {
                                        editor = TextFieldValue(edit.text, selection = TextRange(edit.cursor))
                                        onChange(edit.text)
                                    }
                                })
                            }
                            DropdownMenuItem(text = { Text("Tarefa") }, onClick = {
                                val index = slash
                                slash = null
                                if (index != null) insertTask(editor.text, index)?.let(onEmbedInserted)
                            })
                        }
                    }
                }
            }
        }
    }
}
