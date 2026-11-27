package com.nseoi.surgescanner.data.repo

import android.content.Context
import com.nseoi.surgescanner.util.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** One NSE stock F&O underlying for one expiry. */
data class FnoRow(
    val underlying: String,
    val expiry: String,          // YYYY-MM-DD
    val lotSize: Int,
    val futSecurityId: String?,
    val optionCount: Int
)

/** One NSE stock option contract. */
data class OptContract(
    val secId: String,
    val underlying: String,
    val expiry: String,
    val strike: Double,
    val type: String,            // CE / PE
    val lot: Int
)

data class FnoData(val rows: List<FnoRow>, val options: List<OptContract>)

/** Downloads the public Dhan scrip master and extracts NSE stock F&O (FUTSTK / OPTSTK). */
object InstrumentMaster {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val symbolRegex = Regex("^(.+?)-(\\d{1,2})?[A-Za-z]{3}\\d{4}")

    private var cached: Pair<Long, FnoData>? = null

    suspend fun load(context: Context, force: Boolean): FnoData = withContext(Dispatchers.IO) {
        val cache = File(context.filesDir, "scrip_master.csv")
        val stale = !cache.exists() || System.currentTimeMillis() - cache.lastModified() > 12 * 3600_000L
        if (force || stale) download(cache)
        val stamp = cache.lastModified()
        cached?.takeIf { it.first == stamp }?.second ?: synchronized(this@InstrumentMaster) {
            cached?.takeIf { it.first == stamp }?.second ?: parse(cache).also { cached = stamp to it }
        }
    }

    private fun download(target: File) {
        val tmp = File(target.parentFile, "scrip_master.tmp")
        val req = Request.Builder().url(Constants.DHAN_INSTRUMENT_MASTER_URL).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Instrument master HTTP ${resp.code}")
            val body = resp.body ?: throw IllegalStateException("Empty instrument master")
            body.byteStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
        }
        if (target.exists()) target.delete()
        tmp.renameTo(target)
    }

    private fun parse(file: File): FnoData {
        data class Acc(var lot: Int, var fut: String?, var opts: Int)
        val map = LinkedHashMap<String, Acc>()
        val symbols = HashMap<String, String>()
        val options = ArrayList<OptContract>()

        file.bufferedReader().use { reader ->
            val header = splitCsv(reader.readLine() ?: return FnoData(emptyList(), emptyList())).map { it.trim() }
            fun col(vararg names: String): Int = names.firstNotNullOfOrNull { n ->
                header.indexOf(n).takeIf { it >= 0 }
            } ?: -1

            val iExch = col("SEM_EXM_EXCH_ID", "EXCH_ID")
            val iSeg = col("SEM_SEGMENT", "SEGMENT")
            val iId = col("SEM_SMST_SECURITY_ID", "SECURITY_ID")
            val iInst = col("SEM_INSTRUMENT_NAME", "INSTRUMENT")
            val iSym = col("SEM_TRADING_SYMBOL", "SYMBOL_NAME", "DISPLAY_NAME")
            val iLot = col("SEM_LOT_UNITS", "LOT_SIZE")
            val iExp = col("SEM_EXPIRY_DATE", "SM_EXPIRY_DATE")
            val iStrike = col("SEM_STRIKE_PRICE", "STRIKE_PRICE")
            val iOpt = col("SEM_OPTION_TYPE", "OPTION_TYPE")
            if (iExch < 0 || iInst < 0 || iId < 0 || iExp < 0 || iSym < 0) {
                throw IllegalStateException("Unexpected instrument master format")
            }

            var line = reader.readLine()
            while (line != null) {
                val f = splitCsv(line)
                line = reader.readLine()
                if (f.size <= maxOf(iExch, iInst, iId, iExp, iSym)) continue
                if (f[iExch].trim() != "NSE") continue
                if (iSeg >= 0 && f[iSeg].trim() != "D") continue
                val inst = f[iInst].trim()
                if (inst != "FUTSTK" && inst != "OPTSTK") continue

                val tradingSymbol = f[iSym].trim()
                val underlying = symbolRegex.find(tradingSymbol)?.groupValues?.get(1)
                    ?: tradingSymbol.substringBefore('-')
                val expiry = f[iExp].trim().take(10)
                if (expiry.length != 10) continue
                val lot = if (iLot >= 0) f[iLot].trim().toDoubleOrNull()?.toInt() ?: 0 else 0

                val key = "$expiry|$underlying"
                val acc = map.getOrPut(key) { Acc(lot, null, 0) }
                if (lot > 0) acc.lot = lot
                if (inst == "FUTSTK") acc.fut = f[iId].trim() else {
                    acc.opts++
                    val strike = if (iStrike >= 0 && iStrike < f.size) f[iStrike].trim().toDoubleOrNull() else null
                    val type = if (iOpt >= 0 && iOpt < f.size) f[iOpt].trim().uppercase() else ""
                    if (strike != null && (type == "CE" || type == "PE")) {
                        options.add(OptContract(f[iId].trim(), underlying, expiry, strike, type, lot))
                    }
                }
                symbols[key] = underlying
            }
        }

        val rows = map.map { (key, a) ->
            FnoRow(
                underlying = symbols[key] ?: key.substringAfter('|'),
                expiry = key.substringBefore('|'),
                lotSize = a.lot,
                futSecurityId = a.fut,
                optionCount = a.opts
            )
        }
        return FnoData(rows, options)
    }

    /** Minimal CSV splitter with quote support. */
    private fun splitCsv(line: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (c in line) {
            when {
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> { out.add(sb.toString()); sb.setLength(0) }
                else -> sb.append(c)
            }
        }
        out.add(sb.toString())
        return out
    }
}
