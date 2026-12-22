package io.github.antoniorb1913.controlpc

object AppContract {
    const val API_VERSION = "v1"
    const val PROTOCOL_VERSION = "1"
    const val QR_VERSION = "1"
    const val MDNS_SERVICE_TYPE = "_controlpc._tcp"
    const val PAIRING_COMPLETE_PATH = "/api/v1/pairing/complete"
    const val ME_PATH = "/api/v1/me"
    const val TELEMETRY_PATH = "/api/v1/telemetry"
    const val HISTORY_PATH = "/api/v1/history"
    const val ALERT_EVENTS_PATH = "/api/v1/alerts/events"
    const val FILES_ROOTS_PATH = "/api/v1/files/roots"
    const val FILES_UPLOADS_PATH = "/api/v1/files/uploads"
    const val FILES_TRANSFERS_PATH = "/api/v1/files/transfers"
    const val CLEANUP_PREVIEW_PATH = "/api/v1/cleanup/preview"
    const val CLEANUP_EXECUTE_PATH = "/api/v1/cleanup/execute"
    const val MIN_PORT = 1
    const val MAX_PORT = 65535
    const val DEVICE_NAME_MAX_LENGTH = 80
    const val PAIRING_ID_LENGTH = 22
    const val PAIRING_CODE_LENGTH = 22
    const val FINGERPRINT_LENGTH = 64
    const val FINGERPRINT_PREFIX_LENGTH = 8
    const val DEVICE_ID_LENGTH = 22
    const val TOKEN_LENGTH = 43
}
