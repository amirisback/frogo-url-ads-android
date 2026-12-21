package com.frogobox.urlads.model

/**
 * Structured error codes surfaced by [UrlAdError].
 */
enum class UrlAdErrorCode {
    NOT_INITIALIZED,
    EMPTY_OR_INVALID_SOURCES,
    NETWORK_UNAVAILABLE,
    LOAD_TIMEOUT,
    WEB_RENDER_ERROR,
    ALL_FALLBACKS_FAILED,
    FREQUENCY_CAPPED,
    AD_NOT_READY,
    INVALID_ACTIVITY_STATE,
    ALREADY_SHOWING
}
