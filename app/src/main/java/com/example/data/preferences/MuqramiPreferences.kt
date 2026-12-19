package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.muqramiDataStore: DataStore<Preferences> by preferencesDataStore(name = "mihyay_muqrami_prefs")

class MuqramiPreferences(private val context: Context) {

    private object Keys {
        val FAVORITE_IDS = stringSetPreferencesKey("favorite_item_ids")
    }

    val favoriteIdsFlow: Flow<Set<String>> = context.muqramiDataStore.data.map { prefs ->
        prefs[Keys.FAVORITE_IDS] ?: emptySet()
    }

    suspend fun toggleFavorite(itemId: String) {
        context.muqramiDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_IDS] ?: emptySet()
            prefs[Keys.FAVORITE_IDS] = if (itemId in current) {
                current - itemId
            } else {
                current + itemId
            }
        }
    }
}
