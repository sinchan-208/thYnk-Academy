package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.model.AcademicDataState
import com.example.model.AuthSession
import com.example.model.Student
import com.example.ui.components.SelectOption

@Composable
fun DashboardScreen(
    data: AcademicDataState,
    session: AuthSession,
    onOpenUploadSheet: () -> Unit = {},
    onOpenAddStudent: () -> Unit = {},
    onEditStudent: (Student) -> Unit = {},
    onExportFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isParent = session is AuthSession.StudentSession
    val studentSession = session as? AuthSession.StudentSession

    var selectedBatchId by remember(session, data.batches) {
        mutableStateOf(
            studentSession?.batchId ?: data.batches.firstOrNull()?.id ?: "batch-x-cbse-1"
        )
    }
    var selectedSubject by remember { mutableStateOf("ALL") }
    var selectedMonth by remember { mutableStateOf(InstituteConfig.ALL_MONTHS_KEY) }
    var selectedStudentId by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var showWeeklyChart by remember { mutableStateOf(true) }
    var staffExpanded by remember { mutableStateOf(false) }

    val activeBatchId = studentSession?.batchId ?: selectedBatchId
    val activeBatchName = AcademicCalculations.getBatchName(data.batches, activeBatchId)

    val subjectOptions = remember(isParent) {
        listOf(SelectOption("ALL", if (isParent) "All Tests (Full Schedule)" else "All Weekly Tests")) +
            InstituteConfig.DEFAULT_SUBJECTS.map { SelectOption(it, it) }
    }
    val monthOptions = remember {
        listOf(SelectOption(InstituteConfig.ALL_MONTHS_KEY, "All Months (Cumulative)")) +
            InstituteConfig.AVAILABLE_MONTHS.map { SelectOption(it.key, it.label) }
    }

    if (isParent && studentSession != null) {
        val loggedInStudent = remember(data.students, studentSession.studentId) {
            data.students.firstOrNull { it.id.equals(studentSession.studentId, ignoreCase = true) }
        }
        if (loggedInStudent != null) {
            ParentDashboardContent(
                data = data,
                loggedInStudent = loggedInStudent,
                activeBatchId = activeBatchId,
                activeBatchName = activeBatchName,
                selectedSubject = selectedSubject,
                onSelectSubject = { selectedSubject = it },
                selectedMonth = selectedMonth,
                onSelectMonth = { selectedMonth = it },
                subjectOptions = subjectOptions,
                monthOptions = monthOptions,
                showWeeklyChart = showWeeklyChart,
                onToggleChart = { showWeeklyChart = it },
                onExportFeedback = onExportFeedback,
                modifier = modifier
            )
            return
        }
    }

    TeacherDashboardContent(
        data = data,
        activeBatchId = activeBatchId,
        onSelectBatch = { nextBatch ->
            selectedBatchId = nextBatch
            selectedStudentId = "ALL"
        },
        selectedSubject = selectedSubject,
        onSelectSubject = { selectedSubject = it },
        selectedMonth = selectedMonth,
        onSelectMonth = { selectedMonth = it },
        selectedStudentId = selectedStudentId,
        onSelectStudent = { selectedStudentId = it },
        searchQuery = searchQuery,
        onSearchQueryChange = { searchQuery = it },
        showWeeklyChart = showWeeklyChart,
        onToggleChart = { showWeeklyChart = it },
        staffExpanded = staffExpanded,
        onToggleStaffExpanded = { staffExpanded = !staffExpanded },
        subjectOptions = subjectOptions,
        monthOptions = monthOptions,
        onOpenUploadSheet = onOpenUploadSheet,
        onOpenAddStudent = onOpenAddStudent,
        onEditStudent = onEditStudent,
        onExportFeedback = onExportFeedback,
        modifier = modifier
    )
}
