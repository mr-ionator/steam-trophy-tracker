package io.github.mrionator.trophytracker.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [GameEntity::class, AchievementEntity::class, WalkthroughEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TrackerDatabase : RoomDatabase() {
    abstract fun dao(): TrackerDao

    companion object {
        fun create(context: Context): TrackerDatabase =
            Room.databaseBuilder(context, TrackerDatabase::class.java, "tracker.db")
                // Everything here can be re-downloaded from Steam, so a schema change may simply reset it
                // until real migrations are worth writing.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
