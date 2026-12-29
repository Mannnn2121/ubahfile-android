package com.ubahfile.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ubahfile.app.converter.FileConverterEngine
import com.ubahfile.app.model.ConversionUiState
import com.ubahfile.app.model.ConvertedFileItem
import com.ubahfile.app.model.FileFormat
import com.ubahfile.app.model.InputFileItem
import com.ubahfile.app.model.MultiFileMode
import com.ubahfile.app.storage.FileStorageHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class ConverterViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow<ConversionUiState>(ConversionUiState.Empty)
    val uiState: StateFlow<ConversionUiState> = _uiState.asStateFlow()

    private var lastConfig: ConversionUiState.Configure? = null

    fun loadUris(uris: List<Uri>, append: Boolean = false) {
        if (uris.isEmpty()) return
        val existingFiles = if (append) {
            (_uiState.value as? ConversionUiState.Configure)?.files.orEmpty()
        } else {
            emptyList()
        }

        _uiState.value = ConversionUiState.LoadingInput(
            if (uris.size == 1) "Membaca file..." else "Membaca ${uris.size} file..."
        )

        viewModelScope.launch {
            val imported = FileStorageHelper.importUris(getApplication(), uris)
            val combined = existingFiles + imported
            if (combined.isEmpty()) {
                _uiState.value = ConversionUiState.Error(
                    message = "File tidak dapat dibaca. Coba pilih file PDF, Word (.docx), gambar (JPG/PNG/WEBP), atau teks (.txt).",
                    canRetryWithPrevious = existingFiles.isNotEmpty()
                )
                return@launch
            }

            val unsupportedCount = combined.count { !it.isSupported }
            val notice = if (unsupportedCount > 0) {
                "$unsupportedCount file belum didukung dan dilewati otomatis."
            } else {
                null
            }

            val previousMode = lastConfig?.multiFileMode ?: MultiFileMode.MERGE
            applyConfigure(
                files = combined,
                preferredFormat = lastConfig?.targetFormat,
                mode = previousMode,
                notice = notice
            )
        }
    }

    private fun applyConfigure(
        files: List<InputFileItem>,
        preferredFormat: FileFormat?,
        mode: MultiFileMode,
        notice: String? = null
    ) {
        val selected = files.filter { it.selected && it.isSupported }
        val available = FileConverterEngine.availableTargetFormats(selected, mode)
        val target = when {
            preferredFormat != null && preferredFormat in available -> preferredFormat
            FileFormat.PDF in available -> FileFormat.PDF
            available.isNotEmpty() -> available.first()
            else -> null
        }
        val state = ConversionUiState.Configure(
            files = files,
            targetFormat = target,
            multiFileMode = mode,
            availableFormats = available,
            notice = notice
        )
        lastConfig = state
        _uiState.value = state
    }

    fun toggleFileSelection(fileId: String) {
        val current = _uiState.value as? ConversionUiState.Configure ?: return
        val updated = current.files.map { item ->
            if (item.id == fileId && item.isSupported) {
                item.copy(selected = !item.selected)
            } else {
                item
            }
        }
        applyConfigure(
            files = updated,
            preferredFormat = current.targetFormat,
            mode = current.multiFileMode,
            notice = current.notice
        )
    }

    fun toggleSelectAll() {
        val current = _uiState.value as? ConversionUiState.Configure ?: return
        val supported = current.files.filter { it.isSupported }
        if (supported.isEmpty()) return
        val allSelected = supported.all { it.selected }
        val updated = current.files.map { item ->
            if (item.isSupported) item.copy(selected = !allSelected) else item
        }
        applyConfigure(
            files = updated,
            preferredFormat = current.targetFormat,
            mode = current.multiFileMode,
            notice = current.notice
        )
    }

    fun removeFile(fileId: String) {
        val current = _uiState.value as? ConversionUiState.Configure ?: return
        val remaining = current.files.filterNot { it.id == fileId }
        if (remaining.isEmpty()) {
            reset()
        } else {
            applyConfigure(
                files = remaining,
                preferredFormat = current.targetFormat,
                mode = current.multiFileMode,
                notice = null
            )
        }
    }

    fun setMultiFileMode(mode: MultiFileMode) {
        val current = _uiState.value as? ConversionUiState.Configure ?: return
        applyConfigure(
            files = current.files,
            preferredFormat = current.targetFormat,
            mode = mode,
            notice = current.notice
        )
    }

    fun selectTargetFormat(format: FileFormat) {
        val current = _uiState.value as? ConversionUiState.Configure ?: return
        if (format !in current.availableFormats) return
        val updated = current.copy(targetFormat = format)
        lastConfig = updated
        _uiState.value = updated
    }

    fun startConversion() {
        val current = _uiState.value as? ConversionUiState.Configure ?: return
        val selectedFiles = current.files.filter { it.selected && it.isSupported }
        val target = current.targetFormat ?: return
        if (selectedFiles.isEmpty()) return

        lastConfig = current
        val merge = selectedFiles.size > 1 && current.multiFileMode == MultiFileMode.MERGE
        val sourceSummary = selectedFiles
            .mapNotNull { it.detectedFormat?.label }
            .distinct()
            .joinToString(", ")

        _uiState.value = ConversionUiState.Converting(0.08f, "Memulai perubahan format...")

        viewModelScope.launch {
            runCatching {
                val outDir = File(getApplication<Application>().cacheDir, "converted")
                FileConverterEngine.convert(
                    files = selectedFiles,
                    targetFormat = target,
                    mode = current.multiFileMode,
                    outputDir = outDir
                ) { progress, status ->
                    _uiState.value = ConversionUiState.Converting(
                        progress = progress.coerceIn(0.05f, 1f),
                        statusText = status
                    )
                }
            }.onSuccess { results ->
                _uiState.value = ConversionUiState.Done(
                    results = results,
                    sourceFormatSummary = sourceSummary,
                    targetFormat = target,
                    wasMerged = merge
                )
            }.onFailure { err ->
                _uiState.value = ConversionUiState.Error(
                    message = err.message?.takeIf { it.isNotBlank() }
                        ?: "Maaf, terjadi kendala saat mengubah file. Coba lagi.",
                    canRetryWithPrevious = true
                )
            }
        }
    }

    fun saveAllToDownloads() {
        val current = _uiState.value as? ConversionUiState.Done ?: return
        val pending = current.results.filter { !it.savedToDownloads }
        if (pending.isEmpty()) {
            _uiState.value = current.copy(
                saveMessage = "Semua file sudah tersimpan di folder Download/UbahFile."
            )
            return
        }

        viewModelScope.launch {
            var savedCount = 0
            val updated = current.results.map { item ->
                if (item.savedToDownloads) {
                    item
                } else {
                    val ok = FileStorageHelper.saveToDownloads(getApplication(), item)
                    if (ok) {
                        savedCount++
                        item.copy(savedToDownloads = true)
                    } else {
                        item
                    }
                }
            }
            val msg = when {
                savedCount == pending.size && savedCount == 1 ->
                    "Berhasil disimpan ke folder Download/UbahFile."
                savedCount == pending.size ->
                    "$savedCount file berhasil disimpan ke Download/UbahFile."
                savedCount > 0 ->
                    "$savedCount dari ${pending.size} file tersimpan ke Download/UbahFile."
                else ->
                    "Gagal menyimpan file ke penyimpanan HP."
            }
            _uiState.value = current.copy(results = updated, saveMessage = msg)
        }
    }

    fun saveSingleToDownloads(item: ConvertedFileItem) {
        val current = _uiState.value as? ConversionUiState.Done ?: return
        if (item.savedToDownloads) return
        viewModelScope.launch {
            val ok = FileStorageHelper.saveToDownloads(getApplication(), item)
            val updated = current.results.map {
                if (it.file == item.file && ok) it.copy(savedToDownloads = true) else it
            }
            val msg = if (ok) {
                "${item.name} disimpan ke Download/UbahFile."
            } else {
                "Gagal menyimpan ${item.name}."
            }
            _uiState.value = current.copy(results = updated, saveMessage = msg)
        }
    }

    fun backToPreviousConfig() {
        val prev = lastConfig
        if (prev != null) {
            _uiState.value = prev
        } else {
            _uiState.value = ConversionUiState.Empty
        }
    }

    fun reset() {
        lastConfig = null
        _uiState.value = ConversionUiState.Empty
    }
}
