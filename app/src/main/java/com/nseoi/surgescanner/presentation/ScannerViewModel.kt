package com.nseoi.surgescanner.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nseoi.surgescanner.data.local.SecureCredentialStore
import com.nseoi.surgescanner.data.model.OiValueMetrics
import com.nseoi.surgescanner.data.remote.DhanScanApi
import com.nseoi.surgescanner.data.repo.FnoRow
import com.nseoi.surgescanner.data.repo.InstrumentMaster
import com.nseoi.surgescanner.domain.usecase.OiValueCalculator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ScanMode { LIVE, HISTORICAL }
enum class SortBy(val label: String) {
    OI_VALUE("OI Value"), OI_PCT("OI %"), OI_CHG("OI Chg"), PRICE_PCT("Price %")
}

data class ScannerUiState(
    val loadingMaster: Boolean = false,
    val rows: List<FnoRow> = emptyList(),
    val expiries: List<String> = emptyList(),
    val selectedExpiry: String? = null,
    val mode: ScanMode = ScanMode.LIVE,
    val running: Boolean = false,
    val status: String = "",
    val progress: Float = 0f,
    val histDays: Int = 1,
    val sortBy: SortBy = SortBy.OI_VALUE,
    val minPct: Double = 0.0,
    val liveResults: List<OiValueMetrics> = emptyList(),
    val histResults: List<OiValueMetrics> = emptyList()
)

class ScannerViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    private val store by lazy { SecureCredentialStore(app) }
    private var job: Job? = null

    init { loadMaster() }

    private fun creds(): Pair<String, String>? {
        val id = store.getClientId()
        val token = store.getAccessToken()
        return if (id.isNullOrBlank() || token.isNullOrBlank()) null else id to token
    }

    fun loadMaster() {
        viewModelScope.launch {
            _state.update { it.copy(loadingMaster = true, status = "Loading NSE F&O instrument list…") }
            try {
                val rows = InstrumentMaster.load(getApplication(), false)
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val expiries = rows.map { it.expiry }.distinct().filter { it >= today }.sorted()
                _state.update {
                    it.copy(
                        loadingMaster = false, rows = rows, expiries = expiries,
                        selectedExpiry = it.selectedExpiry?.takeIf { s -> s in expiries } ?: expiries.firstOrNull(),
                        status = "Ready. ${rows.count { r -> r.futSecurityId != null && r.expiry == expiries.firstOrNull() }} stock futures loaded."
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(loadingMaster = false, status = "Instrument list error: ${e.message}") }
            }
        }
    }

    fun selectExpiry(e: String) { stop(); _state.update { it.copy(selectedExpiry = e, liveResults = emptyList(), histResults = emptyList()) } }
    fun setMode(m: ScanMode) { stop(); _state.update { it.copy(mode = m) } }
    fun setHistDays(d: Int) = _state.update { it.copy(histDays = d) }
    fun setSort(s: SortBy) = _state.update { it.copy(sortBy = s) }
    fun setMinPct(p: Double) = _state.update { it.copy(minPct = p) }

    fun stop() {
        job?.cancel()
        job = null
        _state.update { it.copy(running = false) }
    }

    private fun futures(): List<FnoRow> {
        val s = _state.value
        return s.rows.filter { it.expiry == s.selectedExpiry && it.futSecurityId != null }
    }

    private fun setStatus(msg: String) = _state.update { it.copy(status = msg) }

    fun startLive() {
        val c = creds() ?: return setStatus("Connect Dhan credentials in Settings first.")
        val list = futures()
        if (list.isEmpty()) return setStatus("No stock futures for the selected expiry.")
        job?.cancel()
        _state.update { it.copy(running = true, mode = ScanMode.LIVE, liveResults = emptyList(), status = "Capturing baseline…") }
        val byId = list.associateBy { it.futSecurityId!! }
        job = viewModelScope.launch {
            val base = HashMap<String, Pair<Long, Double>>()
            var first = true
            val clock = SimpleDateFormat("HH:mm:ss", Locale.US)
            while (isActive) {
                val res = DhanScanApi.quote(c.first, c.second, byId.keys.toList())
                res.onSuccess { q ->
                    val out = ArrayList<OiValueMetrics>()
                    for ((id, d) in q) {
                        val row = byId[id] ?: continue
                        val b = base.getOrPut(id) { d.oi to d.ltp }
                        out.add(
                            OiValueCalculator.calculate(
                                securityId = id, tradingSymbol = "${row.underlying} FUT",
                                underlying = row.underlying, expiry = row.expiry,
                                strike = null, optionType = null,
                                currentOi = d.oi, previousOi = b.first,
                                currentLtp = d.ltp, previousLtp = b.second,
                                volume = d.volume, lotSize = row.lotSize, timeframe = "live"
                            )
                        )
                    }
                    val msg = if (first) "Baseline captured. Changes are shown since scan start; refresh every 5s."
                    else "Live – updated ${clock.format(Date())} (change since scan start)"
                    first = false
                    _state.update { it.copy(liveResults = out, status = msg) }
                }.onFailure { e -> setStatus("Error: ${e.message}") }
                delay(5000)
            }
        }
    }

    fun runHistorical() {
        val c = creds() ?: return setStatus("Connect Dhan credentials in Settings first.")
        val list = futures()
        if (list.isEmpty()) return setStatus("No stock futures for the selected expiry.")
        val s = _state.value
        val days = s.histDays
        val code = maxOf(0, s.expiries.indexOf(s.selectedExpiry))
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val from = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -25) }.time.let { fmt.format(it) }
        val to = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }.time.let { fmt.format(it) }
        job?.cancel()
        _state.update { it.copy(running = true, mode = ScanMode.HISTORICAL, histResults = emptyList(), progress = 0f, status = "Historical scan started…") }
        job = viewModelScope.launch {
            val out = ArrayList<OiValueMetrics>()
            var fails = 0
            var lastErr = ""
            var done = 0
            for (row in list) {
                if (!isActive) break
                DhanScanApi.dailyHistory(c.first, c.second, row.futSecurityId!!, code, from, to)
                    .onSuccess { cs ->
                        val n = cs.close.size
                        val ref = n - 1 - days
                        if (n > 0 && ref >= 0 && cs.oi.size == n) {
                            out.add(
                                OiValueCalculator.calculate(
                                    securityId = row.futSecurityId, tradingSymbol = "${row.underlying} FUT",
                                    underlying = row.underlying, expiry = row.expiry,
                                    strike = null, optionType = null,
                                    currentOi = cs.oi[n - 1], previousOi = cs.oi[ref],
                                    currentLtp = cs.close[n - 1], previousLtp = cs.close[ref],
                                    volume = 0L, lotSize = row.lotSize, timeframe = "${days}D"
                                )
                            )
                        } else fails++
                    }
                    .onFailure { fails++; lastErr = it.message ?: "" }
                done++
                if (done % 3 == 0 || done == list.size) {
                    _state.update {
                        it.copy(
                            progress = done.toFloat() / list.size, histResults = out.toList(),
                            status = "Scanning $done/${list.size}… ${out.size} ok, $fails failed"
                        )
                    }
                }
                if (fails >= 5 && out.isEmpty()) break
                delay(250) // Data API limit ≈ 5 req/sec
            }
            _state.update {
                it.copy(
                    running = false, histResults = out.toList(),
                    status = "Done: ${out.size} stocks, $fails failed." + if (lastErr.isNotEmpty()) " Last error: $lastErr" else ""
                )
            }
        }
    }
}
