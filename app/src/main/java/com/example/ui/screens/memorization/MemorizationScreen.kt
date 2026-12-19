package com.example.ui.screens.memorization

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
import com.example.audio.AudioUiState

@Composable
fun MemorizationScreen(
    viewModel: MemorizationViewModel,
    audioState: AudioUiState,
    onPlayRange: (Int, Int, Int, Int, String, Boolean) -> Unit,
    onPlaySingleAyah: (Int, Int, Int, String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPreviousAyah: () -> Unit,
    onNextAyah: () -> Unit,
    onStopAudio: () -> Unit,
    onRepeatRangeChange: (Boolean) -> Unit,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val memoState by viewModel.uiState.collectAsStateWithLifecycle()
    val recitationState by viewModel.recitationState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.nav_memorization),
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
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Text(
                        text = stringResource(R.string.p3_tab_plan),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                modifier = Modifier.testTag("p3_tab_plan")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    Text(
                        text = stringResource(R.string.p3_tab_recite),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                modifier = Modifier.testTag("p3_tab_recite")
            )
        }

        when (selectedTab) {
            0 -> PlanTab(
                state = memoState,
                allSurahs = viewModel.allSurahs,
                onCreatePlan = viewModel::createPlan,
                onEditPlan = viewModel::editActivePlan,
                onToggleTask = viewModel::toggleTaskCompleted,
                onDeletePlan = viewModel::deleteActivePlan,
                onOpenReciteForTask = { surahNum, startAyah, endAyah ->
                    viewModel.selectSurahAndRangeForRecitation(surahNum, startAyah, endAyah)
                    selectedTab = 1
                }
            )
            1 -> RecitationTab(
                state = recitationState,
                audioState = audioState,
                allSurahs = viewModel.allSurahs,
                onSelectSurahRange = viewModel::selectSurahAndRangeForRecitation,
                onUpdateRange = viewModel::updateRecitationRange,
                onRetryLoadAyahs = viewModel::retryLoadRecitationAyahs,
                onEvaluate = viewModel::evaluateRecitation,
                onClearEvaluation = viewModel::clearRecitationEvaluation,
                onSaveResult = viewModel::saveCurrentRecitationResult,
                onPlayRange = onPlayRange,
                onPlaySingleAyah = onPlaySingleAyah,
                onTogglePlayPause = onTogglePlayPause,
                onPreviousAyah = onPreviousAyah,
                onNextAyah = onNextAyah,
                onStopAudio = onStopAudio,
                onRepeatRangeChange = onRepeatRangeChange,
                onSpeedChange = onSpeedChange
            )
        }
    }
}
