package com.nseoi.surgescanner.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Represents a tradable instrument from Dhan Instrument Master.
 * Never hardcode lists — always load from official master.
 */
@Entity(tableName = "instruments")
data class Instrument(
    @PrimaryKey val securityId: String,
    val exchangeSegment: String,          // NSE_EQ, NSE_FNO, etc.
    val instrumentType: String,           // OPTIDX, OPTSTK, FUTSTK, EQUITY...
    val tradingSymbol: String,
    val name: String,
    val underlyingSymbol: String? = null,
    val strikePrice: Double? = null,
    val optionType: String? = null,       // CE / PE
    val expiryDate: String? = null,       // YYYY-MM-DD
    val lotSize: Int = 1,
    val tickSize: Double = 0.05,
    val isActive: Boolean = true,
    val lastUpdated: Long = System.currentTimeMillis()
)

@Entity(tableName = "oi_snapshots")
data class OiSnapshot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val securityId: String,
    val timestamp: Long,
    val oi: Long,
    val ltp: Double,
    val volume: Long,
    val underlyingLtp: Double? = null
)

/**
 * Computed OI Value metrics (analytical proxy, NOT exchange turnover).
 */
data class OiValueMetrics(
    val securityId: String,
    val tradingSymbol: String,
    val underlying: String,
    val expiry: String?,
    val strike: Double?,
    val optionType: String?,          // CE / PE
    val currentOi: Long,
    val previousOi: Long,
    val oiChange: Long,               // Current - Previous
    val oiChangePct: Double,
    val currentLtp: Double,
    val previousLtp: Double,
    val ltpChangePct: Double,
    val oiValueProxy: Double,         // oiChange * currentLtp  (INR proxy)
    val lotAdjustedOiValue: Double,   // oiChange * lotSize * currentLtp
    val oiMomentum: Double,           // oiChange * (currentLtp - previousLtp)
    val volume: Long,
    val volumeRatio: Double,
    val estimatedTurnover: Double?,   // if available
    val signal: String,               // Long Buildup / Short Buildup / etc.
    val timeframe: String,
    val lastUpdated: Long = System.currentTimeMillis()
)
