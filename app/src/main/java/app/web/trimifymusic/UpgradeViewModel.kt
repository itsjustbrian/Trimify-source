package app.web.trimifymusic

import androidx.hilt.lifecycle.ViewModelInject
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.map
import androidx.lifecycle.viewModelScope
import app.web.trimifymusic.billingrepo.PremiumRepository
import com.android.billingclient.api.SkuDetails
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

class UpgradeViewModel @ViewModelInject constructor(
        private val premiumRepository: PremiumRepository
) : ViewModel() {

    val premiumStatus = premiumRepository.isPremium
    val premiumDetails = premiumRepository.skuDetails
    val purchasePending = premiumRepository.purchasePending

    fun onUpgradeClicked() = viewModelScope.launch {
        premiumRepository.purchase()
    }
}