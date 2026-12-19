package com.example.ui.screens.prayer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AsmaHusnaItem
import com.example.data.model.AsmaHusnaRepository
import com.example.data.preferences.AsmaHusnaPreferences
import com.example.data.preferences.AsmaHusnaPrefsState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AsmaHusnaViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AsmaHusnaPreferences(application)

    val allNames: List<AsmaHusnaItem> = AsmaHusnaRepository.loadNames(application)

    val prefsState: StateFlow<AsmaHusnaPrefsState> = prefs.stateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AsmaHusnaPrefsState()
    )

    fun toggleFavorite(number: Int) {
        viewModelScope.launch {
            prefs.toggleFavorite(number)
        }
    }

    fun setGridView(isGrid: Boolean) {
        viewModelScope.launch {
            prefs.setGridView(isGrid)
        }
    }
}
