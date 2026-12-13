package com.lumen.reader

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lumen.reader.data.model.BookFormat
import com.lumen.reader.ui.library.LibraryScreen
import com.lumen.reader.ui.library.LibraryViewModel
import com.lumen.reader.ui.library.LibraryViewModelFactory
import com.lumen.reader.ui.reader.EpubReaderScreen
import com.lumen.reader.ui.reader.PdfReaderScreen
import com.lumen.reader.ui.settings.SettingsScreen
import com.lumen.reader.ui.theme.LocalLumenColors
import com.lumen.reader.ui.theme.LumenReaderTheme
import com.lumen.reader.ui.theme.ReaderThemeMode

private sealed interface AppDestination {
    data object Library : AppDestination
    data object Settings : AppDestination
    data class Reader(val bookId: Long, val format: BookFormat) : AppDestination
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Il fragment di Readium non può essere ripristinato dopo la chiusura del processo
        // (il suo contenitore non esiste più): si riparte sempre dalla libreria.
        // La posizione di lettura è comunque salvata nel database.
        super.onCreate(null)
        val app = application as LumenApplication

        setContent {
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModelFactory(app.repository, app.preferencesRepository)
            )
            val uiState by libraryViewModel.uiState.collectAsState()
            val settings by app.preferencesRepository.settings.collectAsState()
            var destination by remember { mutableStateOf<AppDestination>(AppDestination.Library) }
            var crashReport by remember { mutableStateOf(CrashReporter.read(app)) }

            LaunchedEffect(settings.themeMode) {
                val isDark = settings.themeMode == ReaderThemeMode.BLACK_BEIGE
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            // Keep screen awake during reading when enabled in Settings
            val shouldKeepScreenOn = destination is AppDestination.Reader && settings.keepScreenOn
            DisposableEffect(shouldKeepScreenOn) {
                if (shouldKeepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LumenReaderTheme(themeMode = settings.themeMode) {
                when (val current = destination) {
                    AppDestination.Library -> {
                        LibraryScreen(
                            uiState = uiState,
                            onThemeSelected = libraryViewModel::setTheme,
                            onFilterSelected = libraryViewModel::setFormatFilter,
                            onSearchQueryChanged = libraryViewModel::setSearchQuery,
                            onImportUris = libraryViewModel::importBooks,
                            onOpenBook = { book ->
                                destination = AppDestination.Reader(book.id, book.format)
                            },
                            onOpenBookOptions = libraryViewModel::openBookOptions,
                            onDismissBookSheet = libraryViewModel::dismissBookOptions,
                            onDeleteBook = libraryViewModel::deleteBook,
                            onOpenSettings = {
                                destination = AppDestination.Settings
                            },
                            onDismissMessage = libraryViewModel::clearUserMessage
                        )
                    }

                    AppDestination.Settings -> {
                        SettingsScreen(
                            settings = settings,
                            onBack = { destination = AppDestination.Library },
                            onThemeSelected = app.preferencesRepository::setThemeMode,
                            onFontSizeChanged = app.preferencesRepository::setEpubFontSize,
                            onLineHeightChanged = app.preferencesRepository::setEpubLineHeight,
                            onPageMarginsChanged = app.preferencesRepository::setEpubPageMargins,
                            onKeepScreenOnChanged = app.preferencesRepository::setKeepScreenOn,
                            onSortOrderChanged = app.preferencesRepository::setLibrarySortOrder,
                            onResetDefaults = app.preferencesRepository::resetToDefaults
                        )
                    }

                    is AppDestination.Reader -> {
                        when (current.format) {
                            BookFormat.EPUB -> {
                                EpubReaderScreen(
                                    bookId = current.bookId,
                                    repository = app.repository,
                                    settings = settings,
                                    onFontSizeChanged = app.preferencesRepository::setEpubFontSize,
                                    onLineHeightChanged = app.preferencesRepository::setEpubLineHeight,
                                    onPageMarginsChanged = app.preferencesRepository::setEpubPageMargins,
                                    onThemeSelected = app.preferencesRepository::setThemeMode,
                                    onBackToLibrary = { destination = AppDestination.Library }
                                )
                            }

                            BookFormat.PDF -> {
                                PdfReaderScreen(
                                    bookId = current.bookId,
                                    repository = app.repository,
                                    settings = settings,
                                    onThemeSelected = app.preferencesRepository::setThemeMode,
                                    onBackToLibrary = { destination = AppDestination.Library }
                                )
                            }
                        }
                    }
                }

                crashReport?.let { report ->
                    CrashReportDialog(
                        report = report,
                        onDismiss = {
                            CrashReporter.clear(app)
                            crashReport = null
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CrashReportDialog(report: String, onDismiss: () -> Unit) {
    val colors = LocalLumenColors.current
    val clipboard = LocalClipboardManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.paperSurface,
        titleContentColor = colors.inkPrimary,
        textContentColor = colors.inkSecondary,
        title = { Text("L'app si è chiusa in modo imprevisto") },
        text = {
            Column {
                Text(
                    text = "Premi «Copia» e incolla il testo nella chat: serve a trovare la causa.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = report.take(6000),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { clipboard.setText(AnnotatedString(report)) }) {
                Text("Copia")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Chiudi") }
        }
    )
}
