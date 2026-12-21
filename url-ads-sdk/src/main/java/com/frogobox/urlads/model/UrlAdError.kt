package com.frogobox.urlads.model

/**
 * Describes a non-fatal error returned via SDK load or show callbacks.
 */
data class UrlAdError @JvmOverloads constructor(
    val code: UrlAdErrorCode,
    val message: String,
    val cause: Throwable? = null
)
