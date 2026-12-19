package com.example.ui.screens.prayer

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
fun PrayerAdhkarScreen(
    prayerViewModel: PrayerViewModel,
    onOpenAsmaHusna: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val savedState by prayerViewModel.savedState.collectAsStateWithLifecycle()
    val uiState by prayerViewModel.uiState.collectAsStateWithLifecycle()
    val mosqueState by prayerViewModel.mosqueState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        R.string.p2_tab_prayer to "p2_tab_prayer",
        R.string.p2_tab_qibla to "p2_tab_qibla",
        R.string.p2_tab_adhkar to "p2_tab_adhkar",
        R.string.p2_tab_mosques to "p2_tab_mosques"
    )

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.nav_prayer),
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
            0 -> PrayerTimesTab(
                savedState = savedState,
                uiState = uiState,
                onUseGps = prayerViewModel::useDeviceLocation,
                onLocationDenied = prayerViewModel::markLocationPermissionDenied,
                onSelectMethod = prayerViewModel::selectCalculationMethod,
                onRetryTimings = prayerViewModel::retryTimings,
                onReminderChange = prayerViewModel::setPrayerReminder,
                onUseAdhanSoundChange = prayerViewModel::setUseAdhanSound,
                onAddImportedSound = prayerViewModel::addImportedAdhanSound,
                onDeleteImportedSound = prayerViewModel::deleteImportedAdhanSound,
                onApplySoundToAllPrayers = prayerViewModel::applyAdhanSoundToAllPrayers
            )
            1 -> QiblaTab(savedState = savedState)
            2 -> AdhkarTab(onOpenAsmaHusna = onOpenAsmaHusna)
            3 -> MosquesTab(
                savedState = savedState,
                uiState = uiState,
                mosqueState = mosqueState,
                onUseGps = prayerViewModel::useDeviceLocation,
                onLocationDenied = prayerViewModel::markLocationPermissionDenied,
                onLoadMosques = prayerViewModel::loadNearbyMosques
            )
        }
    }
}
