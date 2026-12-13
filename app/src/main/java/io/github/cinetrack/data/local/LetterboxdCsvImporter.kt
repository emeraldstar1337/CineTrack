package io.github.cinetrack.data.local

import io.github.cinetrack.data.repository.LibraryRepository
import io.github.cinetrack.domain.MediaItem
import io.github.cinetrack.domain.MediaType
import io.github.cinetrack.domain.WatchStatus
import java.time.LocalDate
import java.util.Locale

enum class LetterboxdCsvKind {
    DIARY,
    RATINGS,
    WATCHED,
    WATCHLIST,
}

data class LetterboxdRow(
    val title: String,
    val year: Int?,
    val letterboxdUri: String?,
    val rating: Float?,
    val watchedDateEpochDay: Long?,
    val isRewatch: Boolean,
    val tags: List<String>,
    val review: String?,
)

data class LetterboxdParsePreview(
    val detectedKind: LetterboxdCsvKind,
    val rows: List<LetterboxdRow>,
    val skippedRows: Int,
)

enum class LetterboxdErrorReason {
    EMPTY_INPUT,
    MISSING_COLUMNS,
    NO_VALID_ROWS,
}

sealed interface LetterboxdParseResult {
    data class Success(val preview: LetterboxdParsePreview) : LetterboxdParseResult
    data class Failure(val reason: LetterboxdErrorReason) : LetterboxdParseResult
}

data class LetterboxdImportSummary(
    val importedItems: Int,
    val updatedItems: Int,
    val importedDiaryEntries: Int,
)

class LetterboxdCsvImporter(
    private val mediaItemDao: MediaItemDao,
    private val diaryEntryDao: DiaryEntryDao,
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val inTransaction: suspend (suspend () -> Unit) -> Unit = { it() },
) {

    fun parse(csvText: String, fileNameHint: String? = null): LetterboxdParseResult {
        val cleaned = csvText.removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            return LetterboxdParseResult.Failure(LetterboxdErrorReason.EMPTY_INPUT)
        }

        val table = parseCsvTable(cleaned)
        if (table.size < 2) {
            return LetterboxdParseResult.Failure(LetterboxdErrorReason.MISSING_COLUMNS)
        }

        val headerIndex = LinkedHashMap<String, Int>()
        table.first().forEachIndexed { idx, col ->
            val key = col.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty() && key !in headerIndex) {
                headerIndex[key] = idx
            }
        }

        val nameIdx = headerIndex["name"]
            ?: return LetterboxdParseResult.Failure(LetterboxdErrorReason.MISSING_COLUMNS)
        val yearIdx = headerIndex["year"]
        val dateIdx = headerIndex["date"]
        val watchedDateIdx = headerIndex["watched date"]
        val uriIdx = headerIndex["letterboxd uri"]
        val ratingIdx = headerIndex["rating"]
        val rewatchIdx = headerIndex["rewatch"]
        val tagsIdx = headerIndex["tags"]
        val reviewIdx = headerIndex["review"]

        val detectedKind = when {
            watchedDateIdx != null || rewatchIdx != null || reviewIdx != null -> LetterboxdCsvKind.DIARY
            ratingIdx != null -> LetterboxdCsvKind.RATINGS
            fileNameHint?.contains("watchlist", ignoreCase = true) == true -> LetterboxdCsvKind.WATCHLIST
            else -> LetterboxdCsvKind.WATCHED
        }

        val rows = mutableListOf<LetterboxdRow>()
        var skipped = 0

        for (i in 1 until table.size) {
            val row = table[i]
            if (row.all { it.isBlank() }) continue

            val title = row.getOrNull(nameIdx)?.trim().orEmpty()
            if (title.isEmpty()) {
                skipped++
                continue
            }

            val year = yearIdx?.let { row.getOrNull(it)?.trim()?.toIntOrNull()?.takeIf { y -> y in 1880..2100 } }
            val uri = uriIdx?.let { row.getOrNull(it)?.trim()?.takeIf { u -> u.isNotEmpty() } }
            val rating = ratingIdx
                ?.let { row.getOrNull(it)?.trim()?.toFloatOrNull() }
                ?.let { LibraryRepository.snapHalfStar(it) }
            val watchedDateStr = watchedDateIdx?.let { row.getOrNull(it)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                ?: dateIdx?.let { row.getOrNull(it)?.trim()?.takeIf { s -> s.isNotEmpty() } }
            val watchedDay = watchedDateStr?.let { parseIsoDateEpochDay(it) }
            val isRewatch = rewatchIdx?.let { row.getOrNull(it)?.trim().equals("yes", ignoreCase = true) } ?: false
            val tags = tagsIdx?.let {
                row.getOrNull(it)
                    ?.split(',')
                    ?.map { tag -> tag.trim() }
                    ?.filter { tag -> tag.isNotEmpty() }
                    ?.distinct()
            }.orEmpty()
            val review = reviewIdx?.let { row.getOrNull(it)?.trim()?.takeIf { r -> r.isNotEmpty() } }

            rows.add(
                LetterboxdRow(
                    title = title,
                    year = year,
                    letterboxdUri = uri,
                    rating = rating,
                    watchedDateEpochDay = watchedDay,
                    isRewatch = isRewatch,
                    tags = tags,
                    review = review,
                ),
            )
        }

        if (rows.isEmpty()) {
            return LetterboxdParseResult.Failure(LetterboxdErrorReason.NO_VALID_ROWS)
        }

        return LetterboxdParseResult.Success(
            LetterboxdParsePreview(
                detectedKind = detectedKind,
                rows = rows,
                skippedRows = skipped,
            ),
        )
    }

    suspend fun importRows(
        rows: List<LetterboxdRow>,
        targetStatus: WatchStatus = WatchStatus.WATCHED,
    ): LetterboxdImportSummary {
        var importedItems = 0
        var updatedItems = 0
        var importedDiaryEntries = 0

        inTransaction {
            val existingItems = mediaItemDao.getAll().map { it.toDomain() }
            val byId = existingItems.associateBy { it.id }.toMutableMap()
            val byTitleYear = existingItems.associateBy { titleYearKey(it.title, it.year) }.toMutableMap()
            val existingDiaryKeys = diaryEntryDao.getAll()
                .map { Triple(it.mediaId, it.watchedDateEpochDay, it.note.orEmpty()) }
                .toHashSet()

            for (row in rows) {
                val now = nowMillis()
                val canonicalId = buildCanonicalId(row)
                val matched = byId[canonicalId] ?: byTitleYear[titleYearKey(row.title, row.year)]

                val effectiveStatus = when {
                    matched != null && matched.watchStatus == WatchStatus.WATCHED -> WatchStatus.WATCHED
                    row.rating != null || row.review != null -> WatchStatus.WATCHED
                    else -> targetStatus
                }

                val savedItem: MediaItem
                if (matched == null) {
                    savedItem = MediaItem(
                        id = canonicalId,
                        mediaType = MediaType.MOVIE,
                        title = row.title,
                        year = row.year,
                        metadataProvider = MediaItem.PROVIDER_LETTERBOXD,
                        metadataLanguage = "en",
                        watchStatus = effectiveStatus,
                        personalRating = row.rating,
                        reviewText = row.review,
                        watchedDateEpochDay = if (effectiveStatus == WatchStatus.WATCHED) row.watchedDateEpochDay else null,
                        addedAtEpochMillis = now,
                        updatedAtEpochMillis = now,
                    )
                    mediaItemDao.upsert(savedItem.toEntity())
                    byId[savedItem.id] = savedItem
                    byTitleYear[titleYearKey(savedItem.title, savedItem.year)] = savedItem
                    importedItems++
                } else {
                    val latestWatchedDay = listOfNotNull(
                        matched.watchedDateEpochDay,
                        if (effectiveStatus == WatchStatus.WATCHED) row.watchedDateEpochDay else null,
                    ).maxOrNull()
                    savedItem = matched.copy(
                        watchStatus = effectiveStatus,
                        personalRating = row.rating ?: matched.personalRating,
                        reviewText = row.review ?: matched.reviewText,
                        watchedDateEpochDay = latestWatchedDay,
                        updatedAtEpochMillis = now,
                    )
                    mediaItemDao.upsert(savedItem.toEntity())
                    byId[savedItem.id] = savedItem
                    byTitleYear[titleYearKey(savedItem.title, savedItem.year)] = savedItem
                    updatedItems++
                }

                val watchedDay = row.watchedDateEpochDay
                val shouldAddDiary = effectiveStatus == WatchStatus.WATCHED &&
                    watchedDay != null &&
                    (targetStatus == WatchStatus.WATCHED || row.rating != null || row.review != null || row.tags.isNotEmpty())
                if (shouldAddDiary && watchedDay != null) {
                    val key = Triple(savedItem.id, watchedDay, row.review.orEmpty())
                    if (key !in existingDiaryKeys) {
                        diaryEntryDao.insert(
                            DiaryEntryEntity(
                                mediaId = savedItem.id,
                                watchedDateEpochDay = watchedDay,
                                rating = row.rating,
                                isRewatch = row.isRewatch,
                                isLiked = false,
                                note = row.review,
                                tagsJson = encodeStringList(row.tags),
                                createdAtEpochMillis = now,
                            ),
                        )
                        existingDiaryKeys.add(key)
                        importedDiaryEntries++
                    }
                }
            }
        }

        return LetterboxdImportSummary(
            importedItems = importedItems,
            updatedItems = updatedItems,
            importedDiaryEntries = importedDiaryEntries,
        )
    }

    companion object {
        private val slugRegex = Regex("[^a-z0-9]+")

        internal fun parseCsvTable(input: String): List<List<String>> {
            val rows = mutableListOf<List<String>>()
            var currentRow = mutableListOf<String>()
            val field = StringBuilder()
            var inQuotes = false
            var i = 0
            val length = input.length

            while (i < length) {
                val ch = input[i]
                if (inQuotes) {
                    if (ch == '"') {
                        if (i + 1 < length && input[i + 1] == '"') {
                            field.append('"')
                            i += 2
                            continue
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(ch)
                    }
                } else {
                    when (ch) {
                        '"' -> inQuotes = true
                        ',' -> {
                            currentRow.add(field.toString())
                            field.setLength(0)
                        }
                        '\r' -> {
                            if (i + 1 < length && input[i + 1] == '\n') i++
                            currentRow.add(field.toString())
                            field.setLength(0)
                            rows.add(currentRow)
                            currentRow = mutableListOf()
                        }
                        '\n' -> {
                            currentRow.add(field.toString())
                            field.setLength(0)
                            rows.add(currentRow)
                            currentRow = mutableListOf()
                        }
                        else -> field.append(ch)
                    }
                }
                i++
            }

            if (field.isNotEmpty() || currentRow.isNotEmpty()) {
                currentRow.add(field.toString())
                rows.add(currentRow)
            }
            return rows
        }

        private fun parseIsoDateEpochDay(raw: String): Long? =
            runCatching { LocalDate.parse(raw.take(10)).toEpochDay() }.getOrNull()

        private fun titleYearKey(title: String, year: Int?): String =
            "${title.trim().lowercase(Locale.ROOT)}|${year ?: 0}"

        private fun buildCanonicalId(row: LetterboxdRow): String {
            val uriSlug = row.letterboxdUri
                ?.trimEnd('/')
                ?.substringAfterLast('/')
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            if (uriSlug != null) {
                return "lb:$uriSlug"
            }
            val titleSlug = row.title.lowercase(Locale.ROOT)
                .replace(slugRegex, "-")
                .trim('-')
                .ifEmpty { "film" }
            return "lb:$titleSlug:${row.year ?: 0}"
        }
    }
}
