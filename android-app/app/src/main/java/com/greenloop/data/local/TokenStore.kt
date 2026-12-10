package com.greenloop.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "greenloop_auth")

@Singleton
class TokenStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyToken = stringPreferencesKey("jwt_token")
    private val keyUserId = stringPreferencesKey("user_id")

    val tokenFlow: Flow<String?> = context.dataStore.data.map { it[keyToken] }

    suspend fun getToken(): String? = tokenFlow.first()

    suspend fun getUserId(): String? = context.dataStore.data.map { it[keyUserId] }.first()

    suspend fun saveSession(token: String, userId: String) {
        context.dataStore.edit { prefs ->
            prefs[keyToken] = token
            prefs[keyUserId] = userId
        }
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }
}
