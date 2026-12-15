# InfoKini AI Backend

Backend Node.js untuk modul AI Redaktur pada aplikasi Android. Implementasi saat ini menggunakan **Google Gemini API** melalui paket `@google/genai` dan Google Search grounding. Ini bukan Cloudflare Worker dan bukan OpenAI Responses API.

API key hanya boleh disimpan sebagai environment secret di server. Jangan memasukkan `GEMINI_API_KEY` ke APK, source Android, atau Git.

## Persyaratan

- Node.js 20 atau lebih baru.
- API key Gemini yang aktif dan akses API yang sesuai.
- Hosting Node.js yang menyediakan URL HTTPS publik. Pilih penyedia hosting sesuai ketersediaan dan biaya akun Anda.

## Menjalankan secara lokal

Dari folder `backend`:

```bash
npm install
```

Atur environment variable `GEMINI_API_KEY` dan opsional `PORT` (default `3000`), lalu jalankan:

```bash
npm start
```

Pemeriksaan tipe:

```bash
npm run check
```

## Deploy

1. Buat layanan aplikasi Node.js dari folder `backend` pada penyedia hosting yang mendukung Node.js 20+.
2. Gunakan perintah instalasi `npm install` dan perintah start `npm start`.
3. Tambahkan `GEMINI_API_KEY` sebagai secret/environment variable pada dashboard hosting. Jangan menaruh nilainya di repository.
4. Atur port sesuai environment variable `PORT` yang diberikan penyedia hosting.
5. Aktifkan HTTPS pada domain publik layanan.
6. Uji endpoint `GET /health`. Respons `configured` harus bernilai `true`.
7. Di aplikasi, buka AI Redaktur, masukkan URL HTTPS backend tersebut, lalu uji setiap jenis tugas.

## Endpoint

Semua endpoint berikut menerima JSON:

- `POST /api/news/draft`
- `POST /api/news/discover`
- `POST /api/news/fact-check`

Contoh request:

```json
{
  "taskType": "ARTICLE",
  "query": "Fakta, catatan wawancara, dan informasi awal yang sudah dikumpulkan redaksi",
  "regionScope": "Bogor, Jawa Barat"
}
```

Nilai `taskType` yang didukung: `HEADLINE`, `ARTICLE`, `PRESENTER_SCRIPT`, `TOPIC_SEARCH`, dan `FACT_CHECK`.

Respons memuat `headline`, `bodyText`, `presenterCue`, `factCheckVerdict`, `sources`, dan `disclaimer`.

## Keamanan dan batasan editorial

- Tambahkan rate limiting di reverse proxy/hosting sebelum membuka layanan ke publik. Implementasi server saat ini belum memiliki rate limiter bawaan atau autentikasi pengguna.
- Batasi akses dan pantau pemakaian API agar biaya tidak membengkak.
- Endpoint health hanya menunjukkan apakah server memiliki konfigurasi API key; itu bukan tes menyeluruh terhadap kuota atau ketersediaan Gemini.
- Google Search grounding menyediakan rujukan yang ditemukan model, tetapi bukan bukti bahwa semua klaim benar atau bahwa sumber saling independen.
- AI hanya menghasilkan draf. Redaktur wajib membuka sumber asli, memeriksa tanggal/konteks, meminta konfirmasi bila diperlukan, dan menyetujui materi sebelum publikasi.
- Jangan memasukkan data pribadi sensitif atau informasi rahasia ke dalam prompt berita.
