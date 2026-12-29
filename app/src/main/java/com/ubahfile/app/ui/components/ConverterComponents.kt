package com.ubahfile.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ubahfile.app.model.ConvertedFileItem
import com.ubahfile.app.model.FileFormat
import com.ubahfile.app.model.InputFileItem
import com.ubahfile.app.model.MultiFileMode
import com.ubahfile.app.model.formatFileSize
import com.ubahfile.app.ui.theme.ErrorRed
import com.ubahfile.app.ui.theme.ErrorRedSoft
import com.ubahfile.app.ui.theme.ForestGreen
import com.ubahfile.app.ui.theme.ForestGreenSoft
import com.ubahfile.app.ui.theme.InkCharcoal
import com.ubahfile.app.ui.theme.MutedWarmGray
import com.ubahfile.app.ui.theme.SoftTint
import com.ubahfile.app.ui.theme.SuccessGreen
import com.ubahfile.app.ui.theme.SuccessGreenSoft
import com.ubahfile.app.ui.theme.SurfaceWhite
import com.ubahfile.app.ui.theme.WarmBorder
import com.ubahfile.app.ui.theme.WarmBorderStrong
import com.ubahfile.app.ui.theme.WarningAmber
import com.ubahfile.app.ui.theme.WarningAmberSoft
import com.ubahfile.app.ui.theme.formatAccentColor
import com.ubahfile.app.ui.theme.formatSoftBackground

fun formatIcon(format: FileFormat?): ImageVector = when (format) {
    FileFormat.PDF -> Icons.Outlined.PictureAsPdf
    FileFormat.DOCX -> Icons.Outlined.Description
    FileFormat.JPG, FileFormat.PNG, FileFormat.WEBP -> Icons.Outlined.Image
    FileFormat.TXT -> Icons.Outlined.TextSnippet
    null -> Icons.Outlined.Description
}

@Composable
fun FormatBadge(
    format: FileFormat?,
    modifier: Modifier = Modifier,
    sizeDp: Int = 44
) {
    val bg = formatSoftBackground(format)
    val fg = formatAccentColor(format)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = formatIcon(format),
            contentDescription = format?.label ?: "File",
            tint = fg,
            modifier = Modifier.size((sizeDp * 0.54f).dp)
        )
    }
}

@Composable
fun FileSelectionSection(
    files: List<InputFileItem>,
    onToggleFile: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onRemoveFile: ((String) -> Unit)? = null,
    onAddMoreFiles: (() -> Unit)? = null,
    notice: String? = null
) {
    val isMulti = files.size > 1
    val supported = files.filter { it.isSupported }
    val selectedCount = supported.count { it.selected }
    val allSelected = supported.isNotEmpty() && selectedCount == supported.size

    Column(modifier = Modifier.fillMaxWidth()) {
        if (isMulti) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pilih file yang ingin diubah",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "$selectedCount dari ${supported.size} file dipilih",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (supported.isNotEmpty()) {
                    TextButton(onClick = onToggleSelectAll) {
                        Text(
                            text = if (allSelected) "Batal Semua" else "Pilih Semua",
                            color = ForestGreen,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "File yang dipilih",
                    style = MaterialTheme.typography.titleMedium
                )
                if (onAddMoreFiles != null) {
                    TextButton(onClick = onAddMoreFiles) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = ForestGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Tambah File",
                            color = ForestGreen,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (notice != null) {
            Surface(
                color = WarningAmberSoft,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Text(
                    text = notice,
                    color = WarningAmber,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            files.forEach { item ->
                FileRowCard(
                    item = item,
                    showCheckbox = isMulti,
                    onClick = { if (isMulti && item.isSupported) onToggleFile(item.id) },
                    onRemove = if (onRemoveFile != null && !isMulti) {
                        { onRemoveFile(item.id) }
                    } else null
                )
            }
        }

        if (isMulti && onAddMoreFiles != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onAddMoreFiles,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, WarmBorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ForestGreen)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tambah file lain", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun FileRowCard(
    item: InputFileItem,
    showCheckbox: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?
) {
    val active = item.selected && item.isSupported
    val borderColor = if (showCheckbox && active) ForestGreen else WarmBorder
    val bgColor = when {
        !item.isSupported -> SoftTint
        showCheckbox && active -> ForestGreenSoft.copy(alpha = 0.45f)
        else -> SurfaceWhite
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = showCheckbox && item.isSupported, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (showCheckbox && active) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showCheckbox) {
                Checkbox(
                    checked = active,
                    onCheckedChange = if (item.isSupported) {
                        { onClick() }
                    } else null,
                    enabled = item.isSupported,
                    colors = CheckboxDefaults.colors(
                        checkedColor = ForestGreen,
                        uncheckedColor = WarmBorderStrong
                    ),
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }

            FormatBadge(format = item.detectedFormat, sizeDp = 42)
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        color = if (item.isSupported) InkCharcoal else MutedWarmGray
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val fmtLabel = item.detectedFormat?.label ?: "Belum didukung"
                Text(
                    text = "$fmtLabel • ${formatFileSize(item.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (onRemove != null) {
                IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Hapus file",
                        tint = MutedWarmGray,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MultiFileModeSection(
    mode: MultiFileMode,
    onModeChange: (MultiFileMode) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Setelah format file diubah, bagaimana hasilnya?",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(10.dp))

        ModeOptionCard(
            selected = mode == MultiFileMode.MERGE,
            icon = Icons.Outlined.MergeType,
            title = "Gabung menjadi satu file",
            description = "Semua file pilihan disatukan sesuai urutan di atas",
            onClick = { onModeChange(MultiFileMode.MERGE) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        ModeOptionCard(
            selected = mode == MultiFileMode.SEPARATE,
            icon = Icons.Outlined.FolderCopy,
            title = "Ubah secara file terpisah",
            description = "Setiap file tetap menjadi file sendiri-sendiri",
            onClick = { onModeChange(MultiFileMode.SEPARATE) }
        )
    }
}

@Composable
private fun ModeOptionCard(
    selected: Boolean,
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) ForestGreenSoft else SurfaceWhite,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) ForestGreen else WarmBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = ForestGreen,
                    unselectedColor = WarmBorderStrong
                ),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) SurfaceWhite else SoftTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) ForestGreen else MutedWarmGray,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = InkCharcoal
                    )
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun TargetFormatSection(
    availableFormats: List<FileFormat>,
    selectedFormat: FileFormat?,
    onSelectFormat: (FileFormat) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Ubah menjadi format apa?",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (availableFormats.isEmpty()) {
            Surface(
                color = SoftTint,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Pilih minimal satu file yang didukung di atas.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }
            return
        }

        val rows = availableFormats.chunked(3)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { fmt ->
                        FormatChoiceTile(
                            format = fmt,
                            selected = fmt == selectedFormat,
                            onClick = { onSelectFormat(fmt) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatChoiceTile(
    format: FileFormat,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = formatAccentColor(format)
    val bg = if (selected) ForestGreenSoft else SurfaceWhite
    val border = if (selected) ForestGreen else WarmBorder

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, border)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(ForestGreen),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = SurfaceWhite,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(formatSoftBackground(format)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = formatIcon(format),
                        contentDescription = format.label,
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = format.label,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = InkCharcoal
                    ),
                    maxLines = 1
                )
                Text(
                    text = format.shortDesc,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ConvertingSection(
    progress: Float,
    statusText: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Sedang memproses file...",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(modifier = Modifier.height(20.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = ForestGreen,
            trackColor = SoftTint,
            strokeCap = StrokeCap.Round
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${(progress * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = ForestGreen
        )
    }
}

@Composable
fun ResultSection(
    results: List<ConvertedFileItem>,
    targetFormat: FileFormat,
    wasMerged: Boolean,
    saveMessage: String?,
    onSaveAll: () -> Unit,
    onShareAll: () -> Unit,
    onOpenItem: (ConvertedFileItem) -> Unit,
    onConvertAgain: (() -> Unit)? = null
) {
    val allSaved = results.isNotEmpty() && results.all { it.savedToDownloads }

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = SuccessGreenSoft,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = SuccessGreen,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "File siap digunakan!",
                        style = MaterialTheme.typography.titleMedium.copy(color = SuccessGreen)
                    )
                    val detail = if (wasMerged) {
                        "Berhasil digabung menjadi 1 file ${targetFormat.label}"
                    } else if (results.size == 1) {
                        "Berhasil diubah ke format ${targetFormat.label}"
                    } else {
                        "${results.size} file berhasil diubah ke ${targetFormat.label}"
                    }
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall.copy(color = InkCharcoal)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            results.forEach { item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenItem(item) },
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, WarmBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FormatBadge(format = item.format, sizeDp = 40)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.format.label} • ${formatFileSize(item.sizeBytes)} • Ketuk untuk buka",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (item.savedToDownloads) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Tersimpan",
                                tint = SuccessGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!saveMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = saveMessage,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = SuccessGreen,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onSaveAll,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (allSaved) SuccessGreen else ForestGreen,
                    contentColor = SurfaceWhite
                )
            ) {
                Icon(
                    imageVector = if (allSaved) Icons.Outlined.CheckCircle else Icons.Outlined.Download,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (allSaved) "Tersimpan" else "Simpan ke HP",
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onShareAll,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, ForestGreen),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ForestGreen)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Bagikan",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        if (onConvertAgain != null) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onConvertAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text(
                    text = "Ubah file lain",
                    color = MutedWarmGray,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun ErrorSection(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = ErrorRedSoft,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = ErrorRed,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium.copy(color = InkCharcoal),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (canRetry) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                ) {
                    Text("Kembali")
                }
            }
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, WarmBorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = InkCharcoal)
            ) {
                Text("Pilih Ulang")
            }
        }
    }
}
