package app.web.trimifymusic

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Trim::class], version = 1, exportSchema = true)
abstract class TrimifyDatabase : RoomDatabase() {

    abstract fun trimDao(): TrimDao

    companion object {
        @Volatile
        private var INSTANCE: TrimifyDatabase? = null
        private const val DATABASE_NAME = "trimify_database"

        fun getDatabase(context: Context): TrimifyDatabase =
                INSTANCE ?: synchronized(this) {
                    INSTANCE ?: buildDatabase(context.applicationContext).also {
                        INSTANCE = it
                    }
                }

        private fun buildDatabase(appContext: Context): TrimifyDatabase {
            return Room.databaseBuilder(appContext, TrimifyDatabase::class.java, DATABASE_NAME).build()
        }
    }
}