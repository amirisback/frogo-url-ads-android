package com.frogobox.urlads.model

/**
 * Defines how the SDK selects the next ad candidate from the sanitized source pool.
 */
enum class RotationStrategy {
    /** Iterates through valid ad items in insertion order and wraps around. */
    SEQUENTIAL,

    /** Selects uniformly at random while avoiding consecutive repeats when pool size > 1. */
    RANDOM,

    /** Selects probabilistically based on each [UrlAdItem.weight]. */
    WEIGHTED
}
