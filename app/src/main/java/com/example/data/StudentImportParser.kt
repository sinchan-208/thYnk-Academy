package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.model.Batch
import com.example.model.Student
import com.example.model.StudentAttendanceRecord
import com.example.model.StudentAttendanceStatus
import com.example.model.WeeklyTestScore
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.Inflater
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs

data class ParsedImportResult(
    val fileName: String,
    val sourceFormat: String,
    val batches: List<Batch>,
    val students: List<Student>,
    val weeklyScores: List<WeeklyTestScore>,
    val studentAttendance: List<StudentAttendanceRecord>,
    val warnings: List<String> = emptyList()
)

object StudentImportParser {

    fun parseUri(
        context: Context,
        uri: Uri,
        existingBatches: List<Batch>,
        existingStudents: List<Student>
    ): ParsedImportResult {
        val fileName = resolveFileName(context, uri)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Unable to read selected file.")
        return parseBytes(
            fileName = fileName,
            bytes = bytes,
            existingBatches = existingBatches,
            existingStudents = existingStudents
        )
    }

    fun parseBytes(
        fileName: String,
        bytes: ByteArray,
        existingBatches: List<Batch>,
        existingStudents: List<Student>
    ): ParsedImportResult {
        val lower = fileName.lowercase(Locale.ROOT)
        val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        val isPdf = lower.endsWith(".pdf") || (bytes.size >= 4 && bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "%PDF")

        return when {
            isPdf -> parsePdf(fileName, bytes, existingBatches, existingStudents)
            isZip || lower.endsWith(".xlsx") -> parseXlsx(fileName, bytes, existingBatches, existingStudents)
            lower.endsWith(".csv") || lower.endsWith(".tsv") || lower.endsWith(".txt") -> {
                val text = bytes.toString(Charsets.UTF_8)
                val rows = parseDelimitedText(text)
                buildResultFromSheets(
                    fileName = fileName,
                    sourceFormat = "CSV",
                    sheets = listOf(fileName.substringBeforeLast('.') to rows),
                    existingBatches = existingBatches,
                    existingStudents = existingStudents
                )
            }
            else -> {
                // Fallback attempt: try XLSX zip first, then delimited text
                if (isZip) {
                    parseXlsx(fileName, bytes, existingBatches, existingStudents)
                } else {
                    val text = bytes.toString(Charsets.UTF_8)
                    val rows = parseDelimitedText(text)
                    buildResultFromSheets(
                        fileName = fileName,
                        sourceFormat = "Spreadsheet",
                        sheets = listOf(fileName.substringBeforeLast('.') to rows),
                        existingBatches = existingBatches,
                        existingStudents = existingStudents
                    )
                }
            }
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                val name = cursor.getString(idx)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "import.xlsx"
    }

    // ==================== XLSX PARSER (ZipInputStream + XmlPullParser) ====================

    private fun parseXlsx(
        fileName: String,
        bytes: ByteArray,
        existingBatches: List<Batch>,
        existingStudents: List<Student>
    ): ParsedImportResult {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings) ?: emptyList()
        val rels = entries["xl/_rels/workbook.xml.rels"]?.let(::parseWorkbookRels) ?: emptyMap()
        val sheetRefs = entries["xl/workbook.xml"]?.let(::parseWorkbookSheets) ?: emptyList()

        val sheets = mutableListOf<Pair<String, List<List<String>>>>()
        if (sheetRefs.isNotEmpty()) {
            for ((sheetName, rId) in sheetRefs) {
                val target = rels[rId] ?: continue
                val normalizedPath = when {
                    target.startsWith("/") -> target.drop(1)
                    target.startsWith("xl/") -> target
                    else -> "xl/$target"
                }
                val sheetBytes = entries[normalizedPath] ?: continue
                sheets.add(sheetName to parseWorksheetXml(sheetBytes, sharedStrings))
            }
        }

        if (sheets.isEmpty()) {
            // Fallback: scan xl/worksheets/sheet*.xml
            entries.keys.filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
                .sorted()
                .forEachIndexed { idx, path ->
                    val sheetBytes = entries[path] ?: return@forEachIndexed
                    sheets.add("Sheet ${idx + 1}" to parseWorksheetXml(sheetBytes, sharedStrings))
                }
        }

        return buildResultFromSheets(
            fileName = fileName,
            sourceFormat = "Excel (.xlsx)",
            sheets = sheets,
            existingBatches = existingBatches,
            existingStudents = existingStudents
        )
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val doc = parseXmlDocument(xmlBytes)
        val result = mutableListOf<String>()
        val nodes = doc.documentElement.childNodes
        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            if (node.nodeType == Node.ELEMENT_NODE && localName(node.nodeName) == "si") {
                val sb = StringBuilder()
                collectTextByLocalTag(node, "t", sb)
                result.add(sb.toString())
            }
        }
        return result
    }

    private fun parseWorkbookRels(xmlBytes: ByteArray): Map<String, String> {
        val doc = parseXmlDocument(xmlBytes)
        val map = mutableMapOf<String, String>()
        val elements = doc.getElementsByTagName("*")
        for (i in 0 until elements.length) {
            val el = elements.item(i) as? Element ?: continue
            if (localName(el.nodeName) == "Relationship") {
                val id = el.getAttribute("Id")
                val target = el.getAttribute("Target")
                if (id.isNotBlank() && target.isNotBlank()) {
                    map[id] = target
                }
            }
        }
        return map
    }

    private fun parseWorkbookSheets(xmlBytes: ByteArray): List<Pair<String, String>> {
        val doc = parseXmlDocument(xmlBytes)
        val list = mutableListOf<Pair<String, String>>()
        val elements = doc.getElementsByTagName("*")
        for (i in 0 until elements.length) {
            val el = elements.item(i) as? Element ?: continue
            if (localName(el.nodeName) == "sheet") {
                val name = el.getAttribute("name").ifBlank { "Sheet" }
                var rId = ""
                val attrs = el.attributes
                for (a in 0 until attrs.length) {
                    val attr = attrs.item(a)
                    if (localName(attr.nodeName) == "id") {
                        rId = attr.nodeValue ?: ""
                        break
                    }
                }
                if (rId.isNotBlank()) {
                    list.add(name to rId)
                }
            }
        }
        return list
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = parseXmlDocument(xmlBytes)
        val rows = mutableListOf<List<String>>()
        val allElements = doc.getElementsByTagName("*")

        for (i in 0 until allElements.length) {
            val rowEl = allElements.item(i) as? Element ?: continue
            if (localName(rowEl.nodeName) != "row") continue

            val currentRow = mutableMapOf<Int, String>()
            val children = rowEl.childNodes
            for (j in 0 until children.length) {
                val cellEl = children.item(j) as? Element ?: continue
                if (localName(cellEl.nodeName) != "c") continue

                val ref = cellEl.getAttribute("r")
                val colIdx = columnRefToIndex(ref, currentRow.size)
                val cellType = cellEl.getAttribute("t")

                val raw = if (cellType == "inlineStr") {
                    val sb = StringBuilder()
                    collectTextByLocalTag(cellEl, "t", sb)
                    sb.toString().trim()
                } else {
                    val vText = findDirectOrChildText(cellEl, "v").trim()
                    if (vText.isNotEmpty()) {
                        vText
                    } else {
                        val sb = StringBuilder()
                        collectTextByLocalTag(cellEl, "t", sb)
                        sb.toString().trim()
                    }
                }

                val decoded = when (cellType) {
                    "s" -> {
                        val idx = raw.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx].trim() else raw
                    }
                    "b" -> if (raw == "1") "TRUE" else "FALSE"
                    else -> raw
                }
                if (decoded.isNotEmpty()) {
                    currentRow[colIdx] = decoded
                }
            }

            if (currentRow.isNotEmpty()) {
                val maxCol = currentRow.keys.maxOrNull() ?: 0
                val rowList = (0..maxCol).map { currentRow[it] ?: "" }
                if (rowList.any { it.isNotBlank() }) {
                    rows.add(rowList)
                }
            }
        }
        return rows
    }

    private fun parseXmlDocument(xmlBytes: ByteArray): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            try {
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            } catch (_: Exception) {
            }
            try {
                setFeature("http://xml.org/sax/features/external-general-entities", false)
            } catch (_: Exception) {
            }
            try {
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            } catch (_: Exception) {
            }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
    }

    private fun collectTextByLocalTag(node: Node, targetTag: String, sb: StringBuilder) {
        if (node.nodeType == Node.ELEMENT_NODE && localName(node.nodeName) == targetTag) {
            sb.append(node.textContent ?: "")
            return
        }
        val children = node.childNodes
        for (i in 0 until children.length) {
            collectTextByLocalTag(children.item(i), targetTag, sb)
        }
    }

    private fun findDirectOrChildText(parent: Element, targetTag: String): String {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE && localName(child.nodeName) == targetTag) {
                return child.textContent ?: ""
            }
        }
        return ""
    }

    private fun columnRefToIndex(ref: String, fallback: Int): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase(Locale.ROOT)
        if (letters.isEmpty()) return fallback
        var col = 0
        for (ch in letters) {
            col = col * 26 + (ch - 'A' + 1)
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun localName(raw: String?): String = raw?.substringAfterLast(':') ?: ""

    // ==================== DELIMITED CSV / TSV PARSER ====================

    private fun parseDelimitedText(text: String): List<List<String>> {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val first = lines.first()
        val delimiter = if (first.count { it == '\t' } > first.count { it == ',' }) '\t' else ','
        return lines.map { line -> parseCsvLine(line, delimiter) }
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    out.add(cur.toString().trim())
                    cur.setLength(0)
                }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString().trim())
        return out
    }

    // ==================== PURE-KOTLIN PDF PARSER ====================

    private data class PdfToken(val x: Float, val y: Float, val text: String)

    private fun parsePdf(
        fileName: String,
        bytes: ByteArray,
        existingBatches: List<Batch>,
        existingStudents: List<Student>
    ): ParsedImportResult {
        val objects = extractPdfObjects(bytes)
        val cmaps = mutableListOf<Map<Int, String>>()
        val contentStreams = mutableListOf<ByteArray>()

        for ((_, objBytes) in objects) {
            val headerSlice = objBytes.copyOfRange(0, minOf(objBytes.size, 600)).toString(Charsets.ISO_8859_1)
            val streamData = extractPdfStream(objBytes, headerSlice) ?: continue
            val textStream = streamData.toString(Charsets.ISO_8859_1)
            if (textStream.contains("begincmap") || textStream.contains("beginbfchar") || textStream.contains("beginbfrange")) {
                cmaps.add(parseToUnicodeCmap(textStream))
            } else if (textStream.contains("BT") && textStream.contains("ET")) {
                contentStreams.add(streamData)
            }
        }

        val mergedCmap = mutableMapOf<Int, String>()
        cmaps.forEach { mergedCmap.putAll(it) }

        val allLines = mutableListOf<List<String>>()
        for (stream in contentStreams) {
            val tokens = extractPdfTextTokens(stream, mergedCmap)
            val rows = groupPdfTokensIntoRows(tokens)
            allLines.addAll(rows)
        }

        return buildResultFromSheets(
            fileName = fileName,
            sourceFormat = "PDF",
            sheets = listOf(fileName.substringBeforeLast('.') to allLines),
            existingBatches = existingBatches,
            existingStudents = existingStudents
        )
    }

    private fun extractPdfObjects(bytes: ByteArray): List<Pair<Int, ByteArray>> {
        val latin = bytes.toString(Charsets.ISO_8859_1)
        val objPattern = Regex("""(\d+)\s+\d+\s+obj\b""")
        val matches = objPattern.findAll(latin).toList()
        val results = mutableListOf<Pair<Int, ByteArray>>()
        for (idx in matches.indices) {
            val m = matches[idx]
            val objId = m.groupValues[1].toIntOrNull() ?: continue
            val start = m.range.last + 1
            val searchLimit = if (idx + 1 < matches.size) matches[idx + 1].range.first else bytes.size
            val endIdx = latin.indexOf("endobj", startIndex = start).let {
                if (it in start..searchLimit) it else searchLimit
            }
            if (endIdx > start) {
                results.add(objId to bytes.copyOfRange(start, endIdx))
            }
        }
        return results
    }

    private fun extractPdfStream(objBytes: ByteArray, header: String): ByteArray? {
        val latin = objBytes.toString(Charsets.ISO_8859_1)
        val streamKeyword = latin.indexOf("stream")
        if (streamKeyword < 0) return null
        var dataStart = streamKeyword + "stream".length
        if (dataStart < objBytes.size && objBytes[dataStart] == '\r'.code.toByte()) dataStart++
        if (dataStart < objBytes.size && objBytes[dataStart] == '\n'.code.toByte()) dataStart++

        val lengthMatch = Regex("""/Length\s+(\d+)""").find(header)
        val declaredLen = lengthMatch?.groupValues?.get(1)?.toIntOrNull()
        val rawSlice = if (declaredLen != null && dataStart + declaredLen <= objBytes.size) {
            objBytes.copyOfRange(dataStart, dataStart + declaredLen)
        } else {
            val endStream = latin.indexOf("endstream", startIndex = dataStart)
            if (endStream <= dataStart) return null
            objBytes.copyOfRange(dataStart, endStream)
        }

        return if (header.contains("/FlateDecode")) {
            inflateBytes(rawSlice)
        } else {
            rawSlice
        }
    }

    private fun inflateBytes(compressed: ByteArray): ByteArray? {
        return try {
            val inflater = Inflater()
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput()) break
                    if (inflater.needsDictionary()) break
                } else {
                    out.write(buf, 0, count)
                }
            }
            inflater.end()
            out.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    private fun parseToUnicodeCmap(cmapText: String): Map<Int, String> {
        val map = mutableMapOf<Int, String>()
        val bfcharBlock = Regex("""beginbfchar(.*?)endbfchar""", RegexOption.DOT_MATCHES_ALL)
        for (block in bfcharBlock.findAll(cmapText)) {
            val linePattern = Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>""")
            for (m in linePattern.findAll(block.groupValues[1])) {
                val cid = m.groupValues[1].toIntOrNull(16) ?: continue
                val uni = hexToUtf16String(m.groupValues[2])
                map[cid] = uni
            }
        }
        val bfrangeBlock = Regex("""beginbfrange(.*?)endbfrange""", RegexOption.DOT_MATCHES_ALL)
        for (block in bfrangeBlock.findAll(cmapText)) {
            val linePattern = Regex("""<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>""")
            for (m in linePattern.findAll(block.groupValues[1])) {
                val startCid = m.groupValues[1].toIntOrNull(16) ?: continue
                val endCid = m.groupValues[2].toIntOrNull(16) ?: continue
                var target = m.groupValues[3].toIntOrNull(16) ?: continue
                for (cid in startCid..minOf(endCid, startCid + 512)) {
                    map[cid] = String(Character.toChars(target))
                    target++
                }
            }
        }
        return map
    }

    private fun hexToUtf16String(hex: String): String {
        val clean = if (hex.length % 2 != 0) "0$hex" else hex
        val out = StringBuilder()
        var i = 0
        while (i + 3 < clean.length) {
            val code = clean.substring(i, i + 4).toInt(16)
            out.append(code.toChar())
            i += 4
        }
        if (i + 1 < clean.length && clean.length == 2) {
            out.append(clean.toInt(16).toChar())
        }
        return out.toString()
    }

    private fun extractPdfTextTokens(stream: ByteArray, cmap: Map<Int, String>): List<PdfToken> {
        val text = stream.toString(Charsets.ISO_8859_1)
        val tokens = mutableListOf<PdfToken>()
        val btBlocks = Regex("""BT\b(.*?)\bET""", RegexOption.DOT_MATCHES_ALL)
        val tmPattern = Regex("""([+-]?\d*\.?\d+)\s+([+-]?\d*\.?\d+)\s+([+-]?\d*\.?\d+)\s+([+-]?\d*\.?\d+)\s+([+-]?\d*\.?\d+)\s+([+-]?\d*\.?\d+)\s+Tm""")
        val tdPattern = Regex("""([+-]?\d*\.?\d+)\s+([+-]?\d*\.?\d+)\s+T[dD]""")
        val tjHexArray = Regex("""\[(.*?)\]\s*TJ""", RegexOption.DOT_MATCHES_ALL)
        val singleHexTj = Regex("""<([0-9A-Fa-f]+)>\s*Tj""")
        val singleLitTj = Regex("""\(((?:\\.|[^\\)])*)\)\s*Tj""")

        for (block in btBlocks.findAll(text)) {
            val body = block.groupValues[1]
            var curX = 0f
            var curY = 0f
            val ops = body.split('\n', '\r')
            for (line in ops) {
                tmPattern.find(line)?.let { tm ->
                    curX = tm.groupValues[5].toFloatOrNull() ?: curX
                    curY = tm.groupValues[6].toFloatOrNull() ?: curY
                }
                tdPattern.find(line)?.let { td ->
                    curX += td.groupValues[1].toFloatOrNull() ?: 0f
                    curY += td.groupValues[2].toFloatOrNull() ?: 0f
                }
                tjHexArray.findAll(line).forEach { m ->
                    val decoded = decodeTjArray(m.groupValues[1], cmap)
                    if (decoded.isNotBlank()) tokens.add(PdfToken(curX, curY, decoded.trim()))
                }
                singleHexTj.findAll(line).forEach { m ->
                    val decoded = decodeHexGlyphs(m.groupValues[1], cmap)
                    if (decoded.isNotBlank()) tokens.add(PdfToken(curX, curY, decoded.trim()))
                }
                singleLitTj.findAll(line).forEach { m ->
                    val decoded = unescapePdfLiteral(m.groupValues[1])
                    if (decoded.isNotBlank()) tokens.add(PdfToken(curX, curY, decoded.trim()))
                }
            }
        }
        return tokens
    }

    private fun decodeTjArray(inside: String, cmap: Map<Int, String>): String {
        val sb = StringBuilder()
        val hexPart = Regex("""<([0-9A-Fa-f]+)>|\(((?:\\.|[^\\)])*)\)|([+-]?\d*\.?\d+)""")
        for (m in hexPart.findAll(inside)) {
            val hex = m.groupValues[1]
            val lit = m.groupValues[2]
            val kern = m.groupValues[3]
            when {
                hex.isNotEmpty() -> sb.append(decodeHexGlyphs(hex, cmap))
                lit.isNotEmpty() -> sb.append(unescapePdfLiteral(lit))
                kern.isNotEmpty() -> {
                    val kVal = kern.toFloatOrNull() ?: 0f
                    if (kVal < -160f && sb.isNotEmpty() && !sb.last().isWhitespace()) {
                        sb.append(' ')
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun decodeHexGlyphs(hex: String, cmap: Map<Int, String>): String {
        if (cmap.isEmpty()) return hexToAsciiFallback(hex)
        val sb = StringBuilder()
        var i = 0
        while (i + 3 < hex.length) {
            val cid = hex.substring(i, i + 4).toIntOrNull(16)
            if (cid != null && cmap.containsKey(cid)) {
                sb.append(cmap[cid])
            } else if (cid != null && cid in 32..126) {
                sb.append(cid.toChar())
            }
            i += 4
        }
        if (i + 1 < hex.length && hex.length == 2) {
            val cid = hex.toIntOrNull(16)
            if (cid != null) sb.append(cmap[cid] ?: if (cid in 32..126) cid.toChar().toString() else "")
        }
        return sb.toString()
    }

    private fun hexToAsciiFallback(hex: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i + 1 < hex.length) {
            val b = hex.substring(i, i + 2).toIntOrNull(16) ?: 0
            if (b in 32..126) sb.append(b.toChar())
            i += 2
        }
        return sb.toString()
    }

    private fun unescapePdfLiteral(raw: String): String {
        return raw.replace("\\(", "(").replace("\\)", ")").replace("\\\\", "\\")
    }

    private fun groupPdfTokensIntoRows(tokens: List<PdfToken>): List<List<String>> {
        if (tokens.isEmpty()) return emptyList()
        val yValues = tokens.map { it.y }
        // Group tokens within 3.5pt vertically
        val rows = mutableListOf<MutableList<PdfToken>>()
        val sortedByY = tokens.sortedByDescending { it.y }
        val minY = yValues.minOrNull() ?: 0f
        val maxY = yValues.maxOrNull() ?: 0f
        // Handle top-down coordinate systems (where larger y means lower on page) vs standard bottom-up
        val ordered = if (maxY > 400f && sortedByY.take(5).any { it.text.contains("NAME", true) }) {
            sortedByY
        } else {
            tokens.sortedBy { it.y }
        }
        for (tok in ordered) {
            val row = rows.lastOrNull()
            if (row != null && abs(row.first().y - tok.y) <= 4.0f) {
                row.add(tok)
            } else {
                rows.add(mutableListOf(tok))
            }
        }
        return rows.map { row ->
            row.sortedBy { it.x }.map { it.text }.filter { it.isNotBlank() }
        }
    }

    // ==================== UNIFIED SHEET TO DOMAIN MAPPER ====================

    private fun buildResultFromSheets(
        fileName: String,
        sourceFormat: String,
        sheets: List<Pair<String, List<List<String>>>>,
        existingBatches: List<Batch>,
        existingStudents: List<Student>
    ): ParsedImportResult {
        val batchList = existingBatches.toMutableList()
        val studentMap = existingStudents.associateBy { it.id.lowercase(Locale.ROOT) }.toMutableMap()
        val importedStudents = linkedMapOf<String, Student>()
        val importedScores = linkedMapOf<String, WeeklyTestScore>()
        val importedAttendance = linkedMapOf<String, StudentAttendanceRecord>()
        val warnings = mutableListOf<String>()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())

        for ((sheetName, rows) in sheets) {
            if (rows.isEmpty()) continue
            val isMatrixFormat = rows.take(8).any { row ->
                val joined = row.joinToString(" ").uppercase(Locale.ROOT)
                joined.contains("MONTH -") || joined.contains("MAX MARKS")
            }

            if (isMatrixFormat) {
                parseAcademyMatrixSheet(
                    sheetName = sheetName,
                    rows = rows,
                    today = today,
                    nowIso = nowIso,
                    batchList = batchList,
                    allKnownStudents = studentMap,
                    importedStudents = importedStudents,
                    importedScores = importedScores,
                    warnings = warnings
                )
            } else {
                parseTabularSheet(
                    sheetName = sheetName,
                    rows = rows,
                    today = today,
                    nowIso = nowIso,
                    batchList = batchList,
                    allKnownStudents = studentMap,
                    importedStudents = importedStudents,
                    importedScores = importedScores,
                    importedAttendance = importedAttendance,
                    warnings = warnings
                )
            }
        }

        if (importedStudents.isEmpty() && importedScores.isEmpty() && importedAttendance.isEmpty()) {
            warnings.add("No student rows were detected in $fileName. Check column headers (Name, Batch, Parent, Phone, School).")
        }

        return ParsedImportResult(
            fileName = fileName,
            sourceFormat = sourceFormat,
            batches = batchList,
            students = importedStudents.values.toList(),
            weeklyScores = importedScores.values.toList(),
            studentAttendance = importedAttendance.values.toList(),
            warnings = warnings
        )
    }

    private fun parseTabularSheet(
        sheetName: String,
        rows: List<List<String>>,
        today: String,
        nowIso: String,
        batchList: MutableList<Batch>,
        allKnownStudents: MutableMap<String, Student>,
        importedStudents: MutableMap<String, Student>,
        importedScores: MutableMap<String, WeeklyTestScore>,
        importedAttendance: MutableMap<String, StudentAttendanceRecord>,
        warnings: MutableList<String>
    ) {
        val headerIdx = rows.indexOfFirst { row ->
            row.any { cell ->
                val c = cell.lowercase(Locale.ROOT)
                c == "name" || c.contains("student name") || c == "student" || c == "user id" || c == "userid"
            }
        }
        if (headerIdx < 0) {
            warnings.add("Sheet '$sheetName': could not locate a Name / Student Name header row.")
            return
        }

        val headers = rows[headerIdx].map { it.trim() }
        val lowerHeaders = headers.map { it.lowercase(Locale.ROOT) }

        fun findCol(vararg keys: String): Int =
            lowerHeaders.indexOfFirst { h -> keys.any { k -> h == k || h.contains(k) } }

        val userIdCol = findCol("user id", "userid", "student id", "roll id")
        val nameCol = lowerHeaders.indexOfFirst { h ->
            h == "name" || h == "student name" || h == "student" || h == "full name"
        }
        val batchCol = findCol("batch", "class batch", "section")
        val classCol = findCol("class", "grade", "board")
        val motherNameCol = findCol("mother name", "mother's name", "mothers name", "mother")
        val motherPhoneCol = findCol("mother phone", "mother mobile", "mother contact", "mother's phone")
        val fatherNameCol = findCol("father name", "father's name", "fathers name", "father")
        val fatherPhoneCol = findCol("father phone", "father mobile", "father contact", "father's phone")
        val parentCol = lowerHeaders.indexOfFirst { h ->
            h == "parent" || h == "parent name" || h == "guardian" || h == "guardian name" ||
                (h.contains("parent") && !h.contains("phone") && !h.contains("mobile"))
        }
        val phoneCol = lowerHeaders.indexOfFirst { h ->
            h == "phone" || h == "mobile" || h == "parent phone" || h == "contact" || h == "whatsapp" || h == "tel"
        }
        val schoolCol = findCol("school", "institution")
        val joinedCol = findCol("joined", "joining", "admission date")
        val attDateCol = findCol("attendance date", "att date", "date")
        val attStatusCol = findCol("attendance status", "att status", "attendance", "status")
        val monthCol = findCol("month")
        val maxMarksCol = findCol("max marks", "maximum marks", "out of")

        val reservedCols = setOf(
            userIdCol, nameCol, batchCol, classCol,
            motherNameCol, motherPhoneCol, fatherNameCol, fatherPhoneCol,
            parentCol, phoneCol, schoolCol, joinedCol,
            attDateCol, attStatusCol, monthCol, maxMarksCol
        )

        // Identify subject / weekly test columns
        val scoreColumns = mutableListOf<Pair<Int, String>>()
        headers.forEachIndexed { idx, h ->
            if (idx !in reservedCols) {
                val hl = h.lowercase(Locale.ROOT)
                if (hl.isNotBlank() && (
                        hl.contains("math") || hl.contains("phys") || hl.contains("chem") ||
                            hl.contains("bio") || hl.contains("test") || hl.contains("week") ||
                            hl.startsWith("w1") || hl.startsWith("w2") || hl.startsWith("w3") || hl.startsWith("w4") ||
                            hl.toIntOrNull() != null
                        )
                ) {
                    scoreColumns.add(idx to h)
                }
            }
        }

        val fallbackBatch = resolveOrCreateBatch(sheetName, batchList)

        for (rIdx in (headerIdx + 1) until rows.size) {
            val row = rows[rIdx]
            if (row.all { it.isBlank() }) continue

            val rawName = row.getOrNull(nameCol)?.trim().orEmpty()
            if (rawName.isBlank() || rawName.equals("TOTAL", true) || rawName.equals("AVERAGE", true)) continue

            val batchCell = row.getOrNull(batchCol)?.trim().orEmpty()
            val classCell = row.getOrNull(classCol)?.trim().orEmpty()
            val targetBatch = resolveOrCreateBatch(
                batchCell.ifBlank { classCell.ifBlank { fallbackBatch.name } },
                batchList
            )

            val rawFatherName = row.getOrNull(fatherNameCol)?.trim().orEmpty()
            val rawFatherPhone = normalizePhone(row.getOrNull(fatherPhoneCol)?.trim().orEmpty())
            val rawMotherName = row.getOrNull(motherNameCol)?.trim().orEmpty()
            val rawMotherPhone = normalizePhone(row.getOrNull(motherPhoneCol)?.trim().orEmpty())
            val rawPhone = row.getOrNull(phoneCol)?.trim().orEmpty()
            val normalizedPhone = normalizePhone(rawPhone)
                .ifBlank { rawFatherPhone }
                .ifBlank { rawMotherPhone }
            val parentName = row.getOrNull(parentCol)?.trim().orEmpty()
                .ifBlank { rawFatherName }
                .ifBlank { rawMotherName }
                .ifBlank { "Parent of ${rawName.substringBefore(' ')}" }
            val schoolName = row.getOrNull(schoolCol)?.trim().orEmpty()
            val joinedDate = row.getOrNull(joinedCol)?.trim().orEmpty().ifBlank { today }

            val explicitId = row.getOrNull(userIdCol)?.trim().orEmpty()
            val existingByNameAndBatch = allKnownStudents.values.firstOrNull {
                it.batchId == targetBatch.id && it.name.equals(rawName, ignoreCase = true)
            }
            val resolvedId = when {
                explicitId.isNotBlank() -> explicitId
                existingByNameAndBatch != null -> existingByNameAndBatch.id
                else -> AcademicCalculations.generateStudentUserId(
                    targetBatch.id,
                    rawName,
                    allKnownStudents.values.toList()
                )
            }
            val prevStudent = allKnownStudents[resolvedId.lowercase(Locale.ROOT)]
            val resolvedFatherName = rawFatherName.ifBlank { prevStudent?.fatherName.orEmpty() }
            val resolvedFatherPhone = rawFatherPhone.ifBlank { prevStudent?.fatherPhone.orEmpty() }
            val resolvedMotherName = rawMotherName.ifBlank { prevStudent?.motherName.orEmpty() }
            val resolvedMotherPhone = rawMotherPhone.ifBlank { prevStudent?.motherPhone.orEmpty() }
            val resolvedPhone = normalizedPhone.ifBlank { prevStudent?.phone.orEmpty() }
            val resolvedPassword = if (resolvedPhone.filter { it.isDigit() }.length >= 5) {
                AcademicCalculations.generateStudentPassword(resolvedPhone)
            } else {
                prevStudent?.password ?: InstituteConfig.DEFAULT_PARENT_PASSWORD
            }

            val student = Student(
                id = resolvedId,
                name = rawName,
                batchId = targetBatch.id,
                password = resolvedPassword,
                parentName = parentName,
                phone = resolvedPhone,
                schoolName = schoolName.ifBlank { prevStudent?.schoolName.orEmpty() },
                joinedDate = joinedDate,
                motherName = resolvedMotherName,
                motherPhone = resolvedMotherPhone,
                fatherName = resolvedFatherName,
                fatherPhone = resolvedFatherPhone
            )
            allKnownStudents[student.id.lowercase(Locale.ROOT)] = student
            importedStudents[student.id.lowercase(Locale.ROOT)] = student

            // Optional daily attendance column
            val rawAttStatus = row.getOrNull(attStatusCol)?.trim().orEmpty()
            if (rawAttStatus.isNotBlank()) {
                val parsedStatus = when (rawAttStatus.uppercase(Locale.ROOT)) {
                    "P", "PRESENT", "YES", "1" -> StudentAttendanceStatus.PRESENT
                    "A", "AB", "ABSENT", "NO", "0" -> StudentAttendanceStatus.ABSENT
                    "L", "LATE" -> StudentAttendanceStatus.LATE
                    else -> null
                }
                if (parsedStatus != null) {
                    val attDate = row.getOrNull(attDateCol)?.trim().orEmpty().ifBlank { today }
                    val recId = "${targetBatch.id}_${attDate}_${student.id}"
                    importedAttendance[recId] = StudentAttendanceRecord(
                        id = recId,
                        studentId = student.id,
                        batchId = targetBatch.id,
                        date = attDate,
                        status = parsedStatus
                    )
                }
            }

            // Optional score columns
            val rowMonthRaw = row.getOrNull(monthCol)?.trim().orEmpty()
            val defaultMonthKey = if (rowMonthRaw.isNotBlank()) {
                InstituteConfig.normalizeMonthKey(rowMonthRaw)
            } else {
                InstituteConfig.AVAILABLE_MONTHS.last().key
            }
            val rowMaxMarks = row.getOrNull(maxMarksCol)?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 20.0
            val schedule = InstituteConfig.weeklySubjectSchedule(targetBatch.id)

            scoreColumns.forEachIndexed { colOrder, (colIdx, headerTitle) ->
                val rawVal = row.getOrNull(colIdx)?.trim().orEmpty()
                if (rawVal.isBlank()) return@forEachIndexed
                val isAbsent = rawVal.equals("AB", true) || rawVal.equals("A", true) || rawVal.equals("ABSENT", true)
                val numeric = rawVal.toDoubleOrNull()
                if (!isAbsent && numeric == null) return@forEachIndexed

                val weekMatch = Regex("(?:W|WEEK\\s*)(\\d{1,2})", RegexOption.IGNORE_CASE).find(headerTitle)
                val week = weekMatch?.groupValues?.get(1)?.toIntOrNull()
                    ?: headerTitle.toIntOrNull()?.let { ((it - 1) % 4) + 1 }
                    ?: ((colOrder % 4) + 1)
                val clampedWeek = week.coerceIn(1, 12)
                val subject = inferSubjectFromHeader(headerTitle)
                    ?: schedule[((clampedWeek - 1) % 4) + 1]
                    ?: "Mathematics"
                val maxMarks = if (numeric != null && numeric > rowMaxMarks) {
                    when {
                        numeric <= 25.0 -> 25.0
                        numeric <= 30.0 -> 30.0
                        numeric <= 50.0 -> 50.0
                        else -> 100.0
                    }
                } else {
                    rowMaxMarks
                }
                val scoreId = "${targetBatch.id}_${defaultMonthKey}_${clampedWeek}_${student.id}"
                importedScores[scoreId] = WeeklyTestScore(
                    id = scoreId,
                    studentId = student.id,
                    batchId = targetBatch.id,
                    subject = subject,
                    month = defaultMonthKey,
                    week = clampedWeek,
                    testTitle = "$headerTitle ($subject)",
                    maxMarks = maxMarks,
                    marksScored = if (isAbsent) null else numeric,
                    isAbsent = isAbsent,
                    updatedAt = nowIso
                )
            }
        }
    }

    private fun parseAcademyMatrixSheet(
        sheetName: String,
        rows: List<List<String>>,
        today: String,
        nowIso: String,
        batchList: MutableList<Batch>,
        allKnownStudents: MutableMap<String, Student>,
        importedStudents: MutableMap<String, Student>,
        importedScores: MutableMap<String, WeeklyTestScore>,
        warnings: MutableList<String>
    ) {
        val topText = rows.take(6).flatten().joinToString(" ")
        val targetBatch = resolveOrCreateBatch(
            when {
                topText.contains("IX CBSE", true) -> "IX CBSE - I"
                topText.contains("X ICSE", true) -> if (topText.contains("II")) "X ICSE - II" else "X ICSE - I"
                topText.contains("X CBSE", true) -> when {
                    topText.contains("III") -> "X CBSE - III"
                    topText.contains("II") -> "X CBSE - II"
                    else -> "X CBSE - I"
                }
                else -> sheetName
            },
            batchList
        )

        val nameHeaderRowIdx = rows.indexOfFirst { row ->
            row.any { it.equals("NAME", true) || it.contains("STUDENT", true) }
        }
        if (nameHeaderRowIdx < 0) {
            warnings.add("Sheet '$sheetName': matrix header row not found.")
            return
        }

        val nameRow = rows[nameHeaderRowIdx]
        val nameCol = nameRow.indexOfFirst { it.equals("NAME", true) || it.contains("STUDENT", true) }
            .coerceAtLeast(1)
        val phoneCol = nameRow.indexOfFirst { it.contains("PHONE", true) || it.contains("MOBILE", true) }
        val schoolCol = nameRow.indexOfFirst { it.contains("SCHOOL", true) }
        val parentCol = nameRow.indexOfFirst { it.contains("PARENT", true) || it.contains("GUARDIAN", true) }
        val fatherCol = nameRow.indexOfFirst { it.contains("FATHER", true) && !it.contains("PHONE", true) }
        val motherCol = nameRow.indexOfFirst { it.contains("MOTHER", true) && !it.contains("PHONE", true) }

        val monthRow = rows.take(nameHeaderRowIdx + 1).firstOrNull { r ->
            r.any { it.contains("MONTH", true) }
        } ?: emptyList()
        val maxMarksRow = rows.take(nameHeaderRowIdx + 1).firstOrNull { r ->
            r.any { it.contains("MAX", true) }
        } ?: emptyList()
        val subjectRow = if (nameHeaderRowIdx > 0) rows[nameHeaderRowIdx - 1] else emptyList()

        val firstScoreCol = maxOf(nameCol, phoneCol, schoolCol, parentCol, fatherCol, motherCol) + 1
        val maxCols = rows.maxOfOrNull { it.size } ?: 0
        val schedule = InstituteConfig.weeklySubjectSchedule(targetBatch.id)

        var currentMonth = InstituteConfig.AVAILABLE_MONTHS.first().key
        var weekCounter = 0

        data class MatrixColSpec(val colIdx: Int, val monthKey: String, val week: Int, val subject: String, val maxMarks: Double)
        val colSpecs = mutableListOf<MatrixColSpec>()

        for (c in firstScoreCol until maxCols) {
            val headerToken = nameRow.getOrNull(c)?.trim().orEmpty()
            if (headerToken.equals("TOTAL", true) || headerToken.contains("PER", true) || headerToken == "%") {
                continue
            }
            val mToken = monthRow.getOrNull(c)?.trim().orEmpty()
            if (mToken.contains("MONTH", true)) {
                val normalized = InstituteConfig.normalizeMonthKey(mToken)
                if (normalized != currentMonth) {
                    currentMonth = normalized
                    weekCounter = 0
                }
            }
            val subjToken = subjectRow.getOrNull(c)?.trim().orEmpty()
            val numVal = headerToken.toIntOrNull()
            if (numVal != null || subjToken.isNotEmpty()) {
                weekCounter += 1
                val week = ((weekCounter - 1) % 4) + 1
                val subject = inferSubjectFromHeader(subjToken) ?: schedule[week] ?: "Mathematics"
                val maxMarks = maxMarksRow.getOrNull(c)?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 20.0
                colSpecs.add(MatrixColSpec(c, currentMonth, week, subject, maxMarks))
            }
        }

        for (rIdx in (nameHeaderRowIdx + 1) until rows.size) {
            val row = rows[rIdx]
            val rawName = row.getOrNull(nameCol)?.trim().orEmpty()
            if (rawName.isBlank() || rawName.equals("TOTAL", true)) continue

            val rawPhone = row.getOrNull(phoneCol)?.trim().orEmpty()
            val phone = normalizePhone(rawPhone)
            val existing = allKnownStudents.values.firstOrNull {
                it.batchId == targetBatch.id && it.name.equals(rawName, ignoreCase = true)
            }
            val userId = existing?.id ?: AcademicCalculations.generateStudentUserId(
                targetBatch.id,
                rawName,
                allKnownStudents.values.toList()
            )
            val resolvedPhone = phone.ifBlank { existing?.phone.orEmpty() }
            val pwd = if (resolvedPhone.filter { it.isDigit() }.length >= 5) {
                AcademicCalculations.generateStudentPassword(resolvedPhone)
            } else {
                existing?.password ?: InstituteConfig.DEFAULT_PARENT_PASSWORD
            }
            val fatherName = row.getOrNull(fatherCol)?.trim().orEmpty().ifBlank { existing?.fatherName.orEmpty() }
            val motherName = row.getOrNull(motherCol)?.trim().orEmpty().ifBlank { existing?.motherName.orEmpty() }
            val parentName = row.getOrNull(parentCol)?.trim().orEmpty()
                .ifBlank { fatherName }
                .ifBlank { motherName }
                .ifBlank { existing?.parentName ?: "Parent of ${rawName.substringBefore(' ')}" }
            val student = Student(
                id = userId,
                name = rawName,
                batchId = targetBatch.id,
                password = pwd,
                parentName = parentName,
                phone = resolvedPhone,
                schoolName = row.getOrNull(schoolCol)?.trim().orEmpty().ifBlank { existing?.schoolName.orEmpty() },
                joinedDate = existing?.joinedDate ?: today,
                motherName = motherName,
                motherPhone = existing?.motherPhone.orEmpty(),
                fatherName = fatherName,
                fatherPhone = existing?.fatherPhone.orEmpty()
            )
            allKnownStudents[student.id.lowercase(Locale.ROOT)] = student
            importedStudents[student.id.lowercase(Locale.ROOT)] = student

            for (spec in colSpecs) {
                val cell = row.getOrNull(spec.colIdx)?.trim().orEmpty()
                if (cell.isBlank()) continue
                val isAbsent = cell.equals("AB", true) || cell.equals("A", true)
                val marks = cell.toDoubleOrNull()
                if (!isAbsent && marks == null) continue
                val shortM = InstituteConfig.AVAILABLE_MONTHS.firstOrNull { it.key == spec.monthKey }?.shortCode ?: spec.monthKey
                val scoreId = "${targetBatch.id}_${spec.monthKey}_${spec.week}_${student.id}"
                importedScores[scoreId] = WeeklyTestScore(
                    id = scoreId,
                    studentId = student.id,
                    batchId = targetBatch.id,
                    subject = spec.subject,
                    month = spec.monthKey,
                    week = spec.week,
                    testTitle = "$shortM · Week ${spec.week} (${spec.subject})",
                    maxMarks = spec.maxMarks,
                    marksScored = if (isAbsent) null else marks,
                    isAbsent = isAbsent,
                    updatedAt = nowIso
                )
            }
        }
    }

    private fun resolveOrCreateBatch(rawBatch: String, batchList: MutableList<Batch>): Batch {
        val norm = rawBatch.trim().lowercase(Locale.ROOT)
        val compactNorm = norm.replace(Regex("[\\s_-]+"), "")
        val exactMatch = batchList.firstOrNull { b ->
            val bn = b.name.lowercase(Locale.ROOT)
            val bi = b.id.lowercase(Locale.ROOT)
            norm == bn || norm == bi || compactNorm == bn.replace(Regex("[\\s_-]+"), "")
        }
        if (exactMatch != null) return exactMatch

        val fuzzyMatch = batchList.firstOrNull { b ->
            val bn = b.name.lowercase(Locale.ROOT)
            (norm.contains("ix") && bn.contains("ix")) ||
                (norm.contains("icse") && bn.contains("icse") && (norm.contains("ii") == bn.endsWith("ii"))) ||
                (norm.contains("cbse") && !norm.contains("ix") && !bn.contains("ix") && bn.contains("x cbse") &&
                    (norm.contains("iii") == bn.endsWith("iii")) &&
                    ((norm.contains("ii") && !norm.contains("iii")) == bn.endsWith("x cbse - ii")))
        }
        if (fuzzyMatch != null) return fuzzyMatch

        val cleanName = rawBatch.trim().ifBlank { "X CBSE - I" }
        val newId = "batch-" + cleanName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val className = when {
            cleanName.contains("IX", true) || cleanName.contains("9") -> "Class 9 CBSE"
            cleanName.contains("ICSE", true) -> "Class 10 ICSE"
            else -> "Class 10 CBSE"
        }
        val created = Batch(
            id = newId,
            name = cleanName,
            className = className,
            batchCode = cleanName,
            subjects = InstituteConfig.DEFAULT_SUBJECTS
        )
        batchList.add(created)
        return created
    }

    private fun inferSubjectFromHeader(header: String): String? {
        val h = header.trim().uppercase(Locale.ROOT)
        return when {
            h == "M" || h.contains("MATH") -> "Mathematics"
            h == "P" || h.contains("PHYS") -> "Physics"
            h == "C" || h.contains("CHEM") -> "Chemistry"
            h == "B" || h.contains("BIO") -> "Biology"
            else -> null
        }
    }

    private fun normalizePhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return if (digits.length == 10) {
            "+91 ${digits.substring(0, 5)} ${digits.substring(5)}"
        } else {
            raw.trim()
        }
    }
}
