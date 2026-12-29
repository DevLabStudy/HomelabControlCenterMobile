package ovh.devlabstudy.homelabmobile

object MacAddressUtils {
    // Matches either XX:XX:XX:XX:XX:XX or XX-XX-XX-XX-XX-XX without mixing separators.
    private val STRICT_MAC_REGEX = Regex(
        """^(?:[0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){5}|[0-9A-Fa-f]{2}(?:-[0-9A-Fa-f]{2}){5})$"""
    )

    fun isValid(value: String?): Boolean =
        !value.isNullOrBlank() && STRICT_MAC_REGEX.matches(value.trim())

    fun isValidOrEmpty(value: String?): Boolean =
        value.isNullOrBlank() || isValid(value)

    fun normalize(value: String?): String {
        if (value.isNullOrBlank()) return ""
        val trimmed = value.trim()
        if (!STRICT_MAC_REGEX.matches(trimmed)) return ""
        return trimmed.replace('-', ':').uppercase()
    }

    /**
     * Searches known hosts returned by the PC companion API (avoids /proc/net/arp restrictions on modern Android).
     */
    fun lookupFromHosts(hosts: List<HostStatus>, query: String): List<HostStatus> {
        val needle = query.trim().lowercase()
        return hosts.filter { host ->
            val hasValidMac = isValid(host.macAddress)
            if (!hasValidMac) return@filter false
            if (needle.isEmpty()) return@filter true
            host.name.lowercase().contains(needle) ||
                host.address.lowercase().contains(needle)
        }
    }
}
