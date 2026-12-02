package id.infokini.news.feature.tts

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.infokini.news.data.model.TtsStyle
import id.infokini.news.ui.theme.CyanBroadcast
import id.infokini.news.ui.theme.GrayTextSecondary
import id.infokini.news.ui.theme.NavyDeep
import id.infokini.news.ui.theme.NavySurface

@Composable
fun TtsScreen(viewModel: TtsViewModel) {
    val state by viewModel.uiState.collectAsState()
    Column(Modifier.fillMaxSize().background(NavyDeep).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Studio Suara (Text to Speech)", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        Text("Ubah naskah menjadi suara formal atau santai. Ketersediaan suara Indonesia mengikuti mesin TTS perangkat.", color = GrayTextSecondary, fontSize = 12.sp)
        OutlinedTextField(value = state.scriptText, onValueChange = viewModel::updateScript,
            label = { Text("Naskah Narasi / Berita") }, modifier = Modifier.fillMaxWidth(), minLines = 5)
        Text("Gaya Penyampaian", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TtsStyle.entries.forEach { style ->
                FilterChip(selected = state.selectedStyle == style, onClick = { viewModel.selectStyle(style) }, label = { Text(style.label) })
            }
        }
        if (state.availableVoices.isNotEmpty()) {
            Text("Pilihan Suara Perangkat", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.availableVoices.take(8).forEachIndexed { index, voice ->
                    FilterChip(selected = state.selectedVoiceName == voice.name, onClick = { viewModel.selectVoice(voice.name) },
                        label = { Text("Suara ${index + 1} (${voice.locale.language})") })
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = viewModel::previewVoice, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = CyanBroadcast)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = NavyDeep)
                Spacer(Modifier.width(4.dp))
                Text("Pratinjau Suara", color = NavyDeep, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = viewModel::stopPreview) {
                Icon(Icons.Default.Stop, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Henti")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.saveAndAttachToVideo(false) }, enabled = !state.isSynthesizing, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Simpan Audio", fontSize = 12.sp)
            }
            Button(onClick = { viewModel.saveAndAttachToVideo(true) }, enabled = !state.isSynthesizing, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = NavySurface)) {
                Icon(Icons.Default.Movie, contentDescription = null, tint = CyanBroadcast)
                Spacer(Modifier.width(4.dp))
                Text("Kirim ke Video", color = Color.White, fontSize = 12.sp)
            }
        }
        if (state.isSynthesizing) Text("Sedang membuat audio...", color = CyanBroadcast, fontSize = 12.sp)
        state.statusMessage?.let { Text(it, color = CyanBroadcast, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().background(NavySurface, RoundedCornerShape(6.dp)).padding(10.dp)) }
    }
}
