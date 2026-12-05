package com.irsyadlabs.espbridge.ui.screens.xiaozhi

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irsyadlabs.espbridge.data.xiaozhi.*
import com.irsyadlabs.espbridge.ui.components.*
import com.irsyadlabs.espbridge.ui.theme.NeoTokens

@Composable
fun XiaozhiDashboardScreen(
    dashboardData: XiaozhiDashboardData,
    relays: List<SmartHomeRelay> = emptyList(),
    smartHomeState: SmartHomeStateData = SmartHomeStateData(),
    isLoading: Boolean = false,
    onRefresh: () -> Unit,
    onToggleRelay: (channel: Int, state: Boolean, roomId: Int?) -> Unit = { _, _, _ -> },
    onSetAllRelays: (state: Boolean) -> Unit = {},
    onSwitchMode: (mode: String) -> Unit = {},
    onCreateMaterial: (title: String, category: String, content: String, keywords: String, apiUrl: String) -> Unit,
    onUpdateMaterial: (id: Int, title: String, category: String, content: String, keywords: String, apiUrl: String) -> Unit,
    onDeleteMaterial: (id: Int) -> Unit,
    onCreateCategory: (name: String) -> Unit,
    onDeleteCategory: (id: Int) -> Unit,
    onSaveMcpToken: (token: String) -> Unit,
    onReconnectMcp: () -> Unit,
    onDeleteMcpToken: () -> Unit,
    onNavigateToProfile: () -> Unit
) {
    val scrollState = rememberScrollState()

    // MCP input state
    var mcpInput by remember { mutableStateOf(dashboardData.mcpStatus.tokenPreview) }
    var showDeleteMcpConfirm by remember { mutableStateOf(false) }

    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .neoBackgroundPattern()
            .padding(horizontal = 16.dp)
            .verticalScroll(scrollState)
    ) {
        Spacer(Modifier.height(20.dp))

        // ── 1. Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Halo, ${dashboardData.user.username.ifBlank { "Pengguna" }}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeoTokens.Muted
                )
                Text(
                    text = "Dashboard Xiaozhi",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    color = NeoTokens.Black
                )
                Text(
                    text = "Kelola materi, catatan, dan data API realtime untuk Xiaozhi.",
                    fontSize = 14.sp,
                    color = NeoTokens.Muted
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(40.dp)
                    .background(NeoTokens.White, RoundedCornerShape(NeoTokens.ButtonCorner))
                    .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.ButtonCorner))
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "Refresh",
                    tint = NeoTokens.Black
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Knowledge Base Active Pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(NeoTokens.MintLight, RoundedCornerShape(NeoTokens.PillCorner))
                .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.PillCorner))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            NeoPulseIndicator(active = true)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Knowledge base aktif",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = NeoTokens.Dark
            )
        }

        // ── Hardware Board Status (MAC ID) ──
        Spacer(Modifier.height(14.dp))
        val boardMac = dashboardData.user.deviceMac
        NeoCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = if (!boardMac.isNullOrBlank()) NeoTokens.MintLight else NeoTokens.White,
            borderColor = NeoTokens.Black,
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(if (!boardMac.isNullOrBlank()) NeoTokens.Emerald else NeoTokens.Gray, RoundedCornerShape(NeoTokens.CardCorner))
                        .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeveloperBoard,
                        contentDescription = "Board ESP32",
                        tint = if (!boardMac.isNullOrBlank()) NeoTokens.White else NeoTokens.Black,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "HARDWARE BOARD ESP32",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Black,
                            color = NeoTokens.Muted
                        )
                        Spacer(Modifier.width(6.dp))
                        if (!boardMac.isNullOrBlank()) {
                            NeoBadge(
                                text = "TERHUBUNG",
                                backgroundColor = NeoTokens.Emerald,
                                textColor = NeoTokens.White
                            )
                        } else {
                            NeoBadge(
                                text = "MENUNGGU BOARD",
                                backgroundColor = NeoTokens.Yellow,
                                textColor = NeoTokens.Black
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (!boardMac.isNullOrBlank()) "MAC ID: $boardMac" else "Belum Ada Board Terdeteksi",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = NeoTokens.Black
                    )
                    Text(
                        text = if (!boardMac.isNullOrBlank()) "Board ESP32 aktif & terdaftar di akun Anda." else "Nyalakan board ESP32 Anda agar terhubung secara otomatis.",
                        fontSize = 13.sp,
                        color = NeoTokens.Dark
                    )
                }
            }
        }

        // ── 2. MCP Disconnected Warning Banner ──
        if (!dashboardData.mcpStatus.connected && dashboardData.user.role != "admin") {
            Spacer(Modifier.height(16.dp))
            NeoCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = NeoTokens.Amber,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(NeoTokens.Amber, CircleShape)
                            .padding(top = 4.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PERHATIAN: ENDPOINT MCP BELUM TERHUBUNG",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = NeoTokens.Black
                        )
                        Text(
                            text = "Asisten suara Xiaozhi belum dapat membaca materi atau mengontrol perangkat hingga endpoint MCP Anda terhubung.",
                            fontSize = 14.sp,
                            color = NeoTokens.Dark
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 3. Stat Grid (4 Cards in 2x2) ──
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(
                title = "Total Materi",
                value = "${dashboardData.stats.total}",
                bgColor = NeoTokens.White,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = "Tugas",
                value = "${dashboardData.stats.tugas}",
                bgColor = NeoTokens.MintLight,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(
                title = "Pengumuman",
                value = "${dashboardData.stats.pengumuman}",
                bgColor = NeoTokens.Amber,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = "Materi",
                value = "${dashboardData.stats.materi}",
                bgColor = NeoTokens.Lavender,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(16.dp))

        // ── 4. Batas Akun (Quota Card) ──
        NeoCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = NeoTokens.White,
            contentPadding = PaddingValues(14.dp)
        ) {
            Column {
                Text(
                    text = "Batas Akun",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = NeoTokens.Black
                )
                Text(
                    text = "Kuota yang ditetapkan admin untuk akun ini.",
                    fontSize = 14.sp,
                    color = NeoTokens.Muted
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuotaChip(label = "Total Materi: ${dashboardData.quota.materials.label}")
                    QuotaChip(
                        label = if (dashboardData.quota.wordsPerMaterial.unlimited) "Kata / Materi: Tanpa batas"
                        else "Kata / Materi: ${dashboardData.quota.wordsPerMaterial.limit}"
                    )
                    QuotaChip(label = "API Realtime: ${dashboardData.quota.liveApis.label}")
                    QuotaChip(label = "Relay: ${dashboardData.quota.relayRooms.label}")
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 5. Koneksi XiaoZhi (MCP Card) ──
        NeoCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = if (dashboardData.mcpStatus.connected) NeoTokens.MintLight else NeoTokens.White,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Koneksi XiaoZhi",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = NeoTokens.Black
                        )
                        Text(
                            text = "Endpoint MCP yang dipakai XiaoZhi.",
                            fontSize = 14.sp,
                            color = NeoTokens.Muted
                        )
                    }
                    NeoBadge(
                        text = if (dashboardData.mcpStatus.connected) "Terhubung"
                        else if (dashboardData.mcpStatus.tokenSaved) "Menunggu"
                        else "Belum aktif",
                        backgroundColor = if (dashboardData.mcpStatus.connected) NeoTokens.Mint
                        else if (dashboardData.mcpStatus.tokenSaved) NeoTokens.Yellow
                        else NeoTokens.Gray
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Alert message
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (dashboardData.mcpStatus.connected) NeoTokens.MintLight
                            else if (dashboardData.mcpStatus.tokenSaved) NeoTokens.Amber
                            else NeoTokens.Cream,
                            RoundedCornerShape(NeoTokens.CardCorner)
                        )
                        .border(
                            NeoTokens.BorderWidth,
                            if (dashboardData.mcpStatus.connected) NeoTokens.Emerald
                            else if (dashboardData.mcpStatus.tokenSaved) NeoTokens.Amber
                            else NeoTokens.Gray,
                            RoundedCornerShape(NeoTokens.CardCorner)
                        )
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (dashboardData.mcpStatus.tokenSaved) dashboardData.mcpStatus.statusText
                        else "Endpoint MCP belum tersimpan.",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NeoTokens.Black
                    )
                }

                Spacer(Modifier.height(8.dp))
                NeoProgressBar(
                    label = if (dashboardData.mcpStatus.connected) "Koneksi Aktif" else if (dashboardData.mcpStatus.tokenSaved) "Menghubungkan" else "Offline",
                    percentage = if (dashboardData.mcpStatus.connected) 100 else if (dashboardData.mcpStatus.tokenSaved) 60 else 0,
                    color = if (dashboardData.mcpStatus.connected) NeoTokens.Emerald else NeoTokens.Blue
                )

                Spacer(Modifier.height(12.dp))
                NeoTextField(
                    value = mcpInput,
                    onValueChange = { mcpInput = it },
                    label = "Endpoint MCP",
                    placeholder = "wss://api.xiaozhi.me/mcp/?token=..."
                )

                Spacer(Modifier.height(10.dp))
                NeoButton(
                    text = if (dashboardData.mcpStatus.tokenSaved) "UPDATE ENDPOINT" else "SIMPAN ENDPOINT",
                    onClick = { onSaveMcpToken(mcpInput) },
                    color = NeoTokens.Yellow,
                    textColor = NeoTokens.Black
                )

                if (dashboardData.mcpStatus.tokenSaved) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            NeoButton(
                                text = "RECONNECT",
                                onClick = onReconnectMcp,
                                color = NeoTokens.Blue,
                                textColor = NeoTokens.White,
                                modifier = Modifier.height(44.dp)
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            NeoButton(
                                text = "HAPUS",
                                onClick = { showDeleteMcpConfirm = true },
                                color = NeoTokens.Coral,
                                textColor = NeoTokens.White,
                                modifier = Modifier.height(44.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Spacer(Modifier.height(16.dp))

        // ── 5.5. Kontrol Saklar Smart Home & Relay IoT ──
        val activeRelayCount = relays.count { it.state }
        val isRealMode = (smartHomeState.activeMode == "real")

        NeoCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = NeoTokens.White,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(NeoTokens.Yellow, RoundedCornerShape(NeoTokens.CardCorner))
                                .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = "Relay Switch",
                                tint = NeoTokens.Black,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Saklar & Relay IoT",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    color = NeoTokens.Black
                                )
                                Spacer(Modifier.width(8.dp))
                                NeoBadge(
                                    text = "$activeRelayCount/${relays.size} ON",
                                    backgroundColor = if (activeRelayCount > 0) NeoTokens.MintLight else NeoTokens.Gray,
                                    textColor = if (activeRelayCount > 0) NeoTokens.Dark else NeoTokens.Muted
                                )
                            }
                            Text(
                                text = "Kontrol saklar lampu dan perangkat listrik realtime",
                                fontSize = 13.sp,
                                color = NeoTokens.Muted
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Dual Mode Badge & Mode Switcher Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isRealMode) NeoTokens.MintLight else NeoTokens.Lavender, RoundedCornerShape(NeoTokens.CardCorner))
                        .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        NeoPulseIndicator(active = true)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isRealMode) "RELAY FISIK IOT (ESP32)" else "SIMULASI SMART HOME VIRTUAL",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isRealMode) NeoTokens.Emerald else NeoTokens.Dark
                            )
                            Text(
                                text = if (isRealMode) "Sinkron live dengan perangkat keras ESP32 & MQTT"
                                else "Simulasi 8 channel relay virtual Xiaozhi",
                                fontSize = 12.sp,
                                color = NeoTokens.Muted
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .background(NeoTokens.Yellow, RoundedCornerShape(NeoTokens.ButtonCorner))
                            .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.ButtonCorner))
                            .clickable {
                                onSwitchMode(if (isRealMode) "virtual" else "real")
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isRealMode) "Ganti ke Virtual" else "Ganti ke Fisik",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = NeoTokens.Black
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Real-time synchronization status banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NeoTokens.MintLight, RoundedCornerShape(NeoTokens.CardCorner))
                        .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = NeoTokens.Dark, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Live Sync Aktif (Otomatis 2 Detik)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NeoTokens.Dark)
                    }
                    Text("Sinkron Web & Suara", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = NeoTokens.Muted)
                }

                Spacer(Modifier.height(14.dp))

                if (relays.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NeoTokens.Gray, RoundedCornerShape(NeoTokens.CardCorner))
                            .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Belum ada saklar terdaftar. Tekan tombol ganti mode atau tambah di web.",
                            fontSize = 13.sp,
                            color = NeoTokens.Muted,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    // Quick Action: Semua ON / Semua OFF
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .background(NeoTokens.MintLight, RoundedCornerShape(NeoTokens.ButtonCorner))
                                .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.ButtonCorner))
                                .clickable { onSetAllRelays(true) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "SEMUA NYALAKAN",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = NeoTokens.Dark
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .background(NeoTokens.Gray, RoundedCornerShape(NeoTokens.ButtonCorner))
                                .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.ButtonCorner))
                                .clickable { onSetAllRelays(false) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "SEMUA MATIKAN",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = NeoTokens.Muted
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Relay Items (2 Kolom per baris)
                    val chunked = relays.chunked(2)
                    chunked.forEachIndexed { rowIndex, rowRelays ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowRelays.forEach { relay ->
                                RelayItemCard(
                                    relay = relay,
                                    onToggle = { onToggleRelay(relay.channel, !relay.state, relay.roomId) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowRelays.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        if (rowIndex < chunked.size - 1) {
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
        }


        Spacer(Modifier.height(36.dp))
    }

    // ── Delete MCP Confirm ──
    if (showDeleteMcpConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteMcpConfirm = false },
            title = { Text("Hapus Koneksi MCP?", fontWeight = FontWeight.Black) },
            text = { Text("Token MCP akan dihapus dan asisten suara Xiaozhi akan terputus.") },
            confirmButton = {
                NeoButton(
                    text = "YA, HAPUS",
                    onClick = {
                        onDeleteMcpToken()
                        showDeleteMcpConfirm = false
                    },
                    color = NeoTokens.Coral,
                    textColor = NeoTokens.White
                )
            },
            dismissButton = {
                NeoButton(
                    text = "BATAL",
                    onClick = { showDeleteMcpConfirm = false },
                    color = NeoTokens.Gray,
                    textColor = NeoTokens.Black
                )
            }
        )
    }
}

@Composable
private fun StatCard(title: String, value: String, bgColor: Color, modifier: Modifier = Modifier) {
    NeoCard(
        modifier = modifier,
        backgroundColor = bgColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = NeoTokens.Muted
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                color = NeoTokens.Black
            )
        }
    }
}

@Composable
private fun QuotaChip(label: String) {
    Box(
        modifier = Modifier
            .background(NeoTokens.Gray.copy(alpha = 0.5f), RoundedCornerShape(NeoTokens.PillCorner))
            .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.PillCorner))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = NeoTokens.Black
        )
    }
}

    material: XiaozhiMaterial,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(false) }

    NeoCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = NeoTokens.White,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NeoBadge(text = material.category, backgroundColor = NeoTokens.MintLight)
                    if (material.sourceType == "api_live") {
                        NeoBadge(text = "Realtime", backgroundColor = NeoTokens.Blue)
                    }
                }
                Text(
                    text = "ID #${material.id}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeoTokens.Muted
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = material.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                color = NeoTokens.Black
            )

            if (material.keywords.isNotBlank()) {
                Text(
                    text = "Kata Kunci: ${material.keywords}",
                    fontSize = 14.sp,
                    color = NeoTokens.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(6.dp))

            if (material.sourceType == "api_live" && material.apiLabel.isNotBlank()) {
                Text(
                    text = "Endpoint: ${material.apiLabel}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeoTokens.Blue
                )
            }

            Text(
                text = material.content,
                fontSize = 14.sp,
                color = NeoTokens.Dark,
                maxLines = if (isExpanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis
            )

            if (material.content.length > 120) {
                Text(
                    text = if (isExpanded) "Tampilkan lebih sedikit" else "Baca selengkapnya...",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeoTokens.Blue,
                    modifier = Modifier
                        .clickable { isExpanded = !isExpanded }
                        .padding(top = 2.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit) {
                    Text("Edit", fontWeight = FontWeight.Bold, color = NeoTokens.Blue)
                }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onDelete) {
                    Text("Hapus", fontWeight = FontWeight.Bold, color = NeoTokens.Coral)
                }
            }
        }
    }
}


@Composable
fun RelayItemCard(
    relay: SmartHomeRelay,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOn = relay.state
    val bgColor = if (isOn) NeoTokens.MintLight else NeoTokens.White
    val borderColor = NeoTokens.Black

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(NeoTokens.ButtonCorner))
            .background(bgColor)
            .border(NeoTokens.BorderWidth, borderColor, RoundedCornerShape(NeoTokens.ButtonCorner))
            .clickable(onClick = onToggle)
            .padding(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Channel Tag
                Box(
                    modifier = Modifier
                        .background(if (isOn) NeoTokens.Mint else NeoTokens.Gray, RoundedCornerShape(NeoTokens.PillCorner))
                        .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.PillCorner))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "CH #${relay.channel}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = NeoTokens.Black
                    )
                }

                // Status Pill
                Box(
                    modifier = Modifier
                        .background(if (isOn) NeoTokens.Emerald else NeoTokens.Dark, RoundedCornerShape(NeoTokens.PillCorner))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isOn) "ON" else "OFF",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = NeoTokens.White
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Relay Name
            Text(
                text = relay.name.ifBlank { "Relay ${relay.channel}" },
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                color = NeoTokens.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Room Name / Subtitle
            Text(
                text = if (relay.roomName.isNotBlank()) relay.roomName else if (isOn) "Perangkat aktif" else "Mati / Standby",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (isOn) NeoTokens.Dark else NeoTokens.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(10.dp))

            // Neo Brutalism Action Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(if (isOn) NeoTokens.Coral else NeoTokens.Yellow, RoundedCornerShape(NeoTokens.ButtonCorner))
                    .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.ButtonCorner)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isOn) Icons.Rounded.PowerSettingsNew else Icons.Rounded.FlashOn,
                        contentDescription = null,
                        tint = if (isOn) NeoTokens.White else NeoTokens.Black,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isOn) "MATIKAN" else "NYALAKAN",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isOn) NeoTokens.White else NeoTokens.Black
                    )
                }
            }
        }
    }
}
