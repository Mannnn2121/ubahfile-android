package com.ubahfile.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ubahfile.app.model.ConversionUiState
import com.ubahfile.app.model.ConvertedFileItem
import com.ubahfile.app.model.FileFormat
import com.ubahfile.app.model.MultiFileMode
import com.ubahfile.app.ui.components.ConvertingSection
import com.ubahfile.app.ui.components.ErrorSection
import com.ubahfile.app.ui.components.FileSelectionSection
import com.ubahfile.app.ui.components.MultiFileModeSection
import com.ubahfile.app.ui.components.ResultSection
import com.ubahfile.app.ui.components.TargetFormatSection
import com.ubahfile.app.ui.theme.ForestGreen
import com.ubahfile.app.ui.theme.ForestGreenSoft
import com.ubahfile.app.ui.theme.InkCharcoal
import com.ubahfile.app.ui.theme.MutedWarmGray
import com.ubahfile.app.ui.theme.SurfaceWhite
import com.ubahfile.app.ui.theme.WarmBorder
import com.ubahfile.app.ui.theme.WarmBorderStrong
import com.ubahfile.app.ui.theme.WarmPaper
import com.ubahfile.app.ui.theme.formatAccentColor
import com.ubahfile.app.ui.theme.formatSoftBackground

@Composable
fun MainScreen(
    uiState: ConversionUiState,
    onPickFiles: () -> Unit,
    onAddMoreFiles: () -> Unit,
    onToggleFile: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onRemoveFile: (String) -> Unit,
    onModeChange: (MultiFileMode) -> Unit,
    onSelectFormat: (FileFormat) -> Unit,
    onStartConvert: () -> Unit,
    onSaveAll: () -> Unit,
    onShareAll: (List<ConvertedFileItem>) -> Unit,
    onOpenItem: (ConvertedFileItem) -> Unit,
    onRetryConfig: () -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmPaper)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Warm header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(ForestGreen),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = null,
                    tint = SurfaceWhite,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "UbahFile",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Ubah format file sehari-hari, tanpa internet",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            when (uiState) {
                is ConversionUiState.Empty -> EmptyHomeContent(onPickFiles = onPickFiles)

                is ConversionUiState.LoadingInput -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = ForestGreen)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                is ConversionUiState.Configure -> {
                    val selectedCount = uiState.files.count { it.selected && it.isSupported }
                    FileSelectionSection(
                        files = uiState.files,
                        onToggleFile = onToggleFile,
                        onToggleSelectAll = onToggleSelectAll,
                        onRemoveFile = onRemoveFile,
                        onAddMoreFiles = onAddMoreFiles,
                        notice = uiState.notice
                    )

                    if (selectedCount > 1) {
                        Spacer(modifier = Modifier.height(22.dp))
                        MultiFileModeSection(
                            mode = uiState.multiFileMode,
                            onModeChange = onModeChange
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))
                    TargetFormatSection(
                        availableFormats = uiState.availableFormats,
                        selectedFormat = uiState.targetFormat,
                        onSelectFormat = onSelectFormat
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                }

                is ConversionUiState.Converting -> {
                    Surface(
                        color = SurfaceWhite,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, WarmBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(20.dp)) {
                            ConvertingSection(
                                progress = uiState.progress,
                                statusText = uiState.statusText
                            )
                        }
                    }
                }

                is ConversionUiState.Done -> {
                    ResultSection(
                        results = uiState.results,
                        targetFormat = uiState.targetFormat,
                        wasMerged = uiState.wasMerged,
                        saveMessage = uiState.saveMessage,
                        onSaveAll = onSaveAll,
                        onShareAll = { onShareAll(uiState.results) },
                        onOpenItem = onOpenItem,
                        onConvertAgain = onReset
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }

                is ConversionUiState.Error -> {
                    ErrorSection(
                        message = uiState.message,
                        canRetry = uiState.canRetryWithPrevious,
                        onRetry = onRetryConfig,
                        onReset = onReset
                    )
                }
            }
        }

        // Sticky bottom action button when configuring
        if (uiState is ConversionUiState.Configure) {
            val selectedCount = uiState.files.count { it.selected && it.isSupported }
            val canConvert = selectedCount > 0 && uiState.targetFormat != null
            val buttonLabel = if (canConvert) {
                val targetLabel = uiState.targetFormat!!.label
                if (selectedCount > 1 && uiState.multiFileMode == MultiFileMode.MERGE) {
                    "Gabung & Ubah ke $targetLabel"
                } else {
                    "Ubah ke $targetLabel"
                }
            } else {
                "Pilih file & format dulu"
            }

            Surface(
                color = WarmPaper,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onStartConvert,
                    enabled = canConvert,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestGreen,
                        contentColor = SurfaceWhite,
                        disabledContainerColor = WarmBorderStrong,
                        disabledContentColor = MutedWarmGray
                    )
                ) {
                    Text(
                        text = buttonLabel,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyHomeContent(onPickFiles: () -> Unit) {
    Spacer(modifier = Modifier.height(8.dp))

    // Tactile dashed upload card
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(SurfaceWhite)
            .clickable(onClick = onPickFiles)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
            )
            drawRoundRect(
                color = ForestGreen.copy(alpha = 0.45f),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                style = stroke
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(ForestGreenSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.UploadFile,
                    contentDescription = null,
                    tint = ForestGreen,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Pilih File dari HP",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Bisa pilih satu file atau beberapa file sekaligus untuk digabung atau diubah terpisah.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onPickFiles,
                modifier = Modifier.height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestGreen,
                    contentColor = SurfaceWhite
                )
            ) {
                Text(
                    text = "Pilih File Sekarang",
                    modifier = Modifier.padding(horizontal = 12.dp),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(26.dp))

    Text(
        text = "Format yang didukung",
        style = MaterialTheme.typography.titleMedium
    )
    Spacer(modifier = Modifier.height(10.dp))

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FileFormat.entries.forEach { format ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = formatSoftBackground(format)
            ) {
                Text(
                    text = "${format.label}  •  ${format.shortDesc}",
                    color = formatAccentColor(format),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(24.dp))

    // Friendly WhatsApp tip card
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, WarmBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ForestGreenSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    tint = ForestGreen,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Tips: Bagikan langsung dari WhatsApp",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tekan Bagikan pada foto atau dokumen di WhatsApp, lalu pilih UbahFile. Tampilan pop-up akan langsung muncul tanpa mengganggu chat Anda.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = MutedWarmGray)
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(28.dp))
}
