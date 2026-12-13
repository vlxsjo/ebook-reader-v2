package com.lumen.reader.ui.reader

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lumen.reader.data.model.BookEntity
import com.lumen.reader.data.model.BookmarkEntity
import com.lumen.reader.data.preferences.ReaderSettings
import com.lumen.reader.data.repository.BookRepository
import com.lumen.reader.ui.components.BookmarkListContent
import com.lumen.reader.ui.components.ThemeSelectorPill
import com.lumen.reader.ui.components.glassPanel
import com.lumen.reader.ui.theme.LocalLumenColors
import com.lumen.reader.ui.theme.ReaderThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

private class SafePdfDocument(file: File) {
    private val mutex = Mutex()
    private val pfd: ParcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer: PdfRenderer = PdfRenderer(pfd)
    private var isClosed = false

    val pageCount: Int = renderer.pageCount

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (isClosed || pageIndex < 0 || pageIndex >= pageCount) return@withLock null
            try {
                renderer.openPage(pageIndex).use { page ->
                    val safeWidth = targetWidthPx.coerceIn(360, 2600)
                    val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                    val safeHeight = (safeWidth * aspect).toInt().coerceIn(1, 6000)

                    val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bitmap)
                    canvas.drawColor(AndroidColor.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            } catch (e: Exception) {
                null
            } catch (e: OutOfMemoryError) {
                null
            }
        }
    }

    suspend fun close() = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!isClosed) {
                isClosed = true
                runCatching { renderer.close() }
                runCatching { pfd.close() }
            }
        }
    }
}

private fun parseSavedPdfPage(positionJson: String?, progress: Float, pageCount: Int): Int {
    if (pageCount <= 0) return 0
    if (!positionJson.isNullOrBlank()) {
        runCatching {
            val obj = JSONObject(positionJson)
            if (obj.has("page")) {
                return obj.getInt("page").coerceIn(0, pageCount - 1)
            }
        }
        positionJson.trim().toIntOrNull()?.let { directPage ->
            return directPage.coerceIn(0, pageCount - 1)
        }
    }
    if (progress > 0f) {
        return ((progress * pageCount).roundToInt() - 1).coerceIn(0, pageCount - 1)
    }
    return 0
}

private fun bookmarkPage(bookmark: BookmarkEntity): Int? =
    runCatching { JSONObject(bookmark.positionJson).getInt("page") }.getOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    bookId: Long,
    repository: BookRepository,
    settings: ReaderSettings,
    onThemeSelected: (ReaderThemeMode) -> Unit,
    onBackToLibrary: () -> Unit
) {
    val colors = LocalLumenColors.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    var book by remember { mutableStateOf<BookEntity?>(null) }
    var pdfDoc by remember { mutableStateOf<SafePdfDocument?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showHud by remember { mutableStateOf(true) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize(1080, 1920)) }

    fun savePdfPosition(pageIndex: Int, total: Int) {
        if (total <= 0) return
        val progress = ((pageIndex + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val posJson = JSONObject().put("page", pageIndex).toString()
        repository.saveProgressDetached(bookId, progress, posJson)
    }

    val handleExit = {
        savePdfPosition(currentPage, pageCount)
        onBackToLibrary()
    }

    BackHandler(onBack = handleExit)

    // Open PDF document
    LaunchedEffect(bookId) {
        isLoading = true
        errorMessage = null
        val loadedBook = repository.getBookById(bookId)
        if (loadedBook == null) {
            errorMessage = "Impossibile trovare il documento nel database."
            isLoading = false
            return@LaunchedEffect
        }
        book = loadedBook

        val pdfFile = repository.resolveBookFile(loadedBook)
        if (pdfFile == null) {
            errorMessage = "Il file PDF non è più presente nella memoria locale."
            isLoading = false
            return@LaunchedEffect
        }

        val opened = withContext(Dispatchers.IO) {
            runCatching { SafePdfDocument(pdfFile) }.getOrNull()
        }

        if (opened == null || opened.pageCount <= 0) {
            errorMessage = "Impossibile aprire questo file PDF o il documento non contiene pagine."
            isLoading = false
            return@LaunchedEffect
        }

        pdfDoc = opened
        pageCount = opened.pageCount
        if (loadedBook.totalPages != opened.pageCount) {
            repository.updateTotalPages(bookId, opened.pageCount)
        }
        currentPage = parseSavedPdfPage(loadedBook.lastPositionJson, loadedBook.progress, opened.pageCount)
        isLoading = false
    }

    // Close PDF document on exit
    DisposableEffect(pdfDoc) {
        val doc = pdfDoc
        onDispose {
            if (doc != null) {
                kotlinx.coroutines.GlobalScope.launch(Dispatchers.IO) {
                    doc.close()
                }
            }
        }
    }

    // Render current page bitmap (re-renders at higher DPI when zoomed in)
    val renderQualityMultiplier = if (scale > 1.45f) 2.2f else 1.25f
    LaunchedEffect(pdfDoc, currentPage, viewportSize.width, renderQualityMultiplier) {
        val doc = pdfDoc ?: return@LaunchedEffect
        if (pageCount <= 0) return@LaunchedEffect

        val targetWidth = ((viewportSize.width.coerceAtLeast(720)) * renderQualityMultiplier).toInt()
        val rendered = doc.renderPage(currentPage, targetWidth)
        if (rendered != null) {
            // Non si fa recycle() del bitmap precedente: Compose potrebbe ancora disegnarlo
            // ("Canvas: trying to use a recycled bitmap"). Ci pensa il garbage collector.
            pageBitmap = rendered
        }
        savePdfPosition(currentPage, pageCount)
    }

    fun goToPage(target: Int) {
        if (pageCount <= 0) return
        val clamped = target.coerceIn(0, pageCount - 1)
        if (clamped != currentPage) {
            scale = 1f
            offset = Offset.Zero
            currentPage = clamped
        }
    }

    val bookmarks by repository.observeBookmarks(bookId).collectAsState(initial = emptyList())
    val bookmarksByPage = remember(bookmarks) {
        bookmarks.mapNotNull { bm -> bookmarkPage(bm)?.let { page -> page to bm } }.toMap()
    }
    val isCurrentPageBookmarked = bookmarksByPage.containsKey(currentPage)

    fun toggleBookmark() {
        if (pageCount <= 0) return
        val page = currentPage
        val total = pageCount
        val existing = bookmarksByPage[page]
        coroutineScope.launch {
            if (existing != null) {
                repository.deleteBookmark(existing)
            } else {
                repository.addBookmark(
                    BookmarkEntity(
                        bookId = bookId,
                        title = "Pagina ${page + 1}",
                        positionJson = JSONObject().put("page", page).toString(),
                        progress = ((page + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    )
                )
            }
        }
    }

    // Subtle paper tint in Warm Ivory mode, soft contrast inversion in Night mode
    val pageColorFilter = remember(settings.themeMode) {
        when (settings.themeMode) {
            ReaderThemeMode.PURE_WHITE -> null
            ReaderThemeMode.WARM_IVORY -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.98f, 0f, 0f, 0f, 0f,
                        0f, 0.96f, 0f, 0f, 0f,
                        0f, 0f, 0.90f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            ReaderThemeMode.BLACK_BEIGE -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.88f, 0f, 0f, 0f, 232f,
                        0f, -0.88f, 0f, 0f, 224f,
                        0f, 0f, -0.88f, 0f, 202f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
    }

    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paperBackground)
            .onSizeChanged { viewportSize = it }
    ) {
        when {
            isLoading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(
                        color = colors.accentWarm,
                        strokeWidth = 2.5.dp
                    )
                    Text(
                        text = "Caricamento documento PDF...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
            }

            errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.paperSurface)
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Impossibile aprire il PDF",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onBackToLibrary,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentWarm,
                            contentColor = colors.paperSurface
                        ),
                        shape = CircleShape
                    ) {
                        Text("Torna alla libreria")
                    }
                }
            }

            else -> {
                var dragAccumX by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(currentPage, pageCount) {
                            detectTapGestures(
                                onDoubleTap = { tapOffset ->
                                    if (scale > 1.15f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        val newScale = 2.2f
                                        val centerX = viewportSize.width / 2f
                                        val centerY = viewportSize.height / 2f
                                        val maxX = (viewportSize.width * (newScale - 1f)) / 2f
                                        val maxY = (viewportSize.height * (newScale - 1f)) / 2f
                                        scale = newScale
                                        offset = Offset(
                                            x = ((centerX - tapOffset.x) * (newScale - 1f)).coerceIn(-maxX, maxX),
                                            y = ((centerY - tapOffset.y) * (newScale - 1f)).coerceIn(-maxY, maxY)
                                        )
                                    }
                                },
                                onTap = { tapOffset ->
                                    val w = viewportSize.width.coerceAtLeast(1)
                                    if (scale <= 1.05f) {
                                        when {
                                            tapOffset.x < w * 0.20f -> goToPage(currentPage - 1)
                                            tapOffset.x > w * 0.80f -> goToPage(currentPage + 1)
                                            else -> showHud = !showHud
                                        }
                                    } else {
                                        showHud = !showHud
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = newScale
                                if (newScale <= 1.02f) {
                                    offset = Offset.Zero
                                } else {
                                    val maxX = (viewportSize.width * (newScale - 1f)) / 2f
                                    val maxY = (viewportSize.height * (newScale - 1f)) / 2f
                                    offset = Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                    )
                                }
                            }
                        }
                        .pointerInput(currentPage, pageCount, scale) {
                            if (scale <= 1.05f) {
                                detectHorizontalDragGestures(
                                    onDragStart = { dragAccumX = 0f },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        dragAccumX += dragAmount
                                    },
                                    onDragEnd = {
                                        val threshold = with(density) { 48.dp.toPx() }
                                        if (dragAccumX < -threshold) {
                                            goToPage(currentPage + 1)
                                        } else if (dragAccumX > threshold) {
                                            goToPage(currentPage - 1)
                                        }
                                        dragAccumX = 0f
                                    }
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = pageBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Pagina ${currentPage + 1} di $pageCount",
                            contentScale = ContentScale.Fit,
                            colorFilter = pageColorFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                                .shadow(
                                    elevation = 10.dp,
                                    shape = RoundedCornerShape(4.dp)
                                )
                        )
                    }
                }
            }
        }

        // Top Glassmorphic PDF HUD
        AnimatedVisibility(
            visible = showHud && !isLoading && errorMessage == null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusBarPadding + 10.dp, start = 14.dp, end = 14.dp)
                    .glassPanel(RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = handleExit,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.paperElevated)
                        .border(1.dp, colors.hairlineBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Torna alla libreria",
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = book?.title ?: "Documento PDF",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (pageCount > 0) {
                            val pct = (((currentPage + 1).toFloat() / pageCount.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                            "Pagina ${currentPage + 1} di $pageCount · $pct%"
                        } else "PDF",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                }

                ThemeSelectorPill(
                    selectedTheme = settings.themeMode,
                    onThemeSelected = onThemeSelected
                )
            }
        }

        // Bottom Glassmorphic PDF Controls (Zoom + Page Navigation + Scrubber)
        AnimatedVisibility(
            visible = showHud && !isLoading && errorMessage == null,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val zoomPercent = (scale * 100f).roundToInt()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = navBarPadding + 12.dp, start = 14.dp, end = 14.dp)
                    .glassPanel(RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Zoom bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.paperElevated)
                                .border(1.dp, colors.hairlineBorder, CircleShape)
                                .clickable {
                                    val nextScale = (scale - 0.35f).coerceIn(1f, 4f)
                                    scale = nextScale
                                    if (nextScale <= 1.02f) offset = Offset.Zero
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ZoomOut,
                                contentDescription = "Riduci zoom",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.paperElevated)
                                .border(1.dp, colors.hairlineBorder, CircleShape)
                                .clickable {
                                    scale = 1f
                                    offset = Offset.Zero
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Zoom $zoomPercent%",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkPrimary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.paperElevated)
                                .border(1.dp, colors.hairlineBorder, CircleShape)
                                .clickable {
                                    scale = (scale + 0.35f).coerceIn(1f, 4f)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ZoomIn,
                                contentDescription = "Aumenta zoom",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.paperElevated)
                                .border(1.dp, colors.hairlineBorder, CircleShape)
                                .clickable { toggleBookmark() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isCurrentPageBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isCurrentPageBookmarked) "Rimuovi segnalibro" else "Aggiungi segnalibro",
                                tint = if (isCurrentPageBookmarked) colors.accentWarm else colors.inkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.paperElevated)
                                .border(1.dp, colors.hairlineBorder, CircleShape)
                                .clickable { showBookmarksSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Bookmarks,
                                contentDescription = "Elenco segnalibri",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Page navigation & slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { goToPage(currentPage - 1) },
                        enabled = currentPage > 0,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.paperElevated)
                            .border(1.dp, colors.hairlineBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.NavigateBefore,
                            contentDescription = "Pagina precedente",
                            tint = if (currentPage > 0) colors.inkPrimary else colors.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (pageCount > 1) {
                        Slider(
                            value = currentPage.toFloat(),
                            onValueChange = { goToPage(it.roundToInt()) },
                            valueRange = 0f..(pageCount - 1).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accentWarm,
                                activeTrackColor = colors.accentWarm,
                                inactiveTrackColor = colors.progressTrack
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    IconButton(
                        onClick = { goToPage(currentPage + 1) },
                        enabled = currentPage < pageCount - 1,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.paperElevated)
                            .border(1.dp, colors.hairlineBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.NavigateNext,
                            contentDescription = "Pagina successiva",
                            tint = if (currentPage < pageCount - 1) colors.inkPrimary else colors.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showBookmarksSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBookmarksSheet = false },
            containerColor = colors.paperSurface,
            contentColor = colors.inkPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    text = "Segnalibri",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                BookmarkListContent(
                    bookmarks = bookmarks,
                    onOpen = { bookmark ->
                        bookmarkPage(bookmark)?.let { goToPage(it) }
                        showBookmarksSheet = false
                    },
                    onDelete = { bookmark ->
                        coroutineScope.launch { repository.deleteBookmark(bookmark) }
                    }
                )
            }
        }
    }
}
