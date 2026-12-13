package com.lumen.reader.data.preferences

import android.content.Context
import com.lumen.reader.ui.theme.ReaderThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class LibrarySortOrder(val label: String, val subtitle: String) {
    RECENTLY_READ("Letti di recente", "Ultimi libri aperti in cima"),
    RECENTLY_ADDED("Aggiunti di recente", "Ordine cronologico di importazione"),
    TITLE_ASC("Titolo (A–Z)", "Ordine alfabetico per titolo"),
    AUTHOR_ASC("Autore (A–Z)", "Ordine alfabetico per autore"),
    PROGRESS_DESC("Avanzamento", "Dal più letto al meno letto");

    companion object {
        fun fromName(name: String?): LibrarySortOrder =
            entries.find { it.name == name } ?: RECENTLY_READ
    }
}

data class ReaderSettings(
    val themeMode: ReaderThemeMode = ReaderThemeMode.WARM_IVORY,
    val epubFontSize: Double = 1.0,       // 0.75 .. 2.00 (100% = 1.0)
    val epubLineHeight: Double = 1.5,     // 1.10 .. 2.20
    val epubPageMargins: Double = 1.0,    // 0.50 .. 2.00
    val keepScreenOn: Boolean = true,
    val librarySortOrder: LibrarySortOrder = LibrarySortOrder.RECENTLY_READ
)

class ReaderPreferencesRepository(context: Context) {

    private val prefs = context.getSharedPreferences("lumen_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<ReaderSettings> = _settings.asStateFlow()

    private fun loadSettings(): ReaderSettings {
        val themeName = prefs.getString(KEY_THEME_MODE, ReaderThemeMode.WARM_IVORY.name)
        val theme = ReaderThemeMode.entries.find { it.name == themeName } ?: ReaderThemeMode.WARM_IVORY

        val fontSize = prefs.getFloat(KEY_EPUB_FONT_SIZE, 1.0f).toDouble().coerceIn(0.75, 2.0)
        val lineHeight = prefs.getFloat(KEY_EPUB_LINE_HEIGHT, 1.5f).toDouble().coerceIn(1.1, 2.2)
        val pageMargins = prefs.getFloat(KEY_EPUB_PAGE_MARGINS, 1.0f).toDouble().coerceIn(0.5, 2.0)
        val keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true)
        val sortOrder = LibrarySortOrder.fromName(prefs.getString(KEY_LIBRARY_SORT_ORDER, null))

        return ReaderSettings(
            themeMode = theme,
            epubFontSize = fontSize,
            epubLineHeight = lineHeight,
            epubPageMargins = pageMargins,
            keepScreenOn = keepScreenOn,
            librarySortOrder = sortOrder
        )
    }

    fun setThemeMode(mode: ReaderThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _settings.update { it.copy(themeMode = mode) }
    }

    fun setEpubFontSize(size: Double) {
        val clamped = (Math.round(size * 20) / 20.0).coerceIn(0.75, 2.0)
        prefs.edit().putFloat(KEY_EPUB_FONT_SIZE, clamped.toFloat()).apply()
        _settings.update { it.copy(epubFontSize = clamped) }
    }

    fun setEpubLineHeight(lineHeight: Double) {
        val clamped = (Math.round(lineHeight * 10) / 10.0).coerceIn(1.1, 2.2)
        prefs.edit().putFloat(KEY_EPUB_LINE_HEIGHT, clamped.toFloat()).apply()
        _settings.update { it.copy(epubLineHeight = clamped) }
    }

    fun setEpubPageMargins(margins: Double) {
        val clamped = (Math.round(margins * 4) / 4.0).coerceIn(0.5, 2.0)
        prefs.edit().putFloat(KEY_EPUB_PAGE_MARGINS, clamped.toFloat()).apply()
        _settings.update { it.copy(epubPageMargins = clamped) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply()
        _settings.update { it.copy(keepScreenOn = enabled) }
    }

    fun setLibrarySortOrder(order: LibrarySortOrder) {
        prefs.edit().putString(KEY_LIBRARY_SORT_ORDER, order.name).apply()
        _settings.update { it.copy(librarySortOrder = order) }
    }

    fun resetToDefaults() {
        val defaults = ReaderSettings()
        prefs.edit()
            .putString(KEY_THEME_MODE, defaults.themeMode.name)
            .putFloat(KEY_EPUB_FONT_SIZE, defaults.epubFontSize.toFloat())
            .putFloat(KEY_EPUB_LINE_HEIGHT, defaults.epubLineHeight.toFloat())
            .putFloat(KEY_EPUB_PAGE_MARGINS, defaults.epubPageMargins.toFloat())
            .putBoolean(KEY_KEEP_SCREEN_ON, defaults.keepScreenOn)
            .putString(KEY_LIBRARY_SORT_ORDER, defaults.librarySortOrder.name)
            .apply()
        _settings.value = defaults
    }

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_EPUB_FONT_SIZE = "epub_font_size"
        private const val KEY_EPUB_LINE_HEIGHT = "epub_line_height"
        private const val KEY_EPUB_PAGE_MARGINS = "epub_page_margins"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_LIBRARY_SORT_ORDER = "library_sort_order"
    }
}
