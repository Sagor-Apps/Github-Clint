package dev.sagor.gitx.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.sagor.gitx.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gitx_settings")

@Serializable
data class AppSettings(
    val themeMode: String = ThemeMode.DARK.name,
    val accentPresetId: String = "electric_blue",
    val glassIntensity: Float = 1.0f,
    val blurStrengthDp: Float = 26f,
    val cornerRadiusDp: Float = 20f,
    val reduceTransparency: Boolean = false,
    val reduceMotion: Boolean = false,
    val batterySaverVisuals: Boolean = false,
    val uiFontScale: Float = 1.0f,
    val editorFontSizeSp: Int = 13,
    val editorTabSize: Int = 4,
    val editorLineNumbers: Boolean = true,
    val editorWordWrap: Boolean = false,
    val syncIntervalMinutes: Int = 30,
    val cacheExpiryMinutes: Int = 10,
    val notifyMentions: Boolean = true,
    val notifyReviews: Boolean = true,
    val notifyActions: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val autoLockMinutes: Int = 5,
    val hideInRecents: Boolean = false,
    val oauthClientId: String = "",
    val offlineMaxCacheMb: Int = 100,
    val homeSectionsOrder: String = "contrib,quick,pinned,recent,assigned,reviews,activity",
    val searchHistoryJson: String = "[]"
)

class SettingsDataStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_ID = stringPreferencesKey("accent_id")
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val BLUR_STRENGTH = floatPreferencesKey("blur_strength")
        val CORNER_RADIUS = floatPreferencesKey("corner_radius")
        val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val BATTERY_SAVER = booleanPreferencesKey("battery_saver")
        val UI_FONT_SCALE = floatPreferencesKey("ui_font_scale")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size")
        val EDITOR_TAB_SIZE = intPreferencesKey("editor_tab_size")
        val EDITOR_LINE_NUMBERS = booleanPreferencesKey("editor_line_numbers")
        val EDITOR_WORD_WRAP = booleanPreferencesKey("editor_word_wrap")
        val SYNC_INTERVAL = intPreferencesKey("sync_interval")
        val CACHE_EXPIRY_MINS = intPreferencesKey("cache_expiry_minutes")
        val NOTIFY_MENTIONS = booleanPreferencesKey("notify_mentions")
        val NOTIFY_REVIEWS = booleanPreferencesKey("notify_reviews")
        val NOTIFY_ACTIONS = booleanPreferencesKey("notify_actions")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
        val HIDE_IN_RECENTS = booleanPreferencesKey("hide_in_recents")
        val OAUTH_CLIENT_ID = stringPreferencesKey("oauth_client_id")
        val OFFLINE_CACHE_MB = intPreferencesKey("offline_cache_mb")
        val HOME_SECTIONS = stringPreferencesKey("home_sections")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name,
            accentPresetId = prefs[Keys.ACCENT_ID] ?: "electric_blue",
            glassIntensity = prefs[Keys.GLASS_INTENSITY] ?: 1.0f,
            blurStrengthDp = prefs[Keys.BLUR_STRENGTH] ?: 26f,
            cornerRadiusDp = prefs[Keys.CORNER_RADIUS] ?: 20f,
            reduceTransparency = prefs[Keys.REDUCE_TRANSPARENCY] ?: false,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            batterySaverVisuals = prefs[Keys.BATTERY_SAVER] ?: false,
            uiFontScale = prefs[Keys.UI_FONT_SCALE] ?: 1.0f,
            editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 13,
            editorTabSize = prefs[Keys.EDITOR_TAB_SIZE] ?: 4,
            editorLineNumbers = prefs[Keys.EDITOR_LINE_NUMBERS] ?: true,
            editorWordWrap = prefs[Keys.EDITOR_WORD_WRAP] ?: false,
            syncIntervalMinutes = prefs[Keys.SYNC_INTERVAL] ?: 30,
            cacheExpiryMinutes = prefs[Keys.CACHE_EXPIRY_MINS] ?: 10,
            notifyMentions = prefs[Keys.NOTIFY_MENTIONS] ?: true,
            notifyReviews = prefs[Keys.NOTIFY_REVIEWS] ?: true,
            notifyActions = prefs[Keys.NOTIFY_ACTIONS] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            autoLockMinutes = prefs[Keys.AUTO_LOCK_MINUTES] ?: 5,
            hideInRecents = prefs[Keys.HIDE_IN_RECENTS] ?: false,
            oauthClientId = prefs[Keys.OAUTH_CLIENT_ID] ?: "",
            offlineMaxCacheMb = prefs[Keys.OFFLINE_CACHE_MB] ?: 100,
            homeSectionsOrder = prefs[Keys.HOME_SECTIONS]
                ?: "contrib,quick,pinned,recent,assigned,reviews,activity",
            searchHistoryJson = prefs[Keys.SEARCH_HISTORY] ?: "[]"
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                themeMode = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name,
                accentPresetId = prefs[Keys.ACCENT_ID] ?: "electric_blue",
                glassIntensity = prefs[Keys.GLASS_INTENSITY] ?: 1.0f,
                blurStrengthDp = prefs[Keys.BLUR_STRENGTH] ?: 26f,
                cornerRadiusDp = prefs[Keys.CORNER_RADIUS] ?: 20f,
                reduceTransparency = prefs[Keys.REDUCE_TRANSPARENCY] ?: false,
                reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
                batterySaverVisuals = prefs[Keys.BATTERY_SAVER] ?: false,
                uiFontScale = prefs[Keys.UI_FONT_SCALE] ?: 1.0f,
                editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 13,
                editorTabSize = prefs[Keys.EDITOR_TAB_SIZE] ?: 4,
                editorLineNumbers = prefs[Keys.EDITOR_LINE_NUMBERS] ?: true,
                editorWordWrap = prefs[Keys.EDITOR_WORD_WRAP] ?: false,
                syncIntervalMinutes = prefs[Keys.SYNC_INTERVAL] ?: 30,
                cacheExpiryMinutes = prefs[Keys.CACHE_EXPIRY_MINS] ?: 10,
                notifyMentions = prefs[Keys.NOTIFY_MENTIONS] ?: true,
                notifyReviews = prefs[Keys.NOTIFY_REVIEWS] ?: true,
                notifyActions = prefs[Keys.NOTIFY_ACTIONS] ?: true,
                biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
                autoLockMinutes = prefs[Keys.AUTO_LOCK_MINUTES] ?: 5,
                hideInRecents = prefs[Keys.HIDE_IN_RECENTS] ?: false,
                oauthClientId = prefs[Keys.OAUTH_CLIENT_ID] ?: "",
                offlineMaxCacheMb = prefs[Keys.OFFLINE_CACHE_MB] ?: 100,
                homeSectionsOrder = prefs[Keys.HOME_SECTIONS]
                    ?: "contrib,quick,pinned,recent,assigned,reviews,activity",
                searchHistoryJson = prefs[Keys.SEARCH_HISTORY] ?: "[]"
            )
            val next = transform(current)
            prefs[Keys.THEME_MODE] = next.themeMode
            prefs[Keys.ACCENT_ID] = next.accentPresetId
            prefs[Keys.GLASS_INTENSITY] = next.glassIntensity
            prefs[Keys.BLUR_STRENGTH] = next.blurStrengthDp
            prefs[Keys.CORNER_RADIUS] = next.cornerRadiusDp
            prefs[Keys.REDUCE_TRANSPARENCY] = next.reduceTransparency
            prefs[Keys.REDUCE_MOTION] = next.reduceMotion
            prefs[Keys.BATTERY_SAVER] = next.batterySaverVisuals
            prefs[Keys.UI_FONT_SCALE] = next.uiFontScale
            prefs[Keys.EDITOR_FONT_SIZE] = next.editorFontSizeSp
            prefs[Keys.EDITOR_TAB_SIZE] = next.editorTabSize
            prefs[Keys.EDITOR_LINE_NUMBERS] = next.editorLineNumbers
            prefs[Keys.EDITOR_WORD_WRAP] = next.editorWordWrap
            prefs[Keys.SYNC_INTERVAL] = next.syncIntervalMinutes
            prefs[Keys.CACHE_EXPIRY_MINS] = next.cacheExpiryMinutes
            prefs[Keys.NOTIFY_MENTIONS] = next.notifyMentions
            prefs[Keys.NOTIFY_REVIEWS] = next.notifyReviews
            prefs[Keys.NOTIFY_ACTIONS] = next.notifyActions
            prefs[Keys.BIOMETRIC_LOCK] = next.biometricLockEnabled
            prefs[Keys.AUTO_LOCK_MINUTES] = next.autoLockMinutes
            prefs[Keys.HIDE_IN_RECENTS] = next.hideInRecents
            prefs[Keys.OAUTH_CLIENT_ID] = next.oauthClientId
            prefs[Keys.OFFLINE_CACHE_MB] = next.offlineMaxCacheMb
            prefs[Keys.HOME_SECTIONS] = next.homeSectionsOrder
            prefs[Keys.SEARCH_HISTORY] = next.searchHistoryJson
        }
    }

    suspend fun exportJson(current: AppSettings): String = json.encodeToString(current)

    suspend fun importJson(raw: String): Boolean {
        return runCatching {
            val imported = json.decodeFromString<AppSettings>(raw)
            update { imported }
            true
        }.getOrDefault(false)
    }
}
