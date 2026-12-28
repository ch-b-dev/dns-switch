package com.boufnar.dnsswitch.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(
    name = "preferences",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class PreferenceStore(private val context: Context) {
    val preferences: Flow<Preferences> = context.dataStore.data.map { stored ->
        Preferences(
            customProviders = ProviderJson.decode(stored[CUSTOM]),
            selectedId = stored[SELECTED] ?: Preferences().selectedId,
            cycleThroughAutomatic = stored[CYCLE] ?: false
        )
    }

    suspend fun current(): Preferences = preferences.first()

    suspend fun select(id: String) {
        context.dataStore.edit { it[SELECTED] = id }
    }

    suspend fun setCycleThroughAutomatic(enabled: Boolean) {
        context.dataStore.edit { it[CYCLE] = enabled }
    }

    /** Adds [provider], or replaces the one with the same id. */
    suspend fun saveCustom(provider: Provider) {
        context.dataStore.edit { stored ->
            val list = ProviderJson.decode(stored[CUSTOM])
            val updated = if (list.any { it.id == provider.id }) {
                list.map { if (it.id == provider.id) provider else it }
            } else {
                list + provider
            }
            stored[CUSTOM] = ProviderJson.encode(updated)
        }
    }

    /** If the deleted provider was selected, the first built-in one takes over. */
    suspend fun deleteCustom(id: String) {
        context.dataStore.edit { stored ->
            stored[CUSTOM] = ProviderJson.encode(ProviderJson.decode(stored[CUSTOM]).filterNot { it.id == id })
            if (stored[SELECTED] == id) stored.remove(SELECTED)
        }
    }

    private companion object {
        val CUSTOM = stringPreferencesKey("custom_providers")
        val SELECTED = stringPreferencesKey("selected_provider")
        val CYCLE = booleanPreferencesKey("cycle_through_automatic")
    }
}
