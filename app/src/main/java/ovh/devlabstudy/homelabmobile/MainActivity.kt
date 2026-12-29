package ovh.devlabstudy.homelabmobile

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        }
        enableEdgeToEdge()
        setContent {
            HomelabTheme {
                HomelabApp(viewModel)
            }
        }
    }
}

private enum class AppScreen {
    Pair,
    Dashboard,
    HostDetails,
    Scanner
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomelabApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var scanning by rememberSaveable { mutableStateOf(false) }
    val screen = when {
        scanning -> AppScreen.Scanner
        state.session == null -> AppScreen.Pair
        state.selectedHost != null -> AppScreen.HostDetails
        else -> AppScreen.Dashboard
    }

    BackHandler(enabled = screen == AppScreen.HostDetails) {
        viewModel.clearSelectedHost()
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        topBar = {
            if (screen != AppScreen.Scanner) {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        if (screen == AppScreen.HostDetails) {
                            IconButton(onClick = viewModel::clearSelectedHost) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Powrót"
                                )
                            }
                        }
                    },
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (screen == AppScreen.HostDetails) {
                                    state.selectedHost?.name ?: "Szczegóły hosta"
                                } else {
                                    "HOMELAB CONTROL CENTER"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                when {
                                    state.session == null -> "Mobilny klient"
                                    screen == AppScreen.HostDetails ->
                                        state.selectedHost?.address ?: ""
                                    else -> "${state.session!!.host}:${state.session!!.port}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    },
                    actions = {
                        if (state.session != null && screen != AppScreen.HostDetails) {
                            TextButton(onClick = viewModel::disconnect) {
                                Text("Rozłącz")
                            }
                        }
                    }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                (fadeIn(animationSpec = tween(150)) togetherWith fadeOut(animationSpec = tween(120)))
                    .using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            label = "screen-transition",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) { target ->
            Box(modifier = Modifier.fillMaxSize()) {
                when (target) {
                    AppScreen.Pair -> PairScreen(
                        state = state,
                        onScan = { scanning = true },
                        onManualPair = viewModel::pairManual,
                        onTestConnection = viewModel::testManualConnection,
                        onPasteJson = viewModel::pair,
                        onDismissError = viewModel::dismissError
                    )
                    AppScreen.Scanner -> ScannerScreen(
                        onCancel = { scanning = false },
                        onQr = {
                            scanning = false
                            viewModel.pair(it)
                        }
                    )
                    AppScreen.Dashboard -> DashboardScreen(
                        state = state,
                        onRefresh = viewModel::refresh,
                        onQuery = viewModel::updateQuery,
                        onAutoRefresh = viewModel::updateAutoRefresh,
                        onDismissError = viewModel::dismissError,
                        onSelectHost = viewModel::selectHost,
                        onDockerAction = viewModel::runDockerAction
                    )
                    AppScreen.HostDetails -> state.selectedHost?.let { host ->
                        HostDetailsScreen(
                            host = host,
                            state = state,
                            onBack = viewModel::clearSelectedHost,
                            onRefresh = viewModel::refresh,
                            onRunCommand = viewModel::runHostCommand,
                            onClearTerminal = viewModel::clearTerminal,
                            onWakeOnLan = viewModel::sendWakeOnLan,
                            onSaveHostDetails = { name, address, mac, notes ->
                                viewModel.updateHostDetails(host.effectiveId, name, address, mac, notes)
                            },
                            initialNotes = viewModel.getHostOverrideNotes(host.effectiveId),
                            knownHosts = state.hosts,
                            onDismissError = viewModel::dismissError
                        )
                    }
                }
            }
        }
    }

    state.pendingManualPair?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::cancelPendingManualPair,
            title = { Text("Zweryfikuj certyfikat PC") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Połączono z serwerem Homelab Control Center (${pending.host}:${pending.port}, v${pending.serverVersion}).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Sprawdź, czy poniższy fingerprint SHA-256 zgadza się z tym widocznym na ekranie komputera:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        pending.fingerprint,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(onClick = viewModel::confirmPendingManualPair) {
                    Text("Zaufaj i połącz")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelPendingManualPair) {
                    Text("Anuluj")
                }
            }
        )
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    onRetry: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF3B151B)
        ),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = Color(0xFFFF6B78),
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFFD6DA)
                )
                if (onRetry != null) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = onRetry,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Ponów próbę", color = Color(0xFFFF8A95))
                    }
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Zamknij błąd",
                    tint = Color(0xFFFFB3BA),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun PairScreen(
    state: MainUiState,
    onScan: () -> Unit,
    onManualPair: (host: String, port: String, token: String, fingerprint: String) -> Unit,
    onTestConnection: (host: String, port: String, fingerprint: String) -> Unit,
    onPasteJson: (String) -> Unit,
    onDismissError: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var showManual by rememberSaveable { mutableStateOf(false) }
    var hostInput by rememberSaveable { mutableStateOf("") }
    var portInput by rememberSaveable { mutableStateOf("8443") }
    var tokenInput by rememberSaveable { mutableStateOf("") }
    var fingerprintInput by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(104.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Icon(
                Icons.Default.QrCodeScanner,
                contentDescription = null,
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxSize(),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            "Połącz telefon z PC",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Zeskanuj kod QR z aplikacji PC (Urządzenia i Mobile) lub połącz się ręcznie przez IP i port.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (state.errorBanner != null) {
            Spacer(Modifier.height(16.dp))
            ErrorBanner(
                message = state.errorBanner,
                onDismiss = onDismissError
            )
        }

        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onScan,
            enabled = !state.isPairing,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (state.isPairing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(if (state.isPairing) "Parowanie..." else "Skanuj kod QR")
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showManual = !showManual },
                enabled = !state.isPairing,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    if (showManual) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Wpisz IP ręcznie")
            }
            OutlinedButton(
                onClick = {
                    val clip = clipboard.getText()?.text?.trim().orEmpty()
                    if (clip.isNotEmpty()) {
                        onPasteJson(clip)
                    }
                },
                enabled = !state.isPairing
            ) {
                Icon(
                    Icons.Default.ContentPaste,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Wklej JSON")
            }
        }

        if (showManual) {
            Spacer(Modifier.height(14.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Połączenie ręczne (HTTPS)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it },
                            label = { Text("Adres IP PC") },
                            placeholder = { Text("192.168.1.25") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { portInput = it.filter(Char::isDigit) },
                            label = { Text("Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(96.dp)
                        )
                    }
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("Token parowania") },
                        placeholder = { Text("Wklej token z ekranu PC") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fingerprintInput,
                        onValueChange = { fingerprintInput = it },
                        label = { Text("Fingerprint SHA-256 (opcjonalnie)") },
                        placeholder = { Text("Zostaw puste, aby zweryfikować przy połączeniu") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (state.connectionTestResult != null) {
                        Text(
                            state.connectionTestResult,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF00D084)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onTestConnection(hostInput, portInput, fingerprintInput)
                            },
                            enabled = !state.isTestingConnection && !state.isPairing,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (state.isTestingConnection) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("Testuj")
                        }
                        Button(
                            onClick = {
                                onManualPair(hostInput, portInput, tokenInput, fingerprintInput)
                            },
                            enabled = !state.isPairing,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Połącz")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerScreen(onCancel: () -> Unit, onQr: (String) -> Unit) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { hasPermission = it }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (hasPermission) {
            QrCameraPreview(onQrCode = onQr)
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Skaner wymaga dostępu do aparatu.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Zezwól na kamerę")
                }
            }
        }
        TextButton(
            onClick = onCancel,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            Text("Zamknij", color = Color.White)
        }
        Text(
            "Nakieruj kamerę na kod QR z komputera",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.68f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            color = Color.White
        )
    }
}

@Composable
private fun DashboardScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onQuery: (String) -> Unit,
    onAutoRefresh: (Int) -> Unit,
    onDismissError: () -> Unit,
    onSelectHost: (HostStatus) -> Unit,
    onDockerAction: (containerId: String, action: String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        "Hosty (${state.hosts.size})",
        "Usługi (${state.services.size})",
        "Docker (${state.dockerContainers.size})"
    )
    val query = state.query.trim()
    val filteredHosts = state.hosts.filter {
        query.isBlank() ||
            listOf(it.name, it.address, it.type, it.status)
                .any { value -> value.contains(query, ignoreCase = true) }
    }
    val filteredServices = state.services.filter {
        query.isBlank() ||
            listOf(it.name, it.type, it.status, it.url.orEmpty())
                .any { value -> value.contains(query, ignoreCase = true) }
    }
    val filteredDocker = state.dockerContainers.filter {
        query.isBlank() ||
            listOf(it.name, it.type, it.status, it.url.orEmpty())
                .any { value -> value.contains(query, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.errorBanner != null) {
                ErrorBanner(
                    message = state.errorBanner,
                    onDismiss = onDismissError,
                    onRetry = onRefresh
                )
            }
            OutlinedTextField(
                value = state.query,
                onValueChange = onQuery,
                label = { Text("Szukaj po nazwie, adresie, typie lub statusie") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Timer, contentDescription = null)
                Text("Auto:", style = MaterialTheme.typography.labelMedium)
                listOf(15, 30, 60).forEach { seconds ->
                    AssistChip(
                        onClick = { onAutoRefresh(seconds) },
                        label = { Text("${seconds}s") },
                        enabled = state.autoRefreshSeconds != seconds
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onRefresh, enabled = !state.isRefreshing) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Odśwież")
                    }
                }
            }
            Text(
                "${state.lastRefreshLabel} • auto co ${state.autoRefreshSeconds}s",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                (fadeIn(animationSpec = tween(150)) togetherWith fadeOut(animationSpec = tween(120)))
                    .using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            label = "list-transition",
            modifier = Modifier.fillMaxSize()
        ) { tab ->
            Box(modifier = Modifier.fillMaxSize()) {
                when (tab) {
                    0 -> StatusList(
                        items = filteredHosts,
                        emptyText = "Brak hostów dla aktywnego filtra.",
                        itemContent = { HostCard(it, onClick = { onSelectHost(it) }) }
                    )
                    1 -> StatusList(
                        items = filteredServices,
                        emptyText = "Brak usług dla aktywnego filtra.",
                        itemContent = { ServiceCard(it) }
                    )
                    else -> StatusList(
                        items = filteredDocker,
                        emptyText = if (state.dockerConnected) {
                            "Brak kontenerów Docker."
                        } else {
                            "Orbit API nie jest połączone na komputerze PC."
                        },
                        itemContent = {
                            DockerContainerCard(
                                container = it,
                                isLoading = state.dockerActionLoadingId == it.id,
                                onAction = { action -> onDockerAction(it.id, action) }
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HostDetailsScreen(
    host: HostStatus,
    state: MainUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRunCommand: (String) -> Unit,
    onClearTerminal: () -> Unit,
    onWakeOnLan: () -> Unit,
    onSaveHostDetails: (name: String, address: String, mac: String, notes: String) -> String?,
    initialNotes: String,
    knownHosts: List<HostStatus>,
    onDismissError: () -> Unit
) {
    var commandInput by rememberSaveable(host.effectiveId) { mutableStateOf("") }
    var showEditDialog by rememberSaveable(host.effectiveId) { mutableStateOf(false) }
    val quickCommands = listOf("uptime", "df -h", "free -m", "docker ps")

    if (showEditDialog) {
        HostEditDialog(
            host = host,
            initialNotes = initialNotes,
            knownHosts = knownHosts,
            onDismiss = { showEditDialog = false },
            onSave = { name, address, mac, notes ->
                val error = onSaveHostDetails(name, address, mac, notes)
                if (error == null) {
                    showEditDialog = false
                }
                error
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.errorBanner != null) {
            ErrorBanner(
                message = state.errorBanner,
                onDismiss = onDismissError
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (host.online) Icons.Default.Cloud else Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = if (host.online) Color(0xFF00D084) else Color(0xFFFF5A67),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(host.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${host.address} • ${host.type}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        formatHostLatency(host),
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Text(
                    "Status: ${host.status}" + (host.macAddress?.takeIf { it.isNotBlank() }?.let { " • MAC: $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onRefresh,
                enabled = !state.isRefreshing,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ping / Odśwież")
            }
            Button(
                onClick = onWakeOnLan,
                enabled = !state.isSendingWol && !host.macAddress.isNullOrBlank(),
                modifier = Modifier.weight(1f)
            ) {
                if (state.isSendingWol) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(if (host.macAddress.isNullOrBlank()) "Brak MAC" else "Obudź (WoL)")
            }
        }

        OutlinedButton(
            onClick = { showEditDialog = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (host.macAddress.isNullOrBlank()) "Dodaj adres MAC (dla Wake-on-LAN)" else "Edytuj urządzenie / MAC")
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Szybki Terminal SSH",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearTerminal) {
                        Text("Wyczyść")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickCommands.forEach { cmd ->
                        AssistChip(
                            onClick = { onRunCommand(cmd) },
                            enabled = !state.isExecutingCommand,
                            label = {
                                Text(
                                    cmd,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF07080A))
                        .padding(12.dp)
                ) {
                    Text(
                        text = state.terminalOutput,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF3898B8),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = commandInput,
                        onValueChange = { commandInput = it },
                        label = { Text("Polecenie SSH") },
                        placeholder = { Text("np. uptime") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions.Default,
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val cmd = commandInput
                                commandInput = ""
                                onRunCommand(cmd)
                            }
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val cmd = commandInput
                            commandInput = ""
                            onRunCommand(cmd)
                        },
                        enabled = commandInput.isNotBlank() && !state.isExecutingCommand
                    ) {
                        if (state.isExecutingCommand) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Wyślij")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> StatusList(
    items: List<T>,
    emptyText: String = "Brak wyników dla aktywnego filtra.",
    itemContent: @Composable (T) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (items.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        emptyText,
                        modifier = Modifier.padding(20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(items) { itemContent(it) }
        }
    }
}

private fun formatHostLatency(host: HostStatus): String =
    if (!host.online || host.latencyMs == null || host.latencyMs < 0) {
        "—"
    } else if (host.latencyMs == 0L) {
        "<1 ms"
    } else {
        "${host.latencyMs} ms"
    }

@Composable
private fun HostCard(host: HostStatus, onClick: () -> Unit) {
    StatusCard(
        title = host.name,
        subtitle = "${host.address} • ${host.type}",
        status = host.status,
        latency = formatHostLatency(host),
        online = host.online,
        onClick = onClick
    )
}

@Composable
private fun ServiceCard(service: ServiceStatus) {
    StatusCard(
        title = service.name,
        subtitle = service.type,
        status = service.status,
        latency = service.url,
        online = service.status.contains("up", ignoreCase = true)
    )
}

@Composable
private fun DockerContainerCard(
    container: ServiceStatus,
    isLoading: Boolean,
    onAction: (String) -> Unit
) {
    val online = container.status.contains("up", ignoreCase = true) ||
        container.status.contains("running", ignoreCase = true)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (online) Color(0xFF00D084) else Color(0xFFFF5A67))
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        container.name,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        container.type,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        container.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onAction("start") },
                    enabled = !isLoading,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Start", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { onAction("stop") },
                    enabled = !isLoading,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { onAction("restart") },
                    enabled = !isLoading,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Restart", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun StatusCard(
    title: String,
    subtitle: String,
    status: String,
    latency: String?,
    online: Boolean,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (online) Icons.Default.Cloud else Icons.Default.CloudOff,
                contentDescription = null,
                tint = if (online) Color(0xFF00D084) else Color(0xFFFF5A67),
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (online) Color(0xFF00D084) else Color(0xFFFF5A67)
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(status, style = MaterialTheme.typography.labelSmall)
                }
            }
            if (latency != null) {
                Text(
                    latency,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    modifier = Modifier.width(90.dp)
                )
            }
        }
    }
}

@Composable
private fun HostEditDialog(
    host: HostStatus,
    initialNotes: String,
    knownHosts: List<HostStatus>,
    onDismiss: () -> Unit,
    onSave: (name: String, address: String, mac: String, notes: String) -> String?
) {
    var name by rememberSaveable(host.effectiveId) { mutableStateOf(host.name) }
    var address by rememberSaveable(host.effectiveId) { mutableStateOf(host.address) }
    var macAddress by rememberSaveable(host.effectiveId) { mutableStateOf(host.macAddress.orEmpty()) }
    var notes by rememberSaveable(host.effectiveId) { mutableStateOf(initialNotes) }
    var validationError by rememberSaveable(host.effectiveId) { mutableStateOf<String?>(null) }
    var lookupHint by rememberSaveable(host.effectiveId) { mutableStateOf<String?>(null) }
    var matchedHosts by remember { mutableStateOf<List<HostStatus>>(emptyList()) }

    val macValid = MacAddressUtils.isValidOrEmpty(macAddress)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Edytuj urządzenie") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("Nazwa urządzenia") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it; validationError = null },
                    label = { Text("Adres IP / Hostname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = macAddress,
                    onValueChange = {
                        macAddress = it
                        validationError = null
                    },
                    label = { Text("Adres MAC (opcjonalnie)") },
                    supportingText = {
                        Text(
                            if (macValid) {
                                "Format: XX:XX:XX:XX:XX:XX lub XX-XX-XX-XX-XX-XX"
                            } else {
                                "Nieprawidłowy format MAC (nie mieszaj separatorów : i -)"
                            }
                        )
                    },
                    isError = !macValid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        val matches = MacAddressUtils.lookupFromHosts(knownHosts, address)
                        matchedHosts = matches
                        when {
                            matches.isEmpty() -> {
                                lookupHint = "Nie znaleziono pasującego MAC w znanych hostach. Wpisz go ręcznie."
                            }
                            matches.size == 1 -> {
                                val foundMac = MacAddressUtils.normalize(matches.first().macAddress)
                                macAddress = foundMac
                                lookupHint = "Znaleziono MAC dla ${matches.first().name}: $foundMac"
                            }
                            else -> {
                                lookupHint = "Wybierz hosta z listy poniżej:"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Wyszukaj MAC w znanych hostach")
                }
                if (lookupHint != null) {
                    Text(
                        lookupHint!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (matchedHosts.size > 1) {
                    matchedHosts.forEach { candidate ->
                        val normalized = MacAddressUtils.normalize(candidate.macAddress)
                        AssistChip(
                            onClick = {
                                macAddress = normalized
                                lookupHint = "Wybrano MAC z ${candidate.name}: $normalized"
                            },
                            label = { Text("${candidate.name} • $normalized") }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notatki (lokalne)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
                if (validationError != null) {
                    Text(
                        validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val error = onSave(name, address, macAddress, notes)
                    validationError = error
                },
                enabled = macValid
            ) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}
