package com.greenloop.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.greenLoopDataStore by preferencesDataStore(name = "greenloop_prefs")

object PrefKeys {
    val ACCESS_TOKEN = stringPreferencesKey("access_token")
    val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
    val USER_ID = stringPreferencesKey("user_id")
    val PENDING_ONBOARDING = booleanPreferencesKey("pending_onboarding")
    val CONSENT_PROOF = booleanPreferencesKey("consent_proof")
    val CONSENT_PUBLIC_PROFILE = booleanPreferencesKey("consent_public_profile")
    val CONSENT_BRAND_STATS = booleanPreferencesKey("consent_brand_stats")
    val LEADERBOARD_OPT_IN = booleanPreferencesKey("leaderboard_opt_in")
}

class SessionPreferences(private val context: Context) {
    val accessToken: Flow<String?> = context.greenLoopDataStore.data.map { it[PrefKeys.ACCESS_TOKEN] }
    val refreshToken: Flow<String?> = context.greenLoopDataStore.data.map { it[PrefKeys.REFRESH_TOKEN] }
    val userId: Flow<String?> = context.greenLoopDataStore.data.map { it[PrefKeys.USER_ID] }
    val pendingOnboarding: Flow<Boolean> = context.greenLoopDataStore.data.map { it[PrefKeys.PENDING_ONBOARDING] ?: false }

    suspend fun saveSession(token: String, refreshToken: String, userId: String) {
        context.greenLoopDataStore.edit {
            it[PrefKeys.ACCESS_TOKEN] = token
            if (refreshToken.isNotBlank()) it[PrefKeys.REFRESH_TOKEN] = refreshToken
            it[PrefKeys.USER_ID] = userId
        }
    }

    suspend fun setPendingOnboarding(pending: Boolean) {
        context.greenLoopDataStore.edit {
            it[PrefKeys.PENDING_ONBOARDING] = pending
        }
    }

    suspend fun saveConsents(proof: Boolean, publicProfile: Boolean, brandStats: Boolean) {
        context.greenLoopDataStore.edit {
            it[PrefKeys.CONSENT_PROOF] = proof
            it[PrefKeys.CONSENT_PUBLIC_PROFILE] = publicProfile
            it[PrefKeys.CONSENT_BRAND_STATS] = brandStats
        }
    }

    suspend fun clear() {
        context.greenLoopDataStore.edit { it.clear() }
    }
}

@Entity(tableName = "cached_products")
data class CachedProductEntity(
    @PrimaryKey val id: String,
    val sku: String,
    val qrCode: String,
    val name: String,
    val category: String,
    val description: String,
    val primaryMaterials: String,
    val embodiedCo2eKg: Double
)

@Dao
interface ProductCacheDao {
    @Query("SELECT * FROM cached_products")
    fun observeAll(): Flow<List<CachedProductEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CachedProductEntity>)
}

@Database(entities = [CachedProductEntity::class], version = 1, exportSchema = false)
abstract class GreenLoopDatabase : RoomDatabase() {
    abstract fun productDao(): ProductCacheDao
}
