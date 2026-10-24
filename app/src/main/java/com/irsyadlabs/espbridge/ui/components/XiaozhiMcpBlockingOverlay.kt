package com.irsyadlabs.espbridge.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irsyadlabs.espbridge.ui.theme.NeoTokens

/**
 * Neo-Brutalist Overlay pemblokir akses Dashboard, Profile, dan Chat
 * ketika akun pengguna belum mengkoneksikan WebSocket MCP Xiaozhi.
 * Memungkinkan pengguna untuk:
 * 1. Menghubungkan MCP langsung dengan memasukkan token wss://
 * 2. Mengakses menu Web Flasher (bebas tanpa butuh MCP)
 * 3. Beralih ke mode Chronchi BLE
 * 4. Logout / Ganti Akun
 */
@Composable
fun XiaozhiMcpBlockingOverlay(
    modifier: Modifier = Modifier,
    onSaveAndConnectMcp: (String) -> Unit,
    onNavigateToFlasher: () -> Unit,
    onSwitchToChronchi: () -> Unit,
    onLogout: () -> Unit
) {
    var mcpTokenInput by remember { mutableStateOf("") }
    var isConnecting by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        NeoCard(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            backgroundColor = NeoTokens.White,
            borderColor = NeoTokens.Black,
            shadowColor = NeoTokens.Black,
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Badge
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .background(NeoTokens.Coral, shape = RoundedCornerShape(10.dp))
                        .border(width = 2.dp, color = NeoTokens.Black, shape = RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "MCP Locked",
                        tint = NeoTokens.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Koneksi MCP Diperlukan",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = NeoTokens.Black,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Fitur ini membutuhkan koneksi WebSocket MCP aktif ke Server Xiaozhi AI. Masukkan token MCP Anda di bawah atau pilih opsi alternatif:",
                    fontSize = 12.5.sp,
                    color = NeoTokens.Muted,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Input Box Token MCP
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NeoTokens.Cream, shape = RoundedCornerShape(8.dp))
                        .border(1.5.dp, NeoTokens.Black, shape = RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    NeoTextField(
                        value = mcpTokenInput,
                        onValueChange = { mcpTokenInput = it },
                        label = "Masukkan Token WebSocket MCP:",
                        placeholder = "wss://xiaozhiscig.biz.id/mcp/..."
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    NeoButton(
                        text = if (isConnecting) "Menghubungkan..." else "Hubungkan MCP Sekarang",
                        onClick = {
                            val token = mcpTokenInput.trim()
                            if (token.isNotBlank()) {
                                isConnecting = true
                                onSaveAndConnectMcp(token)
                            }
                        },
                        enabled = mcpTokenInput.isNotBlank() && !isConnecting,
                        loading = isConnecting,
                        color = NeoTokens.Yellow,
                        textColor = NeoTokens.Black,
                        icon = if (isConnecting) null else Icons.Rounded.Bolt
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Divider Or
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = NeoTokens.Black.copy(alpha = 0.2f))
                    Text(
                        text = " ATAU PILIH OPSI LAIN ",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = NeoTokens.Muted,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = NeoTokens.Black.copy(alpha = 0.2f))
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 1. Menu Flasher (Bisa diakses tanpa MCP)
                NeoButton(
                    text = "Buka Menu Web Flasher",
                    onClick = onNavigateToFlasher,
                    color = NeoTokens.Emerald,
                    textColor = NeoTokens.White,
                    icon = Icons.Rounded.Memory
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 2. Beralih ke Mode Chronchi BLE
                NeoButton(
                    text = "Beralih ke Mode Chronchi BLE",
                    onClick = onSwitchToChronchi,
                    color = NeoTokens.Cyan,
                    textColor = NeoTokens.Black,
                    icon = Icons.Rounded.Watch
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 3. Logout / Ganti Akun
                NeoButton(
                    text = "Logout / Ganti Akun",
                    onClick = onLogout,
                    color = NeoTokens.White,
                    textColor = NeoTokens.Coral,
                    icon = Icons.Rounded.Logout
                )
            }
        }
    }
}
