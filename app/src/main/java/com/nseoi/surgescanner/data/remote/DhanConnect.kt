package com.nseoi.surgescanner.data.remote

import com.nseoi.surgescanner.util.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** Verifies Dhan credentials by calling the /profile endpoint. */
object DhanConnect {
    private val client = OkHttpClient()

    data class Info(
        val clientId: String,
        val tokenValidity: String,
        val dataPlan: String,
        val dataValidity: String
    )

    suspend fun test(clientId: String, token: String): Result<Info> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(Constants.DHAN_BASE_URL + "profile")
                .header("access-token", token)
                .header("client-id", clientId)
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code}: ${body.take(200)}")
                }
                val j = JSONObject(body)
                Info(
                    clientId = j.optString("dhanClientId", clientId),
                    tokenValidity = j.optString("tokenValidity", "-"),
                    dataPlan = j.optString("dataPlan", "-"),
                    dataValidity = j.optString("dataValidity", "-")
                )
            }
        }
    }
}
