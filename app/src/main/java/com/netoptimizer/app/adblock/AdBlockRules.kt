package com.netoptimizer.app.adblock

/** A parsed DNS question from a raw UDP payload. */
data class DnsQuery(
    val transactionId: Int,
    val domain: String,
    val questionEnd: Int,
    val qType: Int,
    val qClass: Int,
)

/**
 * Pure DNS packet and domain matching helpers for the on-device ad blocker.
 * Kept free of Android dependencies so they can be covered by JVM unit tests.
 */
object AdBlockRules {
    const val RCODE_SERVFAIL = 2
    const val RCODE_NXDOMAIN = 3
    const val MAX_DOMAIN_LENGTH = 253

    /**
     * Normalises a hosts-file entry, plain domain or adblock-style rule such as
     * `||ads.example.com^` to a lowercase domain. Returns null for comments, localhost names,
     * IP literals and anything that is not a plausible domain.
     */
    fun normaliseDomain(raw: String): String? {
        var value = raw.trim().lowercase()
        if (value.isEmpty()) return null
        if (value.startsWith("#") || value.startsWith("!")) return null
        value = value.substringBefore('#').substringBefore('!').trim()
        if (value.isEmpty()) return null
        // hosts lines: "0.0.0.0 example.com" / "127.0.0.1 example.com" / ":: example.com"
        val tokens = value.split(Regex("\\s+"))
        if (tokens.size >= 2 && tokens[0] in HOSTS_ADDRESSES) {
            value = tokens[1]
        }
        value =
            value
                .removePrefix("||")
                .removePrefix("|")
                .removePrefix("*.")
                .removeSuffix("^")
                .removeSuffix("$")
        value = value.trimEnd('.')
        if (value.isEmpty() || value.length > MAX_DOMAIN_LENGTH) return null
        if (value in IGNORED_HOSTS) return null
        if (value.contains("://") || value.contains('/') || value.contains(' ')) return null
        if (value.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$"""))) return null
        if (!value.contains('.')) return null
        if (!value.matches(Regex("""^[a-z0-9](?:[a-z0-9._-]*[a-z0-9])?$"""))) return null
        return value
    }

    /** Parses a newline-separated blocklist/allowlist (hosts or plain domain lines). */
    fun parseDomainList(raw: String): Set<String> {
        val result = LinkedHashSet<String>()
        raw.lineSequence().forEach { line ->
            normaliseDomain(line)?.let { result += it }
        }
        return result
    }

    /** True when [domain] equals [entry] or is a subdomain of [entry]. */
    fun domainMatches(
        domain: String,
        entry: String,
    ): Boolean = domain == entry || domain.endsWith(".$entry")

    private fun anyMatches(
        domain: String,
        entries: Set<String>,
    ): Boolean {
        if (entries.isEmpty()) return false
        var current = domain
        while (true) {
            if (current in entries) return true
            val dot = current.indexOf('.')
            if (dot < 0) return false
            current = current.substring(dot + 1)
        }
    }

    /**
     * Decides whether a resolved query name must be sinkholed. The allowlist wins over both the
     * bundled filter and the user's custom blocklist. Subdomains inherit their parent's decision.
     */
    fun isBlocked(
        rawDomain: String,
        blocklist: Set<String>,
        allowlist: Set<String>,
        customBlocklist: Set<String> = emptySet(),
    ): Boolean {
        val domain = normaliseDomain(rawDomain) ?: return false
        if (anyMatches(domain, allowlist)) return false
        return anyMatches(domain, blocklist) || anyMatches(domain, customBlocklist)
    }

    /**
     * Parses the first question of a DNS query. Returns null for malformed packets, responses,
     * or packets that are not standard single-question DNS queries.
     */
    fun parseQuery(
        packet: ByteArray,
        length: Int = packet.size,
    ): DnsQuery? {
        if (length < 17) return null
        val flags = u16(packet, 2)
        if (flags and 0x8000 != 0) return null // QR=1 response
        val questionCount = u16(packet, 4)
        if (questionCount < 1) return null
        var offset = 12
        val labels = mutableListOf<String>()
        var jumps = 0
        var endAfterName = -1
        var position = offset
        while (jumps < 16) {
            if (position >= length) return null
            val labelLength = packet[position].toInt() and 0xFF
            if (labelLength == 0) {
                position++
                break
            }
            if (labelLength and 0xC0 == 0xC0) {
                // Compressed name in the question section is unusual; follow pointer once.
                if (position + 1 >= length) return null
                val pointer = ((labelLength and 0x3F) shl 8) or (packet[position + 1].toInt() and 0xFF)
                if (endAfterName < 0) endAfterName = position + 2
                if (pointer >= length) return null
                position = pointer
                jumps++
                continue
            }
            if (labelLength > 63 || position + 1 + labelLength > length) return null
            val label = String(packet, position + 1, labelLength, Charsets.US_ASCII)
            if (label.isEmpty() || !label.matches(Regex("[A-Za-z0-9_-]+"))) return null
            labels += label.lowercase()
            position += 1 + labelLength
        }
        if (jumps >= 16) return null
        val questionEndBase = if (endAfterName >= 0) endAfterName else position
        if (questionEndBase + 4 > length) return null
        val domain = labels.joinToString(".")
        if (domain.isEmpty() || domain.length > MAX_DOMAIN_LENGTH) return null
        val qType = u16(packet, questionEndBase)
        val qClass = u16(packet, questionEndBase + 2)
        offset = questionEndBase + 4
        return DnsQuery(
            transactionId = u16(packet, 0),
            domain = domain,
            questionEnd = offset,
            qType = qType,
            qClass = qClass,
        )
    }

    /**
     * Builds a minimal DNS error response for [query] by echoing the question and setting QR=1,
     * RA=1 and the supplied [rcode]. Used for NXDOMAIN (blocked) and SERVFAIL (upstream error).
     */
    fun buildErrorResponse(
        query: ByteArray,
        questionEnd: Int,
        rcode: Int,
    ): ByteArray {
        val end = questionEnd.coerceIn(12, query.size)
        val response = query.copyOf(end)
        // Keep RD (bit 0 of flags low byte) and set QR + RA + rcode.
        val flagsHigh = response[2].toInt() and 0xFF
        val flagsLow = (response[3].toInt() or 0x80) and 0xFE
        response[2] = ((flagsHigh or 0x80) and 0xFF).toByte()
        response[3] = ((flagsLow and 0xF0) or (rcode and 0x0F)).toByte()
        // Exactly one answer-free question, no authority/additional records.
        writeU16(response, 4, 1)
        writeU16(response, 6, 0)
        writeU16(response, 8, 0)
        writeU16(response, 10, 0)
        return response
    }

    fun u16(
        data: ByteArray,
        offset: Int,
    ): Int = ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    fun writeU16(
        data: ByteArray,
        offset: Int,
        value: Int,
    ) {
        data[offset] = ((value shr 8) and 0xFF).toByte()
        data[offset + 1] = (value and 0xFF).toByte()
    }

    private val HOSTS_ADDRESSES = setOf("0.0.0.0", "127.0.0.1", "::", "::0", "::1")
    private val IGNORED_HOSTS =
        setOf(
            "localhost",
            "localhost.localdomain",
            "local",
            "broadcasthost",
            "ip6-localhost",
            "ip6-loopback",
            "ip6-localnet",
            "ip6-mcastprefix",
            "ip6-allnodes",
            "ip6-allrouters",
            "ip6-allhosts",
        )
}
