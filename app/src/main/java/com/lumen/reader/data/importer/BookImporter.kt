package com.lumen.reader.data.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Xml
import com.lumen.reader.data.model.BookEntity
import com.lumen.reader.data.model.BookFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipFile

class BookImporter(private val context: Context) {

    private val booksDir: File by lazy {
        File(context.filesDir, "books").apply { if (!exists()) mkdirs() }
    }
    private val coversDir: File by lazy {
        File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }
    }

    suspend fun importFromUri(uri: Uri): Result<BookEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: "Libro_${System.currentTimeMillis()}"
            val mimeType = context.contentResolver.getType(uri).orEmpty()
            val format = detectFormat(displayName, mimeType)
            val extension = if (format == BookFormat.PDF) "pdf" else "epub"

            val uniqueId = UUID.randomUUID().toString()
            val destFile = File(booksDir, "$uniqueId.$extension")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            } ?: throw IllegalStateException("Impossibile leggere il file selezionato.")

            if (!destFile.exists() || destFile.length() == 0L) {
                runCatching { destFile.delete() }
                throw IllegalStateException("Il file importato risulta vuoto o non accessibile.")
            }

            val fallbackTitle = displayName
                .substringBeforeLast('.')
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .ifEmpty { "Senza titolo" }

            when (format) {
                BookFormat.PDF -> extractPdfBook(destFile, uniqueId, fallbackTitle)
                BookFormat.EPUB -> extractEpubBook(destFile, uniqueId, fallbackTitle)
            }
        }
    }

    private fun detectFormat(fileName: String, mimeType: String): BookFormat {
        return when {
            fileName.endsWith(".pdf", ignoreCase = true) || mimeType.contains("pdf", ignoreCase = true) -> BookFormat.PDF
            else -> BookFormat.EPUB
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) return cursor.getString(index)
                }
            }
        }
        return uri.lastPathSegment
    }

    private fun extractPdfBook(pdfFile: File, uniqueId: String, fallbackTitle: String): BookEntity {
        var coverPath: String? = null
        var pageCount = 0

        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount
                    if (pageCount > 0) {
                        renderer.openPage(0).use { page ->
                            val targetWidth = 480
                            val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                            val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)

                            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bitmap)
                            canvas.drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val coverFile = File(coversDir, "$uniqueId.png")
                            FileOutputStream(coverFile).use { out ->
                                bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                                out.flush()
                            }
                            bitmap.recycle()
                            coverPath = coverFile.absolutePath
                        }
                    }
                }
            }
        }

        return BookEntity(
            title = fallbackTitle,
            author = "Documento PDF",
            filePath = pdfFile.absolutePath,
            coverPath = coverPath,
            format = BookFormat.PDF,
            progress = 0f,
            totalPages = pageCount
        )
    }

    private fun extractEpubBook(epubFile: File, uniqueId: String, fallbackTitle: String): BookEntity {
        var extractedTitle: String? = null
        var extractedAuthor: String? = null
        var coverPath: String? = null

        runCatching {
            ZipFile(epubFile).use { zip ->
                val containerEntry = zip.getEntry("META-INF/container.xml") ?: return@use
                val opfRelativePath = zip.getInputStream(containerEntry).use { parseContainerOpfPath(it) } ?: return@use
                val opfEntry = zip.getEntry(opfRelativePath) ?: return@use
                val opfDir = opfRelativePath.substringBeforeLast('/', "")

                val opfMetadata = zip.getInputStream(opfEntry).use { parseOpfMetadata(it) }
                extractedTitle = opfMetadata.title?.takeIf { it.isNotBlank() }
                extractedAuthor = opfMetadata.author?.takeIf { it.isNotBlank() }

                val rawCoverHref = opfMetadata.coverHref
                if (!rawCoverHref.isNullOrBlank()) {
                    val decodedHref = Uri.decode(rawCoverHref)
                    val fullCoverEntryPath = if (opfDir.isEmpty()) decodedHref else "$opfDir/$decodedHref"
                    val coverEntry = zip.getEntry(fullCoverEntryPath)
                        ?: zip.entries().asSequence().firstOrNull {
                            it.name.endsWith(decodedHref.substringAfterLast('/'), ignoreCase = true)
                        }

                    if (coverEntry != null && !coverEntry.isDirectory) {
                        val ext = coverEntry.name.substringAfterLast('.', "jpg")
                        val coverFile = File(coversDir, "$uniqueId.$ext")
                        zip.getInputStream(coverEntry).use { input ->
                            FileOutputStream(coverFile).use { output ->
                                input.copyTo(output)
                                output.flush()
                            }
                        }
                        coverPath = coverFile.absolutePath
                    }
                }
            }
        }

        return BookEntity(
            title = extractedTitle ?: fallbackTitle,
            author = extractedAuthor ?: "Autore sconosciuto",
            filePath = epubFile.absolutePath,
            coverPath = coverPath,
            format = BookFormat.EPUB,
            progress = 0f
        )
    }

    private fun parseContainerOpfPath(inputStream: java.io.InputStream): String? {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, null)
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name.endsWith("rootfile")) {
                val fullPath = parser.getAttributeValue(null, "full-path")
                if (!fullPath.isNullOrBlank()) return fullPath
            }
            eventType = parser.next()
        }
        return null
    }

    private data class OpfParsedData(
        val title: String?,
        val author: String?,
        val coverHref: String?
    )

    private fun parseOpfMetadata(inputStream: java.io.InputStream): OpfParsedData {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, null)

        var title: String? = null
        var author: String? = null
        var coverMetaId: String? = null
        var directCoverHref: String? = null
        val manifestItems = mutableMapOf<String, String>()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                val tagName = parser.name.substringAfterLast(':')
                when (tagName) {
                    "title" -> {
                        if (title == null) {
                            title = runCatching { parser.nextText().trim() }.getOrNull()
                        }
                    }
                    "creator" -> {
                        if (author == null) {
                            author = runCatching { parser.nextText().trim() }.getOrNull()
                        }
                    }
                    "meta" -> {
                        val nameAttr = parser.getAttributeValue(null, "name")
                        val contentAttr = parser.getAttributeValue(null, "content")
                        if (nameAttr == "cover" && !contentAttr.isNullOrBlank()) {
                            coverMetaId = contentAttr
                        }
                    }
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id")
                        val href = parser.getAttributeValue(null, "href")
                        val properties = parser.getAttributeValue(null, "properties").orEmpty()
                        if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                            manifestItems[id] = href
                            if (properties.split(" ").contains("cover-image")) {
                                directCoverHref = href
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        val resolvedCoverHref = directCoverHref ?: coverMetaId?.let { manifestItems[it] }
        return OpfParsedData(
            title = title,
            author = author,
            coverHref = resolvedCoverHref
        )
    }

    companion object {
        fun resolveExistingBookFile(context: Context, storedPath: String): File? {
            val direct = File(storedPath)
            if (direct.exists() && direct.length() > 0L) return direct

            val fallback = File(File(context.filesDir, "books"), direct.name)
            if (fallback.exists() && fallback.length() > 0L) return fallback

            return null
        }

        fun resolveExistingCoverFile(context: Context, storedPath: String?): File? {
            if (storedPath.isNullOrBlank()) return null
            val direct = File(storedPath)
            if (direct.exists() && direct.length() > 0L) return direct

            val fallback = File(File(context.filesDir, "covers"), direct.name)
            if (fallback.exists() && fallback.length() > 0L) return fallback

            return null
        }
    }
}
