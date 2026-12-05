package com.irsyadlabs.espbridge.ui.screens.xiaozhi

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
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
fun XiaozhiPlaylistScreen(
    playlistData: XiaozhiPlaylistData?,
    isLoading: Boolean = false,
    onRefresh: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onDeleteTrack: (Int) -> Unit,
    onAddTrack: (String, String, String) -> Unit
) {
    var showAddForm by remember { mutableStateOf(false) }
    var newUrl by remember { mutableStateOf("") }
    var newTitle by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .neoBackgroundPattern()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Koleksi Musik",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeoTokens.Muted
                )
                Text(
                    text = "Playlist YouTube",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    color = NeoTokens.Black
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(40.dp)
                    .background(NeoTokens.White, RoundedCornerShape(NeoTokens.CardCorner))
                    .border(NeoTokens.BorderWidth, NeoTokens.Black, RoundedCornerShape(NeoTokens.CardCorner))
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = NeoTokens.Black)
            }
        }

        Spacer(Modifier.height(16.dp))
        NeoCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Tambah Lagu", fontSize = 16.sp, fontWeight = FontWeight.Black, color = NeoTokens.Black)
                    IconButton(onClick = { showAddForm = !showAddForm }) { Icon(if (showAddForm) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null) }
                }
                AnimatedVisibility(visible = showAddForm) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        NeoTextField(value = newUrl, onValueChange = { newUrl = it }, label = "URL YouTube (Wajib)", placeholder = "https://youtube.com/...")
                        Spacer(Modifier.height(10.dp))
                        NeoTextField(value = newTitle, onValueChange = { newTitle = it }, label = "Judul Lagu (Opsional)")
                        Spacer(Modifier.height(14.dp))
                        NeoButton(text = "TAMBAHKAN", onClick = { if(newUrl.isNotBlank()) { onAddTrack(newUrl, newTitle, ""); newUrl = ""; newTitle = ""; showAddForm = false } }, color = NeoTokens.Emerald, textColor = NeoTokens.White, loading = isLoading)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        if (playlistData == null || playlistData.tracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("Playlist masih kosong.", color = NeoTokens.Muted)
            }
        } else {
            playlistData.tracks.forEach { track ->
                NeoCard(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(track.title, fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.width(8.dp))
                            Text(track.duration, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NeoTokens.Muted)
                        }
                        if (track.artist.isNotBlank()) {
                            Text(track.artist, fontSize = 13.sp, color = NeoTokens.Muted)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { onPlayTrack(track.id) }) { Text("Putar", color = NeoTokens.Blue, fontWeight = FontWeight.Bold) }
                            TextButton(onClick = { onDeleteTrack(track.id) }) { Text("Hapus", color = NeoTokens.Coral, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
        
        Spacer(Modifier.height(30.dp))
    }
}