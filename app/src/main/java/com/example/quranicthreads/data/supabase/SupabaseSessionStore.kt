package com.example.quranicthreads.data.supabase

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.supabaseSessionDataStore by preferencesDataStore(name = "supabase_session")

class SupabaseSessionStore(
    private val context: Context,
) {
    private object Keys {
        val userId = stringPreferencesKey("user_id")
        val email = stringPreferencesKey("email")
        val accessToken = stringPreferencesKey("access_token")
        val refreshToken = stringPreferencesKey("refresh_token")
    }

    val session: Flow<SupabaseSession?> = context.supabaseSessionDataStore.data.map { prefs ->
        val userId = prefs[Keys.userId]
        val email = prefs[Keys.email]
        val accessToken = prefs[Keys.accessToken]
        val refreshToken = prefs[Keys.refreshToken]
        if (userId.isNullOrBlank() || email.isNullOrBlank() || accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) {
            null
        } else {
            SupabaseSession(
                userId = userId,
                email = email,
                accessToken = accessToken,
                refreshToken = refreshToken,
            )
        }
    }

    suspend fun save(session: SupabaseSession) {
        context.supabaseSessionDataStore.edit { prefs ->
            prefs[Keys.userId] = session.userId
            prefs[Keys.email] = session.email
            prefs[Keys.accessToken] = session.accessToken
            prefs[Keys.refreshToken] = session.refreshToken
        }
    }

    suspend fun clear() {
        context.supabaseSessionDataStore.edit { prefs ->
            prefs.remove(Keys.userId)
            prefs.remove(Keys.email)
            prefs.remove(Keys.accessToken)
            prefs.remove(Keys.refreshToken)
        }
    }
}

data class SupabaseSession(
    val userId: String,
    val email: String,
    val accessToken: String,
    val refreshToken: String,
)
