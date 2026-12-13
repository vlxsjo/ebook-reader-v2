package com.lumen.reader.ui.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.reader.data.preferences.LibrarySortOrder
import com.lumen.reader.data.preferences.ReaderSettings
import com.lumen.reader.ui.components.glassPanel
import com.lumen.reader.ui.theme.LocalLumenColors
import com.lumen.reader.ui.theme.ReaderThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: ReaderSettings,
    onBack: () -> Unit,
    onThemeSelected: (ReaderThemeMode) -> Unit,
    onFontSizeChanged: (Double) -> Unit,
    onLineHeightChanged: (Double) -> Unit,
    onPageMarginsChanged: (Double) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onSortOrderChanged: (LibrarySortOrder) -> Unit,
    onResetDefaults: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = LocalLumenColors.current
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        containerColor = colors.paperBackground
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    top = statusBarPadding + 92.dp,
                    bottom = navBarPadding + 36.dp,
                    start = 18.dp,
                    end = 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. TEMA VISIVO
                item {
                    SettingsSectionCard(
                        eyebrow = "ASPETTO",
                        title = "Tema di lettura"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ThemePreviewCard(
                                label = "Bianco",
                                subtitle = "Alto contrasto",
                                bgColor = Color(0xFFFFFFFF),
                                inkColor = Color(0xFF141416),
                                isSelected = settings.themeMode == ReaderThemeMode.PURE_WHITE,
                                onClick = { onThemeSelected(ReaderThemeMode.PURE_WHITE) },
                                modifier = Modifier.weight(1f)
                            )
                            ThemePreviewCard(
                                label = "Avorio caldo",
                                subtitle = "Carta editoriale",
                                bgColor = Color(0xFFF4EFE4),
                                inkColor = Color(0xFF241E17),
                                isSelected = settings.themeMode == ReaderThemeMode.WARM_IVORY,
                                onClick = { onThemeSelected(ReaderThemeMode.WARM_IVORY) },
                                modifier = Modifier.weight(1f)
                            )
                            ThemePreviewCard(
                                label = "Notte",
                                subtitle = "Nero e beige",
                                bgColor = Color(0xFF0E0E0D),
                                inkColor = Color(0xFFE6DEC8),
                                isSelected = settings.themeMode == ReaderThemeMode.BLACK_BEIGE,
                                onClick = { onThemeSelected(ReaderThemeMode.BLACK_BEIGE) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 2. TIPOGRAFIA EPUB
                item {
                    SettingsSectionCard(
                        eyebrow = "LETTORE EPUB",
                        title = "Tipografia e impaginazione"
                    ) {
                        // Live preview card
                        val previewFontSp = (16.0 * settings.epubFontSize).sp
                        val previewLineHeightSp = (16.0 * settings.epubFontSize * settings.epubLineHeight).sp
                        val previewMarginDp = (12.0 * settings.epubPageMargins).dp

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.paperBackground)
                                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = previewMarginDp, vertical = 14.dp)
                        ) {
                            Text(
                                text = "«La lettura è un dialogo silenzioso tra l'autore e il lettore: ogni pagina conserva il ritmo del pensiero.»",
                                fontFamily = FontFamily.Serif,
                                fontSize = previewFontSp,
                                lineHeight = previewLineHeightSp,
                                color = colors.inkPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Dimensione testo
                        val fontPercent = (settings.epubFontSize * 100).roundToInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Dimensione del testo",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StepCircleButton(
                                    icon = Icons.Outlined.Remove,
                                    contentDescription = "Riduci testo",
                                    onClick = { onFontSizeChanged(settings.epubFontSize - 0.05) }
                                )
                                Text(
                                    text = "$fontPercent%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentWarm
                                )
                                StepCircleButton(
                                    icon = Icons.Outlined.Add,
                                    contentDescription = "Ingrandisci testo",
                                    onClick = { onFontSizeChanged(settings.epubFontSize + 0.05) }
                                )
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

                        Spacer(modifier = Modifier.height(10.dp))

                        // Interlinea
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Interlinea",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = String.format(java.util.Locale.US, "%.1fx", settings.epubLineHeight),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentWarm
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val linePresets = listOf(
                                "Compatta" to 1.2,
                                "Standard" to 1.5,
                                "Ampia" to 1.8,
                                "Ariosa" to 2.0
                            )
                            linePresets.forEach { (label, value) ->
                                val isSelected = kotlin.math.abs(settings.epubLineHeight - value) < 0.06
                                PresetPill(
                                    label = label,
                                    selected = isSelected,
                                    onClick = { onLineHeightChanged(value) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Margini di lettura
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Margini di lettura",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = when {
                                    settings.epubPageMargins <= 0.6 -> "Stretti"
                                    settings.epubPageMargins <= 1.1 -> "Bilanciati"
                                    settings.epubPageMargins <= 1.6 -> "Ampi"
                                    else -> "Editoriali"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentWarm
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val marginPresets = listOf(
                                "Stretti" to 0.5,
                                "Bilanciati" to 1.0,
                                "Ampi" to 1.5,
                                "Editoriali" to 2.0
                            )
                            marginPresets.forEach { (label, value) ->
                                val isSelected = kotlin.math.abs(settings.epubPageMargins - value) < 0.1
                                PresetPill(
                                    label = label,
                                    selected = isSelected,
                                    onClick = { onPageMarginsChanged(value) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 3. SCHERMO ATTIVO
                item {
                    SettingsSectionCard(
                        eyebrow = "COMFORT DI LETTURA",
                        title = "Schermo e sessione"
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onKeepScreenOnChanged(!settings.keepScreenOn) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Mantieni schermo acceso",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Impedisce lo spegnimento automatico del display durante la lettura di EPUB e PDF.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                            Switch(
                                checked = settings.keepScreenOn,
                                onCheckedChange = onKeepScreenOnChanged,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.paperSurface,
                                    checkedTrackColor = colors.accentWarm,
                                    uncheckedThumbColor = colors.inkMuted,
                                    uncheckedTrackColor = colors.paperElevated
                                )
                            )
                        }
                    }
                }

                // 4. ORDINAMENTO LIBRERIA
                item {
                    SettingsSectionCard(
                        eyebrow = "COLLEZIONE",
                        title = "Ordinamento della libreria"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LibrarySortOrder.entries.forEachIndexed { index, order ->
                                val selected = settings.librarySortOrder == order
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) colors.paperElevated else Color.Transparent
                                        )
                                        .border(
                                            width = if (selected) 1.dp else 0.dp,
                                            color = if (selected) colors.hairlineBorder else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSortOrderChanged(order) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = order.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.inkPrimary
                                        )
                                        Text(
                                            text = order.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.inkMuted
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = colors.accentWarm,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (index < LibrarySortOrder.entries.lastIndex && !selected) {
                                    HorizontalDivider(color = colors.hairlineBorder)
                                }
                            }
                        }
                    }
                }

                // 5. INFORMAZIONI SULL'APP
                item {
                    SettingsSectionCard(
                        eyebrow = "INFORMAZIONI SULL'APP",
                        title = "Lumen Reader"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            InfoRow(label = "Versione", value = "2.1.0")
                            HorizontalDivider(color = colors.hairlineBorder)
                            InfoRow(label = "Motore EPUB", value = "Readium Kotlin 3.0")
                            HorizontalDivider(color = colors.hairlineBorder)
                            InfoRow(label = "Motore PDF", value = "Android PdfRenderer nativo")
                            HorizontalDivider(color = colors.hairlineBorder)
                            InfoRow(label = "Archiviazione", value = "100% locale e offline")

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.paperElevated)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = colors.accentWarm,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Nessun account, nessuna connessione richiesta, nessuna pubblicità. I tuoi libri e i tuoi progressi restano esclusivamente sul dispositivo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }

                            TextButton(
                                onClick = onResetDefaults,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RestartAlt,
                                    contentDescription = null,
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Ripristina predefiniti",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.inkMuted
                                )
                            }
                        }
                    }
                }
            }

            // Glassmorphic Top Header Bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = statusBarPadding + 10.dp, start = 16.dp, end = 16.dp)
                    .glassPanel(RoundedCornerShape(22.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(38.dp)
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

                Column {
                    Text(
                        text = "Impostazioni",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Preferenze di lettura e libreria",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    eyebrow: String,
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalLumenColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.paperSurface)
            .border(1.dp, colors.hairlineBorder, RoundedCornerShape(22.dp))
            .padding(18.dp)
    ) {
        Text(
            text = eyebrow,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMuted
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun ThemePreviewCard(
    label: String,
    subtitle: String,
    bgColor: Color,
    inkColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLumenColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) colors.accentWarm else colors.hairlineBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Aa",
                fontFamily = FontFamily.Serif,
                fontSize = 18.sp,
                color = inkColor
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.accentWarm),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = colors.paperSurface,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = inkColor
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = inkColor.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun StepCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val colors = LocalLumenColors.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(colors.paperElevated)
            .border(1.dp, colors.hairlineBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.inkPrimary,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun PresetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLumenColors.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) colors.accentWarm else colors.paperElevated)
            .border(
                width = 1.dp,
                color = if (selected) colors.accentWarm else colors.hairlineBorder,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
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

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = LocalLumenColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = colors.inkPrimary
        )
    }
}
