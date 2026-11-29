package com.local.notedesk.android

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

@Composable
internal fun NoteMeBrand(dark: Boolean) {
    val accent = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.64f)
    val wordmark = remember(accent) {
        buildAnnotatedString {
            append("Note")
            withStyle(SpanStyle(color = accent)) { append("Me") }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painterResource(if (dark) R.drawable.notedesk_brand_dark else R.drawable.notedesk_brand_light),
            contentDescription = null,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(wordmark, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
