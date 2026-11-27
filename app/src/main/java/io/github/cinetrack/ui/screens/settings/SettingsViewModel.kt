package io.github.cinetrack.ui.screens.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.cinetrack.data.local.BackupErrorReason
import io.github.cinetrack.data.local.BackupManager
import io.github.cinetrack.data.local.BackupParseResult
import io.github.cinetrack.data.local.CineTrackBackup
import io.github.cinetrack.data.local.ImportMode
import io.github.cinetrack.data.local.ImportSummary
import io.github.cinetrack.data.local.PreferencesStore
import io.github.cinetrack.data.repository.CatalogRepository
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.AppLanguage
import io.github.cinetrack.domain.ThemeMode
import io.github.cinetrack.domain.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val pendingImportBackup: CineTrackBackup? = null,
    val isTestingTmdbKey: Boolean = false,
    val tmdbKeyTestResult: Boolean? = null,
)

sealed interface SettingsEvent {
    data class CopyJsonToClipboard(val json: String) : SettingsEvent
    data class BackupImportError(val reason: BackupErrorReason) : SettingsEvent
    data class BackupImported(val summary: ImportSummary) : SettingsEvent
    data object LibraryCleared : SettingsEvent
}

class SettingsViewModel(
    private val preferencesStore: PreferencesStore,
    private val libraryRepository: LibraryRepository,
    private val catalogRepository: CatalogRepository,
    private val backupManager: BackupManager,
) : ViewModel() {

    private val pendingBackup = MutableStateFlow<CineTrackBackup?>(null)
    private val testingKey = MutableStateFlow(false)
    private val keyTestResult = MutableStateFlow<Boolean?>(null)

    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SettingsEvent> = _events.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesStore.preferencesFlow,
        pendingBackup,
        testingKey,
        keyTestResult,
    ) { prefs, pending, testing, testResult ->
        SettingsUiState(
            preferences = prefs,
            pendingImportBackup = pending,
            isTestingTmdbKey = testing,
            tmdbKeyTestResult = testResult,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    fun setDisplayName(name: String) {
        viewModelScope.launch { preferencesStore.setDisplayName(name) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setDynamicColorEnabled(enabled) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesStore.setAppLanguage(language) }
    }

    fun setTmdbApiKey(apiKey: String) {
        keyTestResult.value = null
        viewModelScope.launch { preferencesStore.setTmdbApiKey(apiKey) }
    }

    fun clearTmdbKeyTestResult() {
        keyTestResult.value = null
    }

    fun testTmdbKey(candidateKey: String) {
        viewModelScope.launch {
            keyTestResult.value = null
            testingKey.value = true
            val valid = catalogRepository.testTmdbKey(candidateKey)
            testingKey.value = false
            keyTestResult.value = valid
        }
    }

    suspend fun buildExportJson(): String {
        val profile = preferencesStore.preferencesFlow.first().displayName
        return backupManager.exportJson(profile)
    }

    fun prepareExportToClipboard() {
        viewModelScope.launch {
            _events.tryEmit(SettingsEvent.CopyJsonToClipboard(buildExportJson()))
        }
    }

    fun inspectImportJson(rawJson: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                backupManager.parseAndValidate(rawJson)
            }
            when (result) {
                is BackupParseResult.Success -> pendingBackup.value = result.backup
                is BackupParseResult.Failure -> _events.tryEmit(SettingsEvent.BackupImportError(result.reason))
            }
        }
    }

    fun dismissPendingImport() {
        pendingBackup.value = null
    }

    fun confirmImport(mode: ImportMode) {
        val backup = pendingBackup.value ?: return
        pendingBackup.value = null
        viewModelScope.launch {
            val summary = backupManager.importBackup(backup, mode)
            if (backup.profileName.isNotBlank() && mode == ImportMode.REPLACE_ALL) {
                preferencesStore.setDisplayName(backup.profileName)
            }
            _events.tryEmit(SettingsEvent.BackupImported(summary))
        }
    }

    fun resetLibrary() {
        viewModelScope.launch {
            libraryRepository.clearAll()
            _events.tryEmit(SettingsEvent.LibraryCleared)
        }
    }
}
