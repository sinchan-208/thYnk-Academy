package com.example.data

import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.model.AcademicDataState
import com.example.model.Batch
import com.example.model.InquiryStatus
import com.example.model.MaterialFileType
import com.example.model.RegistrationInquiry
import com.example.model.StaffAttendanceRecord
import com.example.model.StaffAttendanceStatus
import com.example.model.StaffMember
import com.example.model.Student
import com.example.model.StudentAttendanceRecord
import com.example.model.StudentAttendanceStatus
import com.example.model.StudyMaterial
import com.example.model.WeeklyTestScore

object SampleAcademicData {

    private val subjectList = InstituteConfig.DEFAULT_SUBJECTS

    val initialBatches = listOf(
        Batch(
            id = "batch-ix-cbse-1",
            name = "IX CBSE - I",
            className = "Class 9 CBSE",
            batchCode = "IX CBSE - I",
            subjects = listOf("Mathematics", "Chemistry", "Physics", "Biology")
        ),
        Batch(
            id = "batch-x-cbse-1",
            name = "X CBSE - I",
            className = "Class 10 CBSE",
            batchCode = "X CBSE - I",
            subjects = subjectList
        ),
        Batch(
            id = "batch-x-cbse-2",
            name = "X CBSE - II",
            className = "Class 10 CBSE",
            batchCode = "X CBSE - II",
            subjects = subjectList
        ),
        Batch(
            id = "batch-x-cbse-3",
            name = "X CBSE - III",
            className = "Class 10 CBSE",
            batchCode = "X CBSE - III",
            subjects = subjectList
        ),
        Batch(
            id = "batch-x-icse-1",
            name = "X ICSE - I",
            className = "Class 10 ICSE",
            batchCode = "X ICSE - I",
            subjects = listOf("Mathematics", "Chemistry", "Physics", "Biology")
        ),
        Batch(
            id = "batch-x-icse-2",
            name = "X ICSE - II",
            className = "Class 10 ICSE",
            batchCode = "X ICSE - II",
            subjects = listOf("Mathematics", "Chemistry", "Physics", "Biology")
        )
    )

    private fun buildStudents(): List<Student> {
        return SeedCatalog.allStudentRows.map { row ->
            val lastWord = row.name.trim().substringAfterLast(' ', "Guardian")
            Student(
                id = row.userId,
                name = row.name,
                batchId = row.batchId,
                password = InstituteConfig.DEFAULT_PARENT_PASSWORD,
                parentName = "Parent of ${row.name.substringBefore(' ')} ($lastWord)",
                phone = "",
                schoolName = "",
                joinedDate = "2026-06-01"
            )
        }
    }

    private fun buildWeeklyScores(): List<WeeklyTestScore> {
        val scores = mutableListOf<WeeklyTestScore>()
        for (row in SeedCatalog.allStudentRows) {
            val specs = SeedCatalog.specsByBatch[row.batchId] ?: continue
            val rawValues = row.scoresCsv.split(",")
            specs.forEachIndexed { idx, spec ->
                val raw = rawValues.getOrNull(idx)?.trim() ?: "AB"
                val isAbsent = raw.equals("AB", ignoreCase = true) || raw.equals("A", ignoreCase = true)
                val marks = if (isAbsent) null else raw.toDoubleOrNull()
                val shortMonth = InstituteConfig.AVAILABLE_MONTHS.firstOrNull { it.key == spec.monthKey }?.shortCode ?: spec.monthKey
                val day = (spec.week * 6).coerceIn(1, 28).toString().padStart(2, '0')
                scores.add(
                    WeeklyTestScore(
                        id = "${row.batchId}_${spec.monthKey}_${spec.week}_${row.userId}",
                        studentId = row.userId,
                        batchId = row.batchId,
                        subject = spec.subject,
                        month = spec.monthKey,
                        week = spec.week,
                        testTitle = "$shortMonth · Test ${spec.testNum} (${spec.subject})",
                        maxMarks = spec.maxMarks,
                        marksScored = marks,
                        isAbsent = isAbsent || marks == null,
                        updatedAt = "${spec.monthKey}-${day}T10:30:00Z"
                    )
                )
            }
        }
        return scores
    }

    private fun buildStudentAttendance(students: List<Student>): List<StudentAttendanceRecord> {
        val records = mutableListOf<StudentAttendanceRecord>()
        val monthDays = listOf(
            "2026-06-04", "2026-06-11", "2026-06-18", "2026-06-25",
            "2026-07-02", "2026-07-09", "2026-07-16", "2026-07-23",
            "2026-08-06", "2026-08-13", "2026-08-20", "2026-08-27",
            "2026-09-03", "2026-09-10", "2026-09-17", "2026-09-24",
            "2026-10-08", "2026-10-15",
            "2026-11-05", "2026-11-12", "2026-11-19", "2026-11-26",
            "2026-12-03", "2026-12-07", "2026-12-10", "2026-12-12"
        )
        monthDays.forEachIndexed { dIdx, date ->
            students.forEachIndexed { stIdx, st ->
                val isNineDec = st.batchId == "batch-ix-cbse-1" && date.startsWith("2026-12")
                if (!isNineDec) {
                    val seed = (dIdx * 7 + stIdx * 3) % 19
                    val status = when (seed) {
                        0 -> StudentAttendanceStatus.ABSENT
                        5 -> StudentAttendanceStatus.LATE
                        else -> StudentAttendanceStatus.PRESENT
                    }
                    records.add(
                        StudentAttendanceRecord(
                            id = "${st.batchId}_${date}_${st.id}",
                            studentId = st.id,
                            batchId = st.batchId,
                            date = date,
                            status = status
                        )
                    )
                }
            }
        }
        return records
    }

    private val staff = listOf(
        StaffMember("STF-01", "Dr. Raghavendra Bhat", "Senior Mathematics Faculty", "Mathematics"),
        StaffMember("STF-02", "Prof. Sunita Krishnan", "Physics Lead Faculty", "Physics"),
        StaffMember("STF-03", "Ms. Priya Malhotra", "Chemistry Faculty", "Chemistry"),
        StaffMember("STF-04", "Mr. Karthik Hegde", "Biology & Lab Coordinator", "Biology"),
        StaffMember("STF-05", "Mrs. Nandini Kapoor", "Academic Coordinator & Admin", "Administration")
    )

    private fun buildStaffAttendance(): List<StaffAttendanceRecord> {
        val records = mutableListOf<StaffAttendanceRecord>()
        val days = listOf("2026-12-03", "2026-12-07", "2026-12-10", "2026-12-12")
        for (date in days) {
            for (member in staff) {
                var status = StaffAttendanceStatus.PRESENT
                var remarks = ""
                if (date == "2026-12-12" && member.id == "STF-04") {
                    status = StaffAttendanceStatus.HALF_DAY
                    remarks = "Morning biology lab review; afternoon leave"
                } else if (date == "2026-12-10" && member.id == "STF-03") {
                    status = StaffAttendanceStatus.ABSENT
                    remarks = "Medical leave"
                }
                records.add(
                    StaffAttendanceRecord(
                        id = "${date}_${member.id}",
                        staffId = member.id,
                        date = date,
                        status = status,
                        remarks = remarks
                    )
                )
            }
        }
        return records
    }

    private val materials: List<StudyMaterial> = emptyList()

    private val registrations = listOf(
        RegistrationInquiry(
            id = "REG-201",
            fullName = "Devansh Nair",
            parentName = "Harish Nair",
            phone = "+91 98451 77810",
            currentGrade = "Class 10 CBSE",
            targetBatchId = "batch-x-cbse-1",
            subjectsInterested = listOf("Mathematics", "Physics"),
            expectedJoiningDate = "2026-12-15",
            status = InquiryStatus.NEW_INQUIRY,
            remarks = "Scheduled Mathematics trial class on Thursday 4:30 PM.",
            createdAt = "2026-12-06"
        ),
        RegistrationInquiry(
            id = "REG-202",
            fullName = "Tanvi Deshpande",
            parentName = "Aparna Deshpande",
            phone = "+91 98451 77824",
            currentGrade = "Class 9 CBSE",
            targetBatchId = "batch-ix-cbse-1",
            subjectsInterested = listOf("Mathematics", "Physics", "Chemistry", "Biology"),
            expectedJoiningDate = "2026-12-16",
            status = InquiryStatus.SECOND_INSTALLMENT,
            remarks = "Parents reviewed syllabus; registration fee installment due Friday.",
            createdAt = "2026-12-08"
        )
    )

    fun createInitialAcademicData(): AcademicDataState {
        val students = buildStudents()
        return AcademicDataState(
            version = InstituteConfig.DATA_SCHEMA_VERSION,
            batches = initialBatches,
            students = students,
            staff = staff,
            studentAttendance = buildStudentAttendance(students),
            staffAttendance = buildStaffAttendance(),
            weeklyScores = buildWeeklyScores(),
            materials = materials,
            registrations = registrations
        )
    }
}
