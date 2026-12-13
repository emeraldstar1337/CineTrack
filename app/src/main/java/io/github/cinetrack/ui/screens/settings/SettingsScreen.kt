package io.github.cinetrack.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import io.github.cinetrack.BuildConfig
import io.github.cinetrack.R
import io.github.cinetrack.data.local.BackupErrorReason
import io.github.cinetrack.data.local.ImportMode
import io.github.cinetrack.data.local.LetterboxdCsvKind
import io.github.cinetrack.data.local.LetterboxdErrorReason
import io.github.cinetrack.domain.AppLanguage
import io.github.cinetrack.domain.CatalogProvider
import io.github.cinetrack.domain.ThemeMode
import io.github.cinetrack.domain.WatchStatus
import io.github.cinetrack.ui.components.ConnectedOptionGroup
import io.github.cinetrack.ui.components.ExpressiveAvatar
import io.github.cinetrack.ui.components.ExpressiveSettingsGroup
import io.github.cinetrack.ui.components.ExpressiveSettingsRow
import io.github.cinetrack.ui.components.SegmentedPosition
import io.github.cinetrack.ui.screens.home.EditDisplayNameDialog
import io.github.cinetrack.ui.theme.CineTrackEmphasizedType
import io.github.cinetrack.ui.theme.CineTrackShapeTokens
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showProfileDialog by rememberSaveable { mutableStateOf(false) }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showKinopoiskDialog by rememberSaveable { mutableStateOf(false) }
    var showTmdbDialog by rememberSaveable { mutableStateOf(false) }
    var showResetConfirm by rememberSaveable { mutableStateOf(false) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.buildExportJson()
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val stream = context.contentResolver.openOutputStream(uri) ?: return@runCatching false
                        stream.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                        true
                    }.getOrDefault(false)
                }
                if (ok) {
                    snackbarHostState.showSnackbar(resources.getString(R.string.backup_exported_file))
                }
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
                viewModel.inspectImportJson(raw.orEmpty())
            }
        }
    }

    val importLetterboxdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val (raw, fileName) = withContext(Dispatchers.IO) {
                    val text = runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull().orEmpty()
                    val name = queryDisplayName(context, uri)
                    text to name
                }
                viewModel.inspectLetterboxdCsv(raw, fileName)
            }
        }
    }

    LaunchedEffect(viewModel, resources) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.CopyJsonToClipboard -> {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("CineTrack Backup", event.json))
                    snackbarHostState.showSnackbar(resources.getString(R.string.backup_copied_clipboard))
                }
                is SettingsEvent.BackupImportError -> {
                    val msgRes = when (event.reason) {
                        BackupErrorReason.EMPTY_INPUT -> R.string.backup_error_empty
                        BackupErrorReason.INVALID_JSON -> R.string.backup_error_invalid_json
                        BackupErrorReason.UNKNOWN_APP -> R.string.backup_error_unknown_app
                        BackupErrorReason.UNSUPPORTED_SCHEMA_VERSION -> R.string.backup_error_unsupported_version
                        BackupErrorReason.INVALID_ITEMS -> R.string.backup_error_invalid_items
                        BackupErrorReason.ORPHAN_DIARY_ENTRIES -> R.string.backup_error_orphan_diary
                    }
                    snackbarHostState.showSnackbar(resources.getString(msgRes))
                }
                is SettingsEvent.BackupImported -> {
                    snackbarHostState.showSnackbar(
                        resources.getString(
                            R.string.backup_import_success,
                            event.summary.importedItems,
                            event.summary.importedDiaryEntries,
                        ),
                    )
                }
                is SettingsEvent.LetterboxdImportError -> {
                    val msgRes = when (event.reason) {
                        LetterboxdErrorReason.EMPTY_INPUT -> R.string.letterboxd_error_empty
                        LetterboxdErrorReason.MISSING_COLUMNS -> R.string.letterboxd_error_columns
                        LetterboxdErrorReason.NO_VALID_ROWS -> R.string.letterboxd_error_no_rows
                    }
                    snackbarHostState.showSnackbar(resources.getString(msgRes))
                }
                is SettingsEvent.LetterboxdImported -> {
                    snackbarHostState.showSnackbar(
                        resources.getString(
                            R.string.letterboxd_import_success,
                            event.summary.importedItems,
                            event.summary.updatedItems,
                            event.summary.importedDiaryEntries,
                        ),
                    )
                }
                SettingsEvent.LibraryCleared -> {
                    snackbarHostState.showSnackbar(resources.getString(R.string.settings_library_reset_done))
                }
            }
        }
    }

    val prefs = state.preferences
    val effectiveName = prefs.displayName.ifBlank { stringResource(R.string.default_profile_name) }
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val themeSystemLabel = stringResource(R.string.theme_system)
    val themeDarkLabel = stringResource(R.string.theme_dark)
    val themeLightLabel = stringResource(R.string.theme_light)
    val themeOptions = remember(themeSystemLabel, themeDarkLabel, themeLightLabel) {
        listOf(
            ThemeMode.SYSTEM to themeSystemLabel,
            ThemeMode.DARK to themeDarkLabel,
            ThemeMode.LIGHT to themeLightLabel,
        )
    }

    val providerAutoLabel = stringResource(R.string.provider_auto)
    val providerKpLabel = stringResource(R.string.provider_kinopoisk)
    val providerTmdbLabel = stringResource(R.string.provider_tmdb)
    val providerCinemetaLabel = stringResource(R.string.provider_cinemeta)
    val providerOptions = remember(providerAutoLabel, providerKpLabel, providerTmdbLabel, providerCinemetaLabel) {
        listOf(
            CatalogProvider.AUTO to providerAutoLabel,
            CatalogProvider.KINOPOISK to providerKpLabel,
            CatalogProvider.TMDB to providerTmdbLabel,
            CatalogProvider.CINEMETA to providerCinemetaLabel,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = CineTrackEmphasizedType.headlineMedium,
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            scrollBehavior = scrollBehavior,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "sec_profile") {
                ExpressiveSettingsGroup(title = stringResource(R.string.settings_section_profile)) {
                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_display_name),
                        subtitle = effectiveName,
                        position = SegmentedPosition.SINGLE,
                        leadingIcon = Icons.Rounded.Person,
                        onClick = { showProfileDialog = true },
                        trailing = {
                            ExpressiveAvatar(initial = effectiveName, size = 34.dp)
                        },
                    )
                }
            }

            item(key = "sec_appearance") {
                ExpressiveSettingsGroup(title = stringResource(R.string.settings_section_appearance)) {
                    Surface(
                        shape = CineTrackShapeTokens.SegmentedTop,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_theme_mode),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            ConnectedOptionGroup(
                                options = themeOptions,
                                selected = prefs.themeMode,
                                onSelect = viewModel::setThemeMode,
                            )
                        }
                    }

                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_dynamic_color),
                        subtitle = stringResource(
                            if (supportsDynamicColor) {
                                R.string.settings_dynamic_color_desc
                            } else {
                                R.string.settings_dynamic_color_unavailable
                            },
                        ),
                        position = SegmentedPosition.MIDDLE,
                        leadingIcon = Icons.Rounded.Palette,
                        onClick = if (supportsDynamicColor) {
                            { viewModel.setDynamicColorEnabled(!prefs.dynamicColorEnabled) }
                        } else {
                            null
                        },
                        trailing = {
                            Switch(
                                checked = supportsDynamicColor && prefs.dynamicColorEnabled,
                                onCheckedChange = viewModel::setDynamicColorEnabled,
                                enabled = supportsDynamicColor,
                                thumbContent = if (supportsDynamicColor && prefs.dynamicColorEnabled) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize),
                                        )
                                    }
                                } else {
                                    null
                                },
                            )
                        },
                    )

                    val languageLabel = when (prefs.appLanguage) {
                        AppLanguage.SYSTEM -> stringResource(R.string.language_system)
                        AppLanguage.EN -> stringResource(R.string.language_english)
                        AppLanguage.RU -> stringResource(R.string.language_russian)
                    }
                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_language),
                        subtitle = languageLabel,
                        position = SegmentedPosition.BOTTOM,
                        leadingIcon = Icons.Rounded.Language,
                        onClick = { showLanguageDialog = true },
                    )
                }
            }

            item(key = "sec_metadata") {
                val hasKp = prefs.kinopoiskApiKey.isNotBlank()
                val hasTmdb = prefs.tmdbApiKey.isNotBlank()
                val activeProviderSubtitle = when {
                    prefs.catalogProvider == CatalogProvider.KINOPOISK && hasKp -> R.string.settings_provider_kinopoisk
                    prefs.catalogProvider == CatalogProvider.TMDB && hasTmdb -> R.string.settings_provider_tmdb
                    prefs.catalogProvider == CatalogProvider.CINEMETA -> R.string.settings_provider_cinemeta
                    hasKp -> R.string.settings_provider_kinopoisk
                    hasTmdb -> R.string.settings_provider_tmdb
                    else -> R.string.settings_provider_cinemeta
                }

                ExpressiveSettingsGroup(title = stringResource(R.string.settings_section_metadata)) {
                    Surface(
                        shape = CineTrackShapeTokens.SegmentedTop,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.settings_provider_select),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            ConnectedOptionGroup(
                                options = providerOptions,
                                selected = prefs.catalogProvider,
                                onSelect = viewModel::setCatalogProvider,
                            )
                            Text(
                                text = "${stringResource(R.string.settings_provider_active)}: ${stringResource(activeProviderSubtitle)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_kp_key),
                        subtitle = stringResource(
                            if (hasKp) R.string.settings_kp_key_set else R.string.settings_kp_key_empty,
                        ),
                        position = SegmentedPosition.MIDDLE,
                        leadingIcon = Icons.Rounded.Key,
                        onClick = {
                            viewModel.clearKinopoiskKeyTestResult()
                            showKinopoiskDialog = true
                        },
                    )

                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_tmdb_key),
                        subtitle = stringResource(
                            if (hasTmdb) R.string.settings_tmdb_key_set else R.string.settings_tmdb_key_empty,
                        ),
                        position = SegmentedPosition.BOTTOM,
                        leadingIcon = Icons.Rounded.Key,
                        onClick = {
                            viewModel.clearTmdbKeyTestResult()
                            showTmdbDialog = true
                        },
                    )
                }
            }

            item(key = "sec_backup") {
                ExpressiveSettingsGroup(title = stringResource(R.string.settings_section_backup)) {
                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_export_file),
                        subtitle = stringResource(R.string.settings_export_file_desc),
                        position = SegmentedPosition.TOP,
                        leadingIcon = Icons.Rounded.Upload,
                        onClick = { exportFileLauncher.launch("cinetrack-backup-${LocalDate.now()}.json") },
                    )
                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_copy_json),
                        position = SegmentedPosition.MIDDLE,
                        leadingIcon = Icons.Rounded.ContentCopy,
                        onClick = viewModel::prepareExportToClipboard,
                    )
                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_import_file),
                        position = SegmentedPosition.MIDDLE,
                        leadingIcon = Icons.Rounded.Download,
                        onClick = { importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    )
                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_import_clipboard),
                        position = SegmentedPosition.MIDDLE,
                        leadingIcon = Icons.Rounded.ContentPasteGo,
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clipText = clipboard.primaryClip
                                ?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)
                                ?.coerceToText(context)
                                ?.toString()
                                .orEmpty()
                            viewModel.inspectImportJson(clipText)
                        },
                    )
                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_import_letterboxd),
                        subtitle = stringResource(R.string.settings_import_letterboxd_desc),
                        position = SegmentedPosition.MIDDLE,
                        leadingIcon = Icons.Rounded.FileUpload,
                        onClick = {
                            importLetterboxdLauncher.launch(
                                arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"),
                            )
                        },
                    )
                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_clear_cache),
                        position = SegmentedPosition.MIDDLE,
                        leadingIcon = Icons.Rounded.CleaningServices,
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    val loader = SingletonImageLoader.get(context)
                                    loader.memoryCache?.clear()
                                    loader.diskCache?.clear()
                                }
                                snackbarHostState.showSnackbar(resources.getString(R.string.settings_cache_cleared))
                            }
                        },
                    )
                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_reset_library),
                        subtitle = stringResource(R.string.settings_reset_library_desc),
                        position = SegmentedPosition.BOTTOM,
                        leadingIcon = Icons.Rounded.DeleteForever,
                        leadingTint = MaterialTheme.colorScheme.error,
                        titleColor = MaterialTheme.colorScheme.error,
                        onClick = { showResetConfirm = true },
                    )
                }
            }

            item(key = "sec_about") {
                ExpressiveSettingsGroup(title = stringResource(R.string.settings_section_about)) {
                    ExpressiveSettingsRow(
                        title = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
                        subtitle = "${stringResource(R.string.settings_about_license)}\n\n${stringResource(R.string.settings_about_attribution)}",
                        position = SegmentedPosition.SINGLE,
                        leadingIcon = Icons.Rounded.Info,
                    )
                }
            }
        }
    }

    if (showProfileDialog) {
        EditDisplayNameDialog(
            initialName = prefs.displayName,
            onDismiss = { showProfileDialog = false },
            onSave = {
                viewModel.setDisplayName(it)
                showProfileDialog = false
            },
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            current = prefs.appLanguage,
            onDismiss = { showLanguageDialog = false },
            onSelect = { lang ->
                viewModel.setAppLanguage(lang)
                val locales = if (lang.tag == null) {
                    LocaleListCompat.getEmptyLocaleList()
                } else {
                    LocaleListCompat.forLanguageTags(lang.tag)
                }
                AppCompatDelegate.setApplicationLocales(locales)
                showLanguageDialog = false
            },
        )
    }

    if (showKinopoiskDialog) {
        ApiKeyDialog(
            title = stringResource(R.string.settings_kp_dialog_title),
            description = stringResource(R.string.settings_kp_dialog_desc),
            hint = stringResource(R.string.settings_kp_dialog_hint),
            validText = stringResource(R.string.settings_kp_valid),
            invalidText = stringResource(R.string.settings_kp_invalid),
            currentKey = prefs.kinopoiskApiKey,
            isTesting = state.isTestingKinopoiskKey,
            testResult = state.kinopoiskKeyTestResult,
            helpUrl = "https://kinopoiskapiunofficial.tech",
            helpButtonLabel = stringResource(R.string.settings_kp_get_key),
            onClearTestResult = viewModel::clearKinopoiskKeyTestResult,
            onTest = viewModel::testKinopoiskKey,
            onDismiss = {
                viewModel.clearKinopoiskKeyTestResult()
                showKinopoiskDialog = false
            },
            onSave = { key ->
                viewModel.setKinopoiskApiKey(key)
                showKinopoiskDialog = false
            },
        )
    }

    if (showTmdbDialog) {
        ApiKeyDialog(
            title = stringResource(R.string.settings_tmdb_dialog_title),
            description = stringResource(R.string.settings_tmdb_dialog_desc),
            hint = stringResource(R.string.settings_tmdb_dialog_hint),
            validText = stringResource(R.string.settings_tmdb_valid),
            invalidText = stringResource(R.string.settings_tmdb_invalid),
            currentKey = prefs.tmdbApiKey,
            isTesting = state.isTestingTmdbKey,
            testResult = state.tmdbKeyTestResult,
            helpUrl = null,
            helpButtonLabel = null,
            onClearTestResult = viewModel::clearTmdbKeyTestResult,
            onTest = viewModel::testTmdbKey,
            onDismiss = {
                viewModel.clearTmdbKeyTestResult()
                showTmdbDialog = false
            },
            onSave = { key ->
                viewModel.setTmdbApiKey(key)
                showTmdbDialog = false
            },
        )
    }

    state.pendingImportBackup?.let { backup ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingImport,
            title = { Text(stringResource(R.string.backup_import_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.backup_import_confirm_body,
                        backup.items.size,
                        backup.diaryEntries.size,
                    ),
                )
            },
            confirmButton = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(onClick = viewModel::dismissPendingImport) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    TextButton(onClick = { viewModel.confirmImport(ImportMode.REPLACE_ALL) }) {
                        Text(
                            text = stringResource(R.string.backup_import_replace),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    TextButton(onClick = { viewModel.confirmImport(ImportMode.MERGE) }) {
                        Text(stringResource(R.string.backup_import_merge))
                    }
                }
            },
        )
    }

    state.pendingLetterboxdPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingLetterboxd,
            title = { Text(stringResource(R.string.letterboxd_confirm_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.letterboxd_confirm_body, preview.rows.size))
                    val sample = preview.rows.take(3).joinToString(", ") { row ->
                        if (row.year != null) "${row.title} (${row.year})" else row.title
                    }
                    if (sample.isNotEmpty()) {
                        Text(
                            text = sample,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(onClick = viewModel::dismissPendingLetterboxd) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    if (preview.detectedKind == LetterboxdCsvKind.WATCHLIST || preview.detectedKind == LetterboxdCsvKind.WATCHED) {
                        TextButton(onClick = { viewModel.confirmLetterboxdImport(WatchStatus.WATCHLIST) }) {
                            Text(stringResource(R.string.letterboxd_import_watchlist))
                        }
                    }
                    TextButton(onClick = { viewModel.confirmLetterboxdImport(WatchStatus.WATCHED) }) {
                        Text(stringResource(R.string.letterboxd_import_watched))
                    }
                }
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.settings_reset_confirm_title)) },
            text = { Text(stringResource(R.string.settings_reset_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        viewModel.resetLibrary()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull()

@Composable
private fun LanguagePickerDialog(
    current: AppLanguage,
    onDismiss: () -> Unit,
    onSelect: (AppLanguage) -> Unit,
) {
    val options = listOf(
        AppLanguage.SYSTEM to R.string.language_system,
        AppLanguage.EN to R.string.language_english,
        AppLanguage.RU to R.string.language_russian,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language)) },
        text = {
            Column {
                options.forEach { (lang, labelRes) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(lang) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = current == lang,
                            onClick = { onSelect(lang) },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(labelRes))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApiKeyDialog(
    title: String,
    description: String,
    hint: String,
    validText: String,
    invalidText: String,
    currentKey: String,
    isTesting: Boolean,
    testResult: Boolean?,
    helpUrl: String?,
    helpButtonLabel: String?,
    onClearTestResult: () -> Unit,
    onTest: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val context = LocalContext.current
    var key by rememberSaveable(currentKey) { mutableStateOf(currentKey) }
    var visible by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!helpUrl.isNullOrBlank() && !helpButtonLabel.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, helpUrl.toUri()))
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 0.dp),
                    ) {
                        Text(helpButtonLabel)
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = key,
                    onValueChange = {
                        key = it
                        if (testResult != null) onClearTestResult()
                    },
                    singleLine = true,
                    label = { Text(hint) },
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                when {
                    isTesting -> {
                        Text(
                            text = stringResource(R.string.settings_tmdb_testing),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    testResult == true -> {
                        Text(
                            text = validText,
                            style = CineTrackEmphasizedType.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    testResult == false -> {
                        Text(
                            text = invalidText,
                            style = CineTrackEmphasizedType.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (currentKey.isNotBlank()) {
                    TextButton(onClick = { onSave("") }) {
                        Text(
                            text = stringResource(R.string.action_clear),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                TextButton(
                    onClick = { onTest(key) },
                    enabled = key.isNotBlank() && !isTesting,
                ) {
                    Text(stringResource(R.string.settings_tmdb_test))
                }
                TextButton(onClick = { onSave(key) }) {
                    Text(stringResource(R.string.action_save))
                }
            }
        },
    )
}
