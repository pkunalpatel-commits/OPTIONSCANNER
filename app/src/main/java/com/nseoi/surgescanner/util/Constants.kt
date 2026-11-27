package com.nseoi.surgescanner.util

object Constants {
    // Dhan API
    const val DHAN_BASE_URL = "https://api.dhan.co/v2/"
    const val DHAN_WS_URL = "wss://api-feed.dhan.co"
    const val DHAN_INSTRUMENT_MASTER_URL = "https://images.dhan.co/api-data/api-scrip-master.csv" // verify latest URL in docs

    // WebSocket limits (official DhanHQ)
    const val MAX_WS_CONNECTIONS = 5
    const val MAX_INSTRUMENTS_PER_CONNECTION = 5000
    const val MAX_INSTRUMENTS_PER_SUBSCRIBE_MSG = 100

    // Rate limits (conservative)
    const val DATA_API_RATE_PER_SEC = 5
    const val OPTION_CHAIN_MIN_INTERVAL_MS = 3000L

    // Notification channels
    const val CHANNEL_SCANNER = "oi_scanner_service"
    const val CHANNEL_ALERTS = "oi_surge_alerts"
    const val NOTIFICATION_ID_SCANNER = 1001

    // Prefs keys
    const val PREFS_NAME = "nse_oi_secure_prefs"
    const val KEY_CLIENT_ID = "dhan_client_id"
    const val KEY_ACCESS_TOKEN = "dhan_access_token"

    // Default scanner thresholds (user configurable)
    const val DEFAULT_OI_INCREASE_PCT = 5.0
    const val DEFAULT_1MIN_OI_INCREASE_PCT = 2.0
    const val DEFAULT_VOLUME_RATIO = 2.0
    const val DEFAULT_MIN_OI = 1000L
}
