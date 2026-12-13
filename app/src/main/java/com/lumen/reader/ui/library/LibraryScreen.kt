package com.lumen.reader.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumen.reader.data.model.BookEntity
import com.lumen.reader.ui.components.ReadingProgressBar
import com.lumen.reader.ui.components.TactileBookCover
import com.lumen.reader.ui.components.ThemeSelectorPill
import com.lumen.reader.ui.components.glassPanel
import com.lumen.reader.ui.theme.LocalLumenColors
import com.lumen.reader.ui.theme.ReaderThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onThemeSelected: (ReaderThemeMode) -> Unit,
    onFilterSelected: (LibraryFilter) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onImportUris: (List<android.net.Uri>) -> Unit,
    onOpenBook: (BookEntity) -> Unit,
    onOpenBookOptions: (BookEntity) -> Unit,
    onDismissBookSheet: () -> Unit,
    onDeleteBook: (BookEntity) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissMessage: () -> Unit
) {
    val colors = LocalLumenColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    var isSearchVisible by remember { mutableStateOf(false) }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportUris(uris)
        }
    }

    val openImportPicker = {
        documentPickerLauncher.launch(
            arrayOf("application/epub+zip", "application/pdf")
        )
    }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onDismissMessage()
        }
    }

    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        containerColor = colors.paperBackground,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 84.dp)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            if (uiState.totalBookCount == 0 && !uiState.isImporting) {
                EmptyLibraryBookplate(
                    onImportClick = openImportPicker,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = statusBarPadding + 88.dp, bottom = 96.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        top = statusBarPadding + if (isSearchVisible) 156.dp else 104.dp,
                        bottom = navBarPadding + 104.dp,
                        start = 20.dp,
                        end = 20.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(span = { GridItemSpan(2) }) {
                        FilterStrip(
                            selectedFilter = uiState.selectedFilter,
                            totalCount = uiState.totalBookCount,
                            onFilterSelected = onFilterSelected
                        )
                    }

                    if (uiState.books.isEmpty()) {
                        item(span = { GridItemSpan(2) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Nessun volume corrisponde ai criteri.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkMuted
                                )
                            }
                        }
                    } else {
                        items(uiState.books, key = { it.id }) { book ->
                            BookGridCard(
                                book = book,
                                onClick = { onOpenBook(book) },
                                onLongClick = { onOpenBookOptions(book) }
                            )
                        }
                    }
                }
            }

            // Glassmorphic Top Header Bar
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = statusBarPadding + 10.dp, start = 16.dp, end = 16.dp)
                    .glassPanel(RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Libreria",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = when (uiState.totalBookCount) {
                                0 -> "Collezione offline"
                                1 -> "1 volume conservato"
                                else -> "${uiState.totalBookCount} volumi conservati"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ThemeSelectorPill(
                            selectedTheme = uiState.themeMode,
                            onThemeSelected = onThemeSelected
                        )

                        IconButton(
                            onClick = {
                                isSearchVisible = !isSearchVisible
                                if (!isSearchVisible) onSearchQueryChanged("")
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.paperElevated)
                                .border(1.dp, colors.hairlineBorder, CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isSearchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                                contentDescription = "Cerca",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.paperElevated)
                                .border(1.dp, colors.hairlineBorder, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Impostazioni",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isSearchVisible) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChanged,
                        placeholder = {
                            Text(
                                text = "Cerca titolo o autore...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accentWarm,
                            unfocusedBorderColor = colors.hairlineBorder,
                            focusedTextColor = colors.inkPrimary,
                            unfocusedTextColor = colors.inkPrimary,
                            cursorColor = colors.accentWarm
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    )
                }
            }

            // Glassmorphic Floating Import Pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = navBarPadding + 20.dp)
                    .glassPanel(CircleShape)
                    .clickable(enabled = !uiState.isImporting) { openImportPicker() }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.isImporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.accentWarm
                        )
                        Text(
                            text = "Importazione...",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = colors.accentWarm,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Importa libro",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                    }
                }
            }
        }
    }

    // Book Detail & Actions Sheet (opened via long-press on a book card)
    uiState.selectedBookForOptions?.let { book ->
        ModalBottomSheet(
            onDismissRequest = onDismissBookSheet,
            containerColor = colors.paperSurface,
            contentColor = colors.inkPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            BookDetailSheetContent(
                book = book,
                onReadClick = {
                    onDismissBookSheet()
                    onOpenBook(book)
                },
                onDeleteClick = { onDeleteBook(book) }
            )
        }
    }
}

@Composable
private fun FilterStrip(
    selectedFilter: LibraryFilter,
    totalCount: Int,
    onFilterSelected: (LibraryFilter) -> Unit
) {
    val colors = LocalLumenColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LibraryFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) colors.accentWarm else colors.paperSurface)
                    .border(
                        width = 1.dp,
                        color = if (selected) colors.accentWarm else colors.hairlineBorder,
                        shape = CircleShape
                    )
                    .clickable { onFilterSelected(filter) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = if (filter == LibraryFilter.ALL) "${filter.label} ($totalCount)" else filter.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.paperSurface else colors.inkSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookGridCard(
    book: BookEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = LocalLumenColors.current
    val percentInt = (book.progress * 100f).roundToInt().coerceIn(0, 100)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        TactileBookCover(
            book = book,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = book.title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = book.author,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReadingProgressBar(
                progress = book.progress,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (percentInt == 0) "Nuovo" else "$percentInt%",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted
            )
        }
    }
}

@Composable
private fun EmptyLibraryBookplate(
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLumenColors.current
    Box(
        modifier = modifier.padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(colors.paperSurface)
                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(24.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colors.paperElevated)
                    .border(1.dp, colors.hairlineBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoStories,
                    contentDescription = null,
                    tint = colors.accentWarm,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "EX LIBRIS",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "La tua libreria è pronta",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.inkPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Importa i tuoi file EPUB e PDF dal dispositivo per conservarli offline con copertina e avanzamento sincronizzati.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = onImportClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentWarm,
                    contentColor = colors.paperSurface
                ),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Aggiungi EPUB o PDF",
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
private fun BookDetailSheetContent(
    book: BookEntity,
    onReadClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val colors = LocalLumenColors.current
    val percentInt = (book.progress * 100f).roundToInt().coerceIn(0, 100)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            TactileBookCover(
                book = book,
                modifier = Modifier.width(108.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.format.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentWarm
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                ReadingProgressBar(progress = book.progress)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (book.totalPages > 0) {
                        "Avanzamento: $percentInt% · ${book.totalPages} pagine"
                    } else {
                        "Avanzamento: $percentInt%"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDeleteClick,
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Rimuovi")
            }

            Button(
                onClick = onReadClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentWarm,
                    contentColor = colors.paperSurface
                ),
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (percentInt > 0) "Continua" else "Leggi")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
