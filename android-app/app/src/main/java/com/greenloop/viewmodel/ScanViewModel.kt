package com.greenloop.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greenloop.data.local.CachedProductEntity
import com.greenloop.data.model.CreateEventRequest
import com.greenloop.data.model.EventDto
import com.greenloop.data.model.ProductDto
import com.greenloop.data.repository.GreenLoopRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ScanUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val recentProducts: List<CachedProductEntity> = emptyList(),
    val scannedProduct: ProductDto? = null,
    val createdEvent: EventDto? = null,
)

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val repo: GreenLoopRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ScanUiState())
    val state: StateFlow<ScanUiState> = _state.asStateFlow()

    init {
        refreshRecent()
    }

    fun refreshRecent() {
        viewModelScope.launch {
            runCatching { repo.getRecentCachedProducts() }
                .onSuccess { list -> _state.value = _state.value.copy(recentProducts = list) }
        }
    }

    fun lookupQr(code: String, onFound: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            runCatching { repo.scanQrCode(code.trim()) }
                .onSuccess { prod ->
                    _state.value = _state.value.copy(loading = false, scannedProduct = prod)
                    refreshRecent()
                    onFound()
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(loading = false, error = e.message)
                }
        }
    }

    fun logAction(actionType: String, selfReportedOnly: Boolean, onCreated: (EventDto) -> Unit) {
        val product = _state.value.scannedProduct ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            runCatching {
                repo.createEvent(
                    CreateEventRequest(
                        product_id = product.id,
                        action_type = actionType,
                        self_reported_only = selfReportedOnly,
                    )
                )
            }.onSuccess { ev ->
                _state.value = _state.value.copy(loading = false, createdEvent = ev)
                onCreated(ev)
            }.onFailure { e ->
                _state.value = _state.value.copy(loading = false, error = e.message)
            }
        }
    }
}
