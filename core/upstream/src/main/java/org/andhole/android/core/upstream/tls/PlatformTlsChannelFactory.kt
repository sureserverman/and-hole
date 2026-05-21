package org.andhole.android.core.upstream.tls

import org.andhole.android.core.upstream.transport.BidirectionalStream

class PlatformTlsChannelFactory : TlsChannelFactory {
    override fun openClientChannel(host: String, port: Int, transport: BidirectionalStream): TlsChannel {
        return SsLEngineTlsChannel(host = host, port = port, transport = transport)
    }
}
