package com.local.notedesk.android

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private enum class WelcomeFeature(val tab: String, val title: String, val explanation: String, val example: String) {
    Write("Escrita", "Escreva do seu jeito", "Digite / para formatar, criar tarefas ou inserir imagens e links de notas.", "/  ·  Negrito  ·  Tarefa  ·  Imagem"),
    Organize("Organização", "Encontre e retome suas notas", "Busque por texto ou segure uma nota para mantê-la no topo.", "Fixado  ·  Ideias para começar"),
    Files("Arquivos", "Leve suas notas com você", "Importe Markdown e exporte uma nota ou um ZIP em Ajustes.", "Markdown  →  Exportar ZIP"),
}

@Composable
internal fun WelcomeFeatures(active: Boolean) {
    val features = WelcomeFeature.entries
    var index by rememberSaveable { mutableIntStateOf(0) }
    var manual by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(active, manual, index) {
        if (active && !manual && index < features.lastIndex) {
            delay(4_800)
            index++
        }
    }

    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainer) {
            AnimatedContent(
                targetState = features[index],
                transitionSpec = {
                    (fadeIn(tween(230)) + slideInHorizontally(tween(230)) { it / 12 })
                        .togetherWith(fadeOut(tween(150)))
                },
                label = "Recursos do NoteMe",
                modifier = Modifier.fillMaxWidth(),
            ) { feature ->
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 170.dp).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(feature.title, style = MaterialTheme.typography.titleMedium)
                    Text(feature.explanation, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = colors.primary.copy(alpha = 0.12f),
                    ) {
                        Text(
                            feature.example, Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            color = colors.primary, style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            features.forEachIndexed { position, feature ->
                FilterChip(
                    selected = position == index,
                    onClick = { manual = true; index = position },
                    label = {
                        Text(feature.tab, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
