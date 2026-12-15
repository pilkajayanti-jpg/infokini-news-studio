# InfoKini Studio

**Aplikasi:** InfoKini Studio / InfoKini TV  
**Paket Android:** `id.infokini.news`  
**Kredit antarmuka:** Powered by Wandi Azis

InfoKini Studio adalah aplikasi produksi konten berita Android. Status pada dokumen ini membedakan kode yang sudah ada dari fitur yang belum selesai atau belum diuji di perangkat pengguna.

## Modul yang ada pada source

- Studio video dengan template grafis InfoKini, headline, teks berjalan, rasio 16:9/9:16/persegi, pemilihan klip, pemotongan klip, audio musik/narasi, filter, dan ekspor MP4 berbasis Media3 Transformer.
- Editor foto dengan pengaturan gambar, caption, watermark opsional, serta ekspor gambar.
- Studio TV dengan pratinjau kamera atau latar foto dan overlay berita. Modul ini **belum merupakan siaran langsung RTMP**.
- Modul AI Redaktur Android yang terhubung ke backend Node.js/Gemini melalui HTTPS. Backend harus dideploy dan `GEMINI_API_KEY` harus dipasang sebagai secret server sebelum fungsi AI dapat dipakai.
- Text-to-Speech Android dan pengiriman audio narasi ke editor video.
- Alur Reporter/Redaktur manual, pencarian judul melalui Google News RSS, serta grafis skor olahraga dengan input manual.

## Belum selesai atau belum terbukti berfungsi

- Siaran langsung RTMP dari kamera dan audio ke YouTube, Facebook, dan TikTok.
- Timeline editor multi-track lengkap, transisi antarklip, subtitle otomatis, dan pengalaman penyuntingan setara CapCut.
- Presenter virtual dengan animasi dan sinkronisasi gerak bibir.
- Data skor olahraga langsung dari penyedia resmi.
- Pemantauan tren/berita viral lintas platform secara otomatis.
- Akun pengguna, sinkronisasi cloud, monetisasi iklan, dan marketplace.
- Pengujian menyeluruh seluruh fungsi pada HP Android 9 dan perangkat lain yang menjadi sasaran.

Jangan menganggap sebuah modul selesai hanya karena kelas atau layar UI-nya ada. Setiap fitur perlu diuji dari input sampai hasil akhirnya pada perangkat nyata.

## AI backend

Lihat [backend/README.md](backend/README.md) untuk cara menjalankan dan men-deploy server AI. API key tidak boleh dimasukkan ke source Android, APK, atau Git.

## Build Android

Workflow: [Build InfoKini Android APK](.github/workflows/android-apk.yml).

Workflow yang sukses membuktikan proses build dan pemeriksaan yang tercantum di workflow berhasil pada commit tersebut. Itu bukan bukti bahwa seluruh fitur aplikasi telah lulus uji fungsional. Artifact APK juga memiliki masa simpan; jalankan workflow baru untuk menghasilkan APK baru jika artifact lama sudah kedaluwarsa.

## Pemeriksaan sebelum rilis

1. Pastikan perubahan sudah masuk ke branch `main`.
2. Jalankan unit test dan build APK.
3. Instal APK pada Android 9 dan perangkat sasaran lain.
4. Uji editor foto, ekspor foto, pemilihan klip, pemotongan, audio, ekspor MP4, TTS, AI backend, dan pratinjau Studio TV.
5. Uji streaming RTMP secara terpisah setelah implementasinya tersedia.
6. Periksa izin Android, privasi, dependensi, dan lisensi semua media.
7. Terbitkan GitHub Release hanya setelah seluruh kriteria rilis terpenuhi.

Repository: https://github.com/pilkajayanti-jpg/infokini-news-studio
