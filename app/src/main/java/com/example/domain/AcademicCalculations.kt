package com.example.domain

import com.example.config.InstituteConfig
import com.example.model.Batch
import com.example.model.StaffAttendanceRecord
import com.example.model.StaffAttendanceStatus
import com.example.model.StaffMember
import com.example.model.Student
import com.example.model.StudentAttendanceRecord
import com.example.model.StudentAttendanceStatus
import com.example.model.WeeklyTestScore
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

data class WeekScoreSlot(
    val week: Int,
    val subject: String,
    val hasRecord: Boolean,
    val isAbsent: Boolean,
    val marksScored: Double,
    val maxMarks: Double,
    val testTitle: String,
    val displayText: String
)

data class StudentMonthlyPerformance(
    val studentId: String,
    val studentName: String,
    val batchId: String,
    val subject: String,
    val month: String,
    val weeks: List<WeekScoreSlot>,
    val monthlyTotalScored: Double,
    val monthlyTotalMax: Double,
    val monthlyAverageMarks: Double,
    val monthlyPercentage: Double,
    val recordedWeeksCount: Int,
    val absentCount: Int
)

data class BatchSubjectSummary(
    val performances: List<StudentMonthlyPerformance>,
    val studentCount: Int,
    val avgPercentage: Double,
    val avgMonthlyScore: Double,
    val topPerformer: StudentMonthlyPerformance?
)

data class WeeklyChartPoint(
    val label: String,
    val subject: String,
    val avgPercentage: Double,
    val avgMarks: Double,
    val maxMarks: Double
)

data class MonthlyComparisonPoint(
    val monthKey: String,
    val monthLabel: String,
    val percentage: Double,
    val averageMarks: Double
)

data class StudentAttendanceSummary(
    val studentId: String,
    val month: String,
    val daysPresent: Int,
    val daysAbsent: Int,
    val daysLate: Int,
    val totalWorkingDays: Int,
    val attendancePercentage: Double
)

data class StaffAttendanceSummary(
    val date: String,
    val presentCount: Int,
    val absentCount: Int,
    val halfDayCount: Int,
    val unmarkedCount: Int,
    val totalStaff: Int
)

data class ValidationResult<T>(
    val valid: Boolean,
    val value: T? = null,
    val error: String? = null
)

data class ScoreDraftEntry(
    val raw: String = "",
    val isAbsent: Boolean = false,
    val error: String? = null
)

object AcademicCalculations {

    fun roundTo2(value: Double): Double = round(value * 100.0) / 100.0

    fun formatMarkNumber(value: Double): String {
        val rounded = roundTo2(value)
        return if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }

    fun computeStudentMonthlyPerformance(
        student: Student,
        subject: String,
        month: String,
        allScores: List<WeeklyTestScore>
    ): StudentMonthlyPerformance {
        val isAllSubjects = subject == "ALL"

        val slots = InstituteConfig.WEEKS.map { week ->
            val scheduledSubject = InstituteConfig.WEEKLY_SUBJECT_SCHEDULE[week] ?: "Mathematics"
            val match = allScores.firstOrNull { s ->
                s.studentId == student.id &&
                    s.batchId == student.batchId &&
                    s.month == month &&
                    s.week == week &&
                    (isAllSubjects || s.subject == subject)
            }

            if (match == null) {
                val subj = if (isAllSubjects) scheduledSubject else subject
                WeekScoreSlot(
                    week = week,
                    subject = subj,
                    hasRecord = false,
                    isAbsent = false,
                    marksScored = 0.0,
                    maxMarks = 25.0,
                    testTitle = "$subj · Week $week Test",
                    displayText = "—"
                )
            } else {
                val scored = if (match.isAbsent) {
                    0.0
                } else {
                    max(0.0, min(match.maxMarks, match.marksScored ?: 0.0))
                }
                val maxStr = formatMarkNumber(match.maxMarks)
                val scoredStr = formatMarkNumber(scored)
                WeekScoreSlot(
                    week = week,
                    subject = match.subject,
                    hasRecord = true,
                    isAbsent = match.isAbsent,
                    marksScored = scored,
                    maxMarks = match.maxMarks,
                    testTitle = match.testTitle.ifBlank { "Week $week Test" },
                    displayText = if (match.isAbsent) "AB/$maxStr" else "$scoredStr/$maxStr"
                )
            }
        }

        val recordedSlots = slots.filter { it.hasRecord }
        val monthlyTotalScored = roundTo2(recordedSlots.sumOf { it.marksScored })
        val monthlyTotalMax = roundTo2(recordedSlots.sumOf { it.maxMarks })

        val divisor = if (isAllSubjects) 4 else max(1, recordedSlots.size)
        val monthlyAverageMarks = if (recordedSlots.isNotEmpty()) {
            roundTo2(monthlyTotalScored / divisor)
        } else {
            0.0
        }
        val monthlyPercentage = if (monthlyTotalMax > 0.0) {
            roundTo2((monthlyTotalScored / monthlyTotalMax) * 100.0)
        } else {
            0.0
        }

        return StudentMonthlyPerformance(
            studentId = student.id,
            studentName = student.name,
            batchId = student.batchId,
            subject = subject,
            month = month,
            weeks = slots,
            monthlyTotalScored = monthlyTotalScored,
            monthlyTotalMax = monthlyTotalMax,
            monthlyAverageMarks = monthlyAverageMarks,
            monthlyPercentage = monthlyPercentage,
            recordedWeeksCount = recordedSlots.size,
            absentCount = recordedSlots.count { it.isAbsent }
        )
    }

    fun computeBatchSubjectSummary(
        students: List<Student>,
        batchId: String,
        subject: String,
        month: String,
        allScores: List<WeeklyTestScore>
    ): BatchSubjectSummary {
        val batchStudents = students.filter { it.batchId == batchId }
        val performances = batchStudents.map { st ->
            computeStudentMonthlyPerformance(st, subject, month, allScores)
        }
        val active = performances.filter { it.recordedWeeksCount > 0 }
        val avgPercentage = if (active.isNotEmpty()) {
            roundTo2(active.sumOf { it.monthlyPercentage } / active.size)
        } else {
            0.0
        }
        val avgMonthlyScore = if (active.isNotEmpty()) {
            roundTo2(active.sumOf { it.monthlyTotalScored } / active.size)
        } else {
            0.0
        }
        val topPerformer = active.maxByOrNull { it.monthlyPercentage }

        return BatchSubjectSummary(
            performances = performances,
            studentCount = batchStudents.size,
            avgPercentage = avgPercentage,
            avgMonthlyScore = avgMonthlyScore,
            topPerformer = topPerformer
        )
    }

    fun computeWeeklyChartSeries(
        students: List<Student>,
        batchId: String,
        subject: String,
        month: String,
        allScores: List<WeeklyTestScore>
    ): List<WeeklyChartPoint> {
        val batchStudentIds = students.filter { it.batchId == batchId }.map { it.id }.toSet()
        val isAllSubjects = subject == "ALL"

        return InstituteConfig.WEEKS.map { week ->
            val scheduledSubject = InstituteConfig.WEEKLY_SUBJECT_SCHEDULE[week] ?: "Mathematics"
            val weekRecords = allScores.filter { s ->
                s.batchId == batchId &&
                    s.month == month &&
                    s.week == week &&
                    (isAllSubjects || s.subject == subject) &&
                    batchStudentIds.contains(s.studentId)
            }

            val shortSubj = scheduledSubject.take(4)
            val label = if (isAllSubjects) "W$week ($shortSubj)" else "Week $week"

            if (weekRecords.isEmpty()) {
                WeeklyChartPoint(label, scheduledSubject, 0.0, 0.0, 0.0)
            } else {
                val totalScored = weekRecords.sumOf { if (it.isAbsent) 0.0 else (it.marksScored ?: 0.0) }
                val totalMax = weekRecords.sumOf { it.maxMarks }
                val avgMarks = roundTo2(totalScored / weekRecords.size)
                val avgPercentage = if (totalMax > 0.0) roundTo2((totalScored / totalMax) * 100.0) else 0.0
                WeeklyChartPoint(
                    label = label,
                    subject = weekRecords.first().subject,
                    avgPercentage = avgPercentage,
                    avgMarks = avgMarks,
                    maxMarks = weekRecords.first().maxMarks
                )
            }
        }
    }

    fun computeMonthlyComparisonSeries(
        students: List<Student>,
        batchId: String,
        subject: String,
        months: List<InstituteConfig.MonthOption>,
        allScores: List<WeeklyTestScore>,
        singleStudentId: String? = null
    ): List<MonthlyComparisonPoint> {
        val targetStudents = if (singleStudentId != null) {
            students.filter { it.id == singleStudentId }
        } else {
            students.filter { it.batchId == batchId }
        }

        return months.map { m ->
            val perfs = targetStudents.map { st ->
                computeStudentMonthlyPerformance(st, subject, m.key, allScores)
            }
            val withData = perfs.filter { it.recordedWeeksCount > 0 }
            val avgPct = if (withData.isNotEmpty()) {
                roundTo2(withData.sumOf { it.monthlyPercentage } / withData.size)
            } else {
                0.0
            }
            val avgTestMarks = if (withData.isNotEmpty()) {
                roundTo2(withData.sumOf { it.monthlyAverageMarks } / withData.size)
            } else {
                0.0
            }
            MonthlyComparisonPoint(
                monthKey = m.key,
                monthLabel = m.label.replace(" 2026", ""),
                percentage = avgPct,
                averageMarks = avgTestMarks
            )
        }
    }

    fun computeStudentAttendanceSummary(
        studentId: String,
        month: String,
        records: List<StudentAttendanceRecord>
    ): StudentAttendanceSummary {
        val monthRecords = records.filter { it.studentId == studentId && it.date.startsWith(month) }
        val daysPresent = monthRecords.count { it.status == StudentAttendanceStatus.PRESENT }
        val daysLate = monthRecords.count { it.status == StudentAttendanceStatus.LATE }
        val daysAbsent = monthRecords.count { it.status == StudentAttendanceStatus.ABSENT }
        val totalWorkingDays = monthRecords.size
        val attended = daysPresent + daysLate
        val attendancePercentage = if (totalWorkingDays > 0) {
            roundTo2((attended.toDouble() / totalWorkingDays) * 100.0)
        } else {
            0.0
        }

        return StudentAttendanceSummary(
            studentId = studentId,
            month = month,
            daysPresent = daysPresent,
            daysAbsent = daysAbsent,
            daysLate = daysLate,
            totalWorkingDays = totalWorkingDays,
            attendancePercentage = attendancePercentage
        )
    }

    fun computeStaffAttendanceSummary(
        staffList: List<StaffMember>,
        date: String,
        records: List<StaffAttendanceRecord>
    ): StaffAttendanceSummary {
        val dayRecords = records.filter { it.date == date }
        val presentCount = dayRecords.count { it.status == StaffAttendanceStatus.PRESENT }
        val absentCount = dayRecords.count { it.status == StaffAttendanceStatus.ABSENT }
        val halfDayCount = dayRecords.count { it.status == StaffAttendanceStatus.HALF_DAY }
        val markedIds = dayRecords.map { it.staffId }.toSet()
        val unmarkedCount = staffList.count { !markedIds.contains(it.id) }

        return StaffAttendanceSummary(
            date = date,
            presentCount = presentCount,
            absentCount = absentCount,
            halfDayCount = halfDayCount,
            unmarkedCount = unmarkedCount,
            totalStaff = staffList.size
        )
    }

    fun validateMaxMarksInput(rawValue: String): ValidationResult<Double> {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult(valid = false, error = "Enter maximum marks")
        }
        val num = trimmed.toDoubleOrNull()
            ?: return ValidationResult(valid = false, error = "Must be a valid number")
        if (num.isNaN() || !num.isFinite()) {
            return ValidationResult(valid = false, error = "Must be a valid number")
        }
        if (num <= 0.0) {
            return ValidationResult(valid = false, error = "Max marks must be greater than 0")
        }
        if (num > 1000.0) {
            return ValidationResult(valid = false, error = "Max marks cannot exceed 1000")
        }
        return ValidationResult(valid = true, value = roundTo2(num))
    }

    fun validateWeeklyScoreInput(rawValue: String, maxMarks: Double): ValidationResult<Double> {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult(valid = false, error = "Enter marks or mark Absent")
        }
        val num = trimmed.toDoubleOrNull()
            ?: return ValidationResult(valid = false, error = "Marks must be a valid number")
        if (num.isNaN() || !num.isFinite()) {
            return ValidationResult(valid = false, error = "Marks must be a valid number")
        }
        if (num < 0.0) {
            return ValidationResult(valid = false, error = "Marks cannot be negative")
        }
        if (num > maxMarks) {
            return ValidationResult(
                valid = false,
                error = "Cannot exceed max marks (${formatMarkNumber(maxMarks)})"
            )
        }
        return ValidationResult(valid = true, value = roundTo2(num))
    }

    fun generateNextStudentId(students: List<Student>): Pair<String, String> {
        var maxNum = 100
        val regex = Regex("^STU-(\\d+)$", RegexOption.IGNORE_CASE)
        for (s in students) {
            val match = regex.matchEntire(s.id.trim())
            if (match != null) {
                val n = match.groupValues[1].toIntOrNull() ?: 0
                if (n > maxNum) maxNum = n
            }
        }
        val nextNum = maxNum + 1
        return "STU-$nextNum" to "98450${nextNum.toString().padStart(5, '0')}"
    }

    fun validateTeacherPassword(password: String): ValidationResult<String> {
        val trimmed = password.trim()
        val hasLetter = trimmed.any { it.isLetter() }
        val hasDigit = trimmed.any { it.isDigit() }
        return if (!Regex("^[A-Za-z0-9]{10}$").matches(trimmed) || !hasLetter || !hasDigit) {
            ValidationResult(
                valid = false,
                error = "Password must be 10 characters with both letters and numbers."
            )
        } else {
            ValidationResult(valid = true, value = trimmed)
        }
    }

    fun validateTenDigitPassword(password: String): ValidationResult<String> {
        val trimmed = password.trim()
        return if (!Regex("^\\d{10}$").matches(trimmed)) {
            ValidationResult(valid = false, error = "Student password must be exactly 10 digits.")
        } else {
            ValidationResult(valid = true, value = trimmed)
        }
    }

    fun getBatchName(batches: List<Batch>, batchId: String): String =
        batches.firstOrNull { it.id == batchId }?.name ?: batchId

    fun getBatchClassName(batches: List<Batch>, batchId: String): String =
        batches.firstOrNull { it.id == batchId }?.className ?: ""

    fun countStudentAttendanceEdits(
        students: List<Student>,
        existingRecords: List<StudentAttendanceRecord>,
        draftStatuses: Map<String, StudentAttendanceStatus?>,
        batchId: String,
        date: String
    ): Int {
        var count = 0
        for (st in students) {
            val saved = existingRecords.firstOrNull {
                it.batchId == batchId && it.date == date && it.studentId == st.id
            }?.status
            val draft = draftStatuses[st.id]
            if (draft != saved) count += 1
        }
        return count
    }

    fun mergeStudentAttendanceDraft(
        students: List<Student>,
        existingRecords: List<StudentAttendanceRecord>,
        draftStatuses: Map<String, StudentAttendanceStatus?>,
        batchId: String,
        date: String
    ): List<StudentAttendanceRecord> {
        val idsToReplace = students.map { "${batchId}_${date}_${it.id}" }.toSet()
        val preserved = existingRecords.filterNot { idsToReplace.contains(it.id) }
        val nextForBatchDate = students.mapNotNull { st ->
            val status = draftStatuses[st.id]
            if (status != null) {
                StudentAttendanceRecord(
                    id = "${batchId}_${date}_${st.id}",
                    studentId = st.id,
                    batchId = batchId,
                    date = date,
                    status = status
                )
            } else {
                null
            }
        }
        return preserved + nextForBatchDate
    }

    fun countStaffAttendanceEdits(
        staff: List<StaffMember>,
        existingRecords: List<StaffAttendanceRecord>,
        draftStatuses: Map<String, StaffAttendanceStatus?>,
        draftRemarks: Map<String, String>,
        date: String
    ): Int {
        var count = 0
        for (member in staff) {
            val saved = existingRecords.firstOrNull { it.staffId == member.id && it.date == date }
            val savedStatus = saved?.status
            val savedRemarks = saved?.remarks ?: ""
            val draftStatus = draftStatuses[member.id]
            val draftRemark = draftRemarks[member.id] ?: ""
            if (draftStatus != savedStatus || draftRemark != savedRemarks) {
                count += 1
            }
        }
        return count
    }

    fun mergeStaffAttendanceDraft(
        staff: List<StaffMember>,
        existingRecords: List<StaffAttendanceRecord>,
        draftStatuses: Map<String, StaffAttendanceStatus?>,
        draftRemarks: Map<String, String>,
        date: String
    ): List<StaffAttendanceRecord> {
        val idsToReplace = staff.map { "${date}_${it.id}" }.toSet()
        val preserved = existingRecords.filterNot { idsToReplace.contains(it.id) }
        val nextForDate = staff.mapNotNull { member ->
            val draftRemark = draftRemarks[member.id] ?: ""
            val status = draftStatuses[member.id] ?: if (draftRemark.isNotBlank()) StaffAttendanceStatus.PRESENT else null
            if (status != null) {
                StaffAttendanceRecord(
                    id = "${date}_${member.id}",
                    staffId = member.id,
                    date = date,
                    status = status,
                    remarks = draftRemark
                )
            } else {
                null
            }
        }
        return preserved + nextForDate
    }

    fun hasWeeklyScoreEdits(
        students: List<Student>,
        existingScores: List<WeeklyTestScore>,
        scoreInputs: Map<String, ScoreDraftEntry>,
        testTitle: String,
        maxMarksRaw: String
    ): Boolean {
        if (existingScores.isEmpty()) {
            return students.any { st ->
                val item = scoreInputs[st.id]
                item != null && (item.isAbsent || item.raw.trim().isNotEmpty())
            }
        }

        val savedTitle = existingScores.first().testTitle.trim()
        val savedMax = formatMarkNumber(existingScores.first().maxMarks)
        if (testTitle.trim() != savedTitle || maxMarksRaw.trim() != savedMax) {
            return true
        }

        for (st in students) {
            val existing = existingScores.firstOrNull { it.studentId == st.id }
            val draft = scoreInputs[st.id] ?: ScoreDraftEntry()
            val savedAbsent = existing?.isAbsent ?: false
            val savedRaw = if (existing != null && !existing.isAbsent && existing.marksScored != null) {
                formatMarkNumber(existing.marksScored)
            } else {
                ""
            }
            if (draft.isAbsent != savedAbsent) return true
            if (!draft.isAbsent && draft.raw.trim() != savedRaw) return true
        }
        return false
    }
}
