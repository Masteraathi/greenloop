package com.greenloop.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greenloop.data.model.ConsentDto
import com.greenloop.data.model.ProfileUpsertRequest
import com.greenloop.data.repository.GreenLoopRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val isLoggedIn: Boolean = false,
    val hasProfile: Boolean = false,
    val consent: ConsentDto = ConsentDto(),
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val repo: GreenLoopRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun login(identifier: String, password: String, onSuccess: (Boolean) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            runCatching { repo.login(identifier, password) }
                .onSuccess { auth ->
                    _state.value = _state.value.copy(
                        loading = false,
                        isLoggedIn = true,
                        hasProfile = auth.has_profile,
                    )
                    onSuccess(auth.has_profile)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(loading = false, error = e.message)
                }
        }
    }

    fun register(identifier: String, password: String, fullName: String?, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            runCatching { repo.register(identifier, password, fullName) }
                .onSuccess {
                    _state.value = _state.value.copy(loading = false, isLoggedIn = true)
                    onSuccess()
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(loading = false, error = e.message)
                }
        }
    }

    fun saveConsent(proofOptIn: Boolean, publicOptIn: Boolean, leaderboardOptIn: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            val dto = ConsentDto(proofOptIn, publicOptIn, leaderboardOptIn)
            runCatching { repo.updateConsent(dto) }
                .onSuccess { saved ->
                    _state.value = _state.value.copy(loading = false, consent = saved)
                    onDone()
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(loading = false, error = e.message)
                }
        }
    }

    fun setupProfile(handle: String, displayName: String, visibility: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            runCatching {
                repo.upsertMyProfile(ProfileUpsertRequest(handle = handle, display_name = displayName, visibility = visibility))
            }.onSuccess {
                _state.value = _state.value.copy(loading = false, hasProfile = true)
                onDone()
            }.onFailure { e ->
                _state.value = _state.value.copy(loading = false, error = e.message)
            }
        }
    }
}
