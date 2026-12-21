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
    val fingerprint: String
) {
    fun validate() {
        require(version == 1) { "Nieobsługiwana wersja kodu QR." }
        require(app == "HomelabControlCenter") { "Kod należy do innej aplikacji." }
        require(tls) { "Wymagane jest szyfrowanie TLS." }
        require(host.isNotBlank() && port in 1024..65535) { "Nieprawidłowy adres serwera." }
        require(token.length >= 32) { "Token parowania jest nieprawidłowy." }
        require(fingerprint.matches(Regex("[A-Fa-f0-9]{64}"))) {
            "Fingerprint certyfikatu jest nieprawidłowy."
        }
    }
}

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
    val status: String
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
