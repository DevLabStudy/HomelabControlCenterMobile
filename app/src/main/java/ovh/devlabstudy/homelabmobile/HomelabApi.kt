package ovh.devlabstudy.homelabmobile

import android.annotation.SuppressLint
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSession
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class HomelabApi(private val json: Json = Json { ignoreUnknownKeys = true }) {
    suspend fun pair(payload: PairingPayload, deviceName: String): Session =
        withContext(Dispatchers.IO) {
            payload.validate()
            val response = request(
                client = pinnedClient(
                    payload.fingerprint,
                    retryOnConnectionFailure = false
                ),
                request = Request.Builder()
                    .url("https://${payload.host}:${payload.port}/api/v1/pair")
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json; charset=utf-8")
                    .post(
                        json.encodeToString(PairingRequest(payload.token, deviceName))
                            .toRequestBody(jsonMediaType)
                    )
                    .build()
            )
            val pairing = json.decodeFromString<PairingResponse>(response)
            Session(
                host = payload.host,
                port = payload.port,
                fingerprint = payload.normalizedFingerprint(),
                accessToken = pairing.accessToken,
                deviceId = pairing.deviceId
            )
        }

    suspend fun health(session: Session): Boolean =
        withContext(Dispatchers.IO) {
            val response = request(
                client = pinnedClient(session.fingerprint, retryOnConnectionFailure = false),
                request = Request.Builder()
                    .url(session.baseUrl + "/health")
                    .header("Accept", "application/json")
                    .get()
                    .build()
            )
            response.contains("\"ok\"", ignoreCase = true)
        }

    suspend fun hosts(session: Session): List<HostStatus> =
        withContext(Dispatchers.IO) {
            val response = request(client(session), authorizedGet(session, "/hosts"))
            json.decodeFromString<HostsResponse>(response).hosts
        }

    suspend fun services(session: Session): List<ServiceStatus> =
        withContext(Dispatchers.IO) {
            val response = request(client(session), authorizedGet(session, "/services"))
            json.decodeFromString<ServicesResponse>(response).services
        }

    suspend fun execHostCommand(session: Session, hostId: String, command: String): ExecResponse =
        withContext(Dispatchers.IO) {
            val encodedId = java.net.URLEncoder.encode(hostId, "UTF-8")
            val response = request(
                client = pinnedClient(session.fingerprint, retryOnConnectionFailure = false),
                request = Request.Builder()
                    .url(session.baseUrl + "/hosts/$encodedId/exec")
                    .header("Authorization", "Bearer ${session.accessToken}")
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json; charset=utf-8")
                    .post(json.encodeToString(ExecRequest(command)).toRequestBody(jsonMediaType))
                    .build()
            )
            json.decodeFromString<ExecResponse>(response)
        }

    suspend fun wakeOnLan(session: Session, hostId: String, macAddress: String? = null): WolResponse =
        withContext(Dispatchers.IO) {
            val encodedId = java.net.URLEncoder.encode(hostId, "UTF-8")
            val trimmedMac = macAddress?.trim()?.takeIf { it.isNotEmpty() }
            val body = if (trimmedMac != null) {
                json.encodeToString(WolRequest(trimmedMac)).toRequestBody(jsonMediaType)
            } else {
                ByteArray(0).toRequestBody(null)
            }
            val builder = Request.Builder()
                .url(session.baseUrl + "/hosts/$encodedId/wol")
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("Accept", "application/json")
            if (trimmedMac != null) {
                builder.header("Content-Type", "application/json; charset=utf-8")
            }
            val response = request(
                client = pinnedClient(session.fingerprint, retryOnConnectionFailure = false),
                request = builder.post(body).build()
            )
            json.decodeFromString<WolResponse>(response)
        }

    suspend fun dockerContainers(session: Session): DockerContainersResponse =
        withContext(Dispatchers.IO) {
            val response = request(client(session), authorizedGet(session, "/docker/containers"))
            json.decodeFromString<DockerContainersResponse>(response)
        }

    suspend fun dockerAction(session: Session, containerId: String, action: String): DockerActionResponse =
        withContext(Dispatchers.IO) {
            val encodedId = java.net.URLEncoder.encode(containerId, "UTF-8")
            val response = request(
                client = pinnedClient(session.fingerprint, retryOnConnectionFailure = false),
                request = Request.Builder()
                    .url(session.baseUrl + "/docker/containers/$encodedId/$action")
                    .header("Authorization", "Bearer ${session.accessToken}")
                    .header("Accept", "application/json")
                    .post(ByteArray(0).toRequestBody(null))
                    .build()
            )
            json.decodeFromString<DockerActionResponse>(response)
        }

    suspend fun revokeSelf(session: Session) =
        withContext(Dispatchers.IO) {
            request(
                client = pinnedClient(session.fingerprint, retryOnConnectionFailure = false),
                request = Request.Builder()
                    .url(session.baseUrl + "/devices/${session.deviceId}")
                    .header("Authorization", "Bearer ${session.accessToken}")
                    .header("Accept", "application/json")
                    .delete()
                    .build()
            )
        }

    suspend fun testConnection(host: String, port: Int, fingerprint: String?): ServerProbeResult =
        withContext(Dispatchers.IO) {
            val trimmedHost = host.trim()
            require(trimmedHost.isNotBlank()) { "Podaj adres IP lub nazwę hosta komputera." }
            require(port in 1024..65535) { "Port musi być z zakresu 1024–65535." }

            val cleanFingerprint = fingerprint?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanFingerprint != null) {
                val response = request(
                    client = pinnedClient(cleanFingerprint, retryOnConnectionFailure = false),
                    request = Request.Builder()
                        .url("https://$trimmedHost:$port/api/v1/health")
                        .header("Accept", "application/json")
                        .get()
                        .build()
                )
                val health = json.decodeFromString<HealthResponse>(response)
                require(health.status.equals("ok", ignoreCase = true)) {
                    "Serwer odpowiedział nieoczekiwanym statusem."
                }
                ServerProbeResult(
                    host = trimmedHost,
                    port = port,
                    fingerprint = cleanFingerprint.uppercase(),
                    app = health.app,
                    version = health.version
                )
            } else {
                probeServer(trimmedHost, port)
            }
        }

    @SuppressLint("CustomX509TrustManager")
    suspend fun probeServer(host: String, port: Int): ServerProbeResult =
        withContext(Dispatchers.IO) {
            val trimmedHost = host.trim()
            require(trimmedHost.isNotBlank()) { "Podaj adres IP lub nazwę hosta komputera." }
            require(port in 1024..65535) { "Port musi być z zakresu 1024–65535." }

            var capturedFingerprint: String? = null
            val captureTrustManager = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) {
                    throw CertificateException("Certyfikat klienta nie jest obsługiwany.")
                }

                override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
                    if (chain.isEmpty()) throw PinnedCertificateException("serwer nie wysłał certyfikatu")
                    val leaf = chain[0]
                    leaf.checkValidity()
                    val digest = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)
                    capturedFingerprint = digest.joinToString("") { "%02X".format(it) }
                }

                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }

            val sslContext = SSLContext.getInstance("TLS").apply {
                init(null, arrayOf<TrustManager>(captureTrustManager), SecureRandom())
            }
            val probeClient = OkHttpClient.Builder()
                .sslSocketFactory(sslContext.socketFactory, captureTrustManager)
                .hostnameVerifier { _, _ -> capturedFingerprint != null }
                .retryOnConnectionFailure(false)
                .followRedirects(false)
                .followSslRedirects(false)
                .callTimeout(10, TimeUnit.SECONDS)
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build()

            val response = request(
                client = probeClient,
                request = Request.Builder()
                    .url("https://$trimmedHost:$port/api/v1/health")
                    .header("Accept", "application/json")
                    .get()
                    .build()
            )
            val health = json.decodeFromString<HealthResponse>(response)
            require(health.status.equals("ok", ignoreCase = true) && health.app == "HomelabControlCenter") {
                "Pod tym adresem nie działa serwer Homelab Control Center."
            }
            val fp = capturedFingerprint ?: throw PinnedCertificateException("nie udało się odczytać certyfikatu serwera")
            ServerProbeResult(
                host = trimmedHost,
                port = port,
                fingerprint = fp,
                app = health.app,
                version = health.version
            )
        }

    private fun client(session: Session): OkHttpClient =
        pinnedClient(session.fingerprint)

    private fun authorizedGet(session: Session, path: String): Request =
        Request.Builder()
            .url(session.baseUrl + path)
            .header("Authorization", "Bearer ${session.accessToken}")
            .header("Accept", "application/json")
            .get()
            .build()

    private fun request(client: OkHttpClient, request: Request): String {
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val serverError = runCatching {
                    json.decodeFromString<Map<String, String>>(body)["error"]
                }.getOrNull()
                throw HomelabHttpException(response.code, serverError)
            }
            return body
        }
    }

    private fun pinnedClient(
        fingerprint: String,
        retryOnConnectionFailure: Boolean = true
    ): OkHttpClient {
        val trustManager = CertificateFingerprintTrustManager(fingerprint)
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier(PinnedCertificateHostnameVerifier(trustManager))
            .retryOnConnectionFailure(retryOnConnectionFailure)
            .followRedirects(false)
            .followSslRedirects(false)
            .callTimeout(20, TimeUnit.SECONDS)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    @SuppressLint("CustomX509TrustManager")
    private class CertificateFingerprintTrustManager(
        fingerprint: String
    ) : X509TrustManager {
        private val expectedHex = fingerprint.replace(":", "").replace(" ", "").trim().uppercase()
        private val expected = decodeFingerprint(expectedHex)

        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) {
            throw CertificateException("Certyfikat klienta nie jest obsługiwany.")
        }

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>,
            authType: String
        ) {
            if (chain.isEmpty()) {
                throw PinnedCertificateException("serwer nie wysłał certyfikatu")
            }
            val peerCertificate = chain[0]
            peerCertificate.checkValidity()
            val actualBytes = MessageDigest.getInstance("SHA-256").digest(peerCertificate.encoded)
            if (!MessageDigest.isEqual(expected, actualBytes)) {
                val actualHex = actualBytes.joinToString("") { "%02X".format(it) }
                throw PinnedCertificateException(
                    "mismatch fingerprint: oczekiwano ${expectedHex.take(12)}…, otrzymano ${actualHex.take(12)}…"
                )
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

        fun matches(certificate: X509Certificate): Boolean {
            val actual = MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
            return MessageDigest.isEqual(expected, actual)
        }

        private fun decodeFingerprint(normalized: String): ByteArray {
            require(normalized.matches(Regex("[A-F0-9]{64}"))) {
                "Fingerprint certyfikatu jest nieprawidłowy."
            }
            return normalized.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        }
    }

    private class PinnedCertificateHostnameVerifier(
        private val trustManager: CertificateFingerprintTrustManager
    ) : javax.net.ssl.HostnameVerifier {
        override fun verify(hostname: String, session: SSLSession): Boolean {
            if (HttpsURLConnection.getDefaultHostnameVerifier().verify(hostname, session)) {
                return true
            }
            // A hostname mismatch is acceptable only for the exact QR-pinned leaf certificate.
            val certificate = session.peerCertificates.firstOrNull() as? X509Certificate
                ?: return false
            return trustManager.matches(certificate)
        }
    }

    private companion object {
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    }
}

internal class HomelabHttpException(
    val statusCode: Int,
    val serverError: String? = null
) : IOException(serverError?.let { "HTTP $statusCode: $it" } ?: "HTTP $statusCode")

internal class PinnedCertificateException(detail: String) : CertificateException(detail)
