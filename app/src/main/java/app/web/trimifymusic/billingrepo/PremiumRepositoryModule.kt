package app.web.trimifymusic.billingrepo

import androidx.lifecycle.LifecycleOwner
import app.web.trimifymusic.billingrepo.localdb.EntitlementDao
import app.web.trimifymusic.billingrepo.localdb.SkuDetailsDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ServiceComponent
import dagger.hilt.android.scopes.ServiceScoped


@Module
@InstallIn(ServiceComponent::class)
object ServicePremiumRepositoryModule {

    @Provides
    @ServiceScoped
    fun providePremiumRepository(billingManager: BillingManager,
                                 entitlementDao: EntitlementDao,
                                 skuDetailsDao: SkuDetailsDao) : PremiumRepository {
        return PremiumRepository(billingManager, entitlementDao, skuDetailsDao)
    }
}