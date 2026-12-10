package com.greenloop.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenloop.data.model.ConsentDto
import com.greenloop.ui.components.GreenCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.viewmodel.ImpactViewModel

/** Screen #12: Privacy Settings */
@Composable
fun PrivacySettingsScreen(
    vm: ImpactViewModel,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onAccountDeleted: () -> Unit,
) {
    val state by vm.state.collectAsState()
    var proofOptIn by remember(state.consent) { mutableStateOf(state.consent.proof_storage_opt_in) }
    var publicOptIn by remember(state.consent) { mutableStateOf(state.consent.public_profile_opt_in) }
    var leaderboardOptIn by remember(state.consent) { mutableStateOf(state.consent.leaderboard_opt_in) }

    LaunchedEffect(Unit) { vm.refreshAll() }

    Scaffold(topBar = { GreenLoopTopBar("Privacy settings", onBack = onBack) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            state.message?.let { GreenCard { Text(it) } }
            GreenCard {
                Text("Profile visibility: ${state.visibility}", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = onEditProfile, shape = CircleShape) {
                    Text("Change profile visibility")
                }
            }
            GreenCard {
                Text("Consent preferences", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Proof storage")
                    Switch(checked = proofOptIn, onCheckedChange = { proofOptIn = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Public community profile")
                    Switch(checked = publicOptIn, onCheckedChange = { publicOptIn = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Monthly leaderboard opt-in")
                    Switch(checked = leaderboardOptIn, onCheckedChange = { leaderboardOptIn = it })
                }
                Button(
                    onClick = { vm.updatePrivacy(ConsentDto(proofOptIn, publicOptIn, leaderboardOptIn)) },
                    shape = CircleShape,
                ) {
                    Text("Save preferences")
                }
            }
            GreenCard {
                Text("Your data", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = { vm.exportData() }, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                    Text("Export my data (JSON)")
                }
                Button(
                    onClick = { vm.deleteAccount(onAccountDeleted) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Delete account")
                }
            }
        }
    }
}

/** Screen #25: Notifications */
@Composable
fun NotificationsScreen(
    vm: ImpactViewModel,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.refreshAll() }

    Scaffold(topBar = { GreenLoopTopBar("Notifications", onBack = onBack) }) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(state.notifications) { item ->
                GreenCard {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(item.body, style = MaterialTheme.typography.bodyMedium)
                    Text(item.category, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
