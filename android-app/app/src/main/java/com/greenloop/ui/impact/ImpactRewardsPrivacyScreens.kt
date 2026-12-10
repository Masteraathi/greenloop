package com.greenloop.ui.impact

import androidx.compose.foundation.background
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
import com.greenloop.domain.ProofStatus
import com.greenloop.ui.components.GreenLoopCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.components.StatusPill
import com.greenloop.ui.theme.*
import com.greenloop.viewmodel.GreenLoopViewModel

// Screen 10: Rewards
@Composable
fun RewardsScreen(
    vm: GreenLoopViewModel,
    onBack: () -> Unit,
    onOpenRedeem: () -> Unit
) {
    val snap by vm.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(title = "Rewards", points = snap.pointsBalance, onBack = onBack)

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GreenLoopCard(containerColor = GreenLoopPrimaryContainer) {
                Text("Points available", style = MaterialTheme.typography.labelLarge, color = GreenLoopOnPrimaryContainer)
                Spacer(Modifier.height(4.dp))
                Text("${snap.pointsBalance} pts", style = MaterialTheme.typography.displayLarge, color = GreenLoopOnPrimaryContainer)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onOpenRedeem,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = GreenLoopOnPrimaryContainer, contentColor = GreenLoopPrimary)
                ) {
                    Text("Redeem points")
                }
            }

            Text("Points history", style = MaterialTheme.typography.titleMedium)
            if (snap.rewardHistory.isEmpty()) {
                GreenLoopCard {
                    Text(
                        "No points recorded yet. Verified actions credit points to your ledger.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GreenLoopOnSurfaceVariant
                    )
                }
            } else {
                snap.rewardHistory.forEach { item ->
                    GreenLoopCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                Text(item.subtitle, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                            }
                            Text(
                                text = if (item.pointsDelta >= 0) "+${item.pointsDelta} pts" else "${item.pointsDelta} pts",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (item.pointsDelta >= 0) GreenLoopSuccess else GreenLoopSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

// Screen 11: My Impact
@Composable
fun MyImpactScreen(
    vm: GreenLoopViewModel,
    onOpenRewards: () -> Unit,
    onOpenProofStatus: () -> Unit,
    onShareImpact: () -> Unit
) {
    val snap by vm.state.collectAsState()
    var showFormulaDialog by remember { mutableStateOf(false) }

    val verifiedEvents = snap.events.filter { it.status == ProofStatus.VERIFIED }
    val monthCo2e = verifiedEvents.sumOf { it.co2eSavedKg }
    val flaggedCount = snap.events.count { it.status == ProofStatus.FLAGGED }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(title = "GreenLoop", points = snap.pointsBalance, onPointsClick = onOpenRewards)

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GreenLoopCard(containerColor = GreenLoopPrimaryContainer) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("CO2e saved this month", style = MaterialTheme.typography.labelLarge, color = GreenLoopOnPrimaryContainer)
                    StatusPill("Verified only", GreenLoopSuccessContainer, GreenLoopOnSuccessContainer)
                }
                Spacer(Modifier.height(6.dp))
                Text("${String.format("%.1f", monthCo2e)} kg", style = MaterialTheme.typography.displayLarge, color = GreenLoopOnPrimaryContainer)
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { showFormulaDialog = true },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = GreenLoopOnPrimaryContainer, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("How was this calculated?", color = GreenLoopOnPrimaryContainer)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenProofStatus,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (flaggedCount > 0) "Proof status ($flaggedCount)" else "Proof status")
                }
                Button(
                    onClick = onShareImpact,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share impact")
                }
            }

            Text("Verified breakdown", style = MaterialTheme.typography.titleMedium)
            if (verifiedEvents.isEmpty()) {
                GreenLoopCard {
                    Text(
                        "No verified events yet. Only verified events count toward CO2e impact.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GreenLoopOnSurfaceVariant
                    )
                }
            } else {
                verifiedEvents.forEach { ev ->
                    GreenLoopCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("${ev.actionType.label} • ${ev.productName}", style = MaterialTheme.typography.titleMedium)
                                Text("Factor ${ev.factorVersion} • Tier ${ev.tier}", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                            }
                            Text("${ev.co2eSavedKg} kg CO2e", fontWeight = FontWeight.SemiBold, color = GreenLoopSuccess)
                        }
                    }
                }
            }
        }
    }

    if (showFormulaDialog) {
        AlertDialog(
            onDismissRequest = { showFormulaDialog = false },
            title = { Text("Server-side calculation (v2026.1)") },
            text = {
                Text(
                    "All CO2e values are calculated on the Supabase backend, never in the app:\n\n" +
                        "• Cold wash: (kWh_hot − kWh_cold) × grid_factor\n" +
                        "• Repair: embodied_CO2e × (1 − repair_share)\n" +
                        "• Slow delivery: (kg/1000 × km) × (fast − slow factor)\n" +
                        "• Return: recovered_kg × (virgin − recycled factor)"
                )
            },
            confirmButton = {
                TextButton(onClick = { showFormulaDialog = false }) { Text("Got it") }
            }
        )
    }
}

// Screen 12: Privacy Settings
@Composable
fun PrivacySettingsScreen(
    vm: GreenLoopViewModel,
    onBack: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenTerms: () -> Unit,
    onLogout: () -> Unit,
    onDeleted: () -> Unit
) {
    val snap by vm.state.collectAsState()
    var exportJson by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(title = "Privacy settings", onBack = onBack)

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GreenLoopCard {
                Text("Profile visibility: ${snap.profile.visibility.label}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Email, phone & serial numbers are never shown to other consumers or brands.", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
            }

            GreenLoopCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Show on leaderboard", style = MaterialTheme.typography.titleMedium)
                        Text("Monthly Green Score (opt-in only)", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                    }
                    Switch(checked = snap.profile.leaderboardOptIn, onCheckedChange = { vm.toggleLeaderboardOptIn(it) })
                }
            }

            GreenLoopCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Allow proof storage", style = MaterialTheme.typography.titleMedium)
                        Text("Private storage with EXIF stripped", style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                    }
                    Switch(checked = snap.profile.consentProofStorage, onCheckedChange = {
                        vm.saveConsent(it, snap.profile.consentPublicProfile, snap.profile.consentAggregatedBrandStats) {}
                    })
                }
            }

            Text("Legal & compliance", style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenPrivacyPolicy,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                ) {
                    Text("Privacy Policy")
                }
                OutlinedButton(
                    onClick = onOpenTerms,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                ) {
                    Text("Terms")
                }
            }

            Text("Session & data", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(
                onClick = { vm.fetchServerExportJson { exportJson = it } },
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export my data (JSON)")
            }

            OutlinedButton(
                onClick = { vm.signOut(onLogout) },
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape
            ) {
                Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Log out")
            }

            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GreenLoopError)
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Delete account")
            }
        }
    }

    if (exportJson != null) {
        AlertDialog(
            onDismissRequest = { exportJson = null },
            title = { Text("Exported JSON") },
            text = { Text(exportJson!!) },
            confirmButton = { TextButton(onClick = { exportJson = null }) { Text("Close") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete GreenLoop account?") },
            text = { Text("This deletes your personal profile, private proofs, and session data per GDPR/DPDP.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    vm.deleteAccount(onDeleted)
                }) { Text("Delete", color = GreenLoopError) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

// Screen 24: Reward Redemption
@Composable
fun RewardRedemptionScreen(
    vm: GreenLoopViewModel,
    onBack: () -> Unit
) {
    val snap by vm.state.collectAsState()
    val msg by vm.statusMessage.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(title = "Redeem points", points = snap.pointsBalance, onBack = onBack)

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (msg != null) {
                GreenLoopCard(containerColor = GreenLoopSuccessContainer) {
                    Text(msg!!, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSuccessContainer)
                }
            }

            if (snap.rewardOffers.isEmpty()) {
                GreenLoopCard {
                    Text("No active reward offers available right now.", color = GreenLoopOnSurfaceVariant)
                }
            } else {
                snap.rewardOffers.forEach { offer ->
                    val canRedeem = snap.pointsBalance >= offer.pointsCost
                    GreenLoopCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(offer.title, style = MaterialTheme.typography.titleMedium)
                                Text(offer.subtitle, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                            }
                            StatusPill("${offer.pointsCost} pts", GreenLoopSurfaceContainer, GreenLoopPrimary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { vm.redeemOffer(offer) },
                            enabled = canRedeem,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (canRedeem) "Redeem voucher" else "Need ${offer.pointsCost - snap.pointsBalance} more points")
                        }
                    }
                }
            }
        }
    }
}

private data class LegalDocSection(val title: String, val body: String)

@Composable
private fun LegalDocumentScreen(
    title: String,
    badge: String,
    updatedAt: String,
    summary: String,
    sections: List<LegalDocSection>,
    switchLabel: String,
    onSwitchDocument: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(title = title, onBack = onBack)

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GreenLoopCard(containerColor = GreenLoopSurfaceContainer) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(badge, GreenLoopSuccessContainer, GreenLoopOnSuccessContainer)
                    Text("Updated $updatedAt", style = MaterialTheme.typography.labelSmall, color = GreenLoopOnSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurface)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onSwitchDocument) {
                    Text(switchLabel)
                }
            }

            sections.forEachIndexed { index, section ->
                GreenLoopCard {
                    Text("${index + 1}. ${section.title}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(section.body, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    onOpenTerms: () -> Unit
) {
    LegalDocumentScreen(
        title = "Privacy Policy",
        badge = "GDPR & DPDP",
        updatedAt = "December 2026",
        summary = "GreenLoop collects only the information required to verify real-world sustainability actions, credit points, and compute aggregated Scope 3 impact while keeping your identity private by default.",
        sections = listOf(
            LegalDocSection(
                "Information We Store",
                "We store your email, display name, handle, optional bio, visibility preferences, registered products, eco-action logs (cold wash, repair, slow delivery, return), and consent choices."
            ),
            LegalDocSection(
                "On-Device EXIF & GPS Removal",
                "Before uploading any proof photo, GreenLoop strips EXIF camera metadata and GPS coordinates locally on your device and computes a SHA-256 fingerprint solely to prevent duplicate submissions."
            ),
            LegalDocSection(
                "Zero Personal Data Shared With Brands",
                "PostgreSQL Row Level Security isolates consumer records. Brands only receive aggregated CO2e totals and verification queue metadata—never your email, phone number, handle, or social posts."
            ),
            LegalDocSection(
                "Encrypted Transport & Live Sync",
                "All REST API calls, RPCs, and real-time WebSocket updates run exclusively over TLS-encrypted HTTPS and WSS channels authenticated with your session token."
            ),
            LegalDocSection(
                "Export & Account Deletion",
                "You can export a machine-readable JSON copy of your impact data or permanently delete your account, profile, and private uploaded media anytime inside Privacy Settings."
            )
        ),
        switchLabel = "View Terms & Conditions",
        onSwitchDocument = onOpenTerms,
        onBack = onBack
    )
}

@Composable
fun TermsConditionsScreen(
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    LegalDocumentScreen(
        title = "Terms & Conditions",
        badge = "User Terms",
        updatedAt = "December 2026",
        summary = "These Terms govern use of the GreenLoop mobile application, verified eco-action submissions, reward redemptions, and community participation.",
        sections = listOf(
            LegalDocSection(
                "Account & Truthful Actions",
                "You agree to provide accurate registration information, protect your account credentials, and submit only genuine sustainability actions tied to eligible products."
            ),
            LegalDocSection(
                "Server-Side CO2e & Anti-Fraud",
                "CO2e savings and reward points are calculated exclusively on the backend using active emission factors. Duplicate SHA-256 hashes, velocity spikes (>3 actions/day or repeat 30-day logs), or unclear proofs are automatically flagged."
            ),
            LegalDocSection(
                "Rewards & Monthly Limits",
                "Points hold no cash value and can only be redeemed for active partner offers, subject to brand monthly points budgets and monthly per-user CO2e caps."
            ),
            LegalDocSection(
                "Community Conduct & Strikes",
                "Posts must be truthful and free of spam or abuse. Accounts receiving three upheld moderation reports within 90 days are automatically suspended from posting for 30 days."
            ),
            LegalDocSection(
                "Security & Anti-Tampering",
                "Attempting SQL or query-parameter injection, automated scraping, bypassing Row Level Security, or debugging/reverse engineering protected release builds is strictly prohibited and may result in immediate account termination."
            )
        ),
        switchLabel = "View Privacy Policy",
        onSwitchDocument = onOpenPrivacy,
        onBack = onBack
    )
}
