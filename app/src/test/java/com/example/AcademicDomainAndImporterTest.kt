package com.example

import com.example.config.InstituteConfig
import com.example.data.SampleAcademicData
import com.example.data.SeedCatalog
import com.example.data.StudentImportParser
import com.example.domain.AcademicCalculations
import com.example.model.Student
import com.example.model.StudentAttendanceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AcademicDomainAndImporterTest {

    @Test
    fun studentUserIdAndPasswordFollowSpecification() {
        val ixId = AcademicCalculations.generateStudentUserId(
            batchIdOrName = "IX CBSE - I",
            studentName = "Aarush S",
            existingStudents = emptyList()
        )
        assertEquals("26IXCBSEAARUSH", ixId)

        val aadyaId = AcademicCalculations.generateStudentUserId(
            batchIdOrName = "batch-x-cbse-1",
            studentName = "Aadya Shetty",
            existingStudents = emptyList()
        )
        assertEquals("26XCBSEAADYA", aadyaId)

        val xIcseId = AcademicCalculations.generateStudentUserId(
            batchIdOrName = "X ICSE - II",
            studentName = "Aapti Giridhar Bandodekar",
            existingStudents = emptyList()
        )
        assertEquals("26XICSEAAPTI", xIcseId)

        val duplicateId = AcademicCalculations.generateStudentUserId(
            batchIdOrName = "IX CBSE - I",
            studentName = "Aarush S",
            existingStudents = listOf(
                Student(
                    id = "26IXCBSEAARUSH",
                    name = "Aarush S",
                    batchId = "batch-ix-cbse-1",
                    password = "THYNK12345",
                    parentName = "Parent of Aarush",
                    phone = "",
                    joinedDate = "2026-06-01"
                )
            )
        )
        assertEquals("26IXCBSEAARUSH2", duplicateId)

        assertEquals("THYNK10032", AcademicCalculations.generateStudentPassword("+91 98450 10032"))
        assertEquals("THYNK12345", AcademicCalculations.generateStudentPassword(""))
        assertEquals("THYNK12345", AcademicCalculations.generateStudentPassword("42"))
        assertTrue(AcademicCalculations.validateParentPassword("thynk12345").valid)
        assertTrue(AcademicCalculations.validateParentPassword("CUSTOM9988").valid)
        assertFalse(AcademicCalculations.validateParentPassword("AB12").valid)
        assertTrue(AcademicCalculations.validateStudentUserId("26XCBSEAADYA", emptyList()).valid)
        assertFalse(AcademicCalculations.validateStudentUserId("bad id!", emptyList()).valid)
        assertTrue(AcademicCalculations.validateTeacherPassword("THYNK67890").valid)
        assertEquals("THYNK67890", InstituteConfig.TEACHER_ACCESS_PASSWORD)
        assertFalse(AcademicCalculations.validateTeacherPassword("1234567890").valid)

        // Case-insensitive userId and password hashing parity
        assertEquals(
            AcademicCalculations.credentialHash("26XCBSEAADYA", "THYNK12345"),
            AcademicCalculations.credentialHash("26xcbseaadya", "thynk12345")
        )
    }

    @Test
    fun realSeedCatalogAndSampleDataTotalsAreConsistent() {
        val state = SampleAcademicData.createInitialAcademicData()

        assertEquals(6, state.batches.size)
        assertEquals(175, SeedCatalog.allStudentRows.size)
        assertEquals(175, state.students.size)
        assertEquals(4430, state.weeklyScores.size)
        assertTrue(state.students.all { it.password == "THYNK12345" && it.phone.isEmpty() })
        assertTrue(state.students.any { it.id == "26XCBSEAADYA" && it.name == "Aadya Shetty" })

        val aarush = state.students.first { s -> s.id == "26IXCBSEAARUSH" }
        val aarushPerf = AcademicCalculations.computeStudentMonthlyPerformance(
            student = aarush,
            subject = "ALL",
            month = InstituteConfig.ALL_MONTHS_KEY,
            allScores = state.weeklyScores
        )
        assertEquals(22, aarushPerf.recordedWeeksCount)
        assertEquals(7, aarushPerf.absentCount)
        assertEquals(15, aarushPerf.attendedCount)
        assertFalse(aarushPerf.isAllAbsent)
        // Cumulative total counts ALL occurred tests (absent = 0 out of maxMarks -> 95 / 440 = 21.59%)
        assertEquals(95.0, aarushPerf.monthlyTotalScored, 0.01)
        assertEquals(440.0, aarushPerf.monthlyTotalMax, 0.01)
        assertEquals(21.59, aarushPerf.monthlyPercentage, 0.01)
        assertEquals(4.32, aarushPerf.overallAverageMarks, 0.01)
        assertEquals(6.33, aarushPerf.averageExcludingAbsent, 0.01)

        // Monthly progress delta series (baseline + month-over-month deltas)
        val aarushMonthly = AcademicCalculations.computeMonthlyComparisonSeries(
            students = state.students,
            batchId = "batch-ix-cbse-1",
            subject = "ALL",
            months = InstituteConfig.AVAILABLE_MONTHS,
            allScores = state.weeklyScores,
            singleStudentId = aarush.id
        )
        assertEquals(6, aarushMonthly.size)
        assertTrue(aarushMonthly[0].isBaseline)
        assertEquals(0.0, aarushMonthly[0].progressDelta, 0.001)
        assertFalse(aarushMonthly[1].isBaseline)
        assertEquals(
            AcademicCalculations.roundTo2(aarushMonthly[1].percentage - aarushMonthly[0].percentage),
            aarushMonthly[1].progressDelta,
            0.001
        )

        val batchSummary = AcademicCalculations.computeBatchSubjectSummary(
            students = state.students,
            batchId = "batch-ix-cbse-1",
            subject = "ALL",
            month = InstituteConfig.ALL_MONTHS_KEY,
            allScores = state.weeklyScores
        )
        assertEquals(30, batchSummary.studentCount)
        assertNotNull(batchSummary.topPerformer)

        // Whole-Syllabus aggregate filters combine all batches of each syllabus cleanly
        val wholeXCbse = AcademicCalculations.computeBatchSubjectSummary(
            students = state.students,
            batchId = InstituteConfig.WHOLE_X_CBSE_ID,
            subject = "ALL",
            month = InstituteConfig.ALL_MONTHS_KEY,
            allScores = state.weeklyScores
        )
        assertEquals(
            state.students.count { InstituteConfig.matchesBatchFilter(it.batchId, InstituteConfig.WHOLE_X_CBSE_ID) },
            wholeXCbse.studentCount
        )
        assertTrue(wholeXCbse.studentCount > 50)
        assertNotNull(wholeXCbse.topPerformer)

        val wholeXIcse = AcademicCalculations.computeBatchSubjectSummary(
            students = state.students,
            batchId = InstituteConfig.WHOLE_X_ICSE_ID,
            subject = "ALL",
            month = InstituteConfig.ALL_MONTHS_KEY,
            allScores = state.weeklyScores
        )
        assertEquals(
            state.students.count { InstituteConfig.matchesBatchFilter(it.batchId, InstituteConfig.WHOLE_X_ICSE_ID) },
            wholeXIcse.studentCount
        )
    }

    @Test
    fun allAbsentStudentExcludesAbsentTestsFromTotalsAndMarksAllAbsent() {
        val student = Student(
            id = "26XCBSETEST",
            name = "Test Student",
            batchId = "batch-x-cbse-1",
            password = "THYNK12345",
            parentName = "Test Parent",
            phone = "9845011111",
            joinedDate = "2026-06-01"
        )
        val absentScores = listOf(
            com.example.model.WeeklyTestScore(
                id = "s1",
                studentId = student.id,
                batchId = student.batchId,
                subject = "Mathematics",
                month = "2026-12",
                week = 1,
                testTitle = "Algebra",
                maxMarks = 20.0,
                marksScored = null,
                isAbsent = true,
                updatedAt = "2026-12-01"
            )
        )
        val perf = AcademicCalculations.computeStudentMonthlyPerformance(
            student = student,
            subject = "ALL",
            month = "2026-12",
            allScores = absentScores
        )
        assertTrue(perf.isAllAbsent)
        assertEquals(1, perf.absentCount)
        assertEquals(0, perf.attendedCount)
        assertEquals(0.0, perf.monthlyTotalScored, 0.01)
        assertEquals(20.0, perf.monthlyTotalMax, 0.01)
        assertEquals(0.0, perf.monthlyPercentage, 0.01)
        assertEquals(0.0, perf.overallAverageMarks, 0.01)
        assertEquals(0.0, perf.averageExcludingAbsent, 0.01)
    }

    @Test
    fun csvImporterParsesStudentDetailsAttendanceAndWeeklyMarks() {
        val csv = """
            Student Name,Batch,Parent Name,Phone,School,Attendance Status,Attendance Date,Month,W1 Math,W2 Physics
            Rohan Kulkarni,X CBSE - I,Suresh Kulkarni,+91 98451 54321,DPS South,P,2026-12-10,2026-12,18.5,17
            Meera Iyer,X ICSE - II,Kavitha Iyer,9880098765,Bishop Cotton,AB,2026-12-10,2026-12,AB,19
        """.trimIndent()

        val initialState = SampleAcademicData.createInitialAcademicData()
        val parsed = StudentImportParser.parseBytes(
            fileName = "december_upload.csv",
            bytes = csv.toByteArray(Charsets.UTF_8),
            existingBatches = initialState.batches,
            existingStudents = emptyList()
        )

        assertEquals("CSV", parsed.sourceFormat)
        assertEquals(2, parsed.students.size)

        val rohan = parsed.students.first { it.name == "Rohan Kulkarni" }
        assertEquals("26XCBSEROHAN", rohan.id)
        assertEquals("THYNK54321", rohan.password)
        assertEquals("DPS South", rohan.schoolName)
        assertEquals("batch-x-cbse-1", rohan.batchId)

        val meera = parsed.students.first { it.name == "Meera Iyer" }
        assertEquals("26XICSEMEERA", meera.id)
        assertEquals("THYNK98765", meera.password)
        assertEquals("batch-x-icse-2", meera.batchId)

        assertEquals(2, parsed.studentAttendance.size)
        assertEquals(StudentAttendanceStatus.PRESENT, parsed.studentAttendance[0].status)
        assertEquals(StudentAttendanceStatus.ABSENT, parsed.studentAttendance[1].status)

        assertEquals(4, parsed.weeklyScores.size)
        val rohanMath = parsed.weeklyScores.first { it.studentId == rohan.id && it.subject == "Mathematics" }
        assertEquals(18.5, rohanMath.marksScored ?: -1.0, 0.01)
        val meeraMath = parsed.weeklyScores.first { it.studentId == meera.id && it.subject == "Mathematics" }
        assertTrue(meeraMath.isAbsent)
    }

    @Test
    fun csvImporterParsesSeparateMotherAndFatherParentSlots() {
        val csv = """
            Student Name,Batch,Mother Name,Mother Phone,Father Name,Father Phone,School
            Ananya Rao,X CBSE - II,Lakshmi Rao,9845011122,Prakash Rao,9845033344,NPS Koramangala
        """.trimIndent()
        val initialState = SampleAcademicData.createInitialAcademicData()
        val parsed = StudentImportParser.parseBytes(
            fileName = "parents_roster.csv",
            bytes = csv.toByteArray(Charsets.UTF_8),
            existingBatches = initialState.batches,
            existingStudents = emptyList()
        )
        assertEquals(1, parsed.students.size)
        val stu = parsed.students.first()
        assertEquals("Lakshmi Rao", stu.motherName)
        assertEquals("+91 98450 11122", stu.motherPhone)
        assertEquals("Prakash Rao", stu.fatherName)
        assertEquals("+91 98450 33344", stu.fatherPhone)
    }

    @Test
    fun xlsxMultiSheetImporterParsesWorkbooksAndMarksCleanly() {
        val xlsxBytes = buildMinimalMultiSheetXlsx()
        val initialState = SampleAcademicData.createInitialAcademicData()

        val parsed = StudentImportParser.parseBytes(
            fileName = "academy_batches.xlsx",
            bytes = xlsxBytes,
            existingBatches = initialState.batches,
            existingStudents = emptyList()
        )

        assertEquals("Excel (.xlsx)", parsed.sourceFormat)
        assertEquals(2, parsed.students.size)

        val s1 = parsed.students.first { it.name == "Kiran Verma" }
        assertEquals("26IXCBSEKIRAN", s1.id)
        assertEquals("THYNK11223", s1.password)
        assertEquals("National Public School", s1.schoolName)

        val s2 = parsed.students.first { it.name == "Diya Menon" }
        assertEquals("26XICSEDIYA", s2.id)
        assertEquals("THYNK77889", s2.password)
        assertEquals("Clarence High School", s2.schoolName)

        assertEquals(4, parsed.weeklyScores.size)
        val s1Math = parsed.weeklyScores.first { it.studentId == s1.id && it.subject == "Mathematics" }
        assertEquals(19.0, s1Math.marksScored ?: 0.0, 0.01)
        val s2Phys = parsed.weeklyScores.first { it.studentId == s2.id && it.subject == "Physics" }
        assertEquals(16.5, s2Phys.marksScored ?: 0.0, 0.01)
    }

    private fun buildMinimalMultiSheetXlsx(): ByteArray {
        val sharedStrings = listOf(
            "Name", "Parent", "Phone", "School", "W1 Math", "W2 Chemistry",
            "Kiran Verma", "Ramesh Verma", "9845011223", "National Public School",
            "Diya Menon", "Anitha Menon", "9900077889", "Clarence High School", "W3 Physics"
        )
        val siMap = sharedStrings.withIndex().associate { it.value to it.index }

        fun sharedStringsXml(): String = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${sharedStrings.size}" uniqueCount="${sharedStrings.size}">""")
            for (s in sharedStrings) {
                append("<si><t>$s</t></si>")
            }
            append("</sst>")
        }

        val workbookXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets>
                <sheet name="IX CBSE - I" sheetId="1" r:id="rId1"/>
                <sheet name="X ICSE - I" sheetId="2" r:id="rId2"/>
              </sheets>
            </workbook>
        """.trimIndent()

        val relsXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
            </Relationships>
        """.trimIndent()

        val sheet1Xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1">
                  <c r="A1" t="s"><v>${siMap["Name"]}</v></c>
                  <c r="B1" t="s"><v>${siMap["Parent"]}</v></c>
                  <c r="C1" t="s"><v>${siMap["Phone"]}</v></c>
                  <c r="D1" t="s"><v>${siMap["School"]}</v></c>
                  <c r="E1" t="s"><v>${siMap["W1 Math"]}</v></c>
                  <c r="F1" t="s"><v>${siMap["W2 Chemistry"]}</v></c>
                </row>
                <row r="2">
                  <c r="A2" t="s"><v>${siMap["Kiran Verma"]}</v></c>
                  <c r="B2" t="s"><v>${siMap["Ramesh Verma"]}</v></c>
                  <c r="C2" t="s"><v>${siMap["9845011223"]}</v></c>
                  <c r="D2" t="s"><v>${siMap["National Public School"]}</v></c>
                  <c r="E2"><v>19</v></c>
                  <c r="F2"><v>15</v></c>
                </row>
              </sheetData>
            </worksheet>
        """.trimIndent()

        val sheet2Xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1">
                  <c r="A1" t="s"><v>${siMap["Name"]}</v></c>
                  <c r="B1" t="s"><v>${siMap["Parent"]}</v></c>
                  <c r="C1" t="s"><v>${siMap["Phone"]}</v></c>
                  <c r="D1" t="s"><v>${siMap["School"]}</v></c>
                  <c r="E1" t="s"><v>${siMap["W1 Math"]}</v></c>
                  <c r="F1" t="s"><v>${siMap["W3 Physics"]}</v></c>
                </row>
                <row r="2">
                  <c r="A2" t="s"><v>${siMap["Diya Menon"]}</v></c>
                  <c r="B2" t="s"><v>${siMap["Anitha Menon"]}</v></c>
                  <c r="C2" t="s"><v>${siMap["9900077889"]}</v></c>
                  <c r="D2" t="s"><v>${siMap["Clarence High School"]}</v></c>
                  <c r="E2"><v>18</v></c>
                  <c r="F2"><v>16.5</v></c>
                </row>
              </sheetData>
            </worksheet>
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("xl/sharedStrings.xml", sharedStringsXml())
            addEntry("xl/workbook.xml", workbookXml)
            addEntry("xl/_rels/workbook.xml.rels", relsXml)
            addEntry("xl/worksheets/sheet1.xml", sheet1Xml)
            addEntry("xl/worksheets/sheet2.xml", sheet2Xml)
        }
        return baos.toByteArray()
    }

    @Test
    fun marksAndPercentagesRoundToNearestTwoDecimalsAndPdfWrapsWithoutClipping() {
        assertEquals(18.34, AcademicCalculations.roundTo2(18.335), 0.001)
        assertEquals(85.13, AcademicCalculations.roundTo2(85.125), 0.001)
        assertEquals("18.67", AcademicCalculations.formatMarkNumber(18.6667))
        assertEquals("20", AcademicCalculations.formatMarkNumber(20.0))

        val slot = com.example.domain.WeekScoreSlot(
            week = 1,
            subject = "Mathematics",
            hasRecord = true,
            isAbsent = false,
            marksScored = 17.0,
            maxMarks = 21.0,
            testTitle = "Quadratic Equations & Inequalities",
            displayText = "17/21"
        )
        assertEquals(80.95, slot.percentage ?: 0.0, 0.001)

        // PDF wrapper splits long titles and long IDs into stacked lines within maxWidth instead of clipping
        val measureFixed: (String) -> Float = { s -> s.length * 5f }
        val wrapped = com.example.export.ReportExporter.wrapTextToWidth(
            text = "Light - Reflection and Refraction Complete Chapter Test",
            maxWidth = 80f,
            measureWidth = measureFixed
        )
        assertTrue(wrapped.size >= 3)
        assertFalse(wrapped.any { it.contains("…") })
        assertTrue(wrapped.all { measureFixed(it) <= 80f })
        assertEquals(
            "Light - Reflection and Refraction Complete Chapter Test",
            wrapped.joinToString(" ")
        )

        val wrappedLongToken = com.example.export.ReportExporter.wrapTextToWidth(
            text = "26IXCBSEAARUSHVERYLONGID",
            maxWidth = 50f,
            measureWidth = measureFixed
        )
        assertTrue(wrappedLongToken.size >= 3)
        assertTrue(wrappedLongToken.all { measureFixed(it) <= 50f })
        assertEquals("26IXCBSEAARUSHVERYLONGID", wrappedLongToken.joinToString(""))
    }

    @Test
    fun monthlyProgressIgnoresAbsentTestsAndAllAbsentMonths() {
        val student = Student(
            id = "26XCBSEPROG",
            name = "Progress Student",
            batchId = "batch-x-cbse-1",
            password = "THYNK12345",
            parentName = "Parent",
            phone = "9845099999",
            joinedDate = "2026-06-01"
        )
        val months = InstituteConfig.AVAILABLE_MONTHS.take(3) // 2026-06, 2026-07, 2026-08
        val scores = listOf(
            // Month 1 (2026-06): 16/20 (80%) + Absent -> ignoring absent = 80.00%
            com.example.model.WeeklyTestScore(
                id = "m1w1", studentId = student.id, batchId = student.batchId,
                subject = "Mathematics", month = months[0].key, week = 1,
                testTitle = "M1", maxMarks = 20.0, marksScored = 16.0, isAbsent = false, updatedAt = "2026-06-05"
            ),
            com.example.model.WeeklyTestScore(
                id = "m1w2", studentId = student.id, batchId = student.batchId,
                subject = "Physics", month = months[0].key, week = 2,
                testTitle = "P1", maxMarks = 20.0, marksScored = null, isAbsent = true, updatedAt = "2026-06-12"
            ),
            // Month 2 (2026-07): All tests Absent -> excluded from comparison chain
            com.example.model.WeeklyTestScore(
                id = "m2w1", studentId = student.id, batchId = student.batchId,
                subject = "Mathematics", month = months[1].key, week = 1,
                testTitle = "M2", maxMarks = 20.0, marksScored = null, isAbsent = true, updatedAt = "2026-07-05"
            ),
            // Month 3 (2026-08): 18/20 (90%) -> compares against Month 1 (80%), delta = +10.00%
            com.example.model.WeeklyTestScore(
                id = "m3w1", studentId = student.id, batchId = student.batchId,
                subject = "Mathematics", month = months[2].key, week = 1,
                testTitle = "M3", maxMarks = 20.0, marksScored = 18.0, isAbsent = false, updatedAt = "2026-08-05"
            )
        )

        val series = AcademicCalculations.computeMonthlyComparisonSeries(
            students = listOf(student),
            batchId = student.batchId,
            subject = "ALL",
            months = months,
            allScores = scores,
            singleStudentId = student.id
        )

        assertEquals(3, series.size)
        assertEquals(months[0].key, series[0].monthKey)
        assertTrue(series[0].isBaseline)
        assertEquals(80.0, series[0].percentage, 0.01)

        assertEquals(months[1].key, series[1].monthKey)
        assertTrue(series[1].isAbsent)

        assertEquals(months[2].key, series[2].monthKey)
        assertFalse(series[2].isBaseline)
        assertEquals(90.0, series[2].percentage, 0.01)
        assertEquals(80.0, series[2].previousPercentage ?: 0.0, 0.01)
        assertEquals(10.0, series[2].progressDelta, 0.01)
    }

    @Test
    fun batchFirstNameCredentialHashAndWeeklyAttendanceStripWorkCleanly() {
        assertEquals(
            AcademicCalculations.batchFirstNameCredentialHash("batch-ix-cbse-1", "Lekha Amarala", "thynk12345"),
            AcademicCalculations.batchFirstNameCredentialHash("BATCH-IX-CBSE-1", "  lekha ", "THYNK12345")
        )

        val attendance = listOf(
            com.example.model.StudentAttendanceRecord(
                id = "a1", studentId = "26IXCBSEAARUSH", batchId = "batch-ix-cbse-1",
                date = "2026-12-06", status = StudentAttendanceStatus.ABSENT // Sunday
            ),
            com.example.model.StudentAttendanceRecord(
                id = "a2", studentId = "26IXCBSEAARUSH", batchId = "batch-ix-cbse-1",
                date = "2026-12-07", status = StudentAttendanceStatus.PRESENT // Monday
            ),
            com.example.model.StudentAttendanceRecord(
                id = "a3", studentId = "26IXCBSEAARUSH", batchId = "batch-ix-cbse-1",
                date = "2026-12-10", status = StudentAttendanceStatus.LATE // Thursday
            )
        )

        val strip = AcademicCalculations.computeWeeklyAttendanceStrip(
            studentId = "26IXCBSEAARUSH",
            records = attendance,
            selectedMonthKey = "2026-12",
            weekOffset = 0
        )
        assertEquals(7, strip.days.size)
        assertEquals(listOf("S", "M", "T", "W", "TH", "F", "S"), strip.days.map { it.dayLabel })
        assertTrue(strip.days[0].isSunday)
        assertFalse(strip.days[1].isSunday)
        assertFalse(strip.days[6].isSunday)
        assertEquals(StudentAttendanceStatus.ABSENT, strip.days[0].status)
        assertEquals(StudentAttendanceStatus.PRESENT, strip.days[1].status)
        assertEquals(StudentAttendanceStatus.LATE, strip.days[4].status)
    }

    @Test
    fun targetedNotificationDiffDetectsOnlyRealChildChanges() {
        val baseScore = com.example.model.WeeklyTestScore(
            id = "b_2026-12_1_S1",
            studentId = "S1",
            batchId = "batch-x-cbse-1",
            subject = "Mathematics",
            month = "2026-12",
            week = 1,
            testTitle = "Week 1 Test",
            maxMarks = 20.0,
            marksScored = 18.0,
            isAbsent = false,
            updatedAt = "2026-12-01T10:00:00Z"
        )
        // Only updatedAt changed -> NOT a semantic change (no parent notification should fire)
        val sameScoreNewTimestamp = baseScore.copy(updatedAt = "2026-12-17T11:30:00Z")
        assertFalse(AcademicCalculations.hasWeeklyScoreChanged(baseScore, sameScoreNewTimestamp))

        // Marks edited -> IS a semantic change
        assertTrue(AcademicCalculations.hasWeeklyScoreChanged(baseScore, baseScore.copy(marksScored = 19.0)))

        // Newly marked absent -> IS a semantic change
        assertTrue(
            AcademicCalculations.hasWeeklyScoreChanged(
                baseScore,
                baseScore.copy(marksScored = null, isAbsent = true)
            )
        )

        // Brand-new entry -> IS a semantic change
        assertTrue(AcademicCalculations.hasWeeklyScoreChanged(null, baseScore))

        val baseAtt = com.example.model.StudentAttendanceRecord(
            id = "b_2026-12-17_S1",
            studentId = "S1",
            batchId = "batch-x-cbse-1",
            date = "2026-12-17",
            status = StudentAttendanceStatus.PRESENT
        )
        assertFalse(AcademicCalculations.hasStudentAttendanceChanged(baseAtt, baseAtt.copy()))
        assertTrue(
            AcademicCalculations.hasStudentAttendanceChanged(
                baseAtt,
                baseAtt.copy(status = StudentAttendanceStatus.LATE)
            )
        )
        assertTrue(AcademicCalculations.hasStudentAttendanceChanged(null, baseAtt))

        // Absent with 0.0 vs null should NOT count as a change
        val absentNull = baseScore.copy(marksScored = null, isAbsent = true)
        val absentZero = baseScore.copy(marksScored = 0.0, isAbsent = true)
        assertFalse(AcademicCalculations.hasWeeklyScoreChanged(absentNull, absentZero))

        // Batch-wide save where only Student S2 changed and Student S1 had an imported/legacy record ID
        val s1Old = baseScore.copy(id = "LEGACY-S1-M1", studentId = "S1", marksScored = 18.0)
        val s2Old = baseScore.copy(id = "batch-x-cbse-1_2026-12_1_S2", studentId = "S2", marksScored = 15.0)
        val s1Next = s1Old.copy(id = "batch-x-cbse-1_2026-12_1_S1") // Different ID format, unchanged marks!
        val s2Next = s2Old.copy(marksScored = 19.0) // Only S2 changed
        val changedScores = AcademicCalculations.detectChangedWeeklyScores(
            previousScores = listOf(s1Old, s2Old),
            nextScores = listOf(s1Next, s2Next)
        )
        assertEquals(listOf("S2"), changedScores.map { it.studentId })

        val attS1Old = baseAtt.copy(id = "LEGACY-ATT-S1", studentId = "S1", status = StudentAttendanceStatus.PRESENT)
        val attS2Old = baseAtt.copy(id = "batch-x-cbse-1_2026-12-17_S2", studentId = "S2", status = StudentAttendanceStatus.PRESENT)
        val changedAtt = AcademicCalculations.detectChangedAttendance(
            previousRecords = listOf(attS1Old, attS2Old),
            nextRecords = listOf(
                attS1Old.copy(id = "batch-x-cbse-1_2026-12-17_S1"),
                attS2Old.copy(status = StudentAttendanceStatus.ABSENT)
            )
        )
        assertEquals(listOf("S2"), changedAtt.map { it.studentId })
    }
}
