package com.example.config

object InstituteConfig {
    const val INSTITUTE_NAME = "thYnk. Academy"
    const val INSTITUTE_SHORT_NAME = "thYnk.Academy"
    const val INSTITUTE_SUBTITLE = "beyond rote"
    const val DEMO_TEACHER_PASSWORD = "THYNK2026A"

    val CLASS_NAMES = listOf(
        "Class 10 CBSE",
        "Class 10 ICSE",
        "Class 9 CBSE"
    )

    val DEFAULT_SUBJECTS = listOf(
        "Mathematics",
        "Chemistry",
        "Physics",
        "Biology"
    )

    val WEEKS = listOf(1, 2, 3, 4)

    /**
     * 1 test per week (4 tests per month):
     * Week 1: Mathematics, Week 2: Chemistry, Week 3: Physics, Week 4: Biology
     */
    val WEEKLY_SUBJECT_SCHEDULE: Map<Int, String> = mapOf(
        1 to "Mathematics",
        2 to "Chemistry",
        3 to "Physics",
        4 to "Biology"
    )

    data class MonthOption(val key: String, val label: String)

    val AVAILABLE_MONTHS = listOf(
        MonthOption(key = "2026-11", label = "November 2026"),
        MonthOption(key = "2026-12", label = "December 2026")
    )
}
