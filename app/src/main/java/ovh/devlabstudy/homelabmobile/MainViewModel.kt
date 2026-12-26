package ovh.devlabstudy.homelabmobile

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString

data class MainUiState(
    val session: Session? = null,
    val hosts: List<HostStatus> = emptyList(),
    val services: List<ServiceStatus> = emptyList(),
    val query: String = "",
    val isRefreshing: Boolean = false,
    val isPairing: Boolean = false,
    val autoRefreshSeconds: Int = 30,
    val message: String? = null,
    val lastRefreshLabel: String = "Jeszcze nie odświeżano"
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SecureSessionStore(application)
    private val api = HomelabApi()
    private val json = Json { ignoreUnknownKeys = true }
    private val _uiState = MutableStateFlow(MainUiState(session = store.load()))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()
    private var autoRefreshJob: Job? = null

    init {
        if (_uiState.value.session != null) {
            refresh()
            startAutoRefresh()
        }
    }

    fun pair(qrJson: String) {
        if (_uiState.value.isPairing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPairing = true, message = null) }
            try {
                val payload = json.decodeFromString<PairingPayload>(qrJson)
                payload.validate()
                val session = api.pair(payload, "${Build.MANUFACTURER} ${Build.MODEL}")
                store.save(session)
                _uiState.update {
                    it.copy(
                        session = session,
                        isPairing = false,
                        message = "Połączono bezpiecznie z ${session.host}:${session.port}"
                    )
                }
                refresh()
                startAutoRefresh()
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _uiState.update {
                    it.copy(
                        isPairing = false,
                        message = NetworkErrorMessages.pairing(exception)
                    )
                }
            }
        }
    }

    fun refresh() {
        val session = _uiState.value.session ?: return
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, message = null) }
            val (hostsResult, servicesResult) = kotlinx.coroutines.coroutineScope {
                val h = async { runCatching { api.hosts(session) } }
                val s = async { runCatching { api.services(session) } }
                h.await() to s.await()
            }

            val hostsEx = hostsResult.exceptionOrNull()
            val servicesEx = servicesResult.exceptionOrNull()
            if (hostsEx is CancellationException) throw hostsEx
            if (servicesEx is CancellationException) throw servicesEx

            val authCode = listOfNotNull(
                (hostsEx as? HomelabHttpException)?.statusCode,
                (servicesEx as? HomelabHttpException)?.statusCode
            ).firstOrNull { it == 401 || it == 403 }

            if (authCode != null) {
                store.clear()
                _uiState.update {
                    MainUiState(
                        autoRefreshSeconds = it.autoRefreshSeconds,
                        message = "Urządzenie zostało unieważnione. Zeskanuj nowy kod."
                    )
                }
                autoRefreshJob?.cancel()
                return@launch
            }

            if (hostsEx == null && servicesEx == null) {
                _uiState.update {
                    it.copy(
                        hosts = hostsResult.getOrDefault(emptyList()),
                        services = servicesResult.getOrDefault(emptyList()),
                        isRefreshing = false,
                        lastRefreshLabel = "Zaktualizowano teraz"
                    )
                }
            } else {
                val failedParts = buildList {
                    if (hostsEx != null) add("hosts: ${NetworkErrorMessages.refresh(hostsEx)}")
                    if (servicesEx != null) add("services: ${NetworkErrorMessages.refresh(servicesEx)}")
                }
                _uiState.update {
                    it.copy(
                        hosts = hostsResult.getOrNull() ?: it.hosts,
                        services = servicesResult.getOrNull() ?: it.services,
                        isRefreshing = false,
                        lastRefreshLabel = "Błąd odświeżania",
                        message = failedParts.joinToString(" | ")
                    )
                }
            }
        }
    }

    fun updateQuery(value: String) {
        _uiState.update { it.copy(query = value) }
    }

    fun updateAutoRefresh(seconds: Int) {
        _uiState.update { it.copy(autoRefreshSeconds = seconds.coerceIn(10, 600)) }
        startAutoRefresh()
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun disconnect() {
        autoRefreshJob?.cancel()
        val activeSession = _uiState.value.session
        store.clear()
        if (activeSession == null) {
            _uiState.value = MainUiState(message = "Połączenie zostało usunięte z telefonu.")
            return
        }
        viewModelScope.launch {
            val notifiedPc = runCatching { api.revokeSelf(activeSession) }.isSuccess
            val msg = if (notifiedPc) {
                "Rozłączono i usunięto urządzenie z komputera."
            } else {
                "Usunięto połączenie z telefonu (komputer był nieosiągalny — usuń wpis ręcznie w panelu PC)."
            }
            _uiState.value = MainUiState(message = msg)
        }
    }

    private fun startAutoRefresh() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            while (_uiState.value.session != null) {
                delay(_uiState.value.autoRefreshSeconds * 1_000L)
                refresh()
            }
        }
    }
}
