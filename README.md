<div align="center">

# 📄 UbahFile — Konverter Dokumen & Gambar Offline

**Aplikasi Android *native* (Kotlin & Jetpack Compose) untuk mengonversi file PDF, DOCX (Word), JPG, PNG, WEBP, dan TXT secara cepat, aman, dan 100% offline — lengkap dengan Share Popup instan langsung dari menu *Bagikan* Android.**

[![Android APK](https://img.shields.io/badge/Android-APK%20v1.0.0-4F46E5?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Mannnn2121/ubahfile-android/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-JVM%2017-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Offline First](https://img.shields.io/badge/100%25-Offline-10B981?style=for-the-badge)](#-fitur-utama)

[📥 **Download APK Terbaru**](https://github.com/Mannnn2121/ubahfile-android/releases/latest) · [🔄 Format Didukung](#-format-yang-didukung) · [⚙️ Pengaturan & Mode](#️-pengaturan--mode-konversi) · [🛠️ Build Mandiri](#️-cara-build)

</div>

---

## ✨ Fitur Utama

- **100% Offline & Privat**: Seluruh proses konversi berjalan langsung di perangkat menggunakan `PDFBox-Android` dan *Android Graphics API* tanpa mengunggah file ke server mana pun.
- **Share Popup Instan (`SharePopupActivity`)**: Bagikan (*Share*) 1 atau banyak file dari WhatsApp, Galeri, atau File Manager langsung ke **UbahFile** (`ACTION_SEND` & `ACTION_SEND_MULTIPLE`) — popup konversi langsung muncul di atas layar.
- **Deteksi Format Cerdas 3 Tahap (`FileFormat.detect`)**: Mengenali jenis file secara akurat berdasarkan:
  1. Ekstensi nama file (`pdf`, `docx`, `jpg/jpeg/jfif`, `png`, `webp`, `txt/md/csv/log`).
  2. *MIME type* dari sistem Android.
  3. **Magic Bytes Biner** (termasuk `%PDF-`, header JPEG/PNG/WEBP, pemeriksaan isi ZIP `word/document.xml` untuk DOCX, serta heuristik teks UTF-8).
- **Antarmuka Modern Material 3**: Dibangun dengan Jetpack Compose yang ringan, bersih, dan responsif dengan indikator progres *real-time*.

---

## 🔄 Format yang Didukung

| Format | Ekstensi | Keterangan |
| --- | --- | --- |
| **PDF** | `.pdf` | Dokumen rapi siap cetak / bagikan (standar A4) |
| **Word** | `.docx` | Dokumen teks & gambar yang bisa diedit ulang (`DocxCodec`) |
| **JPG** | `.jpg` / `.jpeg` | Gambar umum berukuran ringkas |
| **PNG** | `.png` | Gambar tajam (*lossless*) |
| **WEBP** | `.webp` | Gambar modern yang sangat ringan |
| **Teks** | `.txt` | Ekstraksi tulisan polos dari dokumen |

---

## ⚙️ Pengaturan & Mode Konversi

Diatur langsung di antarmuka aplikasi dan mesin konversi (`FileConverterEngine.kt`):

| Pengaturan / Parameter | Nilai / Pilihan | Penjelasan |
| --- | --- | --- |
| **Mode Multi-File** | **`MERGE`** *(Gabung)* / **`SEPARATE`** *(Terpisah)* | Gabungkan beberapa gambar atau dokumen menjadi **1 file hasil**, atau konversi **satu per satu** secara terpisah. |
| **Ukuran Halaman PDF** | A4 (`595 × 842 pt`) | Standar kertas internasional agar hasil PDF proporsional saat dicetak. |
| **Resolusi Maksimal Gambar** | `2048 px` (`1200 px` dalam DOCX) | Menjaga ketajaman sekaligus mencegah penggunaan memori berlebih. |
| **Resolusi Render PDF → Gambar** | Lebar `1240 px` | Menghasilkan teks dan grafik yang tajam saat merender halaman PDF ke JPG/PNG/WEBP. |
| **Batas Tinggi Gabung Gambar** | `10.000 px` | Melindungi aplikasi dari kehabisan memori saat menggabungkan banyak gambar sekaligus. |
| **Auto-Rotasi EXIF** | Aktif (`androidx.exifinterface`) | Memastikan orientasi foto dari kamera ponsel tidak miring/terbalik saat dikonversi. |
| **Penyimpanan & Berbagi** | Folder `Downloads` & `FileProvider` | Hasil konversi dapat langsung disimpan ke folder **Downloads** atau dibagikan kembali ke aplikasi lain. |

### Konfigurasi SDK Android
- **Package Name**: `com.ubahfile.app`
- **Minimum SDK**: `24` (Android 7.0 Nougat ke atas)
- **Compile & Target SDK**: `35` (Android 15)
- **Java / Kotlin Target**: `JVM 17`

---

## 📂 Struktur Proyek

```text
ubahfile-android/
├── app/src/main/
│   ├── java/com/ubahfile/app/
│   │   ├── converter/     # FileConverterEngine & DocxCodec
│   │   ├── model/         # FileFormat (magic bytes), MultiFileMode, UI state
│   │   ├── storage/       # FileStorageHelper (Downloads & cache)
│   │   ├── ui/            # MainScreen, SharePopupScreen, Components, Theme
│   │   ├── viewmodel/     # ConverterViewModel
│   │   ├── MainActivity.kt
│   │   └── SharePopupActivity.kt
│   ├── res/               # Ikon, strings, themes, FileProvider paths
│   └── AndroidManifest.xml
├── app/src/test/          # Unit test (DocxCodecAndFormatTest)
├── app/build.gradle.kts
├── build.gradle.kts
└── settings.gradle.kts
```

---

## 🛠️ Cara Build

```bash
# Jalankan unit test
./gradlew testDebugUnitTest

# Build APK Debug
./gradlew assembleDebug
```

Hasil APK akan tersedia di: `app/build/outputs/apk/debug/app-debug.apk`.

---

## 📥 Download APK

Unduh APK Android siap pasang (**`UbahFile-v1.0.0.apk`**) di halaman [**GitHub Releases**](https://github.com/Mannnn2121/ubahfile-android/releases/latest).
