package com.greenloop.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greenloop.data.model.*
import com.greenloop.data.repository.GreenLoopRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ImpactUiState(
    val loading: Boolean = false,
    val impact: ImpactSummaryDto = ImpactSummaryDto(),
    val rewards: RewardBalanceDto = RewardBalanceDto(),
    val offers: List<RewardOfferDto> = emptyList(),
    val redeemedCode: String? = null,
    val consent: ConsentDto = ConsentDto(),
    val visibility: String = "private",
    val notifications: List<NotificationDto> = emptyList(),
    val message: String? = null,
)

@HiltViewModel
class ImpactViewModel @Inject constructor(
    private val repo: GreenLoopRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ImpactUiState())
    val state: StateFlow<ImpactUiState> = _state.asStateFlow()

    fun refreshAll() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            val impact = runCatching { repo.getImpactSummary() }.getOrDefault(ImpactSummaryDto())
            val rewards = runCatching { repo.getRewardBalance() }.getOrDefault(RewardBalanceDto())
            val offers = runCatching { repo.getRewardOffers() }.getOrDefault(emptyList())
            val consent = runCatching { repo.getConsent() }.getOrDefault(ConsentDto())
            val profile = runCatching { repo.getMyProfile() }.getOrNull()
            val notifs = runCatching { repo.getNotifications() }.getOrDefault(emptyList())
            _state.value = _state.value.copy(
                loading = false,
                impact = impact,
                rewards = rewards,
                offers = offers,
                consent = consent,
                visibility = profile?.visibility ?: "private",
                notifications = notifs,
            )
        }
    }

    fun redeem(offerId: String) {
        viewModelScope.launch {
            runCatching { repo.redeemOffer(offerId) }
                .onSuccess { res ->
                    _state.value = _state.value.copy(
                        redeemedCode = res.discount_code,
                        message = "Redeemed ${res.offer_title}: ${res.discount_code}",
                    )
                    refreshAll()
                }
                .onFailure { e -> _state.value = _state.value.copy(message = e.message) }
        }
    }

    fun updatePrivacy(consent: ConsentDto) {
        viewModelScope.launch {
            runCatching { repo.updateConsent(consent) }
                .onSuccess { saved ->
                    _state.value = _state.value.copy(consent = saved, message = "Privacy settings saved.")
                }
        }
    }

    fun exportData() {
        viewModelScope.launch {
            runCatching { repo.exportMyData() }
                .onSuccess { _state.value = _state.value.copy(message = "Personal data export ready.") }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            runCatching { repo.deleteAccount() }
                .onSuccess { onDeleted() }
        }
    }
}
