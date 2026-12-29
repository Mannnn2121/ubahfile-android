package com.ubahfile.app

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.ubahfile.app.model.ConvertedFileItem
import com.ubahfile.app.storage.FileStorageHelper
import com.ubahfile.app.ui.screens.MainScreen
import com.ubahfile.app.ui.theme.UbahFileTheme
import com.ubahfile.app.viewmodel.ConverterViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ConverterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsState()

            val pickFilesLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments()
            ) { uris ->
                if (uris.isNotEmpty()) {
                    viewModel.loadUris(uris, append = false)
                }
            }

            val addMoreLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments()
            ) { uris ->
                if (uris.isNotEmpty()) {
                    viewModel.loadUris(uris, append = true)
                }
            }

            UbahFileTheme {
                MainScreen(
                    uiState = uiState,
                    onPickFiles = { pickFilesLauncher.launch(arrayOf("*/*")) },
                    onAddMoreFiles = { addMoreLauncher.launch(arrayOf("*/*")) },
                    onToggleFile = viewModel::toggleFileSelection,
                    onToggleSelectAll = viewModel::toggleSelectAll,
                    onRemoveFile = viewModel::removeFile,
                    onModeChange = viewModel::setMultiFileMode,
                    onSelectFormat = viewModel::selectTargetFormat,
                    onStartConvert = viewModel::startConversion,
                    onSaveAll = viewModel::saveAllToDownloads,
                    onShareAll = { items -> shareItems(items) },
                    onOpenItem = { item -> openItem(item) },
                    onRetryConfig = viewModel::backToPreviousConfig,
                    onReset = viewModel::reset
                )
            }
        }
    }

    private fun shareItems(items: List<ConvertedFileItem>) {
        if (items.isEmpty()) return
        runCatching {
            startActivity(FileStorageHelper.createShareIntent(this, items))
        }.onFailure {
            Toast.makeText(this, "Tidak bisa membuka menu bagikan.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openItem(item: ConvertedFileItem) {
        try {
            startActivity(FileStorageHelper.createOpenIntent(this, item))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                "Tidak ada aplikasi di HP untuk membuka file ${item.format.label}.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
