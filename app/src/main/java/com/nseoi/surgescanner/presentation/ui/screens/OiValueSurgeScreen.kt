package com.nseoi.surgescanner.presentation.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun OiValueSurgeScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("OI Value Surge Scanner", style = MaterialTheme.typography.headlineSmall)
            Text("Top rankings by OI Increase Quantity, OI × LTP Proxy, Lot-Adjusted Value, Momentum, Turnover.")
            Text("All calculations implemented in OiValueCalculator.")
        }
    }
}
