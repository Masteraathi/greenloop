package com.greenloop.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.greenloop.ui.components.GreenCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.viewmodel.ScanViewModel

/** Screen #4: Scan Product QR (CameraX + ML Kit Barcode + manual GL-* lookup) */
@OptIn(ExperimentalGetImage::class)
@Composable
fun ScanScreen(
    vm: ScanViewModel,
    pointsBalance: Int,
    onProductFound: () -> Unit,
    onOpenRewards: () -> Unit,
) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var manualCode by remember { mutableStateOf("GL-WM-X200") }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraEnabled by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
        cameraEnabled = granted
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 96.dp),
    ) {
        GreenLoopTopBar(title = "GreenLoop", pointsBadge = pointsBalance, onPointsClick = onOpenRewards)
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Scan product QR", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Point your camera at the GreenLoop label to log a repair, cold wash, or return.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            GreenCard {
                if (cameraEnabled && hasCameraPerm) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val providerFuture = ProcessCameraProvider.getInstance(ctx)
                            val scanner = BarcodeScanning.getClient()
                            providerFuture.addListener({
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().apply {
                                    setSurfaceProvider(previewView.surfaceProvider)
                                }
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                    .apply {
                                        setAnalyzer(ContextCompat.getMainExecutor(ctx)) { proxy ->
                                            val mediaImage = proxy.image
                                            if (mediaImage != null) {
                                                val img = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                                                scanner.process(img)
                                                    .addOnSuccessListener { codes ->
                                                        val raw = codes.firstOrNull()?.rawValue
                                                        if (!raw.isNullOrBlank()) {
                                                            cameraEnabled = false
                                                            vm.lookupQr(raw, onProductFound)
                                                        }
                                                    }
                                                    .addOnCompleteListener { proxy.close() }
                                            } else {
                                                proxy.close()
                                            }
                                        }
                                    }
                                runCatching {
                                    provider.unbindAll()
                                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("Camera permission is requested only when scanning.", style = MaterialTheme.typography.bodyMedium)
                        Button(
                            onClick = {
                                if (hasCameraPerm) cameraEnabled = true
                                else launcher.launch(Manifest.permission.CAMERA)
                            },
                            shape = CircleShape,
                        ) {
                            Text("Enable Camera Scanner")
                        }
                    }
                }
            }

            GreenCard {
                Text("Enter code manually", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = manualCode,
                        onValueChange = { manualCode = it },
                        placeholder = { Text("GL-WM-X200") },
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = { vm.lookupQr(manualCode, onProductFound) }, shape = CircleShape) {
                        Text("Look up")
                    }
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            if (state.recentProducts.isNotEmpty()) {
                Text("Recent products", style = MaterialTheme.typography.titleMedium)
                state.recentProducts.forEach { item ->
                    GreenCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(item.name, style = MaterialTheme.typography.titleMedium)
                                Text("${item.category} • ${item.qrCode}", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = { vm.lookupQr(item.qrCode, onProductFound) }) {
                                Text("Select")
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Screen #5: Product Details */
@Composable
fun ProductDetailsScreen(
    vm: ScanViewModel,
    onBack: () -> Unit,
    onSelectAction: () -> Unit,
) {
    val state by vm.state.collectAsState()
    val product = state.scannedProduct

    Scaffold(topBar = { GreenLoopTopBar("Product details", onBack = onBack) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (product == null) {
                Text("No product selected.")
            } else {
                GreenCard {
                    Text(product.qr_code, style = MaterialTheme.typography.labelSmall)
                    Text(product.name, style = MaterialTheme.typography.headlineMedium)
                    Text("${product.brand_name} • ${product.category}", style = MaterialTheme.typography.bodyMedium)
                }
                GreenCard {
                    Text("Material & Circularity Info", style = MaterialTheme.typography.titleMedium)
                    Text(product.material_info, style = MaterialTheme.typography.bodyMedium)
                    Text("Embodied CO2e baseline: ${product.embodied_co2e} kg", style = MaterialTheme.typography.labelSmall)
                }
                if (product.repair_steps.isNotEmpty()) {
                    GreenCard {
                        Text("Repair guide", style = MaterialTheme.typography.titleMedium)
                        product.repair_steps.forEachIndexed { idx, step ->
                            Text("${idx + 1}. $step", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Button(
                    onClick = onSelectAction,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Log circular action")
                }
            }
        }
    }
}

/** Screen #6: Select Action */
@Composable
fun SelectActionScreen(
    vm: ScanViewModel,
    onBack: () -> Unit,
    onNeedsProof: (eventId: String) -> Unit,
    onSelfReportedDone: () -> Unit,
) {
    val state by vm.state.collectAsState()
    var selectedAction by remember { mutableStateOf("repair") }
    var selfReportedOnly by remember { mutableStateOf(false) }

    val actions = listOf(
        Triple("repair", "Repair", "Fix or replace worn parts instead of discarding (50 base pts)"),
        Triple("return_recycle", "Return / Recycle", "Return for refurbishment or certified recovery (20 base pts)"),
        Triple("cold_wash", "Cold Wash", "Run 30°C or lower wash cycle (10 base pts)"),
        Triple("slow_delivery", "Slow Delivery", "Choose consolidated low-carbon shipping (5 base pts)"),
    )

    Scaffold(topBar = { GreenLoopTopBar("Select action", onBack = onBack) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("What did you do?", style = MaterialTheme.typography.headlineMedium)
            actions.forEach { (key, title, desc) ->
                GreenCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedAction == key, onClick = { selectedAction = key })
                        Column {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            GreenCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Log without proof (Tier 1 • 0.25x pts)", style = MaterialTheme.typography.titleMedium)
                        Text("Self-reported actions do not count in public stats.", style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(checked = selfReportedOnly, onCheckedChange = { selfReportedOnly = it })
                }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    vm.logAction(selectedAction, selfReportedOnly) { ev ->
                        if (selfReportedOnly) onSelfReportedDone()
                        else onNeedsProof(ev.id)
                    }
                },
                enabled = !state.loading,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text(if (selfReportedOnly) "Submit self-reported action" else "Continue to proof upload")
            }
        }
    }
}
