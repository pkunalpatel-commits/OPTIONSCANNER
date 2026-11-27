package com.nseoi.surgescanner.data.remote

import com.nseoi.surgescanner.util.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** REST calls used by the scanner: live quote snapshot (with OI) and daily historical candles (with OI). */
object DhanScanApi {
    private val client = OkHttpClient()
    private val JSON_TYPE = "application/json".toMediaType()

    data class Quote(val ltp: Double, val oi: Long, val volume: Long, val prevClose: Double)
    data class Candles(val close: List<Double>, val oi: List<Long>)

    private fun post(path: String, clientId: String, token: String, body: JSONObject): String {
        val req = Request.Builder()
            .url(Constants.DHAN_BASE_URL + path)
            .header("access-token", token)
            .header("client-id", clientId)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody(JSON_TYPE))
            .build()
        for (attempt in 0..2) {
            client.newCall(req).execute().use { resp ->
                val txt = resp.body?.string().orEmpty()
                if (resp.code != 429 || attempt == 2) {
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code}: ${txt.take(160)}")
                    }
                    return txt
                }
            }
            Thread.sleep(2000)
        }
        throw IllegalStateException("Rate limited by Dhan")
    }

    /** One call returns all requested NSE_FNO instruments. Dhan limit: 1 request/sec. */
    suspend fun quote(clientId: String, token: String, securityIds: List<String>): Result<Map<String, Quote>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val ids = securityIds.mapNotNull { it.toLongOrNull() }
                val body = JSONObject().put("NSE_FNO", JSONArray(ids))
                val txt = post("marketfeed/quote", clientId, token, body)
                val data = JSONObject(txt).optJSONObject("data")?.optJSONObject("NSE_FNO")
                    ?: throw IllegalStateException("No quote data: ${txt.take(160)}")
                val out = HashMap<String, Quote>()
                for (k in data.keys()) {
                    val d = data.getJSONObject(k)
                    out[k] = Quote(
                        ltp = d.optDouble("last_price", 0.0),
                        oi = d.optDouble("oi", 0.0).toLong(),
                        volume = d.optDouble("volume", 0.0).toLong(),
                        prevClose = d.optJSONObject("ohlc")?.optDouble("close", 0.0) ?: 0.0
                    )
                }
                out
            }
        }

    suspend fun dailyHistory(
        clientId: String, token: String, securityId: String, expiryCode: Int,
        fromDate: String, toDate: String, instrument: String = "FUTSTK"
    ): Result<Candles> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject()
                .put("securityId", securityId)
                .put("exchangeSegment", "NSE_FNO")
                .put("instrument", instrument)
                .put("expiryCode", expiryCode)
                .put("oi", true)
                .put("fromDate", fromDate)
                .put("toDate", toDate)
            val j = JSONObject(post("charts/historical", clientId, token, body))
            val close = j.optJSONArray("close") ?: JSONArray()
            val oiArr = j.optJSONArray("open_interest") ?: j.optJSONArray("oi") ?: JSONArray()
            Candles(
                close = (0 until close.length()).map { close.getDouble(it) },
                oi = (0 until oiArr.length()).map { oiArr.getDouble(it).toLong() }
            )
        }
    }
}
