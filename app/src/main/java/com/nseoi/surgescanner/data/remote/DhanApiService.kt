package com.nseoi.surgescanner.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * Minimal DhanHQ v2 REST interface.
 * Always pass access-token header. Respect rate limits.
 * Prefer WebSocket for live OI over repeated Option Chain calls.
 */
interface DhanApiService {

    // Instrument master is usually a CSV download – handled separately
    // Example market quote (use sparingly)
    @POST("marketfeed/ltp")
    suspend fun getLtp(
        @Header("access-token") token: String,
        @Header("client-id") clientId: String,
        @Body body: Map<String, Any>
    ): Map<String, Any>

    @POST("optionchain")
    suspend fun getOptionChain(
        @Header("access-token") token: String,
        @Header("client-id") clientId: String,
        @Body body: Map<String, Any>
    ): Map<String, Any>

    @POST("optionchain/expirylist")
    suspend fun getExpiryList(
        @Header("access-token") token: String,
        @Header("client-id") clientId: String,
        @Body body: Map<String, Any>
    ): Map<String, Any>

    @POST("charts/intraday")
    suspend fun getIntradayHistorical(
        @Header("access-token") token: String,
        @Header("client-id") clientId: String,
        @Body body: Map<String, Any>
    ): Map<String, Any>

    @POST("charts/historical")
    suspend fun getDailyHistorical(
        @Header("access-token") token: String,
        @Header("client-id") clientId: String,
        @Body body: Map<String, Any>
    ): Map<String, Any>
}
