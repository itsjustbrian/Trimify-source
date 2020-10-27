package com.trimifydev.trimify

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PlaybackRange::class], version = 2, exportSchema = false)
abstract class TrimifyDatabase : RoomDatabase() {

    abstract fun playbackRangeDao(): PlaybackRangeDao

    companion object {
        @Volatile
        private var INSTANCE: TrimifyDatabase? = null

        fun getDatabase(context: Context): TrimifyDatabase {
            val tempInstance = INSTANCE
            if (tempInstance != null) {
                return tempInstance
            }
            synchronized(this) {
                val instance = Room.databaseBuilder(
                        context.applicationContext,
                        TrimifyDatabase::class.java,
                        "app_database"
                ).build()
                INSTANCE = instance
                return instance
            }
        }
    }
}