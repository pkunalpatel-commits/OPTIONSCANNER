package com.nseoi.surgescanner.presentation.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nseoi.surgescanner.data.local.SecureCredentialStore

@Composable
fun HomeDashboardScreen(onConnect: () -> Unit = {}, onOpenInstruments: () -> Unit = {}) {
    val context = LocalContext.current
    val hasCreds = remember { SecureCredentialStore(context).hasCredentials() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("NSE OI Surge Scanner Pro", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Scaffold – Connect Dhan credentials in Settings to begin.",
            style = MaterialTheme.typography.bodyMedium
        )

        Button(onClick = onConnect, modifier = Modifier.fillMaxWidth()) {
            Text(if (hasCreds) "Data API: credentials saved – Test / Reconnect" else "Connect Data API")
        }
        OutlinedButton(onClick = onOpenInstruments, modifier = Modifier.fillMaxWidth()) {
            Text("Browse NSE F&O Stocks & Expiries")
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Status", style = MaterialTheme.typography.titleMedium)
                Text("WebSocket: Not connected")
                Text("Instruments loaded: 0")
                Text("Live monitored: 0")
                Text("Subscription coverage: shown after connect")
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Dhan Limits (enforced)", style = MaterialTheme.typography.titleMedium)
                Text("• Max 5 WebSocket connections")
                Text("• Max 5,000 instruments / connection")
                Text("• Max 100 instruments / subscribe message")
                Text("• Prefer WS Full/Quote packets for OI over REST Option Chain")
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Important Labels", style = MaterialTheme.typography.titleMedium)
                Text("OI × LTP = Analytical proxy only. Never labelled as exchange turnover.")
                Text("Actual / Estimated Turnover are shown separately when available.")
            }
        }
    }
}
