package com.nseoi.surgescanner.presentation.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nseoi.surgescanner.data.model.OiValueMetrics
import com.nseoi.surgescanner.presentation.SortBy
import kotlin.math.abs

fun sortFilter(list: List<OiValueMetrics>, sort: SortBy, minPct: Double, side: String? = null): List<OiValueMetrics> =
    list.filter { abs(it.oiChangePct) >= minPct && (side == null || it.optionType == side) }
        .sortedByDescending {
            when (sort) {
                SortBy.OI_VALUE -> abs(it.oiValueProxy)
                SortBy.OI_PCT -> abs(it.oiChangePct)
                SortBy.OI_CHG -> abs(it.oiChange.toDouble())
                SortBy.PRICE_PCT -> abs(it.ltpChangePct)
            }
        }

fun fmtInr(v: Double): String {
    val a = abs(v)
    val sign = if (v < 0) "-" else ""
    return when {
        a >= 1e7 -> "$sign₹${"%.2f".format(a / 1e7)} Cr"
        a >= 1e5 -> "$sign₹${"%.2f".format(a / 1e5)} L"
        else -> "$sign₹${"%.0f".format(a)}"
    }
}

fun fmtQty(v: Long): String {
    val a = abs(v)
    val sign = if (v < 0) "-" else ""
    return when {
        a >= 10_000_000 -> "$sign${"%.2f".format(a / 1e7)} Cr"
        a >= 100_000 -> "$sign${"%.2f".format(a / 1e5)} L"
        else -> "$sign$a"
    }
}

private fun signalColor(s: String): Color = when (s) {
    "Long Buildup" -> Color(0xFF00C853)
    "Short Covering" -> Color(0xFF29B6F6)
    "Short Buildup" -> Color(0xFFFF5252)
    "Long Unwinding" -> Color(0xFFFFA726)
    else -> Color.Gray
}

@Composable
fun MetricCard(m: OiValueMetrics) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                val title = if (m.strike != null) {
                    val st = m.strike!!
                    val stTxt = if (st % 1.0 == 0.0) st.toLong().toString() else st.toString()
                    "${m.underlying} $stTxt ${m.optionType ?: ""}"
                } else m.underlying
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(m.signal, color = signalColor(m.signal), style = MaterialTheme.typography.labelLarge)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("LTP ${"%.2f".format(m.currentLtp)}  (${"%+.2f".format(m.ltpChangePct)}%)", style = MaterialTheme.typography.bodySmall)
                Text("OI ${fmtQty(m.currentOi)}", style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("OI chg ${fmtQty(m.oiChange)}  (${"%+.2f".format(m.oiChangePct)}%)", style = MaterialTheme.typography.bodySmall)
                Text("OI×LTP ${fmtInr(m.oiValueProxy)}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
