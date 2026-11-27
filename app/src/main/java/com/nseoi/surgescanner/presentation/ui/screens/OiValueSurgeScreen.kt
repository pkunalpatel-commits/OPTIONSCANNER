package com.nseoi.surgescanner.presentation.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nseoi.surgescanner.presentation.ScanMode
import com.nseoi.surgescanner.presentation.ScannerViewModel
import com.nseoi.surgescanner.presentation.SortBy

/** Top contracts ranked by OI×LTP proxy from the latest scan (run it on the OI Scanner tab). */
@Composable
fun OiValueSurgeScreen(vm: ScannerViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    val results = remember(s.mode, s.liveResults, s.histResults) {
        sortFilter(if (s.mode == ScanMode.LIVE) s.liveResults else s.histResults, SortBy.OI_VALUE, 0.0).take(50)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("OI Value Surge – Top 50", style = MaterialTheme.typography.headlineSmall) }
        item {
            Text(
                if (results.isEmpty()) "No results yet. Run a Live or Historical scan on the OI Scanner tab."
                else "Ranked by |OI change × LTP| (${if (s.mode == ScanMode.LIVE) "live, since scan start" else "historical"}). Analytical proxy, not turnover.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        items(results, key = { it.securityId }) { MetricCard(it) }
    }
}
