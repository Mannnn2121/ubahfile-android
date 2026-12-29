package com.ubahfile.app.model

import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

enum class FileFormat(
    val extension: String,
    val mimeType: String,
    val label: String,
    val shortDesc: String
) {
    PDF("pdf", "application/pdf", "PDF", "Dokumen rapi"),
    DOCX(
        "docx",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "Word",
        "Bisa diedit"
    ),
    JPG("jpg", "image/jpeg", "JPG", "Gambar umum"),
    PNG("png", "image/png", "PNG", "Gambar tajam"),
    WEBP("webp", "image/webp", "WEBP", "Gambar ringan"),
    TXT("txt", "text/plain", "Teks", "Tulisan polos");

    val isImage: Boolean
        get() = this == JPG || this == PNG || this == WEBP

    companion object {
        fun fromExtension(ext: String?): FileFormat? {
            return when (ext?.trim()?.lowercase(Locale.ROOT)?.removePrefix(".")) {
                "pdf" -> PDF
                "docx" -> DOCX
                "jpg", "jpeg", "jfif" -> JPG
                "png" -> PNG
                "webp" -> WEBP
                "txt", "md", "csv", "log", "text" -> TXT
                else -> null
            }
        }

        fun fromMimeType(mimeType: String?): FileFormat? {
            val clean = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT) ?: return null
            return when {
                clean == "application/pdf" -> PDF
                clean == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> DOCX
                clean == "image/jpeg" || clean == "image/jpg" -> JPG
                clean == "image/png" -> PNG
                clean == "image/webp" -> WEBP
                clean.startsWith("text/") -> TXT
                else -> null
            }
        }

        fun detect(fileName: String?, mimeType: String?, file: File?): FileFormat? {
            val ext = fileName?.substringAfterLast('.', missingDelimiterValue = "")
            fromExtension(ext)?.let { return it }
            fromMimeType(mimeType)?.let { return it }
            if (file != null && file.exists() && file.length() > 0) {
                detectFromMagicBytes(file)?.let { return it }
            }
            return null
        }

        internal fun detectFromMagicBytes(file: File): FileFormat? {
            return runCatching {
                val header = ByteArray(16)
                val read = file.inputStream().use { it.read(header) }
                if (read <= 0) return@runCatching null

                // PDF: %PDF-
                if (read >= 5 &&
                    header[0] == 0x25.toByte() &&
                    header[1] == 0x50.toByte() &&
                    header[2] == 0x44.toByte() &&
                    header[3] == 0x46.toByte() &&
                    header[4] == 0x2D.toByte()
                ) {
                    return@runCatching PDF
                }

                // JPEG: FF D8 FF
                if (read >= 3 &&
                    header[0] == 0xFF.toByte() &&
                    header[1] == 0xD8.toByte() &&
                    header[2] == 0xFF.toByte()
                ) {
                    return@runCatching JPG
                }

                // PNG: 89 50 4E 47 0D 0A 1A 0A
                if (read >= 8 &&
                    header[0] == 0x89.toByte() &&
                    header[1] == 0x50.toByte() &&
                    header[2] == 0x4E.toByte() &&
                    header[3] == 0x47.toByte() &&
                    header[4] == 0x0D.toByte() &&
                    header[5] == 0x0A.toByte() &&
                    header[6] == 0x1A.toByte() &&
                    header[7] == 0x0A.toByte()
                ) {
                    return@runCatching PNG
                }

                // WEBP: RIFF....WEBP
                if (read >= 12 &&
                    header[0] == 'R'.code.toByte() &&
                    header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() &&
                    header[3] == 'F'.code.toByte() &&
                    header[8] == 'W'.code.toByte() &&
                    header[9] == 'E'.code.toByte() &&
                    header[10] == 'B'.code.toByte() &&
                    header[11] == 'P'.code.toByte()
                ) {
                    return@runCatching WEBP
                }

                // DOCX (ZIP containing word/document.xml)
                if (read >= 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    (header[2] == 0x03.toByte() || header[2] == 0x05.toByte())
                ) {
                    val isDocx = runCatching {
                        ZipFile(file).use { zip ->
                            zip.getEntry("word/document.xml") != null
                        }
                    }.getOrDefault(false)
                    if (isDocx) return@runCatching DOCX
                }

                // Printable UTF-8 text heuristic
                val sampleSize = minOf(file.length(), 1024L).toInt()
                val sample = ByteArray(sampleSize)
                file.inputStream().use { it.read(sample) }
                if (looksLikeText(sample)) TXT else null
            }.getOrNull()
        }

        private fun looksLikeText(bytes: ByteArray): Boolean {
            if (bytes.isEmpty()) return false
            var suspicious = 0
            for (b in bytes) {
                val u = b.toInt() and 0xFF
                if (u == 0) return false
                val isControl = u < 0x20 && u != 0x09 && u != 0x0A && u != 0x0D
                if (isControl) suspicious++
            }
            return suspicious.toFloat() / bytes.size < 0.05f
        }
    }
}

enum class MultiFileMode {
    MERGE,
    SEPARATE
}

data class InputFileItem(
    val id: String,
    val name: String,
    val localFile: File,
    val sizeBytes: Long,
    val detectedFormat: FileFormat?,
    val selected: Boolean = true
) {
    val isSupported: Boolean
        get() = detectedFormat != null
}

data class ConvertedFileItem(
    val name: String,
    val file: File,
    val format: FileFormat,
    val sizeBytes: Long,
    val savedToDownloads: Boolean = false
)

sealed interface ConversionUiState {
    data object Empty : ConversionUiState
    data class LoadingInput(val message: String = "Membaca file...") : ConversionUiState
    data class Configure(
        val files: List<InputFileItem>,
        val targetFormat: FileFormat?,
        val multiFileMode: MultiFileMode,
        val availableFormats: List<FileFormat>,
        val notice: String? = null
    ) : ConversionUiState
    data class Converting(
        val progress: Float,
        val statusText: String
    ) : ConversionUiState
    data class Done(
        val results: List<ConvertedFileItem>,
        val sourceFormatSummary: String,
        val targetFormat: FileFormat,
        val wasMerged: Boolean,
        val saveMessage: String? = null
    ) : ConversionUiState
    data class Error(
        val message: String,
        val canRetryWithPrevious: Boolean = false
    ) : ConversionUiState
}

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}

fun baseFileNameWithoutExtension(name: String): String {
    val dot = name.lastIndexOf('.')
    val raw = if (dot > 0) name.substring(0, dot) else name
    return raw.ifBlank { "file" }
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .trim()
        .take(64)
}
