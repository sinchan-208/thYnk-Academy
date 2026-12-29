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
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class WeeklyDayAttendanceCell(
    val dayLabel: String, // "S", "M", "T", "W", "TH", "F", "S"
    val isSunday: Boolean,
    val isoDate: String,
    val dayOfMonth: String,
    val status: StudentAttendanceStatus?
)

data class WeeklyAttendanceStrip(
    val weekRangeLabel: String,
    val sundayIso: String,
    val days: List<WeeklyDayAttendanceCell>
)

data class WeekScoreSlot(
    val week: Int,
    val subject: String,
    val hasRecord: Boolean,
    val isAbsent: Boolean,
    val marksScored: Double,
    val maxMarks: Double,
    val testTitle: String,
    val displayText: String,
    val monthKey: String = ""
) {
    val percentage: Double?
        get() = if (hasRecord && !isAbsent && maxMarks > 0.0) {
            AcademicCalculations.roundTo2((marksScored / maxMarks) * 100.0)
        } else {
            null
        }
}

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
    val absentCount: Int,
    val attendedCount: Int = (recordedWeeksCount - absentCount).coerceAtLeast(0),
    val overallAverageMarks: Double = monthlyAverageMarks,
    val averageExcludingAbsent: Double = 0.0
) {
    val isAllAbsent: Boolean
        get() = recordedWeeksCount > 0 && attendedCount == 0
}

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
    val maxMarks: Double,
    val isAbsent: Boolean = false,
    val totalScored: Double = avgMarks,
    val totalMax: Double = maxMarks,
    val detailTitle: String = label
)

data class MonthlyComparisonPoint(
    val monthKey: String,
    val monthLabel: String,
    val percentage: Double,
    val averageMarks: Double,
    val totalScored: Double = 0.0,
    val totalMax: Double = 0.0,
    val isAbsent: Boolean = false,
    val previousPercentage: Double? = null,
    val progressDelta: Double = 0.0,
    val isBaseline: Boolean = false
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

    fun roundTo2(value: Double): Double {
        if (!value.isFinite()) return 0.0
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun formatMarkNumber(value: Double): String {
        val rounded = roundTo2(value)
        return if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun userIdPrefixForBatch(batchIdOrName: String): String {
        val norm = batchIdOrName.uppercase(Locale.ROOT)
        return when {
            norm.contains("IX") || norm.contains("9") -> "26IXCBSE"
            norm.contains("ICSE") -> "26XICSE"
            else -> "26XCBSE"
        }
    }

    private val legacyStudentPrefixRegex = Regex("^26(CBSE|ICSE)(.+)$", RegexOption.IGNORE_CASE)
    private val legacyEmbeddedIdRegex = Regex("(^|[_:\\-])26(CBSE|ICSE)(_?[A-Za-z0-9.]+)", RegexOption.IGNORE_CASE)

    fun isLegacyStudentId(studentId: String): Boolean =
        legacyStudentPrefixRegex.matches(studentId.trim())

    /**
     * Converts legacy `26CBSE<studentname>` -> `26XCBSE<studentname>` and
     * `26ICSE<studentname>` -> `26XICSE<studentname>`, leaving `26XCBSE`, `26XICSE`,
     * and `26IXCBSE` IDs untouched.
     */
    fun migrateLegacyStudentId(studentId: String): String {
        val trimmed = studentId.trim()
        val match = legacyStudentPrefixRegex.matchEntire(trimmed) ?: return trimmed
        val board = match.groupValues[1].uppercase(Locale.ROOT)
        val suffix = match.groupValues[2].uppercase(Locale.ROOT)
        return "26X$board$suffix"
    }

    fun containsLegacyStudentPrefix(value: String): Boolean =
        legacyEmbeddedIdRegex.containsMatchIn(value)

    fun migrateLegacyRecordId(
        recordId: String,
        oldStudentId: String = "",
        newStudentId: String = ""
    ): String {
        var result = recordId
        if (oldStudentId.isNotBlank() && isLegacyStudentId(oldStudentId)) {
            val target = newStudentId.ifBlank { migrateLegacyStudentId(oldStudentId) }
            val idx = result.indexOf(oldStudentId, ignoreCase = true)
            if (idx >= 0) {
                result = result.replaceRange(idx, idx + oldStudentId.length, target)
            }
        }
        return legacyEmbeddedIdRegex.replace(result) { m ->
            val sep = m.groupValues[1]
            val board = m.groupValues[2].uppercase(Locale.ROOT)
            val suffix = m.groupValues[3].uppercase(Locale.ROOT)
            "${sep}26X$board$suffix"
        }
    }

    fun migrateLegacyScopeKey(scopeKey: String): String {
        if (!scopeKey.startsWith("student:")) return scopeKey
        val rawId = scopeKey.removePrefix("student:")
        return "student:${migrateLegacyStudentId(rawId)}"
    }

    /**
     * Non-destructively migrates an AcademicDataState so all student profiles, marks,
     * attendance, registrations, and notifications under `26CBSE*` / `26ICSE*` are moved
     * into `26XCBSE*` / `26XICSE*` without losing any existing records.
     */
    fun migrateLegacyAcademicData(state: com.example.model.AcademicDataState): Pair<com.example.model.AcademicDataState, Int> {
        var movedCount = 0

        val studentsByNewId = linkedMapOf<String, Student>()
        state.students.forEach { st ->
            val newId = migrateLegacyStudentId(st.id)
            if (!newId.equals(st.id, ignoreCase = false)) {
                movedCount++
            }
            val migrated = st.copy(id = newId)
            val existing = studentsByNewId[newId.uppercase(Locale.ROOT)]
            if (existing == null) {
                studentsByNewId[newId.uppercase(Locale.ROOT)] = migrated
            } else {
                // Keep richer/non-blank fields from both records without losing edits
                val existingIsLegacyOrigin = isLegacyStudentId(st.id)
                val primary = if (existingIsLegacyOrigin) existing else migrated
                val secondary = if (existingIsLegacyOrigin) migrated else existing
                studentsByNewId[newId.uppercase(Locale.ROOT)] = primary.copy(
                    parentName = primary.parentName.ifBlank { secondary.parentName },
                    phone = primary.phone.ifBlank { secondary.phone },
                    schoolName = primary.schoolName.ifBlank { secondary.schoolName },
                    joinedDate = primary.joinedDate.ifBlank { secondary.joinedDate },
                    motherName = primary.motherName.ifBlank { secondary.motherName },
                    motherPhone = primary.motherPhone.ifBlank { secondary.motherPhone },
                    fatherName = primary.fatherName.ifBlank { secondary.fatherName },
                    fatherPhone = primary.fatherPhone.ifBlank { secondary.fatherPhone },
                    password = when {
                        primary.password.isNotBlank() && !primary.password.equals(InstituteConfig.DEFAULT_PARENT_PASSWORD, ignoreCase = true) -> primary.password
                        secondary.password.isNotBlank() && !secondary.password.equals(InstituteConfig.DEFAULT_PARENT_PASSWORD, ignoreCase = true) -> secondary.password
                        else -> primary.password.ifBlank { secondary.password }
                    }
                )
            }
        }

        val scoresByKey = linkedMapOf<String, WeeklyTestScore>()
        state.weeklyScores.forEach { sc ->
            val newStudentId = migrateLegacyStudentId(sc.studentId)
            val newScoreId = migrateLegacyRecordId(sc.id, sc.studentId, newStudentId)
            val isLegacy = newStudentId != sc.studentId || newScoreId != sc.id
            if (isLegacy) movedCount++
            val migrated = sc.copy(id = newScoreId, studentId = newStudentId)
            val compKey = scoreCompositeKey(migrated)
            val existing = scoresByKey[compKey]
            if (existing == null) {
                scoresByKey[compKey] = migrated
            } else {
                val pickMigrated = when {
                    migrated.updatedAt > existing.updatedAt -> true
                    migrated.updatedAt < existing.updatedAt -> false
                    !migrated.isAbsent && existing.isAbsent -> true
                    migrated.marksScored != null && existing.marksScored == null -> true
                    else -> !isLegacy
                }
                if (pickMigrated) {
                    scoresByKey[compKey] = migrated
                }
            }
        }

        val attByKey = linkedMapOf<String, StudentAttendanceRecord>()
        state.studentAttendance.forEach { rec ->
            val newStudentId = migrateLegacyStudentId(rec.studentId)
            val newAttId = migrateLegacyRecordId(rec.id, rec.studentId, newStudentId)
            val isLegacy = newStudentId != rec.studentId || newAttId != rec.id
            if (isLegacy) movedCount++
            val migrated = rec.copy(id = newAttId, studentId = newStudentId)
            val compKey = attendanceCompositeKey(migrated)
            if (!attByKey.containsKey(compKey) || !isLegacy) {
                attByKey[compKey] = migrated
            }
        }

        val migratedRegs = state.registrations.map { reg ->
            val enrolled = reg.enrolledStudentId
            if (!enrolled.isNullOrBlank() && isLegacyStudentId(enrolled)) {
                movedCount++
                reg.copy(enrolledStudentId = migrateLegacyStudentId(enrolled))
            } else {
                reg
            }
        }

        val migratedNotifs = state.notifications.map { n ->
            val newTarget = if (n.targetStudentId.isNotBlank()) migrateLegacyStudentId(n.targetStudentId) else n.targetStudentId
            val newScope = migrateLegacyScopeKey(n.scopeKey)
            val newId = migrateLegacyRecordId(n.id, n.targetStudentId, newTarget)
            if (newTarget != n.targetStudentId || newScope != n.scopeKey || newId != n.id) {
                movedCount++
                n.copy(id = newId, targetStudentId = newTarget, scopeKey = newScope)
            } else {
                n
            }
        }

        if (movedCount == 0) {
            return state.copy(version = InstituteConfig.DATA_SCHEMA_VERSION) to 0
        }
        val result = state.copy(
            version = InstituteConfig.DATA_SCHEMA_VERSION,
            students = studentsByNewId.values.sortedBy { it.name },
            weeklyScores = scoresByKey.values.toList(),
            studentAttendance = attByKey.values.toList(),
            registrations = migratedRegs,
            notifications = migratedNotifs
        )
        return result to movedCount
    }

    fun studentNameSlug(name: String): String {
        val tokens = Regex("[A-Za-z0-9]+")
            .findAll(name.trim())
            .map { it.value.uppercase(Locale.ROOT) }
            .toList()
        return tokens.firstOrNull { it.length > 1 } ?: tokens.firstOrNull() ?: "STUDENT"
    }

    fun generateStudentUserId(
        batchIdOrName: String,
        studentName: String,
        existingStudents: List<Student>,
        excludeStudentId: String? = null
    ): String {
        val prefix = userIdPrefixForBatch(batchIdOrName)
        val baseSlug = studentNameSlug(studentName)
        val existingIdsLower = existingStudents
            .filter { excludeStudentId == null || !it.id.equals(excludeStudentId, ignoreCase = true) }
            .map { it.id.trim().lowercase(Locale.ROOT) }
            .toSet()

        var candidate = "$prefix$baseSlug"
        var suffix = 2
        while (existingIdsLower.contains(candidate.lowercase(Locale.ROOT))) {
            candidate = "$prefix$baseSlug$suffix"
            suffix += 1
        }
        return candidate
    }

    fun generateStudentPassword(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        return if (digits.length >= 5) {
            "THYNK${digits.takeLast(5)}"
        } else {
            InstituteConfig.DEFAULT_PARENT_PASSWORD
        }
    }

    fun credentialHash(userId: String, password: String): String {
        val normUser = userId.trim().lowercase(Locale.ROOT)
        val normPwd = password.trim().uppercase(Locale.ROOT)
        return sha256Hex("$normUser:$normPwd")
    }

    fun batchFirstNameCredentialHash(batchId: String, firstName: String, password: String): String {
        val normBatch = batchId.trim().lowercase(Locale.ROOT)
        val normFirst = studentNameSlug(firstName).lowercase(Locale.ROOT)
        val normPwd = password.trim().uppercase(Locale.ROOT)
        return sha256Hex("batch:$normBatch:$normFirst:$normPwd")
    }

    fun generateNextStudentId(
        students: List<Student>,
        batchIdOrName: String = "batch-x-cbse-1",
        studentName: String = "student",
        phone: String = "00000"
    ): Pair<String, String> {
        val userId = generateStudentUserId(batchIdOrName, studentName, students)
        val password = generateStudentPassword(phone)
        return userId to password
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

    fun validateParentPassword(password: String): ValidationResult<String> {
        val trimmed = password.trim().uppercase(Locale.ROOT)
        return if (!Regex("^[A-Z0-9]{5,20}$").matches(trimmed)) {
            ValidationResult(
                valid = false,
                error = "Password must be 5 to 20 letters or digits (default ${InstituteConfig.DEFAULT_PARENT_PASSWORD})."
            )
        } else {
            ValidationResult(valid = true, value = trimmed)
        }
    }

    fun validateStudentUserId(
        userId: String,
        existingStudents: List<Student>,
        originalStudentId: String? = null
    ): ValidationResult<String> {
        val trimmed = userId.trim().uppercase(Locale.ROOT)
        if (!Regex("^[A-Z0-9._-]{4,48}$").matches(trimmed)) {
            return ValidationResult(
                valid = false,
                error = "User ID must be 4–48 letters or numbers without spaces (e.g. 26XCBSEAADYA)."
            )
        }
        val conflict = existingStudents.any { st ->
            (originalStudentId == null || !st.id.equals(originalStudentId, ignoreCase = true)) &&
                st.id.equals(trimmed, ignoreCase = true)
        }
        if (conflict) {
            return ValidationResult(
                valid = false,
                error = "User ID $trimmed is already assigned to another student."
            )
        }
        return ValidationResult(valid = true, value = trimmed)
    }

    private fun buildSlotsAndMetrics(
        student: Student,
        subject: String,
        month: String,
        studentScores: List<WeeklyTestScore>,
        batchMonthWeeks: List<Int>
    ): StudentMonthlyPerformance {
        val isAllSubjects = subject == "ALL"
        val isAllMonths = month == InstituteConfig.ALL_MONTHS_KEY
        val schedule = InstituteConfig.weeklySubjectSchedule(student.batchId)

        val slots: List<WeekScoreSlot> = if (isAllMonths) {
            val sortedStudentScores = studentScores
                .sortedWith(compareBy<WeeklyTestScore> { it.month }.thenBy { it.week })

            sortedStudentScores.mapIndexed { idx, match ->
                val scored = if (match.isAbsent) 0.0 else max(0.0, min(match.maxMarks, match.marksScored ?: 0.0))
                val maxStr = formatMarkNumber(match.maxMarks)
                val scoredStr = formatMarkNumber(scored)
                val shortM = InstituteConfig.AVAILABLE_MONTHS.firstOrNull { it.key == match.month }?.shortCode ?: match.month
                WeekScoreSlot(
                    week = idx + 1,
                    subject = match.subject,
                    hasRecord = true,
                    isAbsent = match.isAbsent,
                    marksScored = scored,
                    maxMarks = match.maxMarks,
                    testTitle = match.testTitle.ifBlank { "$shortM · ${match.subject}" },
                    displayText = if (match.isAbsent) "Absent" else "$scoredStr/$maxStr",
                    monthKey = match.month
                )
            }
        } else {
            val targetWeeks = if (batchMonthWeeks.isNotEmpty()) {
                batchMonthWeeks
            } else if (isAllSubjects) {
                InstituteConfig.WEEKS
            } else {
                InstituteConfig.WEEKS.filter { (schedule[it] ?: "Mathematics") == subject }
                    .ifEmpty { InstituteConfig.WEEKS }
            }
            val scoreByWeek = studentScores.associateBy { it.week }

            targetWeeks.map { week ->
                val scheduledSubject = schedule[week] ?: "Mathematics"
                val match = scoreByWeek[week]

                if (match == null) {
                    val subj = if (isAllSubjects) scheduledSubject else subject
                    WeekScoreSlot(
                        week = week,
                        subject = subj,
                        hasRecord = false,
                        isAbsent = false,
                        marksScored = 0.0,
                        maxMarks = 20.0,
                        testTitle = "$subj · Week $week Test",
                        displayText = "—",
                        monthKey = month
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
                        displayText = if (match.isAbsent) "Absent" else "$scoredStr/$maxStr",
                        monthKey = month
                    )
                }
            }
        }

        val recordedSlots = slots.filter { it.hasRecord }
        val attendedSlots = recordedSlots.filter { !it.isAbsent }
        val absentCount = recordedSlots.count { it.isAbsent }

        // Cumulative score and overall percentage include ALL occurred tests (absent counted as 0 out of maxMarks).
        val monthlyTotalScored = roundTo2(recordedSlots.sumOf { if (it.isAbsent) 0.0 else it.marksScored })
        val monthlyTotalMax = roundTo2(recordedSlots.sumOf { it.maxMarks })
        val overallAverageMarks = if (recordedSlots.isNotEmpty()) {
            roundTo2(monthlyTotalScored / recordedSlots.size)
        } else {
            0.0
        }
        val averageExcludingAbsent = if (attendedSlots.isNotEmpty()) {
            roundTo2(monthlyTotalScored / attendedSlots.size)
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
            monthlyAverageMarks = overallAverageMarks,
            monthlyPercentage = monthlyPercentage,
            recordedWeeksCount = recordedSlots.size,
            absentCount = absentCount,
            attendedCount = attendedSlots.size,
            overallAverageMarks = overallAverageMarks,
            averageExcludingAbsent = averageExcludingAbsent
        )
    }

    fun computeStudentMonthlyPerformance(
        student: Student,
        subject: String,
        month: String,
        allScores: List<WeeklyTestScore>
    ): StudentMonthlyPerformance {
        val isAllSubjects = subject == "ALL"
        val isAllMonths = month == InstituteConfig.ALL_MONTHS_KEY
        val filteredScores = allScores.filter { s ->
            s.batchId == student.batchId &&
                (isAllMonths || s.month == month) &&
                (isAllSubjects || s.subject == subject)
        }
        val batchMonthWeeks = if (isAllMonths) {
            emptyList()
        } else {
            filteredScores.map { it.week }.distinct().sorted()
        }
        val studentScores = filteredScores.filter { it.studentId == student.id }
        return buildSlotsAndMetrics(student, subject, month, studentScores, batchMonthWeeks)
    }

    fun computeBatchSubjectSummary(
        students: List<Student>,
        batchId: String,
        subject: String,
        month: String,
        allScores: List<WeeklyTestScore>
    ): BatchSubjectSummary {
        val isAllSubjects = subject == "ALL"
        val isAllMonths = month == InstituteConfig.ALL_MONTHS_KEY
        val batchStudents = students.filter { InstituteConfig.matchesBatchFilter(it.batchId, batchId) }
        val relevantScores = allScores.filter { s ->
            InstituteConfig.matchesBatchFilter(s.batchId, batchId) &&
                (isAllMonths || s.month == month) &&
                (isAllSubjects || s.subject == subject)
        }
        val weeksByBatch = if (isAllMonths) {
            emptyMap()
        } else {
            relevantScores.groupBy { it.batchId }.mapValues { (_, list) ->
                list.map { it.week }.distinct().sorted()
            }
        }
        val scoresByStudentAndBatch = relevantScores.groupBy { it.studentId to it.batchId }

        val performances = batchStudents.map { st ->
            buildSlotsAndMetrics(
                student = st,
                subject = subject,
                month = month,
                studentScores = scoresByStudentAndBatch[st.id to st.batchId].orEmpty(),
                batchMonthWeeks = weeksByBatch[st.batchId].orEmpty()
            )
        }
        val recorded = performances.filter { it.recordedWeeksCount > 0 }
        val attended = performances.filter { it.attendedCount > 0 }
        val avgPercentage = if (recorded.isNotEmpty()) {
            roundTo2(recorded.sumOf { it.monthlyPercentage } / recorded.size)
        } else {
            0.0
        }
        val avgMonthlyScore = if (recorded.isNotEmpty()) {
            roundTo2(recorded.sumOf { it.monthlyTotalScored } / recorded.size)
        } else {
            0.0
        }
        val topPerformer = attended.maxByOrNull { it.monthlyPercentage }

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
        val batchStudentIds = students
            .filter { InstituteConfig.matchesBatchFilter(it.batchId, batchId) }
            .map { it.id }
            .toSet()
        val isAllSubjects = subject == "ALL"
        val isAllMonths = month == InstituteConfig.ALL_MONTHS_KEY
        val schedule = InstituteConfig.weeklySubjectSchedule(batchId)

        if (isAllMonths) {
            return InstituteConfig.AVAILABLE_MONTHS.mapNotNull { mOpt ->
                val mRecords = allScores.filter { s ->
                    InstituteConfig.matchesBatchFilter(s.batchId, batchId) &&
                        s.month == mOpt.key &&
                        (isAllSubjects || s.subject == subject) &&
                        batchStudentIds.contains(s.studentId)
                }
                if (mRecords.isEmpty()) null else {
                    val allAbsent = mRecords.none { !it.isAbsent }
                    val totalScored = roundTo2(mRecords.sumOf { if (it.isAbsent) 0.0 else (it.marksScored ?: 0.0) })
                    val totalMax = roundTo2(mRecords.sumOf { it.maxMarks })
                    WeeklyChartPoint(
                        label = mOpt.shortCode,
                        subject = if (isAllSubjects) "All Subjects" else subject,
                        avgPercentage = if (totalMax > 0.0) roundTo2((totalScored / totalMax) * 100.0) else 0.0,
                        avgMarks = roundTo2(totalScored / mRecords.size),
                        maxMarks = mRecords.first().maxMarks,
                        isAbsent = allAbsent,
                        totalScored = totalScored,
                        totalMax = totalMax,
                        detailTitle = "${mOpt.label} (${if (isAllSubjects) "All Subjects" else subject})"
                    )
                }
            }
        }

        val weeksInMonth = allScores
            .filter {
                InstituteConfig.matchesBatchFilter(it.batchId, batchId) &&
                    it.month == month &&
                    (isAllSubjects || it.subject == subject) &&
                    batchStudentIds.contains(it.studentId)
            }
            .map { it.week }
            .distinct()
            .sorted()
            .ifEmpty { InstituteConfig.WEEKS }

        return weeksInMonth.map { week ->
            val scheduledSubject = schedule[week] ?: "Mathematics"
            val weekRecords = allScores.filter { s ->
                InstituteConfig.matchesBatchFilter(s.batchId, batchId) &&
                    s.month == month &&
                    s.week == week &&
                    (isAllSubjects || s.subject == subject) &&
                    batchStudentIds.contains(s.studentId)
            }

            val actualSubject = weekRecords.firstOrNull()?.subject ?: scheduledSubject
            val shortSubj = actualSubject.take(4)
            val label = if (isAllSubjects) "W$week ($shortSubj)" else "Week $week"

            if (weekRecords.isEmpty()) {
                WeeklyChartPoint(
                    label = label,
                    subject = actualSubject,
                    avgPercentage = 0.0,
                    avgMarks = 0.0,
                    maxMarks = 0.0,
                    isAbsent = false,
                    totalScored = 0.0,
                    totalMax = 0.0,
                    detailTitle = "Week $week · $actualSubject"
                )
            } else {
                val allAbsent = weekRecords.none { !it.isAbsent }
                val totalScored = roundTo2(weekRecords.sumOf { if (it.isAbsent) 0.0 else (it.marksScored ?: 0.0) })
                val totalMax = roundTo2(weekRecords.sumOf { it.maxMarks })
                val avgMarks = roundTo2(totalScored / weekRecords.size)
                val avgPercentage = if (totalMax > 0.0) roundTo2((totalScored / totalMax) * 100.0) else 0.0
                val title = weekRecords.firstOrNull()?.testTitle?.takeIf { it.isNotBlank() }
                    ?: "Week $week · $actualSubject"
                WeeklyChartPoint(
                    label = label,
                    subject = actualSubject,
                    avgPercentage = avgPercentage,
                    avgMarks = avgMarks,
                    maxMarks = weekRecords.first().maxMarks,
                    isAbsent = allAbsent,
                    totalScored = totalScored,
                    totalMax = totalMax,
                    detailTitle = title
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
            students.filter { InstituteConfig.matchesBatchFilter(it.batchId, batchId) }
        }
        val isAllSubjects = subject == "ALL"
        val relevantScores = allScores.filter { s ->
            (isAllSubjects || s.subject == subject) &&
                (if (singleStudentId != null) s.studentId == singleStudentId else InstituteConfig.matchesBatchFilter(s.batchId, batchId))
        }
        val scoresByMonth = relevantScores.groupBy { it.month }

        val rawPoints = months.mapNotNull { m ->
            val mScores = scoresByMonth[m.key].orEmpty()
            val weeksByBatch = mScores.groupBy { it.batchId }.mapValues { (_, list) ->
                list.map { it.week }.distinct().sorted()
            }
            val scoresByStudentAndBatch = mScores.groupBy { it.studentId to it.batchId }

            val perfs = targetStudents.map { st ->
                buildSlotsAndMetrics(
                    student = st,
                    subject = subject,
                    month = m.key,
                    studentScores = scoresByStudentAndBatch[st.id to st.batchId].orEmpty(),
                    batchMonthWeeks = weeksByBatch[st.batchId].orEmpty()
                )
            }
            val withRecords = perfs.filter { it.recordedWeeksCount > 0 }
            val withAttended = perfs.filter { it.attendedCount > 0 }
            if (withRecords.isEmpty()) {
                null
            } else if (withAttended.isEmpty()) {
                MonthlyComparisonPoint(
                    monthKey = m.key,
                    monthLabel = m.shortCode,
                    percentage = 0.0,
                    averageMarks = 0.0,
                    totalScored = 0.0,
                    totalMax = 0.0,
                    isAbsent = true
                )
            } else {
                // Use strictly attended tests when computing monthly comparison & improvement
                val attendedStats = withAttended.map { perf ->
                    val attendedSlots = perf.weeks.filter { it.hasRecord && !it.isAbsent }
                    val scored = roundTo2(attendedSlots.sumOf { it.marksScored })
                    val maxM = roundTo2(attendedSlots.sumOf { it.maxMarks })
                    val pct = if (maxM > 0.0) roundTo2((scored / maxM) * 100.0) else 0.0
                    val avg = if (attendedSlots.isNotEmpty()) roundTo2(scored / attendedSlots.size) else 0.0
                    Triple(pct, avg, scored to maxM)
                }
                val avgPct = roundTo2(attendedStats.sumOf { it.first } / attendedStats.size)
                val avgTestMarks = roundTo2(attendedStats.sumOf { it.second } / attendedStats.size)
                val sumScored = roundTo2(attendedStats.sumOf { it.third.first })
                val sumMax = roundTo2(attendedStats.sumOf { it.third.second })
                MonthlyComparisonPoint(
                    monthKey = m.key,
                    monthLabel = m.shortCode,
                    percentage = avgPct,
                    averageMarks = avgTestMarks,
                    totalScored = roundTo2(sumScored / attendedStats.size),
                    totalMax = roundTo2(sumMax / attendedStats.size),
                    isAbsent = false
                )
            }
        }

        var lastAttendedPct: Double? = null
        return rawPoints.map { pt ->
            if (pt.isAbsent) {
                pt.copy(
                    previousPercentage = null,
                    progressDelta = 0.0,
                    isBaseline = false
                )
            } else {
                val prevPct = lastAttendedPct
                val delta = if (prevPct != null) roundTo2(pt.percentage - prevPct) else 0.0
                lastAttendedPct = pt.percentage
                pt.copy(
                    previousPercentage = prevPct,
                    progressDelta = delta,
                    isBaseline = prevPct == null
                )
            }
        }
    }

    fun computeWeeklyAttendanceStrip(
        studentId: String,
        records: List<StudentAttendanceRecord>,
        selectedMonthKey: String = InstituteConfig.ALL_MONTHS_KEY,
        weekOffset: Int = 0
    ): WeeklyAttendanceStrip {
        val studentRecords = records.filter { it.studentId == studentId }
        val filteredByMonth = if (selectedMonthKey != InstituteConfig.ALL_MONTHS_KEY) {
            studentRecords.filter { it.date.startsWith(selectedMonthKey) }
        } else {
            studentRecords
        }
        val anchorIso = filteredByMonth.maxByOrNull { it.date }?.date
            ?: studentRecords.maxByOrNull { it.date }?.date
            ?: if (selectedMonthKey != InstituteConfig.ALL_MONTHS_KEY) "$selectedMonthKey-15" else LocalDate.now().toString()

        val anchorDate = runCatching { LocalDate.parse(anchorIso) }.getOrElse { LocalDate.now() }
        val baseSunday = anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val targetSunday = baseSunday.plusWeeks(weekOffset.toLong())
        val targetSaturday = targetSunday.plusDays(6)

        val recordMap = studentRecords.associateBy { it.date }
        val dayLabels = listOf("S", "M", "T", "W", "TH", "F", "S")
        val days = (0..6).map { offset ->
            val date = targetSunday.plusDays(offset.toLong())
            val iso = date.toString()
            WeeklyDayAttendanceCell(
                dayLabel = dayLabels[offset],
                isSunday = offset == 0,
                isoDate = iso,
                dayOfMonth = date.dayOfMonth.toString(),
                status = recordMap[iso]?.status
            )
        }
        val fmt = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
        val rangeLabel = "${targetSunday.format(fmt)} – ${targetSaturday.format(fmt)} ${targetSaturday.year}"
        return WeeklyAttendanceStrip(
            weekRangeLabel = rangeLabel,
            sundayIso = targetSunday.toString(),
            days = days
        )
    }

    fun computeStudentAttendanceSummary(
        studentId: String,
        month: String,
        records: List<StudentAttendanceRecord>
    ): StudentAttendanceSummary {
        val monthRecords = if (month == InstituteConfig.ALL_MONTHS_KEY) {
            records.filter { it.studentId == studentId }
        } else {
            records.filter { it.studentId == studentId && it.date.startsWith(month) }
        }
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

    fun getBatchName(batches: List<Batch>, batchId: String): String =
        InstituteConfig.aggregateBatchLabel(batchId)
            ?: batches.firstOrNull { it.id == batchId }?.name
            ?: batchId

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

    fun attendanceCompositeKey(rec: StudentAttendanceRecord): String =
        "${rec.batchId.trim().lowercase(Locale.ROOT)}|${rec.date.trim()}|${rec.studentId.trim().lowercase(Locale.ROOT)}"

    fun scoreCompositeKey(sc: WeeklyTestScore): String =
        "${sc.batchId.trim().lowercase(Locale.ROOT)}|${sc.month.trim().lowercase(Locale.ROOT)}|${sc.week}|${sc.subject.trim().lowercase(Locale.ROOT)}|${sc.studentId.trim().lowercase(Locale.ROOT)}"

    fun mergeStudentAttendanceDraft(
        students: List<Student>,
        existingRecords: List<StudentAttendanceRecord>,
        draftStatuses: Map<String, StudentAttendanceStatus?>,
        batchId: String,
        date: String
    ): List<StudentAttendanceRecord> {
        val studentIdsLower = students.map { it.id.trim().lowercase(Locale.ROOT) }.toSet()
        val existingByStudentLower = existingRecords
            .filter {
                it.batchId.equals(batchId, ignoreCase = true) &&
                    it.date == date &&
                    studentIdsLower.contains(it.studentId.trim().lowercase(Locale.ROOT))
            }
            .associateBy { it.studentId.trim().lowercase(Locale.ROOT) }
        val preserved = existingRecords.filterNot {
            it.batchId.equals(batchId, ignoreCase = true) &&
                it.date == date &&
                studentIdsLower.contains(it.studentId.trim().lowercase(Locale.ROOT))
        }
        val nextForBatchDate = students.mapNotNull { st ->
            val status = draftStatuses[st.id] ?: return@mapNotNull null
            val existing = existingByStudentLower[st.id.trim().lowercase(Locale.ROOT)]
            if (existing != null && existing.status == status) {
                existing
            } else {
                StudentAttendanceRecord(
                    id = existing?.id ?: "${batchId}_${date}_${st.id}",
                    studentId = st.id,
                    batchId = batchId,
                    date = date,
                    status = status
                )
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

    fun hasStudentAttendanceChanged(
        previous: StudentAttendanceRecord?,
        next: StudentAttendanceRecord
    ): Boolean {
        if (previous == null) return true
        return previous.status != next.status ||
            !previous.batchId.trim().equals(next.batchId.trim(), ignoreCase = true) ||
            previous.date.trim() != next.date.trim() ||
            !previous.studentId.trim().equals(next.studentId.trim(), ignoreCase = true)
    }

    fun hasWeeklyScoreChanged(
        previous: WeeklyTestScore?,
        next: WeeklyTestScore
    ): Boolean {
        if (previous == null) return true
        if (!previous.studentId.trim().equals(next.studentId.trim(), ignoreCase = true) ||
            !previous.batchId.trim().equals(next.batchId.trim(), ignoreCase = true) ||
            !previous.subject.trim().equals(next.subject.trim(), ignoreCase = true) ||
            !previous.month.trim().equals(next.month.trim(), ignoreCase = true) ||
            previous.week != next.week ||
            previous.testTitle.trim() != next.testTitle.trim() ||
            kotlin.math.abs(roundTo2(previous.maxMarks) - roundTo2(next.maxMarks)) > 1e-6 ||
            previous.isAbsent != next.isAbsent
        ) {
            return true
        }
        if (next.isAbsent) return false
        val prevMarks = previous.marksScored
        val nextMarks = next.marksScored
        if ((prevMarks == null) != (nextMarks == null)) return true
        return prevMarks != null && nextMarks != null &&
            kotlin.math.abs(roundTo2(prevMarks) - roundTo2(nextMarks)) > 1e-6
    }

    fun detectChangedAttendance(
        previousRecords: List<StudentAttendanceRecord>,
        nextRecords: List<StudentAttendanceRecord>
    ): List<StudentAttendanceRecord> {
        val prevById = previousRecords.associateBy { it.id.trim().lowercase(Locale.ROOT) }
        val prevByKey = previousRecords.associateBy { attendanceCompositeKey(it) }
        return nextRecords.filter { rec ->
            val prev = prevById[rec.id.trim().lowercase(Locale.ROOT)] ?: prevByKey[attendanceCompositeKey(rec)]
            hasStudentAttendanceChanged(prev, rec)
        }
    }

    fun detectChangedWeeklyScores(
        previousScores: List<WeeklyTestScore>,
        nextScores: List<WeeklyTestScore>
    ): List<WeeklyTestScore> {
        val prevById = previousScores.associateBy { it.id.trim().lowercase(Locale.ROOT) }
        val prevByKey = previousScores.associateBy { scoreCompositeKey(it) }
        return nextScores.filter { sc ->
            val prev = prevById[sc.id.trim().lowercase(Locale.ROOT)] ?: prevByKey[scoreCompositeKey(sc)]
            hasWeeklyScoreChanged(prev, sc)
        }
    }
}
