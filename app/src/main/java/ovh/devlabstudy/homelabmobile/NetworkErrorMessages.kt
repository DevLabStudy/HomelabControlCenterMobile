package ovh.devlabstudy.homelabmobile

import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlinx.serialization.SerializationException

object NetworkErrorMessages {
    fun pairing(exception: Throwable): String = describe(exception, pairing = true)

    fun refresh(exception: Throwable): String = describe(exception, pairing = false)

    private fun describe(exception: Throwable, pairing: Boolean): String {
        val causes = generateSequence<Throwable>(exception) { it.cause }.toList()
        val http = causes.filterIsInstance<HomelabHttpException>().firstOrNull()
        if (http != null) return httpMessage(http.statusCode, pairing)

        return when {
            causes.any { it is QrExpiredException } ->
                exception.message ?: "Kod QR wygasł. Wygeneruj nowy kod na komputerze."
            causes.any { it is PinnedCertificateException } ->
                "Certyfikat serwera nie zgadza się z kodem QR. Wygeneruj nowy kod."
            causes.any { it is SSLPeerUnverifiedException } ->
                "Nie udało się zweryfikować certyfikatu serwera. Wygeneruj nowy kod QR."
            causes.any { it is SSLHandshakeException } ->
                "Nie można zestawić bezpiecznego połączenia TLS. Sprawdź serwer mobilny i kod QR."
            causes.any { it is UnknownHostException } ->
                "Nie znaleziono serwera. Sprawdź adres komputera i sieć Wi‑Fi telefonu."
            causes.any { it is ConnectException } ->
                "Nie można połączyć z serwerem. Sprawdź tę samą sieć LAN i zaporę na komputerze."
            causes.any { it is SocketTimeoutException || it is InterruptedIOException } ->
                "Serwer nie odpowiada. Sprawdź tę samą sieć LAN i zaporę na komputerze."
            pairing && causes.any { it is SerializationException || it is IllegalArgumentException } ->
                "Kod QR jest nieprawidłowy lub pochodzi z nieobsługiwanej wersji aplikacji."
            pairing ->
                "Parowanie nie powiodło się. Sprawdź serwer mobilny, sieć LAN i zaporę."
            else ->
                "Połączenie zostało przerwane. Sprawdź serwer mobilny, sieć LAN i zaporę."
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
