package id.infokini.news.v2

import android.content.Intent
import android.net.Uri
import android.util.Xml
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal data class EditorialSource(
    val title: String,
    val publisher: String,
    val url: String,
    val publishedAt: String
)

internal fun isTraceableNewsUrl(value: String): Boolean {
    return try {
        val uri = Uri.parse(value.trim())
        (uri.scheme == "https" || uri.scheme == "http") && !uri.host.isNullOrBlank()
    } catch (_: Exception) {
        false
    }
}

internal fun parseEditorialRss(input: java.io.InputStream): List<EditorialSource> {
    val parser = Xml.newPullParser()
    parser.setInput(input, null)
    val result = mutableListOf<EditorialSource>()
    var event = parser.eventType
    var inItem = false
    var tag = ""
    var title = ""
    var publisher = ""
    var link = ""
    var publishedAt = ""
    while (event != XmlPullParser.END_DOCUMENT && result.size < 20) {
        when (event) {
            XmlPullParser.START_TAG -> {
                tag = parser.name
                if (tag == "item") {
                    inItem = true
                    title = ""; publisher = ""; link = ""; publishedAt = ""
                }
            }
            XmlPullParser.TEXT -> if (inItem) {
                when (tag) {
                    "title" -> title += parser.text
                    "link" -> link += parser.text
                    "pubDate" -> publishedAt += parser.text
                    "source" -> publisher += parser.text
                }
            }
            XmlPullParser.END_TAG -> {
                if (parser.name == "item") {
                    if (title.isNotBlank() && isTraceableNewsUrl(link)) {
                        result.add(EditorialSource(title.trim(), publisher.trim(), link.trim(), publishedAt.trim()))
                    }
                    inItem = false
                }
                tag = ""
            }
        }
        event = parser.next()
    }
    return result
}

private suspend fun searchGoogleNewsRss(query: String): List<EditorialSource> = withContext(Dispatchers.IO) {
    val encoded = URLEncoder.encode(query.trim(), "UTF-8")
    val endpoint = URL("https://news.google.com/rss/search?q=$encoded&hl=id&gl=ID&ceid=ID:id")
    val connection = (endpoint.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10000
        readTimeout = 12000
        setRequestProperty("User-Agent", "InfoKiniNewsStudio/2.1 (Android)")
        setRequestProperty("Accept", "application/rss+xml, application/xml, text/xml")
    }
    try {
        if (connection.responseCode !in 200..299) {
            throw IllegalStateException("Penyedia pencarian mengembalikan HTTP ${connection.responseCode}.")
        }
        connection.inputStream.use { parseEditorialRss(it) }
    } finally {
        connection.disconnect()
    }
}

@Composable
internal fun EditorialSourceScreen() {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("infokini_editorial_v2", 0) }
    val scope = rememberCoroutineScope()
    var topic by remember { mutableStateOf(prefs.getString("topic", "").orEmpty()) }
    var facts by remember { mutableStateOf(prefs.getString("draft", "").orEmpty()) }
    var sources by remember { mutableStateOf<List<EditorialSource>>(emptyList()) }
    var selectedUrls by remember { mutableStateOf(prefs.getString("source_urls", "").orEmpty()) }
    var status by remember { mutableStateOf("Pencarian berita memakai RSS publik. Hasil adalah petunjuk penelusuran, bukan bukti kebenaran atau viralitas.") }
    var loading by remember { mutableStateOf(false) }
    var backendUrl by remember { mutableStateOf(prefs.getString("ai_backend_url", "").orEmpty()) }
    var aiLoading by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AI REDAKTUR • RISET SUMBER", color = Color(0xFF27C5E8), fontWeight = FontWeight.Black, fontSize = 19.sp)
        Text("Cari berita dari RSS, periksa sumber asli, lalu susun draf. AI dapat dihubungkan melalui backend HTTPS milik redaksi.", color = Color(0xFF9FB3C9), fontSize = 11.sp)
        OutlinedTextField(value = topic, onValueChange = { topic = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Topik / kata kunci berita") }, singleLine = true)
        Button(
            onClick = {
                if (topic.isBlank()) {
                    status = "Masukkan topik pencarian terlebih dahulu."
                } else {
                    loading = true
                    status = "Mengambil RSS berita berbahasa Indonesia…"
                    scope.launch {
                        try {
                            sources = searchGoogleNewsRss(topic)
                            status = if (sources.isEmpty()) "Belum ada hasil RSS untuk topik ini." else "${sources.size} hasil ditemukan. Buka setiap sumber untuk memeriksa isi dan tanggalnya."
                        } catch (error: Exception) {
                            status = "Pencarian gagal: ${error.message ?: "periksa koneksi internet"}"
                        } finally {
                            loading = false
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !loading
        ) { Text(if (loading) "Mencari…" else "Cari berita dan sumber") }
        Text(status, color = Color(0xFFFFC857), fontSize = 10.sp)
        if (sources.isNotEmpty()) {
            Text("HASIL SUMBER • ${sources.size}", color = Color(0xFF27C5E8), fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sources.forEach { source ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF10243D))) {
                        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(source.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(listOf(source.publisher, source.publishedAt).filter { it.isNotBlank() }.joinToString(" • "), color = Color(0xFF9FB3C9), fontSize = 10.sp)
                            Text(source.url, color = Color(0xFF27C5E8), fontSize = 9.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url))) }
                                    catch (_: Exception) { status = "Tidak ada aplikasi untuk membuka tautan." }
                                }) { Text("Buka sumber") }
                                OutlinedButton(onClick = {
                                    val line = "${source.title}\\nPenerbit: ${source.publisher}\\nTanggal: ${source.publishedAt}\\nURL: ${source.url}"
                                    selectedUrls = (selectedUrls.lines().filter { it.isNotBlank() } + source.url).distinct().joinToString("\\n")
                                    facts = (facts.trim() + "\\n\\nRUJUKAN: " + line).trim()
                                    status = "Sumber ditambahkan ke catatan redaksi. Baca dan verifikasi isi aslinya."
                                }) { Text("Tambahkan ke catatan") }
                            }
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.height(4.dp))
        }
        OutlinedTextField(value = selectedUrls, onValueChange = { selectedUrls = it }, modifier = Modifier.fillMaxWidth().height(88.dp), label = { Text("URL sumber asli (maksimal 2, satu per baris)") })
        OutlinedTextField(value = facts, onValueChange = { facts = it }, modifier = Modifier.fillMaxWidth().height(150.dp), label = { Text("Catatan fakta / draf redaksi") })
        OutlinedTextField(
            value = backendUrl,
            onValueChange = { backendUrl = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Alamat backend AI InfoKini (HTTPS)") },
            placeholder = { Text("https://nama-worker.workers.dev") },
            singleLine = true
        )
        Button(
            onClick = {
                val sourceList = selectedUrls.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct()
                if (sourceList.size > 2) {
                    status = "Masukkan maksimal dua URL sumber, satu URL per baris."
                } else {
                    aiLoading = true
                    status = "Meminta AI menyusun draf dari catatan redaksi…"
                    scope.launch {
                        try {
                            val draft = requestEditorialAiDraft(backendUrl, topic, facts, sourceList)
                            val assembled = buildString {
                                append("JUDUL DRAF: ").append(draft.headline).append("\\n")
                                append("RUNNING TEXT: ").append(draft.ticker).append("\\n\\n")
                                append("NASKAH VIDEO:\\n").append(draft.script)
                                if (draft.verificationNotes.isNotBlank()) {
                                    append("\\n\\nCATATAN VERIFIKASI AI:\\n").append(draft.verificationNotes)
                                }
                                append("\\n\\nSTATUS: DRAF AI — BELUM DISETUJUI")
                            }
                            facts = assembled
                            prefs.edit().putString("ai_backend_url", backendUrl).apply()
                            status = "Draf AI diterima dan dimasukkan ke catatan. Periksa fakta dan sumber; AI tidak menyetujui atau menerbitkan berita."
                        } catch (error: Exception) {
                            status = "Pembuatan draf gagal: ${error.message ?: "periksa alamat backend dan koneksi"}"
                        } finally {
                            aiLoading = false
                        }
                    }
                }
            },
            enabled = !aiLoading && topic.isNotBlank() && facts.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (aiLoading) "Menyusun draf…" else "Susun draf naskah dengan AI") }
        OutlinedButton(onClick = {
            prefs.edit().putString("topic", topic).putString("draft", facts)
                .putString("source_urls", selectedUrls).putString("source_url", selectedUrls.lines().firstOrNull().orEmpty())
                .putString("ai_backend_url", backendUrl)
                .putString("status", "DRAF — BELUM DISETUJUI").apply()
            status = "Catatan redaksi dan URL sumber tersimpan di perangkat. Belum disetujui atau diterbitkan."
        }, modifier = Modifier.fillMaxWidth()) { Text("Simpan catatan redaksi") }
        Text("Penting: AI hanya menyusun draf dari fakta yang Anda masukkan. Backend AI harus dipasang dan dikonfigurasi sendiri, termasuk API key dan model yang valid; penggunaan API dapat berbiaya. Periksa artikel asli, tanggal, konteks, dan konfirmasi independen sebelum menayangkan berita.", color = Color(0xFF9FB3C9), fontSize = 10.sp)
    }
}
