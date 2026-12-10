package id.infokini.news.feature.tvstudio

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import id.infokini.news.data.model.SharedStudioBus
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class TvStudioTemplate(
    val label: String,
    val badge: String,
    val accent: Int
) {
    MAIN("Berita Utama", "BERITA UTAMA", android.graphics.Color.rgb(6, 182, 212)),
    BREAKING("Breaking News", "BREAKING NEWS", android.graphics.Color.rgb(220, 38, 38)),
    VILLAGE("Liputan Desa", "LIPUTAN DESA", android.graphics.Color.rgb(22, 163, 74)),
    SPORT("Olahraga", "INFO OLAHRAGA", android.graphics.Color.rgb(245, 158, 11)),
    ECONOMY("Ekonomi", "INFO EKONOMI", android.graphics.Color.rgb(37, 99, 235))
}

/**
 * Studio TV mandiri yang terhubung ke navigasi aplikasi lama.
 * Kamera hanya untuk pratinjau; ekspor PNG menggunakan latar foto yang dipilih
 * agar hasil ekspor konsisten dan tidak mengklaim merekam siaran langsung.
 */
@Composable
fun TvStudioScreen(sharedBus: SharedStudioBus) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var headline by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    // Headline and description visibility are independent and can be toggled at any time.
    var showHeadline by remember { mutableStateOf(true) }
    var showDescription by remember { mutableStateOf(true) }
    val approvedNews by sharedBus.approvedNews.collectAsState()
    LaunchedEffect(approvedNews) { approvedNews?.let { headline = it.headline; location = it.subtitle } }
    var runningText by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf(TvStudioTemplate.MAIN) }
    var showClock by remember { mutableStateOf(true) }
    var useCamera by remember { mutableStateOf(false) }
    var backgroundUri by remember { mutableStateOf<Uri?>(null) }
    var status by remember { mutableStateOf("Siap membuat grafis siaran TV InfoKini.") }
    var hasCameraPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }

    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        useCamera = granted
        if (!granted) status = "Izin kamera tidak diberikan. Anda tetap dapat memakai latar foto."
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            backgroundUri = uri
            useCamera = false
            status = "Latar foto studio berhasil dipilih."
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch(Dispatchers.IO) {
                val result = createAndSaveBroadcastPng(
                    context, backgroundUri, selectedTemplate, headline, location, runningText, showClock, showHeadline, showDescription
                )
                withContext(Dispatchers.Main) {
                    status = result
                    Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                }
            }
        } else {
            status = "Izin penyimpanan ditolak. Grafis belum diekspor."
        }
    }

    DisposableEffect(lifecycleOwner, useCamera, hasCameraPermission) {
        var activeProvider: ProcessCameraProvider? = null
        if (useCamera && hasCameraPermission) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                runCatching {
                    val provider = future.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
                    activeProvider = provider
                }.onFailure {
                    status = "Kamera tidak dapat dibuka: ${it.message ?: "periksa izin kamera"}"
                }
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose {
            activeProvider?.unbindAll()
        }
    }

    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070F1E))
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("STUDIO TV INFOKINI", color = Color(0xFF06B6D4), fontWeight = FontWeight.Black, fontSize = 19.sp)
                Text("Buat tampilan siaran berita dengan grafis televisi.", color = Color(0xFFCBD5E1), fontSize = 12.sp)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF101D33))
                    .border(1.dp, Color(0xFF1E345C), RoundedCornerShape(10.dp))
            ) {
                when {
                    useCamera && hasCameraPermission -> AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )
                    backgroundUri != null -> AndroidView(
                        factory = { ctx -> ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                        update = { it.setImageURI(backgroundUri) },
                        modifier = Modifier.fillMaxSize()
                    )
                    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Pilih kamera atau foto latar studio", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                }

                Column(Modifier.align(Alignment.TopEnd).padding(8.dp), horizontalAlignment = Alignment.End) {
                    Text("INFOKINI TV", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.background(Color(0xE60B162C), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 5.dp))
                    if (showClock) {
                        Text(SimpleDateFormat("dd MMM yyyy · HH:mm WIB", Locale("id", "ID")).format(Date()),
                            color = Color.White, fontSize = 8.sp,
                            modifier = Modifier.background(Color(0xCC070F1E)).padding(4.dp))
                    }
                }

                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                    Text(selectedTemplate.badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.background(Color(selectedTemplate.accent)).padding(horizontal = 8.dp, vertical = 4.dp))
                    if (showHeadline && headline.isNotBlank()) {
                        Text(headline, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                            modifier = Modifier.fillMaxWidth().background(Color(0xE60B162C)).padding(8.dp))
                    }
                    if (showDescription && location.isNotBlank()) {
                        Text(location, color = Color(0xFF0B162C), fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 8.dp, vertical = 5.dp))
                    }
                    if (runningText.isNotBlank()) {
                        Text(runningText, color = Color.White, fontSize = 10.sp, maxLines = 1,
                            modifier = Modifier.fillMaxWidth().background(Color(0xF5071022)).basicMarquee().padding(6.dp))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = {
                    if (hasCameraPermission) useCamera = true
                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }, modifier = Modifier.weight(1f)) { Text("Kamera Langsung", fontSize = 11.sp) }
                OutlinedButton(onClick = { photoPicker.launch(arrayOf("image/*")) }, modifier = Modifier.weight(1f)) {
                    Text("Pilih Latar Foto", fontSize = 11.sp)
                }
            }

            Text("TEMPLATE SIARAN", color = Color(0xFF06B6D4), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                TvStudioTemplate.entries.forEach { template ->
                    FilterChip(
                        selected = selectedTemplate == template,
                        onClick = { selectedTemplate = template },
                        label = { Text(template.label, fontSize = 11.sp) }
                    )
                }
            }

            OutlinedTextField(
                value = headline, onValueChange = { headline = it },
                label = { Text("Judul berita / headline TV") },
                modifier = Modifier.fillMaxWidth(), singleLine = false,
                minLines = 2
            )
            OutlinedTextField(
                value = location, onValueChange = { location = it },
                label = { Text("Deskripsi / lokasi berita (opsional)") },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Tampilkan judul berita", color = Color.White, fontSize = 12.sp)
                    Text("Bisa dimatikan dan dipasang kembali kapan saja", color = Color(0xFF94A3B8), fontSize = 10.sp)
                }
                Switch(checked = showHeadline, onCheckedChange = { showHeadline = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Tampilkan deskripsi / lokasi", color = Color.White, fontSize = 12.sp)
                    Text("Tidak menghapus teks saat disembunyikan", color = Color(0xFF94A3B8), fontSize = 10.sp)
                }
                Switch(checked = showDescription, onCheckedChange = { showDescription = it })
            }
            OutlinedTextField(
                value = runningText, onValueChange = { runningText = it },
                label = { Text("Running text (kosong secara default)") },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Tampilkan tanggal dan jam", color = Color.White, fontSize = 12.sp)
                Switch(checked = showClock, onCheckedChange = { showClock = it })
            }

            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT <= 28 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                    ) {
                        storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        scope.launch(Dispatchers.IO) {
                            val result = createAndSaveBroadcastPng(
                                context, backgroundUri, selectedTemplate, headline, location, runningText, showClock, showHeadline, showDescription
                            )
                            withContext(Dispatchers.Main) {
                                status = result
                                Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF06B6D4), contentColor = Color(0xFF07101E))
            ) {
                Text("EKSPOR GRAFIS SIARAN (PNG)", fontWeight = FontWeight.Black)
            }
            Text(status, color = Color(0xFF67E8F9), fontSize = 11.sp)
            Text(
                "Catatan: kamera hanya untuk pratinjau. Tombol ekspor menghasilkan grafis PNG dengan foto latar yang dipilih; fitur ini belum menyiarkan video langsung ke platform.",
                color = Color(0xFF94A3B8), fontSize = 10.sp
            )
        }
    }
}

private fun createAndSaveBroadcastPng(
    context: Context,
    backgroundUri: Uri?,
    template: TvStudioTemplate,
    headline: String,
    location: String,
    runningText: String,
    showClock: Boolean,
    showHeadline: Boolean,
    showDescription: Boolean
): String {
    val width = 1280
    val height = 720
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.rgb(11, 22, 44))

    if (backgroundUri != null) {
        val source = context.contentResolver.openInputStream(backgroundUri)?.use { input ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(backgroundUri)?.use { it2 -> BitmapFactory.decodeStream(it2, null, bounds) }
            val sample = calculateSampleSize(bounds.outWidth, bounds.outHeight, width, height)
            BitmapFactory.decodeStream(input, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
        if (source != null) {
            val scale = maxOf(width.toFloat() / source.width, height.toFloat() / source.height)
            val drawWidth = source.width * scale
            val drawHeight = source.height * scale
            val dest = RectF((width - drawWidth) / 2f, (height - drawHeight) / 2f, (width + drawWidth) / 2f, (height + drawHeight) / 2f)
            canvas.drawBitmap(source, null, dest, Paint(Paint.ANTI_ALIAS_FLAG))
            source.recycle()
        }
    }

    val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(55, 0, 0, 0) }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), shade)

    val logo = androidx.core.content.ContextCompat.getDrawable(context, id.infokini.news.R.drawable.ic_infokini_logo)
    logo?.setBounds(width - 170, 24, width - 32, 110)
    logo?.draw(canvas)

    if (showClock) {
        val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 22f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(SimpleDateFormat("dd MMM yyyy · HH:mm WIB", Locale("id", "ID")).format(Date()), width - 30f, 145f, clockPaint)
    }

    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = template.accent }
    canvas.drawRect(42f, 470f, 360f, 516f, badgePaint)
    val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 24f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    canvas.drawText(template.badge, 58f, 501f, badgeTextPaint)

    val titleBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(238, 7, 15, 30) }
    canvas.drawRect(42f, 516f, 1238f, 618f, titleBg)
    val titlePaint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 38f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    if (showHeadline && headline.isNotBlank()) {
        val titleLayout = android.text.StaticLayout.Builder.obtain(headline, 0, headline.length, titlePaint, 1140)
            .setIncludePad(false)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(64f, 532f)
        titleLayout.draw(canvas)
        canvas.restore()
    }

    if (showDescription && location.isNotBlank()) {
        canvas.drawRect(42f, 618f, 1238f, 666f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
        canvas.drawText(location.take(90), 64f, 650f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(7, 15, 30)
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
    }
    if (runningText.isNotBlank()) {
        canvas.drawRect(0f, 682f, width.toFloat(), height.toFloat(), Paint().apply { color = android.graphics.Color.rgb(5, 13, 27) })
        canvas.drawText(runningText.take(105), 28f, 710f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
    }

    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "InfoKini_TV_Studio_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/InfoKini")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    return try {
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Tidak dapat membuat file PNG")
        context.contentResolver.openOutputStream(uri)?.use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) throw IllegalStateException("Gagal menulis PNG")
        } ?: throw IllegalStateException("Penyimpanan tidak dapat dibuka")
        if (Build.VERSION.SDK_INT >= 29) {
            context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        }
        "Grafis berhasil disimpan di Pictures/InfoKini."
    } catch (error: Exception) {
        "Ekspor gagal: ${error.message ?: "kesalahan penyimpanan"}"
    } finally {
        bitmap.recycle()
    }
}

private fun calculateSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
    var sample = 1
    if (height > reqHeight || width > reqWidth) {
        var halfHeight = height / 2
        var halfWidth = width / 2
        while (halfHeight / sample >= reqHeight && halfWidth / sample >= reqWidth) sample *= 2
    }
    return sample.coerceAtLeast(1)
}
