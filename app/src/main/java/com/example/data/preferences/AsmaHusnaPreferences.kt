package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.asmaHusnaDataStore: DataStore<Preferences> by preferencesDataStore(name = "mihyay_asma_husna_prefs")

data class AsmaHusnaPrefsState(
    val favoriteNumbers: Set<Int> = emptySet(),
    val isGridView: Boolean = true
)

class AsmaHusnaPreferences(private val context: Context) {

    private object Keys {
        val FAVORITES = stringSetPreferencesKey("asma_favorite_numbers")
        val IS_GRID_VIEW = booleanPreferencesKey("asma_is_grid_view")
    }

    val stateFlow: Flow<AsmaHusnaPrefsState> = context.asmaHusnaDataStore.data.map { prefs ->
        val favs = prefs[Keys.FAVORITES]
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()
        AsmaHusnaPrefsState(
            favoriteNumbers = favs,
            isGridView = prefs[Keys.IS_GRID_VIEW] ?: true
        )
    }

    suspend fun toggleFavorite(number: Int) {
        context.asmaHusnaDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES] ?: emptySet()
            val key = number.toString()
            prefs[Keys.FAVORITES] = if (key in current) current - key else current + key
        }
    }

    suspend fun setGridView(isGrid: Boolean) {
        context.asmaHusnaDataStore.edit { prefs ->
            prefs[Keys.IS_GRID_VIEW] = isGrid
        }
    }
}
