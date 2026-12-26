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
                fingerprint = payload.fingerprint.uppercase(),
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
            if (!response.isSuccessful) throw HomelabHttpException(response.code)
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
        private val expected = decodeFingerprint(fingerprint)

        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) {
            throw CertificateException("Certyfikat klienta nie jest obsługiwany.")
        }

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>,
            authType: String
        ) {
            if (chain.isEmpty()) {
                throw PinnedCertificateException()
            }
            val peerCertificate = chain[0]
            peerCertificate.checkValidity()
            if (!matches(peerCertificate)) {
                throw PinnedCertificateException()
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

        fun matches(certificate: X509Certificate): Boolean {
            val actual = MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
            return MessageDigest.isEqual(expected, actual)
        }

        private fun decodeFingerprint(fingerprint: String): ByteArray {
            require(fingerprint.matches(Regex("[A-Fa-f0-9]{64}"))) {
                "Fingerprint certyfikatu jest nieprawidłowy."
            }
            return fingerprint.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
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

internal class HomelabHttpException(val statusCode: Int) : IOException("HTTP $statusCode")

internal class PinnedCertificateException : CertificateException()
