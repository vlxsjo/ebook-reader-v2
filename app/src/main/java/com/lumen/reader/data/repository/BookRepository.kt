package com.lumen.reader.data.repository

import android.content.Context
import android.net.Uri
import com.lumen.reader.data.importer.BookImporter
import com.lumen.reader.data.local.BookDao
import com.lumen.reader.data.local.BookmarkDao
import com.lumen.reader.data.model.BookEntity
import com.lumen.reader.data.model.BookmarkEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class BookRepository(
    private val context: Context,
    private val bookDao: BookDao,
    private val bookmarkDao: BookmarkDao
) {
    private val importer = BookImporter(context)

    // Scope legato all'applicazione: i salvataggi lanciati qui non vengono
    // annullati quando una schermata esce dalla composizione.
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun observeLibrary(): Flow<List<BookEntity>> = bookDao.observeAllBooks()

    fun observeBook(bookId: Long): Flow<BookEntity?> = bookDao.observeBookById(bookId)

    suspend fun getBookById(bookId: Long): BookEntity? = bookDao.getBookById(bookId)

    fun observeBookmarks(bookId: Long): Flow<List<BookmarkEntity>> =
        bookmarkDao.observeBookmarksForBook(bookId)

    suspend fun importBook(uri: Uri): Result<BookEntity> {
        return importer.importFromUri(uri).mapCatching { parsedBook ->
            val insertedId = bookDao.insertBook(parsedBook)
            parsedBook.copy(id = insertedId)
        }
    }

    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        bookDao.deleteBook(book)
        BookImporter.resolveExistingBookFile(context, book.filePath)?.let { runCatching { it.delete() } }
        BookImporter.resolveExistingCoverFile(context, book.coverPath)?.let { runCatching { it.delete() } }
    }

    suspend fun updateProgress(bookId: Long, progress: Float, positionJson: String?) {
        bookDao.updateReadingProgress(bookId, progress.coerceIn(0f, 1f), positionJson)
    }

    /** Salva la posizione di lettura senza dipendere dal ciclo di vita della schermata. */
    fun saveProgressDetached(bookId: Long, progress: Float, positionJson: String?) {
        appScope.launch {
            runCatching { updateProgress(bookId, progress, positionJson) }
        }
    }

    suspend fun addBookmark(bookmark: BookmarkEntity): Long = withContext(Dispatchers.IO) {
        bookmarkDao.insertBookmark(bookmark)
    }

    suspend fun deleteBookmark(bookmark: BookmarkEntity) = withContext(Dispatchers.IO) {
        bookmarkDao.deleteBookmark(bookmark)
    }

    suspend fun updateTotalPages(bookId: Long, totalPages: Int) {
        if (totalPages > 0) {
            bookDao.updateTotalPages(bookId, totalPages)
        }
    }

    fun resolveBookFile(book: BookEntity): File? =
        BookImporter.resolveExistingBookFile(context, book.filePath)
}
