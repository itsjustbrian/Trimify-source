package app.web.trimifymusic

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [PlaybackRange::class], version = 1, exportSchema = true)
abstract class TrimifyDatabase : RoomDatabase() {

    abstract fun playbackRangeDao(): PlaybackRangeDao

    companion object {
        @Volatile
        private var INSTANCE: TrimifyDatabase? = null

        fun getDatabase(context: Context): TrimifyDatabase {
            synchronized(this) {
                var instance = INSTANCE
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.applicationContext,
                            TrimifyDatabase::class.java,
                            "trimify_database"
                    ).build()
                    INSTANCE = instance
                }
                return instance
            }
        }
    }
}