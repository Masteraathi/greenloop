package com.greenloop.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.greenloop.domain.ActionType
import com.greenloop.domain.ProofStatus
import com.greenloop.ui.components.GreenLoopCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.components.StatusPill
import com.greenloop.ui.theme.*
import com.greenloop.viewmodel.GreenLoopViewModel
import java.util.concurrent.Executors

// Screen 04: Scan Product QR (CameraX + ML Kit + Manual Code Lookup)
@Composable
fun ScanScreen(
    vm: GreenLoopViewModel,
    onProductMatched: () -> Unit,
    onOpenRewards: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snap by vm.state.collectAsState()
    val errorMsg by vm.statusMessage.collectAsState()
    val welcomeBack by vm.welcomeBackMessage.collectAsState()

    var manualCode by remember { mutableStateOf("") }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraEnabled by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
        cameraEnabled = granted
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(
            title = "GreenLoop",
            points = snap.pointsBalance,
            onPointsClick = onOpenRewards
        )

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (welcomeBack != null) {
                GreenLoopCard(containerColor = GreenLoopSuccessContainer) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.WavingHand, contentDescription = null, tint = GreenLoopSuccess)
                            Column {
                                Text(welcomeBack!!, style = MaterialTheme.typography.titleMedium, color = GreenLoopOnSuccessContainer)
                                Text("Ready to log your next sustainable action.", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSuccessContainer)
                            }
                        }
                        IconButton(onClick = { vm.dismissWelcomeBack() }) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = GreenLoopOnSuccessContainer)
                        }
                    }
                }
            }

            Text("Scan product QR", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Point your camera at the GreenLoop label to log a repair, cold wash, or return.",
                style = MaterialTheme.typography.bodyMedium,
                color = GreenLoopOnSurfaceVariant
            )

            GreenLoopCard(containerColor = GreenLoopPrimaryContainer) {
                if (cameraEnabled && hasCameraPerm) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                val executor = Executors.newSingleThreadExecutor()
                                val scanner = BarcodeScanning.getClient()
                                cameraProviderFuture.addListener({
                                    val provider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    analysis.setAnalyzer(executor) { proxy ->
                                        val mediaImage = proxy.image
                                        if (mediaImage != null) {
                                            val img = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                                            scanner.process(img)
                                                .addOnSuccessListener { barcodes ->
                                                    val hit = barcodes.firstOrNull()?.rawValue
                                                    if (!hit.isNullOrBlank() && vm.selectProductByCode(hit)) {
                                                        cameraEnabled = false
                                                        onProductMatched()
                                                    }
                                                }
                                                .addOnCompleteListener { proxy.close() }
                                        } else {
                                            proxy.close()
                                        }
                                    }
                                    runCatching {
                                        provider.unbindAll()
                                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = GreenLoopOnPrimaryContainer, modifier = Modifier.size(44.dp))
                        Text("Ready to scan", style = MaterialTheme.typography.titleMedium, color = GreenLoopOnPrimaryContainer)
                        Text(
                            "Camera permission is only requested when scanning or capturing proof.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GreenLoopOnPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Button(
                            onClick = {
                                if (hasCameraPerm) cameraEnabled = true
                                else permLauncher.launch(Manifest.permission.CAMERA)
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = GreenLoopOnPrimaryContainer, contentColor = GreenLoopPrimary)
                        ) {
                            Text("Open camera")
                        }
                    }
                }
            }

            GreenLoopCard {
                Text("Enter code manually", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualCode,
                        onValueChange = { manualCode = it },
                        label = { Text("Printed below QR code") },
                        placeholder = { Text("Enter product SKU or QR") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Button(
                        onClick = { if (vm.selectProductByCode(manualCode)) onProductMatched() },
                        enabled = manualCode.isNotBlank(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
                    ) {
                        Text("Look up")
                    }
                }
                if (errorMsg != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(errorMsg!!, color = GreenLoopError, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Text("Registered brand catalogue", style = MaterialTheme.typography.titleMedium)
            if (snap.products.isEmpty()) {
                GreenLoopCard {
                    Text(
                        "No products loaded yet. Connect to Supabase or scan a product QR code.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GreenLoopOnSurfaceVariant
                    )
                }
            } else {
                snap.products.forEach { product ->
                    GreenLoopCard(modifier = Modifier.clickable {
                        vm.selectProduct(product)
                        onProductMatched()
                    }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(product.name, style = MaterialTheme.typography.titleMedium)
                                Text("${product.category} • ${product.sku}", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

// Screen 05: Product Details
@Composable
fun ProductDetailsScreen(
    vm: GreenLoopViewModel,
    onBack: () -> Unit,
    onSelectAction: () -> Unit,
    onOpenCareAssistant: () -> Unit
) {
    val snap by vm.state.collectAsState()
    val product = vm.selectedProduct.collectAsState().value ?: snap.products.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(title = "Product details", onBack = onBack)

        if (product == null) {
            Box(Modifier.padding(16.dp)) {
                GreenLoopCard { Text("No product selected. Scan a QR code first.", color = GreenLoopOnSurfaceVariant) }
            }
            return
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill("QR Matched", GreenLoopSuccessContainer, GreenLoopOnSuccessContainer)
                StatusPill(product.category, GreenLoopSurfaceContainer, GreenLoopOnSurfaceVariant)
                StatusPill(product.sku, GreenLoopSurfaceContainer, GreenLoopOnSurfaceVariant)
            }

            Text(product.name, style = MaterialTheme.typography.headlineMedium)
            Text(product.description, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)

            GreenLoopCard {
                Text("Material & lifecycle info", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Primary materials", color = GreenLoopOnSurfaceVariant)
                    Text(product.primaryMaterials, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Embodied carbon", color = GreenLoopOnSurfaceVariant)
                    Text("${product.embodiedCo2eKg} kg build", fontWeight = FontWeight.SemiBold)
                }
            }

            GreenLoopCard {
                Text("Repair guide • Step-by-step fixes", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                if (product.repairGuide.isEmpty()) {
                    Text("No repair steps published for this SKU.", color = GreenLoopOnSurfaceVariant)
                } else {
                    product.repairGuide.forEach { step ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${step.step}. ${step.title}", style = MaterialTheme.typography.bodyMedium)
                            Text("${step.minutes} min", style = MaterialTheme.typography.labelSmall, color = GreenLoopOnSurfaceVariant)
                        }
                    }
                }
            }

            Button(
                onClick = onSelectAction,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
            ) {
                Text("Select action")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }

            OutlinedButton(
                onClick = onOpenCareAssistant,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = CircleShape
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("AI Repair & Proper Disposal Assistant")
            }
        }
    }
}

// Screen 06: Select Action
@Composable
fun SelectActionScreen(
    vm: GreenLoopViewModel,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onOpenCareAssistant: () -> Unit
) {
    val snap by vm.state.collectAsState()
    val product = vm.selectedProduct.collectAsState().value ?: snap.products.firstOrNull()
    val selectedAction by vm.selectedAction.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(title = "Select action", onBack = onBack)

        if (product == null) {
            Box(Modifier.padding(16.dp)) {
                GreenLoopCard { Text("No product selected.", color = GreenLoopOnSurfaceVariant) }
            }
            return
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(product.name, style = MaterialTheme.typography.labelLarge, color = GreenLoopPrimary)
            Text("What did you do?", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Each action needs proof to count toward your verified CO2e and rewards.",
                style = MaterialTheme.typography.bodyMedium,
                color = GreenLoopOnSurfaceVariant
            )

            ActionType.entries.forEach { action ->
                val isSelected = action == selectedAction
                GreenLoopCard(
                    modifier = Modifier.clickable { vm.selectAction(action) },
                    containerColor = if (isSelected) GreenLoopSuccessContainer else MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(action.label, style = MaterialTheme.typography.titleMedium)
                            Text(action.subtitle, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                        }
                        StatusPill("+${action.basePoints} base", GreenLoopSurfaceContainer, GreenLoopPrimary)
                    }
                }
            }

            GreenLoopCard(containerColor = GreenLoopSurfaceContainer) {
                Text("How points multiply", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tier 1 self-reported: 0.25× • Tier 2 photo/video proof: 0.75× • Tier 3 brand confirmed: 1.00×",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GreenLoopOnSurfaceVariant
                )
            }

            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
            ) {
                Text("Continue with ${selectedAction.label}")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }

            OutlinedButton(
                onClick = onOpenCareAssistant,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = CircleShape
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Not sure? Ask AI Repair & Disposal")
            }
        }
    }
}

// Screen 07: Proof Upload
@Composable
fun ProofUploadScreen(
    vm: GreenLoopViewModel,
    onBack: () -> Unit,
    onSubmitted: () -> Unit
) {
    val context = LocalContext.current
    val snap by vm.state.collectAsState()
    val product = vm.selectedProduct.collectAsState().value ?: snap.products.firstOrNull()
    val action by vm.selectedAction.collectAsState()
    val proof by vm.preparedProof.collectAsState()
    val errorMsg by vm.statusMessage.collectAsState()
    val isBusy by vm.isBusy.collectAsState()
    var autoBlur by remember { mutableStateOf(true) }

    val pickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.prepareProofFromUri(context, uri)
    }

    val estPoints = (action.basePoints * if (proof != null) 0.75 else 0.25).toInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(title = "Upload proof", onBack = onBack)

        if (product == null) {
            Box(Modifier.padding(16.dp)) {
                GreenLoopCard { Text("No product selected.", color = GreenLoopOnSurfaceVariant) }
            }
            return
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("${action.label} • ${product.name}", style = MaterialTheme.typography.titleMedium, color = GreenLoopPrimary)

            GreenLoopCard(containerColor = GreenLoopSurfaceLow) {
                if (proof != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = GreenLoopSuccess)
                        Column {
                            Text("EXIF & GPS stripped • Photo ready", style = MaterialTheme.typography.titleMedium, color = GreenLoopSuccess)
                            Text("SHA-256: ${proof!!.sha256.take(18)}…", style = MaterialTheme.typography.labelSmall, color = GreenLoopOnSurfaceVariant)
                        }
                    }
                } else {
                    Text(
                        "Attach a photo or 30s video for Tier 2 (0.75×), or submit self-reported Tier 1 (0.25×).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GreenLoopOnSurfaceVariant
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick photo")
                    }
                    OutlinedButton(
                        onClick = { vm.simulateSampleProof(context) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Capture & strip")
                    }
                }
            }

            GreenLoopCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-blur faces & addresses", style = MaterialTheme.typography.titleMedium)
                        Text("GPS and camera metadata are removed on your device before upload.", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                    }
                    Switch(checked = autoBlur, onCheckedChange = { autoBlur = it })
                }
            }

            if (errorMsg != null) {
                Text(errorMsg!!, color = GreenLoopError, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = {
                    val tier = if (proof != null) 2 else 1
                    vm.submitProof(autoBlur, tier, onSubmitted)
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Submit proof (+$estPoints est. pts)")
                }
            }
        }
    }
}

// Screen 08: Action Confirmation
@Composable
fun ActionConfirmationScreen(
    vm: GreenLoopViewModel,
    onTrackStatus: () -> Unit,
    onScanAnother: () -> Unit
) {
    val event = vm.lastCreatedEvent.collectAsState().value ?: vm.state.collectAsState().value.events.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (event == null) {
            GreenLoopCard { Text("No action event found.", color = GreenLoopOnSurfaceVariant) }
            Button(onClick = onScanAnother, modifier = Modifier.fillMaxWidth(), shape = CircleShape) {
                Text("Scan product")
            }
            return
        }

        val (statusText, pillBg, pillFg) = when (event.status) {
            ProofStatus.VERIFIED -> Triple("Verified", GreenLoopSuccessContainer, GreenLoopOnSuccessContainer)
            ProofStatus.FLAGGED -> Triple("Flagged", GreenLoopWarningContainer, GreenLoopOnWarningContainer)
            ProofStatus.REJECTED -> Triple("Rejected", GreenLoopErrorContainer, GreenLoopError)
            ProofStatus.PENDING -> Triple("Pending review", GreenLoopWarningContainer, GreenLoopOnWarningContainer)
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill("EVENT ${event.eventCode}", GreenLoopSurfaceContainer, GreenLoopOnSurfaceVariant)
            StatusPill(statusText, pillBg, pillFg)
        }

        GreenLoopCard(containerColor = if (event.status == ProofStatus.FLAGGED) GreenLoopWarningContainer else GreenLoopSuccessContainer) {
            Icon(
                if (event.status == ProofStatus.FLAGGED) Icons.Default.Warning else Icons.Default.TaskAlt,
                contentDescription = null,
                tint = if (event.status == ProofStatus.FLAGGED) GreenLoopWarning else GreenLoopSuccess,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (event.status == ProofStatus.FLAGGED) "Action flagged for review" else "Action logged",
                style = MaterialTheme.typography.headlineMedium,
                color = if (event.status == ProofStatus.FLAGGED) GreenLoopOnWarningContainer else GreenLoopOnSuccessContainer
            )
            Text(
                event.reason ?: "Your ${event.actionType.label} proof for ${event.productName} is recorded on the server ledger.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (event.status == ProofStatus.FLAGGED) GreenLoopOnWarningContainer else GreenLoopOnSuccessContainer
            )
        }

        GreenLoopCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Verification tier", color = GreenLoopOnSurfaceVariant)
                Text("Tier ${event.tier} (${if (event.tier == 2) "0.75×" else if (event.tier == 3) "1.00×" else "0.25×"})", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Server CO2e calculated", color = GreenLoopOnSurfaceVariant)
                Text("${event.co2eSavedKg} kg CO2e", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Points awarded", color = GreenLoopOnSurfaceVariant)
                Text(
                    if (event.status == ProofStatus.VERIFIED) "+${event.pointsAwarded} pts" else "Pending review",
                    fontWeight = FontWeight.SemiBold,
                    color = GreenLoopSuccess
                )
            }
        }

        Button(
            onClick = onTrackStatus,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
        ) {
            Text("Track proof status")
        }
        OutlinedButton(
            onClick = onScanAnother,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = CircleShape
        ) {
            Text("Scan another product")
        }
    }
}

// Screen 09: Proof Status
@Composable
fun ProofStatusScreen(
    vm: GreenLoopViewModel,
    onBack: () -> Unit,
    onReupload: () -> Unit
) {
    val snap by vm.state.collectAsState()
    val flaggedCount = snap.events.count { it.status == ProofStatus.FLAGGED }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(title = "Your proofs", onBack = onBack)

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (flaggedCount > 0) {
                GreenLoopCard(containerColor = GreenLoopWarningContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = GreenLoopWarning)
                        Text(
                            "$flaggedCount flagged proof needs attention. Upload a clearer photo to unlock points.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GreenLoopOnWarningContainer
                        )
                    }
                }
            }

            if (snap.events.isEmpty()) {
                GreenLoopCard {
                    Text(
                        "No proofs submitted yet. Scan a product QR code to log your first repair, cold wash, or return.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GreenLoopOnSurfaceVariant
                    )
                }
            } else {
                snap.events.forEach { ev ->
                    val (pillBg, pillFg) = when (ev.status) {
                        ProofStatus.VERIFIED -> GreenLoopSuccessContainer to GreenLoopOnSuccessContainer
                        ProofStatus.PENDING -> GreenLoopSurfaceContainer to GreenLoopOnSurfaceVariant
                        ProofStatus.FLAGGED -> GreenLoopWarningContainer to GreenLoopOnWarningContainer
                        ProofStatus.REJECTED -> GreenLoopErrorContainer to GreenLoopError
                    }
                    GreenLoopCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ev.actionType.label} • ${ev.productName}", style = MaterialTheme.typography.titleMedium)
                                Text(ev.reason ?: ev.timestampLabel, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                            }
                            StatusPill(ev.status.name.lowercase().replaceFirstChar { it.uppercase() }, pillBg, pillFg)
                        }
                        if (ev.status == ProofStatus.FLAGGED) {
                            Spacer(Modifier.height(10.dp))
                            TextButton(onClick = onReupload) {
                                Text("Re-upload clearer proof")
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
