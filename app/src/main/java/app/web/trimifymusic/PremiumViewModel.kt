package app.web.trimifymusic

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.trimifymusic.billingrepo.PremiumRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PremiumViewModel @Inject constructor(
        private val premiumRepository: PremiumRepository
) : ViewModel() {

    val premiumStatus = premiumRepository.isPremium
    val premiumDetails = premiumRepository.skuDetails
    val purchasePending = premiumRepository.purchasePending

    fun onPurchaseClicked(activity: Activity) = viewModelScope.launch {
        premiumRepository.purchase(activity)
    }
}