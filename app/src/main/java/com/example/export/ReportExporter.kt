package com.example.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.R
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.domain.StudentAttendanceSummary
import com.example.domain.StudentMonthlyPerformance
import com.example.model.RegistrationInquiry
import com.example.model.StaffAttendanceRecord
import com.example.model.StaffMember
import com.example.model.Student
import com.example.model.StudentAttendanceRecord
import com.example.model.StudyMaterial
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class AcademicExportRow(
    val performance: StudentMonthlyPerformance,
    val attendance: StudentAttendanceSummary
)

enum class ExportFormat(val label: String, val mimeType: String) {
    PDF("PDF", "application/pdf"),
    EXCEL("Excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    WORD("Word", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
}

data class ExportTablePreview(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val leftAlignedCols: Set<Int> = emptySet(),
    val centerAlignedCols: Set<Int> = emptySet(),
    val singleLineRow: Boolean = true
)

data class ExportPreviewPayload(
    val file: File,
    val displayName: String,
    val format: ExportFormat,
    val title: String,
    val subtitle: String = "",
    val tablePreview: ExportTablePreview? = null
)

object ReportExporter {

    private fun slugify(input: String): String =
        input.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')

    private fun formattedTimestamp(): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())

    private fun todayDateStr(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            context.startActivity(chooser)
        } else {
            Handler(Looper.getMainLooper()).post {
                context.startActivity(chooser)
            }
        }
    }

    /**
     * Saves an already-generated preview file to the device Downloads folder when user explicitly
     * taps Download inside ExportPreviewDialog.
     */
    fun downloadExportToDevice(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            var insertedUri: android.net.Uri? = null
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create download entry.")
                insertedUri = uri
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalStateException("Could not open download output stream.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)

                val actualName = runCatching {
                    resolver.query(
                        uri,
                        arrayOf(MediaStore.Downloads.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: displayName

                return "Downloaded to Downloads/$actualName"
            } catch (e: Exception) {
                insertedUri?.let { uri ->
                    runCatching { resolver.delete(uri, null, null) }
                }
                return saveToAppDownloadsDir(context, sourceFile, displayName, e)
            }
        }
        return saveToAppDownloadsDir(context, sourceFile, displayName, null)
    }

    private fun saveToAppDownloadsDir(
        context: Context,
        sourceFile: File,
        displayName: String,
        previousError: Exception?
    ): String {
        return try {
            val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(context.filesDir, "Downloads")
            if (!targetDir.exists()) targetDir.mkdirs()
            val dotIdx = displayName.lastIndexOf('.')
            val baseName = if (dotIdx > 0) displayName.substring(0, dotIdx) else displayName
            val ext = if (dotIdx > 0) displayName.substring(dotIdx) else ""
            var targetFile = File(targetDir, displayName)
            var counter = 1
            while (targetFile.exists()) {
                targetFile = File(targetDir, "$baseName ($counter)$ext")
                counter++
            }
            sourceFile.inputStream().use { input ->
                FileOutputStream(targetFile).use { out ->
                    input.copyTo(out)
                }
            }
            "Saved to Downloads/${targetFile.name}"
        } catch (e: Exception) {
            val reason = e.localizedMessage ?: previousError?.localizedMessage ?: "Storage unavailable"
            "Could not save $displayName: $reason"
        }
    }

    private fun xmlEscape(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    // ==================== PDF GENERATION ====================

    internal fun wrapTextToWidth(
        text: String,
        maxWidth: Float,
        measureWidth: (String) -> Float
    ): List<String> {
        val safeMaxWidth = maxWidth.coerceAtLeast(12f)
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        val paragraphs = normalized.split('\n')
        val lines = mutableListOf<String>()

        for (para in paragraphs) {
            val trimmed = para.trim()
            if (trimmed.isEmpty()) {
                if (paragraphs.size > 1) lines.add("")
                continue
            }
            val words = trimmed.split(Regex("\\s+"))
            var current = ""
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (measureWidth(candidate) <= safeMaxWidth) {
                    current = candidate
                } else {
                    if (current.isNotEmpty()) {
                        lines.add(current)
                        current = ""
                    }
                    if (measureWidth(word) <= safeMaxWidth) {
                        current = word
                    } else {
                        var chunk = ""
                        for (ch in word) {
                            val nextChunk = chunk + ch
                            if (chunk.isNotEmpty() && measureWidth(nextChunk) > safeMaxWidth) {
                                lines.add(chunk)
                                chunk = ch.toString()
                            } else {
                                chunk = nextChunk
                            }
                        }
                        current = chunk
                    }
                }
            }
            if (current.isNotEmpty()) {
                lines.add(current)
            }
        }

        return if (lines.isEmpty()) listOf("") else lines
    }

    private fun ellipsizeToWidth(
        text: String,
        maxWidth: Float,
        measureWidth: (String) -> Float
    ): String {
        if (measureWidth(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && measureWidth(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end.coerceAtLeast(1)) + ellipsis
    }

    private fun generateTablePdf(
        context: Context,
        filename: String,
        title: String,
        subtitle: String = "",
        infoLines: List<String> = emptyList(),
        headers: List<String>,
        rows: List<List<String>>,
        columnWeights: List<Float>? = null,
        rightAlignedCols: Set<Int> = emptySet(),
        centerAlignedCols: Set<Int> = emptySet(),
        headerCenterAligned: Boolean = false,
        singleLineCells: Boolean = false,
        highlightLastRow: Boolean = false,
        landscape: Boolean = true,
        footerNotes: List<String> = emptyList(),
        useRoyalNavy: Boolean = false
    ): File {
        val pageWidth = if (landscape) 842 else 595
        val pageHeight = if (landscape) 595 else 842
        val margin = if (singleLineCells) 20f else 28f
        val doc = PdfDocument()

        val primaryColor = Color.rgb(0, 57, 96)        // Indigo Dye #003960
        val secondaryColor = Color.rgb(0, 39, 68)      // Deep Indigo #002744

        val headerBgPaint = Paint().apply { color = primaryColor }
        val altRowPaint = Paint().apply { color = Color.rgb(247, 242, 228) }     // Soft Eggshell #F7F2E4
        val summaryRowPaint = Paint().apply { color = Color.rgb(239, 231, 209) } // Eggshell Tones #EFE7D1
        val infoBoxPaint = Paint().apply { color = Color.rgb(242, 236, 219) }    // Eggshell Mist #F2ECDB
        val borderPaint = Paint().apply {
            color = Color.rgb(211, 200, 172)           // Border Eggshell #D3C8AC
            strokeWidth = 0.8f
        }
        val strongBorderPaint = Paint().apply {
            color = Color.rgb(45, 93, 126)             // Soft Indigo #2D5D7E
            strokeWidth = 1.0f
        }
        val whiteBoldPaint = Paint().apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whiteSmallPaint = Paint().apply {
            color = Color.rgb(239, 231, 209)           // Eggshell Tones #EFE7D1
            textSize = 9f
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = primaryColor
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = secondaryColor
            textSize = 8.5f
            isAntiAlias = true
        }
        val baseFontSize = if (singleLineCells) {
            when {
                headers.size >= 22 -> 5.6f
                headers.size >= 15 -> 6.5f
                headers.size >= 10 -> 7.5f
                else -> 8.2f
            }
        } else {
            8.5f
        }
        val thPaint = Paint().apply {
            color = Color.WHITE
            textSize = baseFontSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cellPaint = Paint().apply {
            color = primaryColor
            textSize = baseFontSize
            isAntiAlias = true
        }
        val cellBoldPaint = Paint().apply {
            color = primaryColor
            textSize = baseFontSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val absentPaint = Paint().apply {
            color = Color.rgb(185, 28, 28)
            textSize = baseFontSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val footerTitlePaint = Paint().apply {
            color = primaryColor
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val usableWidth = pageWidth - margin * 2
        val weights = if (columnWeights != null && columnWeights.size == headers.size) {
            columnWeights
        } else {
            List(headers.size) { 1f }
        }
        val totalWeight = weights.sum().coerceAtLeast(1f)
        val colWidths = weights.map { (it / totalWeight) * usableWidth }
        val colOffsets = buildList {
            var acc = margin
            for (w in colWidths) {
                add(acc)
                acc += w
            }
        }

        val cellPadH = if (singleLineCells) 2.5f else 5f
        val cellPadV = if (singleLineCells) 4f else 5f
        val lineHeight = baseFontSize + 3f
        val headerLineHeight = baseFontSize + 3f

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

        fun drawBannerAndMetadata(): Float {
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 58f, headerBgPaint)
            var textStartX = margin
            val logoBmp = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.ic_institute_logo)
            }.getOrNull()
            if (logoBmp != null) {
                val badgeH = 42f
                val badgeW = badgeH * (logoBmp.width.toFloat() / logoBmp.height.coerceAtLeast(1).toFloat())
                val badgeLeft = margin
                val badgeTop = 8f
                val whiteFill = Paint().apply { color = Color.WHITE; isAntiAlias = true }
                canvas.drawRoundRect(
                    RectF(badgeLeft, badgeTop, badgeLeft + badgeW + 8f, badgeTop + badgeH),
                    5f,
                    5f,
                    whiteFill
                )
                canvas.drawBitmap(
                    logoBmp,
                    null,
                    RectF(badgeLeft + 4f, badgeTop + 3f, badgeLeft + badgeW + 4f, badgeTop + badgeH - 3f),
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                )
                logoBmp.recycle()
                textStartX = badgeLeft + badgeW + 18f
            }
            canvas.drawText(InstituteConfig.INSTITUTE_NAME, textStartX, 26f, whiteBoldPaint)
            canvas.drawText(InstituteConfig.INSTITUTE_SUBTITLE, textStartX, 43f, whiteSmallPaint)
            val ts = "Generated: ${formattedTimestamp()}"
            val tsWidth = whiteSmallPaint.measureText(ts)
            canvas.drawText(ts, pageWidth - margin - tsWidth, 43f, whiteSmallPaint)

            var yPos = 78f
            val wrappedTitle = wrapTextToWidth(title, usableWidth) { titlePaint.measureText(it) }
            wrappedTitle.forEach { line ->
                canvas.drawText(line, margin, yPos, titlePaint)
                yPos += 15f
            }

            if (subtitle.isNotBlank()) {
                val wrappedSub = wrapTextToWidth(subtitle, usableWidth) { subtitlePaint.measureText(it) }
                wrappedSub.forEach { line ->
                    canvas.drawText(line, margin, yPos, subtitlePaint)
                    yPos += 12f
                }
            }

            val cleanInfo = infoLines.filter { it.isNotBlank() }
            if (cleanInfo.isNotEmpty()) {
                yPos += 4f
                val wrappedInfo = cleanInfo.flatMap { info ->
                    wrapTextToWidth(info, usableWidth - 16f) { subtitlePaint.measureText(it) }
                }
                val boxHeight = wrappedInfo.size * 12.5f + 12f
                val boxTop = yPos - 6f
                val boxBottom = boxTop + boxHeight
                canvas.drawRect(margin, boxTop, pageWidth - margin, boxBottom, infoBoxPaint)
                canvas.drawRect(margin, boxTop, pageWidth - margin, boxBottom, Paint(borderPaint).apply { style = Paint.Style.STROKE })
                var lineY = boxTop + 14f
                wrappedInfo.forEach { line ->
                    canvas.drawText(line, margin + 8f, lineY, subtitlePaint)
                    lineY += 12.5f
                }
                yPos = boxBottom + 10f
            } else {
                yPos += 6f
            }
            return yPos
        }

        fun drawTableHeader(yPos: Float): Float {
            val wrappedHeaders = headers.mapIndexed { idx, h ->
                wrapTextToWidth(h, colWidths[idx] - cellPadH * 2) { thPaint.measureText(it) }
            }
            val maxLines = wrappedHeaders.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
            val headerHeight = cellPadV * 2 + maxLines * headerLineHeight

            canvas.drawRect(margin, yPos, pageWidth - margin, yPos + headerHeight, headerBgPaint)
            wrappedHeaders.forEachIndexed { idx, lines ->
                val colLeft = colOffsets[idx]
                val colW = colWidths[idx]
                val isCenter = headerCenterAligned || centerAlignedCols.contains(idx)
                val isRight = !headerCenterAligned && rightAlignedCols.contains(idx)
                lines.forEachIndexed { lineIdx, line ->
                    val baselineY = yPos + cellPadV + baseFontSize + lineIdx * headerLineHeight
                    val textWidth = thPaint.measureText(line)
                    val textX = when {
                        isCenter -> (colLeft + (colW - textWidth) / 2f).coerceAtLeast(colLeft + 1f)
                        isRight -> (colLeft + colW - cellPadH - textWidth).coerceAtLeast(colLeft + cellPadH)
                        else -> colLeft + cellPadH
                    }
                    canvas.drawText(line, textX, baselineY, thPaint)
                }
                if (idx > 0) {
                    canvas.drawLine(colLeft, yPos, colLeft, yPos + headerHeight, borderPaint)
                }
            }
            canvas.drawLine(margin, yPos, margin, yPos + headerHeight, borderPaint)
            canvas.drawLine(pageWidth - margin, yPos, pageWidth - margin, yPos + headerHeight, borderPaint)
            canvas.drawLine(margin, yPos, pageWidth - margin, yPos, borderPaint)
            canvas.drawLine(margin, yPos + headerHeight, pageWidth - margin, yPos + headerHeight, borderPaint)
            return yPos + headerHeight
        }

        var y = drawBannerAndMetadata()
        y = drawTableHeader(y)

        rows.forEachIndexed { rowIdx, row ->
            val isSummaryRow = highlightLastRow && rowIdx == rows.lastIndex
            val activePaint = if (isSummaryRow) cellBoldPaint else cellPaint

            val wrappedCells = (0 until headers.size).map { colIdx ->
                val raw = row.getOrNull(colIdx).orEmpty().replace('\n', ' ').trim()
                val cellWidth = (colWidths[colIdx] - cellPadH * 2).coerceAtLeast(6f)
                if (singleLineCells) {
                    val p = if (raw.equals("Absent", ignoreCase = true) || raw.equals("AB", ignoreCase = true)) absentPaint else activePaint
                    listOf(ellipsizeToWidth(raw, cellWidth) { s -> p.measureText(s) })
                } else {
                    wrapTextToWidth(row.getOrNull(colIdx).orEmpty(), cellWidth) { s ->
                        val p = if (raw.equals("Absent", ignoreCase = true)) absentPaint else activePaint
                        p.measureText(s)
                    }
                }
            }
            val maxLines = wrappedCells.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
            val rowHeight = cellPadV * 2 + maxLines * lineHeight

            if (y + rowHeight > pageHeight - margin - 18f) {
                doc.finishPage(page)
                pageNumber += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = drawTableHeader(margin)
            }

            if (isSummaryRow) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, summaryRowPaint)
            } else if (rowIdx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, altRowPaint)
            }

            val rowBorder = if (isSummaryRow) strongBorderPaint else borderPaint
            canvas.drawLine(margin, y, pageWidth - margin, y, rowBorder)
            canvas.drawLine(margin, y + rowHeight, pageWidth - margin, y + rowHeight, rowBorder)
            colOffsets.forEach { lineX ->
                canvas.drawLine(lineX, y, lineX, y + rowHeight, rowBorder)
            }
            canvas.drawLine(pageWidth - margin, y, pageWidth - margin, y + rowHeight, rowBorder)

            wrappedCells.forEachIndexed { colIdx, lines ->
                val raw = row.getOrNull(colIdx).orEmpty()
                val drawPaint = if (raw.equals("Absent", ignoreCase = true) || raw.equals("AB", ignoreCase = true)) absentPaint else activePaint
                val colLeft = colOffsets[colIdx]
                val colW = colWidths[colIdx]
                val isCenter = centerAlignedCols.contains(colIdx)
                val isRight = rightAlignedCols.contains(colIdx)

                lines.forEachIndexed { lineIdx, line ->
                    val baselineY = y + cellPadV + baseFontSize + lineIdx * lineHeight
                    val textWidth = drawPaint.measureText(line)
                    val textX = when {
                        isCenter -> (colLeft + (colW - textWidth) / 2f).coerceAtLeast(colLeft + 1f)
                        isRight -> (colLeft + colW - cellPadH - textWidth).coerceAtLeast(colLeft + cellPadH)
                        else -> colLeft + cellPadH
                    }
                    canvas.drawText(line, textX, baselineY, drawPaint)
                }
            }
            y += rowHeight
        }

        if (footerNotes.isNotEmpty()) {
            y += 14f
            val wrappedNotes = footerNotes.filter { it.isNotBlank() }.flatMap { note ->
                wrapTextToWidth(note, usableWidth - 16f) { footerTitlePaint.measureText(it) }
            }
            val boxHeight = wrappedNotes.size * 13f + 14f
            if (y + boxHeight > pageHeight - margin) {
                doc.finishPage(page)
                pageNumber += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = margin
            }
            canvas.drawRect(margin, y, pageWidth - margin, y + boxHeight, infoBoxPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + boxHeight, Paint(borderPaint).apply { style = Paint.Style.STROKE })
            var noteY = y + 14f
            wrappedNotes.forEach { line ->
                canvas.drawText(line, margin + 8f, noteY, footerTitlePaint)
                noteY += 13f
            }
        }

        doc.finishPage(page)

        val outFile = File(exportsDir(context), filename)
        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
        return outFile
    }

    // ==================== XLSX GENERATION (WITH ALIGNMENT & BORDERS) ====================

    private fun columnLetter(indexZeroBased: Int): String {
        var idx = indexZeroBased
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.append(('A' + (idx % 26)))
            idx = idx / 26 - 1
        }
        return sb.reverse().toString()
    }

    private fun generateXlsx(
        context: Context,
        filename: String,
        sheetName: String,
        rows: List<List<String>>,
        headerRowIndexZeroBased: Int = -1,
        leftAlignedCols: Set<Int> = emptySet(),
        centerAlignedCols: Set<Int> = emptySet(),
        styledTable: Boolean = false
    ): File {
        val outFile = File(exportsDir(context), filename)
        val colCount = rows.maxOfOrNull { it.size } ?: 1
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            if (styledTable && colCount > 0) {
                append("<cols>")
                for (c in 0 until colCount) {
                    val width = if (c in leftAlignedCols) 26 else 12
                    append("""<col min="${c + 1}" max="${c + 1}" width="$width" customWidth="1"/>""")
                }
                append("</cols>")
            }
            append("<sheetData>")
            rows.forEachIndexed { rIdx, row ->
                val rNum = rIdx + 1
                append("""<row r="$rNum">""")
                row.forEachIndexed { cIdx, cellVal ->
                    val ref = "${columnLetter(cIdx)}$rNum"
                    val styleIdx = if (!styledTable || rIdx < headerRowIndexZeroBased) {
                        0
                    } else if (rIdx == headerRowIndexZeroBased) {
                        1 // centered bold navy header
                    } else if (cIdx in leftAlignedCols) {
                        3 // left aligned (Student Name)
                    } else if (cIdx in centerAlignedCols || leftAlignedCols.isNotEmpty()) {
                        2 // centered
                    } else {
                        2
                    }
                    val styleAttr = if (styleIdx > 0) """ s="$styleIdx"""" else ""
                    val asNum = cellVal.toDoubleOrNull()
                    if (asNum != null && !cellVal.startsWith("0") && !cellVal.startsWith("+") && cellVal != "0" || cellVal == "0") {
                        append("""<c r="$ref"$styleAttr><v>$cellVal</v></c>""")
                    } else {
                        append("""<c r="$ref"$styleAttr t="inlineStr"><is><t>${xmlEscape(cellVal)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="10"/><color rgb="FF00273D"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF00273D"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FF7AD2DA"/></left>
      <right style="thin"><color rgb="FF7AD2DA"/></right>
      <top style="thin"><color rgb="FF7AD2DA"/></top>
      <bottom style="thin"><color rgb="FF7AD2DA"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="4">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="0"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="0"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="0"/></xf>
  </cellXfs>
</styleSheet>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${xmlEscape(sheetName.take(31))}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun addEntry(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rels)
            addEntry("xl/workbook.xml", workbook)
            addEntry("xl/_rels/workbook.xml.rels", wbRels)
            addEntry("xl/styles.xml", stylesXml)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return outFile
    }

    // ==================== DOCX GENERATION (WITH ALIGNMENT & SINGLE-ROW NO-WRAP) ====================

    private fun generateDocx(
        context: Context,
        filename: String,
        reportTitle: String,
        metaLine: String,
        headers: List<String>,
        rows: List<List<String>>,
        leftAlignedCols: Set<Int> = emptySet(),
        centerHeaders: Boolean = true,
        noWrapCells: Boolean = false,
        landscape: Boolean = true
    ): File {
        val outFile = File(exportsDir(context), filename)
        val docXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
            append("""<w:p><w:r><w:rPr><w:b/><w:color w:val="0097B2"/><w:sz w:val="32"/></w:rPr><w:t>${xmlEscape(InstituteConfig.INSTITUTE_NAME)}</w:t></w:r></w:p>""")
            append("""<w:p><w:r><w:rPr><w:color w:val="234B61"/><w:sz w:val="18"/></w:rPr><w:t>${xmlEscape("${InstituteConfig.INSTITUTE_SUBTITLE} · Generated ${formattedTimestamp()}")}</w:t></w:r></w:p>""")
            append("""<w:p><w:r><w:rPr><w:b/><w:color w:val="00273D"/><w:sz w:val="24"/></w:rPr><w:t>${xmlEscape(reportTitle)}</w:t></w:r></w:p>""")
            append("""<w:p><w:r><w:rPr><w:color w:val="194B69"/><w:sz w:val="18"/></w:rPr><w:t>${xmlEscape(metaLine)}</w:t></w:r></w:p>""")

            append("""<w:tbl><w:tblPr><w:tblW w:w="5000" w:type="pct"/><w:tblBorders>""")
            append("""<w:top w:val="single" w:sz="4" w:color="7AD2DA"/><w:bottom w:val="single" w:sz="4" w:color="7AD2DA"/>""")
            append("""<w:left w:val="single" w:sz="4" w:color="7AD2DA"/><w:right w:val="single" w:sz="4" w:color="7AD2DA"/>""")
            append("""<w:insideH w:val="single" w:sz="4" w:color="7AD2DA"/><w:insideV w:val="single" w:sz="4" w:color="7AD2DA"/>""")
            append("""</w:tblBorders></w:tblPr>""")

            val szHalfPt = if (headers.size >= 14) "14" else "17"
            val noWrapXml = if (noWrapCells) "<w:noWrap/>" else ""

            // Header row (centered)
            append("<w:tr>")
            headers.forEach { h ->
                val align = if (centerHeaders) "center" else "left"
                append("""<w:tc><w:tcPr>$noWrapXml<w:shd w:val="clear" w:color="auto" w:fill="00273D"/></w:tcPr><w:p><w:pPr><w:jc w:val="$align"/></w:pPr><w:r><w:rPr><w:b/><w:color w:val="FFFFFF"/><w:sz w:val="$szHalfPt"/></w:rPr><w:t>${xmlEscape(h)}</w:t></w:r></w:p></w:tc>""")
            }
            append("</w:tr>")

            // Data rows (left-aligned for Student Name, center-aligned for everything else)
            rows.forEach { row ->
                append("<w:tr>")
                row.forEachIndexed { cIdx, cell ->
                    val align = if (cIdx in leftAlignedCols) "left" else "center"
                    append("""<w:tc><w:tcPr>$noWrapXml</w:tcPr><w:p><w:pPr><w:jc w:val="$align"/></w:pPr><w:r><w:rPr><w:sz w:val="$szHalfPt"/></w:rPr><w:t>${xmlEscape(cell)}</w:t></w:r></w:p></w:tc>""")
                }
                append("</w:tr>")
            }

            append("</w:tbl>")
            append("""<w:p><w:r><w:rPr><w:i/><w:color w:val="64748B"/><w:sz w:val="16"/></w:rPr><w:t>${xmlEscape("Official Record — ${InstituteConfig.INSTITUTE_NAME}")}</w:t></w:r></w:p>""")
            if (landscape) {
                append("""<w:sectPr><w:pgSz w:w="16838" w:h="11906" w:orient="landscape"/><w:pgMar w:top="560" w:right="560" w:bottom="560" w:left="560"/></w:sectPr>""")
            }
            append("</w:body></w:document>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun addEntry(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rels)
            addEntry("word/document.xml", docXml)
        }
        return outFile
    }

    // ==================== ACADEMIC MARKS TABLE BUILDER (ITEM #11) ====================

    private data class FormattedMarksTable(
        val title: String,
        val subtitle: String,
        val headers: List<String>,
        val rows: List<List<String>>,
        val columnWeights: List<Float>,
        val leftAlignedCols: Set<Int>,
        val centerAlignedCols: Set<Int>
    )

    private fun buildFormattedMarksTable(
        rawRows: List<AcademicExportRow>,
        batchName: String,
        subject: String,
        monthLabel: String
    ): FormattedMarksTable {
        val sortedRows = rawRows.sortedBy { it.performance.studentName.lowercase(Locale.ROOT) }
        val isAll = subject == "ALL"
        val slotCount = sortedRows.maxOfOrNull { it.performance.weeks.size }?.coerceAtLeast(1) ?: 4
        val testHeads = (0 until slotCount).map { idx -> "T${idx + 1}" }

        // Total Max Marks = sum of max marks of tests conducted
        val totalMaxFromConducted = (0 until slotCount).sumOf { idx ->
            sortedRows.firstNotNullOfOrNull { row ->
                row.performance.weeks.getOrNull(idx)?.takeIf { it.hasRecord }?.maxMarks
            } ?: 0.0
        }.let { computed ->
            if (computed > 0.0) computed else sortedRows.maxOfOrNull { it.performance.monthlyTotalMax } ?: 0.0
        }

        val headers = listOf("S.No", "Student Name") + testHeads + listOf("Total Marks", "Marks Percentage")
        val leftCols = setOf(1)
        val centerCols = (headers.indices.toSet()) - leftCols
        val weights = listOf(0.55f, 2.30f) + List(slotCount) { 0.72f } + listOf(1.10f, 1.25f)

        val formattedRows = sortedRows.mapIndexed { idx, (p, _) ->
            val testCells = (0 until slotCount).map { slotIdx ->
                val slot = p.weeks.getOrNull(slotIdx)
                when {
                    slot == null || !slot.hasRecord -> "—"
                    slot.isAbsent -> "AB"
                    else -> AcademicCalculations.formatMarkNumber(slot.marksScored)
                }
            }
            val totalMarksCell = if (p.recordedWeeksCount == 0) {
                "—"
            } else {
                AcademicCalculations.formatMarkNumber(p.monthlyTotalScored)
            }
            val pctCell = if (p.recordedWeeksCount == 0) {
                "—"
            } else {
                val effectiveMax = if (totalMaxFromConducted > 0.0) totalMaxFromConducted else p.monthlyTotalMax
                val pct = if (effectiveMax > 0.0) {
                    AcademicCalculations.roundTo2((p.monthlyTotalScored / effectiveMax) * 100.0)
                } else {
                    p.monthlyPercentage
                }
                String.format(Locale.US, "%.2f%%", pct)
            }
            listOf((idx + 1).toString(), p.studentName) + testCells + listOf(totalMarksCell, pctCell)
        }

        val subjectHeading = if (isAll) "Weekly Tests Summary" else subject
        val maxLabel = AcademicCalculations.formatMarkNumber(totalMaxFromConducted)
        return FormattedMarksTable(
            title = "Academic Marks Report — $subjectHeading",
            subtitle = "Batch: $batchName  |  Month: $monthLabel  |  Students: ${sortedRows.size}  |  Total Max Marks: $maxLabel",
            headers = headers,
            rows = formattedRows,
            columnWeights = weights,
            leftAlignedCols = leftCols,
            centerAlignedCols = centerCols
        )
    }

    // ==================== PREVIEW-FIRST EXPORT APIs (ITEM #10) ====================

    fun buildAcademicReportPreview(
        context: Context,
        format: ExportFormat,
        rows: List<AcademicExportRow>,
        batchName: String,
        subject: String,
        monthLabel: String
    ): ExportPreviewPayload {
        val isAll = subject == "ALL"
        val baseSlug = "${slugify(batchName)}_${slugify(if (isAll) "marks_summary" else subject)}_${slugify(monthLabel)}_report"
        val table = buildFormattedMarksTable(rows, batchName, subject, monthLabel)

        val file = when (format) {
            ExportFormat.PDF -> generateTablePdf(
                context = context,
                filename = "$baseSlug.pdf",
                title = table.title,
                subtitle = table.subtitle,
                headers = table.headers,
                rows = table.rows,
                columnWeights = table.columnWeights,
                centerAlignedCols = table.centerAlignedCols,
                headerCenterAligned = true,
                singleLineCells = true,
                landscape = true
            )
            ExportFormat.EXCEL -> {
                val sheetRows = listOf(
                    listOf(InstituteConfig.INSTITUTE_NAME, InstituteConfig.INSTITUTE_SUBTITLE),
                    listOf(table.title),
                    listOf(table.subtitle),
                    emptyList(),
                    table.headers
                ) + table.rows
                generateXlsx(
                    context = context,
                    filename = "$baseSlug.xlsx",
                    sheetName = "Marks Report",
                    rows = sheetRows,
                    headerRowIndexZeroBased = 4,
                    leftAlignedCols = table.leftAlignedCols,
                    centerAlignedCols = table.centerAlignedCols,
                    styledTable = true
                )
            }
            ExportFormat.WORD -> generateDocx(
                context = context,
                filename = "$baseSlug.docx",
                reportTitle = table.title,
                metaLine = table.subtitle,
                headers = table.headers,
                rows = table.rows,
                leftAlignedCols = table.leftAlignedCols,
                centerHeaders = true,
                noWrapCells = true,
                landscape = true
            )
        }

        return ExportPreviewPayload(
            file = file,
            displayName = file.name,
            format = format,
            title = table.title,
            subtitle = table.subtitle,
            tablePreview = ExportTablePreview(
                title = table.title,
                subtitle = table.subtitle,
                headers = table.headers,
                rows = table.rows,
                leftAlignedCols = table.leftAlignedCols,
                centerAlignedCols = table.centerAlignedCols,
                singleLineRow = true
            )
        )
    }

    fun buildStudentAttendancePreview(
        context: Context,
        format: ExportFormat,
        students: List<Student>,
        records: List<StudentAttendanceRecord>,
        batchName: String,
        date: String
    ): ExportPreviewPayload {
        val sortedStudents = students.sortedBy { it.name.lowercase(Locale.ROOT) }
        val baseSlug = "attendance_${slugify(batchName)}_$date"
        val title = "Student Daily Attendance Register"
        val subtitle = "Batch: $batchName  |  Date: $date  |  Enrolled: ${sortedStudents.size}"
        val headers = listOf("S.No", "Student Name", "User ID", "Status")
        val rows = sortedStudents.mapIndexed { idx, st ->
            val rec = records.firstOrNull { it.studentId == st.id && it.date == date }
            listOf((idx + 1).toString(), st.name, st.id, rec?.status?.label ?: "Unmarked")
        }
        val leftCols = setOf(1)
        val centerCols = setOf(0, 2, 3)

        val file = when (format) {
            ExportFormat.PDF -> generateTablePdf(
                context = context,
                filename = "$baseSlug.pdf",
                title = title,
                subtitle = subtitle,
                headers = headers,
                columnWeights = listOf(0.55f, 2.2f, 1.8f, 1.1f),
                centerAlignedCols = centerCols,
                headerCenterAligned = true,
                singleLineCells = true,
                rows = rows,
                landscape = false
            )
            ExportFormat.EXCEL -> generateXlsx(
                context = context,
                filename = "$baseSlug.xlsx",
                sheetName = "Attendance",
                rows = listOf(
                    listOf(InstituteConfig.INSTITUTE_NAME, title),
                    listOf(subtitle),
                    emptyList(),
                    headers
                ) + rows,
                headerRowIndexZeroBased = 3,
                leftAlignedCols = leftCols,
                centerAlignedCols = centerCols,
                styledTable = true
            )
            ExportFormat.WORD -> generateDocx(
                context = context,
                filename = "$baseSlug.docx",
                reportTitle = title,
                metaLine = subtitle,
                headers = headers,
                rows = rows,
                leftAlignedCols = leftCols,
                centerHeaders = true,
                noWrapCells = true,
                landscape = false
            )
        }
        return ExportPreviewPayload(
            file = file,
            displayName = file.name,
            format = format,
            title = title,
            subtitle = subtitle,
            tablePreview = ExportTablePreview(title, subtitle, headers, rows, leftCols, centerCols, true)
        )
    }

    fun buildStaffAttendancePreview(
        context: Context,
        format: ExportFormat,
        staff: List<StaffMember>,
        records: List<StaffAttendanceRecord>,
        date: String
    ): ExportPreviewPayload {
        val sortedStaff = staff.sortedBy { it.name.lowercase(Locale.ROOT) }
        val baseSlug = "staff_attendance_$date"
        val title = "Staff Daily Attendance Register"
        val subtitle = "Date: $date  |  Total Staff: ${sortedStaff.size}"
        val headers = listOf("S.No", "Name", "Staff ID", "Department", "Role", "Status", "Remarks")
        val rows = sortedStaff.mapIndexed { idx, m ->
            val rec = records.firstOrNull { it.staffId == m.id && it.date == date }
            listOf((idx + 1).toString(), m.name, m.id, m.department, m.roleTitle, rec?.status?.label ?: "Unmarked", rec?.remarks?.ifBlank { "—" } ?: "—")
        }
        val leftCols = setOf(1)
        val centerCols = setOf(0, 2, 3, 4, 5, 6)

        val file = when (format) {
            ExportFormat.PDF -> generateTablePdf(
                context = context,
                filename = "$baseSlug.pdf",
                title = title,
                subtitle = subtitle,
                headers = headers,
                centerAlignedCols = centerCols,
                headerCenterAligned = true,
                singleLineCells = true,
                rows = rows,
                landscape = true
            )
            ExportFormat.EXCEL -> generateXlsx(
                context = context,
                filename = "$baseSlug.xlsx",
                sheetName = "Staff Attendance",
                rows = listOf(
                    listOf(InstituteConfig.INSTITUTE_NAME, title),
                    listOf(subtitle),
                    emptyList(),
                    headers
                ) + rows,
                headerRowIndexZeroBased = 3,
                leftAlignedCols = leftCols,
                centerAlignedCols = centerCols,
                styledTable = true
            )
            ExportFormat.WORD -> generateDocx(
                context = context,
                filename = "$baseSlug.docx",
                reportTitle = title,
                metaLine = subtitle,
                headers = headers,
                rows = rows,
                leftAlignedCols = leftCols,
                centerHeaders = true,
                noWrapCells = true,
                landscape = true
            )
        }
        return ExportPreviewPayload(
            file = file,
            displayName = file.name,
            format = format,
            title = title,
            subtitle = subtitle,
            tablePreview = ExportTablePreview(title, subtitle, headers, rows, leftCols, centerCols, true)
        )
    }

    fun buildRegistrationsPreview(
        context: Context,
        format: ExportFormat,
        inquiries: List<RegistrationInquiry>,
        batchNameLookup: (String) -> String
    ): ExportPreviewPayload {
        val sortedInq = inquiries.sortedBy { it.fullName.lowercase(Locale.ROOT) }
        val baseSlug = "registrations_${todayDateStr()}"
        val title = "Admissions & Inquiries Tracker"
        val subtitle = "Total Records: ${sortedInq.size}  |  Generated: ${formattedTimestamp()}"
        val headers = listOf("S.No", "Student Name", "Class", "Batch", "Phone", "Date", "Inquiry Type", "Payment Status")
        val rows = sortedInq.mapIndexed { idx, inq ->
            val phone = inq.fatherPhone.ifBlank { inq.motherPhone.ifBlank { inq.phone } }.ifBlank { "—" }
            val payStatus = if (inq.installmentPaidType.isNotBlank()) {
                val mode = if (inq.modeOfPayment.isNotBlank()) " (${inq.modeOfPayment})" else ""
                "${inq.installmentPaidType}$mode"
            } else {
                "—"
            }
            listOf(
                (idx + 1).toString(),
                inq.fullName,
                inq.currentGrade.ifBlank { "—" },
                batchNameLookup(inq.targetBatchId),
                phone,
                inq.expectedJoiningDate.ifBlank { inq.createdAt },
                inq.status.label,
                payStatus
            )
        }
        val leftCols = setOf(1)
        val centerCols = setOf(0, 2, 3, 4, 5, 6, 7)

        val file = when (format) {
            ExportFormat.PDF -> generateTablePdf(
                context = context,
                filename = "$baseSlug.pdf",
                title = title,
                subtitle = subtitle,
                headers = headers,
                columnWeights = listOf(0.5f, 2.0f, 1.15f, 1.0f, 1.25f, 1.0f, 1.35f, 1.45f),
                centerAlignedCols = centerCols,
                headerCenterAligned = true,
                singleLineCells = true,
                rows = rows,
                landscape = true
            )
            ExportFormat.EXCEL -> generateXlsx(
                context = context,
                filename = "$baseSlug.xlsx",
                sheetName = "Registrations",
                rows = listOf(
                    listOf(InstituteConfig.INSTITUTE_NAME, title),
                    listOf(subtitle),
                    emptyList(),
                    headers
                ) + rows,
                headerRowIndexZeroBased = 3,
                leftAlignedCols = leftCols,
                centerAlignedCols = centerCols,
                styledTable = true
            )
            ExportFormat.WORD -> generateDocx(
                context = context,
                filename = "$baseSlug.docx",
                reportTitle = title,
                metaLine = subtitle,
                headers = headers,
                rows = rows,
                leftAlignedCols = leftCols,
                centerHeaders = true,
                noWrapCells = true,
                landscape = true
            )
        }
        return ExportPreviewPayload(
            file = file,
            displayName = file.name,
            format = format,
            title = title,
            subtitle = subtitle,
            tablePreview = ExportTablePreview(title, subtitle, headers, rows, leftCols, centerCols, true)
        )
    }

    // ==================== LEGACY DIRECT EXPORT WRAPPERS ====================

    fun exportAcademicReportPDF(
        context: Context,
        rows: List<AcademicExportRow>,
        batchName: String,
        subject: String,
        monthLabel: String
    ): String {
        val payload = buildAcademicReportPreview(context, ExportFormat.PDF, rows, batchName, subject, monthLabel)
        shareFile(context, payload.file, payload.format.mimeType, "Export Academic Report PDF")
        return payload.displayName
    }

    fun exportAcademicReportExcel(
        context: Context,
        rows: List<AcademicExportRow>,
        batchName: String,
        subject: String,
        monthLabel: String
    ): String {
        val payload = buildAcademicReportPreview(context, ExportFormat.EXCEL, rows, batchName, subject, monthLabel)
        shareFile(context, payload.file, payload.format.mimeType, "Export Academic Report Excel")
        return payload.displayName
    }

    fun exportAcademicReportWord(
        context: Context,
        rows: List<AcademicExportRow>,
        batchName: String,
        subject: String,
        monthLabel: String
    ): String {
        val payload = buildAcademicReportPreview(context, ExportFormat.WORD, rows, batchName, subject, monthLabel)
        shareFile(context, payload.file, payload.format.mimeType, "Export Academic Report Word")
        return payload.displayName
    }

    fun exportStudentReportCardPDF(
        context: Context,
        student: Student,
        batchName: String,
        monthLabel: String,
        performance: StudentMonthlyPerformance,
        attendance: StudentAttendanceSummary
    ): String {
        val filename = "${slugify(student.name)}_${slugify(monthLabel)}_report_card.pdf"
        val sortedWeeks = performance.weeks.sortedWith(
            compareBy<com.example.domain.WeekScoreSlot> { it.monthKey }.thenBy { it.week }
        )
        val isAllMonths = performance.month == InstituteConfig.ALL_MONTHS_KEY

        val infoLines = buildList {
            add("Student: ${student.name}   |   User ID: ${student.id}")
            val schoolPart = if (student.schoolName.isNotBlank()) "   |   School: ${student.schoolName}" else ""
            add("Batch: $batchName$schoolPart")
        }

        val dataRows = sortedWeeks.map { w ->
            val wkLabel = if (w.monthKey.isNotBlank() && isAllMonths) {
                val mOpt = InstituteConfig.AVAILABLE_MONTHS.firstOrNull { it.key == w.monthKey }
                val mCode = mOpt?.shortCode ?: w.monthKey
                val mShort = mOpt?.label?.substringAfter('(')?.substringBefore(')')?.trim().orEmpty()
                if (mShort.isNotBlank()) "$mCode ($mShort)\nTest #${w.week}" else "$mCode\nTest #${w.week}"
            } else {
                "Week ${w.week}"
            }
            val maxStr = if (w.hasRecord) AcademicCalculations.formatMarkNumber(w.maxMarks) else "—"
            val scoredStr = if (w.isAbsent) "Absent" else if (w.hasRecord) AcademicCalculations.formatMarkNumber(w.marksScored) else "—"
            val pctStr = if (w.isAbsent) "Absent" else if (w.hasRecord) String.format(Locale.US, "%.2f%%", w.percentage ?: 0.0) else "—"
            listOf(
                wkLabel,
                w.subject,
                w.testTitle,
                maxStr,
                scoredStr,
                pctStr
            )
        }

        val summaryRow = listOf(
            "TOTAL",
            "All Tests",
            "${performance.attendedCount} Attended, ${performance.absentCount} Absent (0)",
            if (performance.recordedWeeksCount == 0) "—" else AcademicCalculations.formatMarkNumber(performance.monthlyTotalMax),
            if (performance.recordedWeeksCount == 0) "—" else AcademicCalculations.formatMarkNumber(performance.monthlyTotalScored),
            if (performance.recordedWeeksCount == 0) "—" else String.format(Locale.US, "%.2f%%", performance.monthlyPercentage)
        )

        val avgExclStr = if (performance.attendedCount > 0) {
            AcademicCalculations.formatMarkNumber(performance.averageExcludingAbsent)
        } else {
            "—"
        }
        val scoreLine = if (performance.recordedWeeksCount == 0) {
            "Academic Summary ($monthLabel): No recorded tests yet."
        } else {
            "Academic Summary ($monthLabel): Total ${AcademicCalculations.formatMarkNumber(performance.monthlyTotalScored)} / ${AcademicCalculations.formatMarkNumber(performance.monthlyTotalMax)}  |  Overall: ${String.format(Locale.US, "%.2f%%", performance.monthlyPercentage)}  |  Overall Average (incl. absent as 0): ${AcademicCalculations.formatMarkNumber(performance.overallAverageMarks)}  |  Test Average Excluding Absent Days: $avgExclStr"
        }
        val attendanceLine = "Attendance Summary ($monthLabel): Present: ${attendance.daysPresent}  |  Late: ${attendance.daysLate}  |  Absent: ${attendance.daysAbsent}  |  Working Days: ${attendance.totalWorkingDays}  |  Attendance Rate: ${String.format(Locale.US, "%.2f%%", attendance.attendancePercentage)}"

        val file = generateTablePdf(
            context = context,
            filename = filename,
            title = "Student Academic Report Card — $monthLabel",
            infoLines = infoLines,
            headers = listOf("Period", "Subject", "Test Topic", "Max Marks", "Marks Scored", "Percentage"),
            rows = dataRows + listOf(summaryRow),
            columnWeights = listOf(1.25f, 1.30f, 2.20f, 0.90f, 1.10f, 1.15f),
            centerAlignedCols = setOf(1, 3, 4, 5),
            headerCenterAligned = true,
            highlightLastRow = true,
            landscape = false,
            footerNotes = listOf(scoreLine, attendanceLine),
            useRoyalNavy = true
        )
        return downloadExportToDevice(
            context = context,
            sourceFile = file,
            displayName = filename,
            mimeType = "application/pdf"
        )
    }

    fun exportStudentAttendancePDF(
        context: Context,
        students: List<Student>,
        records: List<StudentAttendanceRecord>,
        batchName: String,
        date: String
    ): String {
        val payload = buildStudentAttendancePreview(context, ExportFormat.PDF, students, records, batchName, date)
        shareFile(context, payload.file, payload.format.mimeType, "Export Student Attendance PDF")
        return payload.displayName
    }

    fun exportStudentAttendanceExcel(
        context: Context,
        students: List<Student>,
        records: List<StudentAttendanceRecord>,
        batchName: String,
        date: String
    ): String {
        val payload = buildStudentAttendancePreview(context, ExportFormat.EXCEL, students, records, batchName, date)
        shareFile(context, payload.file, payload.format.mimeType, "Export Student Attendance Excel")
        return payload.displayName
    }

    fun exportStudentAttendanceWord(
        context: Context,
        students: List<Student>,
        records: List<StudentAttendanceRecord>,
        batchName: String,
        date: String
    ): String {
        val payload = buildStudentAttendancePreview(context, ExportFormat.WORD, students, records, batchName, date)
        shareFile(context, payload.file, payload.format.mimeType, "Export Student Attendance Word")
        return payload.displayName
    }

    fun exportStaffAttendancePDF(
        context: Context,
        staff: List<StaffMember>,
        records: List<StaffAttendanceRecord>,
        date: String
    ): String {
        val payload = buildStaffAttendancePreview(context, ExportFormat.PDF, staff, records, date)
        shareFile(context, payload.file, payload.format.mimeType, "Export Staff Attendance PDF")
        return payload.displayName
    }

    fun exportStaffAttendanceExcel(
        context: Context,
        staff: List<StaffMember>,
        records: List<StaffAttendanceRecord>,
        date: String
    ): String {
        val payload = buildStaffAttendancePreview(context, ExportFormat.EXCEL, staff, records, date)
        shareFile(context, payload.file, payload.format.mimeType, "Export Staff Attendance Excel")
        return payload.displayName
    }

    fun exportStaffAttendanceWord(
        context: Context,
        staff: List<StaffMember>,
        records: List<StaffAttendanceRecord>,
        date: String
    ): String {
        val payload = buildStaffAttendancePreview(context, ExportFormat.WORD, staff, records, date)
        shareFile(context, payload.file, payload.format.mimeType, "Export Staff Attendance Word")
        return payload.displayName
    }

    fun exportRegistrationsPDF(
        context: Context,
        inquiries: List<RegistrationInquiry>,
        batchNameLookup: (String) -> String
    ): String {
        val payload = buildRegistrationsPreview(context, ExportFormat.PDF, inquiries, batchNameLookup)
        shareFile(context, payload.file, payload.format.mimeType, "Export Registrations PDF")
        return payload.displayName
    }

    fun exportRegistrationsExcel(
        context: Context,
        inquiries: List<RegistrationInquiry>,
        batchNameLookup: (String) -> String
    ): String {
        val payload = buildRegistrationsPreview(context, ExportFormat.EXCEL, inquiries, batchNameLookup)
        shareFile(context, payload.file, payload.format.mimeType, "Export Registrations Excel")
        return payload.displayName
    }

    fun exportRegistrationsWord(
        context: Context,
        inquiries: List<RegistrationInquiry>,
        batchNameLookup: (String) -> String
    ): String {
        val payload = buildRegistrationsPreview(context, ExportFormat.WORD, inquiries, batchNameLookup)
        shareFile(context, payload.file, payload.format.mimeType, "Export Registrations Word")
        return payload.displayName
    }

    fun downloadStudyMaterial(context: Context, material: StudyMaterial): String {
        val filename = "${slugify(material.className)}_${slugify(material.subject)}_week${material.week}.txt"
        val textContent = buildString {
            appendLine(material.title)
            appendLine("Class: ${material.className} | Subject: ${material.subject} | Week ${material.week}")
            appendLine("Uploaded: ${material.uploadDate} by ${material.uploadedBy}")
            appendLine()
            appendLine(material.summary)
            appendLine()
            appendLine(material.contentBody)
            if (!material.externalLink.isNullOrBlank()) {
                appendLine()
                appendLine("Reference Link: ${material.externalLink}")
            }
        }
        val file = File(exportsDir(context), filename)
        file.writeText(textContent)
        shareFile(context, file, "text/plain", "Save or Share Study Material")
        return filename
    }
}
