package com.lumen.reader.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumen.reader.data.model.BookmarkEntity
import com.lumen.reader.ui.theme.LocalLumenColors
import kotlin.math.roundToInt

/** Elenco dei segnalibri, condiviso dal lettore EPUB e dal lettore PDF. */
@Composable
fun BookmarkListContent(
    bookmarks: List<BookmarkEntity>,
    onOpen: (BookmarkEntity) -> Unit,
    onDelete: (BookmarkEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLumenColors.current

    if (bookmarks.isEmpty()) {
        Text(
            text = "Nessun segnalibro. Tocca l'icona del segnalibro durante la lettura per aggiungerne uno.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkMuted,
            modifier = modifier.padding(vertical = 24.dp)
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 32.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        items(bookmarks, key = { it.id }) { bookmark ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(bookmark) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bookmark.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = bookmark.excerpt?.takeIf { it.isNotBlank() }
                            ?: "${(bookmark.progress * 100f).roundToInt().coerceIn(0, 100)}% del volume",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { onDelete(bookmark) }) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Elimina segnalibro",
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            HorizontalDivider(color = colors.hairlineBorder)
        }
    }
}
