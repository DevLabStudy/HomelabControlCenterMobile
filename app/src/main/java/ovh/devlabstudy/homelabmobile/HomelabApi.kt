package ovh.devlabstudy.homelabmobile

import android.annotation.SuppressLint
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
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
import java.util.concurrent.TimeUnit

class HomelabApi(private val json: Json = Json { ignoreUnknownKeys = true }) {
    suspend fun pair(payload: PairingPayload, deviceName: String): Session =
        withContext(Dispatchers.IO) {
            payload.validate()
            val response = request(
                client = pinnedClient(payload.fingerprint),
                request = Request.Builder()
                    .url("https://${payload.host}:${payload.port}/api/v1/pair")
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
                val apiMessage = Regex("\"error\"\\s*:\\s*\"([^\"]+)\"")
                    .find(body)
                    ?.groupValues
                    ?.getOrNull(1)
                throw IllegalStateException(
                    apiMessage ?: "Błąd API HTTP ${response.code}."
                )
            }
            return body
        }
    }

    private fun pinnedClient(fingerprint: String): OkHttpClient {
        val trustManager = CertificateFingerprintTrustManager(fingerprint)
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    @SuppressLint("CustomX509TrustManager")
    private class CertificateFingerprintTrustManager(
        fingerprint: String
    ) : X509TrustManager {
        private val expected = fingerprint.replace(":", "").uppercase()

        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) =
            Unit

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>,
            authType: String
        ) {
            if (chain.isEmpty()) {
                throw CertificateException("Serwer nie przesłał certyfikatu.")
            }
            val actual = MessageDigest.getInstance("SHA-256")
                .digest(chain[0].encoded)
                .joinToString("") { "%02X".format(it) }
            if (!constantTimeEquals(expected, actual)) {
                throw CertificateException(
                    "Certyfikat TLS nie pasuje do fingerprintu z kodu QR."
                )
            }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

        private fun constantTimeEquals(left: String, right: String): Boolean {
            if (left.length != right.length) return false
            var difference = 0
            for (index in left.indices) {
                difference = difference or (left[index].code xor right[index].code)
            }
            return difference == 0
        }
    }

    private companion object {
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    }
}
