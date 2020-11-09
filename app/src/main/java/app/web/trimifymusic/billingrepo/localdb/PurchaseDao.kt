package app.web.trimifymusic.billingrepo.localdb

import androidx.lifecycle.LiveData
import androidx.lifecycle.map
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import app.web.trimifymusic.BaseDao
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.SkuDetails

@Dao
abstract class PurchaseDao : BaseDao<CachedPurchase> {

    @Query("SELECT * FROM purchase_table WHERE purchase_token = :token LIMIT 1")
    abstract fun getCached(token : String): LiveData<CachedPurchase?>

    fun get(token: String): LiveData<Purchase?> = getCached(token).map { it?.data }

    fun upsert(purchase: Purchase) {
        upsert(CachedPurchase(purchase))
    }
}