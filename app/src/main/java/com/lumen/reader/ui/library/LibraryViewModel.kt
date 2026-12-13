package com.lumen.reader.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lumen.reader.data.model.BookEntity
import com.lumen.reader.data.model.BookFormat
import com.lumen.reader.data.preferences.LibrarySortOrder
import com.lumen.reader.data.preferences.ReaderPreferencesRepository
import com.lumen.reader.data.repository.BookRepository
import com.lumen.reader.ui.theme.ReaderThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
    ALL("Tutti"),
    EPUB("EPUB"),
    PDF("PDF")
}

data class LibraryUiState(
    val books: List<BookEntity> = emptyList(),
    val totalBookCount: Int = 0,
    val themeMode: ReaderThemeMode = ReaderThemeMode.WARM_IVORY,
    val sortOrder: LibrarySortOrder = LibrarySortOrder.RECENTLY_READ,
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val searchQuery: String = "",
    val isImporting: Boolean = false,
    val selectedBookForOptions: BookEntity? = null,
    val userMessage: String? = null
)

class LibraryViewModel(
    private val repository: BookRepository,
    private val preferencesRepository: ReaderPreferencesRepository
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    private val _searchQuery = MutableStateFlow("")
    private val _isImporting = MutableStateFlow(false)
    private val _selectedBook = MutableStateFlow<BookEntity?>(null)
    private val _userMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.observeLibrary(),
        preferencesRepository.settings,
        _selectedFilter,
        _searchQuery,
        combine(_isImporting, _selectedBook, _userMessage) { importing, selected, msg ->
            Triple(importing, selected, msg)
        }
    ) { allBooks, settings, filter, query, extras ->
        val filtered = allBooks.filter { book ->
            val matchesFormat = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.EPUB -> book.format == BookFormat.EPUB
                LibraryFilter.PDF -> book.format == BookFormat.PDF
            }
            val matchesQuery = query.isBlank() ||
                book.title.contains(query, ignoreCase = true) ||
                book.author.contains(query, ignoreCase = true)
            matchesFormat && matchesQuery
        }

        val sorted = when (settings.librarySortOrder) {
            LibrarySortOrder.RECENTLY_READ -> filtered.sortedByDescending {
                if (it.lastOpenedAt > 0L) it.lastOpenedAt else it.addedAt
            }
            LibrarySortOrder.RECENTLY_ADDED -> filtered.sortedByDescending { it.addedAt }
            LibrarySortOrder.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            LibrarySortOrder.AUTHOR_ASC -> filtered.sortedBy { it.author.lowercase() }
            LibrarySortOrder.PROGRESS_DESC -> filtered.sortedWith(
                compareByDescending<BookEntity> { it.progress }.thenByDescending { it.lastOpenedAt }
            )
        }

        LibraryUiState(
            books = sorted,
            totalBookCount = allBooks.size,
            themeMode = settings.themeMode,
            sortOrder = settings.librarySortOrder,
            selectedFilter = filter,
            searchQuery = query,
            isImporting = extras.first,
            selectedBookForOptions = extras.second,
            userMessage = extras.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(
            themeMode = preferencesRepository.settings.value.themeMode,
            sortOrder = preferencesRepository.settings.value.librarySortOrder
        )
    )

    fun setTheme(mode: ReaderThemeMode) {
        preferencesRepository.setThemeMode(mode)
    }

    fun setFormatFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun importBooks(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            var successCount = 0
            var failCount = 0

            uris.forEach { uri ->
                repository.importBook(uri)
                    .onSuccess { successCount++ }
                    .onFailure { failCount++ }
            }

            _isImporting.value = false
            _userMessage.value = when {
                successCount > 0 && failCount == 0 ->
                    if (successCount == 1) "Libro aggiunto alla libreria." else "$successCount libri aggiunti alla libreria."
                successCount > 0 && failCount > 0 ->
                    "$successCount importati, $failCount non riusciti."
                else -> "Impossibile importare il file selezionato."
            }
        }
    }

    fun openBookOptions(book: BookEntity) {
        _selectedBook.value = book
    }

    fun dismissBookOptions() {
        _selectedBook.value = null
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            if (_selectedBook.value?.id == book.id) {
                _selectedBook.value = null
            }
            repository.deleteBook(book)
            _userMessage.value = "Libro rimosso dalla libreria."
        }
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }
}

class LibraryViewModelFactory(
    private val repository: BookRepository,
    private val preferencesRepository: ReaderPreferencesRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return LibraryViewModel(repository, preferencesRepository) as T
    }
}
