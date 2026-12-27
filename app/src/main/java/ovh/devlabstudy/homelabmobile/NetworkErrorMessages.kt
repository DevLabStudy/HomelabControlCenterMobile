package ovh.devlabstudy.homelabmobile

import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlinx.serialization.SerializationException

object NetworkErrorMessages {
    fun pairing(exception: Throwable): String = describe(exception, pairing = true)

    fun refresh(exception: Throwable): String = describe(exception, pairing = false)

    private fun describe(exception: Throwable, pairing: Boolean): String {
        val causes = generateSequence<Throwable>(exception) { it.cause }.toList()
        val http = causes.filterIsInstance<HomelabHttpException>().firstOrNull()
        if (http != null) {
            if (http.statusCode !in listOf(401, 403) && !http.serverError.isNullOrBlank()) {
                return http.serverError
            }
            return httpMessage(http.statusCode, pairing)
        }

        val pinned = causes.filterIsInstance<PinnedCertificateException>().firstOrNull()
        if (pinned != null) {
            val detail = pinned.message?.takeIf { it.isNotBlank() } ?: "niezgodny fingerprint"
            return "Certyfikat serwera nie zgadza się z kodem QR (TLS: $detail). Wygeneruj nowy kod."
        }

        val detail = causes.asReversed()
            .firstNotNullOfOrNull { it.message?.trim()?.takeIf(String::isNotEmpty) }

        return when {
            causes.any { it is QrExpiredException } ->
                exception.message ?: "Kod QR wygasł. Wygeneruj nowy kod na komputerze."
            causes.any { it is CertificateExpiredException || it is CertificateNotYetValidException } ->
                "TLS: certyfikat serwera wygasł lub ma nieprawidłową datę${detail?.let { " ($it)" }.orEmpty()}."
            causes.any { it is SSLPeerUnverifiedException } ->
                "TLS: nie udało się zweryfikować certyfikatu/hosta${detail?.let { " ($it)" }.orEmpty()}. Wygeneruj nowy kod QR."
            causes.any { it is SSLHandshakeException || it is CertificateException } ->
                "Nie można zestawić bezpiecznego połączenia TLS${detail?.let { " ($it)" }.orEmpty()}. Sprawdź serwer mobilny i kod QR."
            causes.any { it is UnknownHostException } ->
                "Nie znaleziono serwera. Sprawdź adres komputera i sieć Wi‑Fi telefonu."
            causes.any { it is ConnectException } ->
                "Nie można połączyć z serwerem. Sprawdź tę samą sieć LAN i zaporę na komputerze."
            causes.any { it is SocketTimeoutException || it is InterruptedIOException } ->
                "Serwer nie odpowiada. Sprawdź tę samą sieć LAN i zaporę na komputerze."
            pairing && causes.any { it is SerializationException || it is IllegalArgumentException } ->
                detail ?: "Kod QR jest nieprawidłowy lub pochodzi z nieobsługiwanej wersji aplikacji."
            pairing ->
                "Parowanie nie powiodło się${detail?.let { " ($it)" }.orEmpty()}. Sprawdź serwer mobilny, sieć LAN i zaporę."
            else ->
                "Połączenie zostało przerwane${detail?.let { " ($it)" }.orEmpty()}. Sprawdź serwer mobilny, sieć LAN i zaporę."
        }
    }

    private fun httpMessage(statusCode: Int, pairing: Boolean): String {
        if (pairing) {
            return when (statusCode) {
                400, 401, 403, 410 ->
                    "Kod parowania wygasł lub jest nieprawidłowy. Wygeneruj nowy."
                404 ->
                    "Brak zgodnego serwera mobilnego pod tym adresem. Sprawdź wersję aplikacji PC."
                409 ->
                    "Ten kod parowania został już użyty. Wygeneruj nowy."
                429 ->
                    "Zbyt wiele prób parowania. Poczekaj i wygeneruj nowy kod."
                in 500..599 ->
                    "Serwer mobilny zgłosił błąd. Spróbuj ponownie po chwili."
                else ->
                    "Serwer odrzucił parowanie (HTTP $statusCode)."
            }
        }

        return when (statusCode) {
            401, 403 ->
                "Połączenie urządzenia wygasło lub zostało unieważnione. Zeskanuj nowy kod."
            404 ->
                "Serwer mobilny nie udostępnia wymaganej usługi. Sprawdź wersję aplikacji PC."
            429 ->
                "Zbyt wiele żądań. Odświeżanie zostanie ponowione później."
            in 500..599 ->
                "Serwer mobilny jest chwilowo niedostępny. Spróbuj ponownie."
            else ->
                "Serwer zwrócił błąd (HTTP $statusCode)."
        }
    }
}
