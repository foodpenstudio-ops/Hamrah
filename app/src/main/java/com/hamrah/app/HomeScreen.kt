package com.hamrah.app

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hamrah.app.network.ConnectedDevice
import com.hamrah.app.network.DiscoveredDevice
import com.hamrah.app.network.PendingRequest

@Composable
private fun FilterPill(
    label: String,
    icon: ImageVector?,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val background = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = "$label $count",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = content
        )
    }
}

@Composable
private fun GroupLabel(title: String, icon: ImageVector) {
    Row(
        modifier = Modifier.padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun StatusPill(text: String, active: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    if (active) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outline
                )
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun RequestCard(
    request: PendingRequest,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(request.name)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "wants to connect",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Code ${request.code}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Make sure the same code shows on both phones.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onAccept(request.endpointId) },
                    modifier = Modifier.weight(1f)
                ) { Text("Accept") }
                OutlinedButton(
                    onClick = { onReject(request.endpointId) },
                    modifier = Modifier.weight(1f)
                ) { Text("Decline") }
            }
        }
    }
}

@Composable
fun HomeScreen(
    deviceName: String,
    onDeviceNameChange: (String) -> Unit,
    running: Boolean,
    status: String,
    permissionMessage: String,
    pending: List<PendingRequest>,
    connected: List<ConnectedDevice>,
    nearby: List<DiscoveredDevice>,
    onSos: () -> Unit,
    onLocation: () -> Unit,
    onSettings: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
    onConnect: (String) -> Unit,
    onDisconnect: (String) -> Unit,
    onChat: (String) -> Unit,
    locationCount: Int = 0
) {
    var showNameDialog by rememberSaveable { mutableStateOf(false) }
    var draftName by rememberSaveable { mutableStateOf(deviceName) }
    var filter by rememberSaveable { mutableStateOf(0) }

    val showConnected: Boolean = filter == 0 || filter == 1
    val showNearby: Boolean = filter == 0 || filter == 2
    val visibleCount: Int =
        (if (showConnected) connected.size else 0) +
            (if (showNearby) nearby.size else 0)

    val stateLabel: String = if (!running) {
        "Not searching"
    } else if (connected.isNotEmpty()) {
        "${connected.size} connected"
    } else {
        "Searching nearby"
    }
    val showDetail: Boolean = status != "Not started" && status != "Stopped"
    val isError: Boolean = status.startsWith("Could not") ||
        status.contains("failed", ignoreCase = true)

    val emptyText: String = when (filter) {
        1 -> "Not connected to anyone yet"
        2 -> if (running) "Searching..." else "Tap Start to search"
        else -> if (running) {
            "Searching... ask a friend to open Hamrah and tap Start"
        } else {
            "Tap Start to find nearby phones"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Hamrah",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ہمراہ",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (pending.isNotEmpty()) {
            item { GroupLabel("REQUESTS (${pending.size})", Icons.Default.Notifications) }
            items(
                items = pending,
                key = { request: PendingRequest -> "p" + request.endpointId }
            ) { request: PendingRequest ->
                RequestCard(request, onAccept, onReject)
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(deviceName)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = deviceName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusPill(stateLabel, running)
                        }
                        TextButton(
                            onClick = {
                                draftName = deviceName
                                showNameDialog = true
                            },
                            enabled = !running
                        ) { Text("Edit") }
                    }
                    if (showDetail) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isError) FontWeight.Bold else FontWeight.Normal,
                            color = if (isError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                    if (permissionMessage.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = permissionMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (running) {
                        Text(
                            text = "Stop to rename",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (running) {
                        OutlinedButton(
                            onClick = onStop,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Stop") }
                    } else {
                        Button(
                            onClick = onStart,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Start finding nearby phones") }
                    }
                }
            }
        }

        item {
            Button(
                onClick = onSos,
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                Text(
                    text = "SOS - Emergency",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (locationCount > 0) {
                    Button(
                        onClick = onLocation,
                        modifier = Modifier.weight(1f)
                    ) { Text("Location ($locationCount sharing)") }
                } else {
                    FilledTonalButton(
                        onClick = onLocation,
                        modifier = Modifier.weight(1f)
                    ) { Text("Location") }
                }
                FilledTonalButton(
                    onClick = onSettings,
                    modifier = Modifier.weight(1f)
                ) { Text("Settings") }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPill(
                    "All",
                    null,
                    connected.size + nearby.size,
                    filter == 0
                ) { filter = 0 }
                FilterPill(
                    "Connected",
                    Icons.Default.Person,
                    connected.size,
                    filter == 1
                ) { filter = 1 }
                FilterPill(
                    "Nearby",
                    Icons.Default.Search,
                    nearby.size,
                    filter == 2
                ) { filter = 2 }
            }
        }

        if (showConnected && connected.isNotEmpty()) {
            item { GroupLabel("CONNECTED", Icons.Default.Person) }
            items(
                items = connected,
                key = { device: ConnectedDevice -> "c" + device.endpointId }
            ) { device: ConnectedDevice ->
                ConnectedCard(device, onChat, onDisconnect)
            }
        }

        if (showNearby && nearby.isNotEmpty()) {
            item { GroupLabel("NEARBY", Icons.Default.Search) }
            items(
                items = nearby,
                key = { device: DiscoveredDevice -> "d" + device.endpointId }
            ) { device: DiscoveredDevice ->
                NearbyCard(device, onConnect)
            }
        }

        if (visibleCount == 0) {
            item { EmptyHint(emptyText) }
        }
    }

    if (showNameDialog) {
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Your device name") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { value: String ->
                        if (value.length <= 30) draftName = value
                    },
                    singleLine = true,
                    label = { Text("Name other phones will see") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = draftName.trim()
                        if (clean.isNotEmpty()) onDeviceNameChange(clean)
                        showNameDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel") }
            }
        )
    }
}