package app.web.trimifymusic

import androidx.room.*

@Dao
interface BaseDao<T> {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insert(entity: T): Long

    @Update(onConflict = OnConflictStrategy.REPLACE)
    fun update(entity: T)

    @Transaction
    fun upsert(entity: T) {
        val id = insert(entity)
        if (id == -1L) {
            update(entity)
        }
    }

    @Delete
    suspend fun delete(entity: T)
}