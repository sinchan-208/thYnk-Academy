package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.domain.WeeklyChartPoint
import com.example.export.AcademicExportRow
import com.example.export.ReportExporter
import com.example.model.AcademicDataState
import com.example.model.AuthSession
import com.example.model.StaffAttendanceStatus
import com.example.model.StudentAttendanceStatus
import com.example.ui.components.CreamDropdownSelector
import com.example.ui.components.ExportBarButtons
import com.example.ui.components.PerformanceBarChart
import com.example.ui.components.PerformanceLineChart
import com.example.ui.components.SelectOption
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@Composable
fun DashboardScreen(
    data: AcademicDataState,
    session: AuthSession,
    onExportFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isStudent = session is AuthSession.StudentSession
    val studentSession = session as? AuthSession.StudentSession

    var selectedBatchId by remember(session, data.batches) {
        mutableStateOf(
            studentSession?.batchId ?: data.batches.firstOrNull()?.id ?: "batch-10-cbse-a"
        )
    }
    var selectedSubject by remember { mutableStateOf("ALL") }
    var selectedMonth by remember { mutableStateOf(InstituteConfig.AVAILABLE_MONTHS.last().key) }
    var selectedStudentId by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var showWeeklyChart by remember { mutableStateOf(true) }
    var staffExpanded by remember { mutableStateOf(false) }

    val monthLabel = InstituteConfig.AVAILABLE_MONTHS.firstOrNull { it.key == selectedMonth }?.label ?: selectedMonth
    val activeBatchId = studentSession?.batchId ?: selectedBatchId
    val activeBatchName = AcademicCalculations.getBatchName(data.batches, activeBatchId)

    val subjectOptions = remember {
        listOf(SelectOption("ALL", if (isStudent) "All 4 Weekly Tests (Monthly Schedule)" else "All 4 Weekly Tests")) +
            InstituteConfig.DEFAULT_SUBJECTS.map { SelectOption(it, it) }
    }
    val monthOptions = remember {
        InstituteConfig.AVAILABLE_MONTHS.map { SelectOption(it.key, it.label) }
    }

    // ==================== STUDENT DASHBOARD VIEW ====================
    if (isStudent && studentSession != null) {
        val loggedInStudent = remember(data.students, studentSession.studentId) {
            data.students.firstOrNull { it.id == studentSession.studentId }
        }

        if (loggedInStudent != null) {
            val studentMonthlyPerf = remember(loggedInStudent, selectedSubject, selectedMonth, data.weeklyScores) {
                AcademicCalculations.computeStudentMonthlyPerformance(
                    loggedInStudent, selectedSubject, selectedMonth, data.weeklyScores
                )
            }
            val studentFullMonthPerf = remember(loggedInStudent, selectedMonth, data.weeklyScores) {
                AcademicCalculations.computeStudentMonthlyPerformance(
                    loggedInStudent, "ALL", selectedMonth, data.weeklyScores
                )
            }
            val studentPersonalAttendance = remember(loggedInStudent, selectedMonth, data.studentAttendance) {
                AcademicCalculations.computeStudentAttendanceSummary(
                    loggedInStudent.id, selectedMonth, data.studentAttendance
                )
            }
            val studentDailyLog = remember(loggedInStudent, selectedMonth, data.studentAttendance) {
                data.studentAttendance
                    .filter { it.studentId == loggedInStudent.id && it.date.startsWith(selectedMonth) }
                    .sortedByDescending { it.date }
            }
            val weeklyChartData = remember(studentMonthlyPerf, selectedSubject) {
                val isAll = selectedSubject == "ALL"
                studentMonthlyPerf.weeks
                    .filter { isAll || it.hasRecord }
                    .map { w ->
                        WeeklyChartPoint(
                            label = if (isAll) "W${w.week} (${w.subject.take(4)})" else "Week ${w.week}",
                            subject = w.subject,
                            avgPercentage = if (w.hasRecord && w.maxMarks > 0) {
                                AcademicCalculations.roundTo2((w.marksScored / w.maxMarks) * 100.0)
                            } else 0.0,
                            avgMarks = w.marksScored,
                            maxMarks = w.maxMarks
                        )
                    }
            }
            val monthlyChartData = remember(data.students, activeBatchId, selectedSubject, data.weeklyScores, loggedInStudent) {
                AcademicCalculations.computeMonthlyComparisonSeries(
                    students = data.students,
                    batchId = activeBatchId,
                    subject = selectedSubject,
                    months = InstituteConfig.AVAILABLE_MONTHS,
                    allScores = data.weeklyScores,
                    singleStudentId = loggedInStudent.id
                )
            }

            val isAllSubjects = selectedSubject == "ALL"
            val scheduleHeading = if (isAllSubjects) "4 Weekly Tests (Math, Chem, Phys, Bio)" else selectedSubject

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = modifier
                    .fillMaxSize()
                    .testTag("student_dashboard")
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column {
                            Text(
                                text = loggedInStudent.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = BrandColors.InkPrimary
                            )
                            Text(
                                text = activeBatchName,
                                fontSize = 14.sp,
                                color = BrandColors.InkSecondary
                            )
                        }
                        Button(
                            onClick = {
                                val file = ReportExporter.exportStudentReportCardPDF(
                                    context = context,
                                    student = loggedInStudent,
                                    batchName = activeBatchName,
                                    monthLabel = monthLabel,
                                    performance = studentFullMonthPerf,
                                    attendance = studentPersonalAttendance
                                )
                                onExportFeedback("Exported $file")
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.Crimson,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("download_report_card_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Download Report Card (PDF)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Filters
                item {
                    Surface(
                        color = BrandColors.CardCream,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            CreamDropdownSelector(
                                label = "Schedule / Subject",
                                selectedValue = selectedSubject,
                                options = subjectOptions,
                                onSelect = { selectedSubject = it },
                                modifier = Modifier.weight(1f),
                                testTag = "stu_subject_filter"
                            )
                            CreamDropdownSelector(
                                label = "Month",
                                selectedValue = selectedMonth,
                                options = monthOptions,
                                onSelect = { selectedMonth = it },
                                modifier = Modifier.weight(1f),
                                testTag = "stu_month_filter"
                            )
                        }
                    }
                }

                // 4 KPI Cards (2x2)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard(
                                label = if (isAllSubjects) "Monthly Total (4 Tests)" else "$selectedSubject Score",
                                value = "${AcademicCalculations.formatMarkNumber(studentMonthlyPerf.monthlyTotalScored)}/${AcademicCalculations.formatMarkNumber(studentMonthlyPerf.monthlyTotalMax)}",
                                valueColor = BrandColors.InkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                label = if (isAllSubjects) "4-Test Average" else "Test Average",
                                value = "${AcademicCalculations.formatMarkNumber(studentMonthlyPerf.monthlyAverageMarks)} marks",
                                valueColor = BrandColors.InkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard(
                                label = "Monthly Percentage",
                                value = String.format(Locale.US, "%.2f%%", studentMonthlyPerf.monthlyPercentage),
                                valueColor = BrandColors.CrimsonDark,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                label = "Attendance ($monthLabel)",
                                value = String.format(Locale.US, "%.1f%%", studentPersonalAttendance.attendancePercentage),
                                subtitle = "${studentPersonalAttendance.daysPresent + studentPersonalAttendance.daysLate}/${studentPersonalAttendance.totalWorkingDays} days",
                                valueColor = BrandColors.EmeraldDark,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Weekly Breakdown
                item {
                    Surface(
                        color = BrandColors.CardCream,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Weekly Test Marks · $scheduleHeading",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BrandColors.InkPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = monthLabel,
                                    fontSize = 12.sp,
                                    color = BrandColors.InkSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = BrandColors.OutlineSubtle)
                            Spacer(modifier = Modifier.height(12.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                studentMonthlyPerf.weeks.chunked(2).forEach { pair ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        pair.forEach { w ->
                                            Surface(
                                                color = BrandColors.InputCream,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, BrandColors.OutlineSubtle),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = "Week ${w.week}",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = BrandColors.InkPrimary
                                                        )
                                                        Text(
                                                            text = if (w.hasRecord) "Max ${AcademicCalculations.formatMarkNumber(w.maxMarks)}" else "—",
                                                            fontFamily = JetBrainsMonoFamily,
                                                            fontSize = 11.sp,
                                                            color = BrandColors.InkSecondary
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = w.subject,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = BrandColors.CrimsonDark
                                                    )
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = if (w.isAbsent) "Absent" else w.displayText,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontSize = 18.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = when {
                                                            w.isAbsent -> BrandColors.CrimsonDark
                                                            w.hasRecord -> BrandColors.InkPrimary
                                                            else -> BrandColors.InkMuted
                                                        }
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = w.testTitle,
                                                        fontSize = 11.sp,
                                                        color = BrandColors.InkSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Chart
                item {
                    ChartCard(
                        subtitle = if (showWeeklyChart) {
                            "${if (isAllSubjects) "4 Weekly Tests" else selectedSubject} percentage ($monthLabel)"
                        } else {
                            "${if (isAllSubjects) "Monthly Overall" else selectedSubject} month-to-month percentage"
                        },
                        showWeeklyChart = showWeeklyChart,
                        onToggleChart = { showWeeklyChart = it },
                        weeklyLabel = "Weekly",
                        monthlyLabel = "Monthly History",
                        weeklyData = weeklyChartData,
                        monthlyData = monthlyChartData
                    )
                }

                // Daily Attendance Log
                item {
                    Surface(
                        color = BrandColors.CardCream,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Daily Attendance Record",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandColors.InkPrimary
                            )
                            Text(
                                text = "Present: ${studentPersonalAttendance.daysPresent} · Late: ${studentPersonalAttendance.daysLate} · Absent: ${studentPersonalAttendance.daysAbsent}",
                                fontSize = 12.sp,
                                color = BrandColors.InkSecondary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            if (studentDailyLog.isEmpty()) {
                                Text(
                                    text = "No attendance entries recorded for $monthLabel.",
                                    fontSize = 13.sp,
                                    color = BrandColors.InkSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 20.dp)
                                )
                            } else {
                                studentDailyLog.forEachIndexed { idx, rec ->
                                    if (idx > 0) HorizontalDivider(color = BrandColors.OutlineSubtle)
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = rec.date,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 13.sp,
                                            color = BrandColors.InkPrimary
                                        )
                                        Text(
                                            text = rec.status.label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when (rec.status) {
                                                StudentAttendanceStatus.PRESENT -> BrandColors.EmeraldDark
                                                StudentAttendanceStatus.LATE -> BrandColors.AmberDark
                                                StudentAttendanceStatus.ABSENT -> BrandColors.CrimsonDark
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            return
        }
    }

    // ==================== PUBLISHER DASHBOARD VIEW ====================
    val batchStudents = remember(data.students, activeBatchId) {
        data.students.filter { it.batchId == activeBatchId }
    }
    val batchSummary = remember(data.students, activeBatchId, selectedSubject, selectedMonth, data.weeklyScores) {
        AcademicCalculations.computeBatchSubjectSummary(
            data.students, activeBatchId, selectedSubject, selectedMonth, data.weeklyScores
        )
    }
    val filteredRows = remember(batchSummary, selectedStudentId, searchQuery, selectedMonth, data.studentAttendance) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        batchSummary.performances
            .filter { perf ->
                (selectedStudentId == "ALL" || perf.studentId == selectedStudentId) &&
                    (q.isEmpty() ||
                        perf.studentName.lowercase(Locale.ROOT).contains(q) ||
                        perf.studentId.lowercase(Locale.ROOT).contains(q))
            }
            .map { perf ->
                AcademicExportRow(
                    performance = perf,
                    attendance = AcademicCalculations.computeStudentAttendanceSummary(
                        perf.studentId, selectedMonth, data.studentAttendance
                    )
                )
            }
    }
    val weeklyChartData = remember(data.students, selectedStudentId, activeBatchId, selectedSubject, selectedMonth, data.weeklyScores) {
        val target = if (selectedStudentId != "ALL") {
            data.students.filter { it.id == selectedStudentId }
        } else {
            data.students
        }
        AcademicCalculations.computeWeeklyChartSeries(
            target, activeBatchId, selectedSubject, selectedMonth, data.weeklyScores
        )
    }
    val monthlyChartData = remember(data.students, activeBatchId, selectedSubject, data.weeklyScores, selectedStudentId) {
        AcademicCalculations.computeMonthlyComparisonSeries(
            students = data.students,
            batchId = activeBatchId,
            subject = selectedSubject,
            months = InstituteConfig.AVAILABLE_MONTHS,
            allScores = data.weeklyScores,
            singleStudentId = if (selectedStudentId != "ALL") selectedStudentId else null
        )
    }
    val latestStaffDate = remember(data.staffAttendance) {
        data.staffAttendance.map { it.date }.distinct().sorted().lastOrNull() ?: "2026-12-09"
    }
    val staffSummary = remember(data.staff, latestStaffDate, data.staffAttendance) {
        AcademicCalculations.computeStaffAttendanceSummary(data.staff, latestStaffDate, data.staffAttendance)
    }

    val batchOptions = remember(data.batches) {
        data.batches.map { SelectOption(it.id, it.name) }
    }
    val studentOptions = remember(batchStudents) {
        listOf(SelectOption("ALL", "All Students")) + batchStudents.map { SelectOption(it.id, it.name) }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("publisher_dashboard")
    ) {
        // Header + Export Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = "Academic & Attendance Dashboard",
                        style = MaterialTheme.typography.headlineMedium,
                        color = BrandColors.InkPrimary
                    )
                    Text(
                        text = "Read-only analytics across weekly tests, monthly percentages, and attendance",
                        fontSize = 13.5.sp,
                        color = BrandColors.InkSecondary
                    )
                }
                ExportBarButtons(
                    enabled = filteredRows.isNotEmpty(),
                    compact = false,
                    onExportPdf = {
                        val file = ReportExporter.exportAcademicReportPDF(
                            context, filteredRows, activeBatchName, selectedSubject, monthLabel
                        )
                        onExportFeedback("Exported $file")
                    },
                    onExportExcel = {
                        val file = ReportExporter.exportAcademicReportExcel(
                            context, filteredRows, activeBatchName, selectedSubject, monthLabel
                        )
                        onExportFeedback("Exported $file")
                    },
                    onExportWord = {
                        val file = ReportExporter.exportAcademicReportWord(
                            context, filteredRows, activeBatchName, selectedSubject, monthLabel
                        )
                        onExportFeedback("Exported $file")
                    }
                )
            }
        }

        // Filter Card
        item {
            Surface(
                color = BrandColors.CardCream,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    CreamDropdownSelector(
                        label = "Batch",
                        selectedValue = activeBatchId,
                        options = batchOptions,
                        onSelect = {
                            selectedBatchId = it
                            selectedStudentId = "ALL"
                        },
                        testTag = "dash_batch_filter"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        CreamDropdownSelector(
                            label = "Schedule / Subject",
                            selectedValue = selectedSubject,
                            options = subjectOptions,
                            onSelect = { selectedSubject = it },
                            modifier = Modifier.weight(1f),
                            testTag = "dash_subject_filter"
                        )
                        CreamDropdownSelector(
                            label = "Month",
                            selectedValue = selectedMonth,
                            options = monthOptions,
                            onSelect = { selectedMonth = it },
                            modifier = Modifier.weight(1f),
                            testTag = "dash_month_filter"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        CreamDropdownSelector(
                            label = "Student",
                            selectedValue = selectedStudentId,
                            options = studentOptions,
                            onSelect = { selectedStudentId = it },
                            modifier = Modifier.weight(1f),
                            testTag = "dash_student_filter"
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Quick Search",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.InkPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search name...", fontSize = 13.sp, color = BrandColors.InkMuted) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Search, contentDescription = null, tint = BrandColors.InkMuted, modifier = Modifier.size(18.dp))
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = BrandColors.InputCream,
                                    unfocusedContainerColor = BrandColors.InputCream,
                                    focusedBorderColor = BrandColors.Crimson,
                                    unfocusedBorderColor = BrandColors.OutlineStrong
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("dash_search_input")
                            )
                        }
                    }
                }
            }
        }

        // 4 KPI Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        label = "Batch Enrollment",
                        value = "${batchSummary.studentCount}",
                        subtitle = activeBatchName,
                        valueColor = BrandColors.InkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = "Batch Monthly Avg %",
                        value = String.format(Locale.US, "%.2f%%", batchSummary.avgPercentage),
                        subtitle = "${if (selectedSubject == "ALL") "4 Weekly Tests" else selectedSubject} · $monthLabel",
                        valueColor = BrandColors.CrimsonDark,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        label = "Avg Monthly Total",
                        value = AcademicCalculations.formatMarkNumber(batchSummary.avgMonthlyScore),
                        subtitle = if (selectedSubject == "ALL") "Across 4 weekly tests" else "$selectedSubject test",
                        valueColor = BrandColors.InkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = "Top Performer",
                        value = batchSummary.topPerformer?.studentName ?: "No scores yet",
                        subtitle = batchSummary.topPerformer?.let { String.format(Locale.US, "%.2f%%", it.monthlyPercentage) } ?: "—",
                        valueColor = BrandColors.EmeraldDark,
                        smallValueText = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Chart Card
        item {
            ChartCard(
                subtitle = if (showWeeklyChart) {
                    "Weekly test percentage average · ${if (selectedSubject == "ALL") "Math, Chem, Phys, Bio" else selectedSubject} ($monthLabel)"
                } else {
                    "Month-wise average % comparison · ${if (selectedSubject == "ALL") "4 Weekly Tests" else selectedSubject}"
                },
                showWeeklyChart = showWeeklyChart,
                onToggleChart = { showWeeklyChart = it },
                weeklyLabel = "Weekly Breakdown",
                monthlyLabel = "Month-Wise Trend",
                weeklyData = weeklyChartData,
                monthlyData = monthlyChartData
            )
        }

        // Collapsible Staff Attendance Summary Widget
        item {
            Surface(
                color = BrandColors.CardCream,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clickable { staffExpanded = !staffExpanded }
                            .testTag("staff_summary_toggle")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BrandColors.Crimson.copy(alpha = 0.12f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = BrandColors.CrimsonDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Staff Attendance Summary",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BrandColors.InkPrimary
                                )
                                Text(
                                    text = "$latestStaffDate · ${staffSummary.presentCount}/${staffSummary.totalStaff} Present",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    color = BrandColors.InkSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = if (staffExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (staffExpanded) "Collapse staff list" else "Expand staff list",
                            tint = BrandColors.InkSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StaffStatChip("Present", staffSummary.presentCount, BrandColors.EmeraldDark, Modifier.weight(1f))
                        StaffStatChip("Half-Day", staffSummary.halfDayCount, BrandColors.AmberDark, Modifier.weight(1f))
                        StaffStatChip("Absent", staffSummary.absentCount, BrandColors.CrimsonDark, Modifier.weight(1f))
                    }

                    AnimatedVisibility(visible = staffExpanded) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            HorizontalDivider(color = BrandColors.OutlineSubtle)
                            data.staff.forEachIndexed { idx, member ->
                                if (idx > 0) HorizontalDivider(color = BrandColors.OutlineSubtle)
                                val rec = data.staffAttendance.firstOrNull {
                                    it.staffId == member.id && it.date == latestStaffDate
                                }
                                val statusLabel = rec?.status?.label ?: "Unmarked"
                                val statusColor = when (rec?.status) {
                                    StaffAttendanceStatus.PRESENT -> BrandColors.EmeraldDark
                                    StaffAttendanceStatus.HALF_DAY -> BrandColors.AmberDark
                                    StaffAttendanceStatus.ABSENT -> BrandColors.CrimsonDark
                                    null -> BrandColors.InkMuted
                                }
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = BrandColors.InkPrimary
                                        )
                                        Text(
                                            text = member.department,
                                            fontSize = 11.5.sp,
                                            color = BrandColors.InkSecondary
                                        )
                                    }
                                    Text(
                                        text = statusLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = statusColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Student Performance Section Header
        item {
            Surface(
                color = BrandColors.CardCream,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Weekly & Monthly Student Performance (${if (selectedSubject == "ALL") "4 Weekly Tests" else selectedSubject})",
                            style = MaterialTheme.typography.titleSmall,
                            color = BrandColors.InkPrimary
                        )
                        Text(
                            text = "$activeBatchName · $monthLabel · Read-only computed totals & 4-test averages",
                            fontSize = 11.5.sp,
                            color = BrandColors.InkSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${filteredRows.size} student${if (filteredRows.size == 1) "" else "s"}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandColors.InkSecondary
                    )
                }
            }
        }

        if (filteredRows.isEmpty()) {
            item {
                Surface(
                    color = BrandColors.CardCream,
                    shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                ) {
                    Text(
                        text = "No students match the selected filters.",
                        fontSize = 14.sp,
                        color = BrandColors.InkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp)
                    )
                }
            }
        } else {
            items(filteredRows, key = { it.performance.studentId }) { row ->
                val p = row.performance
                val a = row.attendance
                Surface(
                    color = BrandColors.CardCream,
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.studentName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.InkPrimary
                                )
                                Text(
                                    text = "User ID: ${p.studentId}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    color = BrandColors.InkSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = String.format(Locale.US, "%.2f%%", p.monthlyPercentage),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.CrimsonDark
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Att: %d/%d (%.0f%%)",
                                        a.daysPresent + a.daysLate,
                                        a.totalWorkingDays,
                                        a.attendancePercentage
                                    ),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.EmeraldDark
                                )
                            }
                        }

                        HorizontalDivider(color = BrandColors.OutlineSubtle)

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            p.weeks.forEach { w ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "W${w.week} ${w.subject.take(4)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = BrandColors.InkSecondary
                                    )
                                    Text(
                                        text = w.displayText,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (w.isAbsent) BrandColors.CrimsonDark else BrandColors.InkPrimary
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Total: ${AcademicCalculations.formatMarkNumber(p.monthlyTotalScored)}/${AcademicCalculations.formatMarkNumber(p.monthlyTotalMax)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.InkPrimary
                            )
                            Text(
                                text = "4-Test Avg: ${AcademicCalculations.formatMarkNumber(p.monthlyAverageMarks)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.InkPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    smallValueText: Boolean = false
) {
    Surface(
        color = BrandColors.CardCream,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BrandColors.OutlineSubtle),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = BrandColors.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = if (smallValueText) MaterialTheme.typography.titleMedium.fontFamily else JetBrainsMonoFamily,
                fontSize = if (smallValueText) 15.sp else 20.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = BrandColors.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ChartCard(
    subtitle: String,
    showWeeklyChart: Boolean,
    onToggleChart: (Boolean) -> Unit,
    weeklyLabel: String,
    monthlyLabel: String,
    weeklyData: List<WeeklyChartPoint>,
    monthlyData: List<com.example.domain.MonthlyComparisonPoint>
) {
    Surface(
        color = BrandColors.CardCream,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Performance Trend Chart",
                style = MaterialTheme.typography.titleMedium,
                color = BrandColors.InkPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = BrandColors.InkSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(BrandColors.InputCream)
                    .border(1.dp, BrandColors.OutlineSubtle, RoundedCornerShape(10.dp))
                    .padding(4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (showWeeklyChart) BrandColors.Crimson else Color.Transparent)
                        .clickable { onToggleChart(true) }
                        .padding(vertical = 8.dp, horizontal = 10.dp)
                ) {
                    Text(
                        text = weeklyLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (showWeeklyChart) Color.White else BrandColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (!showWeeklyChart) BrandColors.Crimson else Color.Transparent)
                        .clickable { onToggleChart(false) }
                        .padding(vertical = 8.dp, horizontal = 10.dp)
                ) {
                    Text(
                        text = monthlyLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (!showWeeklyChart) Color.White else BrandColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            if (showWeeklyChart) {
                PerformanceBarChart(points = weeklyData)
            } else {
                PerformanceLineChart(points = monthlyData)
            }
        }
    }
}

@Composable
private fun StaffStatChip(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = BrandColors.InputCream,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BrandColors.OutlineSubtle),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(
                text = count.toString(),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
    }
}
