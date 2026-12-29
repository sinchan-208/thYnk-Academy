package com.example

import com.example.domain.AcademicCalculations
import com.example.model.AcademicDataState
import com.example.model.AcademyNotification
import com.example.model.InquiryStatus
import com.example.model.NotificationType
import com.example.model.RegistrationInquiry
import com.example.model.Student
import com.example.model.StudentAttendanceRecord
import com.example.model.StudentAttendanceStatus
import com.example.model.WeeklyTestScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicMigrationTest {

    @Test
    fun migratesLegacyStudentPrefixesAndLeavesCurrentUntouched() {
        assertTrue(AcademicCalculations.isLegacyStudentId("26CBSEAADYA"))
        assertTrue(AcademicCalculations.isLegacyStudentId("26ICSEAAPTI"))
        assertFalse(AcademicCalculations.isLegacyStudentId("26XCBSEAADYA"))
        assertFalse(AcademicCalculations.isLegacyStudentId("26XICSEAAPTI"))
        assertFalse(AcademicCalculations.isLegacyStudentId("26IXCBSEAARUSH"))

        assertEquals("26XCBSEAADYA", AcademicCalculations.migrateLegacyStudentId("26CBSEAADYA"))
        assertEquals("26XICSEAAPTI", AcademicCalculations.migrateLegacyStudentId("26ICSEAAPTI"))
        assertEquals("26XCBSEAADYA", AcademicCalculations.migrateLegacyStudentId("26XCBSEAADYA"))
        assertEquals("26XICSEAAPTI", AcademicCalculations.migrateLegacyStudentId("26XICSEAAPTI"))
        assertEquals("26IXCBSEAARUSH", AcademicCalculations.migrateLegacyStudentId("26IXCBSEAARUSH"))
    }

    @Test
    fun migratesRecordIdsAndScopeKeys() {
        assertEquals(
            "batch-x-cbse-1_2026-12_1_26XCBSEAADYA",
            AcademicCalculations.migrateLegacyRecordId("batch-x-cbse-1_2026-12_1_26CBSEAADYA")
        )
        assertEquals(
            "batch-x-cbse-1_2026-06_1_26XCBSE.ANANYASRAMAN",
            AcademicCalculations.migrateLegacyRecordId("batch-x-cbse-1_2026-06_1_26CBSE.ananyasraman")
        )
        assertEquals(
            "batch-x-cbse-1_2026-06_1_26XCBSE_AADYA",
            AcademicCalculations.migrateLegacyRecordId("batch-x-cbse-1_2026-06_1_26CBSE_AADYA", "26CBSE_AADYA", "26XCBSE_AADYA")
        )
        assertEquals(
            "batch-x-icse-1_2026-12-10_26XICSEAAPTI",
            AcademicCalculations.migrateLegacyRecordId("batch-x-icse-1_2026-12-10_26ICSEAAPTI")
        )
        assertEquals(
            "NTF-MRK-batch-x-cbse-1_2026-12_1_26XCBSEAADYA-1765000000000-0",
            AcademicCalculations.migrateLegacyRecordId("NTF-MRK-batch-x-cbse-1_2026-12_1_26CBSEAADYA-1765000000000-0")
        )
        assertTrue(AcademicCalculations.containsLegacyStudentPrefix("batch-x-cbse-1_2026-06_1_26CBSE.ananyasraman"))
        assertFalse(AcademicCalculations.containsLegacyStudentPrefix("batch-x-cbse-1_2026-06_1_26XCBSE.ananyasraman"))
        assertFalse(AcademicCalculations.containsLegacyStudentPrefix("batch-ix-cbse-1_2026-06_1_26IXCBSEAARUSH"))
        assertEquals(
            "student:26XCBSEAADYA",
            AcademicCalculations.migrateLegacyScopeKey("student:26CBSEAADYA")
        )
        assertEquals(
            "student:26XICSEAAPTI",
            AcademicCalculations.migrateLegacyScopeKey("student:26ICSEAAPTI")
        )
        assertEquals(
            "student:26IXCBSEAARUSH",
            AcademicCalculations.migrateLegacyScopeKey("student:26IXCBSEAARUSH")
        )
    }

    @Test
    fun migrateLegacyAcademicDataMovesAllLinkedRecordsAndMergesDuplicates() {
        val state = AcademicDataState(
            batches = emptyList(),
            students = listOf(
                Student(
                    id = "26CBSEAADYA",
                    name = "Aadya Shetty",
                    batchId = "batch-x-cbse-1",
                    password = "CUSTOMPWD1",
                    parentName = "Mrs. Shetty",
                    phone = "9876543210",
                    joinedDate = "2026-06-01",
                    schoolName = "DPS"
                ),
                Student(
                    id = "26XCBSEAADYA",
                    name = "Aadya Shetty",
                    batchId = "batch-x-cbse-1",
                    password = "THYNK12345",
                    parentName = "",
                    phone = "",
                    joinedDate = "2026-06-01",
                    schoolName = ""
                ),
                Student(
                    id = "26ICSEAAPTI",
                    name = "Aapti Bandodekar",
                    batchId = "batch-x-icse-1",
                    password = "ICSEPWD123",
                    parentName = "Mr. Bandodekar",
                    phone = "9123456789",
                    joinedDate = "2026-06-01",
                    schoolName = "St. Pauls"
                )
            ),
            staff = emptyList(),
            studentAttendance = listOf(
                StudentAttendanceRecord(
                    id = "batch-x-cbse-1_2026-12-01_26CBSEAADYA",
                    studentId = "26CBSEAADYA",
                    batchId = "batch-x-cbse-1",
                    date = "2026-12-01",
                    status = StudentAttendanceStatus.PRESENT
                ),
                StudentAttendanceRecord(
                    id = "batch-x-icse-1_2026-12-01_26ICSEAAPTI",
                    studentId = "26ICSEAAPTI",
                    batchId = "batch-x-icse-1",
                    date = "2026-12-01",
                    status = StudentAttendanceStatus.LATE
                )
            ),
            staffAttendance = emptyList(),
            weeklyScores = listOf(
                WeeklyTestScore(
                    id = "batch-x-cbse-1_2026-12_1_26CBSEAADYA",
                    studentId = "26CBSEAADYA",
                    batchId = "batch-x-cbse-1",
                    subject = "Mathematics",
                    month = "2026-12",
                    week = 1,
                    testTitle = "Algebra",
                    maxMarks = 20.0,
                    marksScored = 19.0,
                    isAbsent = false,
                    updatedAt = "2026-12-05T18:00:00Z"
                ),
                WeeklyTestScore(
                    id = "batch-x-cbse-1_2026-12_1_26XCBSEAADYA",
                    studentId = "26XCBSEAADYA",
                    batchId = "batch-x-cbse-1",
                    subject = "Mathematics",
                    month = "2026-12",
                    week = 1,
                    testTitle = "Algebra",
                    maxMarks = 20.0,
                    marksScored = null,
                    isAbsent = true,
                    updatedAt = "2026-12-05T12:00:00Z"
                ),
                WeeklyTestScore(
                    id = "batch-x-icse-1_2026-12_2_26ICSEAAPTI",
                    studentId = "26ICSEAAPTI",
                    batchId = "batch-x-icse-1",
                    subject = "Physics",
                    month = "2026-12",
                    week = 2,
                    testTitle = "Light",
                    maxMarks = 20.0,
                    marksScored = 18.0,
                    isAbsent = false,
                    updatedAt = "2026-12-12T18:00:00Z"
                )
            ),
            materials = emptyList(),
            registrations = listOf(
                RegistrationInquiry(
                    id = "INQ-1",
                    fullName = "Aadya Shetty",
                    parentName = "Mrs. Shetty",
                    phone = "9876543210",
                    currentGrade = "10th CBSE",
                    targetBatchId = "BATCH - 01",
                    subjectsInterested = listOf("Mathematics"),
                    expectedJoiningDate = "2026-06-01",
                    status = InquiryStatus.ADMISSION,
                    remarks = "",
                    enrolledStudentId = "26CBSEAADYA",
                    createdAt = "2026-05-25"
                )
            ),
            notifications = listOf(
                AcademyNotification(
                    id = "N-1",
                    type = NotificationType.MARKS,
                    scopeKey = "student:26CBSEAADYA",
                    title = "Marks Updated",
                    message = "Algebra marks posted",
                    targetStudentId = "26CBSEAADYA",
                    createdAtMs = 1764957600000L,
                    createdDateLabel = "2026-12-05 18:00"
                )
            )
        )

        val (migrated, movedCount) = AcademicCalculations.migrateLegacyAcademicData(state)
        assertTrue(movedCount > 0)

        // All student IDs use new prefixes with zero legacy IDs remaining
        assertEquals(2, migrated.students.size)
        assertTrue(migrated.students.none { AcademicCalculations.isLegacyStudentId(it.id) })

        val aadya = migrated.students.first { it.id == "26XCBSEAADYA" }
        assertEquals("Mrs. Shetty", aadya.parentName)
        assertEquals("9876543210", aadya.phone)
        assertEquals("DPS", aadya.schoolName)
        assertEquals("CUSTOMPWD1", aadya.password)

        val aapti = migrated.students.first { it.id == "26XICSEAAPTI" }
        assertEquals("ICSEPWD123", aapti.password)

        // Duplicate score keeps non-absent 19/20 over absent null/20
        val aadyaScore = migrated.weeklyScores.first { it.studentId == "26XCBSEAADYA" }
        assertEquals(19.0, aadyaScore.marksScored ?: 0.0, 0.001)
        assertFalse(aadyaScore.isAbsent)
        assertTrue(migrated.weeklyScores.all { !AcademicCalculations.isLegacyStudentId(it.studentId) })

        // Attendance, registrations, and notifications migrated cleanly
        assertEquals(2, migrated.studentAttendance.size)
        assertTrue(migrated.studentAttendance.any { it.studentId == "26XCBSEAADYA" && it.status == StudentAttendanceStatus.PRESENT })
        assertTrue(migrated.studentAttendance.any { it.studentId == "26XICSEAAPTI" && it.status == StudentAttendanceStatus.LATE })
        assertEquals("26XCBSEAADYA", migrated.registrations.first().enrolledStudentId)
        assertEquals("26XCBSEAADYA", migrated.notifications.first().targetStudentId)
        assertEquals("student:26XCBSEAADYA", migrated.notifications.first().scopeKey)
    }
}
