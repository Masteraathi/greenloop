package com.greenloop.ui.leaderboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenloop.ui.components.GreenCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.theme.MonoMetricStyle
import com.greenloop.ui.theme.SuccessGreen
import com.greenloop.viewmodel.SocialViewModel

/** Screen #20: Monthly Leaderboard (opt-in users only) */
@Composable
fun LeaderboardScreen(
    vm: SocialViewModel,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.loadLeaderboard() }

    Scaffold(topBar = { GreenLoopTopBar("Leaderboard • ${state.leaderboard.period}", onBack = onBack) }) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    "Monthly Green Score ranking (opt-in users with >=2 verified events and 0 flags).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(state.leaderboard.items) { entry ->
                GreenCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("#${entry.rank}", style = MonoMetricStyle)
                            Column {
                                TextButton(onClick = { onOpenProfile(entry.user_id) }, contentPadding = PaddingValues(0.dp)) {
                                    Text(entry.display_name, style = MaterialTheme.typography.titleMedium)
                                }
                                Text("@${entry.handle} • ${entry.verified_events_count} verified", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text("${"%.3f".format(entry.score_co2e_kg)} kg", style = MonoMetricStyle.copy(color = SuccessGreen))
                    }
                }
            }
        }
    }
}
