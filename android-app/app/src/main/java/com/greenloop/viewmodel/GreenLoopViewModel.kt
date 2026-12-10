package com.greenloop.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.greenloop.camera.ExifStripper
import com.greenloop.camera.StrippedProofResult
import com.greenloop.data.FeedPagingSource
import com.greenloop.data.GreenLoopDataSnapshot
import com.greenloop.data.GreenLoopRepository
import com.greenloop.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class StartupAuthState {
    CHECKING,
    AUTHENTICATED,
    UNAUTHENTICATED
}

@HiltViewModel
class GreenLoopViewModel @Inject constructor(
    private val repo: GreenLoopRepository
) : ViewModel() {

    val state: StateFlow<GreenLoopDataSnapshot> = repo.state
    val isSupabaseConfigured: Boolean get() = repo.isSupabaseConfigured

    private val _selectedProduct = MutableStateFlow<Product?>(null)
    val selectedProduct: StateFlow<Product?> = _selectedProduct.asStateFlow()

    private val _selectedAction = MutableStateFlow(ActionType.REPAIR)
    val selectedAction: StateFlow<ActionType> = _selectedAction.asStateFlow()

    private val _preparedProof = MutableStateFlow<StrippedProofResult?>(null)
    val preparedProof: StateFlow<StrippedProofResult?> = _preparedProof.asStateFlow()

    private val _lastCreatedEvent = MutableStateFlow<ActionEvent?>(null)
    val lastCreatedEvent: StateFlow<ActionEvent?> = _lastCreatedEvent.asStateFlow()

    private val _diagnosisResult = MutableStateFlow<AiDiagnosisResult?>(null)
    val diagnosisResult: StateFlow<AiDiagnosisResult?> = _diagnosisResult.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _searchResults = MutableStateFlow<List<ConnectionUser>>(emptyList())
    val searchResults: StateFlow<List<ConnectionUser>> = _searchResults.asStateFlow()

    private val _sessionRestored = MutableStateFlow(false)
    val sessionRestored: StateFlow<Boolean> = _sessionRestored.asStateFlow()

    private val _startupAuthState = MutableStateFlow(StartupAuthState.CHECKING)
    val startupAuthState: StateFlow<StartupAuthState> = _startupAuthState.asStateFlow()

    private val _pageReloadKey = MutableStateFlow(0)
    val pageReloadKey: StateFlow<Int> = _pageReloadKey.asStateFlow()

    private val _welcomeBackMessage = MutableStateFlow<String?>(null)
    val welcomeBackMessage: StateFlow<String?> = _welcomeBackMessage.asStateFlow()

    val pagedFeed: Flow<PagingData<FeedPost>> = repo.state.flatMapLatest { snap ->
        Pager(PagingConfig(pageSize = 10, enablePlaceholders = false)) {
            FeedPagingSource { snap.posts }
        }.flow
    }.cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            val restored = repo.restoreSessionIfPresent()
            _sessionRestored.value = restored
            _startupAuthState.value = if (restored) StartupAuthState.AUTHENTICATED else StartupAuthState.UNAUTHENTICATED
        }
    }

    private fun resolvedUsername(fallbackEmail: String = ""): String {
        val prof = repo.state.value.profile
        return prof.displayName.ifBlank {
            prof.handle.ifBlank {
                fallbackEmail.substringBefore("@").ifBlank { "Member" }
            }
        }
    }

    fun dismissWelcomeBack() {
        _welcomeBackMessage.value = null
    }

    fun signIn(
        emailOrPhone: String,
        password: String,
        isSignUp: Boolean,
        onNewSignup: () -> Unit,
        onExistingLogin: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.signIn(emailOrPhone, password, isSignUp)
            _isBusy.value = false
            if (res.isSuccess) {
                _statusMessage.value = null
                _startupAuthState.value = StartupAuthState.AUTHENTICATED
                if (isSignUp) {
                    onNewSignup()
                } else {
                    repo.markOnboardingComplete()
                    _welcomeBackMessage.value = "Welcome back, ${resolvedUsername(emailOrPhone)}!"
                    onExistingLogin()
                }
            } else {
                _statusMessage.value = res.exceptionOrNull()?.message ?: "Sign-in failed"
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repo.markOnboardingComplete()
        }
    }

    fun saveConsent(proofStorage: Boolean, publicProfile: Boolean, brandStats: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.saveConsent(proofStorage, publicProfile, brandStats)
            onDone()
        }
    }

    fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        visibility: ProfileVisibility,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _statusMessage.value = null
            val res = repo.updateProfile(displayName, handle, bio, visibility)
            _isBusy.value = false
            if (res.isSuccess) {
                _statusMessage.value = null
                onDone()
            } else {
                _statusMessage.value = res.exceptionOrNull()?.message ?: "Could not save profile changes"
            }
        }
    }

    fun refreshAll() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            val startMs = System.currentTimeMillis()
            repo.refreshFromSupabase()
            val elapsed = System.currentTimeMillis() - startMs
            if (elapsed < 650L) {
                delay(650L - elapsed)
            }
            _statusMessage.value = null
            _pageReloadKey.value += 1
            _isRefreshing.value = false
        }
    }

    fun searchUsers(query: String) {
        viewModelScope.launch {
            _searchResults.value = repo.searchUsers(query)
        }
    }

    fun selectProductByCode(rawCode: String): Boolean {
        val prod = repo.lookupProductByCode(rawCode)
        return if (prod != null) {
            _selectedProduct.value = prod
            _statusMessage.value = null
            true
        } else {
            _statusMessage.value = "No product matched code '$rawCode'."
            false
        }
    }

    fun selectProduct(product: Product) {
        _selectedProduct.value = product
        _statusMessage.value = null
    }

    fun selectAction(action: ActionType) {
        _selectedAction.value = action
    }

    fun diagnoseProductIssue(product: Product, problemText: String, errorCode: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _statusMessage.value = null
            val res = repo.diagnoseIssue(product, problemText, errorCode)
            _isBusy.value = false
            res.fold(
                onSuccess = { _diagnosisResult.value = it },
                onFailure = { _statusMessage.value = it.message ?: "Diagnosis failed" }
            )
        }
    }

    fun clearDiagnosis() {
        _diagnosisResult.value = null
    }

    fun prepareProofFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _preparedProof.value = ExifStripper.stripAndHashFromUri(context, uri)
        }
    }

    fun simulateSampleProof(context: Context) {
        viewModelScope.launch {
            val sample = java.io.File(context.cacheDir, "sample_proof_${System.currentTimeMillis()}.jpg")
            sample.writeText("greenloop-exif-stripped-proof-${System.currentTimeMillis()}")
            val hash = ExifStripper.sha256Hex(sample.readBytes())
            _preparedProof.value = StrippedProofResult(sample, hash, exifStripped = true)
        }
    }

    fun submitProof(isBlurred: Boolean, tier: Int, onCreated: () -> Unit) {
        val product = _selectedProduct.value ?: state.value.products.firstOrNull()
        if (product == null) {
            _statusMessage.value = "Select a product first."
            return
        }
        val action = _selectedAction.value
        val proof = _preparedProof.value
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.submitActionEvent(
                product = product,
                actionType = action,
                tier = tier,
                proofFile = proof?.file,
                proofSha256 = proof?.sha256,
                isBlurred = isBlurred
            )
            _isBusy.value = false
            if (res.isSuccess) {
                _lastCreatedEvent.value = res.getOrThrow()
                _preparedProof.value = null
                _statusMessage.value = null
                onCreated()
            } else {
                _statusMessage.value = res.exceptionOrNull()?.message ?: "Could not submit action proof"
            }
        }
    }

    fun createPost(text: String, linkedEvent: ActionEvent?, onDone: () -> Unit) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repo.createPost(text.trim(), linkedEvent)
            onDone()
        }
    }

    fun toggleLike(postId: String) {
        viewModelScope.launch { repo.toggleLike(postId) }
    }

    fun toggleFollow(userId: String) {
        viewModelScope.launch { repo.toggleFollow(userId) }
    }

    fun toggleLeaderboardOptIn(optIn: Boolean) {
        viewModelScope.launch { repo.toggleLeaderboardOptIn(optIn) }
    }

    fun reportAndBlock(targetId: String, reason: String, alsoBlock: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.reportAndBlock(targetId, reason, alsoBlock)
            onDone()
        }
    }

    fun redeemOffer(offer: RewardOffer) {
        viewModelScope.launch {
            val res = repo.redeemOffer(offer)
            _statusMessage.value = res.fold(
                onSuccess = { code -> "Redeemed ${offer.title}! Voucher code: $code" },
                onFailure = { err -> err.message }
            )
        }
    }

    fun exportUserDataJson(): String = repo.exportUserDataJson()

    fun fetchServerExportJson(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val res = repo.exportUserDataJsonRemote()
            onResult(res.getOrElse { repo.exportUserDataJson() })
        }
    }

    fun signOut(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.signOut()
            _sessionRestored.value = false
            _startupAuthState.value = StartupAuthState.UNAUTHENTICATED
            _welcomeBackMessage.value = null
            _selectedProduct.value = null
            _preparedProof.value = null
            _lastCreatedEvent.value = null
            _diagnosisResult.value = null
            _searchResults.value = emptyList()
            _statusMessage.value = null
            onDone()
        }
    }

    fun deleteAccount(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.deleteAccount()
            _sessionRestored.value = false
            _startupAuthState.value = StartupAuthState.UNAUTHENTICATED
            _selectedProduct.value = null
            _preparedProof.value = null
            _lastCreatedEvent.value = null
            _diagnosisResult.value = null
            _searchResults.value = emptyList()
            _statusMessage.value = null
            onDone()
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }
}
