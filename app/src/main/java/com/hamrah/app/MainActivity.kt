package com.hamrah.app

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hamrah.app.network.ChatMessage
import com.hamrah.app.network.ChatSummary
import com.hamrah.app.network.ConnectedDevice
import com.hamrah.app.network.DiscoveredDevice
import com.hamrah.app.network.EmergencyAlert
import com.hamrah.app.network.PendingRequest
import com.hamrah.app.network.SharedLocation
import com.hamrah.app.viewmodel.HamrahViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var themeMode by remember {
                mutableStateOf(ThemePreference.load(this@MainActivity))
            }
            var showSplash by rememberSaveable { mutableStateOf(true) }
            val useDark: Boolean = when (themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }

            LaunchedEffect(Unit) {
                delay(1200L)
                showSplash = false
            }

            HamrahTheme(darkTheme = useDark) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (showSplash) {
                        SplashScreen()
                    } else {
                        HamrahApp(
                            themeMode = themeMode,
                            onThemeChange = { mode: Int ->
                                ThemePreference.save(this@MainActivity, mode)
                                themeMode = mode
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HamrahApp(
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
    vm: HamrahViewModel = viewModel()
) {
    val context = LocalContext.current

    val discovered: List<DiscoveredDevice> by vm.discovered.collectAsStateWithLifecycle()
    val pending: List<PendingRequest> by vm.pending.collectAsStateWithLifecycle()
    val connected: List<ConnectedDevice> by vm.connected.collectAsStateWithLifecycle()
    val messages: List<ChatMessage> by vm.messages.collectAsStateWithLifecycle()
    val alerts: List<EmergencyAlert> by vm.alerts.collectAsStateWithLifecycle()
    val locations: List<SharedLocation> by vm.locations.collectAsStateWithLifecycle()
    val peerNames: Map<String, String> by vm.peerNames.collectAsStateWithLifecycle()
    val sharing: Boolean by vm.sharingLocation.collectAsStateWithLifecycle()
    val locationMessage: String by vm.locationMessage.collectAsStateWithLifecycle()
    val status: String by vm.status.collectAsStateWithLifecycle()
    val running: Boolean by vm.running.collectAsStateWithLifecycle()

    var deviceName by rememberSaveable { mutableStateOf(DeviceNamePreference.load(context)) }
    var permissionMessage by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(0) }
    var chatKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showLocation by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showRequests by rememberSaveable { mutableStateOf(false) }
    var knownRequestCount by remember { mutableStateOf(0) }
    var readTimes by remember { mutableStateOf(ChatReadStore.loadAll(context)) }

    LaunchedEffect(pending.size) {
        if (pending.size > knownRequestCount) showRequests = true
        if (pending.isEmpty()) showRequests = false
        knownRequestCount = pending.size
    }

    val chats: List<ChatSummary> = remember(messages, connected, peerNames, readTimes) {
        buildChatSummaries(messages, connected, peerNames, readTimes)
    }
    val totalUnread: Int = chats.sumOf { c -> c.unread }

    val locationOpen: Boolean = tab == 3 && showLocation
    val sharerNames: List<String> = locations.map { l -> l.senderName }
    var seenSharers by remember { mutableStateOf<Set<String>>(emptySet()) }
    val unseenSharers: List<String> = sharerNames.filter { name -> name !in seenSharers }

    LaunchedEffect(locationOpen, sharerNames) {
        seenSharers = if (locationOpen) {
            sharerNames.toSet()
        } else {
            seenSharers.intersect(sharerNames.toSet())
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results: Map<String, Boolean> ->
        val needed: Map<String, Boolean> =
            results.filterKeys { name -> name != Manifest.permission.POST_NOTIFICATIONS }
        if (needed.values.all { granted -> granted }) {
            permissionMessage = ""
            vm.start(deviceName)
        } else {
            permissionMessage =
                "Hamrah needs these permissions to find and connect to nearby phones. " +
                    "Tap Start again and allow them."
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results: Map<String, Boolean> ->
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            vm.startSharingLocation()
        } else {
            vm.locationPermissionDenied()
        }
    }

    val connectedIds: Set<String> = connected.map { device -> device.endpointId }.toSet()
    val nearby: List<DiscoveredDevice> =
        discovered.filter { device -> device.endpointId !in connectedIds }

    val incomingActive: EmergencyAlert? = alerts.lastOrNull { a ->
        !a.mine && !a.cancelled && !a.acknowledgedByMe
    }

    val openKey: String? = chatKey
    val onSubScreen: Boolean = showLocation || showSettings || showAbout
    val sosOpen: Boolean = tab == 2 && openKey == null
    val barVisible: Boolean = openKey == null

    BackHandler(enabled = openKey == null && !onSubScreen && (tab == 1 || tab == 3)) {
        tab = 0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        if (!sosOpen && incomingActive != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable {
                        chatKey = null
                        tab = 2
                    }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "EMERGENCY from ${incomingActive.senderName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = incomingActive.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = "Tap to open and acknowledge",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        if (!locationOpen && unseenSharers.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable {
                        chatKey = null
                        tab = 3
                        showSettings = false
                        showAbout = false
                        showLocation = true
                    }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = if (unseenSharers.size == 1) {
                            "${unseenSharers[0]} is sharing their location"
                        } else {
                            "${unseenSharers.size} phones are sharing their location"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Tap to see where",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(
                    if (barVisible) {
                        Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                    } else {
                        Modifier
                    }
                )
        ) {
            if (openKey != null) {
                val chatDevice: ConnectedDevice? = connected.firstOrNull { d ->
                    normalizePeerKey(d.peerKey.ifEmpty { d.name }, peerNames) == openKey
                }
                val chatMessages: List<ChatMessage> = messages.filter { m ->
                    normalizePeerKey(m.peerName, peerNames) == openKey ||
                        (chatDevice != null && m.endpointId == chatDevice.endpointId)
                }
                val chatTitle: String = chatDevice?.name
                    ?: peerNames[openKey]
                    ?: (if (openKey.length == 32) "Unknown phone" else openKey)

                LaunchedEffect(openKey, chatMessages.size) {
                    ChatReadStore.markRead(context, openKey, System.currentTimeMillis())
                    readTimes = ChatReadStore.loadAll(context)
                }

                ChatScreen(
                    deviceName = chatTitle,
                    isConnected = chatDevice != null,
                    messages = chatMessages,
                    onSend = { text: String ->
                        if (chatDevice != null) vm.send(chatDevice.endpointId, text)
                    },
                    onBack = { chatKey = null }
                )
            } else {
                when (tab) {
                    0 -> HomeScreen(
                        deviceName = deviceName,
                        onDeviceNameChange = { value: String ->
                            deviceName = value
                            DeviceNamePreference.save(context, value)
                        },
                        running = running,
                        status = status,
                        permissionMessage = permissionMessage,
                        pending = pending,
                        connected = connected,
                        nearby = nearby,
                        onSos = { tab = 2 },
                        onLocation = {
                            tab = 3
                            showLocation = true
                        },
                        onSettings = {
                            tab = 3
                            showSettings = true
                        },
                        onStart = { permissionLauncher.launch(requiredPermissions()) },
                        onStop = { vm.stop() },
                        onAccept = { id: String -> vm.accept(id) },
                        onReject = { id: String -> vm.reject(id) },
                        onConnect = { id: String -> vm.connect(id) },
                        onDisconnect = { id: String -> vm.disconnect(id) },
                        onChat = { endpointId: String ->
                            val device: ConnectedDevice? =
                                connected.firstOrNull { d -> d.endpointId == endpointId }
                            if (device != null) {
                                chatKey = normalizePeerKey(
                                    device.peerKey.ifEmpty { device.name },
                                    peerNames
                                )
                            }
                        },
                        locationCount = locations.size,
                        onRequests = { showRequests = true }
                    )

                    1 -> ChatsScreen(
                        chats = chats,
                        onOpen = { chat: ChatSummary -> chatKey = chat.peerKey }
                    )

                    2 -> SosScreen(
                        alerts = alerts,
                        connectedCount = connected.size,
                        onSend = { text: String -> vm.sendSos(text) },
                        onCancel = { id: String -> vm.cancelSos(id) },
                        onAcknowledge = { id: String -> vm.acknowledgeAlert(id) },
                        onBack = { tab = 0 }
                    )

                    else -> {
                        if (showAbout) {
                            AboutScreen(onBack = { showAbout = false })
                        } else if (showSettings) {
                            SettingsScreen(
                                themeMode = themeMode,
                                onThemeChange = onThemeChange,
                                onAbout = { showAbout = true },
                                onBack = { showSettings = false }
                            )
                        } else if (showLocation) {
                            LocationScreen(
                                sharing = sharing,
                                message = locationMessage,
                                connectedCount = connected.size,
                                locations = locations,
                                onStartShare = {
                                    locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                onStopShare = { vm.stopSharingLocation() },
                                onBack = { showLocation = false }
                            )
                        } else {
                            MoreScreen(
                                locationCount = locations.size,
                                onLocation = { showLocation = true },
                                onSettings = { showSettings = true },
                                onAbout = { showAbout = true }
                            )
                        }
                    }
                }
            }
        }

        if (barVisible) {
            NavigationBar {
                val labels: List<String> = listOf("Home", "Chats", "SOS", "More")
                val icons: List<ImageVector> = listOf(
                    Icons.Default.Home,
                    ChatBubbleIcon,
                    Icons.Default.Warning,
                    Icons.Default.MoreVert
                )
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = {
                            tab = index
                            showLocation = false
                            showSettings = false
                            showAbout = false
                        },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (index == 1 && totalUnread > 0) {
                                        Badge { Text(totalUnread.toString()) }
                                    }
                                }
                            ) {
                                if (index == 2) {
                                    Icon(
                                        imageVector = icons[index],
                                        contentDescription = label,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    Icon(
                                        imageVector = icons[index],
                                        contentDescription = label
                                    )
                                }
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
    }

    if (showRequests && pending.isNotEmpty()) {
        RequestsDialog(
            pending = pending,
            onAccept = { id: String -> vm.accept(id) },
            onReject = { id: String -> vm.reject(id) },
            onDismiss = { showRequests = false }
        )
    }
}