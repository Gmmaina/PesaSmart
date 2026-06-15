package ke.pesasmart.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import ke.pesasmart.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pesa_prefs")

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : PreferencesRepository {

    companion object {
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val LOCK_ENABLED = booleanPreferencesKey("lock_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val LAST_SYNC_TS = longPreferencesKey("last_sync_ts")
    }

    override val isOnboardingComplete: Flow<Boolean> =
        context.dataStore.data.map { it[ONBOARDING_COMPLETE] ?: false }

    override val isLockEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[LOCK_ENABLED] ?: false }

    override val pinHash: Flow<String?> =
        context.dataStore.data.map { it[PIN_HASH] }

    override val lastSyncTimestamp: Flow<Long> =
        context.dataStore.data.map { it[LAST_SYNC_TS] ?: 0L }

    override suspend fun setOnboardingComplete(complete: Boolean) {
        context.dataStore.edit { it[ONBOARDING_COMPLETE] = complete }
    }

    override suspend fun setLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[LOCK_ENABLED] = enabled }
    }

    override suspend fun setPinHash(hash: String?) {
        context.dataStore.edit {
            if (hash != null) it[PIN_HASH] = hash
            else it.remove(PIN_HASH)
        }
    }

    override suspend fun setLastSyncTimestamp(ts: Long) {
        context.dataStore.edit { it[LAST_SYNC_TS] = ts }
    }
}
