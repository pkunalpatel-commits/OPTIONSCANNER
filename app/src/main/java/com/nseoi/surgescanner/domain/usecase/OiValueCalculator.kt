package com.nseoi.surgescanner.domain.usecase

import com.nseoi.surgescanner.data.model.OiValueMetrics
import kotlin.math.abs

/**
 * Core OI × LTP calculation engine.
 *
 * IMPORTANT LABELS (per prompt & Dhan reality):
 * - OI Value Proxy = OI Increase Quantity × Current LTP
 *   This is an ANALYTICAL PROXY for premium associated with net OI change.
 *   It is NOT actual traded turnover and must never be labelled as exchange turnover.
 * - Lot-Adjusted OI Value = OI Increase × Lot Size × LTP
 *   Only apply lot size if API OI is reported in contracts (not underlying units).
 * - Actual / Estimated Turnover must be clearly distinguished.
 */
object OiValueCalculator {

    fun calculate(
        securityId: String,
        tradingSymbol: String,
        underlying: String,
        expiry: String?,
        strike: Double?,
        optionType: String?,
        currentOi: Long,
        previousOi: Long,
        currentLtp: Double,
        previousLtp: Double,
        volume: Long,
        avgVolume: Long = 0L,
        lotSize: Int = 1,
        timeframe: String = "1m",
        estimatedTurnover: Double? = null
    ): OiValueMetrics {
        val oiChange = currentOi - previousOi
        val oiChangePct = if (previousOi > 0) {
            (oiChange.toDouble() / previousOi) * 100.0
        } else {
            if (currentOi > 0) 100.0 else 0.0
        }

        val ltpChange = currentLtp - previousLtp
        val ltpChangePct = if (previousLtp > 0) {
            (ltpChange / previousLtp) * 100.0
        } else 0.0

        // Analytical proxy – NOT turnover
        val oiValueProxy = oiChange.toDouble() * currentLtp

        // Lot-adjusted (use carefully – confirm OI unit from Dhan packet)
        val lotAdjusted = oiChange.toDouble() * lotSize * currentLtp

        val oiMomentum = oiChange.toDouble() * ltpChange

        val volumeRatio = if (avgVolume > 0) volume.toDouble() / avgVolume else 1.0

        val signal = detectSignal(oiChange, ltpChange)

        return OiValueMetrics(
            securityId = securityId,
            tradingSymbol = tradingSymbol,
            underlying = underlying,
            expiry = expiry,
            strike = strike,
            optionType = optionType,
            currentOi = currentOi,
            previousOi = previousOi,
            oiChange = oiChange,
            oiChangePct = oiChangePct,
            currentLtp = currentLtp,
            previousLtp = previousLtp,
            ltpChangePct = ltpChangePct,
            oiValueProxy = oiValueProxy,
            lotAdjustedOiValue = lotAdjusted,
            oiMomentum = oiMomentum,
            volume = volume,
            volumeRatio = volumeRatio,
            estimatedTurnover = estimatedTurnover,
            signal = signal,
            timeframe = timeframe
        )
    }

    /**
     * Classic option direction interpretation (premium + OI).
     * Never treat as confirmed buying/selling on OI alone.
     */
    private fun detectSignal(oiChange: Long, ltpChange: Double): String {
        return when {
            oiChange > 0 && ltpChange > 0 -> "Long Buildup"
            oiChange > 0 && ltpChange < 0 -> "Short Buildup"
            oiChange < 0 && ltpChange > 0 -> "Short Covering"
            oiChange < 0 && ltpChange < 0 -> "Long Unwinding"
            else -> "Neutral"
        }
    }

    fun isSignificantSurge(
        metrics: OiValueMetrics,
        minOiChangePct: Double = 5.0,
        minOiValueProxy: Double = 0.0,
        minVolumeRatio: Double = 1.5
    ): Boolean {
        return abs(metrics.oiChangePct) >= minOiChangePct &&
                abs(metrics.oiValueProxy) >= minOiValueProxy &&
                metrics.volumeRatio >= minVolumeRatio
    }
}
