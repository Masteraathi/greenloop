package com.greenloop.ui.proof

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.greenloop.ui.components.GreenCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.components.StatusPill
import com.greenloop.ui.theme.MonoMetricStyle
import com.greenloop.ui.theme.SuccessGreen
import com.greenloop.viewmodel.ProofViewModel

/** Screen #7: Proof Upload (Photo or <=30s video; GPS & EXIF stripped before upload) */
@Composable
fun ProofUploadScreen(
    eventId: String,
    vm: ProofViewModel,
    onBack: () -> Unit,
    onUploaded: () -> Unit,
) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    var selectedUri by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        selectedUri = uri
    }

    Scaffold(topBar = { GreenLoopTopBar("Upload proof", onBack = onBack) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GreenCard {
                Text("Privacy protection active", style = MaterialTheme.typography.titleMedium)
                Text(
                    "GPS location, device model, and EXIF metadata are stripped automatically on your phone before upload.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (selectedUri == null) "Select photo or video (max 30s)" else "Media selected — tap to change")
            }
            state.statusMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Button(
                onClick = {
                    val uri = selectedUri ?: return@Button
                    vm.stripAndUpload(context, eventId, uri, onUploaded)
                },
                enabled = selectedUri != null && !state.uploading,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text(if (state.uploading) "Stripping EXIF & uploading..." else "Submit proof")
            }
        }
    }
}

/** Screen #8: Action Confirmation */
@Composable
fun ActionConfirmationScreen(
    statusMessage: String?,
    onViewProofStatus: () -> Unit,
    onBackToScan: () -> Unit,
) {
    Scaffold(topBar = { GreenLoopTopBar("Action logged") }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(64.dp))
            Text("Action logged", style = MaterialTheme.typography.headlineLarge)
            Text(
                statusMessage ?: "Your event has been submitted. CO2e and points update once verified.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = onViewProofStatus, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                Text("View proof status")
            }
            OutlinedButton(onClick = onBackToScan, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                Text("Back to scan")
            }
        }
    }
}

/** Screen #9: Proof Status */
@Composable
fun ProofStatusScreen(
    vm: ProofViewModel,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.loadProofs() }

    Scaffold(topBar = { GreenLoopTopBar("Your proofs", onBack = onBack) }) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.proofs) { proof ->
                GreenCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(proof.product_name.ifBlank { "Product" }, style = MaterialTheme.typography.titleMedium)
                        StatusPill(proof.status)
                    }
                    Text("${proof.action_type} • Tier ${proof.verification_tier}", style = MaterialTheme.typography.bodyMedium)
                    Text("${proof.co2e_kg} kg CO2e • ${proof.points_awarded} pts", style = MonoMetricStyle)
                    proof.reason?.let {
                        Text("Note: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
