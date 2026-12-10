package com.greenloop.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.greenloop.ui.components.GreenCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.viewmodel.AuthViewModel

/** Screen #1: Welcome / Login */
@Composable
fun WelcomeLoginScreen(
    vm: AuthViewModel,
    onAuthenticated: (hasProfile: Boolean) -> Unit,
) {
    val state by vm.state.collectAsState()
    var isSignUp by remember { mutableStateOf(false) }
    var identifier by remember { mutableStateOf("aathi@example.com") }
    var password by remember { mutableStateOf("greenloop123") }
    var fullName by remember { mutableStateOf("") }

    Scaffold { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Eco, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("GreenLoop", style = MaterialTheme.typography.headlineMedium)
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Text("Step 1 of 3", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                GreenCard {
                    Text("Turn product care into verified impact", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Sign in with one account for repairs, cold washes, returns, and rewards.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                GreenCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = !isSignUp,
                            onClick = { isSignUp = false },
                            label = { Text("Sign in") },
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = isSignUp,
                            onClick = { isSignUp = true },
                            label = { Text("Create account") },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (isSignUp) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Name (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = identifier,
                        onValueChange = { identifier = it },
                        label = { Text("Email or phone") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password or OTP") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(
                        onClick = {
                            if (isSignUp) {
                                vm.register(identifier, password, fullName.ifBlank { null }) { onAuthenticated(false) }
                            } else {
                                vm.login(identifier, password, onAuthenticated)
                            }
                        },
                        enabled = !state.loading,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text(if (state.loading) "Please wait..." else "Continue to consent")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text("Brands never see your personal details.", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** Screen #2: Consent */
@Composable
fun ConsentScreen(
    vm: AuthViewModel,
    onContinue: () -> Unit,
) {
    val state by vm.state.collectAsState()
    var proofOptIn by remember { mutableStateOf(true) }
    var publicProfileOptIn by remember { mutableStateOf(false) }
    var leaderboardOptIn by remember { mutableStateOf(false) }

    Scaffold(topBar = { GreenLoopTopBar("Data consent") }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Your data, your choice", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Choose what you want to store or share. You can change these anytime in Privacy Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            GreenCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Store verification proofs", style = MaterialTheme.typography.titleMedium)
                        Text("GPS and EXIF are stripped on-device before upload.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = proofOptIn, onCheckedChange = { proofOptIn = it })
                }
                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Community profile visibility", style = MaterialTheme.typography.titleMedium)
                        Text("Allow followers or logged-in consumers to see verified stats.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = publicProfileOptIn, onCheckedChange = { publicProfileOptIn = it })
                }
                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Monthly Green Score leaderboard", style = MaterialTheme.typography.titleMedium)
                        Text("Opt in to appear in monthly verified rankings.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = leaderboardOptIn, onCheckedChange = { leaderboardOptIn = it })
                }
            }

            Button(
                onClick = { vm.saveConsent(proofOptIn, publicProfileOptIn, leaderboardOptIn, onContinue) },
                enabled = !state.loading,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Save consent & continue")
            }
        }
    }
}

/** Screen #3: Profile Setup */
@Composable
fun ProfileSetupScreen(
    vm: AuthViewModel,
    onDone: () -> Unit,
) {
    val state by vm.state.collectAsState()
    var displayName by remember { mutableStateOf("Aathi") }
    var handle by remember { mutableStateOf("aathi_eco") }
    var visibility by remember { mutableStateOf("private") }

    Scaffold(topBar = { GreenLoopTopBar("Profile setup") }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Set up your profile", style = MaterialTheme.typography.headlineLarge)
            GreenCard {
                OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text("Handle (@username)") }, modifier = Modifier.fillMaxWidth())

                Text("Profile visibility (default: Private)", style = MaterialTheme.typography.titleMedium)
                listOf("private" to "Private (only you)", "followers" to "Followers only", "public" to "Public").forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = visibility == key, onClick = { visibility = key })
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = { vm.setupProfile(handle, displayName, visibility, onDone) },
                enabled = !state.loading,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Finish setup")
            }
        }
    }
}
