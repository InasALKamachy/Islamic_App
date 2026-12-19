package com.example.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

object Routes {
    const val HOME = "home"
    const val QURAN = "quran"
    const val MEMORIZATION = "memorization"
    const val PRAYER = "prayer"
    const val MUQRAMI = "muqrami"
    const val READER = "reader/{surahNumber}?ayah={ayahNumber}"
    const val SETTINGS = "settings"
    const val ASMA_HUSNA = "asma_husna"

    fun reader(surahNumber: Int, ayahNumber: Int = 1): String =
        "reader/$surahNumber?ayah=$ayahNumber"
}

data class BottomTab(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

val bottomTabs: List<BottomTab> = listOf(
    BottomTab(
        route = Routes.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "tab_home"
    ),
    BottomTab(
        route = Routes.QURAN,
        labelRes = R.string.nav_quran,
        selectedIcon = Icons.Rounded.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook,
        testTag = "tab_quran"
    ),
    BottomTab(
        route = Routes.MEMORIZATION,
        labelRes = R.string.nav_memorization,
        selectedIcon = Icons.Rounded.AutoStories,
        unselectedIcon = Icons.Outlined.AutoStories,
        testTag = "tab_memorization"
    ),
    BottomTab(
        route = Routes.PRAYER,
        labelRes = R.string.nav_prayer,
        selectedIcon = Icons.Rounded.AccessTimeFilled,
        unselectedIcon = Icons.Outlined.AccessTime,
        testTag = "tab_prayer"
    ),
    BottomTab(
        route = Routes.MUQRAMI,
        labelRes = R.string.nav_muqrami,
        selectedIcon = Icons.Rounded.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
        testTag = "tab_muqrami"
    )
)
