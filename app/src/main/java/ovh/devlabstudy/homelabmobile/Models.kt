package ovh.devlabstudy.homelabmobile

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PairingPayload(
    @SerialName("v") val version: Int,
    val app: String,
    val host: String,
    val port: Int,
    val tls: Boolean,
    val token: String,
    val fingerprint: String,
    val expiresAt: String? = null
) {
    fun validate() {
        require(version == 1) { "Nieobsługiwana wersja kodu QR." }
        require(app == "HomelabControlCenter") { "Kod należy do innej aplikacji." }
        require(tls) { "Wymagane jest szyfrowanie TLS." }
        require(host.isNotBlank() && port in 1024..65535) { "Nieprawidłowy adres serwera." }
        require(token.length >= 32) { "Token parowania jest nieprawidłowy." }
        require(normalizedFingerprint().matches(Regex("[A-F0-9]{64}"))) {
            "Fingerprint certyfikatu jest nieprawidłowy."
        }
        if (!expiresAt.isNullOrBlank()) {
            val expiryMs = runCatching {
                java.time.OffsetDateTime.parse(expiresAt).toInstant().toEpochMilli()
            }.getOrNull()
            // Allow 2 minutes of clock skew between PC and phone; PC enforces exact TTL.
            if (expiryMs != null && System.currentTimeMillis() > expiryMs + 120_000L) {
                throw QrExpiredException("Kod QR wygasł. Wygeneruj nowy kod na komputerze.")
            }
        }
    }

    fun normalizedFingerprint(): String =
        fingerprint.replace(":", "").replace(" ", "").trim().uppercase()
}

class QrExpiredException(message: String) : IllegalStateException(message)

data class ServerProbeResult(
    val host: String,
    val port: Int,
    val fingerprint: String,
    val app: String,
    val version: String
)

@Serializable
data class HealthResponse(
    val status: String = "",
    val app: String = "",
    val version: String = ""
)

@Serializable
data class PairingRequest(
    val token: String,
    val deviceName: String
)

@Serializable
data class PairingResponse(
    val accessToken: String,
    val tokenType: String,
    val deviceId: String,
    val pairedAt: String
)

@Serializable
data class HostsResponse(val hosts: List<HostStatus> = emptyList())

@Serializable
data class HostStatus(
    val name: String,
    val address: String,
    val type: String,
    val online: Boolean,
    val latencyMs: Long? = null,
    val status: String,
    val id: String = "",
    val macAddress: String? = null
) {
    val effectiveId: String
        get() = id.ifBlank { address }
}

@Serializable
data class ExecRequest(val command: String)

@Serializable
data class ExecResponse(
    val stdout: String = "",
    val stderr: String = "",
    val exitCode: Int = 0
)

@Serializable
data class WolRequest(val macAddress: String? = null)

@Serializable
data class WolResponse(
    val sent: Boolean = false,
    val macAddress: String = ""
)

@Serializable
data class DockerContainersResponse(
    val connected: Boolean = false,
    val containers: List<ServiceStatus> = emptyList()
)

@Serializable
data class DockerActionResponse(
    val ok: Boolean = false,
    val id: String = "",
    val action: String = ""
)

@Serializable
data class ServicesResponse(val services: List<ServiceStatus> = emptyList())

@Serializable
data class ServiceStatus(
    val id: String,
    val name: String,
    val type: String,
    val status: String,
    val url: String? = null
)

data class Session(
    val host: String,
    val port: Int,
    val fingerprint: String,
    val accessToken: String,
    val deviceId: String
) {
    val baseUrl: String
        get() = "https://$host:$port/api/v1"
}
