package app.web.trimifymusic.billingrepo

import android.app.Activity
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.map
import app.web.trimifymusic.billingrepo.localdb.EntitlementDao
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.SkuDetails
import javax.inject.Inject
import app.web.trimifymusic.billingrepo.localdb.CachedSkuDetails
import app.web.trimifymusic.billingrepo.localdb.SkuDetailsDao
import dagger.hilt.InstallIn
import dagger.hilt.android.scopes.ActivityRetainedScoped
import dagger.hilt.android.scopes.ActivityScoped
import kotlinx.coroutines.*

@ActivityScoped
class PremiumRepository @Inject constructor(
        private val billingManager: BillingManager,
        entitlementDao: EntitlementDao,
        private val skuDetailsDao: SkuDetailsDao,
        private val lifecycleOwner: LifecycleOwner? = null,
        private val activity: Activity? = null
) : DefaultLifecycleObserver {

    init {
        lifecycleOwner?.lifecycle?.addObserver(this)

        if (lifecycleOwner != null)
            billingManager.getConnectionStatus().observe(lifecycleOwner) { connected ->
                if (connected) lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    billingManager.querySkuDetails(arrayListOf(PREMIUM_SKU), BillingClient.SkuType.INAPP)?.forEach {
                        if (it.sku == PREMIUM_SKU) skuDetailsDao.upsert(it)
                    }
                }
            }
    }

    override fun onCreate(owner: LifecycleOwner) {
        super.onCreate(owner)
        owner.lifecycleScope.launch {
            billingManager.queryPurchases(BillingClient.SkuType.INAPP)
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        super.onResume(owner)
        owner.lifecycleScope.launch {
            billingManager.queryPurchases(BillingClient.SkuType.INAPP)
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        super.onDestroy(owner)
        billingManager.stop()
    }

    val isPremium: LiveData<Boolean> = entitlementDao.get(PREMIUM_SKU).map { it != null }
    val skuDetails = skuDetailsDao.get(PREMIUM_SKU)

    suspend fun purchase() {
        if (activity == null) throw Error("Purchase must be called from an Activity context")
        skuDetails.value?.let { billingManager.purchase(it, activity) }
    }
}