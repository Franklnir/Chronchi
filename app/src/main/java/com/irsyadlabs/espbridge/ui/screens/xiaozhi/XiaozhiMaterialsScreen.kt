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
fun XiaozhiMaterialsScreen(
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

    // Filter states
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("Semua") }

    // Tambah Materi form state
    var showAddForm by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("") }
    var newContent by remember { mutableStateOf("") }
    var newKeywords by remember { mutableStateOf("") }
    var newIsLiveApi by remember { mutableStateOf(false) }
    var newApiUrl by remember { mutableStateOf("") }

    // Edit Material state
    var editingMaterial by remember { mutableStateOf<XiaozhiMaterial?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("") }
    var editContent by remember { mutableStateOf("") }
    var editKeywords by remember { mutableStateOf("") }
    var editApiUrl by remember { mutableStateOf("") }

    // Kategori input state
    var newCategoryName by remember { mutableStateOf("") }

    // Material delete confirm
    var deletingMaterialId by remember { mutableStateOf<Int?>(null) }
    var deletingCategoryId by remember { mutableStateOf<Int?>(null) }

    // Default category if none selected or if previously selected category was deleted
    LaunchedEffect(dashboardData.categories) {
        if (dashboardData.categories.isNotEmpty()) {
            if (newCategory.isBlank() || dashboardData.categories.none { it.name.equals(newCategory, ignoreCase = true) }) {
                newCategory = dashboardData.categories.first().name
            }
        }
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
                    text = "Materi Xiaozhi",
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

        Spacer(Modifier.height(16.dp))

        // ── 6. Tambah Materi Form Card ──
        NeoCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = NeoTokens.White,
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
                            text = "Tambah Materi",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = NeoTokens.Black
                        )
                        Text(
                            text = "Manual atau hubungkan endpoint API realtime.",
                            fontSize = 14.sp,
                            color = NeoTokens.Muted
                        )
                    }
                    IconButton(onClick = { showAddForm = !showAddForm }) {
                        Icon(
                            if (showAddForm) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Toggle Add Form"
                        )
                    }
                }

                AnimatedVisibility(visible = showAddForm) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        NeoTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            label = "Judul",
                            placeholder = "Contoh: Catatan Kuliah"
                        )

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Kategori",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeoTokens.Black
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dashboardData.categories.forEach { cat ->
                                val isSelected = newCategory == cat.name
                                Box(
                                    modifier = Modifier
                                        .background(
                                            if (isSelected) NeoTokens.Yellow else NeoTokens.White,
                                            RoundedCornerShape(NeoTokens.ButtonCorner)
                                        )
                                        .border(
                                            NeoTokens.BorderWidth,
                                            NeoTokens.Black,
                                            RoundedCornerShape(NeoTokens.ButtonCorner)
                                        )
                                        .clickable { newCategory = cat.name }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = cat.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeoTokens.Black
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Toggle Live API
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { newIsLiveApi = !newIsLiveApi }
                        ) {
                            Checkbox(
                                checked = newIsLiveApi,
                                onCheckedChange = { newIsLiveApi = it }
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Sumber API Realtime (Live JSON)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeoTokens.Black
                            )
                        }

                        if (newIsLiveApi) {
                            Spacer(Modifier.height(6.dp))
                            NeoTextField(
                                value = newApiUrl,
                                onValueChange = { newApiUrl = it },
                                label = "Endpoint API URL",
                                placeholder = "https://api.example.com/data"
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        NeoTextField(
                            value = newContent,
                            onValueChange = { newContent = it },
                            label = "Isi Data",
                            placeholder = "Tulis isi materi secara lengkap...",
                            modifier = Modifier.height(120.dp)
                        )

                        Spacer(Modifier.height(10.dp))
                        NeoTextField(
                            value = newKeywords,
                            onValueChange = { newKeywords = it },
                            label = "Kata Kunci",
                            placeholder = "Contoh: materi, iot, tugas"
                        )

                        Spacer(Modifier.height(14.dp))
                        NeoButton(
                            text = if (dashboardData.quota.materials.reached) "BATAS KUOTA TERCAPAI" else "SIMPAN MATERI",
                            onClick = {
                                if (newTitle.isNotBlank() && newContent.isNotBlank() && !dashboardData.quota.materials.reached) {
                                    onCreateMaterial(
                                        newTitle,
                                        newCategory.ifBlank { "Umum" },
                                        newContent,
                                        newKeywords,
                                        if (newIsLiveApi) newApiUrl else ""
                                    )
                                    newTitle = ""
                                    newContent = ""
                                    newKeywords = ""
                                    newApiUrl = ""
                                    newIsLiveApi = false
                                    showAddForm = false
                                }
                            },
                            color = if (dashboardData.quota.materials.reached) NeoTokens.Gray else NeoTokens.Emerald,
                            textColor = NeoTokens.White,
                            enabled = !dashboardData.quota.materials.reached && newTitle.isNotBlank() && newContent.isNotBlank()
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 7. Database Materi Section ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Database Materi (${dashboardData.materials.size})",
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                color = NeoTokens.Black
            )
        }

        Spacer(Modifier.height(8.dp))

        // Search bar
        NeoTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = "Cari data materi...",
            label = "Pencarian"
        )

        Spacer(Modifier.height(8.dp))

        // Category filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val allCats = listOf("Semua") + dashboardData.categories.map { it.name }
            allCats.forEach { cat ->
                val isSel = selectedCategoryFilter == cat
                Box(
                    modifier = Modifier
                        .background(
                            if (isSel) NeoTokens.Yellow else NeoTokens.White,
                            RoundedCornerShape(NeoTokens.PillCorner)
                        )
                        .border(
                            NeoTokens.BorderWidth,
                            NeoTokens.Black,
                            RoundedCornerShape(NeoTokens.PillCorner)
                        )
                        .clickable { selectedCategoryFilter = cat }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = cat,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeoTokens.Black
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Materials List
        val filteredMaterials = dashboardData.materials.filter { m ->
            val matchCat = selectedCategoryFilter == "Semua" || m.category.equals(selectedCategoryFilter, ignoreCase = true)
            val matchQ = searchQuery.isBlank() ||
                m.title.contains(searchQuery, ignoreCase = true) ||
                m.content.contains(searchQuery, ignoreCase = true) ||
                m.keywords.contains(searchQuery, ignoreCase = true)
            matchCat && matchQ
        }

        if (filteredMaterials.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NeoTokens.White, RoundedCornerShape(NeoTokens.CardCorner))
                    .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Belum ada data materi yang sesuai.",
                    fontSize = 14.sp,
                    color = NeoTokens.Muted
                )
            }
        } else {
            filteredMaterials.forEach { mat ->
                MaterialCard(
                    material = mat,
                    onEdit = {
                        editingMaterial = mat
                        editTitle = mat.title
                        editCategory = mat.category
                        editContent = mat.content
                        editKeywords = mat.keywords
                        editApiUrl = mat.apiUrl
                    },
                    onDelete = { deletingMaterialId = mat.id }
                )
                Spacer(Modifier.height(10.dp))
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 8. Kategori Management Card ──
        NeoCard(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = NeoTokens.White,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column {
                Text(
                    text = "Kelola Kategori (${dashboardData.categories.size} item)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = NeoTokens.Black
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f)) {
                        NeoTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            label = "Kategori Baru",
                            placeholder = "Nama kategori baru"
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    NeoButton(
                        text = "TAMBAH",
                        onClick = {
                            if (newCategoryName.isNotBlank()) {
                                onCreateCategory(newCategoryName.trim())
                                newCategoryName = ""
                            }
                        },
                        color = NeoTokens.Yellow,
                        textColor = NeoTokens.Black,
                        modifier = Modifier.width(100.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Categories list with delete
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    dashboardData.categories.forEach { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(NeoTokens.Gray.copy(alpha = 0.3f), RoundedCornerShape(NeoTokens.CardCorner))
                                .border(NeoTokens.BorderWidth, NeoTokens.Black.copy(alpha = 0.1f), RoundedCornerShape(NeoTokens.CardCorner))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cat.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeoTokens.Black
                            )
                            if (!cat.name.trim().equals("data dari api", ignoreCase = true)) {
                                IconButton(
                                    onClick = { deletingCategoryId = cat.id },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Hapus Kategori",
                                        tint = NeoTokens.Coral,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "Permanent",
                                    fontSize = 14.sp,
                                    color = NeoTokens.Muted
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(36.dp))
    }

    // ── Edit Material Dialog ──
    editingMaterial?.let { mat ->
        AlertDialog(
            onDismissRequest = { editingMaterial = null },
            title = {
                Text(
                    text = "Edit Materi",
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = NeoTokens.Black
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    NeoTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = "Judul"
                    )
                    Spacer(Modifier.height(8.dp))
                    NeoTextField(
                        value = editCategory,
                        onValueChange = { editCategory = it },
                        label = "Kategori"
                    )
                    Spacer(Modifier.height(8.dp))
                    NeoTextField(
                        value = editApiUrl,
                        onValueChange = { editApiUrl = it },
                        label = "Endpoint API (Opsional)"
                    )
                    Spacer(Modifier.height(8.dp))
                    NeoTextField(
                        value = editContent,
                        onValueChange = { editContent = it },
                        label = "Isi Data",
                        placeholder = "Tulis isi materi...",
                        modifier = Modifier.height(100.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    NeoTextField(
                        value = editKeywords,
                        onValueChange = { editKeywords = it },
                        label = "Kata Kunci"
                    )
                }
            },
            confirmButton = {
                NeoButton(
                    text = "SIMPAN",
                    onClick = {
                        onUpdateMaterial(
                            mat.id,
                            editTitle,
                            editCategory,
                            editContent,
                            editKeywords,
                            editApiUrl
                        )
                        editingMaterial = null
                    },
                    color = NeoTokens.Emerald,
                    textColor = NeoTokens.White
                )
            },
            dismissButton = {
                NeoButton(
                    text = "BATAL",
                    onClick = { editingMaterial = null },
                    color = NeoTokens.Gray,
                    textColor = NeoTokens.Black
                )
            },
            containerColor = NeoTokens.Cream,
            shape = RoundedCornerShape(NeoTokens.CardCorner)
        )
    }

    // ── Delete Material Confirm ──
    deletingMaterialId?.let { id ->
        AlertDialog(
            onDismissRequest = { deletingMaterialId = null },
            title = { Text("Hapus Materi?", fontWeight = FontWeight.Black) },
            text = { Text("Materi ini akan dihapus permanen dari knowledge base Xiaozhi.") },
            confirmButton = {
                NeoButton(
                    text = "HAPUS",
                    onClick = {
                        onDeleteMaterial(id)
                        deletingMaterialId = null
                    },
                    color = NeoTokens.Coral,
                    textColor = NeoTokens.White
                )
            },
            dismissButton = {
                NeoButton(
                    text = "BATAL",
                    onClick = { deletingMaterialId = null },
                    color = NeoTokens.Gray,
                    textColor = NeoTokens.Black
                )
            }
        )
    }

    // ── Delete Category Confirm ──
    deletingCategoryId?.let { id ->
        AlertDialog(
            onDismissRequest = { deletingCategoryId = null },
            title = { Text("Hapus Kategori?", fontWeight = FontWeight.Black) },
            text = { Text("Kategori ini akan dihapus.") },
            confirmButton = {
                NeoButton(
                    text = "HAPUS",
                    onClick = {
                        onDeleteCategory(id)
                        deletingCategoryId = null
                    },
                    color = NeoTokens.Coral,
                    textColor = NeoTokens.White
                )
            },
            dismissButton = {
                NeoButton(
                    text = "BATAL",
                    onClick = { deletingCategoryId = null },
                    color = NeoTokens.Gray,
                    textColor = NeoTokens.Black
                )
            }
        )
    }

}



@Composable
private fun MaterialCard(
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
