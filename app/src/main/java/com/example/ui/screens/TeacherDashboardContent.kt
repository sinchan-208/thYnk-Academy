package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.export.AcademicExportRow
import com.example.export.ExportFormat
import com.example.export.ExportPreviewPayload
import com.example.export.ReportExporter
import com.example.model.AcademicDataState
import com.example.model.StaffAttendanceStatus
import com.example.model.Student
import com.example.ui.components.CreamDropdownSelector
import com.example.ui.components.ExportBarButtons
import com.example.ui.components.ExportPreviewDialog
import com.example.ui.components.ObsidianChromeDarkCard
import com.example.ui.components.ObsidianChromeMatteCard
import com.example.ui.components.SelectOption
import com.example.ui.components.StudentReportTableCard
import com.example.ui.theme.BrandColors
import com.example.ui.theme.MontserratFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun TeacherDashboardContent(
    data: AcademicDataState,
    activeBatchId: String,
    onSelectBatch: (String) -> Unit,
    selectedSubject: String,
    onSelectSubject: (String) -> Unit,
    selectedMonth: String,
    onSelectMonth: (String) -> Unit,
    selectedStudentId: String,
    onSelectStudent: (String) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    showWeeklyChart: Boolean,
    onToggleChart: (Boolean) -> Unit,
    staffExpanded: Boolean,
    onToggleStaffExpanded: () -> Unit,
    subjectOptions: List<SelectOption<String>>,
    monthOptions: List<SelectOption<String>>,
    onOpenUploadSheet: () -> Unit,
    onOpenAddStudent: () -> Unit,
    onEditStudent: (Student) -> Unit,
    onExportFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAllMonths = selectedMonth == InstituteConfig.ALL_MONTHS_KEY
    val monthLabel = InstituteConfig.monthLabel(selectedMonth)
    val activeBatchName = AcademicCalculations.getBatchName(data.batches, activeBatchId)
    val isAggregateBatch = InstituteConfig.isAggregateBatchFilter(activeBatchId)

    val batchStudents = remember(data.students, activeBatchId) {
        data.students.filter { InstituteConfig.matchesBatchFilter(it.batchId, activeBatchId) }
    }
    val studentById = remember(batchStudents) {
        batchStudents.associateBy { it.id }
    }
    val batchSummary = remember(data.students, activeBatchId, selectedSubject, selectedMonth, data.weeklyScores) {
        AcademicCalculations.computeBatchSubjectSummary(
            data.students, activeBatchId, selectedSubject, selectedMonth, data.weeklyScores
        )
    }
    val attendanceByStudentId = remember(batchSummary, selectedMonth, data.studentAttendance) {
        val monthAtt = if (isAllMonths) {
            data.studentAttendance
        } else {
            data.studentAttendance.filter { it.date.startsWith(selectedMonth) }
        }
        val grouped = monthAtt.groupBy { it.studentId }
        batchSummary.performances.associate { perf ->
            val recs = grouped[perf.studentId].orEmpty()
            perf.studentId to AcademicCalculations.computeStudentAttendanceSummary(
                perf.studentId, InstituteConfig.ALL_MONTHS_KEY, recs
            )
        }
    }
    val filteredRows = remember(batchSummary, selectedStudentId, searchQuery, attendanceByStudentId, studentById) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        batchSummary.performances
            .filter { perf ->
                val st = studentById[perf.studentId]
                (selectedStudentId == "ALL" || perf.studentId == selectedStudentId) &&
                    (q.isEmpty() ||
                        perf.studentName.lowercase(Locale.ROOT).contains(q) ||
                        perf.studentId.lowercase(Locale.ROOT).contains(q) ||
                        (st?.schoolName?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                        (st?.primaryPhone?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                        (st?.motherName?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                        (st?.fatherName?.lowercase(Locale.ROOT)?.contains(q) == true))
            }
            .map { perf ->
                AcademicExportRow(
                    performance = perf,
                    attendance = attendanceByStudentId[perf.studentId]
                        ?: AcademicCalculations.computeStudentAttendanceSummary(perf.studentId, selectedMonth, emptyList())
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
        data.staffAttendance.map { it.date }.distinct().sorted().lastOrNull() ?: "2026-12-12"
    }
    val staffSummary = remember(data.staff, latestStaffDate, data.staffAttendance) {
        AcademicCalculations.computeStaffAttendanceSummary(data.staff, latestStaffDate, data.staffAttendance)
    }

    val batchOptions = remember(data.batches) {
        data.batches.map { SelectOption(it.id, it.name) } +
            InstituteConfig.WHOLE_SYLLABUS_SLOTS.map { SelectOption(it.id, it.label) }
    }
    val studentOptions = remember(batchStudents) {
        listOf(SelectOption("ALL", "All Students")) + batchStudents.map { SelectOption(it.id, it.name) }
    }

    val singleSelectedRow = if (selectedStudentId != "ALL") {
        filteredRows.firstOrNull { it.performance.studentId == selectedStudentId }
    } else {
        null
    }
    var exportPreview by remember { mutableStateOf<ExportPreviewPayload?>(null) }

    var hideSuggestions by remember(searchQuery) { mutableStateOf(false) }
    val quickSuggestions = remember(searchQuery, batchStudents, hideSuggestions) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty() || hideSuggestions) {
            emptyList()
        } else {
            batchStudents
                .filter { st ->
                    st.name.lowercase(Locale.ROOT).contains(q) ||
                        st.id.lowercase(Locale.ROOT).contains(q) ||
                        st.schoolName.lowercase(Locale.ROOT).contains(q)
                }
                .sortedWith(
                    compareByDescending<Student> { it.name.lowercase(Locale.ROOT).startsWith(q) }
                        .thenBy { it.name }
                )
                .take(6)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("teacher_dashboard")
    ) {
        // Header + Teacher Upload Actions + Export Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ObsidianChromeDarkCard(
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 6.dp,
                    borderWidth = 0.75.dp
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Academic & Attendance Dashboard",
                            style = MaterialTheme.typography.headlineMedium,
                            color = BrandColors.PureWhite
                        )
                        Text(
                            text = "Live analytics across weekly tests, whole-syllabus benchmarks, attendance & parent credentials",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = BrandColors.AlabasterGrey
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onOpenUploadSheet,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandColors.DeepNavy,
                            contentColor = BrandColors.PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_upload_excel_pdf_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Upload Excel / PDF",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenAddStudent,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, BrandColors.DeepNavy.copy(alpha = 0.25f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = BrandColors.AquaIceSoft,
                            contentColor = BrandColors.DeepNavy
                        ),
                        modifier = Modifier
                            .weight(0.9f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_add_student_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add Student",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                ExportBarButtons(
                    enabled = filteredRows.isNotEmpty(),
                    compact = false,
                    onExportPdf = {
                        val rowsSnapshot = filteredRows
                        scope.launch {
                            val preview = withContext(Dispatchers.IO) {
                                ReportExporter.buildAcademicReportPreview(
                                    context, ExportFormat.PDF, rowsSnapshot, activeBatchName, selectedSubject, monthLabel
                                )
                            }
                            exportPreview = preview
                        }
                    },
                    onExportExcel = {
                        val rowsSnapshot = filteredRows
                        scope.launch {
                            val preview = withContext(Dispatchers.IO) {
                                ReportExporter.buildAcademicReportPreview(
                                    context, ExportFormat.EXCEL, rowsSnapshot, activeBatchName, selectedSubject, monthLabel
                                )
                            }
                            exportPreview = preview
                        }
                    },
                    onExportWord = {
                        val rowsSnapshot = filteredRows
                        scope.launch {
                            val preview = withContext(Dispatchers.IO) {
                                ReportExporter.buildAcademicReportPreview(
                                    context, ExportFormat.WORD, rowsSnapshot, activeBatchName, selectedSubject, monthLabel
                                )
                            }
                            exportPreview = preview
                        }
                    }
                )
            }
        }

        // Filter Card (Individual Batches + 3 Whole-Syllabus Aggregate Slots)
        item {
            ObsidianChromeMatteCard(
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 4.dp,
                borderWidth = 0.75.dp
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    CreamDropdownSelector(
                        label = "Batch / Whole Syllabus Group",
                        selectedValue = activeBatchId,
                        options = batchOptions,
                        onSelect = onSelectBatch,
                        testTag = "dash_batch_filter"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        CreamDropdownSelector(
                            label = "Schedule / Subject",
                            selectedValue = selectedSubject,
                            options = subjectOptions,
                            onSelect = onSelectSubject,
                            modifier = Modifier.weight(1f),
                            testTag = "dash_subject_filter"
                        )
                        CreamDropdownSelector(
                            label = "Month",
                            selectedValue = selectedMonth,
                            options = monthOptions,
                            onSelect = onSelectMonth,
                            modifier = Modifier.weight(1f),
                            testTag = "dash_month_filter"
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        CreamDropdownSelector(
                            label = "Student",
                            selectedValue = selectedStudentId,
                            options = studentOptions,
                            onSelect = onSelectStudent,
                            modifier = Modifier.weight(1f),
                            testTag = "dash_student_filter"
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Quick Search",
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.InkPrimary,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { next ->
                                    hideSuggestions = false
                                    onSearchQueryChange(next)
                                },
                                placeholder = { Text("Type student name...", fontSize = 13.sp, color = BrandColors.InkMuted) },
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
                                    .height(56.dp)
                                    .testTag("dash_search_input")
                            )
                        }
                    }

                    if (quickSuggestions.isNotEmpty()) {
                        Surface(
                            color = BrandColors.InputCream,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.75.dp, BrandColors.Crimson.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_search_suggestions")
                        ) {
                            Column {
                                quickSuggestions.forEachIndexed { idx, suggestion ->
                                    if (idx > 0) HorizontalDivider(color = BrandColors.OutlineSubtle)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onSelectStudent(suggestion.id)
                                                onSearchQueryChange("")
                                                hideSuggestions = true
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = suggestion.name,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = BrandColors.InkPrimary
                                            )
                                            Text(
                                                text = "${suggestion.id} · ${AcademicCalculations.getBatchName(data.batches, suggestion.batchId)}",
                                                fontSize = 11.sp,
                                                color = BrandColors.InkSecondary
                                            )
                                        }
                                        Text(
                                            text = "Select →",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandColors.CrimsonDark
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4 Symmetrical KPI Cards
        item {
            val allStudentsAbsent = batchSummary.performances.isNotEmpty() &&
                batchSummary.performances.any { it.recordedWeeksCount > 0 } &&
                batchSummary.performances.all { it.isAllAbsent || it.recordedWeeksCount == 0 }
            val topPerformerBatch = batchSummary.topPerformer?.let {
                AcademicCalculations.getBatchName(data.batches, it.batchId)
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                ) {
                    KpiCard(
                        label = if (isAggregateBatch) "Syllabus Enrollment" else "Batch Enrollment",
                        value = "${batchSummary.studentCount}",
                        subtitle = activeBatchName,
                        valueColor = BrandColors.PureWhite,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = if (isAllMonths) "Cumulative Avg %" else "Monthly Avg %",
                        value = if (batchSummary.performances.none { it.recordedWeeksCount > 0 }) "—" else String.format(Locale.US, "%.2f%%", batchSummary.avgPercentage),
                        subtitle = "${if (selectedSubject == "ALL") "All Subjects" else selectedSubject}\n$monthLabel (absent = 0)",
                        valueColor = if (allStudentsAbsent) BrandColors.OnNavyDanger else BrandColors.AquaIce,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                ) {
                    KpiCard(
                        label = if (isAllMonths) "Avg Cumulative Total" else "Avg Monthly Total",
                        value = if (batchSummary.performances.none { it.recordedWeeksCount > 0 }) "—" else AcademicCalculations.formatMarkNumber(batchSummary.avgMonthlyScore),
                        subtitle = if (selectedSubject == "ALL") "Includes absent as 0" else "$selectedSubject (absent = 0)",
                        valueColor = if (allStudentsAbsent) BrandColors.OnNavyDanger else BrandColors.PureWhite,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = if (isAggregateBatch) "Syllabus Top Performer" else "Top Performer",
                        value = batchSummary.topPerformer?.studentName ?: "No attended scores",
                        subtitle = batchSummary.topPerformer?.let { top ->
                            val pctStr = String.format(Locale.US, "%.2f%%", top.monthlyPercentage)
                            if (isAggregateBatch && !topPerformerBatch.isNullOrBlank()) "$pctStr\n$topPerformerBatch" else pctStr
                        } ?: "—",
                        valueColor = BrandColors.OnNavySuccess,
                        smallValueText = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Interactive Chart Card
        item {
            ChartCard(
                subtitle = if (showWeeklyChart) {
                    "Test percentage average · ${if (selectedSubject == "ALL") "All Subjects" else selectedSubject} ($monthLabel · Tap bars)"
                } else {
                    "Month-by-month progress (% improvement or depreciation) · ${if (selectedSubject == "ALL") "All Tests" else selectedSubject} (Tap bars)"
                },
                showWeeklyChart = showWeeklyChart,
                onToggleChart = onToggleChart,
                weeklyLabel = if (isAllMonths) "Month Bars" else "Weekly Bars",
                monthlyLabel = "Monthly Progress",
                weeklyData = weeklyChartData,
                monthlyData = monthlyChartData
            )
        }

        // When Admin filters to a specific student, show the full bordered report table too
        if (singleSelectedRow != null) {
            item {
                StudentReportTableCard(
                    performance = singleSelectedRow.performance,
                    attendance = singleSelectedRow.attendance,
                    monthLabel = monthLabel,
                    scheduleHeading = if (selectedSubject == "ALL") "All Weekly Tests" else selectedSubject
                )
            }
        }

        // Collapsible Staff Attendance Summary Widget
        item {
            ObsidianChromeMatteCard(
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 4.dp,
                borderWidth = 0.75.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clickable(onClick = onToggleStaffExpanded)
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
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BrandColors.WarmIvory.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = BrandColors.WarmIvory,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Staff Attendance Summary",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BrandColors.PureWhite
                                )
                                Text(
                                    text = "$latestStaffDate · ${staffSummary.presentCount}/${staffSummary.totalStaff} Present",
                                    fontFamily = MontserratFamily,
                                    fontSize = 11.5.sp,
                                    color = BrandColors.OnNavyMuted
                                )
                            }
                        }
                        Icon(
                            imageVector = if (staffExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (staffExpanded) "Collapse staff list" else "Expand staff list",
                            tint = BrandColors.WarmIvory
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StaffStatChip("Present", staffSummary.presentCount, BrandColors.OnNavySuccess, Modifier.weight(1f))
                        StaffStatChip("Half-Day", staffSummary.halfDayCount, BrandColors.OnNavyHighlight, Modifier.weight(1f))
                        StaffStatChip("Absent", staffSummary.absentCount, BrandColors.OnNavyDanger, Modifier.weight(1f))
                    }

                    AnimatedVisibility(visible = staffExpanded) {
                        val staffAttForDate = remember(data.staffAttendance, latestStaffDate) {
                            data.staffAttendance.filter { it.date == latestStaffDate }.associateBy { it.staffId }
                        }
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            HorizontalDivider(color = BrandColors.WarmIvory.copy(alpha = 0.22f))
                            data.staff.forEachIndexed { idx, member ->
                                if (idx > 0) HorizontalDivider(color = BrandColors.WarmIvory.copy(alpha = 0.18f))
                                val rec = staffAttForDate[member.id]
                                val statusLabel = rec?.status?.label ?: "Unmarked"
                                val statusColor = when (rec?.status) {
                                    StaffAttendanceStatus.PRESENT -> BrandColors.OnNavySuccess
                                    StaffAttendanceStatus.HALF_DAY -> BrandColors.OnNavyHighlight
                                    StaffAttendanceStatus.ABSENT -> BrandColors.OnNavyDanger
                                    null -> BrandColors.OnNavyMuted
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
                                            color = BrandColors.PureWhite
                                        )
                                        Text(
                                            text = member.department,
                                            fontSize = 11.5.sp,
                                            color = BrandColors.OnNavyMuted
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

        // Student Performance Section Header (Deep Navy anchor bar)
        item {
            Surface(
                color = BrandColors.DeepNavy,
                shape = RoundedCornerShape(16.dp)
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
                            text = "Student Performance & Roster (${if (selectedSubject == "ALL") "All Tests" else selectedSubject})",
                            style = MaterialTheme.typography.titleSmall,
                            color = BrandColors.PureWhite
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$activeBatchName · $monthLabel · Tap edit to update details, credentials, or delete",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = BrandColors.AquaIce
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = BrandColors.AquaIce,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${filteredRows.size} student${if (filteredRows.size == 1) "" else "s"}",
                            fontFamily = MontserratFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandColors.DeepNavy,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (filteredRows.isEmpty()) {
            item {
                ObsidianChromeMatteCard(
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 3.dp,
                    borderWidth = 0.75.dp
                ) {
                    Text(
                        text = "No students match the selected filters.",
                        fontSize = 14.sp,
                        color = BrandColors.OnNavyMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp)
                    )
                }
            }
        } else {
            items(
                items = filteredRows,
                key = { it.performance.studentId },
                contentType = { "teacher_student_row" }
            ) { row ->
                val p = row.performance
                val a = row.attendance
                val stu = studentById[p.studentId]
                val stuBatchName = AcademicCalculations.getBatchName(data.batches, p.batchId)

                ObsidianChromeMatteCard(
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 3.dp,
                    borderWidth = 0.75.dp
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
                            Column(
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = p.studentName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.PureWhite
                                )
                                if (isAggregateBatch) {
                                    Surface(
                                        color = BrandColors.InputCream,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = stuBatchName,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = BrandColors.OxfordNavy,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "ID: ${p.studentId}",
                                    fontFamily = MontserratFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.WarmIvory
                                )
                                if (stu != null) {
                                    Text(
                                        text = "Password: ${stu.password}",
                                        fontFamily = MontserratFamily,
                                        fontSize = 11.5.sp,
                                        color = BrandColors.OnNavyMuted
                                    )
                                    if (stu.schoolName.isNotBlank()) {
                                        Text(
                                            text = "School: ${stu.schoolName}",
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                            color = BrandColors.OnNavyMuted
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (p.recordedWeeksCount == 0) {
                                            "—"
                                        } else {
                                            String.format(Locale.US, "%.2f%%", p.monthlyPercentage)
                                        },
                                        fontFamily = MontserratFamily,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (p.isAllAbsent) BrandColors.OnNavyDanger else BrandColors.OnNavyHighlight
                                    )
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "Att: %d/%d (%.2f%%)",
                                            a.daysPresent + a.daysLate,
                                            a.totalWorkingDays,
                                            a.attendancePercentage
                                        ),
                                        fontFamily = MontserratFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BrandColors.OnNavySuccess
                                    )
                                }
                                if (stu != null) {
                                    IconButton(
                                        onClick = { onEditStudent(stu) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("edit_student_${stu.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit ${stu.name}",
                                            tint = BrandColors.WarmIvory,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = BrandColors.WarmIvory.copy(alpha = 0.22f))

                        val previewWeeks = if (p.weeks.size > 4) p.weeks.takeLast(4) else p.weeks
                        if (previewWeeks.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                previewWeeks.forEach { w ->
                                    Surface(
                                        color = if (w.isAbsent) BrandColors.RedAbsentSurface else BrandColors.InputCream,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
                                        ) {
                                            val lbl = if (isAllMonths) {
                                                val shortM = InstituteConfig.AVAILABLE_MONTHS.firstOrNull { it.key == w.monthKey }?.shortCode ?: ""
                                                "$shortM ${w.subject.take(3)}"
                                            } else {
                                                "W${w.week} ${w.subject.take(4)}"
                                            }
                                            Text(
                                                text = lbl,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = BrandColors.InkSecondary,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = if (w.isAbsent) "Absent" else w.displayText,
                                                fontFamily = MontserratFamily,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (w.isAbsent) BrandColors.RedAbsentBg else BrandColors.InkPrimary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = when {
                                    p.recordedWeeksCount == 0 -> "No test scores recorded yet"
                                    else -> "Total (${p.attendedCount}/${p.recordedWeeksCount} attended): ${AcademicCalculations.formatMarkNumber(p.monthlyTotalScored)} / ${AcademicCalculations.formatMarkNumber(p.monthlyTotalMax)}"
                                },
                                fontFamily = MontserratFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.PureWhite
                            )
                            Text(
                                text = if (p.recordedWeeksCount == 0) {
                                    "Overall Avg: —  ·  Excl. Absent Avg: —"
                                } else {
                                    val excl = if (p.attendedCount > 0) AcademicCalculations.formatMarkNumber(p.averageExcludingAbsent) else "—"
                                    "Overall Avg: ${AcademicCalculations.formatMarkNumber(p.overallAverageMarks)}  ·  Excl. Absent: $excl"
                                },
                                fontFamily = MontserratFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = BrandColors.OnNavyMuted
                            )
                        }
                    }
                }
            }
        }
    }

    val activePreview = exportPreview
    if (activePreview != null) {
        ExportPreviewDialog(
            payload = activePreview,
            onDownloaded = { msg -> onExportFeedback(msg) },
            onDismiss = { exportPreview = null }
        )
    }
}
