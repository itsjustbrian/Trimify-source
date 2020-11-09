package app.web.trimifymusic.billingrepo.localdb

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ApplicationComponent
import dagger.hilt.android.qualifiers.ApplicationContext

@InstallIn(ApplicationComponent::class)
@Module
object BillingDatabaseModule {

    @Provides
    fun provideEntitlementDao(@ApplicationContext appContext: Context) : EntitlementDao {
        return LocalBillingDb.getDatabase(appContext).entitlementsDao()
    }

    @Provides
    fun providePuchaseDao(@ApplicationContext appContext: Context) : PurchaseDao {
        return LocalBillingDb.getDatabase(appContext).purchaseDao()
    }

    @Provides
    fun provideSkuDetailsDao(@ApplicationContext appContext: Context) : SkuDetailsDao {
        return LocalBillingDb.getDatabase(appContext).skuDetailsDao()
    }
}