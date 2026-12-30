package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        GroupEntity::class,
        GoalEntity::class,
        TaskEntity::class,
        HabitEntity::class,
        ReviewEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PtaskDatabase : RoomDatabase() {
    abstract fun groupDao(): GroupDao
    abstract fun goalDao(): GoalDao
    abstract fun taskDao(): TaskDao
    abstract fun habitDao(): HabitDao
    abstract fun reviewDao(): ReviewDao

    companion object {
        @Volatile private var instance: PtaskDatabase? = null

        fun get(context: Context): PtaskDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                PtaskDatabase::class.java,
                "ptask.db"
            ).fallbackToDestructiveMigration(dropAllTables = true).build().also { instance = it }
        }
    }
}
