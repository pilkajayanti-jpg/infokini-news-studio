package id.infokini.news.data.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream

class MediaExportManager(private val context: Context) {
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
