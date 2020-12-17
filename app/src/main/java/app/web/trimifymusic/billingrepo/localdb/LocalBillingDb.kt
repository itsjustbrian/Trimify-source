package app.web.trimifymusic.billingrepo.localdb

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import app.web.trimifymusic.BuildConfig
import app.web.trimifymusic.billingrepo.PREMIUM_SKU
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
        entities = [
            CachedSkuDetails::class,
            CachedPurchase::class,
            Entitlement::class
        ],
        version = 1,
        exportSchema = false
)
@TypeConverters(PurchaseTypeConverter::class)
abstract class LocalBillingDb : RoomDatabase() {
    abstract fun purchaseDao(): PurchaseDao
    abstract fun entitlementsDao(): EntitlementDao
    abstract fun skuDetailsDao(): SkuDetailsDao

    companion object {
        @Volatile
        private var INSTANCE: LocalBillingDb? = null

        private const val DATABASE_NAME = "purchase_db"

        fun getDatabase(context: Context): LocalBillingDb =
                INSTANCE ?: synchronized(this) {
                    INSTANCE ?: buildDatabase(context.applicationContext).also {
                        if (BuildConfig.DEBUG) prepopulate(it)
                        INSTANCE = it
                    }
                }

        private fun buildDatabase(appContext: Context): LocalBillingDb  {
            return Room.databaseBuilder(appContext, LocalBillingDb::class.java, DATABASE_NAME)
                    //.fallbackToDestructiveMigration() // Data is cache, so it is OK to delete
                    .build()
        }

        private fun prepopulate(db: LocalBillingDb) = CoroutineScope(Dispatchers.IO).launch {
            //db.entitlementsDao().upsert(Entitlement(PREMIUM_SKU))
            //db.entitlementsDao().delete(Entitlement(PREMIUM_SKU))
        }
    }
}
