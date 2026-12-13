package io.github.cinetrack

import android.content.Context
import androidx.room.withTransaction
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import io.github.cinetrack.data.local.BackupManager
import io.github.cinetrack.data.local.CineTrackDatabase
import io.github.cinetrack.data.local.DataStorePreferencesStore
import io.github.cinetrack.data.local.LetterboxdCsvImporter
import io.github.cinetrack.data.local.PreferencesStore
import io.github.cinetrack.data.remote.CinemetaApi
import io.github.cinetrack.data.remote.KinopoiskApi
import io.github.cinetrack.data.remote.TmdbApi
import io.github.cinetrack.data.repository.CatalogRepository
import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.AppLanguage
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .cache(Cache(File(appContext.cacheDir, "http_cache"), 16L * 1024L * 1024L))
        .build()

    val database: CineTrackDatabase = CineTrackDatabase.create(appContext)

    val preferencesStore: PreferencesStore = DataStorePreferencesStore(appContext)

    val libraryRepository: LibraryRepository = LibraryRepository(
        mediaItemDao = database.mediaItemDao(),
        diaryEntryDao = database.diaryEntryDao(),
        customListDao = database.customListDao(),
    )

    val backupManager: BackupManager = BackupManager(
        mediaItemDao = database.mediaItemDao(),
        diaryEntryDao = database.diaryEntryDao(),
        customListDao = database.customListDao(),
        inTransaction = { block -> database.withTransaction { block() } },
    )

    val letterboxdCsvImporter: LetterboxdCsvImporter = LetterboxdCsvImporter(
        mediaItemDao = database.mediaItemDao(),
        diaryEntryDao = database.diaryEntryDao(),
        inTransaction = { block -> database.withTransaction { block() } },
    )

    private val cinemetaApi = CinemetaApi(client = okHttpClient, json = json)
    private val tmdbApi = TmdbApi(client = okHttpClient, json = json)
    private val kinopoiskApi = KinopoiskApi(client = okHttpClient, json = json)

    val catalogRepository: CatalogRepository = CatalogRepository(
        cinemetaSource = cinemetaApi,
        tmdbSource = tmdbApi,
        kinopoiskSource = kinopoiskApi,
        apiKeyProvider = { preferencesStore.preferencesFlow.first().tmdbApiKey },
        kinopoiskApiKeyProvider = { preferencesStore.preferencesFlow.first().kinopoiskApiKey },
        catalogProviderSelector = { preferencesStore.preferencesFlow.first().catalogProvider },
        languageCodeProvider = { resolveActiveLanguageCode() },
    )

    suspend fun resolveActiveLanguageCode(): String {
        val pref = preferencesStore.preferencesFlow.first().appLanguage
        return when (pref) {
            AppLanguage.EN -> "en"
            AppLanguage.RU -> "ru"
            AppLanguage.SYSTEM -> {
                val sys = Locale.getDefault().language
                if (sys.equals("ru", ignoreCase = true)) "ru" else "en"
            }
        }
    }

    fun buildImageLoader(): ImageLoader = ImageLoader.Builder(appContext)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
        }
        .memoryCache {
            MemoryCache.Builder()
                .maxSizePercent(appContext, 0.25)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(File(appContext.cacheDir, "poster_cache").toOkioPath())
                .maxSizeBytes(64L * 1024L * 1024L)
                .build()
        }
        .crossfade(true)
        .build()
}
