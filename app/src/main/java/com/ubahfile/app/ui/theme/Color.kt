package com.ubahfile.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.ubahfile.app.model.FileFormat

val WarmPaper = Color(0xFFF7F5F0)
val SurfaceWhite = Color(0xFFFFFFFF)
val SoftTint = Color(0xFFF0EDE5)
val WarmBorder = Color(0xFFE5E1D8)
val WarmBorderStrong = Color(0xFFCFCAC0)

val ForestGreen = Color(0xFF1E6F5C)
val ForestGreenDark = Color(0xFF165647)
val ForestGreenSoft = Color(0xFFE6F2EE)

val InkCharcoal = Color(0xFF1F2421)
val MutedWarmGray = Color(0xFF5C635E)
val SubtleGray = Color(0xFF8A908B)

val PdfRed = Color(0xFFC93B2B)
val PdfRedSoft = Color(0xFFFCECEA)
val WordBlue = Color(0xFF2459A6)
val WordBlueSoft = Color(0xFFEBF2FC)
val JpgAmber = Color(0xFFC26A1B)
val JpgAmberSoft = Color(0xFFFDF1E6)
val PngEmerald = Color(0xFF257A57)
val PngEmeraldSoft = Color(0xFFE9F5EF)
val WebpPlum = Color(0xFF6D5486)
val WebpPlumSoft = Color(0xFFF3EEF7)
val TxtSlate = Color(0xFF4A5568)
val TxtSlateSoft = Color(0xFFEDF0F4)

val SuccessGreen = Color(0xFF1F7A4D)
val SuccessGreenSoft = Color(0xFFE7F5EE)
val ErrorRed = Color(0xFFB4322B)
val ErrorRedSoft = Color(0xFFFCEAE8)
val WarningAmber = Color(0xFFA05B12)
val WarningAmberSoft = Color(0xFFFDF3E3)

fun formatAccentColor(format: FileFormat?): Color = when (format) {
    FileFormat.PDF -> PdfRed
    FileFormat.DOCX -> WordBlue
    FileFormat.JPG -> JpgAmber
    FileFormat.PNG -> PngEmerald
    FileFormat.WEBP -> WebpPlum
    FileFormat.TXT -> TxtSlate
    null -> SubtleGray
}

fun formatSoftBackground(format: FileFormat?): Color = when (format) {
    FileFormat.PDF -> PdfRedSoft
    FileFormat.DOCX -> WordBlueSoft
    FileFormat.JPG -> JpgAmberSoft
    FileFormat.PNG -> PngEmeraldSoft
    FileFormat.WEBP -> WebpPlumSoft
    FileFormat.TXT -> TxtSlateSoft
    null -> SoftTint
}
