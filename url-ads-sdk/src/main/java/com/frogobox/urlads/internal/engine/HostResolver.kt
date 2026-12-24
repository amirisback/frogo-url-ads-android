package com.frogobox.urlads.internal.engine

import java.net.InetAddress
import java.net.UnknownHostException

/**
 * Checks that an ad host resolves. A DNS lookup needs no extra permission and, unlike an HTTP
 * probe, never requests the marketplace page itself.
 */
internal fun interface HostResolver {
    fun canResolve(host: String): Boolean
}

internal object DnsHostResolver : HostResolver {
    override fun canResolve(host: String): Boolean = try {
        InetAddress.getByName(host)
        true
    } catch (_: UnknownHostException) {
        false
    }
}
