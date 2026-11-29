package com.hamrah.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hamrah.app.network.SharedLocation
import java.util.Locale

private fun coordinates(location: SharedLocation): String {
    return String.format(
        Locale.US,
        "%.6f, %.6f",
        location.latitude,
        location.longitude
    )
}

private fun openInMaps(context: Context, location: SharedLocation) {
    val lat = String.format(Locale.US, "%.6f", location.latitude)
    val lon = String.format(Locale.US, "%.6f", location.longitude)
    val label = Uri.encode(location.senderName)
    val uri = Uri.parse("geo:$lat,$lon?q=$lat,$lon($label)")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (e: ActivityNotFoundException) {
        // No maps app installed: the coordinates stay visible on screen.
    }
}

@Composable
fun LocationScreen(
    sharing: Boolean,
    message: String,
    connectedCount: Int,
    locations: List<SharedLocation>,
    onStartShare: () -> Unit,
    onStopShare: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack) {
                    Text("Back", color = MaterialTheme.colorScheme.onPrimary)
                }
                Text(
                    text = "Location sharing",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (sharing) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (sharing) "Sharing your location" else "Not sharing",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Your location is shared only when you tap Share, " +
                                "only with the phones you are connected to, and you " +
                                "can stop at any time.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        if (sharing) {
                            OutlinedButton(
                                onClick = onStopShare,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Stop sharing my location") }
                        } else {
                            Button(
                                onClick = onStartShare,
                                enabled = connectedCount > 0,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Share my location") }
                            if (connectedCount == 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Connect to at least one nearby phone first.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        if (message.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Shared with you (${locations.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (locations.isEmpty()) {
                item {
                    Text(
                        text = "No one is sharing a location with you right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(
                items = locations,
                key = { location: SharedLocation -> location.senderName }
            ) { location: SharedLocation ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(location.senderName)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = location.senderName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = coordinates(location),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Accuracy about ${location.accuracyMeters.toInt()} m. " +
                                "Updated ${formatTime(location.timestamp)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalButton(onClick = { openInMaps(context, location) }) {
                            Text("Open in maps")
                        }
                    }
                }
            }
        }
    }
}