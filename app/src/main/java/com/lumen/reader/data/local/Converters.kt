package com.lumen.reader.data.local

import androidx.room.TypeConverter
import com.lumen.reader.data.model.BookFormat

class Converters {
    @TypeConverter
    fun fromBookFormat(format: BookFormat): String = format.name

    @TypeConverter
    fun toBookFormat(value: String): BookFormat = BookFormat.fromString(value)
}
