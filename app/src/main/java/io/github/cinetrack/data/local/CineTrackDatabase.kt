package io.github.cinetrack.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MediaItemEntity::class, DiaryEntryEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class CineTrackDatabase : RoomDatabase() {
    abstract fun mediaItemDao(): MediaItemDao
    abstract fun diaryEntryDao(): DiaryEntryDao

    companion object {
        private const val DATABASE_NAME = "cinetrack.db"

        fun create(context: Context): CineTrackDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CineTrackDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
