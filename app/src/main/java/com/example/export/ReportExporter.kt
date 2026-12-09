package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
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
        context.startActivity(chooser)
    }

    private fun xmlEscape(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    // ==================== PDF GENERATION ====================

    private fun generateTablePdf(
        context: Context,
        filename: String,
        title: String,
        subtitle: String,
        headers: List<String>,
        rows: List<List<String>>,
        landscape: Boolean = true,
        footerNotes: List<String> = emptyList()
    ): File {
        val pageWidth = if (landscape) 842 else 595
        val pageHeight = if (landscape) 595 else 842
        val margin = 28f
        val doc = PdfDocument()

        val headerBgPaint = Paint().apply { color = Color.rgb(205, 0, 70) }
        val altRowPaint = Paint().apply { color = Color.rgb(248, 250, 252) }
        val borderPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.8f
        }
        val whiteBoldPaint = Paint().apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whiteSmallPaint = Paint().apply {
            color = Color.WHITE
            textSize = 9f
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 9f
            isAntiAlias = true
        }
        val thPaint = Paint().apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cellPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.5f
            isAntiAlias = true
        }

        val usableWidth = pageWidth - margin * 2
        val colWidth = usableWidth / headers.size.coerceAtLeast(1)
        val rowHeight = 20f

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

        fun drawBannerAndTitle(): Float {
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 54f, headerBgPaint)
            canvas.drawText(InstituteConfig.INSTITUTE_NAME, margin, 24f, whiteBoldPaint)
            canvas.drawText(InstituteConfig.INSTITUTE_SUBTITLE, margin, 40f, whiteSmallPaint)
            val ts = "Generated: ${formattedTimestamp()}"
            val tsWidth = whiteSmallPaint.measureText(ts)
            canvas.drawText(ts, pageWidth - margin - tsWidth, 40f, whiteSmallPaint)

            canvas.drawText(title, margin, 78f, titlePaint)
            canvas.drawText(subtitle, margin, 94f, subtitlePaint)
            return 110f
        }

        fun drawTableHeader(yPos: Float): Float {
            canvas.drawRect(margin, yPos, pageWidth - margin, yPos + rowHeight, headerBgPaint)
            headers.forEachIndexed { idx, h ->
                val x = margin + idx * colWidth + 4f
                val maxChars = ((colWidth - 8f) / 5.2f).toInt().coerceAtLeast(4)
                val clipped = if (h.length > maxChars) h.take(maxChars - 1) + "…" else h
                canvas.drawText(clipped, x, yPos + 13f, thPaint)
            }
            return yPos + rowHeight
        }

        var y = drawBannerAndTitle()
        y = drawTableHeader(y)

        rows.forEachIndexed { rowIdx, row ->
            if (y + rowHeight > pageHeight - margin - 30f) {
                doc.finishPage(page)
                pageNumber += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = drawTableHeader(margin)
            }
            if (rowIdx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, altRowPaint)
            }
            canvas.drawLine(margin, y + rowHeight, pageWidth - margin, y + rowHeight, borderPaint)
            row.forEachIndexed { colIdx, value ->
                val x = margin + colIdx * colWidth + 4f
                val maxChars = ((colWidth - 8f) / 4.8f).toInt().coerceAtLeast(4)
                val clipped = if (value.length > maxChars) value.take(maxChars - 1) + "…" else value
                canvas.drawText(clipped, x, y + 13f, cellPaint)
            }
            y += rowHeight
        }

        if (footerNotes.isNotEmpty()) {
            y += 16f
            footerNotes.forEach { note ->
                if (y + 16f > pageHeight - margin) {
                    doc.finishPage(page)
                    pageNumber += 1
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = margin
                }
                canvas.drawText(note, margin, y, titlePaint.apply { textSize = 9.5f })
                y += 16f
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

    // ==================== XLSX GENERATION ====================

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
        rows: List<List<String>>
    ): File {
        val outFile = File(exportsDir(context), filename)
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, row ->
                val rNum = rIdx + 1
                append("""<row r="$rNum">""")
                row.forEachIndexed { cIdx, cellVal ->
                    val ref = "${columnLetter(cIdx)}$rNum"
                    val asNum = cellVal.toDoubleOrNull()
                    if (asNum != null && !cellVal.startsWith("0") && !cellVal.startsWith("+")) {
                        append("""<c r="$ref"><v>$cellVal</v></c>""")
                    } else {
                        append("""<c r="$ref" t="inlineStr"><is><t>${xmlEscape(cellVal)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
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
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return outFile
    }

    // ==================== DOCX GENERATION ====================

    private fun generateDocx(
        context: Context,
        filename: String,
        reportTitle: String,
        metaLine: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val outFile = File(exportsDir(context), filename)
        val docXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
            append("""<w:p><w:r><w:rPr><w:b/><w:color w:val="CD0046"/><w:sz w:val="32"/></w:rPr><w:t>${xmlEscape(InstituteConfig.INSTITUTE_NAME)}</w:t></w:r></w:p>""")
            append("""<w:p><w:r><w:rPr><w:color w:val="475569"/><w:sz w:val="18"/></w:rPr><w:t>${xmlEscape("${InstituteConfig.INSTITUTE_SUBTITLE} · Generated ${formattedTimestamp()}")}</w:t></w:r></w:p>""")
            append("""<w:p><w:r><w:rPr><w:b/><w:sz w:val="24"/></w:rPr><w:t>${xmlEscape(reportTitle)}</w:t></w:r></w:p>""")
            append("""<w:p><w:r><w:rPr><w:color w:val="334155"/><w:sz w:val="20"/></w:rPr><w:t>${xmlEscape(metaLine)}</w:t></w:r></w:p>""")

            append("""<w:tbl><w:tblPr><w:tblW w:w="5000" w:type="pct"/><w:tblBorders>""")
            append("""<w:top w:val="single" w:sz="4" w:color="CBD5E1"/><w:bottom w:val="single" w:sz="4" w:color="CBD5E1"/>""")
            append("""<w:left w:val="single" w:sz="4" w:color="CBD5E1"/><w:right w:val="single" w:sz="4" w:color="CBD5E1"/>""")
            append("""<w:insideH w:val="single" w:sz="4" w:color="CBD5E1"/><w:insideV w:val="single" w:sz="4" w:color="CBD5E1"/>""")
            append("""</w:tblBorders></w:tblPr>""")

            // Header row
            append("<w:tr>")
            headers.forEach { h ->
                append("""<w:tc><w:tcPr><w:shd w:val="clear" w:color="auto" w:fill="CD0046"/></w:tcPr><w:p><w:r><w:rPr><w:b/><w:color w:val="FFFFFF"/><w:sz w:val="19"/></w:rPr><w:t>${xmlEscape(h)}</w:t></w:r></w:p></w:tc>""")
            }
            append("</w:tr>")

            // Data rows
            rows.forEach { row ->
                append("<w:tr>")
                row.forEach { cell ->
                    append("""<w:tc><w:p><w:r><w:rPr><w:sz w:val="19"/></w:rPr><w:t>${xmlEscape(cell)}</w:t></w:r></w:p></w:tc>""")
                }
                append("</w:tr>")
            }

            append("</w:tbl>")
            append("""<w:p><w:r><w:rPr><w:i/><w:color w:val="64748B"/><w:sz w:val="17"/></w:rPr><w:t>${xmlEscape("Official Record — ${InstituteConfig.INSTITUTE_NAME}")}</w:t></w:r></w:p>""")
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

    // ==================== PUBLIC EXPORT APIs ====================

    fun exportAcademicReportPDF(
        context: Context,
        rows: List<AcademicExportRow>,
        batchName: String,
        subject: String,
        monthLabel: String
    ): String {
        val isAll = subject == "ALL"
        val subjectHeading = if (isAll) "Monthly 4-Test Schedule (Math, Chem, Phys, Bio)" else subject
        val weekHeads = if (isAll) listOf("W1 (Math)", "W2 (Chem)", "W3 (Phys)", "W4 (Bio)") else listOf("Week 1", "Week 2", "Week 3", "Week 4")
        val filename = "${slugify(batchName)}_${slugify(if (isAll) "monthly_all_subjects" else subject)}_${slugify(monthLabel)}_report.pdf"
        val file = generateTablePdf(
            context = context,
            filename = filename,
            title = "Academic Performance & Attendance Report — $subjectHeading",
            subtitle = "Batch: $batchName  |  Month: $monthLabel  |  Students: ${rows.size}",
            headers = listOf("Student Name") + weekHeads + listOf("Monthly Total", "4-Test Avg", "Monthly %", "Attendance"),
            rows = rows.map { (p, a) ->
                listOf(
                    p.studentName,
                    p.weeks[0].displayText,
                    p.weeks[1].displayText,
                    p.weeks[2].displayText,
                    p.weeks[3].displayText,
                    "${AcademicCalculations.formatMarkNumber(p.monthlyTotalScored)} / ${AcademicCalculations.formatMarkNumber(p.monthlyTotalMax)}",
                    AcademicCalculations.formatMarkNumber(p.monthlyAverageMarks),
                    String.format(Locale.US, "%.2f%%", p.monthlyPercentage),
                    String.format(Locale.US, "%d/%d (%.1f%%)", a.daysPresent + a.daysLate, a.totalWorkingDays, a.attendancePercentage)
                )
            }
        )
        shareFile(context, file, "application/pdf", "Export Academic Report PDF")
        return filename
    }

    fun exportAcademicReportExcel(
        context: Context,
        rows: List<AcademicExportRow>,
        batchName: String,
        subject: String,
        monthLabel: String
    ): String {
        val isAll = subject == "ALL"
        val subjectHeading = if (isAll) "Monthly 4-Test Schedule (Math, Chem, Phys, Bio)" else subject
        val weekHeads = if (isAll) listOf("Week 1 (Math)", "Week 2 (Chem)", "Week 3 (Phys)", "Week 4 (Bio)") else listOf("Week 1", "Week 2", "Week 3", "Week 4")
        val filename = "${slugify(batchName)}_${slugify(if (isAll) "monthly_all_subjects" else subject)}_${slugify(monthLabel)}_report.xlsx"
        val sheetRows = listOf(
            listOf(InstituteConfig.INSTITUTE_NAME, InstituteConfig.INSTITUTE_SUBTITLE),
            listOf("Academic Performance & Attendance Report"),
            listOf("Batch", batchName, "Schedule", subjectHeading, "Month", monthLabel, "Exported", formattedTimestamp()),
            emptyList(),
            listOf("Student Name") + weekHeads + listOf("Total Scored", "Total Max", "4-Test Avg Marks", "Monthly Percentage (%)", "Days Attended", "Total Working Days", "Attendance (%)")
        ) + rows.map { (p, a) ->
            listOf(
                p.studentName,
                p.weeks[0].displayText,
                p.weeks[1].displayText,
                p.weeks[2].displayText,
                p.weeks[3].displayText,
                p.monthlyTotalScored.toString(),
                p.monthlyTotalMax.toString(),
                p.monthlyAverageMarks.toString(),
                p.monthlyPercentage.toString(),
                (a.daysPresent + a.daysLate).toString(),
                a.totalWorkingDays.toString(),
                a.attendancePercentage.toString()
            )
        }
        val file = generateXlsx(context, filename, "Academic Report", sheetRows)
        shareFile(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Export Academic Report Excel")
        return filename
    }

    fun exportAcademicReportWord(
        context: Context,
        rows: List<AcademicExportRow>,
        batchName: String,
        subject: String,
        monthLabel: String
    ): String {
        val isAll = subject == "ALL"
        val subjectHeading = if (isAll) "Monthly 4-Test Schedule (Math, Chem, Phys, Bio)" else subject
        val weekHeads = if (isAll) listOf("W1 (Math)", "W2 (Chem)", "W3 (Phys)", "W4 (Bio)") else listOf("W1", "W2", "W3", "W4")
        val filename = "${slugify(batchName)}_${slugify(if (isAll) "monthly_all_subjects" else subject)}_${slugify(monthLabel)}_report.docx"
        val file = generateDocx(
            context = context,
            filename = filename,
            reportTitle = "Academic Performance Report — $subjectHeading",
            metaLine = "Batch: $batchName · Month: $monthLabel · Total Students: ${rows.size}",
            headers = listOf("Student Name") + weekHeads + listOf("Total", "4-Test Avg", "Monthly %", "Attendance"),
            rows = rows.map { (p, a) ->
                listOf(
                    p.studentName,
                    p.weeks[0].displayText,
                    p.weeks[1].displayText,
                    p.weeks[2].displayText,
                    p.weeks[3].displayText,
                    "${AcademicCalculations.formatMarkNumber(p.monthlyTotalScored)}/${AcademicCalculations.formatMarkNumber(p.monthlyTotalMax)}",
                    AcademicCalculations.formatMarkNumber(p.monthlyAverageMarks),
                    String.format(Locale.US, "%.2f%%", p.monthlyPercentage),
                    String.format(Locale.US, "%d/%d (%.1f%%)", a.daysPresent + a.daysLate, a.totalWorkingDays, a.attendancePercentage)
                )
            }
        )
        shareFile(context, file, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Export Academic Report Word")
        return filename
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
        val file = generateTablePdf(
            context = context,
            filename = filename,
            title = "Student Academic Report Card — $monthLabel",
            subtitle = "${student.name}  |  Batch: $batchName  |  Guardian: ${student.parentName}",
            headers = listOf("Week", "Subject", "Test Topic", "Max Marks", "Marks Scored", "Percentage"),
            rows = performance.weeks.map { w ->
                listOf(
                    "Week ${w.week}",
                    w.subject,
                    w.testTitle,
                    if (w.hasRecord) AcademicCalculations.formatMarkNumber(w.maxMarks) else "—",
                    if (w.isAbsent) "Absent" else if (w.hasRecord) AcademicCalculations.formatMarkNumber(w.marksScored) else "—",
                    if (w.hasRecord) String.format(Locale.US, "%.2f%%", (w.marksScored / w.maxMarks.coerceAtLeast(1.0)) * 100.0) else "—"
                )
            },
            landscape = false,
            footerNotes = listOf(
                "Monthly Score Summary ($monthLabel): Total ${AcademicCalculations.formatMarkNumber(performance.monthlyTotalScored)}/${AcademicCalculations.formatMarkNumber(performance.monthlyTotalMax)}  |  4-Test Avg: ${AcademicCalculations.formatMarkNumber(performance.monthlyAverageMarks)}  |  Monthly %: ${String.format(Locale.US, "%.2f%%", performance.monthlyPercentage)}",
                "Attendance Summary ($monthLabel): Present: ${attendance.daysPresent}  |  Late: ${attendance.daysLate}  |  Absent: ${attendance.daysAbsent}  |  Working Days: ${attendance.totalWorkingDays}  |  Rate: ${String.format(Locale.US, "%.1f%%", attendance.attendancePercentage)}"
            )
        )
        shareFile(context, file, "application/pdf", "Download Student Report Card PDF")
        return filename
    }

    fun exportStudentAttendancePDF(
        context: Context,
        students: List<Student>,
        records: List<StudentAttendanceRecord>,
        batchName: String,
        date: String
    ): String {
        val filename = "attendance_${slugify(batchName)}_$date.pdf"
        val file = generateTablePdf(
            context = context,
            filename = filename,
            title = "Student Daily Attendance Register",
            subtitle = "Batch: $batchName  |  Date: $date  |  Enrolled: ${students.size}",
            headers = listOf("Student Name", "Parent / Guardian", "Status"),
            rows = students.map { st ->
                val rec = records.firstOrNull { it.studentId == st.id && it.date == date }
                listOf(st.name, st.parentName, rec?.status?.label ?: "Unmarked")
            },
            landscape = false
        )
        shareFile(context, file, "application/pdf", "Export Student Attendance PDF")
        return filename
    }

    fun exportStudentAttendanceExcel(
        context: Context,
        students: List<Student>,
        records: List<StudentAttendanceRecord>,
        batchName: String,
        date: String
    ): String {
        val filename = "attendance_${slugify(batchName)}_$date.xlsx"
        val rows = listOf(
            listOf(InstituteConfig.INSTITUTE_NAME, "Student Daily Attendance Register"),
            listOf("Batch", batchName, "Date", date, "Exported", formattedTimestamp()),
            emptyList(),
            listOf("Student Name", "Parent / Guardian", "Phone", "Status")
        ) + students.map { st ->
            val rec = records.firstOrNull { it.studentId == st.id && it.date == date }
            listOf(st.name, st.parentName, st.phone, rec?.status?.label ?: "Unmarked")
        }
        val file = generateXlsx(context, filename, "Attendance", rows)
        shareFile(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Export Student Attendance Excel")
        return filename
    }

    fun exportStudentAttendanceWord(
        context: Context,
        students: List<Student>,
        records: List<StudentAttendanceRecord>,
        batchName: String,
        date: String
    ): String {
        val filename = "attendance_${slugify(batchName)}_$date.docx"
        val file = generateDocx(
            context = context,
            filename = filename,
            reportTitle = "Student Daily Attendance Register",
            metaLine = "Batch: $batchName · Date: $date",
            headers = listOf("Student Name", "Parent / Guardian", "Status"),
            rows = students.map { st ->
                val rec = records.firstOrNull { it.studentId == st.id && it.date == date }
                listOf(st.name, st.parentName, rec?.status?.label ?: "Unmarked")
            }
        )
        shareFile(context, file, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Export Student Attendance Word")
        return filename
    }

    fun exportStaffAttendancePDF(
        context: Context,
        staff: List<StaffMember>,
        records: List<StaffAttendanceRecord>,
        date: String
    ): String {
        val filename = "staff_attendance_$date.pdf"
        val file = generateTablePdf(
            context = context,
            filename = filename,
            title = "Staff Daily Attendance Register",
            subtitle = "Date: $date  |  Total Staff: ${staff.size}",
            headers = listOf("Staff ID", "Name", "Department", "Role", "Status", "Remarks"),
            rows = staff.map { m ->
                val rec = records.firstOrNull { it.staffId == m.id && it.date == date }
                listOf(m.id, m.name, m.department, m.roleTitle, rec?.status?.label ?: "Unmarked", rec?.remarks?.ifBlank { "—" } ?: "—")
            },
            landscape = false
        )
        shareFile(context, file, "application/pdf", "Export Staff Attendance PDF")
        return filename
    }

    fun exportStaffAttendanceExcel(
        context: Context,
        staff: List<StaffMember>,
        records: List<StaffAttendanceRecord>,
        date: String
    ): String {
        val filename = "staff_attendance_$date.xlsx"
        val rows = listOf(
            listOf(InstituteConfig.INSTITUTE_NAME, "Staff Daily Attendance Register"),
            listOf("Date", date, "Exported", formattedTimestamp()),
            emptyList(),
            listOf("Staff ID", "Name", "Department", "Role", "Status", "Remarks")
        ) + staff.map { m ->
            val rec = records.firstOrNull { it.staffId == m.id && it.date == date }
            listOf(m.id, m.name, m.department, m.roleTitle, rec?.status?.label ?: "Unmarked", rec?.remarks ?: "")
        }
        val file = generateXlsx(context, filename, "Staff Attendance", rows)
        shareFile(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Export Staff Attendance Excel")
        return filename
    }

    fun exportStaffAttendanceWord(
        context: Context,
        staff: List<StaffMember>,
        records: List<StaffAttendanceRecord>,
        date: String
    ): String {
        val filename = "staff_attendance_$date.docx"
        val file = generateDocx(
            context = context,
            filename = filename,
            reportTitle = "Staff Daily Attendance Register",
            metaLine = "Date: $date",
            headers = listOf("Staff ID", "Name", "Department", "Status", "Remarks"),
            rows = staff.map { m ->
                val rec = records.firstOrNull { it.staffId == m.id && it.date == date }
                listOf(m.id, m.name, m.department, rec?.status?.label ?: "Unmarked", rec?.remarks?.ifBlank { "—" } ?: "—")
            }
        )
        shareFile(context, file, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Export Staff Attendance Word")
        return filename
    }

    fun exportRegistrationsPDF(
        context: Context,
        inquiries: List<RegistrationInquiry>,
        batchNameLookup: (String) -> String
    ): String {
        val filename = "registrations_${todayDateStr()}.pdf"
        val file = generateTablePdf(
            context = context,
            filename = filename,
            title = "Upcoming Student Admissions & Registrations Tracker",
            subtitle = "Total Records: ${inquiries.size}",
            headers = listOf("ID", "Student Name", "Parent", "Phone", "Grade", "Target Batch", "Subjects", "Joining Date", "Status", "Remarks"),
            rows = inquiries.map { inq ->
                listOf(
                    inq.id,
                    inq.fullName,
                    inq.parentName,
                    inq.phone,
                    inq.currentGrade,
                    batchNameLookup(inq.targetBatchId),
                    inq.subjectsInterested.joinToString(", "),
                    inq.expectedJoiningDate,
                    inq.status.label,
                    inq.remarks.ifBlank { "—" }
                )
            }
        )
        shareFile(context, file, "application/pdf", "Export Registrations PDF")
        return filename
    }

    fun exportRegistrationsExcel(
        context: Context,
        inquiries: List<RegistrationInquiry>,
        batchNameLookup: (String) -> String
    ): String {
        val filename = "registrations_${todayDateStr()}.xlsx"
        val rows = listOf(
            listOf(InstituteConfig.INSTITUTE_NAME, "Upcoming Student Admissions & Registrations Tracker"),
            listOf("Exported", formattedTimestamp(), "Total Records", inquiries.size.toString()),
            emptyList(),
            listOf("Full Name", "Parent/Guardian", "Phone", "Class", "Target Batch", "Subjects", "Expected Joining", "Status", "Remarks")
        ) + inquiries.map { inq ->
            listOf(
                inq.fullName,
                inq.parentName,
                inq.phone,
                inq.currentGrade,
                batchNameLookup(inq.targetBatchId),
                inq.subjectsInterested.joinToString(", "),
                inq.expectedJoiningDate,
                inq.status.label,
                inq.remarks
            )
        }
        val file = generateXlsx(context, filename, "Registrations", rows)
        shareFile(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Export Registrations Excel")
        return filename
    }

    fun exportRegistrationsWord(
        context: Context,
        inquiries: List<RegistrationInquiry>,
        batchNameLookup: (String) -> String
    ): String {
        val filename = "registrations_${todayDateStr()}.docx"
        val file = generateDocx(
            context = context,
            filename = filename,
            reportTitle = "Upcoming Student Admissions & Registrations",
            metaLine = "Total Inquiries: ${inquiries.size}",
            headers = listOf("ID", "Student Name", "Parent", "Phone", "Target Batch", "Joining Date", "Status"),
            rows = inquiries.map { inq ->
                listOf(
                    inq.id,
                    inq.fullName,
                    inq.parentName,
                    inq.phone,
                    batchNameLookup(inq.targetBatchId),
                    inq.expectedJoiningDate,
                    inq.status.label
                )
            }
        )
        shareFile(context, file, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Export Registrations Word")
        return filename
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
