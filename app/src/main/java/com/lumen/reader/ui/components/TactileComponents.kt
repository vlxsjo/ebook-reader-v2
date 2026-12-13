package com.lumen.reader.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.lumen.reader.data.importer.BookImporter
import com.lumen.reader.data.model.BookEntity
import com.lumen.reader.ui.theme.LocalLumenColors
import com.lumen.reader.ui.theme.ReaderThemeMode

@Composable
fun Modifier.glassPanel(
    shape: Shape = RoundedCornerShape(20.dp)
): Modifier {
    val colors = LocalLumenColors.current
    return this
        .shadow(
            elevation = 8.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.08f),
            spotColor = Color.Black.copy(alpha = 0.12f)
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(colors.glassFillTop, colors.glassFillBottom)
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(colors.glassHighlightBorder, colors.hairlineBorder)
            ),
            shape = shape
        )
}

@Composable
fun ThemeSelectorPill(
    selectedTheme: ReaderThemeMode,
    onThemeSelected: (ReaderThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLumenColors.current
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(colors.paperElevated)
            .border(1.dp, colors.hairlineBorder, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ReaderThemeMode.entries.forEach { mode ->
            val isSelected = mode == selectedTheme
            val swatchColor = when (mode) {
                ReaderThemeMode.PURE_WHITE -> Color(0xFFFFFFFF)
                ReaderThemeMode.WARM_IVORY -> Color(0xFFF4EFE4)
                ReaderThemeMode.BLACK_BEIGE -> Color(0xFF141413)
            }
            val swatchBorder = when (mode) {
                ReaderThemeMode.PURE_WHITE -> Color(0x33000000)
                ReaderThemeMode.WARM_IVORY -> Color(0x407A5633)
                ReaderThemeMode.BLACK_BEIGE -> Color(0x66E6DEC8)
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) colors.paperSurface else Color.Transparent)
                    .border(
                        width = if (isSelected) 1.dp else 0.dp,
                        color = if (isSelected) colors.hairlineBorder else Color.Transparent,
                        shape = CircleShape
                    )
                    .clickable { onThemeSelected(mode) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(1.dp, swatchBorder, CircleShape)
                )
                if (isSelected) {
                    Text(
                        text = mode.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun TactileBookCover(
    book: BookEntity,
    modifier: Modifier = Modifier
) {
    val colors = LocalLumenColors.current
    val context = LocalContext.current
    val coverShape = RoundedCornerShape(
        topStart = 4.dp,
        bottomStart = 4.dp,
        topEnd = 10.dp,
        bottomEnd = 10.dp
    )

    val coverFile = remember(book.coverPath) {
        BookImporter.resolveExistingCoverFile(context, book.coverPath)
    }

    Box(
        modifier = modifier
            .aspectRatio(0.67f)
            .shadow(
                elevation = 10.dp,
                shape = coverShape,
                ambientColor = colors.bookSpineShadow,
                spotColor = colors.bookSpineShadow
            )
            .clip(coverShape)
            .background(colors.paperElevated)
            .border(1.dp, colors.hairlineBorder, coverShape)
    ) {
        if (coverFile != null) {
            AsyncImage(
                model = coverFile,
                contentDescription = book.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            TypographicCoverFallback(title = book.title, author = book.author)
        }

        // Subtle skeuomorphic spine crease + specular highlight overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to colors.bookSpineShadow,
                            0.04f to Color.Transparent,
                            0.065f to colors.bookSpineHighlight,
                            0.11f to Color.Transparent
                        ),
                        size = Size(size.width * 0.14f, size.height)
                    )
                    drawRect(
                        color = colors.bookPageEdge.copy(alpha = 0.55f),
                        topLeft = Offset(size.width - 2.dp.toPx(), 0f),
                        size = Size(2.dp.toPx(), size.height)
                    )
                }
        )

        // Glassmorphic Format Pill (EPUB / PDF)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.glassFillTop)
                .border(0.75.dp, colors.glassHighlightBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Text(
                text = book.format.label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkPrimary
            )
        }
    }
}

@Composable
private fun TypographicCoverFallback(
    title: String,
    author: String
) {
    val colors = LocalLumenColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.paperSurface, colors.paperElevated)
                )
            )
            .padding(start = 18.dp, end = 14.dp, top = 28.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(2.dp)
                    .background(colors.accentWarm)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = author,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ReadingProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val colors = LocalLumenColors.current
    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(colors.progressTrack)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(colors.accentWarm)
            )
        }
    }
}
