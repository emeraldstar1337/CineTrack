package io.github.cinetrack.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.cinetrack.domain.AppLanguage
import io.github.cinetrack.domain.CatalogProvider
import io.github.cinetrack.domain.ThemeMode
import io.github.cinetrack.domain.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.cineTrackDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cinetrack_preferences",
)

interface PreferencesStore {
    val preferencesFlow: Flow<UserPreferences>
    suspend fun setDisplayName(name: String)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColorEnabled(enabled: Boolean)
    suspend fun setAppLanguage(language: AppLanguage)
    suspend fun setCatalogProvider(provider: CatalogProvider)
    suspend fun setKinopoiskApiKey(apiKey: String)
    suspend fun setTmdbApiKey(apiKey: String)
    suspend fun addRecentSearch(query: String)
    suspend fun removeRecentSearch(query: String)
    suspend fun clearRecentSearches()
}

class DataStorePreferencesStore(
    private val dataStore: DataStore<Preferences>,
) : PreferencesStore {

    constructor(context: Context) : this(context.cineTrackDataStore)

    private val json = Json { ignoreUnknownKeys = true }

    override val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            displayName = prefs[KEY_DISPLAY_NAME].orEmpty(),
            themeMode = prefs[KEY_THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            dynamicColorEnabled = prefs[KEY_DYNAMIC_COLOR] ?: true,
            appLanguage = prefs[KEY_APP_LANGUAGE]
                ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.SYSTEM,
            catalogProvider = prefs[KEY_CATALOG_PROVIDER]
                ?.let { runCatching { CatalogProvider.valueOf(it) }.getOrNull() }
                ?: CatalogProvider.AUTO,
            kinopoiskApiKey = prefs[KEY_KINOPOISK_API_KEY].orEmpty(),
            tmdbApiKey = prefs[KEY_TMDB_API_KEY].orEmpty(),
            recentSearches = prefs[KEY_RECENT_SEARCHES]
                ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
                ?: emptyList(),
        )
    }

    override suspend fun setDisplayName(name: String) {
        dataStore.edit { it[KEY_DISPLAY_NAME] = name.trim() }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    override suspend fun setDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    override suspend fun setAppLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_APP_LANGUAGE] = language.name }
    }

    override suspend fun setCatalogProvider(provider: CatalogProvider) {
        dataStore.edit { it[KEY_CATALOG_PROVIDER] = provider.name }
    }

    override suspend fun setKinopoiskApiKey(apiKey: String) {
        dataStore.edit { it[KEY_KINOPOISK_API_KEY] = apiKey.trim() }
    }

    override suspend fun setTmdbApiKey(apiKey: String) {
        dataStore.edit { it[KEY_TMDB_API_KEY] = apiKey.trim() }
    }

    override suspend fun addRecentSearch(query: String) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_RECENT_SEARCHES]
                ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
                ?: emptyList()
            val updated = (listOf(cleaned) + current.filterNot { it.equals(cleaned, ignoreCase = true) })
                .take(MAX_RECENT_SEARCHES)
            prefs[KEY_RECENT_SEARCHES] = json.encodeToString(updated)
        }
    }

    override suspend fun removeRecentSearch(query: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_RECENT_SEARCHES]
                ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
                ?: emptyList()
            val updated = current.filterNot { it.equals(query, ignoreCase = true) }
            prefs[KEY_RECENT_SEARCHES] = json.encodeToString(updated)
        }
    }

    override suspend fun clearRecentSearches() {
        dataStore.edit { it[KEY_RECENT_SEARCHES] = "[]" }
    }

    companion object {
        private const val MAX_RECENT_SEARCHES = 8
        private val KEY_DISPLAY_NAME = stringPreferencesKey("display_name")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_CATALOG_PROVIDER = stringPreferencesKey("catalog_provider")
        private val KEY_KINOPOISK_API_KEY = stringPreferencesKey("kinopoisk_api_key")
        private val KEY_TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
        private val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }
}
