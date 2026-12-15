package com.irsyadlabs.espbridge.ui.screens.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irsyadlabs.espbridge.MainUiState
import com.irsyadlabs.espbridge.core.model.*
import com.irsyadlabs.espbridge.transport.ble.BleProtocol
import com.irsyadlabs.espbridge.transport.ble.DiscoveredBleDevice
import com.irsyadlabs.espbridge.ui.components.*
import com.irsyadlabs.espbridge.ui.preview.previewUiState
import com.irsyadlabs.espbridge.ui.theme.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

@Composable
fun SetupScreen(
    state: MainUiState,
    activeProtocol: BleProtocol = BleProtocol.ESP_BRIDGE,
    onMode: (ConnectionMode) -> Unit,
    onCompanionPair: () -> Unit,
    onScan: (Boolean) -> Unit,
    onConnect: (DiscoveredBleDevice) -> Unit,
    onPairQr: (String) -> String,
    onPairManualMac: (String, String?) -> Boolean,
    onReconnect: () -> Unit,
    onDisconnect: () -> Unit,
    onForget: () -> Unit,
    onRegenerateCredentials: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var revealSecret by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showAllBle by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var manualMac by remember { mutableStateOf("") }
    var manualName by remember { mutableStateOf("Chronos Watch") }
    val connected = state.bleState == ConnectionState.CONNECTED
    val isScanning = state.bleState == ConnectionState.SCANNING
    val isConnecting = state.bleState == ConnectionState.CONNECTING ||
        state.bleState == ConnectionState.DISCOVERING ||
        state.bleState == ConnectionState.SYNCING

    if (showScanner) {
        BarcodeScannerDialog(
            title = "Scan QR Jam Chronos",
            subtitle = "Arahkan kamera ke QR Code pada layar Connect di jam Chronos atau QR WiFi",
            onResult = { result ->
                showScanner = false
                val kind = onPairQr(result)
                if (kind == "UNKNOWN") {
                    clipboard.setText(AnnotatedString(result))
                }
            },
            onDismiss = { showScanner = false }
        )
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("Pair via MAC Address", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Masukkan alamat MAC Bluetooth jam (bisa dilihat di menu About pada jam Chronos).",
                        fontSize = 13.sp,
                        color = SketchMuted
                    )
                    OutlinedTextField(
                        value = manualMac,
                        onValueChange = { manualMac = it },
                        label = { Text("MAC Address") },
                        placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = manualName,
                        onValueChange = { manualName = it },
                        label = { Text("Nama Jam (Opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (onPairManualMac(manualMac, manualName)) {
                        showManualDialog = false
                    }
                }) { Text("HUBUNGKAN", fontWeight = FontWeight.ExtraBold, color = SketchTeal) }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) { Text("BATAL") }
            }
        )
    }

    MainScreenColumn(
        modifier = Modifier.padding(horizontal = UiTokens.HorizontalPadding)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(UiTokens.SectionSpacing)
        ) {
            item {
                SectionHeader("Pairing & Perangkat", "Hubungkan Jam Chronos atau ESP32 via QR, Scan & Companion")
            }

            item {
                PlayfulCard(background = if (connected) Color(0xFFF1F9F8) else SketchSurface) {
                    Column {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(56.dp).background(if (connected) Color.White else SketchTeal.copy(alpha = 0.1f), CircleShape).border(1.2.dp, SketchTeal, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (activeProtocol == BleProtocol.CHRONOS && connected) Icons.Rounded.Watch else Icons.Rounded.Router,
                                    null,
                                    tint = SketchTeal,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Column(Modifier.padding(start = 20.dp).weight(1f)) {
                                Text(
                                    state.settings.trustedDeviceName ?: "Belum Ada Jam Terhubung",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SketchBorder
                                )
                                Text(
                                    if (connected) {
                                        val protoName = if (activeProtocol == BleProtocol.CHRONOS) "ChronosESP32" else "ESPBridge"
                                        "${state.settings.trustedDeviceAddress ?: ""} • $protoName"
                                    } else {
                                        state.settings.trustedDeviceAddress ?: "Scan QR di jam atau cari perangkat di bawah"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SketchMuted
                                )
                            }
                            StatusPill(
                                when {
                                    connected -> "Terhubung"
                                    isConnecting -> "Menghubungkan"
                                    isScanning -> "Mencari"
                                    state.bleState == ConnectionState.ERROR -> "Error"
                                    else -> "Siaga"
                                },
                                when {
                                    connected -> StatusTone.GOOD
                                    state.bleState == ConnectionState.ERROR -> StatusTone.ERROR
                                    else -> StatusTone.WARN
                                }
                            )
                        }

                        if (state.bleProtocolStatus.lastError != null) {
                            Text(
                                "STATUS: ${state.bleProtocolStatus.lastError}",
                                modifier = Modifier.padding(top = 12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = SketchRed
                            )
                        }

                        if (state.bleRssi != null) {
                            Text(
                                "SINYAL: ${state.bleRssi} dBm (${rssiLabel(state.bleRssi)})",
                                modifier = Modifier.padding(top = 16.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = SketchTeal
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (state.settings.trustedDeviceAddress != null && !connected) {
                                PrimaryActionButton(
                                    text = if (isConnecting) "MENGHUBUNGKAN..." else "SAMBUNGKAN ULANG",
                                    onClick = onReconnect,
                                    enabled = !isConnecting,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (connected) {
                                OutlinedButton(
                                    onClick = onDisconnect,
                                    modifier = Modifier.weight(1f).height(UiTokens.PrimaryButtonHeight),
                                    shape = RoundedCornerShape(UiTokens.SmallRadius),
                                    border = BorderStroke(1.5.dp, SketchBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SketchBorder)
                                ) { Text("PUTUSKAN", fontWeight = FontWeight.ExtraBold) }
                            }
                            if (state.settings.trustedDeviceAddress != null) {
                                TextButton(onClick = onForget) { Text("LUPAKAN", color = BrandRed, fontWeight = FontWeight.ExtraBold) }
                            }
                        }
                    }
                }
            }

            item { SectionHeader("Pasangkan Jam / Perangkat Baru") }
            item {
                PlayfulCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PrimaryActionButton(
                                text = "SCAN QR JAM",
                                onClick = { showScanner = true },
                                modifier = Modifier.weight(1f),
                                color = SketchPeach
                            )
                            PrimaryActionButton(
                                text = "COMPANION",
                                onClick = onCompanionPair,
                                modifier = Modifier.weight(1f),
                                color = SketchYellow
                            )
                        }
                        PrimaryActionButton(
                            text = if (isScanning) "HENTIKAN SCAN..." else "CARI PERANGKAT SEKITAR",
                            onClick = { onScan(showAllBle) },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (isScanning) SketchRed else SketchTeal
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Tampilkan semua perangkat BLE terdekat",
                                fontSize = 13.sp,
                                color = SketchBorder,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = showAllBle,
                                onCheckedChange = {
                                    showAllBle = it
                                    if (isScanning) {
                                        onScan(it)
                                    }
                                }
                            )
                        }
                        TextButton(
                            onClick = { showManualDialog = true },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Masukkan MAC Address Manual", fontWeight = FontWeight.Bold, color = SketchTeal)
                        }
                    }
                }
            }

            if (isScanning && state.bleDevices.isEmpty()) {
                item {
                    PlayfulCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = SketchTeal)
                            Text(
                                "Mencari jam Chronos & perangkat ESP32 di sekitar...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SketchMuted
                            )
                        }
                    }
                }
            }

            items(state.bleDevices, key = { it.address }) { device ->
                val isThisConnected = connected && state.settings.trustedDeviceAddress.equals(device.address, ignoreCase = true)
                PlayfulCard(background = if (isThisConnected) Color(0xFFF1F9F8) else SketchSurface) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).background(SketchTeal.copy(alpha = 0.08f), CircleShape).border(1.2.dp, SketchTeal.copy(alpha = 0.3f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (device.protocolHint == BleProtocol.CHRONOS) Icons.Rounded.Watch else Icons.Rounded.Bluetooth,
                                null,
                                tint = SketchTeal,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(device.name, fontWeight = FontWeight.ExtraBold, color = SketchBorder, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(device.address, style = MaterialTheme.typography.bodySmall, color = SketchMuted)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val badgeLabel = when (device.protocolHint) {
                                    BleProtocol.CHRONOS -> "Chronos Watch"
                                    BleProtocol.ESP_BRIDGE -> "ESPBridge"
                                    null -> "BLE"
                                }
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = SketchTeal.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        badgeLabel,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SketchTeal
                                    )
                                }
                                if (device.isBonded) {
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = SketchYellow.copy(alpha = 0.35f)
                                    ) {
                                        Text(
                                            "Tersimpan",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SketchBorder
                                        )
                                    }
                                }
                                Text(
                                    "${device.rssi} dBm",
                                    fontSize = 11.sp,
                                    color = SketchMuted,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                        TextButton(
                            onClick = { onConnect(device) },
                            enabled = !isConnecting && !isThisConnected
                        ) {
                            Text(
                                when {
                                    isThisConnected -> "AKTIF"
                                    isConnecting -> "..."
                                    else -> "HUBUNGKAN"
                                },
                                color = if (!isConnecting && !isThisConnected) SketchTeal else SketchMuted,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            item { SectionHeader("Transmission") }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModeChip("Automatic", ConnectionMode.AUTOMATIC, state.settings.connectionMode, Modifier.weight(1f), onMode)
                    ModeChip("BLE Only", ConnectionMode.BLUETOOTH_ONLY, state.settings.connectionMode, Modifier.weight(1f), onMode)
                }
            }

            item { SectionHeader("Stream Monitor") }
            item {
                LiveDataMonitorCard(liveData = state.phoneState.liveData)
            }
            
            item { SectionHeader("Visual Emulator") }
            item { OledPreviewCard(phoneState = state.phoneState) }

            item { SectionHeader("Security Keys") }
            item {
                PlayfulCard {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        val credentials = state.credentials
                        CredentialRow("DEVICE ID", credentials?.deviceId.orEmpty()) { 
                            clipboard.setText(AnnotatedString(credentials?.deviceId.orEmpty())) 
                        }
                        CredentialRow("ACCESS KEY", credentials?.accessKey.orEmpty()) { 
                            clipboard.setText(AnnotatedString(credentials?.accessKey.orEmpty())) 
                        }
                        
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { revealSecret = !revealSecret }) {
                                Text(if (revealSecret) "HIDE SECRET" else "SHOW SECRET", fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = onRegenerateCredentials) {
                                Icon(Icons.Rounded.Refresh, null, tint = SketchTeal)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(UiTokens.BottomBarHeight)) }
        }
    }
}

@Composable
private fun LiveDataMonitorCard(liveData: LiveDataState) {
    val event = liveData.event
    PlayfulCard(background = SketchSurface) {
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("PROTOCOL MONITOR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                StatusPill(if (event == null) "STANDBY" else "CAPTURED", if (event == null) StatusTone.INFO else StatusTone.GOOD)
            }
            
            Spacer(Modifier.height(20.dp))
            
            if (event == null) {
                Text("Awaiting device communication...", color = SketchMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp))
            } else {
                MonitorField("APP", event.sourceApp)
                MonitorField("TIMESTAMP", formatCapturedTime(event.timestamp))
                
                Spacer(Modifier.height(20.dp))
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SketchBg, RoundedCornerShape(UiTokens.InnerRadius))
                        .border(1.2.dp, SketchBorder.copy(alpha = 0.1f), RoundedCornerShape(UiTokens.InnerRadius))
                        .padding(16.dp)
                ) {
                    Column {
                        Text("ESP PACKET", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = SketchTeal)
                        Spacer(Modifier.height(8.dp))
                        event.espDisplayLines().forEach { line ->
                            Text(line, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = SketchBorder, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OledPreviewCard(phoneState: PhoneState) {
    val currentEvent = phoneState.liveData.event
    var nowMillis by remember(currentEvent?.timestamp) { mutableStateOf(System.currentTimeMillis()) }

    val preview = OledPreviewSelector.select(phoneState, nowMillis)
    
    PlayfulCard(background = SketchBorder) {
        Column {
            Text("HARDWARE OLED EMULATOR", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f)
                    .background(Color.Black, RoundedCornerShape(UiTokens.InnerRadius))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(UiTokens.InnerRadius))
                    .padding(12.dp)
            ) {
                OledCanvas(preview)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Simulated 128x64 display output",
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun OledCanvas(preview: OledPreviewState) {
    when (preview.template) {
        OledTemplate.HOME -> OledHome(preview)
        OledTemplate.MESSAGE -> OledMessage(preview)
        OledTemplate.PROFESSIONAL -> OledProfessional(preview)
        OledTemplate.PAYMENT -> OledPayment(preview)
        OledTemplate.ORDER -> OledOrder(preview)
        OledTemplate.NAVIGATION -> OledNavigation(preview)
        OledTemplate.SYSTEM -> OledSystem(preview)
    }
}

@Composable
private fun OledHome(preview: OledPreviewState) {
    val home = preview.home
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(home.networkType ?: "Offline", color = Color.White, style = MaterialTheme.typography.labelSmall)
            Text("${home.batteryLevel}%", color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
        Text(
            home.time,
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontSize = 24.sp,
            textAlign = TextAlign.Center
        )
        Text(
            home.date,
            modifier = Modifier.fillMaxWidth(),
            color = Color.White.copy(alpha = 0.7f),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center
        )
    }
}

@Composable private fun OledMessage(p: OledPreviewState) { OledPlaceholder("Message") }
@Composable private fun OledProfessional(p: OledPreviewState) { OledPlaceholder("Email/Pro") }
@Composable private fun OledPayment(p: OledPreviewState) { OledPlaceholder("Payment") }
@Composable private fun OledOrder(p: OledPreviewState) { OledPlaceholder("Order") }
@Composable private fun OledNavigation(p: OledPreviewState) { OledPlaceholder("Navigation") }
@Composable private fun OledSystem(p: OledPreviewState) { OledPlaceholder("System") }

@Composable
private fun OledPlaceholder(label: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(label.uppercase(), color = Color.White, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun MonitorField(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = SketchMuted, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        Text(value, fontWeight = FontWeight.ExtraBold, color = SketchBorder)
    }
}

@Composable
private fun ModeChip(label: String, mode: ConnectionMode, selected: ConnectionMode, modifier: Modifier, onMode: (ConnectionMode) -> Unit) {
    FilterChip(
        selected = mode == selected,
        onClick = { onMode(mode) },
        label = { Text(label, modifier = Modifier.padding(horizontal = 4.dp)) },
        modifier = modifier,
        shape = RoundedCornerShape(UiTokens.SmallRadius),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = SketchTeal,
            selectedLabelColor = Color.White,
            containerColor = Color.White,
            labelColor = SketchMuted
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = mode == selected,
            borderColor = SketchBorder,
            selectedBorderColor = Color.Transparent,
            borderWidth = 1.5.dp
        )
    )
}

@Composable
private fun CredentialRow(label: String, value: String, onCopy: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = SketchMuted, fontWeight = FontWeight.Bold)
            Text(value, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = SketchBorder)
        }
        IconButton(onClick = onCopy) { Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(20.dp), tint = SketchTeal) }
    }
}

private fun String.capitalize() = replaceFirstChar { it.uppercase() }

private fun rssiLabel(rssi: Int): String = when {
    rssi >= -60 -> "Sangat Dekat"
    rssi >= -75 -> "Dekat"
    rssi >= -88 -> "Sedang"
    else -> "Jauh"
}

private fun formatCapturedTime(timestamp: Long): String = runCatching {
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
}.getOrDefault("--:--:--")

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun SetupScreenPreview() {
    XichiTheme {
        SetupScreen(
            state = previewUiState,
            onMode = {}, onCompanionPair = {}, onScan = {}, onConnect = {},
            onPairQr = { "UNKNOWN" },
            onPairManualMac = { _, _ -> true },
            onReconnect = {}, onDisconnect = {}, onForget = {}, onRegenerateCredentials = {}
        )
    }
}
