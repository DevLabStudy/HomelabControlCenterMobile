package ovh.devlabstudy.homelabmobile

import android.app.Application
import android.content.Context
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class HostOverride(
    /** null = brak nadpisania (użyj wartości z serwera), "" = świadomie wyczyszczone przez użytkownika. */
    val name: String? = null,
    val address: String? = null,
    val macAddress: String? = null,
    val notes: String? = null
)

data class PendingManualPair(
    val host: String,
    val port: Int,
    val token: String,
    val fingerprint: String,
    val serverVersion: String
)

data class MainUiState(
    val session: Session? = null,
    val hosts: List<HostStatus> = emptyList(),
    val services: List<ServiceStatus> = emptyList(),
    val dockerConnected: Boolean = false,
    val dockerContainers: List<ServiceStatus> = emptyList(),
    val dockerActionLoadingId: String? = null,
    val selectedHost: HostStatus? = null,
    val terminalOutput: String = "",
    val isExecutingCommand: Boolean = false,
    val isSendingWol: Boolean = false,
    val query: String = "",
    val isRefreshing: Boolean = false,
    val isPairing: Boolean = false,
    val isTestingConnection: Boolean = false,
    val connectionTestResult: String? = null,
    val pendingManualPair: PendingManualPair? = null,
    val autoRefreshSeconds: Int = 30,
    val message: String? = null,
    val errorBanner: String? = null,
    val lastRefreshLabel: String = "Jeszcze nie odświeżano"
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SecureSessionStore(application)
    private val overridePrefs = application.getSharedPreferences("homelab_host_overrides", Context.MODE_PRIVATE)
    private val api = HomelabApi()
    private val json = Json { ignoreUnknownKeys = true }
    private val hostOverrides: MutableMap<String, HostOverride> = loadHostOverrides()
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
            _uiState.update {
                it.copy(
                    isPairing = true,
                    message = null,
                    errorBanner = null,
                    connectionTestResult = null
                )
            }
            try {
                val payload = json.decodeFromString<PairingPayload>(qrJson.trim())
                payload.validate()
                val session = api.pair(payload, "${Build.MANUFACTURER} ${Build.MODEL}")
                store.save(session)
                _uiState.update {
                    it.copy(
                        session = session,
                        isPairing = false,
                        errorBanner = null,
                        message = "Połączono bezpiecznie z ${session.host}:${session.port}"
                    )
                }
                refresh()
                startAutoRefresh()
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                val err = NetworkErrorMessages.pairing(exception)
                _uiState.update {
                    it.copy(
                        isPairing = false,
                        errorBanner = err
                    )
                }
            }
        }
    }

    fun pairManual(host: String, portText: String, token: String, fingerprint: String) {
        if (_uiState.value.isPairing) return
        val trimmedHost = host.trim()
        val parsedPort = portText.trim().toIntOrNull()
        val trimmedToken = token.trim()
        val trimmedFingerprint = fingerprint.trim().replace(":", "")

        if (trimmedHost.isBlank()) {
            _uiState.update { it.copy(errorBanner = "Podaj adres IP komputera (np. 192.168.1.25).") }
            return
        }
        if (parsedPort == null || parsedPort !in 1024..65535) {
            _uiState.update { it.copy(errorBanner = "Port musi być liczbą z zakresu 1024–65535 (domyślnie 8443).") }
            return
        }
        if (trimmedToken.length < 32) {
            _uiState.update { it.copy(errorBanner = "Wpisz poprawny token parowania z aplikacji PC (min. 32 znaki).") }
            return
        }

        if (trimmedFingerprint.isNotEmpty()) {
            val payload = PairingPayload(
                version = 1,
                app = "HomelabControlCenter",
                host = trimmedHost,
                port = parsedPort,
                tls = true,
                token = trimmedToken,
                fingerprint = trimmedFingerprint
            )
            viewModelScope.launch {
                _uiState.update { it.copy(isPairing = true, errorBanner = null, message = null) }
                try {
                    val session = api.pair(payload, "${Build.MANUFACTURER} ${Build.MODEL}")
                    store.save(session)
                    _uiState.update {
                        it.copy(
                            session = session,
                            isPairing = false,
                            errorBanner = null,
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
                            errorBanner = NetworkErrorMessages.pairing(exception)
                        )
                    }
                }
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isPairing = true, errorBanner = null, message = null) }
            try {
                val probe = api.probeServer(trimmedHost, parsedPort)
                _uiState.update {
                    it.copy(
                        isPairing = false,
                        pendingManualPair = PendingManualPair(
                            host = probe.host,
                            port = probe.port,
                            token = trimmedToken,
                            fingerprint = probe.fingerprint,
                            serverVersion = probe.version
                        )
                    )
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _uiState.update {
                    it.copy(
                        isPairing = false,
                        errorBanner = NetworkErrorMessages.pairing(exception)
                    )
                }
            }
        }
    }

    fun confirmPendingManualPair() {
        val pending = _uiState.value.pendingManualPair ?: return
        if (_uiState.value.isPairing) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isPairing = true,
                    pendingManualPair = null,
                    errorBanner = null
                )
            }
            try {
                val payload = PairingPayload(
                    version = 1,
                    app = "HomelabControlCenter",
                    host = pending.host,
                    port = pending.port,
                    tls = true,
                    token = pending.token,
                    fingerprint = pending.fingerprint
                )
                val session = api.pair(payload, "${Build.MANUFACTURER} ${Build.MODEL}")
                store.save(session)
                _uiState.update {
                    it.copy(
                        session = session,
                        isPairing = false,
                        errorBanner = null,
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
                        errorBanner = NetworkErrorMessages.pairing(exception)
                    )
                }
            }
        }
    }

    fun cancelPendingManualPair() {
        _uiState.update { it.copy(pendingManualPair = null) }
    }

    fun testManualConnection(host: String, portText: String, fingerprint: String) {
        if (_uiState.value.isTestingConnection) return
        val trimmedHost = host.trim()
        val parsedPort = portText.trim().toIntOrNull()
        val trimmedFingerprint = fingerprint.trim().replace(":", "")

        if (trimmedHost.isBlank()) {
            _uiState.update { it.copy(errorBanner = "Podaj adres IP komputera.") }
            return
        }
        if (parsedPort == null || parsedPort !in 1024..65535) {
            _uiState.update { it.copy(errorBanner = "Port musi być z zakresu 1024–65535.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTestingConnection = true,
                    connectionTestResult = null,
                    errorBanner = null
                )
            }
            try {
                val probe = api.testConnection(trimmedHost, parsedPort, trimmedFingerprint.ifEmpty { null })
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionTestResult = "Połączono z ${probe.app} v${probe.version} (${probe.host}:${probe.port})\nSHA-256: ${probe.fingerprint}"
                    )
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _uiState.update {
                    it.copy(
                        isTestingConnection = false,
                        errorBanner = NetworkErrorMessages.pairing(exception)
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
            val (hostsResult, servicesResult, dockerResult) = kotlinx.coroutines.coroutineScope {
                val h = async { runCatching { api.hosts(session) } }
                val s = async { runCatching { api.services(session) } }
                val d = async { runCatching { api.dockerContainers(session) } }
                Triple(h.await(), s.await(), d.await())
            }

            val hostsEx = hostsResult.exceptionOrNull()
            val servicesEx = servicesResult.exceptionOrNull()
            val dockerEx = dockerResult.exceptionOrNull()
            if (hostsEx is CancellationException) throw hostsEx
            if (servicesEx is CancellationException) throw servicesEx
            if (dockerEx is CancellationException) throw dockerEx

            val authCode = listOfNotNull(
                (hostsEx as? HomelabHttpException)?.statusCode,
                (servicesEx as? HomelabHttpException)?.statusCode,
                (dockerEx as? HomelabHttpException)?.statusCode
            ).firstOrNull { it == 401 || it == 403 }

            if (authCode != null) {
                store.clear()
                _uiState.update {
                    MainUiState(
                        autoRefreshSeconds = it.autoRefreshSeconds,
                        errorBanner = "Urządzenie zostało unieważnione. Zeskanuj nowy kod QR."
                    )
                }
                autoRefreshJob?.cancel()
                return@launch
            }

            val rawHosts = hostsResult.getOrNull() ?: _uiState.value.hosts
            val newHosts = applyHostOverrides(rawHosts)
            val updatedSelectedHost = _uiState.value.selectedHost?.let { current ->
                newHosts.firstOrNull { it.effectiveId == current.effectiveId } ?: current
            }
            val dockerSnapshot = dockerResult.getOrNull()

            if (hostsEx == null && servicesEx == null) {
                _uiState.update {
                    it.copy(
                        hosts = newHosts,
                        selectedHost = updatedSelectedHost,
                        services = servicesResult.getOrDefault(emptyList()),
                        dockerConnected = dockerSnapshot?.connected ?: it.dockerConnected,
                        dockerContainers = dockerSnapshot?.containers ?: it.dockerContainers,
                        isRefreshing = false,
                        errorBanner = null,
                        lastRefreshLabel = "Zaktualizowano teraz"
                    )
                }
            } else {
                val failedParts = buildList {
                    if (hostsEx != null) add("Hosty: ${NetworkErrorMessages.refresh(hostsEx)}")
                    if (servicesEx != null) add("Usługi: ${NetworkErrorMessages.refresh(servicesEx)}")
                }
                val errMsg = failedParts.joinToString("\n")
                _uiState.update {
                    it.copy(
                        hosts = newHosts,
                        selectedHost = updatedSelectedHost,
                        services = servicesResult.getOrNull() ?: it.services,
                        dockerConnected = dockerSnapshot?.connected ?: it.dockerConnected,
                        dockerContainers = dockerSnapshot?.containers ?: it.dockerContainers,
                        isRefreshing = false,
                        lastRefreshLabel = "Błąd połączenia",
                        errorBanner = errMsg
                    )
                }
            }
        }
    }

    fun selectHost(host: HostStatus) {
        _uiState.update {
            it.copy(
                selectedHost = host,
                terminalOutput = if (it.selectedHost?.effectiveId == host.effectiveId) {
                    it.terminalOutput
                } else {
                    "[Gotowy do wykonywania poleceń SSH na ${host.name} (${host.address})]\n"
                }
            )
        }
    }

    fun clearSelectedHost() {
        _uiState.update { it.copy(selectedHost = null) }
    }

    fun clearTerminal() {
        val host = _uiState.value.selectedHost
        val header = if (host != null) "[${host.name} • ${host.address}]\n" else ""
        _uiState.update { it.copy(terminalOutput = header) }
    }

    fun runHostCommand(command: String) {
        val session = _uiState.value.session ?: return
        val host = _uiState.value.selectedHost ?: return
        val trimmed = command.trim()
        if (trimmed.isEmpty() || _uiState.value.isExecutingCommand) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExecutingCommand = true,
                    errorBanner = null,
                    terminalOutput = it.terminalOutput + "\n$ $trimmed\n"
                )
            }
            try {
                val res = api.execHostCommand(session, host.effectiveId, trimmed)
                val out = buildString {
                    if (res.stdout.isNotBlank()) append(res.stdout.trimEnd()).append('\n')
                    if (res.stderr.isNotBlank()) append("[stderr] ").append(res.stderr.trimEnd()).append('\n')
                    if (res.stdout.isBlank() && res.stderr.isBlank()) append("(brak wyjścia)\n")
                    append("[exit ${res.exitCode}]\n")
                }
                _uiState.update {
                    it.copy(
                        isExecutingCommand = false,
                        terminalOutput = it.terminalOutput + out
                    )
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                val err = NetworkErrorMessages.refresh(exception)
                _uiState.update {
                    it.copy(
                        isExecutingCommand = false,
                        terminalOutput = it.terminalOutput + "[BŁĄD] $err\n",
                        errorBanner = err
                    )
                }
            }
        }
    }

    fun sendWakeOnLan() {
        val session = _uiState.value.session ?: return
        val host = _uiState.value.selectedHost ?: return
        if (_uiState.value.isSendingWol) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingWol = true, errorBanner = null) }
            try {
                val res = api.wakeOnLan(session, host.effectiveId, host.macAddress)
                _uiState.update {
                    it.copy(
                        isSendingWol = false,
                        message = "Wysłano pakiet Wake-on-LAN do ${host.name} (${res.macAddress})."
                    )
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _uiState.update {
                    it.copy(
                        isSendingWol = false,
                        errorBanner = NetworkErrorMessages.refresh(exception)
                    )
                }
            }
        }
    }

    fun runDockerAction(containerId: String, action: String) {
        val session = _uiState.value.session ?: return
        if (_uiState.value.dockerActionLoadingId != null) return

        viewModelScope.launch {
            _uiState.update { it.copy(dockerActionLoadingId = containerId, errorBanner = null) }
            try {
                api.dockerAction(session, containerId, action)
                val snapshot = api.dockerContainers(session)
                _uiState.update {
                    it.copy(
                        dockerActionLoadingId = null,
                        dockerConnected = snapshot.connected,
                        dockerContainers = snapshot.containers,
                        message = "Wykonano '$action' na kontenerze."
                    )
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _uiState.update {
                    it.copy(
                        dockerActionLoadingId = null,
                        errorBanner = NetworkErrorMessages.refresh(exception)
                    )
                }
            }
        }
    }

    fun getHostOverrideNotes(hostId: String): String =
        hostOverrides[hostId]?.notes.orEmpty()

    fun updateHostDetails(
        hostId: String,
        name: String,
        address: String,
        macAddress: String,
        notes: String
    ): String? {
        val trimmedName = name.trim()
        val trimmedAddress = address.trim()
        val rawMac = macAddress.trim()

        if (trimmedName.isEmpty() || trimmedAddress.isEmpty()) {
            return "Nazwa i adres IP/hostname nie mogą być puste."
        }
        if (!MacAddressUtils.isValidOrEmpty(rawMac)) {
            return "Nieprawidłowy format MAC. Użyj XX:XX:XX:XX:XX:XX lub XX-XX-XX-XX-XX-XX (bez mieszania separatorów)."
        }

        // Preserve "" as an explicit clear so applyHostOverrides does not revert to the server value.
        val normalizedMac = if (rawMac.isEmpty()) "" else MacAddressUtils.normalize(rawMac)
        val override = HostOverride(
            name = trimmedName,
            address = trimmedAddress,
            macAddress = normalizedMac,
            notes = notes.trim()
        )
        hostOverrides[hostId] = override
        saveHostOverrides()

        _uiState.update { state ->
            val updatedHosts = state.hosts.map { host ->
                if (host.effectiveId == hostId) {
                    host.copy(
                        name = trimmedName,
                        address = trimmedAddress,
                        macAddress = normalizedMac
                    )
                } else {
                    host
                }
            }
            val updatedSelected = state.selectedHost?.let { sel ->
                if (sel.effectiveId == hostId) {
                    sel.copy(
                        name = trimmedName,
                        address = trimmedAddress,
                        macAddress = normalizedMac
                    )
                } else {
                    sel
                }
            }
            state.copy(
                hosts = updatedHosts,
                selectedHost = updatedSelected,
                message = "Zapisano lokalne zmiany urządzenia."
            )
        }
        return null
    }

    private fun applyHostOverrides(hosts: List<HostStatus>): List<HostStatus> {
        if (hostOverrides.isEmpty()) return hosts
        return hosts.map { host ->
            val ov = hostOverrides[host.effectiveId] ?: return@map host
            host.copy(
                name = ov.name ?: host.name,
                address = ov.address ?: host.address,
                macAddress = ov.macAddress ?: host.macAddress
            )
        }
    }

    private fun loadHostOverrides(): MutableMap<String, HostOverride> {
        val raw = overridePrefs.getString("overrides_json", null) ?: return mutableMapOf()
        return runCatching {
            json.decodeFromString<Map<String, HostOverride>>(raw).toMutableMap()
        }.getOrDefault(mutableMapOf())
    }

    private fun saveHostOverrides() {
        val encoded = runCatching { json.encodeToString(hostOverrides.toMap()) }.getOrNull() ?: return
        overridePrefs.edit().putString("overrides_json", encoded).apply()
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

    fun dismissError() {
        _uiState.update { it.copy(errorBanner = null) }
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
