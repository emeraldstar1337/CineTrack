package io.github.cinetrack.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MediaItemEntity::class,
        DiaryEntryEntity::class,
        CustomListEntity::class,
        CustomListItemEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class CineTrackDatabase : RoomDatabase() {
    abstract fun mediaItemDao(): MediaItemDao
    abstract fun diaryEntryDao(): DiaryEntryDao
    abstract fun customListDao(): CustomListDao

    companion object {
        private const val DATABASE_NAME = "cinetrack.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN kinopoiskId INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_items_kinopoiskId ON media_items (kinopoiskId)")
                db.execSQL("ALTER TABLE media_items ADD COLUMN watchedEpisodesJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE diary_entries ADD COLUMN tagsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_lists (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT,
                        isRanked INTEGER NOT NULL DEFAULT 0,
                        createdAtEpochMillis INTEGER NOT NULL,
                        updatedAtEpochMillis INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_list_items (
                        listId INTEGER NOT NULL,
                        mediaId TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        addedAtEpochMillis INTEGER NOT NULL,
                        PRIMARY KEY(listId, mediaId),
                        FOREIGN KEY(listId) REFERENCES custom_lists(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(mediaId) REFERENCES media_items(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_custom_list_items_listId ON custom_list_items (listId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_custom_list_items_mediaId ON custom_list_items (mediaId)")
            }
        }

        fun create(context: Context): CineTrackDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CineTrackDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
