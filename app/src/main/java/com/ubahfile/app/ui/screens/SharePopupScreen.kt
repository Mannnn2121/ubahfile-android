package com.ubahfile.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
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
import com.ubahfile.app.ui.theme.InkCharcoal
import com.ubahfile.app.ui.theme.MutedWarmGray
import com.ubahfile.app.ui.theme.SoftTint
import com.ubahfile.app.ui.theme.SurfaceWhite
import com.ubahfile.app.ui.theme.WarmBorder
import com.ubahfile.app.ui.theme.WarmBorderStrong
import com.ubahfile.app.ui.theme.WarmPaper

@Composable
fun SharePopupScreen(
    uiState: ConversionUiState,
    onCloseApp: () -> Unit,
    onToggleFile: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onModeChange: (MultiFileMode) -> Unit,
    onSelectFormat: (FileFormat) -> Unit,
    onStartConvert: () -> Unit,
    onSaveAll: () -> Unit,
    onShareAll: (List<ConvertedFileItem>) -> Unit,
    onOpenItem: (ConvertedFileItem) -> Unit,
    onRetryConfig: () -> Unit
) {
    val maxCardHeight = (LocalConfiguration.current.screenHeightDp * 0.86f).dp
    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onCloseApp
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxCardHeight)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(24.dp),
            color = WarmPaper,
            shadowElevation = 14.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header with prominent X close button on top-right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceWhite)
                        .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(ForestGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SwapHoriz,
                                contentDescription = null,
                                tint = SurfaceWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "UbahFile",
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp)
                            )
                            val subtitle = when (uiState) {
                                is ConversionUiState.Configure ->
                                    if (uiState.files.size > 1) "${uiState.files.size} file dibagikan"
                                    else "1 file dibagikan"
                                is ConversionUiState.Converting -> "Sedang mengubah file"
                                is ConversionUiState.Done -> "Selesai diubah"
                                else -> "Pengubah format file"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    // Prominent close button (exits the app immediately)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(SoftTint)
                            .clickable(onClick = onCloseApp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup aplikasi",
                            tint = InkCharcoal,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                HorizontalDivider(color = WarmBorder, thickness = 1.dp)

                // Scrollable body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    when (uiState) {
                        is ConversionUiState.Empty,
                        is ConversionUiState.LoadingInput -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 42.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = ForestGreen)
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Membaca file yang dibagikan...",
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
                                notice = uiState.notice
                            )

                            if (selectedCount > 1) {
                                Spacer(modifier = Modifier.height(18.dp))
                                MultiFileModeSection(
                                    mode = uiState.multiFileMode,
                                    onModeChange = onModeChange
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))
                            TargetFormatSection(
                                availableFormats = uiState.availableFormats,
                                selectedFormat = uiState.targetFormat,
                                onSelectFormat = onSelectFormat
                            )
                        }

                        is ConversionUiState.Converting -> {
                            ConvertingSection(
                                progress = uiState.progress,
                                statusText = uiState.statusText
                            )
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
                                onConvertAgain = null
                            )
                        }

                        is ConversionUiState.Error -> {
                            ErrorSection(
                                message = uiState.message,
                                canRetry = uiState.canRetryWithPrevious,
                                onRetry = onRetryConfig,
                                onReset = onCloseApp
                            )
                        }
                    }
                }

                // Bottom action button for Configure state inside popup
                if (uiState is ConversionUiState.Configure) {
                    val selectedCount = uiState.files.count { it.selected && it.isSupported }
                    val canConvert = selectedCount > 0 && uiState.targetFormat != null
                    val label = if (canConvert) {
                        val fmt = uiState.targetFormat!!.label
                        if (selectedCount > 1 && uiState.multiFileMode == MultiFileMode.MERGE) {
                            "Gabung & Ubah ke $fmt"
                        } else {
                            "Ubah ke $fmt"
                        }
                    } else {
                        "Pilih file & format dulu"
                    }

                    HorizontalDivider(color = WarmBorder, thickness = 1.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceWhite)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = onStartConvert,
                            enabled = canConvert,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestGreen,
                                contentColor = SurfaceWhite,
                                disabledContainerColor = WarmBorderStrong,
                                disabledContentColor = MutedWarmGray
                            )
                        ) {
                            Text(
                                text = label,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
