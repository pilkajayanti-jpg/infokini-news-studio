package id.infokini.news.data.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.database.Cursor
import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.provider.OpenableColumns
import java.io.File
import java.io.FileInputStream

class MediaExportManager(private val context: Context) {
    fun getVideoDurationMs(uri: Uri): Long = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            retriever.release()
        }
    }.getOrDefault(0L)

    fun getDisplayName(uri: Uri): String {
        var name: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) name = cursor.getString(index)
                }
            }
        }
        return name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Media InfoKini"
    }

    fun isResolutionSupported(resolution: id.infokini.news.data.model.VideoResolution): Boolean {
        if (resolution != id.infokini.news.data.model.VideoResolution.FHD_1080P) return true
        return runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                .filter { it.isEncoder && it.supportedTypes.any { type -> type.equals("video/avc", true) } }
                .any { info ->
                    val caps = info.getCapabilitiesForType("video/avc").videoCapabilities
                    caps.areSizeAndRateSupported(1920, 1080, 24.0)
                }
        }.getOrDefault(false)
    }

    fun saveVideoFileToGallery(source: File): Result<Uri> = runCatching {
        require(source.exists() && source.length() > 0L) { "Berkas video kosong atau tidak ditemukan." }
        if (Build.VERSION.SDK_INT < 29) {
            check(context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                "Izin penyimpanan belum diberikan."
            }
            val movies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val directory = File(movies, "InfoKiniStudio")
            if (!directory.exists() && !directory.mkdirs()) error("Folder Movies/InfoKiniStudio tidak dapat dibuat.")
            val fileName = "InfoKini_Video_${System.currentTimeMillis()}.mp4"
            val target = File(directory, fileName)
            // Copy to a hidden temporary file first so an interrupted save never
            // leaves a truncated MP4 visible in the user's Movies folder.
            val temporary = File(directory, ".$fileName.pending")
            try {
                source.copyTo(temporary, overwrite = true)
                check(temporary.length() == source.length() && temporary.length() > 0L) {
                    "Salinan video tidak lengkap."
                }
                check(temporary.renameTo(target)) {
                    "Video selesai disalin tetapi tidak dapat dipindahkan ke folder tujuan."
                }
            } finally {
                if (temporary.exists()) temporary.delete()
            }
            MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf("video/mp4"), null)
            Uri.fromFile(target)
        } else {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "InfoKini_Video_${System.currentTimeMillis()}.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/InfoKiniStudio")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Tidak dapat membuat file video.")
            try {
                var copiedBytes = 0L
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    source.inputStream().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            copiedBytes += count
                        }
                        output.flush()
                    }
                } ?: error("Penyimpanan video tidak dapat dibuka.")
                check(copiedBytes == source.length() && copiedBytes > 0L) {
                    "Salinan video tidak lengkap. Coba simpan kembali."
                }
                val published = context.contentResolver.update(uri, ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }, null, null)
                check(published > 0) { "Video tersimpan tetapi gagal ditampilkan di Galeri." }
                uri
            } catch (error: Exception) {
                context.contentResolver.delete(uri, null, null)
                throw error
            }
        }
    }
    fun createTempFile(prefix: String, suffix: String): File =
        File.createTempFile(prefix, suffix, context.cacheDir)

    fun saveAudioFileToMusic(source: File): Result<Uri> = runCatching {
        require(source.exists() && source.length() > 0L) { "Berkas audio kosong atau tidak ditemukan." }
        if (Build.VERSION.SDK_INT < 29) {
            val directory = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "InfoKiniStudio")
            if (!directory.exists() && !directory.mkdirs()) error("Folder audio tidak dapat dibuat.")
            val target = File(directory, "InfoKini_Narasi_${System.currentTimeMillis()}.wav")
            source.copyTo(target, overwrite = true)
            Uri.fromFile(target)
        } else {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "InfoKini_Narasi_${System.currentTimeMillis()}.wav")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/InfoKiniStudio")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Tidak dapat membuat file audio.")
            try {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    FileInputStream(source).use { input -> input.copyTo(output) }
                } ?: error("Penyimpanan audio tidak dapat dibuka.")
                context.contentResolver.update(uri, ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }, null, null)
                uri
            } catch (error: Exception) {
                context.contentResolver.delete(uri, null, null)
                throw error
            }
        }
    }
}
