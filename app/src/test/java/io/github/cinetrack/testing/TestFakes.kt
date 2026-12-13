package io.github.cinetrack.testing

import io.github.cinetrack.data.local.PreferencesStore
import io.github.cinetrack.domain.AppLanguage
import io.github.cinetrack.domain.CatalogProvider
import io.github.cinetrack.domain.ThemeMode
import io.github.cinetrack.domain.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class FakePreferencesStore(
    initial: UserPreferences = UserPreferences(),
) : PreferencesStore {
    private val state = MutableStateFlow(initial)
    override val preferencesFlow: Flow<UserPreferences> = state

    override suspend fun setDisplayName(name: String) {
        state.value = state.value.copy(displayName = name.trim())
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        state.value = state.value.copy(themeMode = mode)
    }

    override suspend fun setDynamicColorEnabled(enabled: Boolean) {
        state.value = state.value.copy(dynamicColorEnabled = enabled)
    }

    override suspend fun setAppLanguage(language: AppLanguage) {
        state.value = state.value.copy(appLanguage = language)
    }

    override suspend fun setCatalogProvider(provider: CatalogProvider) {
        state.value = state.value.copy(catalogProvider = provider)
    }

    override suspend fun setKinopoiskApiKey(apiKey: String) {
        state.value = state.value.copy(kinopoiskApiKey = apiKey.trim())
    }

    override suspend fun setTmdbApiKey(apiKey: String) {
        state.value = state.value.copy(tmdbApiKey = apiKey.trim())
    }

    override suspend fun addRecentSearch(query: String) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        val next = (listOf(cleaned) + state.value.recentSearches.filterNot { it.equals(cleaned, ignoreCase = true) }).take(8)
        state.value = state.value.copy(recentSearches = next)
    }

    override suspend fun removeRecentSearch(query: String) {
        state.value = state.value.copy(
            recentSearches = state.value.recentSearches.filterNot { it.equals(query, ignoreCase = true) },
        )
    }

    override suspend fun clearRecentSearches() {
        state.value = state.value.copy(recentSearches = emptyList())
    }
}
