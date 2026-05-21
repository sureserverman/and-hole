package org.andhole.android.core.upstream.tls

import org.andhole.android.core.upstream.transport.BidirectionalStream

fun interface TlsChannelFactory {
    fun openClientChannel(host: String, port: Int, transport: BidirectionalStream): TlsChannel
}
