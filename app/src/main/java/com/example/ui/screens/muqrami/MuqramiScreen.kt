package com.example.ui.screens.muqrami

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R

@Composable
fun MuqramiScreen(
    viewModel: MuqramiViewModel,
    modifier: Modifier = Modifier
) {
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        R.string.muqrami_tab_videos to "muqrami_tab_videos",
        R.string.muqrami_tab_books to "muqrami_tab_books",
        R.string.muqrami_tab_bio to "muqrami_tab_bio"
    )

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.nav_muqrami),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 6.dp)
        )

        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            tabs.forEachIndexed { index, (labelRes, tag) ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag(tag)
                )
            }
        }

        when (selectedTab) {
            0 -> MuqramiVideosTab(
                favoriteIds = favoriteIds,
                onToggleFavorite = viewModel::toggleFavorite
            )
            1 -> MuqramiBooksTab(
                favoriteIds = favoriteIds,
                onToggleFavorite = viewModel::toggleFavorite
            )
            2 -> MuqramiBioTab()
        }
    }
}
