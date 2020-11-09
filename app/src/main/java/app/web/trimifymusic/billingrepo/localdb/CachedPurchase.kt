package app.web.trimifymusic.billingrepo.localdb

import androidx.room.*
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.Purchase

@Entity(tableName = "purchase_table")
@TypeConverters(PurchaseTypeConverter::class)
data class CachedPurchase(var data: Purchase) {

    @PrimaryKey
    @ColumnInfo(name = "purchase_token")
    var purchaseToken = data.purchaseToken

    override fun equals(other: Any?): Boolean {
        return when (other) {
            is CachedPurchase -> data == other.data
            is Purchase -> data == other
            else -> false
        }
    }

    override fun hashCode(): Int {
        return data.hashCode()
    }
}

class PurchaseTypeConverter {
    @TypeConverter
    fun fromPurchase(purchase: Purchase): String = purchase.originalJson + '|' + purchase.signature

    @TypeConverter
    fun toPurchase(data: String): Purchase = data.split('|').let {
        Purchase(it[0], it[1])
    }
}