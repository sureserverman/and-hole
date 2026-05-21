package org.andhole.android.core.dns.server

/**
 * How a blocked query is answered. Mirrors Pi-hole's `dns.blocking.mode`.
 *
 * - [NULL]: NOERROR with `0.0.0.0` / `::` answer (default).
 * - [NXDOMAIN]: NXDOMAIN with no answer.
 * - [NODATA]: NOERROR with no answer.
 * - [IP]: NOERROR with the configured A / AAAA literal as the answer.
 */
enum class BlockingMode {
    NULL,
    NXDOMAIN,
    NODATA,
    IP,
}
