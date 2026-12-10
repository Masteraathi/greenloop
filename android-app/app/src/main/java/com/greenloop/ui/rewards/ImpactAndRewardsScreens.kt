package com.greenloop.ui.rewards

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenloop.ui.components.GreenCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.theme.MonoMetricStyle
import com.greenloop.ui.theme.SuccessGreen
import com.greenloop.viewmodel.ImpactViewModel

/** Screen #10: Rewards */
@Composable
fun RewardsScreen(
    vm: ImpactViewModel,
    onBack: () -> Unit,
    onRedeem: () -> Unit,
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.refreshAll() }

    Scaffold(topBar = { GreenLoopTopBar("Rewards", onBack = onBack) }) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GreenCard {
                    Text("Available balance", style = MaterialTheme.typography.labelSmall)
                    Text("${state.rewards.balance_points} pts", style = MaterialTheme.typography.displayLarge)
                    Button(onClick = onRedeem, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                        Text("Redeem points for discounts")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Points history", style = MaterialTheme.typography.titleMedium)
            }
            items(state.rewards.history) { row ->
                GreenCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(row.reason, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            text = if (row.delta_points >= 0) "+${row.delta_points} pts" else "${row.delta_points} pts",
                            style = MonoMetricStyle.copy(color = if (row.delta_points >= 0) SuccessGreen else MaterialTheme.colorScheme.error),
                        )
                    }
                }
            }
        }
    }
}

/** Screen #11: My Impact */
@Composable
fun ImpactScreen(
    vm: ImpactViewModel,
    onOpenRewards: () -> Unit,
    onOpenProofStatus: () -> Unit,
    onOpenShareCard: () -> Unit,
) {
    val state by vm.state.collectAsState()
    var showMethodology by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refreshAll() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 96.dp),
    ) {
        GreenLoopTopBar(
            title = "My impact",
            pointsBadge = state.rewards.balance_points,
            onPointsClick = onOpenRewards,
        )
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            GreenCard {
                Text("Verified CO2e avoided", style = MaterialTheme.typography.labelSmall)
                Text(
                    "${"%.3f".format(state.impact.total_verified_co2e_kg)} kg CO2e",
                    style = MaterialTheme.typography.displayLarge.copy(color = SuccessGreen),
                )
                Text(
                    "${state.impact.verified_actions_count} verified • ${state.impact.pending_actions_count} pending • Factor ${state.impact.active_factor_version}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenProofStatus, shape = CircleShape) { Text("Proof status") }
                    Button(onClick = onOpenShareCard, shape = CircleShape) { Text("Share card") }
                }
            }

            Text("Verified breakdown", style = MaterialTheme.typography.titleMedium)
            state.impact.by_action.forEach { bucket ->
                GreenCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(bucket.action_type.replace('_', ' '), style = MaterialTheme.typography.titleMedium)
                            Text("${bucket.count} verified actions", style = MaterialTheme.typography.labelSmall)
                        }
                        Text("${"%.3f".format(bucket.co2e_kg)} kg", style = MonoMetricStyle.copy(color = SuccessGreen))
                    }
                }
            }

            GreenCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("How was this calculated?", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showMethodology = !showMethodology }) {
                        Text(if (showMethodology) "Hide" else "Show")
                    }
                }
                if (showMethodology) {
                    state.impact.methodology_notes.forEach { note ->
                        Text("• $note", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** Screen #23: Share Impact Card */
@Composable
fun ShareImpactCardScreen(
    vm: ImpactViewModel,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsState()
    var includeCo2e by remember { mutableStateOf(true) }
    var includeCount by remember { mutableStateOf(true) }
    var shared by remember { mutableStateOf(false) }

    Scaffold(topBar = { GreenLoopTopBar("Share impact card", onBack = onBack) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GreenCard {
                Text("GreenLoop Verified Impact", style = MaterialTheme.typography.titleLarge)
                if (includeCo2e) {
                    Text("${"%.3f".format(state.impact.total_verified_co2e_kg)} kg CO2e saved", style = MaterialTheme.typography.headlineLarge.copy(color = SuccessGreen))
                }
                if (includeCount) {
                    Text("${state.impact.verified_actions_count} verified circular actions", style = MaterialTheme.typography.bodyLarge)
                }
                Text("Factor version: ${state.impact.active_factor_version}", style = MaterialTheme.typography.labelSmall)
            }
            GreenCard {
                Text("Choose what to include", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeCo2e, onCheckedChange = { includeCo2e = it })
                    Text("Verified CO2e total")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeCount, onCheckedChange = { includeCount = it })
                    Text("Verified action count")
                }
            }
            if (shared) {
                Text("Impact card ready to share!", color = SuccessGreen)
            }
            Button(onClick = { shared = true }, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Generate & Share Card")
            }
        }
    }
}

/** Screen #24: Reward Redemption */
@Composable
fun RewardRedemptionScreen(
    vm: ImpactViewModel,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.refreshAll() }

    Scaffold(topBar = { GreenLoopTopBar("Redeem points", onBack = onBack) }) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                state.message?.let {
                    GreenCard { Text(it, color = SuccessGreen) }
                }
            }
            items(state.offers) { offer ->
                GreenCard {
                    Text(offer.brand_name, style = MaterialTheme.typography.labelSmall)
                    Text(offer.title, style = MaterialTheme.typography.titleLarge)
                    Text(offer.description, style = MaterialTheme.typography.bodyMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${offer.points_cost} pts", style = MonoMetricStyle)
                        Button(
                            onClick = { vm.redeem(offer.id) },
                            enabled = state.rewards.balance_points >= offer.points_cost,
                            shape = CircleShape,
                        ) {
                            Text("Redeem")
                        }
                    }
                }
            }
        }
    }
}
