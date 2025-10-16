package com.example.rafiq.data.auth

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrefsManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val sharedPref: SharedPreferences by lazy {
        context.applicationContext.getSharedPreferences(
            "app_prefs",
            Context.MODE_PRIVATE
        )
    }

    companion object {
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_FIRST_LAUNCH = "is_first_launch"
        private const val KEY_LAST_SYNC_TIME = "last_sync_time"
    }

    var authToken: String?
        get() = sharedPref.getString(KEY_AUTH_TOKEN, null)
        set(value) = sharedPref.edit().putString(KEY_AUTH_TOKEN, value).apply()

    var userId: Int
        get() = sharedPref.getInt(KEY_USER_ID, -1)
        set(value) = sharedPref.edit().putInt(KEY_USER_ID, value).apply()

    var isFirstLaunch: Boolean
        get() = sharedPref.getBoolean(KEY_FIRST_LAUNCH, true)
        set(value) = sharedPref.edit().putBoolean(KEY_FIRST_LAUNCH, value).apply()

    var lastSyncTime: Long?
        get() = sharedPref.getLong(KEY_LAST_SYNC_TIME, 0L).takeIf { it != 0L }
        set(value) = sharedPref.edit().putLong(KEY_LAST_SYNC_TIME, value ?: 0L).apply()

    fun clearAuthData() {
        sharedPref.edit()
            .remove(KEY_AUTH_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_LAST_SYNC_TIME)
            .apply()
    }

    fun clearAll() {
        sharedPref.edit()
            .clear()
            .apply()
    }

    fun observeAuthToken(): Flow<String?> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_AUTH_TOKEN) {
                trySend(authToken)
            }
        }

        sharedPref.registerOnSharedPreferenceChangeListener(listener)
        send(authToken)

        awaitClose {
            sharedPref.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    fun isLoggedIn(): Boolean {
        return authToken != null && userId != -1
    }

    fun clearUserId() {
        sharedPref.edit()
            .remove(KEY_USER_ID)
            .remove(KEY_LAST_SYNC_TIME)
            .apply()
        isFirstLaunch = true
    }

    fun getAddNewToTopPref(): Boolean {
        return sharedPref.getBoolean("add_new_top", false)
    }
}