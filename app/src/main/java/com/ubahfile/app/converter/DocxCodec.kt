package com.ubahfile.app.converter

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

sealed class DocxBlock {
    data class Paragraph(
        val text: String,
        val isHeading: Boolean = false,
        val headingLevel: Int = 0,
        val isBold: Boolean = false
    ) : DocxBlock()

    data class ImageBlock(
        val jpegBytes: ByteArray,
        val widthPx: Int,
        val heightPx: Int
    ) : DocxBlock() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ImageBlock) return false
            return widthPx == other.widthPx &&
                heightPx == other.heightPx &&
                jpegBytes.contentEquals(other.jpegBytes)
        }

        override fun hashCode(): Int {
            var result = jpegBytes.contentHashCode()
            result = 31 * result + widthPx
            result = 31 * result + heightPx
            return result
        }
    }
}

object DocxCodec {
    private const val MAX_WIDTH_EMU = 5486400L // ~6.0 inches inside A4 margins
    private const val EMU_PER_PX = 9525L

    fun readDocx(file: File): List<DocxBlock> {
        val blocks = mutableListOf<DocxBlock>()
        ZipFile(file).use { zip ->
            val docEntry = zip.getEntry("word/document.xml") ?: return emptyList()
            val rels = readRelationships(zip)
            val docXml = zip.getInputStream(docEntry).use { it.readBytes() }
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching {
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                }
            }
            val document = factory.newDocumentBuilder().parse(ByteArrayInputStream(docXml))
            val bodies = document.getElementsByTagNameNS("*", "body")
            val body = if (bodies.length > 0) bodies.item(0) else document.documentElement

            val children = body.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i)
                if (node.nodeType != Node.ELEMENT_NODE) continue
                val localName = node.localName ?: node.nodeName.substringAfter(':')
                when (localName) {
                    "p" -> parseParagraph(node as Element, zip, rels, blocks)
                    "tbl" -> parseTable(node as Element, blocks)
                }
            }
        }
        return blocks
    }

    private fun readRelationships(zip: ZipFile): Map<String, String> {
        val relsEntry = zip.getEntry("word/_rels/document.xml.rels") ?: return emptyMap()
        val map = mutableMapOf<String, String>()
        runCatching {
            val bytes = zip.getInputStream(relsEntry).use { it.readBytes() }
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching {
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                }
            }
            val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
            val nodes = doc.getElementsByTagNameNS("*", "Relationship")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val id = el.getAttribute("Id")
                val target = el.getAttribute("Target")
                if (id.isNotBlank() && target.isNotBlank()) {
                    map[id] = target
                }
            }
        }
        return map
    }

    private fun parseParagraph(
        p: Element,
        zip: ZipFile,
        rels: Map<String, String>,
        out: MutableList<DocxBlock>
    ) {
        var headingLevel = 0
        var hasBoldRun = false
        val textBuilder = StringBuilder()

        val pPr = firstChildByLocalName(p, "pPr")
        if (pPr != null) {
            val pStyle = firstChildByLocalName(pPr, "pStyle")
            val styleVal = pStyle?.getAttributeNS("*", "val")
                ?.ifBlank { pStyle.getAttribute("w:val") }
                .orEmpty()
            val match = Regex("(?i)heading\\s*([1-6])").find(styleVal)
            if (match != null) {
                headingLevel = match.groupValues[1].toIntOrNull() ?: 1
            } else if (styleVal.equals("Title", ignoreCase = true)) {
                headingLevel = 1
            }
        }

        val pendingImages = mutableListOf<DocxBlock.ImageBlock>()

        fun walk(node: Node) {
            if (node.nodeType != Node.ELEMENT_NODE) return
            val el = node as Element
            val local = el.localName ?: el.nodeName.substringAfter(':')
            when (local) {
                "t" -> textBuilder.append(el.textContent)
                "tab" -> textBuilder.append('\t')
                "br", "cr" -> textBuilder.append('\n')
                "rPr" -> {
                    val bEl = firstChildByLocalName(el, "b")
                    if (bEl != null) {
                        val v = bEl.getAttributeNS("*", "val").ifBlank { bEl.getAttribute("w:val") }
                        if (v != "0" && !v.equals("false", ignoreCase = true)) {
                            hasBoldRun = true
                        }
                    }
                }
                "blip" -> {
                    val embedId = el.getAttributeNS(
                        "http://schemas.openxmlformats.org/officeDocument/2006/relationships",
                        "embed"
                    ).ifBlank { el.getAttribute("r:embed") }
                    val target = rels[embedId]
                    if (!target.isNullOrBlank()) {
                        val normalizedPath = when {
                            target.startsWith("/") -> target.removePrefix("/")
                            target.startsWith("word/") -> target
                            else -> "word/${target.removePrefix("./")}"
                        }
                        val imgEntry = zip.getEntry(normalizedPath)
                        if (imgEntry != null) {
                            val bytes = zip.getInputStream(imgEntry).use { it.readBytes() }
                            if (bytes.isNotEmpty()) {
                                val (w, h) = readImageDimensionsFromXml(p)
                                pendingImages.add(DocxBlock.ImageBlock(bytes, w, h))
                            }
                        }
                    }
                }
                else -> {
                    val ch = el.childNodes
                    for (i in 0 until ch.length) walk(ch.item(i))
                }
            }
        }

        val children = p.childNodes
        for (i in 0 until children.length) walk(children.item(i))

        val text = textBuilder.toString().trimEnd()
        if (text.isNotEmpty()) {
            out.add(
                DocxBlock.Paragraph(
                    text = text,
                    isHeading = headingLevel > 0,
                    headingLevel = headingLevel,
                    isBold = headingLevel > 0 || hasBoldRun
                )
            )
        }
        out.addAll(pendingImages)
    }

    private fun readImageDimensionsFromXml(p: Element): Pair<Int, Int> {
        val extents = p.getElementsByTagNameNS("*", "extent")
        if (extents.length > 0) {
            val el = extents.item(0) as? Element
            val cx = el?.getAttribute("cx")?.toLongOrNull() ?: 0L
            val cy = el?.getAttribute("cy")?.toLongOrNull() ?: 0L
            if (cx > 0 && cy > 0) {
                val w = (cx / EMU_PER_PX).toInt().coerceAtLeast(1)
                val h = (cy / EMU_PER_PX).toInt().coerceAtLeast(1)
                return w to h
            }
        }
        return 800 to 600
    }

    private fun parseTable(tbl: Element, out: MutableList<DocxBlock>) {
        val rows = tbl.childNodes
        for (i in 0 until rows.length) {
            val rowNode = rows.item(i)
            if (rowNode.nodeType != Node.ELEMENT_NODE) continue
            val local = rowNode.localName ?: rowNode.nodeName.substringAfter(':')
            if (local != "tr") continue
            val cellTexts = mutableListOf<String>()
            val cells = rowNode.childNodes
            for (j in 0 until cells.length) {
                val cellNode = cells.item(j)
                if (cellNode.nodeType != Node.ELEMENT_NODE) continue
                val cellLocal = cellNode.localName ?: cellNode.nodeName.substringAfter(':')
                if (cellLocal != "tc") continue
                val sb = StringBuilder()
                val textNodes = (cellNode as Element).getElementsByTagNameNS("*", "t")
                for (k in 0 until textNodes.length) {
                    sb.append(textNodes.item(k).textContent)
                }
                cellTexts.add(sb.toString().trim())
            }
            val joined = cellTexts.joinToString("  |  ").trim()
            if (joined.isNotEmpty()) {
                out.add(DocxBlock.Paragraph(text = joined))
            }
        }
    }

    private fun firstChildByLocalName(parent: Element, localName: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                val name = child.localName ?: child.nodeName.substringAfter(':')
                if (name == localName) return child as Element
            }
        }
        return null
    }

    fun writeDocx(outputFile: File, blocks: List<DocxBlock>) {
        outputFile.parentFile?.mkdirs()

        val images = mutableListOf<Triple<String, String, DocxBlock.ImageBlock>>()
        var imageCounter = 0
        val bodyXml = StringBuilder()

        blocks.forEachIndexed { idx, block ->
            when (block) {
                is DocxBlock.Paragraph -> {
                    val lines = block.text.split('\n')
                    bodyXml.append("<w:p>")
                    if (block.isHeading) {
                        val level = block.headingLevel.coerceIn(1, 3)
                        bodyXml.append("<w:pPr><w:pStyle w:val=\"Heading$level\"/></w:pPr>")
                    }
                    bodyXml.append("<w:r>")
                    bodyXml.append("<w:rPr>")
                    if (block.isBold || block.isHeading) {
                        bodyXml.append("<w:b/>")
                    }
                    val sizeHalfPt = when {
                        block.isHeading && block.headingLevel <= 1 -> 34
                        block.isHeading && block.headingLevel == 2 -> 28
                        block.isHeading -> 24
                        else -> 22
                    }
                    bodyXml.append("<w:sz w:val=\"$sizeHalfPt\"/><w:szCs w:val=\"$sizeHalfPt\"/>")
                    bodyXml.append("</w:rPr>")
                    lines.forEachIndexed { lineIdx, line ->
                        if (lineIdx > 0) bodyXml.append("<w:br/>")
                        bodyXml.append("<w:t xml:space=\"preserve\">")
                        bodyXml.append(escapeXml(line))
                        bodyXml.append("</w:t>")
                    }
                    bodyXml.append("</w:r></w:p>")
                }
                is DocxBlock.ImageBlock -> {
                    imageCounter++
                    val rId = "rIdImg$imageCounter"
                    val mediaName = "image$imageCounter.jpg"
                    images.add(Triple(rId, mediaName, block))

                    val safeW = block.widthPx.coerceAtLeast(1).toLong()
                    val safeH = block.heightPx.coerceAtLeast(1).toLong()
                    val rawW = safeW * EMU_PER_PX
                    val rawH = safeH * EMU_PER_PX
                    val (cx, cy) = if (rawW > MAX_WIDTH_EMU) {
                        val scale = MAX_WIDTH_EMU.toDouble() / rawW.toDouble()
                        MAX_WIDTH_EMU to (rawH * scale).toLong().coerceAtLeast(1L)
                    } else {
                        rawW to rawH
                    }
                    val docPrId = idx + 1

                    bodyXml.append(
                        """<w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:drawing>""" +
                            """<wp:inline distT="0" distB="0" distL="0" distR="0">""" +
                            """<wp:extent cx="$cx" cy="$cy"/>""" +
                            """<wp:docPr id="$docPrId" name="Gambar $imageCounter"/>""" +
                            """<wp:cNvGraphicFramePr><a:graphicFrameLocks xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" noChangeAspect="1"/></wp:cNvGraphicFramePr>""" +
                            """<a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">""" +
                            """<a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">""" +
                            """<pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">""" +
                            """<pic:nvPicPr><pic:cNvPr id="$docPrId" name="$mediaName"/><pic:cNvPicPr/></pic:nvPicPr>""" +
                            """<pic:blipFill><a:blip r:embed="$rId"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>""" +
                            """<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm>""" +
                            """<a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>""" +
                            """</pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>"""
                    )
                }
            }
        }

        if (blocks.isEmpty()) {
            bodyXml.append("<w:p><w:r><w:t></w:t></w:r></w:p>")
        }

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">
  <w:body>
    $bodyXml
    <w:sectPr>
      <w:pgSz w:w="11906" w:h="16838"/>
      <w:pgMar w:top="1080" w:right="1080" w:bottom="1080" w:left="1080" w:header="708" w:footer="708" w:gutter="0"/>
    </w:sectPr>
  </w:body>
</w:document>"""

        val contentTypesXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            if (images.isNotEmpty()) {
                append("""<Default Extension="jpg" ContentType="image/jpeg"/>""")
            }
            append("""<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""")
            append("""<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>""")
            append("""</Types>""")
        }

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docRelsXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            append("""<Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
            images.forEach { (rId, mediaName, _) ->
                append("""<Relationship Id="$rId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/$mediaName"/>""")
            }
            append("""</Relationships>""")
        }

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
    <w:rPr>
      <w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/>
      <w:sz w:val="22"/>
      <w:szCs w:val="22"/>
    </w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading1">
    <w:name w:val="heading 1"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:spacing w:before="240" w:after="100"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="34"/><w:szCs w:val="34"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading2">
    <w:name w:val="heading 2"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:spacing w:before="200" w:after="80"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="28"/><w:szCs w:val="28"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading3">
    <w:name w:val="heading 3"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:spacing w:before="160" w:after="60"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="24"/><w:szCs w:val="24"/></w:rPr>
  </w:style>
</w:styles>"""

        ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
            writeZipText(zip, "[Content_Types].xml", contentTypesXml)
            writeZipText(zip, "_rels/.rels", rootRelsXml)
            writeZipText(zip, "word/document.xml", documentXml)
            writeZipText(zip, "word/_rels/document.xml.rels", docRelsXml)
            writeZipText(zip, "word/styles.xml", stylesXml)
            images.forEach { (_, mediaName, block) ->
                zip.putNextEntry(ZipEntry("word/media/$mediaName"))
                zip.write(block.jpegBytes)
                zip.closeEntry()
            }
        }
    }

    private fun writeZipText(zip: ZipOutputStream, entryName: String, content: String) {
        zip.putNextEntry(ZipEntry(entryName))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    internal fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length + 16)
        for (ch in input) {
            val code = ch.code
            // Strip illegal XML 1.0 control characters
            val valid = code == 0x9 || code == 0xA || code == 0xD ||
                (code in 0x20..0xD7FF) || (code in 0xE000..0xFFFD)
            if (!valid) continue
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
