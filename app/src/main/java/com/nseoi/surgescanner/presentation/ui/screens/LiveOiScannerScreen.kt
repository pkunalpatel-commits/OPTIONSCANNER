package com.nseoi.surgescanner.presentation.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nseoi.surgescanner.presentation.Instr
import com.nseoi.surgescanner.presentation.ScanMode
import com.nseoi.surgescanner.presentation.ScannerViewModel
import com.nseoi.surgescanner.presentation.SortBy

@Composable
fun LiveOiScannerScreen(vm: ScannerViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    val results = remember(s.mode, s.liveResults, s.histResults, s.sortBy, s.minPct, s.optSide, s.instr) {
        sortFilter(if (s.mode == ScanMode.LIVE) s.liveResults else s.histResults, s.sortBy, s.minPct, if (s.instr == Instr.OPT) s.optSide else null)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("NSE F&O Stock OI Scanner", style = MaterialTheme.typography.headlineSmall) }

        item {
            Box {
                OutlinedButton(
                    onClick = { menuOpen = true },
                    enabled = s.expiries.isNotEmpty() && !s.running,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Expiry: ${s.selectedExpiry ?: "-"}") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    s.expiries.forEach { e ->
                        DropdownMenuItem(text = { Text(e) }, onClick = { vm.selectExpiry(e); menuOpen = false })
                    }
                }
            }
        }

        item {
            TabRow(selectedTabIndex = if (s.mode == ScanMode.LIVE) 0 else 1) {
                Tab(selected = s.mode == ScanMode.LIVE, onClick = { vm.setMode(ScanMode.LIVE) }, text = { Text("Live Scan") })
                Tab(selected = s.mode == ScanMode.HISTORICAL, onClick = { vm.setMode(ScanMode.HISTORICAL) }, text = { Text("Historical Scan") })
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = s.instr == Instr.FUT, onClick = { vm.setInstr(Instr.FUT) }, enabled = !s.running, label = { Text("Futures") })
                FilterChip(selected = s.instr == Instr.OPT, onClick = { vm.setInstr(Instr.OPT) }, enabled = !s.running, label = { Text("Options") })
            }
        }

        if (s.instr == Instr.OPT) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = s.optUnderlying,
                        onValueChange = vm::setOptUnderlying,
                        label = { Text("Stock symbol (blank = all stocks)") },
                        singleLine = true,
                        enabled = !s.running,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 5, 10).forEach { n ->
                            FilterChip(selected = s.strikeRange == n, onClick = { vm.setStrikeRange(n) }, enabled = !s.running, label = { Text("ATM ±$n strikes") })
                        }
                        listOf<String?>(null, "CE", "PE").forEach { side ->
                            FilterChip(selected = s.optSide == side, onClick = { vm.setOptSide(side) }, enabled = !s.running, label = { Text(side ?: "CE+PE") })
                        }
                    }
                }
            }
        }

        item {
            if (s.mode == ScanMode.LIVE) {
                Button(
                    onClick = { if (s.running) vm.stop() else vm.startLive() },
                    enabled = !s.loadingMaster,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (s.running) "■  Stop Scan" else "▶  Start Live Scan") }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Compare with:", modifier = Modifier.align(androidx.compose.ui.Alignment.CenterVertically))
                        listOf(1, 3, 5).forEach { d ->
                            FilterChip(
                                selected = s.histDays == d,
                                onClick = { vm.setHistDays(d) },
                                enabled = !s.running,
                                label = { Text("${d}D ago") }
                            )
                        }
                    }
                    Button(
                        onClick = { if (s.running) vm.stop() else vm.runHistorical() },
                        enabled = !s.loadingMaster,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (s.running) "■  Stop Scan" else "▶  Run Historical Scan") }
                    if (s.running) LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortBy.values().forEach { sb ->
                    FilterChip(selected = s.sortBy == sb, onClick = { vm.setSort(sb) }, label = { Text(sb.label) })
                }
                listOf(0.0, 2.0, 5.0).forEach { p ->
                    FilterChip(
                        selected = s.minPct == p, onClick = { vm.setMinPct(p) },
                        label = { Text(if (p == 0.0) "All OI%" else "|OI%| ≥ ${p.toInt()}") }
                    )
                }
            }
        }

        if (s.status.isNotEmpty()) item { Text(s.status, style = MaterialTheme.typography.bodySmall) }
        item { Text("OI×LTP is an analytical proxy, not exchange turnover.", style = MaterialTheme.typography.labelSmall) }

        items(results, key = { it.securityId }) { MetricCard(it) }
    }
}
