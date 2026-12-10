package com.greenloop.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.greenloop.domain.ActionType
import com.greenloop.domain.CareGuideStep
import com.greenloop.ui.components.GreenLoopCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.components.StatusPill
import com.greenloop.ui.theme.*
import com.greenloop.viewmodel.GreenLoopViewModel

@Composable
fun CareAssistantScreen(
    vm: GreenLoopViewModel,
    onBack: () -> Unit,
    onProceedWithAction: (ActionType) -> Unit
) {
    val snap by vm.state.collectAsState()
    val product = vm.selectedProduct.collectAsState().value ?: snap.products.firstOrNull()
    val diagnosis by vm.diagnosisResult.collectAsState()
    val isBusy by vm.isBusy.collectAsState()
    val errorMsg by vm.statusMessage.collectAsState()

    var errorCodeInput by remember(product?.id) { mutableStateOf("") }
    var problemInput by remember(product?.id) { mutableStateOf("") }

    val matchingGuides = remember(snap.careGuides, product?.id, product?.brandId) {
        if (product == null) emptyList()
        else snap.careGuides.filter {
            it.isActive && (it.productId == product.id || (it.productId == null && it.brandId == product.brandId))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(title = "AI Repair & Disposal", onBack = onBack)

        if (product == null) {
            Box(Modifier.padding(16.dp)) {
                GreenLoopCard {
                    Text(
                        "Select or scan an appliance/product first to inspect error codes and safe disposal steps.",
                        color = GreenLoopOnSurfaceVariant
                    )
                }
            }
            return
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GreenLoopCard(containerColor = GreenLoopSurfaceContainer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(product.name, style = MaterialTheme.typography.titleMedium)
                        Text("${product.category} • ${product.sku}", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                    }
                    StatusPill(
                        if (snap.isRealtimeLive) "Live Guides" else "Guides Ready",
                        GreenLoopSuccessContainer,
                        GreenLoopOnSuccessContainer
                    )
                }
            }

            GreenLoopCard {
                Text("What is the problem?", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Enter the appliance error code or describe symptoms (e.g. not draining, overheating, swollen battery, burnt smell).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GreenLoopOnSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = errorCodeInput,
                    onValueChange = { errorCodeInput = it.uppercase().take(32) },
                    label = { Text("Error code (optional)") },
                    placeholder = { Text("e.g. E14, BAT-SWL, F07") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = problemInput,
                    onValueChange = { problemInput = it.take(500) },
                    label = { Text("Describe symptoms") },
                    placeholder = { Text("e.g. Water stays in drum and stops before spin") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )

                if (errorMsg != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(errorMsg!!, color = GreenLoopError, style = MaterialTheme.typography.bodyMedium)
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { vm.diagnoseProductIssue(product, problemInput, errorCodeInput) },
                    enabled = !isBusy && (errorCodeInput.isNotBlank() || problemInput.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Diagnose & get recovery/disposal steps")
                    }
                }
            }

            if (diagnosis != null) {
                val res = diagnosis!!
                val isHazard = res.severity == "critical_dispose" || res.recommendedAction == "proper_dispose"
                val (badgeBg, badgeFg, badgeText) = when {
                    isHazard -> Triple(GreenLoopErrorContainer, GreenLoopError, "Hazard • Proper E-Waste Disposal")
                    res.recommendedAction == "service_center" -> Triple(GreenLoopWarningContainer, GreenLoopOnWarningContainer, "Authorized Service")
                    else -> Triple(GreenLoopSuccessContainer, GreenLoopOnSuccessContainer, "Repairable")
                }

                GreenLoopCard(
                    containerColor = if (isHazard) GreenLoopErrorContainer else MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(badgeText, badgeBg, badgeFg)
                        StatusPill(res.errorCode.ifBlank { "AI" }, GreenLoopSurfaceContainer, GreenLoopOnSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("AI Diagnosis", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(res.diagnosis, style = MaterialTheme.typography.bodyMedium)

                    if (res.safetyWarning.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(GreenLoopWarningContainer)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = GreenLoopWarning, modifier = Modifier.size(18.dp))
                            Text(res.safetyWarning, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnWarningContainer)
                        }
                    }
                }

                if (res.repairSteps.isNotEmpty()) {
                    StepSectionCard(
                        title = "Error recovery & repair steps",
                        icon = Icons.Default.Build,
                        steps = res.repairSteps
                    )
                }

                if (res.disposalSteps.isNotEmpty()) {
                    StepSectionCard(
                        title = "Proper e-waste & appliance disposal steps",
                        icon = Icons.Default.Recycling,
                        steps = res.disposalSteps
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onProceedWithAction(ActionType.REPAIR) },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape
                    ) {
                        Text("Log Repair (+50)")
                    }
                    Button(
                        onClick = { onProceedWithAction(ActionType.RETURN) },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
                    ) {
                        Text("Proper Dispose")
                    }
                }
            }

            if (matchingGuides.isNotEmpty()) {
                Text("Brand-published error & disposal guides", style = MaterialTheme.typography.titleMedium)
                matchingGuides.forEach { guide ->
                    GreenLoopCard(modifier = Modifier.clickable {
                        errorCodeInput = guide.errorCode
                        problemInput = guide.symptoms
                        vm.diagnoseProductIssue(product, guide.symptoms, guide.errorCode)
                    }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(guide.errorCode, GreenLoopSurfaceContainer, GreenLoopOnSurface)
                                    Text(guide.issueTitle, style = MaterialTheme.typography.titleMedium)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(guide.symptoms, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    steps: List<CareGuideStep>
) {
    GreenLoopCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = GreenLoopPrimary, modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(10.dp))
        steps.forEach { s ->
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                Text("${s.step}. ${s.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                if (s.detail.isNotBlank()) {
                    Text(s.detail, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                }
            }
        }
    }
}
