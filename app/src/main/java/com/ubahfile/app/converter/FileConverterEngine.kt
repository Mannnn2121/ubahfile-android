package com.ubahfile.app.converter

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.exifinterface.media.ExifInterface
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.ubahfile.app.model.ConvertedFileItem
import com.ubahfile.app.model.FileFormat
import com.ubahfile.app.model.InputFileItem
import com.ubahfile.app.model.MultiFileMode
import com.ubahfile.app.model.baseFileNameWithoutExtension
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

object FileConverterEngine {
    private const val A4_WIDTH_PT = 595
    private const val A4_HEIGHT_PT = 842
    private const val MAX_IMAGE_DIM = 2048
    private const val MAX_DOCX_IMAGE_WIDTH = 1200
    private const val PDF_RENDER_TARGET_WIDTH = 1240
    private const val MAX_MERGED_IMAGE_HEIGHT = 10000

    fun availableTargetFormats(
        selectedFiles: List<InputFileItem>,
        mode: MultiFileMode
    ): List<FileFormat> {
        val supported = selectedFiles.filter { it.detectedFormat != null }
        if (supported.isEmpty()) return emptyList()

        val hasNonImage = supported.any { it.detectedFormat?.isImage == false }
        val base = buildList {
            add(FileFormat.PDF)
            add(FileFormat.DOCX)
            add(FileFormat.JPG)
            add(FileFormat.PNG)
            add(FileFormat.WEBP)
            if (hasNonImage) add(FileFormat.TXT)
        }

        val distinctFormats = supported.mapNotNull { it.detectedFormat }.toSet()
        return when {
            supported.size == 1 -> {
                val single = distinctFormats.first()
                base.filter { it != single }
            }
            mode == MultiFileMode.MERGE -> base
            else -> {
                if (distinctFormats.size == 1) {
                    val onlyFormat = distinctFormats.first()
                    base.filter { it != onlyFormat }
                } else {
                    base
                }
            }
        }
    }

    suspend fun convert(
        files: List<InputFileItem>,
        targetFormat: FileFormat,
        mode: MultiFileMode,
        outputDir: File,
        onProgress: (Float, String) -> Unit
    ): List<ConvertedFileItem> = withContext(Dispatchers.IO) {
        val validFiles = files.filter { it.selected && it.detectedFormat != null && it.localFile.exists() }
        require(validFiles.isNotEmpty()) { "Pilih minimal satu file yang didukung." }

        val sessionDir = File(outputDir, "hasil_${System.currentTimeMillis()}").apply { mkdirs() }
        val tempDir = File(sessionDir, "_tmp").apply { mkdirs() }
        val merge = validFiles.size > 1 && mode == MultiFileMode.MERGE
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

        try {
            val results = when (targetFormat) {
                FileFormat.PDF -> convertToPdf(validFiles, merge, sessionDir, tempDir, stamp, onProgress)
                FileFormat.DOCX -> convertToDocx(validFiles, merge, sessionDir, stamp, onProgress)
                FileFormat.JPG, FileFormat.PNG, FileFormat.WEBP ->
                    convertToImage(validFiles, targetFormat, merge, sessionDir, tempDir, stamp, onProgress)
                FileFormat.TXT -> convertToTxt(validFiles, merge, sessionDir, stamp, onProgress)
            }
            results
        } finally {
            runCatching { tempDir.deleteRecursively() }
        }
    }

    private fun convertToPdf(
        files: List<InputFileItem>,
        merge: Boolean,
        sessionDir: File,
        tempDir: File,
        stamp: String,
        onProgress: (Float, String) -> Unit
    ): List<ConvertedFileItem> {
        val singlePdfs = mutableListOf<Pair<InputFileItem, File>>()
        files.forEachIndexed { index, item ->
            val pct = (index.toFloat() / files.size) * 0.8f
            onProgress(pct, "Menyiapkan ${item.name} (${index + 1}/${files.size})")
            val base = baseFileNameWithoutExtension(item.name)
            val targetPdf = if (merge) {
                uniqueFile(tempDir, "${index + 1}_$base", "pdf")
            } else {
                uniqueFile(sessionDir, base, "pdf")
            }
            when (item.detectedFormat) {
                FileFormat.PDF -> item.localFile.copyTo(targetPdf, overwrite = true)
                FileFormat.JPG, FileFormat.PNG, FileFormat.WEBP ->
                    writeImageToPdf(item.localFile, targetPdf)
                FileFormat.TXT ->
                    writeTextToPdf(readTextUtf8(item.localFile), targetPdf)
                FileFormat.DOCX ->
                    writeDocxToPdf(item.localFile, targetPdf)
                null -> Unit
            }
            singlePdfs.add(item to targetPdf)
        }

        if (merge) {
            onProgress(0.88f, "Menggabungkan semua file menjadi satu PDF...")
            val mergedFile = uniqueFile(sessionDir, "Gabungan_$stamp", "pdf")
            val merger = PDFMergerUtility()
            merger.destinationFileName = mergedFile.absolutePath
            singlePdfs.forEach { (_, pdfFile) ->
                merger.addSource(pdfFile)
            }
            merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
            onProgress(1f, "Selesai!")
            return listOf(toConvertedItem(mergedFile, FileFormat.PDF))
        }

        onProgress(1f, "Selesai!")
        return singlePdfs.map { (_, file) -> toConvertedItem(file, FileFormat.PDF) }
    }

    private fun convertToDocx(
        files: List<InputFileItem>,
        merge: Boolean,
        sessionDir: File,
        stamp: String,
        onProgress: (Float, String) -> Unit
    ): List<ConvertedFileItem> {
        if (merge) {
            val combinedBlocks = mutableListOf<DocxBlock>()
            files.forEachIndexed { index, item ->
                onProgress(
                    (index.toFloat() / files.size) * 0.85f,
                    "Membaca ${item.name} (${index + 1}/${files.size})"
                )
                val blocks = extractDocxBlocks(item)
                if (files.size > 1) {
                    if (index > 0) combinedBlocks.add(DocxBlock.Paragraph(""))
                    combinedBlocks.add(
                        DocxBlock.Paragraph(
                            text = baseFileNameWithoutExtension(item.name),
                            isHeading = true,
                            headingLevel = 2,
                            isBold = true
                        )
                    )
                }
                combinedBlocks.addAll(blocks)
            }
            onProgress(0.92f, "Menyusun dokumen Word...")
            val outFile = uniqueFile(sessionDir, "Gabungan_$stamp", "docx")
            DocxCodec.writeDocx(outFile, combinedBlocks)
            onProgress(1f, "Selesai!")
            return listOf(toConvertedItem(outFile, FileFormat.DOCX))
        }

        val outputs = mutableListOf<ConvertedFileItem>()
        files.forEachIndexed { index, item ->
            onProgress(
                (index.toFloat() / files.size) * 0.9f,
                "Mengubah ${item.name} (${index + 1}/${files.size})"
            )
            val base = baseFileNameWithoutExtension(item.name)
            val outFile = uniqueFile(sessionDir, base, "docx")
            val blocks = extractDocxBlocks(item)
            DocxCodec.writeDocx(outFile, blocks)
            outputs.add(toConvertedItem(outFile, FileFormat.DOCX))
        }
        onProgress(1f, "Selesai!")
        return outputs
    }

    private fun extractDocxBlocks(item: InputFileItem): List<DocxBlock> {
        return when (item.detectedFormat) {
            FileFormat.TXT -> {
                val text = readTextUtf8(item.localFile)
                text.replace("\r\n", "\n")
                    .split('\n')
                    .map { DocxBlock.Paragraph(it) }
            }
            FileFormat.DOCX -> DocxCodec.readDocx(item.localFile)
            FileFormat.JPG, FileFormat.PNG, FileFormat.WEBP -> {
                val bitmap = decodeBitmapWithExif(item.localFile, MAX_DOCX_IMAGE_WIDTH)
                    ?: throw IllegalStateException("Gagal membaca gambar ${item.name}.")
                try {
                    val jpeg = bitmapToJpegBytes(bitmap, 88)
                    listOf(DocxBlock.ImageBlock(jpeg, bitmap.width, bitmap.height))
                } finally {
                    bitmap.recycle()
                }
            }
            FileFormat.PDF -> extractPdfAsDocxBlocks(item.localFile)
            null -> emptyList()
        }
    }

    private fun extractPdfAsDocxBlocks(pdfFile: File): List<DocxBlock> {
        val blocks = mutableListOf<DocxBlock>()
        var pageCount = 0
        PDDocument.load(pdfFile).use { doc ->
            pageCount = doc.numberOfPages
            val stripper = PDFTextStripper()
            for (pageIndex in 1..pageCount) {
                stripper.startPage = pageIndex
                stripper.endPage = pageIndex
                val text = stripper.getText(doc)?.replace("\r\n", "\n")?.trim().orEmpty()
                if (pageIndex > 1 && blocks.isNotEmpty()) {
                    blocks.add(DocxBlock.Paragraph(""))
                }
                if (text.isNotEmpty()) {
                    text.split('\n').forEach { line ->
                        blocks.add(DocxBlock.Paragraph(line.trimEnd()))
                    }
                } else {
                    // Fallback for scanned/image-only PDF pages
                    renderSinglePdfPage(pdfFile, pageIndex - 1, MAX_DOCX_IMAGE_WIDTH)?.let { bmp ->
                        try {
                            blocks.add(
                                DocxBlock.ImageBlock(
                                    jpegBytes = bitmapToJpegBytes(bmp, 85),
                                    widthPx = bmp.width,
                                    heightPx = bmp.height
                                )
                            )
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
            }
        }
        return blocks
    }

    private fun convertToImage(
        files: List<InputFileItem>,
        targetFormat: FileFormat,
        merge: Boolean,
        sessionDir: File,
        tempDir: File,
        stamp: String,
        onProgress: (Float, String) -> Unit
    ): List<ConvertedFileItem> {
        val ext = targetFormat.extension
        if (merge) {
            val allPages = mutableListOf<Bitmap>()
            try {
                files.forEachIndexed { index, item ->
                    onProgress(
                        (index.toFloat() / files.size) * 0.78f,
                        "Menyiapkan ${item.name} (${index + 1}/${files.size})"
                    )
                    val pages = renderItemToBitmaps(item, tempDir, PDF_RENDER_TARGET_WIDTH)
                    allPages.addAll(pages)
                }
                if (allPages.isEmpty()) {
                    throw IllegalStateException("Tidak ada halaman yang bisa diubah menjadi gambar.")
                }
                onProgress(0.88f, "Menggabungkan semua gambar...")
                val stitched = stitchBitmapsVertically(allPages, PDF_RENDER_TARGET_WIDTH)
                try {
                    val outFile = uniqueFile(sessionDir, "Gabungan_$stamp", ext)
                    saveBitmap(stitched, targetFormat, outFile)
                    onProgress(1f, "Selesai!")
                    return listOf(toConvertedItem(outFile, targetFormat))
                } finally {
                    stitched.recycle()
                }
            } finally {
                allPages.forEach { if (!it.isRecycled) it.recycle() }
            }
        }

        val outputs = mutableListOf<ConvertedFileItem>()
        files.forEachIndexed { index, item ->
            onProgress(
                (index.toFloat() / files.size) * 0.9f,
                "Mengubah ${item.name} (${index + 1}/${files.size})"
            )
            val base = baseFileNameWithoutExtension(item.name)
            val pages = renderItemToBitmaps(item, tempDir, PDF_RENDER_TARGET_WIDTH)
            try {
                pages.forEachIndexed { pageIdx, bmp ->
                    val nameBase = if (pages.size == 1) base else "${base}_hal_${pageIdx + 1}"
                    val outFile = uniqueFile(sessionDir, nameBase, ext)
                    saveBitmap(bmp, targetFormat, outFile)
                    outputs.add(toConvertedItem(outFile, targetFormat))
                }
            } finally {
                pages.forEach { if (!it.isRecycled) it.recycle() }
            }
        }
        onProgress(1f, "Selesai!")
        return outputs
    }

    private fun renderItemToBitmaps(
        item: InputFileItem,
        tempDir: File,
        targetWidth: Int
    ): List<Bitmap> {
        return when (item.detectedFormat) {
            FileFormat.JPG, FileFormat.PNG, FileFormat.WEBP -> {
                val bmp = decodeBitmapWithExif(item.localFile, MAX_IMAGE_DIM)
                    ?: throw IllegalStateException("Gagal membaca gambar ${item.name}.")
                listOf(bmp)
            }
            FileFormat.PDF -> renderAllPdfPages(item.localFile, targetWidth)
            FileFormat.DOCX -> {
                val tmpPdf = uniqueFile(tempDir, "tmp_${System.nanoTime()}", "pdf")
                writeDocxToPdf(item.localFile, tmpPdf)
                renderAllPdfPages(tmpPdf, targetWidth)
            }
            FileFormat.TXT -> {
                val tmpPdf = uniqueFile(tempDir, "tmp_${System.nanoTime()}", "pdf")
                writeTextToPdf(readTextUtf8(item.localFile), tmpPdf)
                renderAllPdfPages(tmpPdf, targetWidth)
            }
            null -> emptyList()
        }
    }

    private fun convertToTxt(
        files: List<InputFileItem>,
        merge: Boolean,
        sessionDir: File,
        stamp: String,
        onProgress: (Float, String) -> Unit
    ): List<ConvertedFileItem> {
        val textItems = files.filter { it.detectedFormat?.isImage == false }
        if (textItems.isEmpty()) {
            throw IllegalStateException("File gambar tidak memiliki teks untuk diubah menjadi TXT.")
        }

        if (merge) {
            val sb = StringBuilder()
            textItems.forEachIndexed { index, item ->
                onProgress(
                    (index.toFloat() / textItems.size) * 0.9f,
                    "Mengambil teks dari ${item.name}..."
                )
                val content = extractPlainText(item)
                if (textItems.size > 1) {
                    if (index > 0) sb.append("\n\n")
                    sb.append("--- ").append(item.name).append(" ---\n")
                }
                sb.append(content)
            }
            val outFile = uniqueFile(sessionDir, "Gabungan_$stamp", "txt")
            outFile.writeText(sb.toString(), Charsets.UTF_8)
            onProgress(1f, "Selesai!")
            return listOf(toConvertedItem(outFile, FileFormat.TXT))
        }

        val outputs = mutableListOf<ConvertedFileItem>()
        textItems.forEachIndexed { index, item ->
            onProgress(
                (index.toFloat() / textItems.size) * 0.9f,
                "Mengambil teks dari ${item.name}..."
            )
            val base = baseFileNameWithoutExtension(item.name)
            val outFile = uniqueFile(sessionDir, base, "txt")
            outFile.writeText(extractPlainText(item), Charsets.UTF_8)
            outputs.add(toConvertedItem(outFile, FileFormat.TXT))
        }
        onProgress(1f, "Selesai!")
        return outputs
    }

    private fun extractPlainText(item: InputFileItem): String {
        return when (item.detectedFormat) {
            FileFormat.TXT -> readTextUtf8(item.localFile)
            FileFormat.DOCX -> DocxCodec.readDocx(item.localFile)
                .filterIsInstance<DocxBlock.Paragraph>()
                .joinToString("\n") { it.text }
            FileFormat.PDF -> PDDocument.load(item.localFile).use { doc ->
                PDFTextStripper().getText(doc).orEmpty().trim()
            }
            else -> ""
        }
    }

    private fun writeImageToPdf(imageFile: File, outputPdf: File) {
        val bitmap = decodeBitmapWithExif(imageFile, MAX_IMAGE_DIM)
            ?: throw IllegalStateException("Gagal membaca gambar.")
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val margin = 24f
            val availW = A4_WIDTH_PT - margin * 2f
            val availH = A4_HEIGHT_PT - margin * 2f
            val scale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
            val drawW = bitmap.width * scale
            val drawH = bitmap.height * scale
            val left = (A4_WIDTH_PT - drawW) / 2f
            val top = (A4_HEIGHT_PT - drawH) / 2f
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), paint)
            document.finishPage(page)

            FileOutputStream(outputPdf).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
            bitmap.recycle()
        }
    }

    private fun writeTextToPdf(text: String, outputPdf: File) {
        val blocks = text.replace("\r\n", "\n")
            .split('\n')
            .map { DocxBlock.Paragraph(it) }
        writeBlocksToPdf(blocks, outputPdf)
    }

    private fun writeDocxToPdf(docxFile: File, outputPdf: File) {
        val blocks = DocxCodec.readDocx(docxFile)
        writeBlocksToPdf(blocks, outputPdf)
    }

    private fun writeBlocksToPdf(blocks: List<DocxBlock>, outputPdf: File) {
        val marginX = 44f
        val marginY = 48f
        val contentWidth = (A4_WIDTH_PT - marginX * 2f).roundToInt()
        val maxContentY = A4_HEIGHT_PT - marginY

        val document = PdfDocument()
        var pageNumber = 1
        var page = document.startPage(
            PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create()
        )
        var canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        var cursorY = marginY

        fun startNewPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(
                PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create()
            )
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            cursorY = marginY
        }

        try {
            val effectiveBlocks = blocks.ifEmpty { listOf(DocxBlock.Paragraph("")) }
            for (block in effectiveBlocks) {
                when (block) {
                    is DocxBlock.Paragraph -> {
                        if (block.text.isEmpty()) {
                            cursorY += 10f
                            if (cursorY > maxContentY) startNewPage()
                            continue
                        }
                        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.parseColor("#1F2421")
                            textSize = when {
                                block.isHeading && block.headingLevel <= 1 -> 17f
                                block.isHeading && block.headingLevel == 2 -> 14.5f
                                block.isHeading -> 12.5f
                                else -> 11.2f
                            }
                            typeface = if (block.isBold || block.isHeading) {
                                Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            } else {
                                Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                            }
                        }

                        val layout = buildStaticLayout(block.text, paint, contentWidth)
                        val totalLines = layout.lineCount
                        var lineIndex = 0
                        while (lineIndex < totalLines) {
                            if (cursorY + 18f > maxContentY) startNewPage()
                            val startLineTop = layout.getLineTop(lineIndex)
                            var endLine = lineIndex
                            while (endLine < totalLines) {
                                val candidateHeight = layout.getLineBottom(endLine) - startLineTop
                                if (cursorY + candidateHeight > maxContentY && endLine > lineIndex) {
                                    break
                                }
                                endLine++
                            }
                            val chunkHeight = layout.getLineBottom(endLine - 1) - startLineTop
                            canvas.save()
                            canvas.translate(marginX, cursorY - startLineTop)
                            canvas.clipRect(
                                0f,
                                startLineTop.toFloat(),
                                contentWidth.toFloat(),
                                layout.getLineBottom(endLine - 1).toFloat()
                            )
                            layout.draw(canvas)
                            canvas.restore()
                            cursorY += chunkHeight
                            lineIndex = endLine
                            if (lineIndex < totalLines) startNewPage()
                        }
                        cursorY += if (block.isHeading) 8f else 5f
                    }
                    is DocxBlock.ImageBlock -> {
                        val bmp = BitmapFactory.decodeByteArray(
                            block.jpegBytes,
                            0,
                            block.jpegBytes.size
                        ) ?: continue
                        try {
                            val availW = contentWidth.toFloat()
                            val availH = A4_HEIGHT_PT - marginY * 2f
                            var scale = min(availW / bmp.width.toFloat(), 1f)
                            if (bmp.height * scale > availH) {
                                scale = availH / bmp.height.toFloat()
                            }
                            val drawW = bmp.width * scale
                            val drawH = bmp.height * scale
                            if (cursorY + drawH > maxContentY && cursorY > marginY + 1f) {
                                startNewPage()
                            }
                            val left = marginX + (availW - drawW) / 2f
                            val imgPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                            canvas.drawBitmap(
                                bmp,
                                null,
                                RectF(left, cursorY, left + drawW, cursorY + drawH),
                                imgPaint
                            )
                            cursorY += drawH + 10f
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
            }
            document.finishPage(page)
            FileOutputStream(outputPdf).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }
    }

    @Suppress("DEPRECATION")
    private fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.25f)
                .setIncludePad(false)
                .build()
        } else {
            StaticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.25f, 2f, false)
        }
    }

    private fun renderAllPdfPages(pdfFile: File, targetWidth: Int): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        val fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            PdfRenderer(fd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                        val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bmp)
                    }
                }
            }
        } finally {
            fd.close()
        }
        return bitmaps
    }

    private fun renderSinglePdfPage(pdfFile: File, pageIndex: Int, targetWidth: Int): Bitmap? {
        val fd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            PdfRenderer(fd).use { renderer ->
                if (pageIndex !in 0 until renderer.pageCount) return null
                renderer.openPage(pageIndex).use { page ->
                    val scale = min(
                        targetWidth.toFloat() / page.width.coerceAtLeast(1).toFloat(),
                        2.0f
                    )
                    val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                    val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    canvas.drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
        } finally {
            fd.close()
        }
    }

    private fun stitchBitmapsVertically(pages: List<Bitmap>, maxWidth: Int): Bitmap {
        val normalizedSizes = pages.map { bmp ->
            val scale = maxWidth.toFloat() / bmp.width.coerceAtLeast(1).toFloat()
            val w = maxWidth
            val h = (bmp.height * scale).roundToInt().coerceAtLeast(1)
            w to h
        }
        val gap = 16
        val rawTotalH = normalizedSizes.sumOf { it.second } + gap * (pages.size - 1)
        val globalScale = if (rawTotalH > MAX_MERGED_IMAGE_HEIGHT) {
            MAX_MERGED_IMAGE_HEIGHT.toFloat() / rawTotalH.toFloat()
        } else {
            1f
        }
        val outW = (maxWidth * globalScale).roundToInt().coerceAtLeast(1)
        val outH = (rawTotalH * globalScale).roundToInt().coerceAtLeast(1)

        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

        var y = 0f
        pages.forEachIndexed { idx, bmp ->
            val drawH = normalizedSizes[idx].second * globalScale
            canvas.drawBitmap(bmp, null, RectF(0f, y, outW.toFloat(), y + drawH), paint)
            y += drawH + gap * globalScale
        }
        return result
    }

    private fun decodeBitmapWithExif(file: File, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim * 1.5 ||
            bounds.outHeight / sampleSize > maxDim * 1.5
        ) {
            sampleSize *= 2
        }

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }

        val rotated = if (!matrix.isIdentity) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val longest = maxOf(rotated.width, rotated.height)
        return if (longest > maxDim) {
            val scale = maxDim.toFloat() / longest.toFloat()
            val nw = (rotated.width * scale).roundToInt().coerceAtLeast(1)
            val nh = (rotated.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rotated, nw, nh, true).also {
                if (it != rotated) rotated.recycle()
            }
        } else {
            rotated
        }
    }

    private fun saveBitmap(bitmap: Bitmap, format: FileFormat, outputFile: File) {
        outputFile.parentFile?.mkdirs()
        val source = if (format == FileFormat.JPG) {
            // Ensure white background behind transparent PNGs
            val opaque = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val c = Canvas(opaque)
            c.drawColor(Color.WHITE)
            c.drawBitmap(bitmap, 0f, 0f, null)
            opaque
        } else {
            bitmap
        }
        try {
            val compressFormat = when (format) {
                FileFormat.PNG -> Bitmap.CompressFormat.PNG
                FileFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                else -> Bitmap.CompressFormat.JPEG
            }
            val quality = if (format == FileFormat.PNG) 100 else 90
            FileOutputStream(outputFile).use { out ->
                source.compress(compressFormat, quality, out)
            }
        } finally {
            if (source !== bitmap) source.recycle()
        }
    }

    private fun bitmapToJpegBytes(bitmap: Bitmap, quality: Int): ByteArray {
        val opaque = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(opaque)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        return try {
            ByteArrayOutputStream().use { out ->
                opaque.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray()
            }
        } finally {
            opaque.recycle()
        }
    }

    private fun readTextUtf8(file: File): String {
        val raw = file.readText(Charsets.UTF_8)
        return raw.removePrefix("\uFEFF")
    }

    private fun uniqueFile(dir: File, baseName: String, ext: String): File {
        dir.mkdirs()
        var candidate = File(dir, "$baseName.$ext")
        var counter = 1
        while (candidate.exists()) {
            counter++
            candidate = File(dir, "${baseName}_$counter.$ext")
        }
        return candidate
    }

    private fun toConvertedItem(file: File, format: FileFormat): ConvertedFileItem {
        return ConvertedFileItem(
            name = file.name,
            file = file,
            format = format,
            sizeBytes = file.length()
        )
    }
}
