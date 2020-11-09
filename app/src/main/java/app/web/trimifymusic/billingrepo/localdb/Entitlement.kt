package app.web.trimifymusic.billingrepo.localdb

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class Entitlement(@ColumnInfo(name = "sku") @PrimaryKey val sku: String,
                       @ColumnInfo(name = "purchase_token") val purchaseToken: String? = null)

