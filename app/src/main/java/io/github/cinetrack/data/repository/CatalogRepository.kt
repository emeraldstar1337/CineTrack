package io.github.cinetrack.data.repository

import io.github.cinetrack.data.remote.KinopoiskMetadataSource
import io.github.cinetrack.data.remote.MetadataDataSource
import io.github.cinetrack.data.remote.TmdbMetadataSource
import io.github.cinetrack.domain.CatalogProvider
import io.github.cinetrack.domain.CreditPerson
import io.github.cinetrack.domain.EpisodeInfo
import io.github.cinetrack.domain.MediaItem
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
    private val kinopoiskSource: KinopoiskMetadataSource? = null,
    private val kinopoiskApiKeyProvider: suspend () -> String = { "" },
    private val catalogProviderSelector: suspend () -> CatalogProvider = { CatalogProvider.AUTO },
) {

    private enum class ResolvedProvider {
        KINOPOISK,
        TMDB,
        CINEMETA,
    }

    private suspend fun providerChain(
        idHint: String? = null,
        hasCachedKpId: Boolean = false,
        hasCachedTmdbId: Boolean = false,
    ): Triple<List<ResolvedProvider>, Pair<String, String>, String> {
        val kpKey = kinopoiskApiKeyProvider().trim()
        val tmdbKey = apiKeyProvider().trim()
        val selected = catalogProviderSelector()
        val lang = languageCodeProvider()

        val availableKp = kinopoiskSource != null && kpKey.isNotEmpty()
        val availableTmdb = tmdbKey.isNotEmpty()

        val ordered = LinkedHashSet<ResolvedProvider>()

        // Honor provider-specific ID prefixes first if that provider has a key configured
        if ((idHint?.startsWith("kp:") == true || hasCachedKpId) && availableKp) {
            ordered.add(ResolvedProvider.KINOPOISK)
        }
        if ((idHint?.startsWith("tmdb:") == true || hasCachedTmdbId) && availableTmdb) {
            ordered.add(ResolvedProvider.TMDB)
        }

        when (selected) {
            CatalogProvider.KINOPOISK -> {
                if (availableKp) ordered.add(ResolvedProvider.KINOPOISK)
                if (availableTmdb) ordered.add(ResolvedProvider.TMDB)
                ordered.add(ResolvedProvider.CINEMETA)
            }
            CatalogProvider.TMDB -> {
                if (availableTmdb) ordered.add(ResolvedProvider.TMDB)
                if (availableKp) ordered.add(ResolvedProvider.KINOPOISK)
                ordered.add(ResolvedProvider.CINEMETA)
            }
            CatalogProvider.CINEMETA -> {
                ordered.add(ResolvedProvider.CINEMETA)
                if (availableKp) ordered.add(ResolvedProvider.KINOPOISK)
                if (availableTmdb) ordered.add(ResolvedProvider.TMDB)
            }
            CatalogProvider.AUTO -> {
                if (availableKp) ordered.add(ResolvedProvider.KINOPOISK)
                if (availableTmdb) ordered.add(ResolvedProvider.TMDB)
                ordered.add(ResolvedProvider.CINEMETA)
            }
        }

        return Triple(ordered.toList(), kpKey to tmdbKey, lang)
    }

    suspend fun getPopular(type: MediaType): CatalogResult<List<RemoteCatalogItem>> {
        val (chain, keys, lang) = providerChain()
        val (kpKey, tmdbKey) = keys
        var lastError: String? = null

        chain.forEachIndexed { index, provider ->
            val attempt = when (provider) {
                ResolvedProvider.KINOPOISK -> runCatching {
                    kinopoiskSource!!.getPopular(type, kpKey, lang)
                }
                ResolvedProvider.TMDB -> runCatching {
                    tmdbSource.getPopular(type, tmdbKey, lang)
                }
                ResolvedProvider.CINEMETA -> runCatching {
                    cinemetaSource.getPopular(type)
                }
            }
            if (attempt.isSuccess) {
                return CatalogResult.Success(data = attempt.getOrThrow(), usedFallback = index > 0)
            }
            lastError = attempt.exceptionOrNull()?.message
        }
        return CatalogResult.Error(lastError ?: "Network error")
    }

    suspend fun search(
        query: String,
        typeFilter: MediaType?,
    ): CatalogResult<List<RemoteCatalogItem>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return CatalogResult.Success(emptyList())

        val (chain, keys, lang) = providerChain()
        val (kpKey, tmdbKey) = keys
        val types = if (typeFilter != null) listOf(typeFilter) else listOf(MediaType.MOVIE, MediaType.SERIES)
        var lastError: String? = null

        chain.forEachIndexed { index, provider ->
            val attempt = when (provider) {
                ResolvedProvider.KINOPOISK -> runCatching {
                    kinopoiskSource!!.search(typeFilter, trimmed, kpKey, lang)
                }
                ResolvedProvider.TMDB -> runCatching {
                    searchTypesConcurrently(types) { type -> tmdbSource.search(type, trimmed, tmdbKey, lang) }
                }
                ResolvedProvider.CINEMETA -> runCatching {
                    searchTypesConcurrently(types) { type -> cinemetaSource.search(type, trimmed) }
                }
            }
            if (attempt.isSuccess) {
                return CatalogResult.Success(data = attempt.getOrThrow(), usedFallback = index > 0)
            }
            lastError = attempt.exceptionOrNull()?.message
        }
        return CatalogResult.Error(lastError ?: "Network error")
    }

    suspend fun getDetails(
        id: String,
        type: MediaType,
        cachedTmdbId: Int? = null,
        cachedKinopoiskId: Int? = null,
    ): CatalogResult<RemoteMediaDetail> {
        val (chain, keys, lang) = providerChain(
            idHint = id,
            hasCachedKpId = cachedKinopoiskId != null,
            hasCachedTmdbId = cachedTmdbId != null,
        )
        val (kpKey, tmdbKey) = keys
        var lastError: String? = null

        val eligibleChain = chain.filter { provider ->
            when (provider) {
                ResolvedProvider.KINOPOISK -> id.startsWith("kp:") || id.startsWith("tt") || cachedKinopoiskId != null
                ResolvedProvider.TMDB -> id.startsWith("tmdb:") || id.startsWith("tt") || cachedTmdbId != null
                ResolvedProvider.CINEMETA -> id.startsWith("tt")
            }
        }

        if (eligibleChain.isEmpty()) {
            return CatalogResult.Error("API key required for item $id")
        }

        eligibleChain.forEachIndexed { index, provider ->
            val attempt = when (provider) {
                ResolvedProvider.KINOPOISK -> runCatching {
                    kinopoiskSource!!.getDetails(id, type, cachedKinopoiskId, kpKey, lang)
                }
                ResolvedProvider.TMDB -> runCatching {
                    tmdbSource.getDetails(id, type, cachedTmdbId, tmdbKey, lang)
                }
                ResolvedProvider.CINEMETA -> runCatching {
                    cinemetaSource.getDetails(type, id)
                }
            }
            if (attempt.isSuccess) {
                return CatalogResult.Success(data = attempt.getOrThrow(), usedFallback = index > 0)
            }
            lastError = attempt.exceptionOrNull()?.message
        }
        return CatalogResult.Error(lastError ?: "Unable to load details")
    }

    suspend fun getSeasonEpisodes(
        tmdbId: Int?,
        seasonNumber: Int,
    ): CatalogResult<List<EpisodeInfo>> {
        val tmdbKey = apiKeyProvider().trim()
        val lang = languageCodeProvider()
        if (tmdbId == null || tmdbKey.isEmpty()) {
            return CatalogResult.Success(emptyList())
        }
        return runCatching {
            tmdbSource.getSeasonEpisodes(tmdbId, seasonNumber, tmdbKey, lang)
        }.fold(
            onSuccess = { CatalogResult.Success(it) },
            onFailure = { CatalogResult.Error(it.message ?: "Unable to load episodes") },
        )
    }

    suspend fun getRelatedByPerson(
        person: CreditPerson,
    ): CatalogResult<List<RemoteCatalogItem>> {
        val (chain, keys, lang) = providerChain()
        val (kpKey, tmdbKey) = keys
        var lastError: String? = null

        val prioritized = buildList {
            when (person.provider) {
                MediaItem.PROVIDER_KINOPOISK -> if (ResolvedProvider.KINOPOISK in chain) add(ResolvedProvider.KINOPOISK)
                MediaItem.PROVIDER_TMDB -> if (ResolvedProvider.TMDB in chain) add(ResolvedProvider.TMDB)
            }
            chain.forEach { if (it !in this) add(it) }
        }

        for (provider in prioritized) {
            val attempt = when (provider) {
                ResolvedProvider.KINOPOISK -> runCatching {
                    val personId = if (person.provider == MediaItem.PROVIDER_KINOPOISK) person.personId else null
                    kinopoiskSource!!.getPersonFilmography(personId, person.name, kpKey, lang)
                }
                ResolvedProvider.TMDB -> runCatching {
                    val personId = if (person.provider == MediaItem.PROVIDER_TMDB) person.personId else null
                    tmdbSource.getPersonFilmography(personId, person.name, tmdbKey, lang)
                }
                ResolvedProvider.CINEMETA -> runCatching {
                    searchTypesConcurrently(listOf(MediaType.MOVIE, MediaType.SERIES)) { type ->
                        cinemetaSource.search(type, person.name)
                    }
                }
            }
            val items = attempt.getOrNull()
            if (items != null && items.isNotEmpty()) {
                return CatalogResult.Success(items)
            }
            if (attempt.isFailure) {
                lastError = attempt.exceptionOrNull()?.message
            }
        }
        return if (lastError != null) CatalogResult.Error(lastError) else CatalogResult.Success(emptyList())
    }

    suspend fun getRelatedByGenre(
        genre: String,
        type: MediaType? = null,
    ): CatalogResult<List<RemoteCatalogItem>> {
        val (chain, keys, lang) = providerChain()
        val (kpKey, tmdbKey) = keys
        var lastError: String? = null

        for (provider in chain) {
            val attempt = when (provider) {
                ResolvedProvider.KINOPOISK -> runCatching {
                    kinopoiskSource!!.searchByGenre(genre, type, kpKey, lang)
                }
                ResolvedProvider.TMDB -> runCatching {
                    tmdbSource.searchByGenre(genre, type, tmdbKey, lang)
                }
                ResolvedProvider.CINEMETA -> runCatching {
                    cinemetaSource.search(type ?: MediaType.MOVIE, genre)
                }
            }
            val items = attempt.getOrNull()
            if (items != null && items.isNotEmpty()) {
                return CatalogResult.Success(items)
            }
            if (attempt.isFailure) {
                lastError = attempt.exceptionOrNull()?.message
            }
        }
        return if (lastError != null) CatalogResult.Error(lastError) else CatalogResult.Success(emptyList())
    }

    suspend fun testTmdbKey(apiKey: String): Boolean = tmdbSource.validateApiKey(apiKey)

    suspend fun testKinopoiskKey(apiKey: String): Boolean =
        kinopoiskSource?.validateApiKey(apiKey) ?: false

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
