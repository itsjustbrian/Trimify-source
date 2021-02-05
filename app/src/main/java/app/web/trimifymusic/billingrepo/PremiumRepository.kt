package app.web.trimifymusic.billingrepo

import android.app.Activity
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.distinctUntilChanged
import androidx.lifecycle.map
import app.web.trimifymusic.billingrepo.localdb.EntitlementDao
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.SkuDetails
import javax.inject.Inject
import app.web.trimifymusic.billingrepo.localdb.SkuDetailsDao
import kotlinx.coroutines.*
import javax.inject.Singleton

@Singleton
class PremiumRepository @Inject constructor(
        private val billingManager: BillingManager,
        entitlementDao: EntitlementDao,
        private val skuDetailsDao: SkuDetailsDao,
) {

    init {
        val lifecycleOwner = ProcessLifecycleOwner.get()
        billingManager.getConnectionStatus().observe(lifecycleOwner) { connected ->
            if (connected) lifecycleOwner.lifecycleScope.launch {
                getPremiumSku()
            }
        }
    }

    private suspend fun getPremiumSku() : SkuDetails? = withContext(Dispatchers.IO) {
        billingManager.querySkuDetails(arrayListOf(PREMIUM_SKU), BillingClient.SkuType.INAPP)?.forEach {
            if (it.sku == PREMIUM_SKU) {
                skuDetailsDao.upsert(it)
                return@withContext it
            }
        }
        return@withContext null
    }

    val isPremium = entitlementDao.get(PREMIUM_SKU).map { it != null }
    val skuDetails = skuDetailsDao.get(PREMIUM_SKU)
    val purchasePending = billingManager.purchasePending.distinctUntilChanged()

    suspend fun purchase(activity: Activity) {
        var premiumSku = skuDetails.value
        if (premiumSku == null) premiumSku = getPremiumSku()
        premiumSku?.let { billingManager.purchase(it, activity) }
    }
}