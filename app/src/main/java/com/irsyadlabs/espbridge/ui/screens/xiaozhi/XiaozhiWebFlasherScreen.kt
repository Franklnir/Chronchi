package com.irsyadlabs.espbridge.ui.screens.xiaozhi

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irsyadlabs.espbridge.ui.theme.NeoTokens
import com.irsyadlabs.espbridge.ui.components.neoBackgroundPattern
import com.irsyadlabs.espbridge.utils.EspUsbSerialHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

enum class FlasherSourceTab {
    PRESET,
    CUSTOM
}

data class FlasherPreset(
    val id: String,
    val title: String,
    val chip: String,
    val offset: String,
    val activeVersion: String,
    val description: String,
    val isAuthorized: Boolean = true
)

@Composable
fun XiaozhiWebFlasherScreen(
    currentUsername: String? = null,
    accessToken: String? = null,
    onClaimPresetCode: ((String, (Boolean, String?) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    // Amankan pengambilan Activity dari Context
    val activity = remember(context) {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) break
            ctx = ctx.baseContext
        }
        ctx as? Activity
    }

    // Jaga layar HP tetap menyala selama membuka layar flasher
    DisposableEffect(activity) {
        val window = activity?.window
        try {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } catch (_: Exception) {}
        onDispose {
            try {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } catch (_: Exception) {}
        }
    }

    // --- State Flasher ---
    var selectedTab by remember { mutableStateOf(FlasherSourceTab.PRESET) }
    var baudRate by remember { mutableStateOf("115200") }
    var selectedOffset by remember { mutableStateOf("0x0") }
    var autoReset by remember { mutableStateOf(true) }
    var eraseAll by remember { mutableStateOf(false) }

    // Preset & Lisensi State
    val presets = remember {
        mutableStateListOf(
            FlasherPreset(
                id = "esp32s3_cam",
                title = "ESP32-S3 Cam (N16R8) Xiaozhi Official",
                chip = "ESP32-S3",
                offset = "0x0",
                activeVersion = "v1.4.7",
                description = "Firmware resmi Xiaozhi AI Voice Assistant ST7789 Display & Camera.",
                isAuthorized = true
            ),
            FlasherPreset(
                id = "esp32c3_mini",
                title = "ESP32-C3 SuperMini Compact",
                chip = "ESP32-C3",
                offset = "0x0",
                activeVersion = "v1.4.7",
                description = "Firmware ringkas audio I2S & Wi-Fi XiaoZhi AI.",
                isAuthorized = true
            )
        )
    }
    var selectedPreset by remember { mutableStateOf<FlasherPreset?>(presets.firstOrNull()) }

    // Custom File State
    var customFileName by remember { mutableStateOf<String?>(null) }
    var customFileSize by remember { mutableStateOf<String?>(null) }
    var customFileUri by remember { mutableStateOf<Uri?>(null) }

    // USB Connection State
    val serialHelper = remember { EspUsbSerialHelper(context) }
    DisposableEffect(Unit) { onDispose { serialHelper.cleanup() } }

    var activeUsbDevice by remember { mutableStateOf<UsbDevice?>(null) }
    var isUsbConnected by remember { mutableStateOf(false) }
    var connectedDeviceName by remember { mutableStateOf<String?>(null) }

    // Dialogs
    var showGuideDialog by remember { mutableStateOf(false) }
    var guideSubTab by remember { mutableStateOf("flashing") }

    // Console Logs
    val consoleLogs = remember {
        mutableStateListOf(
            "[INFO] Xiaozhi ESP32 Companion Flasher Engine siap.",
            "[INFO] Sambungkan ESP32 via kabel USB OTG ke ponsel Anda.",
            "[TIPS] Mode Bootloader: Tahan tombol BOOT (GPIO 0), tekan RST 1x, lepas BOOT."
        )
    }
    val consoleListState = rememberLazyListState()

    fun logConsole(msg: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        consoleLogs.add("[$time] $msg")
    }

    // Auto-detect USB Devices safely
    fun scanUsbDevices() {
        try {
            val devices = serialHelper.getAvailableDevices()
            if (devices.isEmpty()) {
                isUsbConnected = false
                connectedDeviceName = null
                activeUsbDevice = null
                logConsole("[SCAN] Tidak ada port USB Serial (CH340/CP2102/ESP32) terdeteksi via OTG.")
            } else {
                val device = devices.first()
                val devName = serialHelper.getSafeDeviceName(device)
                connectedDeviceName = devName
                activeUsbDevice = device
                logConsole("[USB] Perangkat serial terdeteksi: $devName")

                serialHelper.onPermissionGranted = { granted ->
                    if (granted) {
                        logConsole("[USB] Izin USB disetujui. Menghubungkan...")
                        val connected = serialHelper.connect(device, baudRate.toIntOrNull() ?: 115200)
                        isUsbConnected = connected
                    } else {
                        logConsole("[WARN] Izin akses USB belum diberikan.")
                        isUsbConnected = false
                    }
                }

                val connected = serialHelper.connect(device, baudRate.toIntOrNull() ?: 115200)
                isUsbConnected = connected
            }
        } catch (e: Exception) {
            logConsole("[ERROR] Gagal memindai USB: ${e.message}")
            isUsbConnected = false
        }
    }

    // Listen to incoming serial monitor data
    LaunchedEffect(Unit) {
        serialHelper.serialDataFlow.collect { data ->
            val cleanData = data.replace("\r", "").trim()
            if (cleanData.isNotEmpty()) {
                val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                val lines = cleanData.split("\n")
                lines.forEach { line ->
                    if (line.isNotBlank()) consoleLogs.add("[$time] [RX] $line")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        scanUsbDevices()
    }

    // Open Web Flasher in Chrome / Browser
    fun openOfficialWebFlasher() {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://xiaozhiscig.biz.id/web-flasher")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            logConsole("[WEB] Membuka Web Flasher Resmi di Browser (WebSerial)...")
        } catch (e: Exception) {
            logConsole("[ERROR] Gagal membuka browser: ${e.message}")
        }
    }

    // File Picker Launcher for Custom .bin
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            customFileUri = uri
            val filename = uri.lastPathSegment?.substringAfterLast('/') ?: "firmware_custom.bin"
            customFileName = filename
            customFileSize = "File terpilih (.bin)"
            logConsole("[FILE] File firmware dipilih: $filename")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .neoBackgroundPattern()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── 1. HEADER CARD ──
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner)),
            colors = CardDefaults.cardColors(containerColor = NeoTokens.White),
            shape = RoundedCornerShape(NeoTokens.CardCorner)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(NeoTokens.Yellow, RoundedCornerShape(NeoTokens.CardCorner))
                                .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = NeoTokens.Black,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "⚡ Web Flasher ESP32",
                                fontWeight = FontWeight.Black,
                                fontSize = 17.sp,
                                color = NeoTokens.Black
                            )
                            Text(
                                text = "Flash Firmware Resmi & Monitor Serial",
                                fontSize = 13.sp,
                                color = NeoTokens.Muted
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .background(if (isUsbConnected) NeoTokens.Emerald else NeoTokens.Muted, RoundedCornerShape(NeoTokens.PillCorner))
                            .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.PillCorner))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isUsbConnected) "OTG TERHUBUNG" else "OTG STANDBY",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = NeoTokens.White
                        )
                    }
                }
            }
        }

        // ── 2. OFFICIAL WEB FLASHER (REKOMENDASI UTAMA WEB SERIAL) ──
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner)),
            colors = CardDefaults.cardColors(containerColor = NeoTokens.MintLight),
            shape = RoundedCornerShape(NeoTokens.CardCorner)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(NeoTokens.Emerald, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "Web Flasher Resmi Xiaozhi (WebSerial)",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = NeoTokens.Black
                    )
                }

                Text(
                    text = "Gunakan Web Flasher resmi langsung dari Google Chrome / Edge ponsel via kabel OTG. Menggunakan engine EspLoader native resmi tanpa error.",
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    color = NeoTokens.Dark
                )

                Button(
                    onClick = { openOfficialWebFlasher() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.ButtonCorner)),
                    colors = ButtonDefaults.buttonColors(containerColor = NeoTokens.Emerald),
                    shape = RoundedCornerShape(NeoTokens.ButtonCorner)
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "BUKA WEB FLASHER RESMI (CHROME)",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
            }
        }

        // ── 3. PORT OTG & SERIAL MONITOR TERMINAL ──
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner)),
            colors = CardDefaults.cardColors(containerColor = NeoTokens.White),
            shape = RoundedCornerShape(NeoTokens.CardCorner)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "1. Koneksi Port USB OTG",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = NeoTokens.Black
                    )
                    Button(
                        onClick = { scanUsbDevices() },
                        colors = ButtonDefaults.buttonColors(containerColor = NeoTokens.Yellow),
                        shape = RoundedCornerShape(NeoTokens.ButtonCorner),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.ButtonCorner))
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = NeoTokens.Black, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pindai Ulang", fontSize = 12.5.sp, fontWeight = FontWeight.Black, color = NeoTokens.Black)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NeoTokens.Cream, RoundedCornerShape(NeoTokens.CardCorner))
                        .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isUsbConnected) "Port Serial: ${connectedDeviceName ?: "ESP32 Connected"}"
                            else "Port Serial: Tidak ada perangkat serial aktif",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isUsbConnected) NeoTokens.Emerald else NeoTokens.Muted
                        )
                        Text(
                            text = if (isUsbConnected) "Status: Siap menerima data log serial"
                            else "Colokkan kabel USB OTG ESP32 dan berikan izin akses.",
                            fontSize = 12.5.sp,
                            color = NeoTokens.Muted
                        )
                    }
                }

                // Baudrate selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Baud Rate Serial:", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("115200", "230400", "921600").forEach { rate ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(NeoTokens.ButtonCorner))
                                    .background(if (baudRate == rate) NeoTokens.Yellow else NeoTokens.Cream)
                                    .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.ButtonCorner))
                                    .clickable {
                                        baudRate = rate
                                        if (isUsbConnected && activeUsbDevice != null) {
                                            serialHelper.connect(activeUsbDevice!!, rate.toInt())
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(rate, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Panduan Pinout Button
                Button(
                    onClick = { showGuideDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.ButtonCorner)),
                    colors = ButtonDefaults.buttonColors(containerColor = NeoTokens.Cream),
                    shape = RoundedCornerShape(NeoTokens.ButtonCorner)
                ) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = NeoTokens.Black)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "📖 Buku Panduan Pinout & Bootloader",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = NeoTokens.Black
                    )
                }
            }
        }

        // ── 4. CONSOLE / SERIAL LOG OUTPUT ──
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner)),
            colors = CardDefaults.cardColors(containerColor = NeoTokens.White),
            shape = RoundedCornerShape(NeoTokens.CardCorner)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = NeoTokens.Black, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Serial Monitor & Log",
                            fontWeight = FontWeight.Black,
                            fontSize = 13.5.sp,
                            color = NeoTokens.Black
                        )
                    }
                    Button(
                        onClick = { consoleLogs.clear() },
                        colors = ButtonDefaults.buttonColors(containerColor = NeoTokens.Cream),
                        shape = RoundedCornerShape(NeoTokens.ButtonCorner),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.ButtonCorner))
                    ) {
                        Text("🧹 Bersihkan", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NeoTokens.Black)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(Color(0xFF090D16), RoundedCornerShape(NeoTokens.CardCorner))
                        .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner))
                        .padding(10.dp)
                ) {
                    LazyColumn(
                        state = consoleListState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(consoleLogs) { log ->
                            Text(
                                text = log,
                                color = if (log.contains("[SUCCESS]") || log.contains("[DONE]")) Color(0xFF10B981)
                                else if (log.contains("[WARN]") || log.contains("[ERASE]")) Color(0xFFFBBF24)
                                else if (log.contains("[ERROR]")) Color(0xFFEF4444)
                                else Color(0xFF38BDF8),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // ── DIALOG: PANDUAN PINOUT GPIO ──
    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            title = {
                Text(text = "📖 Panduan & PIN GPIO esp32s3_cam", fontWeight = FontWeight.Black, fontSize = 15.sp)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "📺 Skema PIN Layar SPI ST7789 240x280 (8-Pin):",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = NeoTokens.Black
                    )
                    Text(
                        text = "• SCL / SCK : GPIO 19\n" +
                                "• SDA / MOSI: GPIO 20\n" +
                                "• RES / RST : GPIO 21\n" +
                                "• DC        : GPIO 47\n" +
                                "• CS        : GPIO 45\n" +
                                "• BLK       : GPIO 38\n" +
                                "• VCC & GND : 3.3V & GND\n\n" +
                                "🎤 Audio I2S (Mic INMP441 & Speaker MAX98357A):\n" +
                                "• Mic: BCLK=4, WS=5, DIN=6\n" +
                                "• Speaker: BCLK=15, LRC=16, DOUT=7\n\n" +
                                "📷 Kamera OV2640 / OV3660:\n" +
                                "• Terpasang native pada port DVP ESP32-S3 CAM.\n\n" +
                                "⚙️ Cara Flash via Web Flasher:\n" +
                                "1. Hubungkan ESP32 ke ponsel via USB OTG.\n" +
                                "2. Buka Web Flasher Resmi (tombol hijau di atas).\n" +
                                "3. Izinkan port serial di Chrome, lalu pilih Preset dan klik Flash.",
                        fontSize = 12.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 16.sp,
                        color = NeoTokens.Black
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showGuideDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = NeoTokens.Black),
                    shape = RoundedCornerShape(NeoTokens.ButtonCorner)
                ) {
                    Text("Tutup", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            containerColor = NeoTokens.White,
            shape = RoundedCornerShape(NeoTokens.CardCorner)
        )
    }
}
