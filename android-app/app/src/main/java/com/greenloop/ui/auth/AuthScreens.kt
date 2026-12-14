package com.greenloop.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.greenloop.R
import com.greenloop.domain.ProfileVisibility
import com.greenloop.ui.components.GreenLoopCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.components.StatusPill
import com.greenloop.ui.theme.*
import com.greenloop.viewmodel.GreenLoopViewModel

// Screen 01: Welcome / Login
@Composable
fun WelcomeLoginScreen(
    vm: GreenLoopViewModel,
    onNewSignup: () -> Unit,
    onExistingLogin: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit
) {
    var isSignUp by remember { mutableStateOf(false) }
    var emailOrPhone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val errorMsg by vm.statusMessage.collectAsState()
    val isBusy by vm.isBusy.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(
                    painter = painterResource(R.drawable.ic_greenloop_mark),
                    contentDescription = "GreenLoop logo",
                    modifier = Modifier.size(38.dp).clip(CircleShape).border(1.dp, GreenLoopOutlineVariant, CircleShape)
                )
                Text("GreenLoop", style = MaterialTheme.typography.headlineMedium)
            }
            StatusPill(
                if (isSignUp) "Step 1 of 3" else "Member sign in",
                GreenLoopSurfaceContainer,
                GreenLoopOnSurfaceVariant
            )
        }

        GreenLoopCard(containerColor = GreenLoopSurfaceLow) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(R.drawable.ic_greenloop_mark),
                    contentDescription = null,
                    modifier = Modifier.size(92.dp).clip(RoundedCornerShape(20.dp))
                )
                Spacer(Modifier.height(12.dp))
                Text("Turn product care into verified impact", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Sign in with one account for repairs, cold washes, returns, and rewards.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GreenLoopOnSurfaceVariant
                )
            }
        }

        GreenLoopCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(GreenLoopSurfaceContainer)
                    .padding(4.dp)
            ) {
                listOf(false to "Sign in", true to "Create account").forEach { (signupFlag, label) ->
                    val active = isSignUp == signupFlag
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (active) MaterialTheme.colorScheme.surfaceContainerLowest else GreenLoopSurfaceContainer)
                            .clickable {
                                isSignUp = signupFlag
                                vm.clearMessage()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = emailOrPhone,
                onValueChange = { emailOrPhone = it },
                label = { Text("Email") },
                placeholder = { Text("you@example.com") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                placeholder = { Text("Enter password") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (errorMsg != null) {
                Spacer(Modifier.height(8.dp))
                Text(errorMsg!!, color = GreenLoopError, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { vm.signIn(emailOrPhone, password, isSignUp, onNewSignup, onExistingLogin) },
                enabled = !isBusy && emailOrPhone.isNotBlank() && password.isNotBlank(),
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
                    Text(if (isSignUp) "Create account & continue" else "Sign in")
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = GreenLoopPrimary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Brands never see your personal details.", style = MaterialTheme.typography.labelSmall, color = GreenLoopOnSurfaceVariant)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onOpenPrivacy) { Text("Privacy Policy") }
            Text("•", color = GreenLoopOnSurfaceVariant)
            TextButton(onClick = onOpenTerms) { Text("Terms & Conditions") }
        }
    }
}

// Screen 02: Consent
@Composable
fun ConsentScreen(
    vm: GreenLoopViewModel,
    onBack: () -> Unit,
    onAccepted: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit
) {
    val snap by vm.state.collectAsState()
    var proofStorage by remember(snap.profile.userId) { mutableStateOf(snap.profile.consentProofStorage) }
    var publicProfile by remember(snap.profile.userId) { mutableStateOf(snap.profile.consentPublicProfile) }
    var brandStats by remember(snap.profile.userId) { mutableStateOf(snap.profile.consentAggregatedBrandStats) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(
            title = "Your data, your choice",
            onBack = onBack,
            trailing = { StatusPill("Step 2 of 3", GreenLoopSurfaceContainer, GreenLoopOnSurfaceVariant) }
        )

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Choose what GreenLoop can store or share. You can change any of these anytime in Privacy settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = GreenLoopOnSurfaceVariant
            )

            ConsentToggleCard(
                title = "Store proof photos (Tier 2)",
                subtitle = "Kept in private storage with GPS and EXIF metadata stripped before upload.",
                checked = proofStorage,
                onCheckedChange = { proofStorage = it }
            )
            ConsentToggleCard(
                title = "Show public profile",
                subtitle = "Private by default. Only verified stats appear if you opt in later.",
                checked = publicProfile,
                onCheckedChange = { publicProfile = it }
            )
            ConsentToggleCard(
                title = "Share aggregated stats with brand",
                subtitle = "Brands only see combined totals, never your name, email, or phone.",
                checked = brandStats,
                onCheckedChange = { brandStats = it }
            )

            GreenLoopCard(containerColor = GreenLoopSurfaceContainer) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = GreenLoopPrimary)
                    Text(
                        "GDPR & DPDP compliant. You can export or delete your account data in one tap.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onOpenPrivacy) { Text("Read Privacy Policy") }
                    TextButton(onClick = onOpenTerms) { Text("Read Terms & Conditions") }
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { vm.saveConsent(proofStorage, publicProfile, brandStats, onAccepted) },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
            ) {
                Text("Accept & set up profile")
            }
        }
    }
}

@Composable
private fun ConsentToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    GreenLoopCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

// Screen 03: Profile Setup
@Composable
fun ProfileSetupScreen(
    vm: GreenLoopViewModel,
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    val snap by vm.state.collectAsState()
    var displayName by remember(snap.profile.userId) { mutableStateOf(snap.profile.displayName) }
    var handle by remember(snap.profile.userId) { mutableStateOf(snap.profile.handle) }
    var visibility by remember(snap.profile.userId) { mutableStateOf(snap.profile.visibility) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GreenLoopSurface)
            .verticalScroll(rememberScrollState())
    ) {
        GreenLoopTopBar(
            title = "Profile setup",
            onBack = onBack,
            trailing = { StatusPill("Step 3 of 3", GreenLoopSurfaceContainer, GreenLoopOnSurfaceVariant) }
        )

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "Pick how you appear if you join the community or leaderboard.",
                style = MaterialTheme.typography.bodyMedium,
                color = GreenLoopOnSurfaceVariant
            )

            GreenLoopCard {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display name") },
                    placeholder = { Text("Your name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' } },
                    label = { Text("Handle") },
                    placeholder = { Text("username") },
                    supportingText = { Text("Lowercase letters, numbers, and underscores only (min 3)") },
                    prefix = { Text("@") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            Text("Profile visibility", style = MaterialTheme.typography.titleMedium)
            listOf(
                Triple(ProfileVisibility.PRIVATE, "Private (default)", "Only you can see your stats and products"),
                Triple(ProfileVisibility.FOLLOWERS_ONLY, "Followers only", "Approved followers see verified stats"),
                Triple(ProfileVisibility.PUBLIC, "Public", "Visible to logged-in GreenLoop consumers")
            ).forEach { (opt, title, desc) ->
                GreenLoopCard(
                    modifier = Modifier.clickable { visibility = opt },
                    containerColor = if (visibility == opt) GreenLoopSuccessContainer else MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = visibility == opt, onClick = { visibility = opt })
                        Column(modifier = Modifier.padding(start = 6.dp)) {
                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(desc, style = MaterialTheme.typography.bodyMedium, color = GreenLoopOnSurfaceVariant)
                        }
                    }
                }
            }

            Button(
                onClick = {
                    vm.updateProfile(displayName, handle, snap.profile.bio, visibility) {
                        onDone()
                    }
                },
                enabled = displayName.isNotBlank() && handle.length >= 3,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = GreenLoopPrimary)
            ) {
                Text("Save profile & start scanning")
            }
        }
    }
}
