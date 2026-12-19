package com.example.ui.screens.quran

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.AudioUiState
import com.example.data.local.CachedAyahEntity
import com.example.data.model.RevelationType
import com.example.data.model.SurahCatalog
import com.example.ui.ReaderUiState
import com.example.ui.components.ArabicErrorState
import com.example.ui.components.AudioSettingsSheet
import com.example.ui.components.IslamicNumberBadge
import com.example.ui.components.OrnamentalDivider
import com.example.ui.components.SurahReaderSkeleton
import com.example.ui.theme.AmiriFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahReaderScreen(
    readerState: ReaderUiState,
    audioState: AudioUiState,
    fontSizeSp: Float,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onToggleBookmark: (CachedAyahEntity) -> Unit,
    onPlayAyah: (CachedAyahEntity) -> Unit,
    onTogglePlayPause: () -> Unit,
    onRepeatChange: (Int) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onAutoContinueChange: (Boolean) -> Unit,
    onConsumeScrollTarget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showAudioSheet by remember { mutableStateOf(false) }

    val meta = readerState.surahMeta
    val showBismillah = meta != null && meta.number != 1 && meta.number != 9

    // Scroll to requested initial ayah (e.g. from Continue Reading or Bookmark)
    LaunchedEffect(readerState.targetAyahToScroll, readerState.ayahs.size) {
        val target = readerState.targetAyahToScroll
        if (target != null && readerState.ayahs.isNotEmpty()) {
            val idx = readerState.ayahs.indexOfFirst { it.numberInSurah == target }
            if (idx >= 0) {
                listState.animateScrollToItem(idx + 1) // +1 for header card
            }
            onConsumeScrollTarget()
        }
    }

    // Auto-scroll smoothly when playing ayah changes within the open surah
    LaunchedEffect(audioState.isActive, audioState.surahNumber, audioState.currentAyah) {
        if (audioState.isActive && meta != null && audioState.surahNumber == meta.number && readerState.ayahs.isNotEmpty()) {
            val idx = readerState.ayahs.indexOfFirst { it.numberInSurah == audioState.currentAyah }
            if (idx >= 0) {
                listState.animateScrollToItem(idx + 1)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = meta?.let { "سورة ${it.nameSimple}" } ?: stringResource(R.string.quran_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (meta != null) {
                        val rev = stringResource(
                            if (meta.revelationType == RevelationType.MECCAN)
                                R.string.quran_revelation_meccan
                            else R.string.quran_revelation_medinan
                        )
                        Text(
                            text = "$rev • ${SurahCatalog.toArabicDigits(meta.ayahCount)} آية • الجزء ${SurahCatalog.toArabicDigits(meta.juzStart)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("reader_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = { onFontSizeChange((fontSizeSp - 2f).coerceAtLeast(18f)) },
                    modifier = Modifier.testTag("font_decrease_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TextDecrease,
                        contentDescription = stringResource(R.string.quran_font_smaller)
                    )
                }
                IconButton(
                    onClick = { onFontSizeChange((fontSizeSp + 2f).coerceAtMost(42f)) },
                    modifier = Modifier.testTag("font_increase_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TextIncrease,
                        contentDescription = stringResource(R.string.quran_font_larger)
                    )
                }
                IconButton(
                    onClick = { showAudioSheet = true },
                    modifier = Modifier.testTag("reader_audio_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.audio_settings)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        if (readerState.isRefreshing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary
            )
        }

        when {
            readerState.isLoading -> {
                SurahReaderSkeleton(modifier = Modifier.fillMaxSize())
            }
            readerState.error != null && readerState.ayahs.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ArabicErrorState(
                        message = readerState.error,
                        onRetry = onRetry
                    )
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("reader_ayah_list")
                ) {
                    // Surah Ornamental Header Card
                    item(key = "surah_header") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = meta?.nameArabic ?: "",
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = 30.sp,
                                        lineHeight = 42.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                                OrnamentalDivider(color = MaterialTheme.colorScheme.secondary)
                                if (showBismillah) {
                                    Text(
                                        text = stringResource(R.string.quran_bismillah),
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = AmiriFontFamily,
                                            fontSize = 24.sp,
                                            lineHeight = 38.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    // Ayah Items
                    items(
                        items = readerState.ayahs,
                        key = { "${it.surahNumber}_${it.numberInSurah}" }
                    ) { ayah ->
                        val isBookmarked = ayah.numberInSurah in readerState.bookmarkedAyahs
                        val isCurrentAudioAyah = audioState.isActive &&
                            audioState.surahNumber == ayah.surahNumber &&
                            audioState.currentAyah == ayah.numberInSurah
                        val isPlayingThis = isCurrentAudioAyah && audioState.isPlaying

                        AyahCard(
                            ayah = ayah,
                            fontSizeSp = fontSizeSp,
                            isBookmarked = isBookmarked,
                            isHighlighted = isCurrentAudioAyah,
                            isPlayingThis = isPlayingThis,
                            onPlayClick = {
                                if (isCurrentAudioAyah) onTogglePlayPause()
                                else onPlayAyah(ayah)
                            },
                            onBookmarkClick = { onToggleBookmark(ayah) },
                            onCopyClick = {
                                copyAyahToClipboard(
                                    context = context,
                                    surahName = meta?.nameSimple ?: "",
                                    ayah = ayah
                                )
                            }
                        )
                    }

                    item { Spacer(modifier = Modifier.height(32.dp)) }
                }
            }
        }
    }

    if (showAudioSheet) {
        AudioSettingsSheet(
            state = audioState,
            onDismiss = { showAudioSheet = false },
            onRepeatChange = onRepeatChange,
            onSpeedChange = onSpeedChange,
            onAutoContinueChange = onAutoContinueChange
        )
    }
}

@Composable
private fun AyahCard(
    ayah: CachedAyahEntity,
    fontSizeSp: Float,
    isBookmarked: Boolean,
    isHighlighted: Boolean,
    isPlayingThis: Boolean,
    onPlayClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onCopyClick: () -> Unit
) {
    val containerColor = if (isHighlighted) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isHighlighted) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (isHighlighted) 1.6.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ayah_card_${ayah.numberInSurah}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Action Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IslamicNumberBadge(
                        number = ayah.numberInSurah,
                        size = 38.dp,
                        accentColor = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "صفحة ${SurahCatalog.toArabicDigits(ayah.page)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPlayClick,
                        modifier = Modifier.testTag("ayah_play_${ayah.numberInSurah}")
                    ) {
                        Icon(
                            imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                if (isPlayingThis) R.string.audio_pause else R.string.audio_play
                            ),
                            tint = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(
                        onClick = onBookmarkClick,
                        modifier = Modifier.testTag("ayah_bookmark_${ayah.numberInSurah}")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = stringResource(
                                if (isBookmarked) R.string.quran_bookmark_remove else R.string.quran_bookmark_add
                            ),
                            tint = if (isBookmarked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onCopyClick,
                        modifier = Modifier.testTag("ayah_copy_${ayah.numberInSurah}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.action_copy),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Uthmani Ayah Text in Amiri
            Text(
                text = "${ayah.text} ﴿${SurahCatalog.toArabicDigits(ayah.numberInSurah)}﴾",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = AmiriFontFamily,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.85f).sp,
                    fontWeight = FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Right,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = androidx.compose.ui.graphics.Color.Transparent
                    )
            )
        }
    }
}

private fun copyAyahToClipboard(
    context: Context,
    surahName: String,
    ayah: CachedAyahEntity
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val text = "${ayah.text} [سورة $surahName: ${ayah.numberInSurah}]"
    clipboard.setPrimaryClip(ClipData.newPlainText("آية قرآنية", text))
    Toast.makeText(context, context.getString(R.string.action_copied), Toast.LENGTH_SHORT).show()
}
