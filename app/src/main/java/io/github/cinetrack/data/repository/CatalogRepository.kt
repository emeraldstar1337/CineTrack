package io.github.cinetrack.data.repository

import io.github.cinetrack.data.remote.MetadataDataSource
import io.github.cinetrack.data.remote.TmdbMetadataSource
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.RemoteCatalogItem
import io.github.cinetrack.domain.RemoteMediaDetail
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

sealed interface CatalogResult<out T> {
    data class Success<T>(
        val data: T,
        val usedFallback: Boolean = false,
    ) : CatalogResult<T>

    data class Error(
        val message: String,
    ) : CatalogResult<Nothing>
}

class CatalogRepository(
    private val cinemetaSource: MetadataDataSource,
    private val tmdbSource: TmdbMetadataSource,
    private val apiKeyProvider: suspend () -> String,
    private val languageCodeProvider: suspend () -> String,
) {

    suspend fun getPopular(type: MediaType): CatalogResult<List<RemoteCatalogItem>> {
        val apiKey = apiKeyProvider().trim()
        val lang = languageCodeProvider()
        if (apiKey.isNotEmpty()) {
            val tmdbResult = runCatching { tmdbSource.getPopular(type, apiKey, lang) }
            if (tmdbResult.isSuccess) {
                return CatalogResult.Success(data = tmdbResult.getOrThrow(), usedFallback = false)
            }
            val fallback = runCatching { cinemetaSource.getPopular(type) }
            return fallback.fold(
                onSuccess = { CatalogResult.Success(data = it, usedFallback = true) },
                onFailure = { CatalogResult.Error(it.message ?: "Network error") },
            )
        }
        return runCatching { cinemetaSource.getPopular(type) }.fold(
            onSuccess = { CatalogResult.Success(data = it, usedFallback = false) },
            onFailure = { CatalogResult.Error(it.message ?: "Network error") },
        )
    }

    suspend fun search(
        query: String,
        typeFilter: MediaType?,
    ): CatalogResult<List<RemoteCatalogItem>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return CatalogResult.Success(emptyList())

        val apiKey = apiKeyProvider().trim()
        val lang = languageCodeProvider()
        val types = if (typeFilter != null) listOf(typeFilter) else listOf(MediaType.MOVIE, MediaType.SERIES)

        if (apiKey.isNotEmpty()) {
            val tmdbAttempt = runCatching {
                searchTypesConcurrently(types) { type -> tmdbSource.search(type, trimmed, apiKey, lang) }
            }
            if (tmdbAttempt.isSuccess) {
                return CatalogResult.Success(data = tmdbAttempt.getOrThrow(), usedFallback = false)
            }
            val fallback = runCatching {
                searchTypesConcurrently(types) { type -> cinemetaSource.search(type, trimmed) }
            }
            return fallback.fold(
                onSuccess = { CatalogResult.Success(data = it, usedFallback = true) },
                onFailure = { CatalogResult.Error(it.message ?: "Network error") },
            )
        }

        return runCatching {
            searchTypesConcurrently(types) { type -> cinemetaSource.search(type, trimmed) }
        }.fold(
            onSuccess = { CatalogResult.Success(data = it, usedFallback = false) },
            onFailure = { CatalogResult.Error(it.message ?: "Network error") },
        )
    }

    suspend fun getDetails(
        id: String,
        type: MediaType,
        cachedTmdbId: Int? = null,
    ): CatalogResult<RemoteMediaDetail> {
        val apiKey = apiKeyProvider().trim()
        val lang = languageCodeProvider()

        if (apiKey.isNotEmpty()) {
            val tmdbAttempt = runCatching {
                tmdbSource.getDetails(id, type, cachedTmdbId, apiKey, lang)
            }
            if (tmdbAttempt.isSuccess) {
                return CatalogResult.Success(data = tmdbAttempt.getOrThrow(), usedFallback = false)
            }
            if (id.startsWith("tt")) {
                val fallback = runCatching { cinemetaSource.getDetails(type, id) }
                return fallback.fold(
                    onSuccess = { CatalogResult.Success(data = it, usedFallback = true) },
                    onFailure = { CatalogResult.Error(it.message ?: "Unable to load details") },
                )
            }
            return CatalogResult.Error(tmdbAttempt.exceptionOrNull()?.message ?: "TMDB error")
        }

        if (!id.startsWith("tt")) {
            return CatalogResult.Error("TMDB API key required for TMDB-only item $id")
        }
        return runCatching { cinemetaSource.getDetails(type, id) }.fold(
            onSuccess = { CatalogResult.Success(data = it, usedFallback = false) },
            onFailure = { CatalogResult.Error(it.message ?: "Unable to load details") },
        )
    }

    suspend fun testTmdbKey(apiKey: String): Boolean = tmdbSource.validateApiKey(apiKey)

    private suspend fun searchTypesConcurrently(
        types: List<MediaType>,
        block: suspend (MediaType) -> List<RemoteCatalogItem>,
    ): List<RemoteCatalogItem> = coroutineScope {
        if (types.size == 1) {
            return@coroutineScope block(types.first()).distinctBy { it.id }
        }
        val deferred = types.map { type -> async { runCatching { block(type) } } }
        val results = deferred.map { it.await() }
        if (results.all { it.isFailure }) {
            throw results.first().exceptionOrNull() ?: IllegalStateException("Search failed")
        }
        val lists = results.map { it.getOrDefault(emptyList()) }
        interleave(lists).distinctBy { it.id }
    }

    private fun interleave(lists: List<List<RemoteCatalogItem>>): List<RemoteCatalogItem> {
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        val merged = ArrayList<RemoteCatalogItem>()
        for (i in 0 until maxLen) {
            for (list in lists) {
                if (i < list.size) merged.add(list[i])
            }
        }
        return merged
    }
}
