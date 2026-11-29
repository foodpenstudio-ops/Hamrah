package com.hamrah.app

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hamrah.app.network.ChatMessage
import com.hamrah.app.network.ConnectedDevice
import com.hamrah.app.network.DiscoveredDevice
import com.hamrah.app.network.EmergencyAlert
import com.hamrah.app.network.PendingRequest
import com.hamrah.app.network.SharedLocation
import com.hamrah.app.viewmodel.HamrahViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DeviceNamePreference {
    private const val FILE = "hamrah_settings"
    private const val KEY = "device_name"

    fun load(context: Context): String {
        val saved: String? = context
            .getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY, null)
        if (!saved.isNullOrBlank()) return saved
        return Build.MODEL ?: "My phone"
    }

    fun save(context: Context, name: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, name)
            .apply()
    }
}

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
                        NearbyScreen(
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

private fun requiredPermissions(): Array<String> {
    val list = mutableListOf<String>()
    list.add(Manifest.permission.ACCESS_COARSE_LOCATION)
    list.add(Manifest.permission.ACCESS_FINE_LOCATION)
    if (Build.VERSION.SDK_INT >= 31) {
        list.add(Manifest.permission.BLUETOOTH_ADVERTISE)
        list.add(Manifest.permission.BLUETOOTH_CONNECT)
        list.add(Manifest.permission.BLUETOOTH_SCAN)
    }
    if (Build.VERSION.SDK_INT >= 33) {
        list.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        list.add(Manifest.permission.POST_NOTIFICATIONS)
    }
    return list.toTypedArray()
}

internal fun formatTime(timestamp: Long): String {
    return SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(timestamp))
}

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF00796B)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Hamrah",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "ہمراہ",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "by Imran",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
        }
    }
}

@Composable
fun NearbyScreen(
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
    val sharing: Boolean by vm.sharingLocation.collectAsStateWithLifecycle()
    val locationMessage: String by vm.locationMessage.collectAsStateWithLifecycle()
    val status: String by vm.status.collectAsStateWithLifecycle()
    val running: Boolean by vm.running.collectAsStateWithLifecycle()

    var deviceName by rememberSaveable { mutableStateOf(DeviceNamePreference.load(context)) }
    var permissionMessage by rememberSaveable { mutableStateOf("") }
    var chatWith by rememberSaveable { mutableStateOf<String?>(null) }
    var showSos by rememberSaveable { mutableStateOf(false) }
    var showLocation by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }

    val sharerNames: List<String> = locations.map { l -> l.senderName }
    var seenSharers by remember { mutableStateOf<Set<String>>(emptySet()) }
    val unseenSharers: List<String> = sharerNames.filter { name -> name !in seenSharers }

    LaunchedEffect(showLocation, sharerNames) {
        seenSharers = if (showLocation) {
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

    val currentChat: String? = chatWith

    val incomingActive: EmergencyAlert? = alerts.lastOrNull { a ->
        !a.mine && !a.cancelled && !a.acknowledgedByMe
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        if (!showSos && incomingActive != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable { showSos = true }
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

        if (!showLocation && unseenSharers.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable { showLocation = true }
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
        ) {
            if (showSos) {
                SosScreen(
                    alerts = alerts,
                    connectedCount = connected.size,
                    onSend = { text: String -> vm.sendSos(text) },
                    onCancel = { id: String -> vm.cancelSos(id) },
                    onAcknowledge = { id: String -> vm.acknowledgeAlert(id) },
                    onBack = { showSos = false }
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
            } else if (showAbout) {
                AboutScreen(onBack = { showAbout = false })
            } else if (showSettings) {
                SettingsScreen(
                    themeMode = themeMode,
                    onThemeChange = onThemeChange,
                    onAbout = { showAbout = true },
                    onBack = { showSettings = false }
                )
            } else if (currentChat != null) {
                val chatDevice: ConnectedDevice? =
                    connected.firstOrNull { device -> device.endpointId == currentChat }
                val chatPeerName: String = chatDevice?.name ?: ""
                val chatMessages: List<ChatMessage> = messages.filter { message ->
                    message.endpointId == currentChat ||
                        (chatPeerName.isNotEmpty() && message.peerName == chatPeerName)
                }
                ChatScreen(
                    deviceName = chatDevice?.name ?: "Disconnected device",
                    isConnected = chatDevice != null,
                    messages = chatMessages,
                    onSend = { text: String -> vm.send(currentChat, text) },
                    onBack = { chatWith = null }
                )
            } else {
                HomeScreen(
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
                    onSos = { showSos = true },
                    onLocation = { showLocation = true },
                    onSettings = { showSettings = true },
                    onStart = { permissionLauncher.launch(requiredPermissions()) },
                    onStop = { vm.stop() },
                    onAccept = { id: String -> vm.accept(id) },
                    onReject = { id: String -> vm.reject(id) },
                    onConnect = { id: String -> vm.connect(id) },
                    onDisconnect = { id: String -> vm.disconnect(id) },
                    onChat = { id: String -> chatWith = id },
                    locationCount = locations.size
                )
            }
        }
    }
}