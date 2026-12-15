package id.infokini.news.feature.ai

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.infokini.news.data.model.AiTaskType
import id.infokini.news.ui.theme.BroadcastAmber
import id.infokini.news.ui.theme.BroadcastGreen
import id.infokini.news.ui.theme.CyanBroadcast
import id.infokini.news.ui.theme.CyanLight
import id.infokini.news.ui.theme.GrayTextSecondary
import id.infokini.news.ui.theme.NavyBorder
import id.infokini.news.ui.theme.NavyDeep
import id.infokini.news.ui.theme.NavyPrimary
import id.infokini.news.ui.theme.NavySurface
import java.net.URI

@Composable
fun AiNewsScreen(viewModel: AiNewsViewModel, onSendTextToTts: (String) -> Unit) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    Column(
        modifier = Modifier.fillMaxSize().background(NavyDeep).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("AI Redaktur & AI Reporter", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        Text("AI mencari sumber web dan menyusun draf. Periksa isi dan sumber; tidak ada publikasi otomatis.", color = GrayTextSecondary, fontSize = 12.sp)
        OutlinedTextField(
            value = state.backendUrl,
            onValueChange = viewModel::updateBackendUrl,
            label = { Text("URL backend AI (HTTPS)") },
            placeholder = { Text("https://server-anda.example.com") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Text("Backend harus di-deploy dan memiliki GEMINI_API_KEY di server. Jangan masukkan API key Gemini ke aplikasi.", color = BroadcastAmber, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AiTaskType.entries.forEach { task ->
                FilterChip(selected = state.selectedTask == task, onClick = { viewModel.selectTask(task) }, label = { Text(task.label) })
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Berita Lokal", "Nasional Indonesia", "Tren Terkini").forEach { region ->
                FilterChip(selected = state.regionScope == region, onClick = { viewModel.updateInput(state.promptInput, region) }, label = { Text(region, fontSize = 11.sp) })
            }
        }
        OutlinedTextField(
            value = state.promptInput, onValueChange = { viewModel.updateInput(it) },
            label = { Text("Topik liputan / fakta lapangan / klaim untuk diperiksa") },
            modifier = Modifier.fillMaxWidth(), minLines = 3
        )
        Button(onClick = viewModel::submitToRedaktur, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = CyanBroadcast)) {
            if (state.isLoading) CircularProgressIndicator(color = NavyDeep, strokeWidth = 2.dp)
            else {
                Icon(Icons.Default.Send, contentDescription = null, tint = NavyDeep)
                Spacer(Modifier.width(6.dp))
                Text("Proses di Redaksi AI", color = NavyDeep, fontWeight = FontWeight.Bold)
            }
        }
        state.statusMessage?.let { Text(it, color = CyanLight, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().background(NavySurface, RoundedCornerShape(6.dp)).padding(10.dp)) }
        state.draft?.let { draft ->
            val distinctSourceDomains = draft.sources.mapNotNull { source ->
                runCatching { URI(source.url).host?.lowercase()?.removePrefix("www.") }.getOrNull()
            }.filter { it.isNotBlank() }.distinct().size
            val canApprove = distinctSourceDomains >= 2
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NavyPrimary).border(1.dp, NavyBorder, RoundedCornerShape(10.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (draft.headline.isNotBlank()) Text(draft.headline, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (draft.factCheckVerdict.isNotBlank()) Text("Status Verifikasi: ${draft.factCheckVerdict}", color = BroadcastAmber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                if (draft.bodyText.isNotBlank()) Text(draft.bodyText, color = Color(0xFFE2E8F0), fontSize = 13.sp)
                if (draft.presenterCue.isNotBlank()) Text("Naskah Presenter:\n${draft.presenterCue}", color = CyanLight, fontSize = 13.sp)
                Text("Tautan & Sumber (${draft.sources.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                if (draft.sources.isEmpty()) Text("Tidak ada tautan sumber eksternal yang dikembalikan.", color = GrayTextSecondary, fontSize = 12.sp)
                else draft.sources.forEach { source ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(NavySurface).clickable {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url))) }
                    }.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(source.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(source.url, color = CyanBroadcast, fontSize = 11.sp, maxLines = 1)
                        }
                        Icon(Icons.Default.OpenInNew, contentDescription = "Buka sumber", tint = CyanBroadcast)
                    }
                }
                Text("Domain sumber berbeda: $distinctSourceDomains / 2. Persetujuan hanya tersedia jika ada minimal dua domain berbeda. Ini bukan verifikasi kebenaran; redaktur tetap wajib membuka dan memeriksa sumber.", color = if (canApprove) CyanLight else BroadcastAmber, fontSize = 11.sp)
                Text(draft.disclaimer, color = GrayTextSecondary, fontSize = 10.sp)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(if (draft.isApprovedByUser) BroadcastGreen.copy(alpha = .2f) else NavySurface).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = draft.isApprovedByUser, onCheckedChange = viewModel::setApproval, enabled = canApprove)
                    Text("Saya sudah membuka, memeriksa isi dan sumber, serta menyetujui draf ini.", color = Color.White, fontSize = 12.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = viewModel::publishApprovedToTvStudio, enabled = draft.isApprovedByUser && canApprove, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = BroadcastGreen)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text("Kirim ke TV", color = Color.White, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { onSendTextToTts(viewModel.approvedTextForTts()) }, enabled = draft.isApprovedByUser && canApprove, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.RecordVoiceOver, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Kirim ke TTS", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
