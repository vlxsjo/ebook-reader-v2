package com.lumen.reader.data.model

enum class BookFormat(val label: String) {
    EPUB("EPUB"),
    PDF("PDF");

    companion object {
        fun fromString(value: String): BookFormat =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: EPUB
    }
}
