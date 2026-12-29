package com.ubahfile.app.storage

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.ubahfile.app.model.ConvertedFileItem
import com.ubahfile.app.model.FileFormat
import com.ubahfile.app.model.InputFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object FileStorageHelper {

    fun extractSharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val collected = LinkedHashSet<Uri>()

        when (intent.action) {
            Intent.ACTION_SEND -> {
                val streamUri = getParcelableUri(intent, Intent.EXTRA_STREAM)
                if (streamUri != null) collected.add(streamUri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val streamUris = getParcelableUriList(intent, Intent.EXTRA_STREAM)
                collected.addAll(streamUris)
            }
        }

        val clip = intent.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i)?.uri?.let { collected.add(it) }
            }
        }

        return collected.toList()
    }

    @Suppress("DEPRECATION")
    private fun getParcelableUri(intent: Intent, key: String): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(key, Uri::class.java)
        } else {
            intent.getParcelableExtra(key)
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableUriList(intent: Intent, key: String): List<Uri> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(key, Uri::class.java).orEmpty()
        } else {
            intent.getParcelableArrayListExtra<Uri>(key).orEmpty()
        }
    }

    suspend fun importUris(context: Context, uris: List<Uri>): List<InputFileItem> =
        withContext(Dispatchers.IO) {
            val sessionDir = File(context.cacheDir, "incoming/${System.currentTimeMillis()}")
            sessionDir.mkdirs()

            val items = mutableListOf<InputFileItem>()
            uris.forEachIndexed { idx, uri ->
                val displayName = resolveDisplayName(context, uri, idx + 1)
                val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                val safeFileName = sanitizeFileName(displayName)
                val localFile = uniqueLocalFile(sessionDir, "${idx + 1}_$safeFileName")

                val copied = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(localFile).use { output ->
                            input.copyTo(output)
                        }
                    } != null
                }.getOrDefault(false)

                if (copied && localFile.exists() && localFile.length() > 0L) {
                    val detected = FileFormat.detect(displayName, mimeType, localFile)
                    items.add(
                        InputFileItem(
                            id = UUID.randomUUID().toString(),
                            name = displayName,
                            localFile = localFile,
                            sizeBytes = localFile.length(),
                            detectedFormat = detected,
                            selected = detected != null
                        )
                    )
                }
            }
            items
        }

    private fun resolveDisplayName(context: Context, uri: Uri, fallbackIndex: Int): String {
        val queried = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
        if (!queried.isNullOrBlank()) return queried
        val lastSeg = uri.lastPathSegment?.substringAfterLast('/')
        if (!lastSeg.isNullOrBlank()) return lastSeg
        return "file_$fallbackIndex"
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "file" }.take(80)
    }

    private fun uniqueLocalFile(dir: File, name: String): File {
        var f = File(dir, name)
        var i = 1
        while (f.exists()) {
            i++
            val base = name.substringBeforeLast('.', name)
            val ext = name.substringAfterLast('.', "")
            f = if (ext.isNotEmpty() && name.contains('.')) {
                File(dir, "${base}_$i.$ext")
            } else {
                File(dir, "${base}_$i")
            }
        }
        return f
    }

    suspend fun saveToDownloads(context: Context, item: ConvertedFileItem): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, item.name)
                        put(MediaStore.Downloads.MIME_TYPE, item.format.mimeType)
                        put(
                            MediaStore.Downloads.RELATIVE_PATH,
                            "${Environment.DIRECTORY_DOWNLOADS}/UbahFile"
                        )
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: return@runCatching false
                    resolver.openOutputStream(uri)?.use { out ->
                        item.file.inputStream().use { input -> input.copyTo(out) }
                    } ?: return@runCatching false
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    true
                } else {
                    @Suppress("DEPRECATION")
                    val downloadsDir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        "UbahFile"
                    ).apply { mkdirs() }
                    val dest = uniqueLocalFile(downloadsDir, item.name)
                    item.file.copyTo(dest, overwrite = true)
                    true
                }
            }.getOrDefault(false)
        }

    fun createShareIntent(context: Context, items: List<ConvertedFileItem>): Intent {
        val authority = "${context.packageName}.fileprovider"
        val uris = items.map { FileProvider.getUriForFile(context, authority, it.file) }

        val shareIntent = if (items.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().format.mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
                clipData = ClipData.newUri(context.contentResolver, items.first().name, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val commonMime = if (items.map { it.format.mimeType }.distinct().size == 1) {
                items.first().format.mimeType
            } else {
                "*/*"
            }
            val clip = ClipData.newUri(context.contentResolver, items.first().name, uris.first())
            uris.drop(1).forEachIndexed { idx, uri ->
                clip.addItem(ClipData.Item(uri))
            }
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = commonMime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        return Intent.createChooser(shareIntent, "Bagikan file hasil")
    }

    fun createOpenIntent(context: Context, item: ConvertedFileItem): Intent {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, item.file)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, item.format.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
