package com.ubahfile.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.ubahfile.app.model.ConvertedFileItem
import com.ubahfile.app.storage.FileStorageHelper
import com.ubahfile.app.ui.screens.SharePopupScreen
import com.ubahfile.app.ui.theme.UbahFileTheme
import com.ubahfile.app.viewmodel.ConverterViewModel

class SharePopupActivity : ComponentActivity() {
    private val viewModel: ConverterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    closeCompletely()
                }
            }
        )

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            UbahFileTheme {
                SharePopupScreen(
                    uiState = uiState,
                    onCloseApp = ::closeCompletely,
                    onToggleFile = viewModel::toggleFileSelection,
                    onToggleSelectAll = viewModel::toggleSelectAll,
                    onModeChange = viewModel::setMultiFileMode,
                    onSelectFormat = viewModel::selectTargetFormat,
                    onStartConvert = viewModel::startConversion,
                    onSaveAll = viewModel::saveAllToDownloads,
                    onShareAll = { items -> shareItems(items) },
                    onOpenItem = { item -> openItem(item) },
                    onRetryConfig = viewModel::backToPreviousConfig
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val uris = FileStorageHelper.extractSharedUris(intent)
        if (uris.isEmpty()) {
            Toast.makeText(this, "Tidak ada file yang diterima.", Toast.LENGTH_SHORT).show()
            closeCompletely()
            return
        }
        viewModel.loadUris(uris, append = false)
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

    private fun closeCompletely() {
        finishAndRemoveTask()
    }
}
