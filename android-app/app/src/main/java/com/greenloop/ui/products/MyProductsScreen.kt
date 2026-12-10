package com.greenloop.ui.products

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenloop.ui.components.GreenCard
import com.greenloop.ui.components.GreenLoopTopBar
import com.greenloop.ui.components.StatusPill
import com.greenloop.ui.theme.MonoMetricStyle
import com.greenloop.ui.theme.SuccessGreen
import com.greenloop.viewmodel.ProductsViewModel

/** Screen #21: My Products & Lifecycle Timeline */
@Composable
fun MyProductsScreen(
    vm: ProductsViewModel,
    onBack: () -> Unit,
) {
    val products by vm.products.collectAsState()
    LaunchedEffect(Unit) { vm.load() }

    Scaffold(topBar = { GreenLoopTopBar("My products", onBack = onBack) }) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(products) { prod ->
                GreenCard {
                    Text(prod.name, style = MaterialTheme.typography.titleLarge)
                    Text("${prod.brand_name} • ${prod.qr_code}", style = MaterialTheme.typography.labelSmall)
                    Text(
                        "${prod.actions_count} actions • ${"%.3f".format(prod.verified_co2e_kg)} kg verified CO2e",
                        style = MonoMetricStyle.copy(color = SuccessGreen),
                    )
                    HorizontalDivider()
                    prod.timeline.forEach { step ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${step.action_type} (${step.co2e_kg} kg)", style = MaterialTheme.typography.bodyMedium)
                            StatusPill(step.status)
                        }
                    }
                }
            }
        }
    }
}
