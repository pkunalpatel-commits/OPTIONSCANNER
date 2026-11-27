package com.nseoi.surgescanner.presentation.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nseoi.surgescanner.data.repo.FnoRow
import com.nseoi.surgescanner.data.repo.InstrumentMaster
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class InstrumentsUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val rows: List<FnoRow> = emptyList(),
    val expiries: List<String> = emptyList(),
    val selectedExpiry: String? = null,
    val query: String = ""
)

class InstrumentsViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(InstrumentsUiState())
    val state: StateFlow<InstrumentsUiState> = _state.asStateFlow()

    init { load(false) }

    fun load(force: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val rows = InstrumentMaster.load(getApplication(), force).rows
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val expiries = rows.map { it.expiry }.distinct().filter { it >= today }.sorted()
                _state.update {
                    it.copy(
                        loading = false,
                        rows = rows,
                        expiries = expiries,
                        selectedExpiry = it.selectedExpiry?.takeIf { s -> s in expiries } ?: expiries.firstOrNull()
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Failed to load instruments") }
            }
        }
    }

    fun selectExpiry(expiry: String) = _state.update { it.copy(selectedExpiry = expiry) }
    fun setQuery(q: String) = _state.update { it.copy(query = q) }
}

@Composable
fun InstrumentsScreen(vm: InstrumentsViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }

    val visible = remember(s.rows, s.selectedExpiry, s.query) {
        s.rows
            .filter { it.expiry == s.selectedExpiry }
            .filter { s.query.isBlank() || it.underlying.contains(s.query.trim(), ignoreCase = true) }
            .sortedBy { it.underlying }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("NSE F&O Stock Instruments", style = MaterialTheme.typography.headlineSmall)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { menuOpen = true },
                    enabled = s.expiries.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Expiry: ${s.selectedExpiry ?: "-"}") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    s.expiries.forEach { e ->
                        DropdownMenuItem(
                            text = { Text(e) },
                            onClick = { vm.selectExpiry(e); menuOpen = false }
                        )
                    }
                }
            }
            Button(onClick = { vm.load(true) }, enabled = !s.loading) { Text("Refresh") }
        }

        OutlinedTextField(
            value = s.query,
            onValueChange = vm::setQuery,
            label = { Text("Search symbol") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        when {
            s.loading -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Loading instrument master…")
            }
            s.error != null -> Text(s.error!!, color = MaterialTheme.colorScheme.error)
            else -> Text("${visible.size} stocks for ${s.selectedExpiry ?: "-"}", style = MaterialTheme.typography.bodySmall)
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(visible, key = { it.expiry + it.underlying }) { r ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(r.underlying, style = MaterialTheme.typography.titleMedium)
                            Text("Lot ${r.lotSize}", style = MaterialTheme.typography.bodySmall)
                        }
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                            Text("FUT id: ${r.futSecurityId ?: "-"}", style = MaterialTheme.typography.bodySmall)
                            Text("${r.optionCount} option contracts", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
