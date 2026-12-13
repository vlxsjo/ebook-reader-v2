package com.lumen.reader

import android.app.Application
import com.lumen.reader.data.local.AppDatabase
import com.lumen.reader.data.preferences.ReaderPreferencesRepository
import com.lumen.reader.data.repository.BookRepository

class LumenApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
    }

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val preferencesRepository: ReaderPreferencesRepository by lazy {
        ReaderPreferencesRepository(applicationContext)
    }
    val repository: BookRepository by lazy {
        BookRepository(
            context = applicationContext,
            bookDao = database.bookDao(),
            bookmarkDao = database.bookmarkDao()
        )
    }
}
