package com.greenloop.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greenloop.camera.ExifStripper
import com.greenloop.data.model.ProofItemDto
import com.greenloop.data.repository.GreenLoopRepository
import com.greenloop.work.ProofUploadWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class ProofUiState(
    val loading: Boolean = false,
    val uploading: Boolean = false,
    val statusMessage: String? = null,
    val proofs: List<ProofItemDto> = emptyList(),
)

@HiltViewModel
class ProofViewModel @Inject constructor(
    private val repo: GreenLoopRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ProofUiState())
    val state: StateFlow<ProofUiState> = _state.asStateFlow()

    fun loadProofs() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            runCatching { repo.getMyProofs() }
                .onSuccess { list -> _state.value = _state.value.copy(loading = false, proofs = list) }
                .onFailure { e -> _state.value = _state.value.copy(loading = false, statusMessage = e.message) }
        }
    }

    fun stripAndUpload(context: Context, eventId: String, uri: Uri, onDone: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(uploading = true, statusMessage = null)
            val tempFile = File(context.cacheDir, "proof_${System.currentTimeMillis()}.jpg")
            runCatching {
                ExifStripper.copyAndStrip(context, uri, tempFile)
                repo.uploadProofFile(eventId, tempFile)
            }.onSuccess { res ->
                _state.value = _state.value.copy(
                    uploading = false,
                    statusMessage = "Status: ${res.status} (Tier ${res.verification_tier}, +${res.points_awarded} pts)",
                )
                loadProofs()
                onDone()
            }.onFailure {
                // Fall back to WorkManager retry queue when offline
                ProofUploadWorker.enqueue(context, eventId, tempFile.absolutePath)
                _state.value = _state.value.copy(
                    uploading = false,
                    statusMessage = "Queued for background upload with retry.",
                )
                onDone()
            }
        }
    }
}
