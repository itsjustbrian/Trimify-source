package app.web.trimifymusic.billingrepo.localdb

import androidx.lifecycle.LiveData
import androidx.lifecycle.map
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.web.trimifymusic.BaseDao
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.SkuDetails

@Dao
abstract class SkuDetailsDao : BaseDao<CachedSkuDetails> {

    @Query("SELECT * FROM sku_table WHERE sku = :sku LIMIT 1")
    abstract fun getCached(sku: String): LiveData<CachedSkuDetails?>

    fun get(sku: String): LiveData<SkuDetails?> = getCached(sku).map { it?.data }

    fun upsert(skuDetails: SkuDetails) {
        upsert(CachedSkuDetails(skuDetails))
    }
}