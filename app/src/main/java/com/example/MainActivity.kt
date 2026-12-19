package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.NoorViewModel
import com.example.ui.components.AudioMiniPlayer
import com.example.ui.navigation.Routes
import com.example.ui.navigation.bottomTabs
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.memorization.MemorizationScreen
import com.example.ui.screens.memorization.MemorizationViewModel
import com.example.ui.screens.muqrami.MuqramiScreen
import com.example.ui.screens.muqrami.MuqramiViewModel
import com.example.ui.screens.prayer.AsmaHusnaScreen
import com.example.ui.screens.prayer.AsmaHusnaViewModel
import com.example.ui.screens.prayer.PrayerAdhkarScreen
import com.example.ui.screens.prayer.PrayerViewModel
import com.example.ui.screens.quran.SurahListScreen
import com.example.ui.screens.quran.SurahReaderScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.NoorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NoorApp()
        }
    }
}

@Composable
fun NoorApp(
    vm: NoorViewModel = viewModel(),
    prayerVm: PrayerViewModel = viewModel(),
    memoVm: MemorizationViewModel = viewModel(),
    muqramiVm: MuqramiViewModel = viewModel(),
    asmaVm: AsmaHusnaViewModel = viewModel()
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val cachedSurahs by vm.cachedSurahNumbers.collectAsStateWithLifecycle()
    val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
    val audioState by vm.audioState.collectAsStateWithLifecycle()
    val readerState by vm.readerState.collectAsStateWithLifecycle()
    val prayerUiState by prayerVm.uiState.collectAsStateWithLifecycle()
    val savedPrayerState by prayerVm.savedState.collectAsStateWithLifecycle()
    val memoUiState by memoVm.uiState.collectAsStateWithLifecycle()

    NoorTheme(themeMode = settings.themeMode) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        val showBottomBar = currentRoute in bottomTabs.map { it.route }
        var showSplash by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(950L)
            showSplash = false
        }

        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                Column {
                    AudioMiniPlayer(
                        state = audioState,
                        onTogglePlayPause = vm::togglePlayPause,
                        onNext = vm::playNextAyah,
                        onPrevious = vm::playPreviousAyah,
                        onStop = vm::stopAudio,
                        onOpenSurah = { surah, ayah ->
                            if (currentRoute?.startsWith("reader/") != true) {
                                navController.navigate(Routes.reader(surah, ayah))
                            }
                        },
                        onRepeatChange = vm::setRepeatTarget,
                        onSpeedChange = vm::setPlaybackSpeed,
                        onAutoContinueChange = vm::setAutoContinue
                    )
                    if (showBottomBar) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            bottomTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        dailyAyah = vm.dailyAyah,
                        settings = settings,
                        quickSurahs = vm.quickSurahs,
                        bookmarks = bookmarks,
                        nextPrayer = prayerUiState.nextPrayer,
                        prayerLocationLabel = savedPrayerState.locationLabel,
                        todayMemoTask = memoUiState.todayTask,
                        memoStreakDays = memoUiState.streakDays,
                        onContinueReading = { surah, ayah ->
                            navController.navigate(Routes.reader(surah, ayah))
                        },
                        onOpenSurah = { surah, ayah ->
                            navController.navigate(Routes.reader(surah, ayah))
                        },
                        onOpenQuranTab = {
                            navController.navigate(Routes.QURAN) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenPrayerTab = {
                            navController.navigate(Routes.PRAYER) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenMemorizationTab = {
                            navController.navigate(Routes.MEMORIZATION) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onPlayDailyAyah = { daily ->
                            val meta = vm.allSurahs.firstOrNull { it.number == daily.surahNumber }
                            vm.playAyah(
                                surahNumber = daily.surahNumber,
                                ayahNumber = daily.ayahNumber,
                                totalAyahs = meta?.ayahCount ?: daily.ayahNumber,
                                surahName = daily.surahName
                            )
                        }
                    )
                }

                composable(Routes.QURAN) {
                    SurahListScreen(
                        allSurahs = vm.allSurahs,
                        cachedSurahNumbers = cachedSurahs,
                        bookmarks = bookmarks,
                        onSurahClick = { surah, ayah ->
                            navController.navigate(Routes.reader(surah, ayah))
                        },
                        onDeleteBookmark = vm::deleteBookmark
                    )
                }

                composable(Routes.MEMORIZATION) {
                    MemorizationScreen(
                        viewModel = memoVm,
                        audioState = audioState,
                        onPlayRange = vm::playRange,
                        onPlaySingleAyah = vm::playSingleAyah,
                        onTogglePlayPause = vm::togglePlayPause,
                        onPreviousAyah = vm::playPreviousAyah,
                        onNextAyah = vm::playNextAyah,
                        onStopAudio = vm::stopAudio,
                        onRepeatRangeChange = vm::setRepeatRange,
                        onSpeedChange = vm::setPlaybackSpeed
                    )
                }

                composable(Routes.PRAYER) {
                    PrayerAdhkarScreen(
                        prayerViewModel = prayerVm,
                        onOpenAsmaHusna = { navController.navigate(Routes.ASMA_HUSNA) }
                    )
                }

                composable(Routes.ASMA_HUSNA) {
                    AsmaHusnaScreen(
                        viewModel = asmaVm,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.MUQRAMI) {
                    MuqramiScreen(viewModel = muqramiVm)
                }

                composable(
                    route = Routes.READER,
                    arguments = listOf(
                        navArgument("surahNumber") { type = NavType.IntType },
                        navArgument("ayahNumber") {
                            type = NavType.IntType
                            defaultValue = 1
                        }
                    )
                ) { entry ->
                    val surahNumber = entry.arguments?.getInt("surahNumber") ?: 1
                    val ayahNumber = entry.arguments?.getInt("ayahNumber") ?: 1

                    LaunchedEffect(surahNumber, ayahNumber) {
                        vm.openSurah(surahNumber, initialAyah = ayahNumber)
                    }

                    SurahReaderScreen(
                        readerState = readerState,
                        audioState = audioState,
                        fontSizeSp = settings.quranFontSizeSp,
                        onBack = { navController.popBackStack() },
                        onRetry = { vm.openSurah(surahNumber, forceRefresh = true) },
                        onFontSizeChange = vm::setQuranFontSize,
                        onToggleBookmark = { ayah ->
                            val meta = readerState.surahMeta
                            if (meta != null) {
                                vm.toggleBookmark(
                                    surahNumber = ayah.surahNumber,
                                    ayahNumber = ayah.numberInSurah,
                                    surahName = meta.nameSimple,
                                    ayahText = ayah.text
                                )
                            }
                        },
                        onPlayAyah = { ayah ->
                            val meta = readerState.surahMeta
                            if (meta != null) {
                                vm.playAyah(
                                    surahNumber = ayah.surahNumber,
                                    ayahNumber = ayah.numberInSurah,
                                    totalAyahs = meta.ayahCount,
                                    surahName = meta.nameSimple
                                )
                            }
                        },
                        onTogglePlayPause = vm::togglePlayPause,
                        onRepeatChange = vm::setRepeatTarget,
                        onSpeedChange = vm::setPlaybackSpeed,
                        onAutoContinueChange = vm::setAutoContinue,
                        onConsumeScrollTarget = vm::consumeTargetAyahScroll
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        onBack = { navController.popBackStack() },
                        onThemeModeChange = vm::setThemeMode,
                        onFontSizeChange = vm::setQuranFontSize,
                        onRepeatChange = vm::setRepeatTarget,
                        onSpeedChange = vm::setPlaybackSpeed,
                        onAutoContinueChange = vm::setAutoContinue
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(animationSpec = tween(durationMillis = 380))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0F5132)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = AmiriFontFamily,
                        fontSize = 68.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color(0xFFC9A227)
                )
            }
        }
        }
    }
}
