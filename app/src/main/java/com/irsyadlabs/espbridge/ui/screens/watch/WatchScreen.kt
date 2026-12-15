package com.irsyadlabs.espbridge.ui.screens.watch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irsyadlabs.espbridge.MainUiState
import com.irsyadlabs.espbridge.core.model.*
import com.irsyadlabs.espbridge.transport.ble.BleProtocol
import com.irsyadlabs.espbridge.ui.components.*
import com.irsyadlabs.espbridge.ui.theme.*

private enum class WatchTab(val title: String) {
    OVERVIEW("Ringkasan"),
    ALARMS("Alarm"),
    QR("QR Codes"),
    CONTACTS("Kontak"),
    SETTINGS("Setelan")
}

@Composable
fun WatchScreen(
    state: MainUiState,
    watchBattery: ChronosWatchBattery?,
    espInfo: String?,
    activeProtocol: BleProtocol,
    lastCameraTriggerAt: Long?,
    onFindWatch: () -> Unit,
    onSyncNow: () -> Unit,
    onTestNotification: () -> Unit,
    onOpenSetup: () -> Unit,
    onPairQr: (String) -> String,
    onSetCameraReady: (Boolean) -> Unit,
    onSaveAlarms: (List<ChronosAlarm>) -> Unit,
    onSaveQrLinks: (List<ChronosQrLink>) -> Unit,
    onSaveContacts: (List<ChronosContact>) -> Unit,
    onSaveWatchSettings: (ChronosWatchSettings) -> Unit
) {
    var selectedTab by remember { mutableStateOf(WatchTab.OVERVIEW) }
    var showQrScanner by remember { mutableStateOf(false) }
    val connected = state.bleState == ConnectionState.CONNECTED

    if (showQrScanner) {
        BarcodeScannerDialog(
            title = "Scan QR Jam Chronos",
            subtitle = "Arahkan kamera ke QR Code pada menu Connect di jam Chronos",
            onResult = { raw ->
                showQrScanner = false
                onPairQr(raw)
            },
            onDismiss = { showQrScanner = false }
        )
    }

    MainScreenColumn(
        modifier = Modifier.padding(horizontal = UiTokens.HorizontalPadding)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 24.dp, bottom = UiTokens.BottomBarHeight + 24.dp),
            verticalArrangement = Arrangement.spacedBy(UiTokens.SectionSpacing)
        ) {
            item {
                SectionHeader("Chronos Watch", "Manajemen Jam, Alarm, QR, Kontak & Cuaca")
            }

            item {
                WatchSummaryCard(
                    state = state,
                    connected = connected,
                    watchBattery = watchBattery,
                    espInfo = espInfo,
                    activeProtocol = activeProtocol,
                    lastCameraTriggerAt = lastCameraTriggerAt,
                    onFindWatch = onFindWatch,
                    onSyncNow = onSyncNow,
                    onTestNotification = onTestNotification,
                    onOpenSetup = onOpenSetup,
                    onOpenQrScanner = { showQrScanner = true }
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WatchTab.entries.forEach { tab ->
                        val active = selectedTab == tab
                        Surface(
                            modifier = Modifier.clickable { selectedTab = tab },
                            shape = RoundedCornerShape(99.dp),
                            color = if (active) SketchTeal else Color.White,
                            border = BorderStroke(1.5.dp, SketchBorder)
                        ) {
                            Text(
                                text = tab.title,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = if (active) Color.White else SketchBorder,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                WatchTab.OVERVIEW -> {
                    item {
                        WatchOverviewSection(
                            state = state,
                            connected = connected,
                            onSetCameraReady = onSetCameraReady,
                            onQuickSaveSettings = onSaveWatchSettings
                        )
                    }
                }
                WatchTab.ALARMS -> {
                    item {
                        WatchAlarmsSection(
                            savedAlarms = state.settings.chronosAlarms,
                            connected = connected,
                            onSaveAlarms = onSaveAlarms
                        )
                    }
                }
                WatchTab.QR -> {
                    item {
                        WatchQrLinksSection(
                            savedLinks = state.settings.chronosQrLinks,
                            connected = connected,
                            onSaveQrLinks = onSaveQrLinks
                        )
                    }
                }
                WatchTab.CONTACTS -> {
                    item {
                        WatchContactsSection(
                            savedContacts = state.settings.chronosContacts,
                            connected = connected,
                            onSaveContacts = onSaveContacts
                        )
                    }
                }
                WatchTab.SETTINGS -> {
                    item {
                        WatchSettingsSection(
                            saved = state.settings.chronosWatchSettings,
                            connected = connected,
                            onSaveWatchSettings = onSaveWatchSettings
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchSummaryCard(
    state: MainUiState,
    connected: Boolean,
    watchBattery: ChronosWatchBattery?,
    espInfo: String?,
    activeProtocol: BleProtocol,
    lastCameraTriggerAt: Long?,
    onFindWatch: () -> Unit,
    onSyncNow: () -> Unit,
    onTestNotification: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenQrScanner: () -> Unit
) {
    val dev = state.connectedDevice
    PlayfulCard(background = if (connected) Color(0xFFF1F9F8) else SketchSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(54.dp)
                        .background(if (connected) Color.White else SketchTeal.copy(alpha = 0.1f), CircleShape)
                        .border(1.5.dp, SketchTeal, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Watch, null, tint = SketchTeal, modifier = Modifier.size(28.dp))
                }
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(
                        dev?.name ?: state.settings.trustedDeviceName ?: "Jam Belum Terhubung",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = SketchBorder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (connected) {
                            "${activeProtocol.name} • ${dev?.firmwareVersion ?: "ChronosESP32"}"
                        } else {
                            "Buka tab Setup untuk scan & konek ke jam Chronos"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SketchMuted
                    )
                }
                StatusPill(
                    if (connected) "Connected" else "Offline",
                    if (connected) StatusTone.GOOD else StatusTone.WARN
                )
            }

            if (watchBattery != null || state.bleRssi != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (watchBattery != null) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.2.dp, SketchBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    if (watchBattery.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                    null,
                                    tint = SketchTeal
                                )
                                Text(
                                    "Baterai Jam: ${watchBattery.level}%",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = SketchBorder
                                )
                            }
                        }
                    }
                    if (state.bleRssi != null) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.2.dp, SketchBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.BluetoothConnected, null, tint = SketchTeal)
                                Text(
                                    "RSSI: ${state.bleRssi} dBm",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = SketchBorder
                                )
                            }
                        }
                    }
                }
            }

            if (!espInfo.isNullOrBlank()) {
                Text(
                    espInfo.trim(),
                    fontSize = 12.sp,
                    color = SketchMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(10.dp))
                        .border(1.dp, SketchBorder.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                )
            }

            if (lastCameraTriggerAt != null) {
                Text(
                    "📸 Tombol kamera pada jam baru saja ditekan!",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = SketchTeal
                )
            }

            if (!connected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PrimaryActionButton(
                        text = "SCAN QR JAM",
                        onClick = onOpenQrScanner,
                        modifier = Modifier.weight(1f),
                        color = SketchPeach
                    )
                    PrimaryActionButton(
                        text = "CARI / PAIR JAM",
                        onClick = onOpenSetup,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrimaryActionButton(
                    text = "SYNC JAM",
                    onClick = onSyncNow,
                    enabled = connected,
                    modifier = Modifier.weight(1f)
                )
                PrimaryActionButton(
                    text = "FIND WATCH",
                    onClick = onFindWatch,
                    enabled = connected,
                    modifier = Modifier.weight(1f),
                    color = SketchYellow
                )
            }
            OutlinedButton(
                onClick = onTestNotification,
                enabled = connected,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(UiTokens.SmallRadius),
                border = BorderStroke(1.5.dp, SketchBorder)
            ) {
                Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("KIRIM NOTIFIKASI UJI KE JAM", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WatchOverviewSection(
    state: MainUiState,
    connected: Boolean,
    onSetCameraReady: (Boolean) -> Unit,
    onQuickSaveSettings: (ChronosWatchSettings) -> Unit
) {
    val watchSettings = state.settings.chronosWatchSettings
    val weather = state.phoneState.weather
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlayfulCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Kontrol Cepat Jam", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = SketchBorder)
                WatchSwitchRow(
                    title = "Format 24 Jam",
                    subtitle = "Tampilkan jam 24h atau 12h AM/PM",
                    checked = watchSettings.hour24,
                    onCheckedChange = { onQuickSaveSettings(watchSettings.copy(hour24 = it)) }
                )
                HorizontalDivider(color = SketchBorder.copy(alpha = 0.1f))
                WatchSwitchRow(
                    title = "Raise to Wake",
                    subtitle = "Nyalakan layar saat pergelangan tangan diangkat",
                    checked = watchSettings.raiseToWake,
                    onCheckedChange = { onQuickSaveSettings(watchSettings.copy(raiseToWake = it)) }
                )
                HorizontalDivider(color = SketchBorder.copy(alpha = 0.1f))
                WatchSwitchRow(
                    title = "Jangan Ganggu (Quiet Hours)",
                    subtitle = "${fmtTime(watchSettings.quietStartHour, watchSettings.quietStartMinute)} - ${fmtTime(watchSettings.quietEndHour, watchSettings.quietEndMinute)}",
                    checked = watchSettings.quietHoursEnabled,
                    onCheckedChange = { onQuickSaveSettings(watchSettings.copy(quietHoursEnabled = it)) }
                )
                HorizontalDivider(color = SketchBorder.copy(alpha = 0.1f))
                WatchSwitchRow(
                    title = "Mode Remote Kamera",
                    subtitle = if (connected) "Aktifkan agar tombol kamera di jam siap memicu shutter" else "Hubungkan jam terlebih dahulu",
                    checked = watchSettings.cameraReady,
                    onCheckedChange = onSetCameraReady
                )
            }
        }

        PlayfulCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Prakiraan Cuaca (Tersinkron ke Jam)", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = SketchBorder)
                Text(
                    if (weather.temperatureC != null) {
                        "${weather.locationLabel.ifBlank { "Lokasi" }}: ${weather.temperatureC.toInt()}°C • ${weather.condition} • UV ${weather.uvIndex} • ${weather.pressureHpa} hPa"
                    } else {
                        "Belum ada data cuaca. Aktifkan izin lokasi & Weather di Home."
                    },
                    fontSize = 13.sp,
                    color = SketchMuted
                )
                if (weather.dailyForecast.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        weather.dailyForecast.forEachIndexed { idx, d ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SketchBg,
                                border = BorderStroke(1.dp, SketchBorder.copy(alpha = 0.3f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(if (idx == 0) "Hari Ini" else "H+$idx", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("${d.temp}°C", fontSize = 15.sp, fontWeight = FontWeight.Black, color = SketchTeal)
                                    Text("${d.low}°/${d.high}°", fontSize = 11.sp, color = SketchMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchAlarmsSection(
    savedAlarms: List<ChronosAlarm>,
    connected: Boolean,
    onSaveAlarms: (List<ChronosAlarm>) -> Unit
) {
    var alarms by remember(savedAlarms) { mutableStateOf(savedAlarms) }
    PlayfulCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Alarm Jam (Maks. 8)", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = SketchBorder)
            alarms.forEachIndexed { idx, alarm ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SketchBg, RoundedCornerShape(12.dp))
                        .border(1.dp, SketchBorder.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Alarm #${idx + 1}", fontSize = 12.sp, color = SketchMuted, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                fmtTime(alarm.hour, alarm.minute),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = SketchBorder
                            )
                            TextButton(onClick = {
                                val nextH = (alarm.hour + 1) % 24
                                alarms = alarms.toMutableList().also { it[idx] = alarm.copy(hour = nextH) }
                            }) { Text("+1 Jam", fontSize = 12.sp) }
                            TextButton(onClick = {
                                val nextM = (alarm.minute + 15) % 60
                                alarms = alarms.toMutableList().also { it[idx] = alarm.copy(minute = nextM) }
                            }) { Text("+15m", fontSize = 12.sp) }
                        }
                    }
                    Switch(
                        checked = alarm.enabled,
                        onCheckedChange = { checked ->
                            alarms = alarms.toMutableList().also { it[idx] = alarm.copy(enabled = checked) }
                        }
                    )
                }
            }
            PrimaryActionButton(
                text = if (connected) "SIMPAN & SYNC ALARM KE JAM" else "SIMPAN ALARM (SYNC SAAT KONEK)",
                onClick = { onSaveAlarms(alarms) }
            )
        }
    }
}

@Composable
private fun WatchQrLinksSection(
    savedLinks: List<ChronosQrLink>,
    connected: Boolean,
    onSaveQrLinks: (List<ChronosQrLink>) -> Unit
) {
    var links by remember(savedLinks) { mutableStateOf(savedLinks) }
    PlayfulCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("QR Links Jam (Maks. 9)", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = SketchBorder)
            Text("Link ini akan muncul sebagai QR Code di menu QR pada jam Chronos.", fontSize = 12.sp, color = SketchMuted)
            links.forEachIndexed { idx, item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SketchBg, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Slot #${idx + 1}: ${item.label}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = SketchBorder)
                    OutlinedTextField(
                        value = item.url,
                        onValueChange = { url ->
                            links = links.toMutableList().also { it[idx] = item.copy(url = url) }
                        },
                        singleLine = true,
                        label = { Text("URL / Teks QR") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            PrimaryActionButton(
                text = if (connected) "SIMPAN & SYNC QR KE JAM" else "SIMPAN QR (SYNC SAAT KONEK)",
                onClick = { onSaveQrLinks(links) }
            )
        }
    }
}

@Composable
private fun WatchContactsSection(
    savedContacts: List<ChronosContact>,
    connected: Boolean,
    onSaveContacts: (List<ChronosContact>) -> Unit
) {
    var contacts by remember(savedContacts) { mutableStateOf(savedContacts) }
    var newName by remember { mutableStateOf("") }
    var newNumber by remember { mutableStateOf("") }

    PlayfulCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Kontak & SOS Jam", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = SketchBorder)
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Nama Kontak") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = newNumber,
                onValueChange = { newNumber = it },
                label = { Text("Nomor Telepon (contoh: +628123456789)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = {
                    if (newName.isNotBlank() && newNumber.isNotBlank()) {
                        val isFirst = contacts.isEmpty()
                        contacts = contacts + ChronosContact(newName.trim(), newNumber.trim(), isSos = isFirst)
                        newName = ""
                        newNumber = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("TAMBAH KONTAK")
            }

            if (contacts.isEmpty()) {
                Text("Belum ada kontak tersimpan.", fontSize = 13.sp, color = SketchMuted)
            } else {
                contacts.forEachIndexed { idx, c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SketchBg, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${c.name}${if (c.isSos) " [SOS]" else ""}",
                                fontWeight = FontWeight.Bold,
                                color = SketchBorder
                            )
                            Text(c.number, fontSize = 12.sp, color = SketchMuted)
                        }
                        TextButton(onClick = {
                            contacts = contacts.mapIndexed { i, item -> item.copy(isSos = i == idx) }
                        }) { Text(if (c.isSos) "SOS" else "Set SOS", fontSize = 12.sp) }
                        IconButton(onClick = {
                            contacts = contacts.toMutableList().also { it.removeAt(idx) }
                        }) { Icon(Icons.Rounded.Delete, "Hapus", tint = SketchRed) }
                    }
                }
            }

            PrimaryActionButton(
                text = if (connected) "SIMPAN & SYNC KONTAK KE JAM" else "SIMPAN KONTAK (SYNC SAAT KONEK)",
                onClick = { onSaveContacts(contacts) }
            )
        }
    }
}

@Composable
private fun WatchSettingsSection(
    saved: ChronosWatchSettings,
    connected: Boolean,
    onSaveWatchSettings: (ChronosWatchSettings) -> Unit
) {
    var s by remember(saved) { mutableStateOf(saved) }
    PlayfulCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pengaturan Lengkap Jam Chronos", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = SketchBorder)

            WatchSwitchRow("Format 24 Jam", "Matikan untuk mode 12h AM/PM", s.hour24) { s = s.copy(hour24 = it) }
            WatchSwitchRow("Raise to Wake", "Otomatis menyala saat diangkat", s.raiseToWake) { s = s.copy(raiseToWake = it) }
            WatchSwitchRow("Pengukuran Kesehatan Tiap Jam", "Hourly heart/health measurement", s.hourlyMeasurement) { s = s.copy(hourlyMeasurement = it) }
            WatchSwitchRow("Unit Metrik (km / kg)", "Matikan untuk Imperial (mi / lb)", s.metricUnits) { s = s.copy(metricUnits = it) }
            WatchSwitchRow("Suhu Fahrenheit (°F)", "Matikan untuk Celcius (°C)", s.fahrenheit) { s = s.copy(fahrenheit = it) }

            HorizontalDivider(color = SketchBorder.copy(alpha = 0.15f))
            WatchSwitchRow(
                "Quiet Hours / DND",
                "${fmtTime(s.quietStartHour, s.quietStartMinute)} - ${fmtTime(s.quietEndHour, s.quietEndMinute)}",
                s.quietHoursEnabled
            ) { s = s.copy(quietHoursEnabled = it) }
            WatchSwitchRow(
                "Jadwal Tidur (Sleep)",
                "${fmtTime(s.sleepStartHour, s.sleepStartMinute)} - ${fmtTime(s.sleepEndHour, s.sleepEndMinute)}",
                s.sleepEnabled
            ) { s = s.copy(sleepEnabled = it) }
            WatchSwitchRow(
                "Pengingat Duduk (Sedentary)",
                "Tiap ${s.sedentaryIntervalMinutes} menit (${fmtTime(s.sedentaryStartHour, s.sedentaryStartMinute)}-${fmtTime(s.sedentaryEndHour, s.sedentaryEndMinute)})",
                s.sedentaryEnabled
            ) { s = s.copy(sedentaryEnabled = it) }
            WatchSwitchRow(
                "Pengingat Minum (Water)",
                "Tiap ${s.waterIntervalMinutes} menit (${fmtTime(s.waterStartHour, s.waterStartMinute)}-${fmtTime(s.waterEndHour, s.waterEndMinute)})",
                s.waterEnabled
            ) { s = s.copy(waterEnabled = it) }

            HorizontalDivider(color = SketchBorder.copy(alpha = 0.15f))
            Text("Profil Pengguna Jam", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = SketchBorder)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = s.userAge.toString(),
                    onValueChange = { v -> v.toIntOrNull()?.let { s = s.copy(userAge = it.coerceIn(5, 120)) } },
                    label = { Text("Umur") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = s.userHeightCm.toString(),
                    onValueChange = { v -> v.toIntOrNull()?.let { s = s.copy(userHeightCm = it.coerceIn(80, 240)) } },
                    label = { Text("Tinggi (cm)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = s.userWeightKg.toString(),
                    onValueChange = { v -> v.toIntOrNull()?.let { s = s.copy(userWeightKg = it.coerceIn(20, 220)) } },
                    label = { Text("Berat (kg)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = (s.userStepTargetK * 1000).toString(),
                onValueChange = { v ->
                    v.toIntOrNull()?.let { steps ->
                        s = s.copy(userStepTargetK = (steps / 1000).coerceIn(1, 50))
                    }
                },
                label = { Text("Target Langkah Harian (kelipatan 1000)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            PrimaryActionButton(
                text = if (connected) "SIMPAN & SYNC SETELAN JAM" else "SIMPAN SETELAN (SYNC SAAT KONEK)",
                onClick = { onSaveWatchSettings(s) }
            )
        }
    }
}

@Composable
private fun WatchSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = SketchBorder)
            Text(subtitle, fontSize = 12.sp, color = SketchMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun fmtTime(hour: Int, minute: Int): String =
    "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
