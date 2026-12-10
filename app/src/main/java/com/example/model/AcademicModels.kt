package com.example.model

enum class UserRole {
    PUBLISHER,
    STUDENT
}

sealed class AuthSession {
    data class Publisher(
        val displayName: String = "Academic Publisher"
    ) : AuthSession()

    data class StudentSession(
        val studentId: String,
        val batchId: String,
        val className: String,
        val displayName: String
    ) : AuthSession()
}

enum class TabKey(val label: String, val shortLabel: String) {
    DASHBOARD("Dashboard", "Dashboard"),
    NOTES("Notes & Worksheets", "Notes"),
    MARKS_ATTENDANCE("Marks & Attendance", "Marks & Att."),
    REGISTRATIONS("Registrations", "Admissions")
}

data class Batch(
    val id: String,
    val name: String,
    val className: String,
    val batchCode: String,
    val subjects: List<String>
)

data class Student(
    val id: String, // Unique Student User ID used for login (e.g. STU-101)
    val name: String,
    val batchId: String,
    val password: String, // 10-digit student login password
    val parentName: String,
    val phone: String,
    val joinedDate: String
)

data class StaffMember(
    val id: String,
    val name: String,
    val roleTitle: String,
    val department: String
)

enum class StudentAttendanceStatus(val label: String) {
    PRESENT("Present"),
    ABSENT("Absent"),
    LATE("Late");

    companion object {
        fun fromLabel(label: String): StudentAttendanceStatus? =
            entries.firstOrNull { it.label == label }
    }
}

enum class StaffAttendanceStatus(val label: String, val shortLabel: String) {
    PRESENT("Present", "Present"),
    ABSENT("Absent", "Absent"),
    HALF_DAY("Half-Day / Leave", "Half-Day");

    companion object {
        fun fromLabel(label: String): StaffAttendanceStatus? =
            entries.firstOrNull { it.label == label }
    }
}

data class StudentAttendanceRecord(
    val id: String, // "${batchId}_${date}_${studentId}"
    val studentId: String,
    val batchId: String,
    val date: String, // YYYY-MM-DD
    val status: StudentAttendanceStatus
)

data class StaffAttendanceRecord(
    val id: String, // "${date}_${staffId}"
    val staffId: String,
    val date: String, // YYYY-MM-DD
    val status: StaffAttendanceStatus,
    val remarks: String = ""
)

data class WeeklyTestScore(
    val id: String, // "${batchId}_${month}_${week}_${studentId}"
    val studentId: String,
    val batchId: String,
    val subject: String,
    val month: String, // YYYY-MM e.g. '2026-12'
    val week: Int, // 1..4
    val testTitle: String,
    val maxMarks: Double,
    val marksScored: Double?, // null when isAbsent is true
    val isAbsent: Boolean,
    val updatedAt: String
)

enum class MaterialFileType(val label: String) {
    PDF("PDF"),
    DOC("Doc"),
    WORKSHEET("Worksheet");

    companion object {
        fun fromLabel(label: String): MaterialFileType =
            entries.firstOrNull { it.label == label } ?: PDF
    }
}

data class StudyMaterial(
    val id: String,
    val title: String,
    val className: String,
    val subject: String,
    val week: Int,
    val fileType: MaterialFileType,
    val uploadDate: String, // YYYY-MM-DD
    val summary: String,
    val contentBody: String,
    val externalLink: String? = null,
    val attachmentName: String? = null,
    val attachmentUri: String? = null,
    val uploadedBy: String
)

enum class InquiryStatus(val label: String) {
    NEW_INQUIRY("New Inquiry"),
    DEMO_SCHEDULED("Demo Class Scheduled"),
    FEE_PENDING("Fee Pending"),
    CONFIRMED("Confirmed");

    companion object {
        fun fromLabel(label: String): InquiryStatus =
            entries.firstOrNull { it.label == label } ?: NEW_INQUIRY
    }
}

data class RegistrationInquiry(
    val id: String,
    val fullName: String,
    val parentName: String,
    val phone: String,
    val currentGrade: String,
    val targetBatchId: String,
    val subjectsInterested: List<String>,
    val expectedJoiningDate: String, // YYYY-MM-DD
    val status: InquiryStatus,
    val remarks: String,
    val enrolledStudentId: String? = null,
    val createdAt: String
)

data class AcademicDataState(
    val version: Int = 4,
    val batches: List<Batch>,
    val students: List<Student>,
    val staff: List<StaffMember>,
    val studentAttendance: List<StudentAttendanceRecord>,
    val staffAttendance: List<StaffAttendanceRecord>,
    val weeklyScores: List<WeeklyTestScore>,
    val materials: List<StudyMaterial>,
    val registrations: List<RegistrationInquiry>
)
