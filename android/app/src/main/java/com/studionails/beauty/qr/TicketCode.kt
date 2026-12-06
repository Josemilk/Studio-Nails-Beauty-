package com.studionails.beauty.qr

import com.studionails.beauty.model.WalletTicket
import java.net.URLDecoder
import java.net.URLEncoder

data class TicketClaim(
    val id: String,
    val kind: String,
    val cents: Int,
    val expiresAt: Long,
    val nonce: String,
    val host: String,
)

private const val Head = "SNB1"

fun ticketQr(ticket: WalletTicket, host: String): String {
    val encodedHost = URLEncoder.encode(host.trim(), "UTF-8")
    return listOf(Head, ticket.id, ticket.kind, ticket.cents.toString(), ticket.expiresAt.toString(), ticket.nonce, encodedHost)
        .joinToString("|")
}

fun normalizeQrRaw(raw: String): String {
    var text = raw.trim().removePrefix("\uFEFF").replace("\r", "").replace("\n", "").trim()
    val schemes = listOf("snb://", "studionails://", "studio-nails://")
    for (scheme in schemes) {
        if (text.startsWith(scheme, ignoreCase = true)) {
            text = text.substring(scheme.length)
            break
        }
    }
    if (text.contains("SNB1|")) {
        text = text.substring(text.indexOf("SNB1|"))
    }
    return text.trim()
}

fun parseTicketQr(raw: String): TicketClaim? {
    val cleaned = normalizeQrRaw(raw)
    if (cleaned.isEmpty()) return null
    val parts = cleaned.split("|")
    if (parts.size < 6 || parts[0] != Head) return null
    val cents = parts.getOrNull(3)?.toIntOrNull() ?: return null
    val expires = parts.getOrNull(4)?.toLongOrNull() ?: return null
    val nonce = parts.getOrNull(5)?.trim().orEmpty()
    val host = if (parts.size >= 7) {
        try {
            URLDecoder.decode(parts.subList(6, parts.size).joinToString("|"), "UTF-8").trim()
        } catch (_: Exception) {
            parts.subList(6, parts.size).joinToString("|").trim()
        }
    } else {
        ""
    }
    val id = parts[1].trim().uppercase()
    val kind = parts[2].trim()
    if (id.isBlank()) return null
    return TicketClaim(id, kind, cents, expires, nonce, host)
}
