package com.example.config

import java.util.Locale

object InstituteConfig {
    const val INSTITUTE_NAME = "LIFE COACHING CENTRE"
    const val INSTITUTE_SHORT_NAME = "LIFE COACHING CENTRE"
    const val INSTITUTE_SUBTITLE = "Academic Coaching & Analytics Portal"
    const val TEACHER_ACCESS_PASSWORD = "THYNK67890"
    const val DEFAULT_PARENT_PASSWORD = "THYNK12345"
    const val DATA_SCHEMA_VERSION = 13
    val LEGACY_DEMO_MATERIAL_IDS = (1..12).map { "MAT-" + it.toString().padStart(3, '0') }.toSet()
    const val DEFAULT_ACADEMY_ID = "thynk_academy"
    const val ALL_MONTHS_KEY = "ALL"

    // Aggregate Whole-Syllabus Teacher Analytics Batch Slots
    const val WHOLE_X_CBSE_ID = "whole-x-cbse"
    const val WHOLE_X_ICSE_ID = "whole-x-icse"
    const val WHOLE_IX_CBSE_ID = "whole-ix-cbse"

    data class AggregateBatchSlot(
        val id: String,
        val label: String,
        val shortLabel: String
    )

    val WHOLE_SYLLABUS_SLOTS = listOf(
        AggregateBatchSlot(WHOLE_X_CBSE_ID, "Whole X CBSE (All Batches)", "Whole X CBSE"),
        AggregateBatchSlot(WHOLE_X_ICSE_ID, "Whole X ICSE (All Batches)", "Whole X ICSE"),
        AggregateBatchSlot(WHOLE_IX_CBSE_ID, "Whole IX CBSE (All Students)", "Whole IX CBSE")
    )

    fun isAggregateBatchFilter(batchId: String): Boolean =
        WHOLE_SYLLABUS_SLOTS.any { it.id == batchId }

    fun aggregateBatchLabel(batchId: String): String? =
        WHOLE_SYLLABUS_SLOTS.firstOrNull { it.id == batchId }?.label

    fun matchesBatchFilter(itemBatchId: String, filterBatchId: String): Boolean {
        val normItem = itemBatchId.lowercase(Locale.ROOT)
        return when (filterBatchId) {
            WHOLE_X_CBSE_ID -> normItem.contains("x-cbse") && !normItem.contains("ix-cbse")
            WHOLE_X_ICSE_ID -> normItem.contains("x-icse")
            WHOLE_IX_CBSE_ID -> normItem.contains("ix-cbse")
            else -> itemBatchId == filterBatchId
        }
    }

    val CLASS_NAMES = listOf(
        "Class 10 CBSE",
        "Class 10 ICSE",
        "Class 9 CBSE"
    )

    val DEFAULT_SUBJECTS = listOf(
        "Mathematics",
        "Physics",
        "Chemistry",
        "Biology"
    )

    val WEEKS = listOf(1, 2, 3, 4)

    /**
     * Default weekly subject rotation (Week 1..4) for IX CBSE and X ICSE.
     */
    val WEEKLY_SUBJECT_SCHEDULE: Map<Int, String> = mapOf(
        1 to "Mathematics",
        2 to "Chemistry",
        3 to "Physics",
        4 to "Biology"
    )

    /**
     * X CBSE batches follow M -> P -> C -> B order, whereas IX CBSE & X ICSE follow M -> C -> P -> B.
     */
    fun weeklySubjectSchedule(batchIdOrClassName: String): Map<Int, String> {
        val norm = batchIdOrClassName.lowercase(Locale.ROOT)
        val isTenCbse = !norm.contains("ix") && !norm.contains("9") &&
            (norm.contains("10 cbse") || norm.contains("x cbse") || norm.contains("x-cbse"))
        return if (isTenCbse) {
            mapOf(
                1 to "Mathematics",
                2 to "Physics",
                3 to "Chemistry",
                4 to "Biology"
            )
        } else {
            WEEKLY_SUBJECT_SCHEDULE
        }
    }

    data class MonthOption(val key: String, val label: String, val shortCode: String)

    val AVAILABLE_MONTHS = listOf(
        MonthOption(key = "2026-06", label = "Month 01 (Jun 2026)", shortCode = "M01"),
        MonthOption(key = "2026-07", label = "Month 02 (Jul 2026)", shortCode = "M02"),
        MonthOption(key = "2026-08", label = "Month 03 (Aug 2026)", shortCode = "M03"),
        MonthOption(key = "2026-09", label = "Month 04 (Sep 2026)", shortCode = "M04"),
        MonthOption(key = "2026-10", label = "Month 05 (Oct 2026)", shortCode = "M05"),
        MonthOption(key = "2026-11", label = "Month 06 (Nov 2026)", shortCode = "M06"),
        MonthOption(key = "2026-12", label = "Month 07 (Dec 2026)", shortCode = "M07")
    )

    fun monthLabel(monthKey: String): String {
        if (monthKey == ALL_MONTHS_KEY) return "All Months (Cumulative)"
        return AVAILABLE_MONTHS.firstOrNull { it.key == monthKey }?.label ?: monthKey
    }

    fun normalizeMonthKey(raw: String): String {
        val trimmed = raw.trim().uppercase(Locale.ROOT)
        if (Regex("^\\d{4}-\\d{2}$").matches(trimmed)) return trimmed
        val match = Regex("(?:MONTH\\s*-?\\s*0?|M)(\\d{1,2})").find(trimmed)
        if (match != null) {
            val idx = match.groupValues[1].toIntOrNull()
            if (idx != null && idx in 1..AVAILABLE_MONTHS.size) {
                return AVAILABLE_MONTHS[idx - 1].key
            }
        }
        return AVAILABLE_MONTHS.firstOrNull {
            it.label.uppercase(Locale.ROOT).contains(trimmed)
        }?.key ?: "2026-12"
    }

    fun monthKeyFromDate(isoDate: String): String {
        val candidate = isoDate.trim().take(7)
        return if (Regex("^\\d{4}-\\d{2}$").matches(candidate)) candidate else "2026-12"
    }
}
