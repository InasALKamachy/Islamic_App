package com.example.ui.screens.muqrami

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.MuqramiPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MuqramiViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = MuqramiPreferences(application)

    val favoriteIds: StateFlow<Set<String>> = prefs.favoriteIdsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptySet()
    )

    fun toggleFavorite(itemId: String) {
        viewModelScope.launch {
            prefs.toggleFavorite(itemId)
        }
    }
}
