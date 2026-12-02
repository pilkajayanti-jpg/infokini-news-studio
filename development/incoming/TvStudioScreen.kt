package id.infokini.news.feature.tvstudio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.rememberAsyncImagePainter
import id.infokini.news.data.model.TvTemplate
import id.infokini.news.ui.components.BroadcastLowerThirdOverlay
import id.infokini.news.ui.components.InfoKiniBroadcastHeaderBug
import id.infokini.news.ui.theme.CyanBroadcast
import id.infokini.news.ui.theme.GrayTextSecondary
import id.infokini.news.ui.theme.NavyBorder
import id.infokini.news.ui.theme.NavyDeep
import id.infokini.news.ui.theme.NavyPrimary
import id.infokini.news.ui.theme.NavySurface

@Composable
fun TvStudioScreen(viewModel: TvStudioViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val pickBgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setBackgroundMode(useCamera = false, photoUri = uri)
        }
    }

    LaunchedEffect(state.useLiveCamera) {
        if (state.useLiveCamera && !hasCameraPermission) {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyDeep)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(NavyPrimary)
                .border(1.dp, NavyBorder, RoundedCornerShape(10.dp))
        ) {
            if (state.useLiveCamera && hasCameraPermission) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).also { previewView ->
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                try {
                                    cameraProvider.unbindAll()
                                    cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview
                                    )
                                } catch (_: Exception) {
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (state.backgroundPhotoUri != null) {
                Image(
                    painter = rememberAsyncImagePainter(state.backgroundPhotoUri),
                    contentDescription = "Latar Studio TV",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (state.useLiveCamera) "Aktifkan izin kamera untuk pratinjau langsung" else "Pilih latar foto studio",
                        color = GrayTextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            InfoKiniBroadcastHeaderBug(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                showClock = state.showClockAndDate
            )

            BroadcastLowerThirdOverlay(
                template = state.selectedTemplate,
                headline = state.headline,
                lowerThirdTitle = state.lowerThirdTitle,
                lowerThirdSubtitle = state.lowerThirdSubtitle,
                runningText = state.runningText,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { viewModel.setBackgroundMode(useCamera = true) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Kamera Langsung")
            }
            OutlinedButton(
                onClick = {
                    pickBgLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Image, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Latar Foto")
            }
        }

        Text("Template Studio Berita TV", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TvTemplate.entries.forEach { tpl ->
                FilterChip(
                    selected = state.selectedTemplate == tpl,
                    onClick = { viewModel.selectTemplate(tpl) },
                    label = { Text(tpl.label) }
                )
            }
        }

        OutlinedTextField(
            value = state.headline,
            onValueChange = { viewModel.updateTexts(headline = it) },
            label = { Text("Judul Berita Bergaya Televisi") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = state.lowerThirdTitle,
            onValueChange = { viewModel.updateTexts(lowerThirdTitle = it) },
            label = { Text("Nama Reporter / Narasumber (Lower-Third)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = state.lowerThirdSubtitle,
            onValueChange = { viewModel.updateTexts(lowerThirdSubtitle = it) },
            label = { Text("Jabatan / Lokasi Liputan") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = state.runningText,
            onValueChange = { viewModel.updateTexts(runningText = it) },
            label = { Text("Running Text (kosong secara default)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Tampilkan Tanggal & Jam Siaran", color = Color.White, fontSize = 13.sp)
            Switch(
                checked = state.showClockAndDate,
                onCheckedChange = { viewModel.toggleClock(it) }
            )
        }

        state.statusMessage?.let { msg ->
            Text(
                text = msg,
                color = CyanBroadcast,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NavySurface, RoundedCornerShape(6.dp))
                    .padding(10.dp)
            )
        }

        Button(
            onClick = { viewModel.exportBroadcastFrame(context) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = CyanBroadcast)
        ) {
            Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = NavyDeep)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Ekspor Pratinjau Grafis TV (PNG)", color = NavyDeep, fontWeight = FontWeight.Bold)
        }
    }
}