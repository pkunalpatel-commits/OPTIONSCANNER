package com.nseoi.surgescanner.data.remote.websocket

import android.util.Log
import com.nseoi.surgescanner.util.Constants
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import okhttp3.*
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * DhanHQ Live Market Feed manager.
 *
 * Strictly follows official limits:
 * - Max 5 concurrent WebSocket connections
 * - Max 5,000 instruments per connection
 * - Max 100 instruments per subscribe JSON message
 *
 * Binary packets must be parsed according to Dhan documentation.
 * This scaffold provides connection management + subscription batching.
 * Full binary decoder for OI/LTP/Volume should be completed against current packet layout.
 */
class DhanWebSocketManager(
    private val clientId: String,
    private val accessToken: String
) {
    private val TAG = "DhanWS"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .pingInterval(java.time.Duration.ofSeconds(10))
        .build()

    private val connections = mutableListOf<WebSocket>()
    private val subscribed = ConcurrentHashMap<String, Int>() // securityId -> connectionIndex
    private val connectionLoad = Array(Constants.MAX_WS_CONNECTIONS) { AtomicInteger(0) }

    private val _ticks = MutableSharedFlow<RawTick>(extraBufferCapacity = 1024)
    val ticks: SharedFlow<RawTick> = _ticks

    data class RawTick(
        val securityId: String,
        val ltp: Double?,
        val oi: Long?,
        val volume: Long?,
        val timestamp: Long = System.currentTimeMillis()
    )

    fun start() {
        // Connections are created on demand when instruments are subscribed
        Log.i(TAG, "WebSocket manager ready (max ${Constants.MAX_WS_CONNECTIONS} connections)")
    }

    /**
     * Subscribe instruments while respecting limits.
     * Prioritize watchlist / high-activity contracts externally before calling this.
     */
    fun subscribe(instruments: List<Pair<String, String>>) { // Pair(exchangeSegment, securityId)
        if (instruments.isEmpty()) return

        scope.launch {
            val remaining = instruments.toMutableList()
            while (remaining.isNotEmpty()) {
                val connIdx = findOrCreateConnection()
                if (connIdx < 0) {
                    Log.w(TAG, "All 5 connections at capacity. Cannot subscribe more.")
                    break
                }

                val capacityLeft = Constants.MAX_INSTRUMENTS_PER_CONNECTION - connectionLoad[connIdx].get()
                if (capacityLeft <= 0) continue

                val batchSize = minOf(capacityLeft, Constants.MAX_INSTRUMENTS_PER_SUBSCRIBE_MSG, remaining.size)
                val batch = remaining.take(batchSize)
                remaining.removeAll(batch.toSet())

                sendSubscribe(connIdx, batch)
                batch.forEach { (_, secId) ->
                    subscribed[secId] = connIdx
                    connectionLoad[connIdx].incrementAndGet()
                }
            }
        }
    }

    private fun findOrCreateConnection(): Int {
        // Prefer existing connection with free slots
        for (i in connections.indices) {
            if (connectionLoad[i].get() < Constants.MAX_INSTRUMENTS_PER_CONNECTION) {
                return i
            }
        }
        // Create new if under limit
        if (connections.size < Constants.MAX_WS_CONNECTIONS) {
            val idx = connections.size
            val url = "${Constants.DHAN_WS_URL}?version=2&token=$accessToken&clientId=$clientId&authType=2"
            val request = Request.Builder().url(url).build()
            val ws = client.newWebSocket(request, createListener(idx))
            connections.add(ws)
            Log.i(TAG, "Opened WebSocket connection #$idx")
            return idx
        }
        return -1
    }

    private fun sendSubscribe(connIdx: Int, instruments: List<Pair<String, String>>) {
        if (connIdx >= connections.size) return
        val list = JSONArray()
        instruments.forEach { (segment, secId) ->
            list.put(JSONObject().apply {
                put("ExchangeSegment", segment)
                put("SecurityId", secId)
            })
        }
        val msg = JSONObject().apply {
            put("RequestCode", 15) // Ticker; use 17 Quote or 21 Full for richer OI data
            put("InstrumentCount", instruments.size)
            put("InstrumentList", list)
        }
        connections[connIdx].send(msg.toString())
        Log.d(TAG, "Subscribed ${instruments.size} instruments on conn #$connIdx")
    }

    private fun createListener(connIdx: Int) = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            Log.i(TAG, "Connection #$connIdx opened")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            // Rare text messages (errors etc.)
            Log.w(TAG, "Text message on #$connIdx: $text")
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            // Binary market data packets – parse according to current Dhan packet layout
            // Scaffold: emit a placeholder. Implement full decoder using official docs.
            try {
                parseBinaryPacket(bytes.toByteArray())
            } catch (e: Exception) {
                Log.e(TAG, "Packet parse error", e)
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            Log.w(TAG, "Connection #$connIdx closing: $code $reason")
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.e(TAG, "Connection #$connIdx failed", t)
            // TODO: auto-reconnect with backoff
        }
    }

    /**
     * Placeholder binary parser.
     * Replace with full implementation from Dhan Live Market Feed packet structure
     * (header + LTP + OI + volume fields for NSE_FNO Full/Quote packets).
     */
    private fun parseBinaryPacket(data: ByteArray) {
        if (data.size < 20) return
        // Example skeleton – real offsets must match current Dhan documentation
        // val securityId = ...
        // val ltp = ...
        // val oi = ...
        // scope.launch { _ticks.emit(RawTick(...)) }
    }

    fun getSubscriptionStats(): String {
        val total = subscribed.size
        val perConn = connectionLoad.map { it.get() }
        return "Subscribed: $total | Per connection: $perConn | Max capacity: ${Constants.MAX_WS_CONNECTIONS * Constants.MAX_INSTRUMENTS_PER_CONNECTION}"
    }

    fun shutdown() {
        connections.forEach { it.close(1000, "App shutdown") }
        connections.clear()
        subscribed.clear()
        scope.cancel()
    }
}
