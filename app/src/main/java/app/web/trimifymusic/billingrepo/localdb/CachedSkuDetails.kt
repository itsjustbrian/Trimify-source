package app.web.trimifymusic.billingrepo.localdb

import androidx.room.*
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.SkuDetails

@Entity(tableName = "sku_table")
@TypeConverters(SkuTypeConverter::class)
data class CachedSkuDetails(var data: SkuDetails) {
    @PrimaryKey var sku = data.sku

    override fun equals(other: Any?): Boolean {
        return when (other) {
            is CachedSkuDetails -> data == other.data
            is SkuDetails -> data == other
            else -> false
        }
    }

    override fun hashCode(): Int {
        return data.hashCode()
    }
}

class SkuTypeConverter {
    @TypeConverter
    fun fromSkuDetails(skuDetails: SkuDetails): String = skuDetails.originalJson

    @TypeConverter
    fun toSkuDetails(originalJson: String): SkuDetails? = SkuDetails(originalJson)
}