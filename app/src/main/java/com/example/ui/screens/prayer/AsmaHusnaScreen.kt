package com.example.ui.screens.prayer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AsmaHusnaItem
import com.example.data.model.AsmaHusnaRepository
import com.example.data.model.SurahCatalog
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.GoldAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AsmaHusnaScreen(
    viewModel: AsmaHusnaViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefsState by viewModel.prefsState.collectAsStateWithLifecycle()
    val allNames = viewModel.allNames

    var searchQuery by remember { mutableStateOf("") }
    var showFavoritesOnly by remember { mutableStateOf(false) }
    var selectedNumber by remember { mutableStateOf<Int?>(null) }

    val filteredNames = remember(allNames, searchQuery, showFavoritesOnly, prefsState.favoriteNumbers) {
        allNames.filter { item ->
            val matchesFav = !showFavoritesOnly || item.number in prefsState.favoriteNumbers
            val matchesQuery = AsmaHusnaRepository.matchesQuery(item.name, searchQuery)
            matchesFav && matchesQuery
        }
    }

    val goldColor = GoldAccent

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.asma_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("asma_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.setGridView(!prefsState.isGridView) },
                        modifier = Modifier.testTag("asma_layout_toggle_icon")
                    ) {
                        Icon(
                            imageVector = if (prefsState.isGridView) {
                                Icons.AutoMirrored.Rounded.ViewList
                            } else {
                                Icons.Rounded.GridView
                            },
                            contentDescription = stringResource(
                                if (prefsState.isGridView) R.string.asma_view_list else R.string.asma_view_grid
                            )
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 28.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Header Verse
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.asma_header_verse),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = AmiriFontFamily,
                            fontSize = 27.sp,
                            lineHeight = 44.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("asma_header_verse")
                    )
                    Text(
                        text = stringResource(R.string.asma_header_ref),
                        style = MaterialTheme.typography.labelLarge,
                        color = goldColor,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Search box
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.asma_search_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("asma_search_input")
                )
            }

            // Favorites filter + Grid/List toggle row
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showFavoritesOnly,
                            onClick = { showFavoritesOnly = false },
                            label = { Text(stringResource(R.string.asma_filter_all)) },
                            modifier = Modifier.testTag("asma_filter_all")
                        )
                        FilterChip(
                            selected = showFavoritesOnly,
                            onClick = { showFavoritesOnly = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                val count = prefsState.favoriteNumbers.size
                                Text(
                                    if (count > 0) {
                                        "${stringResource(R.string.asma_filter_favorites)} (${SurahCatalog.toArabicDigits(count)})"
                                    } else {
                                        stringResource(R.string.asma_filter_favorites)
                                    }
                                )
                            },
                            modifier = Modifier.testTag("asma_filter_favorites")
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.setGridView(!prefsState.isGridView) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("asma_view_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (prefsState.isGridView) {
                                Icons.AutoMirrored.Rounded.ViewList
                            } else {
                                Icons.Rounded.GridView
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (prefsState.isGridView) R.string.asma_view_list else R.string.asma_view_grid
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            if (filteredNames.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (showFavoritesOnly && searchQuery.isBlank()) {
                                    R.string.asma_empty_favorites
                                } else {
                                    R.string.asma_empty_search
                                }
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            } else if (prefsState.isGridView) {
                items(filteredNames, key = { it.number }) { item ->
                    val isFav = item.number in prefsState.favoriteNumbers
                    AsmaGridCard(
                        item = item,
                        isFavorite = isFav,
                        goldColor = goldColor,
                        onClick = { selectedNumber = item.number }
                    )
                }
            } else {
                items(
                    items = filteredNames,
                    key = { it.number },
                    span = { GridItemSpan(maxLineSpan) }
                ) { item ->
                    val isFav = item.number in prefsState.favoriteNumbers
                    AsmaListRow(
                        item = item,
                        isFavorite = isFav,
                        goldColor = goldColor,
                        onClick = { selectedNumber = item.number },
                        onToggleFavorite = { viewModel.toggleFavorite(item.number) }
                    )
                }
            }

            // Small note at the bottom
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.asma_footer_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }

    // Bottom Sheet for selected name
    val activeNum = selectedNumber
    val activeItem = remember(activeNum, allNames) {
        activeNum?.let { num -> allNames.firstOrNull { it.number == num } }
    }
    if (activeItem != null) {
        val currentIndex = allNames.indexOfFirst { it.number == activeItem.number }
        val isFav = activeItem.number in prefsState.favoriteNumbers
        val hasPrevious = currentIndex > 0
        val hasNext = currentIndex in 0 until allNames.lastIndex

        ModalBottomSheet(
            onDismissRequest = { selectedNumber = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = SurahCatalog.toArabicDigits(activeItem.number),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = goldColor
                )

                Text(
                    text = activeItem.name,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = AmiriFontFamily,
                        fontSize = 46.sp,
                        lineHeight = 68.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("asma_sheet_name")
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Copy, Share, Favorite actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { copyAsmaName(context, activeItem.name) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("asma_sheet_copy")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.asma_copy), maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { shareAsmaName(context, activeItem.name) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("asma_sheet_share")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.asma_share), maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { viewModel.toggleFavorite(activeItem.number) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isFav) goldColor else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("asma_sheet_favorite")
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = null,
                            tint = if (isFav) goldColor else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(if (isFav) R.string.asma_favorited else R.string.asma_favorite),
                            maxLines = 1
                        )
                    }
                }

                // Previous / Next navigation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        enabled = hasPrevious,
                        onClick = {
                            if (hasPrevious) {
                                selectedNumber = allNames[currentIndex - 1].number
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("asma_sheet_previous")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.asma_previous))
                    }

                    Button(
                        enabled = hasNext,
                        onClick = {
                            if (hasNext) {
                                selectedNumber = allNames[currentIndex + 1].number
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("asma_sheet_next")
                    ) {
                        Text(stringResource(R.string.asma_next))
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AsmaGridCard(
    item: AsmaHusnaItem,
    isFavorite: Boolean,
    goldColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isFavorite) 1.5.dp else 1.dp,
            color = if (isFavorite) goldColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .clickable(onClick = onClick)
            .testTag("asma_card_${item.number}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Text(
                text = SurahCatalog.toArabicDigits(item.number),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = goldColor,
                modifier = Modifier.align(Alignment.TopStart)
            )
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = stringResource(R.string.asma_favorited),
                    tint = goldColor,
                    modifier = Modifier
                        .size(16.dp)
                        .align(Alignment.TopEnd)
                )
            }
            Text(
                text = item.name,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = AmiriFontFamily,
                    fontSize = if (item.name.length > 12) 22.sp else 28.sp,
                    lineHeight = if (item.name.length > 12) 32.sp else 40.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun AsmaListRow(
    item: AsmaHusnaItem,
    isFavorite: Boolean,
    goldColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isFavorite) 1.5.dp else 1.dp,
            color = if (isFavorite) goldColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("asma_row_${item.number}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = SurahCatalog.toArabicDigits(item.number),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = goldColor
                    )
                }
            }
            Text(
                text = item.name,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = AmiriFontFamily,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("asma_row_fav_${item.number}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = stringResource(
                        if (isFavorite) R.string.asma_favorited else R.string.asma_favorite
                    ),
                    tint = if (isFavorite) goldColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun copyAsmaName(context: Context, name: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (clipboard != null) {
        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.asma_title), name))
        Toast.makeText(context, context.getString(R.string.asma_copied), Toast.LENGTH_SHORT).show()
    }
}

private fun shareAsmaName(context: Context, name: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "$name — ${context.getString(R.string.asma_title)}")
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.asma_share)))
    }
}
