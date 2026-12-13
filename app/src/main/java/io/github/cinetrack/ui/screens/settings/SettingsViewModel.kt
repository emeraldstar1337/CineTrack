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
import io.github.cinetrack.data.local.LetterboxdCsvImporter
import io.github.cinetrack.data.local.LetterboxdErrorReason
import io.github.cinetrack.data.local.LetterboxdImportSummary
import io.github.cinetrack.data.local.LetterboxdParsePreview
import io.github.cinetrack.data.local.LetterboxdParseResult
import io.github.cinetrack.data.local.PreferencesStore
import io.github.cinetrack.data.repository.CatalogRepository
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.AppLanguage
import io.github.cinetrack.domain.CatalogProvider
import io.github.cinetrack.domain.ThemeMode
import io.github.cinetrack.domain.UserPreferences
import io.github.cinetrack.domain.WatchStatus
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
    val pendingLetterboxdPreview: LetterboxdParsePreview? = null,
    val isTestingTmdbKey: Boolean = false,
    val tmdbKeyTestResult: Boolean? = null,
    val isTestingKinopoiskKey: Boolean = false,
    val kinopoiskKeyTestResult: Boolean? = null,
)

sealed interface SettingsEvent {
    data class CopyJsonToClipboard(val json: String) : SettingsEvent
    data class BackupImportError(val reason: BackupErrorReason) : SettingsEvent
    data class BackupImported(val summary: ImportSummary) : SettingsEvent
    data class LetterboxdImportError(val reason: LetterboxdErrorReason) : SettingsEvent
    data class LetterboxdImported(val summary: LetterboxdImportSummary) : SettingsEvent
    data object LibraryCleared : SettingsEvent
}

private data class KeyTestState(
    val testingTmdb: Boolean = false,
    val tmdbResult: Boolean? = null,
    val testingKp: Boolean = false,
    val kpResult: Boolean? = null,
)

class SettingsViewModel(
    private val preferencesStore: PreferencesStore,
    private val libraryRepository: LibraryRepository,
    private val catalogRepository: CatalogRepository,
    private val backupManager: BackupManager,
    private val letterboxdCsvImporter: LetterboxdCsvImporter? = null,
) : ViewModel() {

    private val pendingBackup = MutableStateFlow<CineTrackBackup?>(null)
    private val pendingLetterboxd = MutableStateFlow<LetterboxdParsePreview?>(null)
    private val keyTestState = MutableStateFlow(KeyTestState())

    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SettingsEvent> = _events.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesStore.preferencesFlow,
        pendingBackup,
        pendingLetterboxd,
        keyTestState,
    ) { prefs, pending, letterboxd, keys ->
        SettingsUiState(
            preferences = prefs,
            pendingImportBackup = pending,
            pendingLetterboxdPreview = letterboxd,
            isTestingTmdbKey = keys.testingTmdb,
            tmdbKeyTestResult = keys.tmdbResult,
            isTestingKinopoiskKey = keys.testingKp,
            kinopoiskKeyTestResult = keys.kpResult,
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

    fun setCatalogProvider(provider: CatalogProvider) {
        viewModelScope.launch { preferencesStore.setCatalogProvider(provider) }
    }

    fun setKinopoiskApiKey(apiKey: String) {
        keyTestState.value = keyTestState.value.copy(kpResult = null)
        viewModelScope.launch { preferencesStore.setKinopoiskApiKey(apiKey) }
    }

    fun clearKinopoiskKeyTestResult() {
        keyTestState.value = keyTestState.value.copy(kpResult = null)
    }

    fun testKinopoiskKey(candidateKey: String) {
        viewModelScope.launch {
            keyTestState.value = keyTestState.value.copy(testingKp = true, kpResult = null)
            val valid = catalogRepository.testKinopoiskKey(candidateKey)
            keyTestState.value = keyTestState.value.copy(testingKp = false, kpResult = valid)
        }
    }

    fun setTmdbApiKey(apiKey: String) {
        keyTestState.value = keyTestState.value.copy(tmdbResult = null)
        viewModelScope.launch { preferencesStore.setTmdbApiKey(apiKey) }
    }

    fun clearTmdbKeyTestResult() {
        keyTestState.value = keyTestState.value.copy(tmdbResult = null)
    }

    fun testTmdbKey(candidateKey: String) {
        viewModelScope.launch {
            keyTestState.value = keyTestState.value.copy(testingTmdb = true, tmdbResult = null)
            val valid = catalogRepository.testTmdbKey(candidateKey)
            keyTestState.value = keyTestState.value.copy(testingTmdb = false, tmdbResult = valid)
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

    fun inspectLetterboxdCsv(rawCsv: String, fileNameHint: String?) {
        val importer = letterboxdCsvImporter ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                importer.parse(rawCsv, fileNameHint)
            }
            when (result) {
                is LetterboxdParseResult.Success -> pendingLetterboxd.value = result.preview
                is LetterboxdParseResult.Failure -> _events.tryEmit(SettingsEvent.LetterboxdImportError(result.reason))
            }
        }
    }

    fun dismissPendingLetterboxd() {
        pendingLetterboxd.value = null
    }

    fun confirmLetterboxdImport(targetStatus: WatchStatus) {
        val importer = letterboxdCsvImporter ?: return
        val preview = pendingLetterboxd.value ?: return
        pendingLetterboxd.value = null
        viewModelScope.launch {
            val summary = importer.importRows(preview.rows, targetStatus = targetStatus)
            _events.tryEmit(SettingsEvent.LetterboxdImported(summary))
        }
    }

    fun resetLibrary() {
        viewModelScope.launch {
            libraryRepository.clearAll()
            _events.tryEmit(SettingsEvent.LibraryCleared)
        }
    }
}
