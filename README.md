# UbahFile — Offline Android File Converter

![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-4F46E5?style=flat)
![Kotlin](https://img.shields.io/badge/Kotlin-JVM%2017-7F52FF?style=flat)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat)
![Release](https://img.shields.io/badge/APK-v1.0.0-16A34A?style=flat)

**UbahFile** *(Indonesian: "Convert File")* is a native Android app that converts documents and images 100% offline. Files never leave your phone—everything runs locally with `PDFBox-Android` and Android's built-in graphics APIs. You can also trigger conversions straight from the Android Share sheet.

> [!TIP]
> **Download Android APK:** Get `UbahFile-v1.0.0.apk` (24.48 MB) from the [latest GitHub Release](https://github.com/Mannnn2121/ubahfile-android/releases/latest).

## Supported Formats

| Format | Extensions | Notes |
| --- | --- | --- |
| PDF | `.pdf` | Formatted A4 document ready to print or share |
| Word | `.docx` | Editable text and images built via `DocxCodec` |
| JPG | `.jpg`, `.jpeg`, `.jfif` | Compact compressed images |
| PNG | `.png` | Lossless images |
| WEBP | `.webp` | Lightweight modern images |
| Plain Text | `.txt`, `.md`, `.csv`, `.log` | Extracted text from documents |

## Key Features

- **Share Popup (`SharePopupActivity`)**: Share one or multiple files from WhatsApp, Gallery, or any file manager to UbahFile (`ACTION_SEND` and `ACTION_SEND_MULTIPLE`) to convert immediately in a popup sheet.
- **3-layer format detection (`FileFormat.detect`)**: Checks file extension first, then Android MIME type, and finally binary magic bytes (`%PDF-`, JPEG/PNG/WEBP headers, ZIP `word/document.xml` inspection for DOCX, and a UTF-8 text heuristic).
- **Direct save and re-share**: Writes results to the `Downloads` folder and supports sharing output files via `FileProvider`.
- **Material 3 Compose UI**: Clean screens with live conversion progress.

## Conversion Modes and Defaults

Configured in the UI and `FileConverterEngine.kt`:

| Option / Default | Value | Details |
| --- | --- | --- |
| Multi-file mode | `MERGE` / `SEPARATE` | Merge multiple files into one output, or convert each file individually. |
| PDF page size | A4 (`595 × 842 pt`) | Standard print dimensions. |
| Max image dimension | `2048 px` (`1200 px` inside DOCX) | Keeps output sharp while avoiding excessive memory usage. |
| PDF-to-image render width | `1240 px` | Clear text rendering when exporting PDF pages as JPG/PNG/WEBP. |
| Merged image height cap | `10,000 px` | Prevents out-of-memory crashes when stacking many images. |
| EXIF orientation | Auto-corrected | Uses `androidx.exifinterface` so camera photos stay upright. |
| Android SDK | `minSdk 24` / `targetSdk 35` | Package `com.ubahfile.app`, compiled with JVM 17. |

<details>
<summary><strong>Project Structure</strong></summary>

```text
ubahfile-android/
├── app/src/main/
│   ├── java/com/ubahfile/app/
│   │   ├── converter/     # FileConverterEngine and DocxCodec
│   │   ├── model/         # FileFormat (magic bytes), MultiFileMode, UI state
│   │   ├── storage/       # FileStorageHelper (Downloads and cache)
│   │   ├── ui/            # MainScreen, SharePopupScreen, components, theme
│   │   ├── viewmodel/     # ConverterViewModel
│   │   ├── MainActivity.kt
│   │   └── SharePopupActivity.kt
│   ├── res/               # Launcher icons, strings, themes, FileProvider paths
│   └── AndroidManifest.xml
├── app/src/test/          # Unit tests (DocxCodecAndFormatTest)
├── app/build.gradle.kts
├── build.gradle.kts
└── settings.gradle.kts
```

</details>

<details>
<summary><strong>Build from Source</strong></summary>

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

</details>
