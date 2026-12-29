package com.ubahfile.app

import com.ubahfile.app.converter.DocxBlock
import com.ubahfile.app.converter.DocxCodec
import com.ubahfile.app.converter.FileConverterEngine
import com.ubahfile.app.model.FileFormat
import com.ubahfile.app.model.InputFileItem
import com.ubahfile.app.model.MultiFileMode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocxCodecAndFormatTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun docxRoundTrip_preservesHeadingsParagraphsSpecialCharsAndImage() {
        val output = tempFolder.newFile("sample.docx")
        val fakeJpeg = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
            0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01,
            0xFF.toByte(), 0xD9.toByte()
        )
        val inputBlocks = listOf(
            DocxBlock.Paragraph(
                text = "Judul Laporan & Ringkasan",
                isHeading = true,
                headingLevel = 1,
                isBold = true
            ),
            DocxBlock.Paragraph(
                text = "Nilai < 10 & > 2 dengan \"tanda kutip\" dan 'petik satu'.",
                isBold = false
            ),
            DocxBlock.Paragraph(
                text = "Baris pertama\nBaris kedua",
                isBold = true
            ),
            DocxBlock.ImageBlock(
                jpegBytes = fakeJpeg,
                widthPx = 640,
                heightPx = 480
            )
        )

        DocxCodec.writeDocx(output, inputBlocks)
        assertTrue(output.exists() && output.length() > 0L)

        val readBack = DocxCodec.readDocx(output)
        assertEquals(4, readBack.size)

        val p0 = readBack[0] as DocxBlock.Paragraph
        assertEquals("Judul Laporan & Ringkasan", p0.text)
        assertTrue(p0.isHeading)
        assertEquals(1, p0.headingLevel)
        assertTrue(p0.isBold)

        val p1 = readBack[1] as DocxBlock.Paragraph
        assertEquals("Nilai < 10 & > 2 dengan \"tanda kutip\" dan 'petik satu'.", p1.text)
        assertFalse(p1.isHeading)

        val p2 = readBack[2] as DocxBlock.Paragraph
        assertEquals("Baris pertama\nBaris kedua", p2.text)
        assertTrue(p2.isBold)

        val img = readBack[3] as DocxBlock.ImageBlock
        assertArrayEquals(fakeJpeg, img.jpegBytes)
        assertTrue(img.widthPx > 0 && img.heightPx > 0)
    }

    @Test
    fun fileFormatDetect_byExtensionMimeAndMagicBytes() {
        assertEquals(FileFormat.PDF, FileFormat.detect("surat.PDF", null, null))
        assertEquals(FileFormat.DOCX, FileFormat.detect("laporan.docx", null, null))
        assertEquals(FileFormat.JPG, FileFormat.detect("foto.jpeg", null, null))
        assertEquals(FileFormat.PNG, FileFormat.detect("logo.png", null, null))
        assertEquals(FileFormat.WEBP, FileFormat.detect("stiker.webp", null, null))
        assertEquals(FileFormat.TXT, FileFormat.detect("catatan.txt", null, null))

        assertEquals(FileFormat.PDF, FileFormat.detect("tanpa_ekstensi", "application/pdf", null))
        assertEquals(
            FileFormat.DOCX,
            FileFormat.detect(
                "doc",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                null
            )
        )
        assertEquals(FileFormat.JPG, FileFormat.detect("img", "image/jpeg", null))
        assertEquals(FileFormat.TXT, FileFormat.detect("readme", "text/plain", null))

        val pdfFile = tempFolder.newFile("mystery1")
        pdfFile.writeBytes("%PDF-1.7\n".toByteArray(Charsets.US_ASCII))
        assertEquals(FileFormat.PDF, FileFormat.detect("mystery1", null, pdfFile))

        val jpgFile = tempFolder.newFile("mystery2")
        jpgFile.writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()))
        assertEquals(FileFormat.JPG, FileFormat.detect("mystery2", null, jpgFile))

        val pngFile = tempFolder.newFile("mystery3")
        pngFile.writeBytes(
            byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        )
        assertEquals(FileFormat.PNG, FileFormat.detect("mystery3", null, pngFile))

        val webpFile = tempFolder.newFile("mystery4")
        webpFile.writeBytes("RIFF1234WEBP".toByteArray(Charsets.US_ASCII))
        assertEquals(FileFormat.WEBP, FileFormat.detect("mystery4", null, webpFile))

        val docxFile = tempFolder.newFile("mystery5")
        ZipOutputStream(FileOutputStream(docxFile)).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write("<w:document/>".toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        assertEquals(FileFormat.DOCX, FileFormat.detect("mystery5", null, docxFile))
    }

    @Test
    fun availableTargetFormats_respectsSingleMergeSeparateAndImageOnly() {
        val dummy = tempFolder.newFile("dummy.bin")
        fun item(id: String, fmt: FileFormat) = InputFileItem(
            id = id,
            name = "$id.${fmt.extension}",
            localFile = dummy,
            sizeBytes = 100L,
            detectedFormat = fmt,
            selected = true
        )

        // Single PDF -> excludes PDF, includes DOCX, JPG, PNG, WEBP, TXT
        val singlePdf = FileConverterEngine.availableTargetFormats(
            listOf(item("1", FileFormat.PDF)),
            MultiFileMode.SEPARATE
        )
        assertFalse(FileFormat.PDF in singlePdf)
        assertTrue(FileFormat.DOCX in singlePdf)
        assertTrue(FileFormat.TXT in singlePdf)

        // Single JPG -> excludes JPG and TXT (image-only)
        val singleJpg = FileConverterEngine.availableTargetFormats(
            listOf(item("1", FileFormat.JPG)),
            MultiFileMode.SEPARATE
        )
        assertFalse(FileFormat.JPG in singleJpg)
        assertFalse(FileFormat.TXT in singleJpg)
        assertTrue(FileFormat.PDF in singleJpg)
        assertTrue(FileFormat.PNG in singleJpg)

        // Multiple PDFs in MERGE mode -> keeps PDF so user can merge PDFs into 1 PDF
        val mergePdfs = FileConverterEngine.availableTargetFormats(
            listOf(item("1", FileFormat.PDF), item("2", FileFormat.PDF)),
            MultiFileMode.MERGE
        )
        assertTrue(FileFormat.PDF in mergePdfs)
        assertTrue(FileFormat.DOCX in mergePdfs)

        // Multiple PDFs in SEPARATE mode -> excludes PDF (all files already PDF)
        val sepPdfs = FileConverterEngine.availableTargetFormats(
            listOf(item("1", FileFormat.PDF), item("2", FileFormat.PDF)),
            MultiFileMode.SEPARATE
        )
        assertFalse(FileFormat.PDF in sepPdfs)
        assertTrue(FileFormat.DOCX in sepPdfs)

        // Multiple mixed JPG + PDF in SEPARATE mode -> keeps PDF, JPG, and TXT
        val sepMixed = FileConverterEngine.availableTargetFormats(
            listOf(item("1", FileFormat.JPG), item("2", FileFormat.PDF)),
            MultiFileMode.SEPARATE
        )
        assertTrue(FileFormat.PDF in sepMixed)
        assertTrue(FileFormat.JPG in sepMixed)
        assertTrue(FileFormat.TXT in sepMixed)
    }
}
