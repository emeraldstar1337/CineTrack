package io.github.cinetrack.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaItemDao {

    @Query("SELECT * FROM media_items ORDER BY updatedAtEpochMillis DESC")
    fun observeAll(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items ORDER BY updatedAtEpochMillis DESC")
    suspend fun getAll(): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<MediaItemEntity?>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE tmdbId = :tmdbId AND mediaType = :mediaType LIMIT 1")
    suspend fun getByTmdbId(tmdbId: Int, mediaType: String): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE kinopoiskId = :kinopoiskId AND mediaType = :mediaType LIMIT 1")
    suspend fun getByKinopoiskId(kinopoiskId: Int, mediaType: String): MediaItemEntity?

    @Upsert
    suspend fun upsert(entity: MediaItemEntity)

    @Upsert
    suspend fun upsertAll(entities: List<MediaItemEntity>)

    @Query(
        """
        UPDATE media_items SET
            tmdbId = :tmdbId,
            kinopoiskId = :kinopoiskId,
            title = :title,
            originalTitle = :originalTitle,
            year = :year,
            overview = :overview,
            posterUrl = :posterUrl,
            backdropUrl = :backdropUrl,
            genresJson = :genresJson,
            castJson = :castJson,
            director = :director,
            runtimeMinutes = :runtimeMinutes,
            externalRating = :externalRating,
            totalSeasons = :totalSeasons,
            totalEpisodes = :totalEpisodes,
            seasonEpisodeCountsJson = :seasonEpisodeCountsJson,
            metadataProvider = :metadataProvider,
            metadataLanguage = :metadataLanguage
        WHERE id = :id
        """
    )
    suspend fun updateMetadataOnly(
        id: String,
        tmdbId: Int?,
        kinopoiskId: Int?,
        title: String,
        originalTitle: String?,
        year: Int?,
        overview: String?,
        posterUrl: String?,
        backdropUrl: String?,
        genresJson: String,
        castJson: String,
        director: String?,
        runtimeMinutes: Int?,
        externalRating: Double?,
        totalSeasons: Int,
        totalEpisodes: Int,
        seasonEpisodeCountsJson: String,
        metadataProvider: String,
        metadataLanguage: String,
    )

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM media_items")
    suspend fun deleteAll()
}

@Dao
interface DiaryEntryDao {

    @Query(
        """
        SELECT * FROM diary_entries
        WHERE mediaId = :mediaId
        ORDER BY watchedDateEpochDay DESC, createdAtEpochMillis DESC
        """
    )
    fun observeByMediaId(mediaId: String): Flow<List<DiaryEntryEntity>>

    @Query(
        """
        SELECT * FROM diary_entries
        WHERE mediaId = :mediaId
        ORDER BY watchedDateEpochDay DESC, createdAtEpochMillis DESC
        """
    )
    suspend fun getByMediaId(mediaId: String): List<DiaryEntryEntity>

    @Query("SELECT * FROM diary_entries ORDER BY watchedDateEpochDay DESC, createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<DiaryEntryEntity>>

    @Query("SELECT * FROM diary_entries ORDER BY watchedDateEpochDay DESC, createdAtEpochMillis DESC")
    suspend fun getAll(): List<DiaryEntryEntity>

    @Query("SELECT * FROM diary_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DiaryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DiaryEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<DiaryEntryEntity>)

    @Update
    suspend fun update(entity: DiaryEntryEntity)

    @Query("DELETE FROM diary_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM diary_entries")
    suspend fun deleteAll()
}

@Dao
interface CustomListDao {

    @Query("SELECT * FROM custom_lists ORDER BY updatedAtEpochMillis DESC, id DESC")
    fun observeAllLists(): Flow<List<CustomListEntity>>

    @Query("SELECT * FROM custom_lists ORDER BY updatedAtEpochMillis DESC, id DESC")
    suspend fun getAllLists(): List<CustomListEntity>

    @Query("SELECT * FROM custom_lists WHERE id = :listId LIMIT 1")
    fun observeListById(listId: Long): Flow<CustomListEntity?>

    @Query("SELECT * FROM custom_lists WHERE id = :listId LIMIT 1")
    suspend fun getListById(listId: Long): CustomListEntity?

    @Query("SELECT * FROM custom_list_items ORDER BY listId ASC, position ASC, addedAtEpochMillis ASC")
    fun observeAllListItems(): Flow<List<CustomListItemEntity>>

    @Query("SELECT * FROM custom_list_items ORDER BY listId ASC, position ASC, addedAtEpochMillis ASC")
    suspend fun getAllListItems(): List<CustomListItemEntity>

    @Query("SELECT * FROM custom_list_items WHERE listId = :listId ORDER BY position ASC, addedAtEpochMillis ASC")
    fun observeItemsForList(listId: Long): Flow<List<CustomListItemEntity>>

    @Query("SELECT * FROM custom_list_items WHERE listId = :listId ORDER BY position ASC, addedAtEpochMillis ASC")
    suspend fun getItemsForList(listId: Long): List<CustomListItemEntity>

    @Query("SELECT listId FROM custom_list_items WHERE mediaId = :mediaId")
    fun observeListIdsForMedia(mediaId: String): Flow<List<Long>>

    @Query("SELECT listId FROM custom_list_items WHERE mediaId = :mediaId")
    suspend fun getListIdsForMedia(mediaId: String): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(entity: CustomListEntity): Long

    @Update
    suspend fun updateList(entity: CustomListEntity)

    @Query("DELETE FROM custom_lists WHERE id = :listId")
    suspend fun deleteListById(listId: Long)

    @Upsert
    suspend fun upsertListItem(entity: CustomListItemEntity)

    @Upsert
    suspend fun upsertListItems(entities: List<CustomListItemEntity>)

    @Query("DELETE FROM custom_list_items WHERE listId = :listId AND mediaId = :mediaId")
    suspend fun deleteListItem(listId: Long, mediaId: String)

    @Query("DELETE FROM custom_list_items")
    suspend fun deleteAllListItems()

    @Query("DELETE FROM custom_lists")
    suspend fun deleteAllLists()
}
