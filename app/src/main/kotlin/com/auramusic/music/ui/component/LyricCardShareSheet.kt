/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.component

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.auramusic.music.ui.theme.ndotFontFamily
import com.auramusic.music.utils.ComposeToImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private enum class LyricCardTheme(
    val label: String,
    val bgTop: Color,
    val bgBottom: Color,
    val textColor: Color,
    val secondaryColor: Color,
    val style: LyricsBackgroundStyle,
    val useDotMatrix: Boolean = false,
) {
    AURA_GRADIENT(
        label = "Aura",
        bgTop = Color(0xFF1F1C3A),
        bgBottom = Color(0xFF0D0B18),
        textColor = Color.White,
        secondaryColor = Color(0xFFB8B3D8),
        style = LyricsBackgroundStyle.GRADIENT,
    ),
    NOTHING_DOT(
        label = "Nothing OS",
        bgTop = Color(0xFF000000),
        bgBottom = Color(0xFF0A0A0A),
        textColor = Color.White,
        secondaryColor = Color(0xFFD71921),
        style = LyricsBackgroundStyle.SOLID,
        useDotMatrix = true,
    ),
    PURE_OLED(
        label = "OLED",
        bgTop = Color(0xFF050507),
        bgBottom = Color(0xFF050507),
        textColor = Color.White,
        secondaryColor = Color(0xFF9EA0A8),
        style = LyricsBackgroundStyle.SOLID,
    ),
    EDITORIAL_LIGHT(
        label = "Editorial",
        bgTop = Color(0xFFF6F4EE),
        bgBottom = Color(0xFFEBE7DC),
        textColor = Color(0xFF151517),
        secondaryColor = Color(0xFF5A5852),
        style = LyricsBackgroundStyle.SOLID,
    ),
}

/**
 * Interactive Shareable Lyric Card sheet: tap 1–4 lyric lines, pick a visual theme
 * (Aura Gradient, Nothing OS Dot Matrix, OLED, Editorial), preview live, and export
 * a crisp 2160x2160 PNG card to Instagram Stories / WhatsApp / Messages.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricCardShareSheet(
    songTitle: String,
    artistName: String,
    coverArtUrl: String?,
    lyricLines: List<String>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val cleanedLines = remember(lyricLines) {
        lyricLines.map { it.trim() }.filter { it.isNotBlank() }
    }
    val selectedIndices = remember(cleanedLines) {
        mutableStateListOf<Int>().apply {
            cleanedLines.indices.take(2).forEach { add(it) }
        }
    }
    var selectedTheme by remember { mutableStateOf(LyricCardTheme.AURA_GRADIENT) }
    var isExporting by remember { mutableStateOf(false) }

    val selectedText = remember(selectedIndices.toList(), cleanedLines) {
        selectedIndices.sorted().mapNotNull { cleanedLines.getOrNull(it) }.joinToString("\n")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Share Lyric Card",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // Live Card Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.verticalGradient(listOf(selectedTheme.bgTop, selectedTheme.bgBottom)))
                    .then(
                        if (selectedTheme.useDotMatrix) {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
                        } else {
                            Modifier
                        },
                    )
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = coverArtUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = songTitle,
                                color = selectedTheme.textColor,
                                fontFamily = if (selectedTheme.useDotMatrix) ndotFontFamily else null,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = artistName,
                                color = selectedTheme.secondaryColor,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Text(
                        text = selectedText.ifBlank { "Tap up to 4 lines below" },
                        color = selectedTheme.textColor,
                        fontFamily = if (selectedTheme.useDotMatrix) ndotFontFamily else null,
                        fontSize = 18.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.Bold,
                    )

                    Text(
                        text = "AURAMUSIC",
                        color = selectedTheme.secondaryColor.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Theme selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LyricCardTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = selectedTheme == theme,
                        onClick = { selectedTheme = theme },
                        label = { Text(theme.label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            // Selectable lyric lines (max 4)
            if (cleanedLines.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(cleanedLines) { idx, line ->
                        val isSelected = idx in selectedIndices
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isSelected) {
                                        selectedIndices.remove(idx)
                                    } else if (selectedIndices.size < 4) {
                                        selectedIndices.add(idx)
                                    } else {
                                        Toast.makeText(context, "Max 4 lines per card", Toast.LENGTH_SHORT).show()
                                    }
                                },
                        ) {
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            Button(
                enabled = selectedText.isNotBlank() && !isExporting,
                onClick = {
                    scope.launch {
                        isExporting = true
                        try {
                            val bmp = ComposeToImage.createLyricsImage(
                                context = context,
                                coverArtUrl = coverArtUrl,
                                songTitle = songTitle,
                                artistName = artistName,
                                lyrics = selectedText,
                                width = 2160,
                                height = 2160,
                                backgroundColor = selectedTheme.bgTop.toArgb(),
                                backgroundStyle = selectedTheme.style,
                                textColor = selectedTheme.textColor.toArgb(),
                                secondaryTextColor = selectedTheme.secondaryColor.toArgb(),
                            )
                            val uri = withContext(Dispatchers.IO) {
                                val dir = File(context.cacheDir, "shared_lyrics").apply { mkdirs() }
                                val file = File(dir, "auramusic_lyric_card.png")
                                FileOutputStream(file).use { out ->
                                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, out)
                                }
                                FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Lyric Card"))
                            onDismiss()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Could not export card: ${e.message}", Toast.LENGTH_SHORT).show()
                        } finally {
                            isExporting = false
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                if (isExporting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Export & Share Card", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
