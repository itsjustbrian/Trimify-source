package app.web.trimifymusic.billingrepo.localdb

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.web.trimifymusic.BaseDao

@Dao
abstract class EntitlementDao : BaseDao<Entitlement> {

    @Query("SELECT * FROM entitlement WHERE sku = :sku LIMIT 1")
    abstract fun get(sku: String): LiveData<Entitlement?>

    @Query("DELETE FROM entitlement")
    abstract fun deleteAll()
}