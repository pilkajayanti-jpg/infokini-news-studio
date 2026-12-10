package id.infokini.news.feature.video

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import android.widget.ImageView

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import id.infokini.news.data.model.InfoKiniTvNewsTemplate
import id.infokini.news.data.model.TvTemplate
import id.infokini.news.data.model.VideoAspectRatio
import id.infokini.news.data.model.VideoEditorTool
import id.infokini.news.data.model.VideoFilterPreset
import id.infokini.news.data.model.VideoResolution
import id.infokini.news.data.model.VideoTransition
import id.infokini.news.ui.components.BroadcastLowerThirdOverlay
import id.infokini.news.ui.components.InfoKiniBroadcastHeaderBug
import id.infokini.news.ui.theme.BroadcastRed
import id.infokini.news.ui.theme.CyanBroadcast
import id.infokini.news.ui.theme.CyanLight
import id.infokini.news.ui.theme.GrayTextSecondary
import id.infokini.news.ui.theme.NavyBorder
import id.infokini.news.ui.theme.NavyDeep
import id.infokini.news.ui.theme.NavyPrimary
import id.infokini.news.ui.theme.NavySurface
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun VideoEditorScreen(viewModel: VideoEditorViewModel) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    var showExportPreview by remember { mutableStateOf(false) }
    val exportPreviewPlayer = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(exportPreviewPlayer) {
        onDispose { exportPreviewPlayer.release() }
    }
    val savePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.saveExportedVideoToGallery()
        else Toast.makeText(context, "Izin penyimpanan diperlukan untuk menyimpan video di Galeri.", Toast.LENGTH_LONG).show()
    }

    val exoPlayer = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    LaunchedEffect(state.clips, state.videoVolume) {
        val currentClip = state.clips.getOrNull(state.selectedClipIndex)
        exoPlayer.volume = if (currentClip?.isMuted == true) 0f else state.videoVolume
        if (state.clips.isNotEmpty()) {
            val items = state.clips.map { clip ->
                MediaItem.Builder()
                    .setUri(clip.uri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs)
                            .setEndPositionMs(clip.trimEndMs)
                            .build()
                    )
                    .build()
            }
            exoPlayer.setMediaItems(items)
            exoPlayer.prepare()
        } else {
            exoPlayer.clearMediaItems()
        }
    }

    LaunchedEffect(exoPlayer, state.clips) {
        while (true) {
            if (state.clips.isNotEmpty()) {
                val idx = exoPlayer.currentMediaItemIndex.coerceIn(0, state.clips.lastIndex)
                val prefixMs = state.clips.take(idx).sumOf { it.effectiveDurationMs }
                val currentSpeed = state.clips.getOrNull(idx)?.speed ?: 1.0f
                val localTimelinePos = (exoPlayer.currentPosition.coerceAtLeast(0L) / currentSpeed).toLong()
                val totalPos = prefixMs + localTimelinePos
                viewModel.updatePlayhead(totalPos, exoPlayer.isPlaying)
                val clipSpeed = state.clips.getOrNull(idx)?.speed ?: 1.0f
                exoPlayer.setPlaybackSpeed(clipSpeed)
            }
            delay(150L)
        }
    }

    // OpenMultipleDocuments works on Android 9 and newer and returns persistable
    // read grants, so selected source videos remain accessible for later editing/export.
    val pickVideosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        viewModel.addVideoClips(uris)
    }

    val pickMusicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> viewModel.setMusic(uri) }

    val pickNarrationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> viewModel.setNarration(uri) }

    val reporterPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            viewModel.setReporterPhoto(uri)
        }
    }

    val previewRatio = state.aspectRatio.ratioW.toFloat() / state.aspectRatio.ratioH.toFloat()
    val mappedTemplate = mapToTvTemplate(state.tvTemplate)

    Column(modifier = Modifier.fillMaxSize().background(NavyDeep)) {
        Box(
            modifier = Modifier.fillMaxWidth().height(224.dp).background(Color.Black).padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.fillMaxHeight().aspectRatio(previewRatio).clip(RoundedCornerShape(8.dp))
                    .background(NavyPrimary).border(1.dp, NavyBorder, RoundedCornerShape(8.dp))
            ) {
                if (state.clips.isNotEmpty()) {
                    AndroidView(
                        factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = false } },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Ketuk + Impor Video untuk mulai mengedit", color = GrayTextSecondary, fontSize = 12.sp)
                    }
                }
                if (state.showWatermark) {
                    Text(
                        "InfoKini Studio powered by Wandi Azis",
                        color = Color.White.copy(alpha = 0.78f), fontSize = 9.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    )
                }
                if (state.showLogo || state.tvTemplate != InfoKiniTvNewsTemplate.TANPA_TEMPLATE) {
                    InfoKiniBroadcastHeaderBug(
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                        showClock = state.showClockAndDate
                    )
                }
                if (state.tvTemplate != InfoKiniTvNewsTemplate.TANPA_TEMPLATE ||
                    (state.showHeadline && state.headline.isNotBlank()) ||
                    (state.showDescription && (state.lowerThirdTitle.isNotBlank() || state.lowerThirdSubtitle.isNotBlank())) ||
                    state.runningText.isNotBlank()
                ) {
                    BroadcastLowerThirdOverlay(
                        template = mappedTemplate,
                        headline = if (state.showHeadline) state.headline else "",
                        lowerThirdTitle = if (state.showDescription) state.lowerThirdTitle else "",
                        lowerThirdSubtitle = if (state.showDescription) state.lowerThirdSubtitle else "",
                        runningText = state.runningText, reporterPhotoUri = state.reporterPhotoUri,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().background(NavyPrimary).border(0.5.dp, NavyBorder)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                    enabled = state.clips.isNotEmpty()
                ) {
                    Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Putar/Jeda", tint = CyanBroadcast)
                }
                Text("${formatTimeMs(state.playheadMs)} / ${formatTimeMs(state.totalTimelineDurationMs)}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { viewModel.splitClipAtPlayhead() }, enabled = state.clips.isNotEmpty()) {
                    Icon(Icons.Default.ContentCut, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Potong", fontSize = 11.sp)
                }
                Button(
                    onClick = { pickVideosLauncher.launch(arrayOf("video/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanBroadcast)
                ) {
                    Icon(Icons.Default.Add, null, tint = NavyDeep, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
                    Text("Klip", color = NavyDeep, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }

        // Scrub across the complete multi-clip timeline, not only the currently selected clip.
        Slider(
            value = state.playheadMs.toFloat().coerceIn(0f, state.totalTimelineDurationMs.toFloat().coerceAtLeast(1f)),
            onValueChange = { value ->
                val targetMs = value.toLong().coerceIn(0L, state.totalTimelineDurationMs)
                var remainingMs = targetMs
                var targetIndex = 0
                while (targetIndex < state.clips.lastIndex &&
                    remainingMs >= state.clips[targetIndex].effectiveDurationMs
                ) {
                    remainingMs -= state.clips[targetIndex].effectiveDurationMs
                    targetIndex++
                }
                val targetClip = state.clips.getOrNull(targetIndex)
                if (targetClip != null) {
                    val mediaPositionMs = (remainingMs * targetClip.speed).toLong()
                        .coerceIn(0L, targetClip.trimEndMs - targetClip.trimStartMs)
                    exoPlayer.seekTo(targetIndex, mediaPositionMs)
                    viewModel.selectClip(targetIndex)
                }
                viewModel.updatePlayhead(targetMs, false)
            },
            enabled = state.clips.isNotEmpty() && state.totalTimelineDurationMs > 0L,
            valueRange = 0f..state.totalTimelineDurationMs.toFloat().coerceAtLeast(1f),
            modifier = Modifier.fillMaxWidth().background(NavyPrimary).padding(horizontal = 12.dp)
        )

        if (state.isExporting) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CyanBroadcast)

        Column(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF050B16)).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.clips.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(6.dp))
                            .background(NavySurface.copy(alpha = 0.5f)).border(1.dp, NavyBorder, RoundedCornerShape(6.dp))
                            .clickable { pickVideosLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
                            .padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart
                    ) { Text("+ Tambah klip video ke timeline CapCut", color = CyanLight, fontSize = 12.sp) }
                } else {
                    state.clips.forEachIndexed { index, clip ->
                        val selected = index == state.selectedClipIndex
                        val blockWidth = ((clip.effectiveDurationMs / 1000f) * 26f).coerceIn(76f, 220f).dp
                        Box(
                            modifier = Modifier.width(blockWidth).height(48.dp).clip(RoundedCornerShape(6.dp))
                                .background(if (selected) Color(0xFF16345E) else NavySurface)
                                .border(if (selected) 2.dp else 1.dp, if (selected) CyanBroadcast else NavyBorder, RoundedCornerShape(6.dp))
                                .clickable { viewModel.selectClip(index) }.padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                                Text("${index + 1}. ${clip.displayName}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${clip.effectiveDurationMs / 1000}s · ${clip.speed}x", color = CyanLight, fontSize = 9.sp)
                            }
                        }
                        if (index < state.clips.lastIndex) {
                            Box(
                                modifier = Modifier.size(22.dp).clip(RoundedCornerShape(4.dp)).background(NavyPrimary)
                                    .border(1.dp, CyanBroadcast.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                    .clickable { viewModel.selectTool(VideoEditorTool.EDIT) }, contentAlignment = Alignment.Center
                            ) { Text("⇄", color = CyanBroadcast, fontSize = 11.sp) }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(26.dp)
                    .clip(RoundedCornerShape(5.dp)).background(Color(state.tvTemplate.accentHex).copy(alpha = 0.24f))
                    .border(1.dp, Color(state.tvTemplate.accentHex).copy(alpha = 0.7f), RoundedCornerShape(5.dp))
                    .clickable { viewModel.selectTool(VideoEditorTool.TEMPLATE_TV) }.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("TV Template: ${state.tvTemplate.label}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(state.headline.ifBlank { "Ketuk untuk edit grafis TV" }, color = CyanLight, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(26.dp).clip(RoundedCornerShape(5.dp))
                    .background(NavySurface.copy(alpha = 0.7f)).border(1.dp, NavyBorder, RoundedCornerShape(5.dp))
                    .clickable { viewModel.selectTool(VideoEditorTool.AUDIO) }.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val audioSummary = buildList {
                    if (state.musicName.isNotBlank()) add("Musik: ${state.musicName}")
                    if (state.narrationName.isNotBlank()) add("Narasi: ${state.narrationName}")
                }.joinToString(" | ").ifBlank { "+ Tambah Musik / Narasi TTS" }
                Text(audioSummary, color = GrayTextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.statusMessage?.let { msg ->
                Text(msg, color = CyanBroadcast, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().background(NavySurface, RoundedCornerShape(6.dp)).padding(10.dp))
            }
            when (state.activeTool) {
                VideoEditorTool.EDIT -> {
                    val clip = state.clips.getOrNull(state.selectedClipIndex)
                    if (clip == null) Text("Pilih atau impor klip untuk menggunakan alat edit CapCut.", color = GrayTextSecondary, fontSize = 12.sp)
                    else {
                        Text("Klip Terpilih: ${state.selectedClipIndex + 1}. ${clip.displayName}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { viewModel.splitClipAtPlayhead() }) { Icon(Icons.Default.ContentCut, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Potong", fontSize = 11.sp) }
                            OutlinedButton(onClick = { viewModel.duplicateClip(state.selectedClipIndex) }) { Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Duplikat", fontSize = 11.sp) }
                            OutlinedButton(onClick = { viewModel.toggleClipMute(state.selectedClipIndex) }) {
                                Icon(if (clip.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(if (clip.isMuted) "Bunyikan" else "Bisukan", fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = { viewModel.moveClip(state.selectedClipIndex, -1) }) { Icon(Icons.Default.ArrowBack, null, modifier = Modifier.size(16.dp)) }
                            OutlinedButton(onClick = { viewModel.moveClip(state.selectedClipIndex, 1) }) { Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(16.dp)) }
                            OutlinedButton(onClick = { viewModel.removeClip(state.selectedClipIndex) }) { Icon(Icons.Default.Delete, null, tint = BroadcastRed, modifier = Modifier.size(16.dp)) }
                        }
                        Text("Trim: ${clip.trimStartMs / 1000}s – ${clip.trimEndMs / 1000}s", color = GrayTextSecondary, fontSize = 12.sp)
                        RangeSlider(
                            value = clip.trimStartMs.toFloat()..clip.trimEndMs.toFloat(),
                            onValueChange = { range -> viewModel.updateTrim(state.selectedClipIndex, range.start.toLong(), range.endInclusive.toLong()) },
                            valueRange = 0f..clip.durationMs.toFloat().coerceAtLeast(1000f)
                        )
                        Text("Kecepatan Klip", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0.5f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                                FilterChip(selected = clip.speed == speed, onClick = { viewModel.setClipSpeed(state.selectedClipIndex, speed) }, label = { Text("${speed}x", fontSize = 11.sp) })
                            }
                        }
                        Text("Transisi Masuk Klip", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VideoTransition.entries.forEach { transition ->
                                FilterChip(selected = clip.transition == transition, onClick = { viewModel.setClipTransition(state.selectedClipIndex, transition) }, label = { Text(transition.label, fontSize = 11.sp) })
                            }
                        }
                    }
                }
                VideoEditorTool.TEMPLATE_TV -> {
                    Text("Template Khas Berita InfoKini (Tampilan TV)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfoKiniTvNewsTemplate.entries.forEach { template ->
                            FilterChip(selected = state.tvTemplate == template, onClick = { viewModel.selectTvTemplate(template) }, label = { Text(template.label, fontSize = 11.sp) })
                        }
                    }
                    OutlinedButton(onClick = { reporterPhotoPicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.reporterPhotoUri == null) "Pilih Foto Reporter" else "Ganti Foto Reporter")
                    }
                    if (state.reporterPhotoUri != null) {
                        OutlinedButton(onClick = { viewModel.setReporterPhoto(null) }, modifier = Modifier.fillMaxWidth()) { Text("Hapus Foto Reporter") }
                    }
                    OutlinedTextField(value = state.headline, onValueChange = { viewModel.updateBroadcastOverlays(headline = it) }, label = { Text("Judul Berita TV") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Tampilkan judul berita", color = Color.White, fontSize = 12.sp)
                            Text("Judul tetap tersimpan saat disembunyikan", color = GrayTextSecondary, fontSize = 10.sp)
                        }
                        Switch(checked = state.showHeadline, onCheckedChange = { viewModel.updateBroadcastOverlays(showHeadline = it) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = state.lowerThirdTitle, onValueChange = { viewModel.updateBroadcastOverlays(lowerThirdTitle = it) }, label = { Text("Nama Reporter / Topik") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = state.lowerThirdSubtitle, onValueChange = { viewModel.updateBroadcastOverlays(lowerThirdSubtitle = it) }, label = { Text("Lokasi / Jabatan") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = state.runningText, onValueChange = { viewModel.updateBroadcastOverlays(runningText = it) }, label = { Text("Running Text (kosong secara default)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Tampilkan deskripsi / lokasi", color = Color.White, fontSize = 12.sp)
                            Text("Topik dan lokasi tetap tersimpan saat disembunyikan", color = GrayTextSecondary, fontSize = 10.sp)
                        }
                        Switch(checked = state.showDescription, onCheckedChange = { viewModel.updateBroadcastOverlays(showDescription = it) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Tanggal & Jam Siaran TV", color = Color.White, fontSize = 13.sp)
                        Switch(checked = state.showClockAndDate, onCheckedChange = { viewModel.updateBroadcastOverlays(showClockAndDate = it) })
                    }
                }
                VideoEditorTool.AUDIO -> {
                    Text("Musik Latar & Narasi Suara", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { pickMusicLauncher.launch("audio/*") }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.MusicNote, null); Spacer(Modifier.width(4.dp)); Text(if (state.musicName.isEmpty()) "Pilih Musik" else state.musicName.take(12), fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = { pickNarrationLauncher.launch("audio/*") }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.RecordVoiceOver, null); Spacer(Modifier.width(4.dp)); Text(if (state.narrationName.isEmpty()) "Pilih Narasi" else state.narrationName.take(12), fontSize = 12.sp)
                        }
                    }
                    Text("Volume Video Asli: ${(state.videoVolume * 100).toInt()}%", color = GrayTextSecondary, fontSize = 12.sp)
                    Slider(value = state.videoVolume, onValueChange = { viewModel.setVolumes(it, state.musicVolume, state.narrationVolume) })
                    Text("Volume Musik Latar: ${(state.musicVolume * 100).toInt()}%", color = GrayTextSecondary, fontSize = 12.sp)
                    Slider(value = state.musicVolume, onValueChange = { viewModel.setVolumes(state.videoVolume, it, state.narrationVolume) })
                    Text("Volume Narasi / TTS: ${(state.narrationVolume * 100).toInt()}%", color = GrayTextSecondary, fontSize = 12.sp)
                    Slider(value = state.narrationVolume, onValueChange = { viewModel.setVolumes(state.videoVolume, state.musicVolume, it) })
                }
                VideoEditorTool.TEKS_LOGO -> {
                    Text("Identitas Logo & Watermark InfoKini", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Logo INFOKINI TV (Kanan Atas)", color = Color.White, fontSize = 13.sp)
                        Switch(checked = state.showLogo, onCheckedChange = { viewModel.updateBroadcastOverlays(showLogo = it) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Watermark InfoKini Studio powered by Wandi Azis", color = Color.White, fontSize = 13.sp)
                        Switch(checked = state.showWatermark, onCheckedChange = { viewModel.updateBroadcastOverlays(showWatermark = it) })
                    }
                }
                VideoEditorTool.FILTER_RASIO -> {
                    Text("Rasio Kanvas Video", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoAspectRatio.entries.forEach { ratio ->
                            FilterChip(selected = state.aspectRatio == ratio, onClick = { viewModel.setAspectRatio(ratio) }, label = { Text(ratio.label, fontSize = 11.sp) })
                        }
                    }
                    Text("Filter Warna Studio", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoFilterPreset.entries.forEach { filter ->
                            FilterChip(selected = state.filterPreset == filter, onClick = { viewModel.setFilterPreset(filter) }, label = { Text(filter.label, fontSize = 11.sp) })
                        }
                    }
                }
                VideoEditorTool.EKSPOR -> {
                    Text("Ekspor Video MP4", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoResolution.entries.forEach { resolution ->
                            val enabled = resolution == VideoResolution.HD_720P || state.supports1080p
                            FilterChip(selected = state.selectedResolution == resolution, onClick = { viewModel.setResolution(resolution) }, enabled = enabled, label = { Text(if (enabled) resolution.label else "${resolution.label} (Tdk Didukung)") })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.exportVideo() }, enabled = state.clips.isNotEmpty() && !state.isExporting, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = CyanBroadcast)) {
                            Icon(Icons.Default.MovieCreation, null, tint = NavyDeep); Spacer(Modifier.width(6.dp)); Text("Ekspor MP4 Sekarang", color = NavyDeep, fontWeight = FontWeight.Bold)
                        }
                        if (state.isExporting) OutlinedButton(onClick = { viewModel.cancelExport() }) { Text("Batal") }
                    }
                    if (state.exportedFile != null) {
                        OutlinedButton(
                            onClick = {
                                val rendered = state.exportedFile
                                if (rendered != null && rendered.exists()) {
                                    exoPlayer.pause()
                                    exportPreviewPlayer.setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(rendered)))
                                    exportPreviewPlayer.prepare()
                                    exportPreviewPlayer.playWhenReady = true
                                    showExportPreview = true
                                } else {
                                    Toast.makeText(context, "File hasil ekspor tidak ditemukan. Silakan ekspor ulang.", Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Tinjau / Putar Hasil Ekspor")
                        }
                        OutlinedButton(
                            onClick = {
                                if (android.os.Build.VERSION.SDK_INT <= 28 &&
                                    context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    savePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                } else {
                                    viewModel.saveExportedVideoToGallery()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Save, null); Spacer(Modifier.width(6.dp)); Text("Simpan Video ke Perangkat")
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().background(NavyPrimary).border(0.5.dp, NavyBorder)
                .horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VideoEditorTool.entries.forEach { tool ->
                val active = state.activeTool == tool
                val icon = when (tool) {
                    VideoEditorTool.EDIT -> Icons.Default.ContentCut
                    VideoEditorTool.TEMPLATE_TV -> Icons.Default.Tv
                    VideoEditorTool.AUDIO -> Icons.Default.MusicNote
                    VideoEditorTool.TEKS_LOGO -> Icons.Default.TextFields
                    VideoEditorTool.FILTER_RASIO -> Icons.Default.AspectRatio
                    VideoEditorTool.EKSPOR -> Icons.Default.MovieCreation
                }
                Column(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (active) CyanBroadcast.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { viewModel.selectTool(tool) }.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, tool.label, tint = if (active) CyanBroadcast else GrayTextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(tool.label, color = if (active) CyanBroadcast else GrayTextSecondary, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }

    if (showExportPreview) {
        AlertDialog(
            onDismissRequest = {
                exportPreviewPlayer.pause()
                showExportPreview = false
            },
            title = { Text("Pratinjau Video InfoKini") },
            text = {
                AndroidView(
                    factory = { ctx -> PlayerView(ctx).apply { player = exportPreviewPlayer; useController = true } },
                    modifier = Modifier.fillMaxWidth().height(220.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    exportPreviewPlayer.pause()
                    showExportPreview = false
                }) { Text("Tutup") }
            }
        )
    }
}

private fun mapToTvTemplate(tpl: InfoKiniTvNewsTemplate): TvTemplate? = when (tpl) {
    InfoKiniTvNewsTemplate.TANPA_TEMPLATE -> null
    InfoKiniTvNewsTemplate.TV_BERITA_UTAMA -> TvTemplate.BERITA_UTAMA
    InfoKiniTvNewsTemplate.TV_BREAKING_NEWS -> TvTemplate.BREAKING_NEWS
    InfoKiniTvNewsTemplate.TV_LAPORAN_LANGSUNG -> TvTemplate.LAPORAN_LANGSUNG
    InfoKiniTvNewsTemplate.TV_BERITA_DAERAH -> TvTemplate.BERITA_DAERAH
    InfoKiniTvNewsTemplate.TV_WAWANCARA -> TvTemplate.WAWANCARA
    InfoKiniTvNewsTemplate.TV_INFOKINI_SPORT -> TvTemplate.BERITA_OLAHRAGA
}

private fun formatTimeMs(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", seconds / 60L, seconds % 60L)
}
