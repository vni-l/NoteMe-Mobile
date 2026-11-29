package com.local.notedesk.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val light = lightColorScheme(
    primary = Color(0xFF52664D), background = Color(0xFFF8F8F5),
    surface = Color(0xFFF8F8F5), onSurface = Color(0xFF282923),
    surfaceContainer = Color(0xFFF1F2ED),
)
private val dark = darkColorScheme(
    primary = Color(0xFFB2C2A8), background = Color(0xFF1C1E1B),
    surface = Color(0xFF1C1E1B), onSurface = Color(0xFFE8E9E2),
    surfaceContainer = Color(0xFF292D27),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDeskScreen(model: NotesViewModel, choosePhoto: () -> Unit, importPage: () -> Unit, export: (Note?) -> Unit) {
    val state by model.ui.collectAsStateWithLifecycle()
    val draft = state.draft
    var newPageFocusId by remember { mutableStateOf<java.util.UUID?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var editingWorkspace by rememberSaveable { mutableStateOf(false) }
    var selectingExport by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf(NoteSearch.All) }
    var discard by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val screenKeyboard = LocalSoftwareKeyboardController.current

    if (!state.workspaceReady || editingWorkspace) {
        MaterialTheme(colorScheme = if (state.dark) dark else light) {
            WorkspaceSetup(
                state, choosePhoto,
                finish = { model.saveWorkspace(it); editingWorkspace = false },
                cancel = if (state.workspaceReady) ({ editingWorkspace = false }) else null,
            )
        }
        return
    }

    fun goBack() {
        focus.clearFocus()
        screenKeyboard?.hide()
        model.open(null)
    }

    BackHandler(draft != null) { goBack() }
    MaterialTheme(colorScheme = if (state.dark) dark else light) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        if (draft == null) Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painterResource(if (state.dark) R.drawable.notedesk_brand_dark else R.drawable.notedesk_brand_light),
                                contentDescription = null,
                                modifier = Modifier.size(23.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            val colors = MaterialTheme.colorScheme
                            Text(
                                buildAnnotatedString {
                                    append("Note")
                                    withStyle(SpanStyle(color = colors.onSurface.copy(alpha = 0.64f))) { append("Me") }
                                },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        if (draft != null) TextButton(onClick = { goBack() }) { Text("Voltar") }
                    },
                    actions = {
                        if (draft == null) {
                            IconButton(onClick = { focus.clearFocus(); settings = true }) {
                                Icon(painterResource(R.drawable.ic_settings_desktop), contentDescription = "Ajustes")
                            }
                        }
                    },
                )
            },
            floatingActionButton = {
                if (draft == null && !state.busy) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            focus.clearFocus()
                            val page = Note()
                            newPageFocusId = page.id
                            model.open(page)
                        },
                        containerColor = if (state.dark) Color(0xFFC2D2B4) else Color(0xFF40583D),
                        contentColor = if (state.dark) Color(0xFF22331E) else Color(0xFFF8FBF3),
                    ) { Text("Nova página") }
                }
            },
        ) { insets ->
            Column(
                Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)
                    .imePadding().padding(horizontal = 16.dp),
            ) {
                state.error?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error)
                    Row {
                        TextButton(onClick = { if (draft == null) model.reload() else model.flush() }) {
                            Text("Tentar novamente")
                        }
                        if (draft != null) TextButton(onClick = { discard = true }) { Text("Sair da edição") }
                    }
                }
                if (draft == null) {
                    NotesList(
                        state = state, query = query, onQueryChange = { query = it },
                        search = search, onSearchChange = { search = it }, model = model,
                        open = { focus.clearFocus(); screenKeyboard?.hide(); model.open(it) },
                    )
                } else {
                    key(draft.id) {
                        NoteEditor(
                            draft, state.notes, state.busy, state.dirty, state.saving, state.error != null, model,
                            focusNewTitle = newPageFocusId == draft.id,
                            onTitleFocusHandled = { newPageFocusId = null },
                        )
                    }
                }
            }
        }
        if (settings) {
            AlertDialog(
                onDismissRequest = { settings = false },
                title = { Text("Ajustes") },
                text = {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Aparência")
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(!state.dark, { model.theme(false) }, SegmentedButtonDefaults.itemShape(0, 2)) {
                                Text("Claro")
                            }
                            SegmentedButton(state.dark, { model.theme(true) }, SegmentedButtonDefaults.itemShape(1, 2)) {
                                Text("Escuro")
                            }
                        }
                        TextButton(onClick = { settings = false; editingWorkspace = true }) {
                            Text("Nome e foto do espaço")
                        }
                        Text("Arquivos das páginas")
                        Text(model.location, style = MaterialTheme.typography.bodySmall)
                        Text("O Android restringe o acesso a este diretório.")
                        TextButton(enabled = !state.busy, onClick = { settings = false; importPage() }) {
                            Text("Importar Markdown")
                        }
                        if (state.notes.isNotEmpty()) {
                            TextButton(onClick = { settings = false; selectingExport = true }) { Text("Exportar uma página") }
                            TextButton(onClick = { settings = false; export(null) }) { Text("Exportar todas (.zip)") }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { settings = false }) { Text("Fechar") } },
            )
        }
        if (selectingExport) {
            AlertDialog(
                onDismissRequest = { selectingExport = false },
                title = { Text("Exportar uma página") },
                text = {
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(state.notes, key = { it.id.toString() }) { note ->
                            TextButton(onClick = { selectingExport = false; export(note) }) {
                                Text(note.displayTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { selectingExport = false }) { Text("Cancelar") } },
            )
        }
        if (discard) {
            AlertDialog(
                onDismissRequest = { discard = false },
                title = { Text("Descartar mudanças não salvas?") },
                text = { Text("A versão em disco será preservada. O rascunho pendente será descartado.") },
                confirmButton = {
                    TextButton(onClick = { discard = false; model.returnToListKeepingDiskVersion() }) {
                        Text("Descartar mudanças")
                    }
                },
                dismissButton = { TextButton(onClick = { discard = false }) { Text("Cancelar") } },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotesList(
    state: NotesState,
    query: String,
    onQueryChange: (String) -> Unit,
    search: NoteSearch,
    onSearchChange: (NoteSearch) -> Unit,
    model: NotesViewModel,
    open: (Note) -> Unit,
) {
    val results by produceState(state.notes, state.notes, query, search) {
        val term = query.trim()
        if (term.isEmpty()) {
            value = state.notes
        } else {
            delay(160)
            value = withContext(Dispatchers.Default) {
                state.notes.filter { search.matches(it, term) }
            }
        }
    }
    val home = remember(state.notes, results, state.pinnedNoteId, query.isBlank()) {
        homeNotes(state.notes, results, state.pinnedNoteId, searching = query.isNotBlank())
    }
    var spotlightId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = state.notes.firstOrNull { it.id.toString() == spotlightId }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val toDelete = state.notes.firstOrNull { it.id.toString() == deleteId }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(state.pinnedNoteId) {
        if (state.pinnedNoteId != null) list.scrollToItem(0)
    }
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WorkspaceAvatar(state.workspacePhoto, state.workspaceName, Modifier.size(48.dp))
        Text(state.workspaceName, style = MaterialTheme.typography.headlineMedium,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.height(12.dp))
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            PageField(
                value = query, onChange = onQueryChange, hint = "Buscar nas páginas", label = "Busca",
                readOnly = false, singleLine = true, style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (scope in NoteSearch.entries) {
            FilterChip(
                selected = search == scope,
                onClick = { onSearchChange(scope) },
                label = { Text(scope.label) },
            )
        }
    }
    if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (state.unreadable > 0) Text("Arquivos que não puderam ser lidos: ${state.unreadable}.")
    if (!state.busy && home.pages.isEmpty() && state.error == null) {
        Text(
            if (query.isBlank()) "Crie sua primeira página ou importe um arquivo Markdown."
            else "Nenhuma página encontrada.",
            Modifier.padding(vertical = 20.dp),
            color = colors.onSurfaceVariant,
        )
    }
    LazyColumn(state = list, contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)) {
        items(home.pages, key = { it.id.toString() }) { note ->
            val featured = note.id == home.featuredId
            val pinned = featured && home.pinnedIsFeatured
            val shape = RoundedCornerShape(if (featured) 24.dp else 12.dp)
            Surface(
                modifier = Modifier.fillMaxWidth().padding(bottom = if (featured) 10.dp else 0.dp)
                    .clip(shape).combinedClickable(
                        enabled = !state.busy,
                        role = Role.Button,
                        onClickLabel = "Abrir nota",
                        onClick = { open(note) },
                        onLongClickLabel = "Ações da nota",
                        onLongClick = {
                            focus.clearFocus()
                            keyboard?.hide()
                            spotlightId = note.id.toString()
                        },
                    ),
                shape = shape,
                color = if (featured) colors.surfaceContainer else colors.surface,
            ) {
                NoteCardContent(
                    note, model, expanded = featured,
                    label = if (pinned) "Fixado" else if (featured) "Continue de onde parou" else null,
                )
            }
            if (!featured) HorizontalDivider(color = colors.onSurface.copy(alpha = 0.08f))
        }
    }
    if (selected != null) {
        val isPinned = selected.id == state.pinnedNoteId
        Dialog(onDismissRequest = { spotlightId = null }) {
            Surface(
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainer,
            ) {
                Column(Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState())) {
                    NoteCardContent(selected, model, expanded = true, label = if (isPinned) "Fixado" else null,
                        showDetails = false)
                    Row(
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(
                            enabled = !state.busy,
                            onClick = { deleteId = selected.id.toString(); spotlightId = null },
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                        ) { Text("Apagar nota") }
                        Button(onClick = {
                            model.pinNote(if (isPinned) null else selected.id)
                            spotlightId = null
                        }) {
                            Text(if (isPinned) "Desafixar" else "Fixar")
                        }
                    }
                }
            }
        }
    }
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Apagar nota?") },
            text = { Text("“${toDelete.displayTitle}” será apagada deste dispositivo. Essa ação não pode ser desfeita.") },
            confirmButton = {
                TextButton(
                    enabled = !state.busy,
                    onClick = { model.deleteNote(toDelete); deleteId = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                ) { Text("Apagar") }
            },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun NoteCardContent(
    note: Note,
    model: NotesViewModel,
    expanded: Boolean,
    label: String?,
    showDetails: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val preview = remember(note.body, expanded) {
        if (expanded) noteExcerpt(note.body, 640)
        else noteExcerpt(note.body, 160).lineSequence().firstOrNull().orEmpty()
    }
    Column(
        Modifier.padding(horizontal = if (expanded) 20.dp else 8.dp)
            .padding(vertical = if (expanded) 20.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(if (expanded) 8.dp else 4.dp),
    ) {
        if (label != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    label, Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (label == "Fixado") colors.primary else colors.onSurface.copy(alpha = 0.64f),
                )
                if (showDetails) FeaturedPhotos(note.body, model)
            }
        }
        Text(
            note.displayTitle,
            style = if (expanded) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            maxLines = if (expanded) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (preview.isNotBlank()) {
            Text(
                preview, style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = if (expanded && showDetails) 6 else if (expanded) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (expanded && showDetails) FeaturedTasks(note.body)
    }
}

@Composable
private fun NoteEditor(
    draft: Note,
    notes: List<Note>,
    busy: Boolean,
    dirty: Boolean,
    saving: Boolean,
    failed: Boolean,
    model: NotesViewModel,
    focusNewTitle: Boolean,
    onTitleFocusHandled: () -> Unit,
) {
    val titleFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focusNewTitle, busy) {
        if (focusNewTitle && !busy && titleFocus.requestFocus()) {
            withFrameNanos { }
            keyboard?.show()
            onTitleFocusHandled()
        }
    }
    val otherNotes = remember(notes, draft.id) { notes.filterNot { it.id == draft.id } }
    val ime = WindowInsets.ime
    val density = androidx.compose.ui.platform.LocalDensity.current
    val keyboardVisible by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.widthIn(max = 680.dp).fillMaxWidth().fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            EditorHeader()
            Spacer(Modifier.height(12.dp))
            PageField(
                value = draft.title, onChange = { model.edit(title = it) },
                hint = "Sem título", label = "Título", readOnly = busy, singleLine = true,
                modifier = Modifier.focusRequester(titleFocus),
                placeholderAlpha = 0.48f,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.9).sp,
                ),
            )
            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = colors.onSurface.copy(alpha = 0.10f))
            Spacer(Modifier.height(16.dp))
            EmbeddedEditor(
                draft = draft, notes = otherNotes, model = model, readOnly = busy,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = FontFamily.SansSerif, lineHeight = 28.sp,
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                when {
                    failed -> "Falha ao salvar"
                    saving -> "Salvando…"
                    dirty -> "Alterações pendentes"
                    draft.revision != null -> "Página salva"
                    else -> "Salvamento automático"
                },
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
            if (!keyboardVisible) EditorCount(draft.body)
        }
    }
}

@Composable
private fun EditorCount(body: String) {
    val count by produceState<NoteCount?>(null, body) {
        delay(150)
        value = withContext(Dispatchers.Default) {
            NoteCount.of(editorSections(body).joinToString("\n") { body.substring(it.text.start, it.text.end) })
        }
    }
    count?.let {
        Spacer(Modifier.height(3.dp))
        Text(
            "${it.words} palavras · ${it.characters} caracteres",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun EditorHeader(folderName: String? = null) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            folderName?.let { "$it › Página" } ?: "PÁGINA",
            color = colors.primary,
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 1.8.sp,
        )
        Text("/ para formatar", color = colors.onSurfaceVariant.copy(alpha = 0.60f),
            style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun PageField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    label: String,
    readOnly: Boolean,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    placeholderAlpha: Float = 1f,
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics { contentDescription = label },
        textStyle = style.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        readOnly = readOnly,
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Next else ImeAction.Default),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onNext = {
            focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Next)
        }),
        decorationBox = { innerField ->
            Box(if (singleLine) Modifier.fillMaxWidth() else Modifier.fillMaxSize(), contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                if (value.isBlank()) Text(hint, color = colors.onSurfaceVariant.copy(alpha = placeholderAlpha), style = style)
                innerField()
            }
        },
    )
}
