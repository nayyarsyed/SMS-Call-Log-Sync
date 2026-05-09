package com.example.ai_dev

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sync_prefs")

class DataStoreManager(private val context: Context) {

    companion object {
        val LAST_SYNC_SMS = longPreferencesKey("last_sync_sms")
        val LAST_SYNC_CALL = longPreferencesKey("last_sync_call")
    }

    val lastSyncSms: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[LAST_SYNC_SMS] ?: 0L
    }

    val lastSyncCall: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[LAST_SYNC_CALL] ?: 0L
    }

    suspend fun saveLastSyncSms(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[LAST_SYNC_SMS] = timestamp
        }
    }

    suspend fun saveLastSyncCall(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[LAST_SYNC_CALL] = timestamp
        }
    }
}
