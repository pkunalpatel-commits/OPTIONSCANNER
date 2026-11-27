package com.nseoi.surgescanner.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nseoi.surgescanner.data.local.SecureCredentialStore
import com.nseoi.surgescanner.data.model.OiValueMetrics
import com.nseoi.surgescanner.data.remote.DhanScanApi
import com.nseoi.surgescanner.data.repo.FnoRow
import com.nseoi.surgescanner.data.repo.InstrumentMaster
import com.nseoi.surgescanner.data.repo.OptContract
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class ScanMode { LIVE, HISTORICAL }
enum class Instr { FUT, OPT }
enum class SortBy(val label: String) {
    OI_VALUE("OI Value"), OI_PCT("OI %"), OI_CHG("OI Chg"), PRICE_PCT("Price %")
}

data class ScanTarget(
    val secId: String, val underlying: String, val expiry: String, val lot: Int,
    val instrument: String, val strike: Double?, val optType: String?
)

data class ScannerUiState(
    val loadingMaster: Boolean = false,
    val rows: List<FnoRow> = emptyList(),
    val options: List<OptContract> = emptyList(),
    val expiries: List<String> = emptyList(),
    val selectedExpiry: String? = null,
    val mode: ScanMode = ScanMode.LIVE,
    val instr: Instr = Instr.FUT,
    val strikeRange: Int = 5,
    val optSide: String? = null,
    val optUnderlying: String = "",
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
                val data = InstrumentMaster.load(getApplication(), false)
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val expiries = data.rows.map { it.expiry }.distinct().filter { it >= today }.sorted()
                _state.update {
                    it.copy(
                        loadingMaster = false, rows = data.rows, options = data.options, expiries = expiries,
                        selectedExpiry = it.selectedExpiry?.takeIf { s -> s in expiries } ?: expiries.firstOrNull(),
                        status = "Ready: ${data.rows.map { r -> r.underlying }.distinct().size} F&O stocks, ${data.options.size} option contracts."
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(loadingMaster = false, status = "Instrument list error: ${e.message}") }
            }
        }
    }

    fun selectExpiry(e: String) { stop(); _state.update { it.copy(selectedExpiry = e, liveResults = emptyList(), histResults = emptyList()) } }
    fun setMode(m: ScanMode) { stop(); _state.update { it.copy(mode = m) } }
    fun setInstr(i: Instr) { stop(); _state.update { it.copy(instr = i, liveResults = emptyList(), histResults = emptyList()) } }
    fun setHistDays(d: Int) = _state.update { it.copy(histDays = d) }
    fun setSort(s: SortBy) = _state.update { it.copy(sortBy = s) }
    fun setMinPct(p: Double) = _state.update { it.copy(minPct = p) }
    fun setStrikeRange(n: Int) = _state.update { it.copy(strikeRange = n) }
    fun setOptSide(side: String?) = _state.update { it.copy(optSide = side) }
    fun setOptUnderlying(u: String) = _state.update { it.copy(optUnderlying = u) }

    fun stop() {
        job?.cancel()
        job = null
        _state.update { it.copy(running = false) }
    }

    private fun setStatus(msg: String) = _state.update { it.copy(status = msg) }

    private fun futures(): List<FnoRow> {
        val s = _state.value
        return s.rows.filter { it.expiry == s.selectedExpiry && it.futSecurityId != null }
    }

    /** Futures: all stock futures. Options: ATM ± N strikes (CE+PE) for each stock, ATM from the futures LTP. */
    private suspend fun buildTargets(c: Pair<String, String>): List<ScanTarget> {
        val s = _state.value
        val futs = futures()
        if (s.instr == Instr.FUT) {
            return futs.map { ScanTarget(it.futSecurityId!!, it.underlying, it.expiry, it.lotSize, "FUTSTK", null, null) }
        }
        val filter = s.optUnderlying.trim()
        val chosenFuts = futs.filter { filter.isEmpty() || it.underlying.equals(filter, ignoreCase = true) }
        if (chosenFuts.isEmpty()) throw IllegalStateException("No stock '$filter' with futures for this expiry")
        val spots = DhanScanApi.quote(c.first, c.second, chosenFuts.map { it.futSecurityId!! }).getOrThrow()
        val byUnderlying = s.options.filter { it.expiry == s.selectedExpiry }.groupBy { it.underlying }
        val out = ArrayList<ScanTarget>()
        for (f in chosenFuts) {
            val spot = spots[f.futSecurityId!!]?.ltp ?: continue
            if (spot <= 0.0) continue
            val contracts = byUnderlying[f.underlying] ?: continue
            val strikes = contracts.map { it.strike }.distinct().sorted()
            if (strikes.isEmpty()) continue
            val atm = strikes.indices.minByOrNull { abs(strikes[it] - spot) } ?: continue
            val lo = max(0, atm - s.strikeRange)
            val hi = min(strikes.size - 1, atm + s.strikeRange)
            val wanted = strikes.subList(lo, hi + 1).toSet()
            for (o in contracts) {
                if (o.strike in wanted && (s.optSide == null || o.type == s.optSide)) {
                    out.add(ScanTarget(o.secId, o.underlying, o.expiry, o.lot, "OPTSTK", o.strike, o.type))
                }
            }
        }
        return out
    }

    private fun label(t: ScanTarget) =
        if (t.strike != null) "${t.underlying} ${t.strike} ${t.optType}" else "${t.underlying} FUT"

    fun startLive() {
        val c = creds() ?: return setStatus("Connect Dhan credentials in Settings first.")
        if (_state.value.selectedExpiry == null) return setStatus("Instrument list not loaded yet.")
        job?.cancel()
        _state.update { it.copy(running = true, mode = ScanMode.LIVE, liveResults = emptyList(), status = "Preparing contracts…") }
        job = viewModelScope.launch {
            val targets = try {
                buildTargets(c)
            } catch (e: Exception) {
                _state.update { it.copy(running = false, status = "Error: ${e.message}") }
                return@launch
            }
            if (targets.isEmpty()) {
                _state.update { it.copy(running = false, status = "No contracts to scan.") }
                return@launch
            }
            val byId = targets.associateBy { it.secId }
            val chunks = targets.map { it.secId }.chunked(1000)
            val base = HashMap<String, Pair<Long, Double>>()
            var first = true
            val clock = SimpleDateFormat("HH:mm:ss", Locale.US)
            while (isActive) {
                val merged = HashMap<String, DhanScanApi.Quote>()
                var err: String? = null
                for ((i, ch) in chunks.withIndex()) {
                    if (!isActive) break
                    DhanScanApi.quote(c.first, c.second, ch)
                        .onSuccess { merged.putAll(it) }
                        .onFailure { err = it.message }
                    if (i < chunks.size - 1) delay(1100)
                }
                if (merged.isEmpty()) {
                    setStatus("Error: ${err ?: "no data"}")
                } else {
                    val out = ArrayList<OiValueMetrics>()
                    for ((id, d) in merged) {
                        val t = byId[id] ?: continue
                        val b = base.getOrPut(id) { d.oi to d.ltp }
                        if (d.oi == 0L && b.first == 0L) continue
                        out.add(
                            OiValueCalculator.calculate(
                                securityId = id, tradingSymbol = label(t), underlying = t.underlying,
                                expiry = t.expiry, strike = t.strike, optionType = t.optType,
                                currentOi = d.oi, previousOi = b.first,
                                currentLtp = d.ltp, previousLtp = b.second,
                                volume = d.volume, lotSize = t.lot, timeframe = "live"
                            )
                        )
                    }
                    val msg = if (first) "Baseline captured for ${targets.size} contracts. Changes are since scan start."
                    else "Live – ${targets.size} contracts, updated ${clock.format(Date())} (change since scan start)"
                    first = false
                    _state.update { it.copy(liveResults = out, status = msg) }
                }
                delay(if (chunks.size > 1) 3000 else 5000)
            }
        }
    }

    fun runHistorical() {
        val c = creds() ?: return setStatus("Connect Dhan credentials in Settings first.")
        val s = _state.value
        if (s.selectedExpiry == null) return setStatus("Instrument list not loaded yet.")
        val days = s.histDays
        val code = maxOf(0, s.expiries.indexOf(s.selectedExpiry))
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val from = fmt.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -25) }.time)
        val to = fmt.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }.time)
        job?.cancel()
        _state.update { it.copy(running = true, mode = ScanMode.HISTORICAL, histResults = emptyList(), progress = 0f, status = "Preparing contracts…") }
        job = viewModelScope.launch {
            val targets = try {
                buildTargets(c)
            } catch (e: Exception) {
                _state.update { it.copy(running = false, status = "Error: ${e.message}") }
                return@launch
            }
            if (targets.isEmpty()) {
                _state.update { it.copy(running = false, status = "No contracts to scan.") }
                return@launch
            }
            setStatus("Scanning ${targets.size} contracts (~${(targets.size * 0.3 / 60).toInt() + 1} min)…")
            val out = ArrayList<OiValueMetrics>()
            var fails = 0
            var lastErr = ""
            var done = 0
            for (t in targets) {
                if (!isActive) break
                DhanScanApi.dailyHistory(c.first, c.second, t.secId, code, from, to, t.instrument)
                    .onSuccess { cs ->
                        val n = cs.close.size
                        val ref = n - 1 - days
                        if (n > 0 && ref >= 0 && cs.oi.size == n) {
                            out.add(
                                OiValueCalculator.calculate(
                                    securityId = t.secId, tradingSymbol = label(t), underlying = t.underlying,
                                    expiry = t.expiry, strike = t.strike, optionType = t.optType,
                                    currentOi = cs.oi[n - 1], previousOi = cs.oi[ref],
                                    currentLtp = cs.close[n - 1], previousLtp = cs.close[ref],
                                    volume = 0L, lotSize = t.lot, timeframe = "${days}D"
                                )
                            )
                        } else fails++
                    }
                    .onFailure { fails++; lastErr = it.message ?: "" }
                done++
                if (done % 3 == 0 || done == targets.size) {
                    _state.update {
                        it.copy(
                            progress = done.toFloat() / targets.size, histResults = out.toList(),
                            status = "Scanning $done/${targets.size}… ${out.size} ok, $fails failed"
                        )
                    }
                }
                if (fails >= 5 && out.isEmpty()) break
                delay(250) // Data API limit ≈ 5 req/sec
            }
            _state.update {
                it.copy(
                    running = false, histResults = out.toList(),
                    status = "Done: ${out.size} contracts, $fails failed." + if (lastErr.isNotEmpty()) " Last error: $lastErr" else ""
                )
            }
        }
    }
}
