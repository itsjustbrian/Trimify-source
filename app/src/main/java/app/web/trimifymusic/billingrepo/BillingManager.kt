package app.web.trimifymusic.billingrepo

import android.app.Activity
import android.content.Context
import androidx.lifecycle.*
import app.web.trimifymusic.BuildConfig
import app.web.trimifymusic.billingrepo.localdb.Entitlement
import app.web.trimifymusic.billingrepo.localdb.EntitlementDao
import com.android.billingclient.api.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

const val PREMIUM_SKU = "premium"

@Singleton
class BillingManager @Inject constructor(
        @ApplicationContext private val context: Context,
        private val entitlementsDao: EntitlementDao
) {

    private lateinit var billingClient: BillingClient
    val purchasePending = MutableLiveData<Boolean>()
    private val isConnected = MutableLiveData(false)
    fun getConnectionStatus() : LiveData<Boolean> = isConnected.distinctUntilChanged()
    var started = false
        private set

    suspend fun querySkuDetails(skuList: ArrayList<String>, skuType: String) : List<SkuDetails>? {
        val params = SkuDetailsParams.newBuilder().setSkusList(skuList).setType(skuType).build()
        return runBillingTask { querySkuDetailsAsync(params) }
    }

    private suspend fun querySkuDetailsAsync(params: SkuDetailsParams) = suspendCoroutine<List<SkuDetails>?> {
        billingClient.querySkuDetailsAsync(params) { billingResult, skuDetails ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) Timber.d(billingResult.debugMessage)
            it.resume(skuDetails)
        }
    }

    suspend fun purchase(skuDetails: SkuDetails, activity: Activity) : Int {
        val flowParams = BillingFlowParams.newBuilder()
                .setSkuDetails(skuDetails)
                .build()
        return runBillingTask { billingClient.launchBillingFlow(activity, flowParams).responseCode } ?:
            BillingClient.BillingResponseCode.SERVICE_TIMEOUT
    }

    suspend fun queryPurchases(skuType: String = BillingClient.SkuType.INAPP) {
        val queryResult = runBillingTask { billingClient.queryPurchases(skuType) }
        if (queryResult?.responseCode == BillingClient.BillingResponseCode.OK) {
            processPurchases(queryResult.purchasesList)
        }
    }

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                processPurchases(purchases)
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                CoroutineScope(Dispatchers.Main).launch { queryPurchases() }
            }
            else -> Timber.d(billingResult.debugMessage)
        }
    }

    private val connectionListener = object: BillingClientStateListener {
        private val retryDelayMs = 1000L
        private val scope = CoroutineScope(Dispatchers.Main)

        override fun onBillingSetupFinished(billingResult: BillingResult) {
            isConnected.value = billingResult.responseCode == BillingClient.BillingResponseCode.OK
        }

        override fun onBillingServiceDisconnected() {
            isConnected.value = false
            scope.launch {
                delay(retryDelayMs)
                connect()
            }
        }
    }

    fun start() {
        if (started) return
        started = true
        billingClient = BillingClient.newBuilder(context)
                .setListener(purchasesUpdatedListener)
                .enablePendingPurchases()
                .build()
        connect()
    }

    fun stop() {
        if (started) {
            billingClient.endConnection()
            started = false
        }
    }

    private fun connect() {
        if (started && !billingClient.isReady) {
            billingClient.startConnection(connectionListener)
        }
    }

    // Waits until the billing client is connected or the timeout expires
    private suspend fun <T> runBillingTask(timeoutMs: Long = 4000, task: suspend () -> T) : T? = withContext(Dispatchers.Main) { suspendCancellableCoroutine {
        var job: Job? = null
        val scope = CoroutineScope(Dispatchers.Main)
        val observer = object : Observer<Boolean> {
            override fun onChanged(connected: Boolean?) {
                Timber.d("$connected")
                if (connected == true) {
                    job?.cancel()
                    isConnected.removeObserver(this)
                    scope.launch(Dispatchers.IO) {
                        if (it.isActive) it.resume(task())
                    }
                }
            }
        }
        if (!started) start() else connect()
        isConnected.observeForever(observer)
        job = scope.launch {
            delay(timeoutMs)
            isConnected.removeObserver(observer)
            if (it.isActive) it.resume(null)
        }
    }}

    private fun processPurchases(purchases: List<Purchase>?) = CoroutineScope(Dispatchers.IO).launch {
        if (!purchases.isNullOrEmpty()) {
            for (purchase in purchases) {
                processPurchase(purchase)
            }
        } else if (!BuildConfig.DEBUG) entitlementsDao.deleteAll()
    }

    private suspend fun processPurchase(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                isSignatureValid(purchase) &&
                acknowledgePurchase(purchase)) {
            entitlementsDao.upsert(Entitlement(purchase.sku, purchase.purchaseToken))
            withContext(Dispatchers.Main) { purchasePending.value = false }
        } else if (BuildConfig.DEBUG) entitlementsDao.delete(Entitlement(purchase.sku))

        if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
            withContext(Dispatchers.Main) { purchasePending.value = true }
        }
    }

    private fun isSignatureValid(purchase: Purchase): Boolean {
        return Security.verifyPurchase(Security.stringTransform(Security.BASE_64_ENCODED_PUBLIC_KEY, 0x99d), purchase.originalJson, purchase.signature)
    }

    private suspend fun acknowledgePurchase(purchase: Purchase) : Boolean {
        if (purchase.isAcknowledged) return true
        val acknowledgePurchaseParams = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken)
        val acknowledgeResponse = runBillingTask { billingClient.acknowledgePurchase(acknowledgePurchaseParams.build()) }
        return acknowledgeResponse?.responseCode == BillingClient.BillingResponseCode.OK
    }
}