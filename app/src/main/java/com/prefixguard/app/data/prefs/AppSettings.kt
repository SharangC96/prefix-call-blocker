package com.prefixguard.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prefixguard.app.data.db.BlockAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "prefix_guard_settings"
)

enum class RetentionPolicy(val label: String, val days: Int?) {
    FOREVER("Keep forever", null),
    SIX_MONTHS("6 months", 180),
    TWELVE_MONTHS("12 months", 365)
}

data class UserSettings(
    val protectionEnabled: Boolean = true,
    val alwaysAllowContacts: Boolean = true,
    val defaultCountryCode: String = "91",
    val defaultAction: BlockAction = BlockAction.REJECT,
    val skipSystemNotification: Boolean = true,
    val postLocalNotification: Boolean = false,
    val retentionPolicy: RetentionPolicy = RetentionPolicy.FOREVER
)

class AppSettingsRepository(private val context: Context) {

    private object Keys {
        val PROTECTION_ENABLED = booleanPreferencesKey("protection_enabled")
        val ALWAYS_ALLOW_CONTACTS = booleanPreferencesKey("always_allow_contacts")
        val DEFAULT_COUNTRY_CODE = stringPreferencesKey("default_country_code")
        val DEFAULT_ACTION = stringPreferencesKey("default_action")
        val SKIP_SYSTEM_NOTIFICATION = booleanPreferencesKey("skip_system_notification")
        val POST_LOCAL_NOTIFICATION = booleanPreferencesKey("post_local_notification")
        val RETENTION_POLICY = stringPreferencesKey("retention_policy")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            protectionEnabled = prefs[Keys.PROTECTION_ENABLED] ?: true,
            alwaysAllowContacts = prefs[Keys.ALWAYS_ALLOW_CONTACTS] ?: true,
            defaultCountryCode = prefs[Keys.DEFAULT_COUNTRY_CODE] ?: "91",
            defaultAction = prefs[Keys.DEFAULT_ACTION]
                ?.let { runCatching { BlockAction.valueOf(it) }.getOrNull() }
                ?: BlockAction.REJECT,
            skipSystemNotification = prefs[Keys.SKIP_SYSTEM_NOTIFICATION] ?: true,
            postLocalNotification = prefs[Keys.POST_LOCAL_NOTIFICATION] ?: false,
            retentionPolicy = prefs[Keys.RETENTION_POLICY]
                ?.let { runCatching { RetentionPolicy.valueOf(it) }.getOrNull() }
                ?: RetentionPolicy.FOREVER
        )
    }

    suspend fun getSnapshot(): UserSettings = settingsFlow.first()

    suspend fun setProtectionEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PROTECTION_ENABLED] = enabled }
    }

    suspend fun setAlwaysAllowContacts(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ALWAYS_ALLOW_CONTACTS] = enabled }
    }

    suspend fun setDefaultCountryCode(code: String) {
        val clean = code.filter { it.isDigit() }.take(4)
        context.settingsDataStore.edit { it[Keys.DEFAULT_COUNTRY_CODE] = clean }
    }

    suspend fun setDefaultAction(action: BlockAction) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_ACTION] = action.name }
    }

    suspend fun setSkipSystemNotification(skip: Boolean) {
        context.settingsDataStore.edit { it[Keys.SKIP_SYSTEM_NOTIFICATION] = skip }
    }

    suspend fun setPostLocalNotification(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.POST_LOCAL_NOTIFICATION] = enabled }
    }

    suspend fun setRetentionPolicy(policy: RetentionPolicy) {
        context.settingsDataStore.edit { it[Keys.RETENTION_POLICY] = policy.name }
    }
}
