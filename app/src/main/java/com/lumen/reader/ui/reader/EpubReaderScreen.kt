package com.lumen.reader.ui.reader

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.FragmentFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lumen.reader.data.model.BookEntity
import com.lumen.reader.data.model.BookmarkEntity
import com.lumen.reader.data.preferences.ReaderSettings
import com.lumen.reader.data.repository.BookRepository
import com.lumen.reader.ui.components.BookmarkListContent
import com.lumen.reader.ui.components.ReadingProgressBar
import com.lumen.reader.ui.components.ThemeSelectorPill
import com.lumen.reader.ui.components.glassPanel
import com.lumen.reader.ui.theme.LocalLumenColors
import com.lumen.reader.ui.theme.ReaderThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.Color as ReadiumColor
import org.readium.r2.navigator.preferences.Theme as ReadiumTheme
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.shared.util.toUrl
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser
import kotlin.math.abs
import kotlin.math.roundToInt

private data class TocEntry(
    val link: Link,
    val title: String,
    val depth: Int
)

private fun flattenToc(links: List<Link>, depth: Int = 0): List<TocEntry> {
    val result = mutableListOf<TocEntry>()
    for (link in links) {
        val label = link.title?.takeIf { it.isNotBlank() } ?: link.href.toString().substringAfterLast('/')
        result.add(TocEntry(link = link, title = label, depth = depth))
        if (link.children.isNotEmpty()) {
            result.addAll(flattenToc(link.children, depth + 1))
        }
    }
    return result
}

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun EpubReaderScreen(
    bookId: Long,
    repository: BookRepository,
    settings: ReaderSettings,
    onFontSizeChanged: (Double) -> Unit,
    onLineHeightChanged: (Double) -> Unit,
    onPageMarginsChanged: (Double) -> Unit,
    onThemeSelected: (ReaderThemeMode) -> Unit,
    onBackToLibrary: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val colors = LocalLumenColors.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var book by remember { mutableStateOf<BookEntity?>(null) }
    var publication by remember { mutableStateOf<Publication?>(null) }
    var navigatorFragment by remember { mutableStateOf<EpubNavigatorFragment?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    var showHud by remember { mutableStateOf(true) }
    var showTypographySheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var currentProgress by remember { mutableStateOf(0f) }
    var currentChapterTitle by remember { mutableStateOf<String?>(null) }
    var currentLocator by remember { mutableStateOf<Locator?>(null) }
    var sheetTab by remember { mutableIntStateOf(0) } // 0 = indice, 1 = segnalibri
    var containerWidthPx by remember { mutableIntStateOf(1080) }

    val latestSettings by rememberUpdatedState(settings)
    val latestColors by rememberUpdatedState(colors)

    fun buildEpubPreferences(s: ReaderSettings): EpubPreferences {
        val bgArgb = when (s.themeMode) {
            ReaderThemeMode.PURE_WHITE -> android.graphics.Color.parseColor("#FAFAFA")
            ReaderThemeMode.WARM_IVORY -> android.graphics.Color.parseColor("#FAF6EE")
            ReaderThemeMode.BLACK_BEIGE -> android.graphics.Color.parseColor("#0E0E0D")
        }
        val textArgb = when (s.themeMode) {
            ReaderThemeMode.PURE_WHITE -> android.graphics.Color.parseColor("#141416")
            ReaderThemeMode.WARM_IVORY -> android.graphics.Color.parseColor("#241E17")
            ReaderThemeMode.BLACK_BEIGE -> android.graphics.Color.parseColor("#E6DEC8")
        }
        val readiumTheme = when (s.themeMode) {
            ReaderThemeMode.PURE_WHITE -> ReadiumTheme.LIGHT
            ReaderThemeMode.WARM_IVORY -> ReadiumTheme.SEPIA
            ReaderThemeMode.BLACK_BEIGE -> ReadiumTheme.DARK
        }

        return EpubPreferences(
            backgroundColor = ReadiumColor(bgArgb),
            textColor = ReadiumColor(textArgb),
            fontSize = s.epubFontSize,
            lineHeight = s.epubLineHeight,
            pageMargins = s.epubPageMargins,
            publisherStyles = false,
            theme = readiumTheme
        )
    }

    fun computeProgress(pub: Publication, locator: Locator): Float {
        locator.locations.totalProgression?.let { total ->
            return total.toFloat().coerceIn(0f, 1f)
        }
        val order = pub.readingOrder
        if (order.isEmpty()) return 0f
        val targetPath = locator.href.toString().substringBefore('#')
        val idx = order.indexOfFirst { it.href.toString().substringBefore('#') == targetPath }
        if (idx < 0) return 0f
        val chapterProg = (locator.locations.progression ?: 0.0).coerceIn(0.0, 1.0)
        return ((idx + chapterProg) / order.size.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    fun persistCurrentLocator(pub: Publication, nav: EpubNavigatorFragment) {
        val locator = nav.currentLocator.value
        val prog = computeProgress(pub, locator)
        val json = locator.toJSON().toString()
        repository.saveProgressDetached(bookId, prog, json)
    }

    val bookmarks by repository.observeBookmarks(bookId).collectAsState(initial = emptyList())
    val bookmarkLocators = remember(bookmarks) {
        bookmarks.map { bm ->
            bm to runCatching { Locator.fromJSON(JSONObject(bm.positionJson)) }.getOrNull()
        }
    }

    fun findBookmarkAtCurrentPage(): BookmarkEntity? {
        val loc = currentLocator ?: return null
        val href = loc.href.toString().substringBefore('#')
        val progression = loc.locations.progression ?: 0.0
        return bookmarkLocators.firstOrNull { (_, saved) ->
            saved != null &&
                saved.href.toString().substringBefore('#') == href &&
                abs((saved.locations.progression ?: 0.0) - progression) < 0.003
        }?.first
    }

    val isCurrentPageBookmarked = findBookmarkAtCurrentPage() != null

    fun toggleBookmark() {
        val pub = publication ?: return
        val loc = currentLocator ?: return
        val existing = findBookmarkAtCurrentPage()
        coroutineScope.launch {
            if (existing != null) {
                repository.deleteBookmark(existing)
            } else {
                val prog = computeProgress(pub, loc)
                val percent = (prog * 100f).roundToInt().coerceIn(0, 100)
                repository.addBookmark(
                    BookmarkEntity(
                        bookId = bookId,
                        title = loc.title?.takeIf { it.isNotBlank() } ?: "Segnalibro · $percent%",
                        positionJson = loc.toJSON().toString(),
                        progress = prog
                    )
                )
            }
        }
    }

    val handleExit = {
        val pub = publication
        val nav = navigatorFragment
        if (pub != null && nav != null) {
            persistCurrentLocator(pub, nav)
        }
        onBackToLibrary()
    }

    BackHandler(onBack = handleExit)

    // Load BookEntity & open Readium Publication
    LaunchedEffect(bookId) {
        isLoading = true
        errorMessage = null
        val loadedBook = repository.getBookById(bookId)
        if (loadedBook == null) {
            errorMessage = "Impossibile trovare il libro selezionato nel database."
            isLoading = false
            return@LaunchedEffect
        }
        book = loadedBook
        currentProgress = loadedBook.progress

        val epubFile = repository.resolveBookFile(loadedBook)
        if (epubFile == null) {
            errorMessage = "Il file EPUB non è più presente nella memoria locale."
            isLoading = false
            return@LaunchedEffect
        }

        var failureDetail: String? = null
        val openedPub = try {
            withContext(Dispatchers.IO) {
                val httpClient = DefaultHttpClient()
                val assetRetriever = AssetRetriever(context.contentResolver, httpClient)
                val parser = DefaultPublicationParser(
                    context = context.applicationContext,
                    httpClient = httpClient,
                    assetRetriever = assetRetriever,
                    pdfFactory = null
                )
                val opener = PublicationOpener(publicationParser = parser)

                when (val assetResult = assetRetriever.retrieve(epubFile.toUrl())) {
                    is Try.Failure -> {
                        failureDetail = assetResult.value.toString()
                        null
                    }
                    is Try.Success -> {
                        when (val pubResult = opener.open(assetResult.value, allowUserInteraction = false)) {
                            is Try.Failure -> {
                                failureDetail = pubResult.value.toString()
                                null
                            }
                            is Try.Success -> pubResult.value
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            failureDetail = "${e.javaClass.simpleName}: ${e.message}"
            null
        }

        if (openedPub == null) {
            errorMessage = "Impossibile aprire questo file EPUB. Il formato potrebbe essere danneggiato o protetto da DRM." +
                (failureDetail?.let { "\n\nDettaglio: ${it.take(300)}" } ?: "")
            isLoading = false
        } else {
            publication = openedPub
            isLoading = false
        }
    }

    // Apply live typography & theme updates to Readium navigator
    LaunchedEffect(
        navigatorFragment,
        settings.themeMode,
        settings.epubFontSize,
        settings.epubLineHeight,
        settings.epubPageMargins
    ) {
        navigatorFragment?.submitPreferences(buildEpubPreferences(settings))
    }

    // Observe locator changes to update UI progress & save automatically
    LaunchedEffect(publication, navigatorFragment) {
        val pub = publication ?: return@LaunchedEffect
        val nav = navigatorFragment ?: return@LaunchedEffect

        launch {
            nav.currentLocator.collectLatest { locator ->
                currentLocator = locator
                currentProgress = computeProgress(pub, locator)
                currentChapterTitle = locator.title?.takeIf { it.isNotBlank() }
            }
        }

        nav.currentLocator
            .debounce(400L)
            .collectLatest { locator ->
                val prog = computeProgress(pub, locator)
                val json = locator.toJSON().toString()
                repository.saveProgressDetached(bookId, prog, json)
            }
    }

    // Persist position when app pauses/stops
    DisposableEffect(lifecycleOwner, publication, navigatorFragment) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                val pub = publication
                val nav = navigatorFragment
                if (pub != null && nav != null) {
                    persistCurrentLocator(pub, nav)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val fragmentTag = remember(bookId) { "epub_navigator_$bookId" }

    // Clean up Readium Fragment & Publication on screen exit
    DisposableEffect(fragmentTag, activity) {
        onDispose {
            val pub = publication
            val nav = navigatorFragment
            if (pub != null && nav != null) {
                runCatching {
                    val locator = nav.currentLocator.value
                    repository.saveProgressDetached(
                        bookId,
                        computeProgress(pub, locator),
                        locator.toJSON().toString()
                    )
                }
            }
            if (activity != null) {
                runCatching {
                    val fm = activity.supportFragmentManager
                    if (!fm.isDestroyed) {
                        fm.findFragmentByTag(fragmentTag)?.let { existing ->
                            fm.beginTransaction()
                                .remove(existing)
                                .commitNowAllowingStateLoss()
                        }
                        fm.fragmentFactory = FragmentFactory()
                    }
                }
            }
            runCatching { publication?.close() }
        }
    }

    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paperBackground)
            .onSizeChanged { containerWidthPx = it.width }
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
                        text = "Apertura volume EPUB...",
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
                        text = "Impossibile aprire il libro",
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

            publication != null && activity != null -> {
                val pub = publication!!
                val savedBook = book
                val initialLocator = remember(pub) {
                    savedBook?.lastPositionJson?.let { rawJson ->
                        runCatching { Locator.fromJSON(JSONObject(rawJson)) }.getOrNull()
                    }
                }

                EpubNavigatorHost(
                    activity = activity,
                    publication = pub,
                    fragmentTag = fragmentTag,
                    initialLocator = initialLocator,
                    initialPreferences = buildEpubPreferences(latestSettings),
                    onNavigatorReady = { navigatorFragment = it },
                    onNavigatorFailed = { error ->
                        errorMessage = "Impossibile visualizzare questo EPUB.\n\nDettaglio: " +
                            "${error.javaClass.simpleName}: ${error.message}".take(300)
                    },
                    onTap = { navigator, x ->
                        val w = containerWidthPx.coerceAtLeast(1)
                        when {
                            x < w * 0.22f -> navigator.goBackward(animated = true)
                            x > w * 0.78f -> navigator.goForward(animated = true)
                            else -> showHud = !showHud
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = statusBarPadding, bottom = navBarPadding)
                )
            }
        }

        // Top Glassmorphic Reader HUD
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
                        text = book?.title ?: "Lettura EPUB",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentChapterTitle ?: (book?.author ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { toggleBookmark() },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.paperElevated)
                        .border(1.dp, colors.hairlineBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = if (isCurrentPageBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isCurrentPageBookmarked) "Rimuovi segnalibro" else "Aggiungi segnalibro",
                        tint = if (isCurrentPageBookmarked) colors.accentWarm else colors.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = { showTocSheet = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.paperElevated)
                        .border(1.dp, colors.hairlineBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.List,
                        contentDescription = "Indice capitoli",
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = { showTypographySheet = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.paperElevated)
                        .border(1.dp, colors.hairlineBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FormatSize,
                        contentDescription = "Carattere e aspetto",
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Bottom Glassmorphic Reader HUD
        AnimatedVisibility(
            visible = showHud && !isLoading && errorMessage == null,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val percentInt = (currentProgress * 100f).roundToInt().coerceIn(0, 100)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = navBarPadding + 12.dp, start = 14.dp, end = 14.dp)
                    .glassPanel(RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { navigatorFragment?.goBackward(animated = true) },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.paperElevated)
                            .border(1.dp, colors.hairlineBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.NavigateBefore,
                            contentDescription = "Pagina precedente",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = "Avanzamento lettura · $percentInt%",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ReadingProgressBar(progress = currentProgress)
                    }

                    IconButton(
                        onClick = { navigatorFragment?.goForward(animated = true) },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.paperElevated)
                            .border(1.dp, colors.hairlineBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.NavigateNext,
                            contentDescription = "Pagina successiva",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    // Inline Quick Typography & Theme Bottom Sheet
    if (showTypographySheet) {
        ModalBottomSheet(
            onDismissRequest = { showTypographySheet = false },
            containerColor = colors.paperSurface,
            contentColor = colors.inkPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Tipografia e tema",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tema pagina",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    ThemeSelectorPill(
                        selectedTheme = settings.themeMode,
                        onThemeSelected = onThemeSelected
                    )
                }

                // Font size control
                val fontPercent = (settings.epubFontSize * 100).roundToInt()
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Dimensione carattere",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(colors.paperElevated)
                                    .border(1.dp, colors.hairlineBorder, CircleShape)
                                    .clickable { onFontSizeChanged(settings.epubFontSize - 0.05) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Remove,
                                    contentDescription = "Riduci carattere",
                                    tint = colors.inkPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "$fontPercent%",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentWarm
                            )
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(colors.paperElevated)
                                    .border(1.dp, colors.hairlineBorder, CircleShape)
                                    .clickable { onFontSizeChanged(settings.epubFontSize + 0.05) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "Ingrandisci carattere",
                                    tint = colors.inkPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Slider(
                        value = settings.epubFontSize.toFloat(),
                        onValueChange = { onFontSizeChanged(it.toDouble()) },
                        valueRange = 0.75f..2.0f,
                        steps = 24,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accentWarm,
                            activeTrackColor = colors.accentWarm,
                            inactiveTrackColor = colors.progressTrack
                        )
                    )
                }

                // Line height presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Compatta" to 1.2, "Standard" to 1.5, "Ampia" to 1.8).forEach { (label, lh) ->
                        val selected = kotlin.math.abs(settings.epubLineHeight - lh) < 0.06
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (selected) colors.accentWarm else colors.paperElevated)
                                .border(1.dp, colors.hairlineBorder, CircleShape)
                                .clickable { onLineHeightChanged(lh) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) colors.paperSurface else colors.inkSecondary
                            )
                        }
                    }
                }

                // Page margins presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Margini stretti" to 0.5, "Bilanciati" to 1.0, "Ampi" to 1.5).forEach { (label, m) ->
                        val selected = kotlin.math.abs(settings.epubPageMargins - m) < 0.1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (selected) colors.accentWarm else colors.paperElevated)
                                .border(1.dp, colors.hairlineBorder, CircleShape)
                                .clickable { onPageMarginsChanged(m) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) colors.paperSurface else colors.inkSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Indice + Segnalibri
    if (showTocSheet) {
        val pub = publication
        val tocEntries = remember(pub) {
            if (pub == null) emptyList()
            else {
                val toc = pub.tableOfContents.ifEmpty { pub.readingOrder }
                flattenToc(toc)
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showTocSheet = false },
            containerColor = colors.paperSurface,
            contentColor = colors.inkPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Indice", "Segnalibri (${bookmarks.size})").forEachIndexed { index, label ->
                        val selected = sheetTab == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (selected) colors.accentWarm else colors.paperElevated)
                                .border(1.dp, colors.hairlineBorder, CircleShape)
                                .clickable { sheetTab = index }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.paperSurface else colors.inkSecondary
                            )
                        }
                    }
                }

                if (sheetTab == 1) {
                    BookmarkListContent(
                        bookmarks = bookmarks,
                        onOpen = { bookmark ->
                            val target = runCatching {
                                Locator.fromJSON(JSONObject(bookmark.positionJson))
                            }.getOrNull()
                            if (target != null) {
                                navigatorFragment?.go(target, animated = true)
                            }
                            showTocSheet = false
                        },
                        onDelete = { bookmark ->
                            coroutineScope.launch { repository.deleteBookmark(bookmark) }
                        }
                    )
                } else if (tocEntries.isEmpty()) {
                    Text(
                        text = "Nessun indice disponibile per questo volume.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 32.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(tocEntries) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val targetLocator = pub?.locatorFromLink(entry.link)
                                        if (targetLocator != null) {
                                            navigatorFragment?.go(targetLocator, animated = true)
                                        }
                                        showTocSheet = false
                                    }
                                    .padding(
                                        start = (entry.depth * 16).dp,
                                        top = 12.dp,
                                        bottom = 12.dp,
                                        end = 8.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.title,
                                    style = if (entry.depth == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                    color = if (entry.depth == 0) colors.inkPrimary else colors.inkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            HorizontalDivider(color = colors.hairlineBorder)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Ospita l'EpubNavigatorFragment di Readium dentro Compose.
 *
 * Il fragment viene aggiunto solo DOPO che il contenitore è stato agganciato alla finestra:
 * dentro `factory` di AndroidView la vista non è ancora nella gerarchia dell'Activity e il
 * FragmentManager non trova l'id ("No view found for id ...") -> crash all'apertura del libro.
 */
@Composable
private fun EpubNavigatorHost(
    activity: FragmentActivity,
    publication: Publication,
    fragmentTag: String,
    initialLocator: Locator?,
    initialPreferences: EpubPreferences,
    onNavigatorReady: (EpubNavigatorFragment) -> Unit,
    onNavigatorFailed: (Throwable) -> Unit,
    onTap: (EpubNavigatorFragment, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val containerId = remember { View.generateViewId() }
    val currentOnReady by rememberUpdatedState(onNavigatorReady)
    val currentOnFailed by rememberUpdatedState(onNavigatorFailed)
    val currentOnTap by rememberUpdatedState(onTap)

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            FragmentContainerView(ctx).apply {
                id = containerId
                addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {
                        v.removeOnAttachStateChangeListener(this)
                        v.post {
                            if (!v.isAttachedToWindow) return@post
                            try {
                                val fm = activity.supportFragmentManager
                                if (fm.isDestroyed) return@post

                                fm.findFragmentByTag(fragmentTag)?.let { stale ->
                                    fm.beginTransaction().remove(stale).commitNowAllowingStateLoss()
                                }

                                val navigatorFactory = EpubNavigatorFactory(publication)
                                fm.fragmentFactory = navigatorFactory.createFragmentFactory(
                                    initialLocator = initialLocator,
                                    initialPreferences = initialPreferences
                                )

                                fm.beginTransaction()
                                    .setReorderingAllowed(true)
                                    .replace(containerId, EpubNavigatorFragment::class.java, null, fragmentTag)
                                    .commitNowAllowingStateLoss()

                                val navigator = fm.findFragmentByTag(fragmentTag) as? EpubNavigatorFragment
                                    ?: throw IllegalStateException("Navigatore EPUB non creato")

                                navigator.addInputListener(object : InputListener {
                                    override fun onTap(event: TapEvent): Boolean {
                                        currentOnTap(navigator, event.point.x)
                                        return true
                                    }
                                })
                                currentOnReady(navigator)
                            } catch (error: Throwable) {
                                currentOnFailed(error)
                            }
                        }
                    }

                    override fun onViewDetachedFromWindow(v: View) = Unit
                })
            }
        }
    )
}
