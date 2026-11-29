package com.local.notedesk.android

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

@Composable
internal fun WorkspaceAvatar(photo: Bitmap?, name: String, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            val image = remember(photo) { photo.asImageBitmap() }
            Image(image, contentDescription = "Foto do espaço de trabalho",
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(name.trim().firstOrNull()?.uppercase() ?: "N",
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
internal fun WorkspaceSetup(
    state: NotesState,
    choosePhoto: () -> Unit,
    finish: (String) -> Unit,
    cancel: (() -> Unit)?,
) {
    var name by rememberSaveable { mutableStateOf(state.workspaceName) }
    var typingName by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    androidx.activity.compose.BackHandler(cancel != null) { cancel?.invoke() }
    Surface(color = colors.background) {
        Box(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Image(
                    painterResource(if (state.dark) R.drawable.notedesk_brand_dark else R.drawable.notedesk_brand_light),
                    contentDescription = null, modifier = Modifier.size(48.dp),
                )
                Text(if (cancel == null) "Boas-vindas ao NoteMe" else "Seu espaço de trabalho",
                    style = MaterialTheme.typography.headlineMedium)
                if (cancel == null) {
                    WelcomeFeatures(active = !typingName && !state.loadingPhoto)
                    Text("Suas notas ficam neste dispositivo.", color = colors.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WorkspaceAvatar(state.workspacePhoto, name, Modifier.size(56.dp))
                    TextButton(onClick = choosePhoto, enabled = !state.loadingPhoto) {
                        Text(if (state.loadingPhoto) "Preparando foto…" else if (state.workspacePhoto == null) "Escolher foto" else "Trocar foto")
                    }
                }
                OutlinedTextField(
                    value = name, onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("Nome do espaço") }, placeholder = { Text("Meu espaço") },
                    modifier = Modifier.fillMaxWidth().onFocusChanged { typingName = it.isFocused }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                Button(onClick = { finish(name) }, enabled = !state.loadingPhoto, modifier = Modifier.fillMaxWidth()) {
                    Text(if (cancel == null) "Começar" else "Salvar nome")
                }
                if (cancel != null) TextButton(onClick = cancel) { Text("Voltar") }
            }
        }
    }
}
