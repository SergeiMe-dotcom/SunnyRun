package com.example.sunnyrun.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sunnyRunDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sunny_run_prefs"
)

data class PlayerRecords(
    val bestScore: Int = 0,
    val bestDistanceMeters: Int = 0,
    val lifetimeCoins: Int = 0,
    val soundEnabled: Boolean = true
)

/**
 * Persists local best score, longest run distance, lifetime coins, and sound preference on device.
 */
class LocalPrefsRepository(private val context: Context) {

    val recordsFlow: Flow<PlayerRecords> = context.sunnyRunDataStore.data.map { prefs ->
        PlayerRecords(
            bestScore = prefs[KEY_BEST_SCORE] ?: 0,
            bestDistanceMeters = prefs[KEY_BEST_DISTANCE] ?: 0,
            lifetimeCoins = prefs[KEY_LIFETIME_COINS] ?: 0,
            soundEnabled = prefs[KEY_SOUND_ENABLED] ?: true
        )
    }

    suspend fun recordRunResult(score: Int, distanceMeters: Int, runCoins: Int): Boolean {
        var isNewBest = false
        context.sunnyRunDataStore.edit { prefs ->
            val prevBest = prefs[KEY_BEST_SCORE] ?: 0
            if (score > prevBest && score > 0) {
                prefs[KEY_BEST_SCORE] = score
                isNewBest = true
            }
            val prevDist = prefs[KEY_BEST_DISTANCE] ?: 0
            if (distanceMeters > prevDist) {
                prefs[KEY_BEST_DISTANCE] = distanceMeters
            }
            val prevCoins = prefs[KEY_LIFETIME_COINS] ?: 0
            prefs[KEY_LIFETIME_COINS] = prevCoins + runCoins
        }
        return isNewBest
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.sunnyRunDataStore.edit { prefs ->
            prefs[KEY_SOUND_ENABLED] = enabled
        }
    }

    companion object {
        private val KEY_BEST_SCORE = intPreferencesKey("best_score")
        private val KEY_BEST_DISTANCE = intPreferencesKey("best_distance_meters")
        private val KEY_LIFETIME_COINS = intPreferencesKey("lifetime_coins")
        private val KEY_SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
    }
}
