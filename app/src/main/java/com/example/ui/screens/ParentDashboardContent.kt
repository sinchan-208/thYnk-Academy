package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.domain.WeeklyAttendanceStrip
import com.example.domain.WeeklyChartPoint
import com.example.export.ReportExporter
import com.example.model.AcademicDataState
import com.example.model.Student
import com.example.model.StudentAttendanceStatus
import com.example.ui.components.AttendanceCalendarCard
import com.example.ui.components.CreamDropdownSelector
import com.example.ui.components.ObsidianChromeDarkCard
import com.example.ui.components.ObsidianChromeMatteCard
import com.example.ui.components.SelectOption
import com.example.ui.components.StudentReportCardDialog
import com.example.ui.components.StudentReportTableCard
import com.example.ui.theme.BrandColors
import com.example.ui.theme.MontserratFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun ParentDashboardContent(
    data: AcademicDataState,
    loggedInStudent: Student,
    activeBatchId: String,
    activeBatchName: String,
    selectedSubject: String,
    onSelectSubject: (String) -> Unit,
    selectedMonth: String,
    onSelectMonth: (String) -> Unit,
    subjectOptions: List<SelectOption<String>>,
    monthOptions: List<SelectOption<String>>,
    showWeeklyChart: Boolean,
    onToggleChart: (Boolean) -> Unit,
    onExportFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAllMonths = selectedMonth == InstituteConfig.ALL_MONTHS_KEY
    val isAllSubjects = selectedSubject == "ALL"
    val monthLabel = InstituteConfig.monthLabel(selectedMonth)
    var reportCardDialogOpen by remember { mutableStateOf(false) }
    var stripWeekOffset by remember(selectedMonth, loggedInStudent.id) { mutableIntStateOf(0) }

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
    val studentDailyLog = remember(loggedInStudent, selectedMonth, isAllMonths, data.studentAttendance) {
        data.studentAttendance
            .filter {
                it.studentId == loggedInStudent.id &&
                    (isAllMonths || it.date.startsWith(selectedMonth))
            }
            .sortedByDescending { it.date }
    }
    val weeklyStrip = remember(loggedInStudent.id, data.studentAttendance, selectedMonth, stripWeekOffset) {
        AcademicCalculations.computeWeeklyAttendanceStrip(
            studentId = loggedInStudent.id,
            records = data.studentAttendance,
            selectedMonthKey = selectedMonth,
            weekOffset = stripWeekOffset
        )
    }

    val weeklyChartData = remember(studentMonthlyPerf, selectedSubject, isAllMonths) {
        val isAll = selectedSubject == "ALL"
        if (isAllMonths) {
            studentMonthlyPerf.weeks
                .groupBy { w -> w.monthKey.ifBlank { "M" } }
                .entries
                .sortedBy { it.key }
                .map { (mKey, list) ->
                    val attendedCount = list.count { !it.isAbsent }
                    val scored = AcademicCalculations.roundTo2(list.sumOf { if (it.isAbsent) 0.0 else it.marksScored })
                    val maxM = AcademicCalculations.roundTo2(list.sumOf { it.maxMarks })
                    val monthOpt = InstituteConfig.AVAILABLE_MONTHS.firstOrNull { it.key == mKey }
                    val shortM = monthOpt?.shortCode ?: mKey
                    val fullMonth = monthOpt?.label ?: mKey
                    val allAbsent = list.isNotEmpty() && attendedCount == 0
                    WeeklyChartPoint(
                        label = shortM,
                        subject = if (isAll) "All Subjects" else selectedSubject,
                        avgPercentage = if (maxM > 0.0) AcademicCalculations.roundTo2((scored / maxM) * 100.0) else 0.0,
                        avgMarks = if (list.isNotEmpty()) AcademicCalculations.roundTo2(scored / list.size) else 0.0,
                        maxMarks = AcademicCalculations.roundTo2(list.firstOrNull()?.maxMarks ?: 20.0),
                        isAbsent = allAbsent,
                        totalScored = scored,
                        totalMax = maxM,
                        detailTitle = "$fullMonth · $attendedCount attended (${list.size - attendedCount} absent = 0)"
                    )
                }
        } else {
            studentMonthlyPerf.weeks
                .filter { isAll || it.hasRecord }
                .map { w ->
                    val pct = if (w.isAbsent) 0.0 else (w.percentage ?: 0.0)
                    WeeklyChartPoint(
                        label = if (isAll) "W${w.week}\n(${w.subject.take(4)})" else "Week ${w.week}",
                        subject = w.subject,
                        avgPercentage = pct,
                        avgMarks = if (w.isAbsent) 0.0 else AcademicCalculations.roundTo2(w.marksScored),
                        maxMarks = AcademicCalculations.roundTo2(w.maxMarks),
                        isAbsent = w.isAbsent,
                        totalScored = if (w.isAbsent) 0.0 else AcademicCalculations.roundTo2(w.marksScored),
                        totalMax = AcademicCalculations.roundTo2(w.maxMarks),
                        detailTitle = w.testTitle.ifBlank { "Week ${w.week} · ${w.subject}" }
                    )
                }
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

    val schedule = InstituteConfig.weeklySubjectSchedule(activeBatchId)
    val scheduleSummary = (1..4).joinToString(", ") { (schedule[it] ?: "").take(4) }
    val scheduleHeading = if (isAllSubjects) "Weekly Tests ($scheduleSummary)" else selectedSubject

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("parent_dashboard")
    ) {
        // Student Profile Header Card (Deep Navy flagship card, clean line breaks, no parent name)
        item(key = "parent_profile_header", contentType = "profile_header") {
            ObsidianChromeDarkCard(
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 6.dp,
                borderWidth = 0.75.dp
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = loggedInStudent.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = BrandColors.PureWhite
                        )
                        Text(
                            text = "User ID: ${loggedInStudent.id}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandColors.AquaIce
                        )
                        Text(
                            text = "Batch: $activeBatchName",
                            fontSize = 13.sp,
                            color = BrandColors.PureWhite.copy(alpha = 0.90f)
                        )
                        if (loggedInStudent.schoolName.isNotBlank()) {
                            Text(
                                text = "School: ${loggedInStudent.schoolName}",
                                fontSize = 13.sp,
                                color = BrandColors.PureWhite.copy(alpha = 0.90f)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { reportCardDialogOpen = true },
                            shape = RoundedCornerShape(12.dp),
                            border = null,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = BrandColors.AquaIce,
                                contentColor = BrandColors.RoyalNavy
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("view_report_card_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                tint = BrandColors.RoyalNavy,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "View Student Report Card",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    val file = withContext(Dispatchers.IO) {
                                        ReportExporter.exportStudentReportCardPDF(
                                            context = context,
                                            student = loggedInStudent,
                                            batchName = activeBatchName,
                                            monthLabel = monthLabel,
                                            performance = studentFullMonthPerf,
                                            attendance = studentPersonalAttendance
                                        )
                                    }
                                    onExportFeedback("Exported $file")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.75.dp, BrandColors.AquaIce.copy(alpha = 0.25f)),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.DeepNavyElevated,
                                contentColor = BrandColors.PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("download_report_card_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureAsPdf,
                                contentDescription = null,
                                tint = BrandColors.AquaIce,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Download Student Report Card",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Symmetrical Filters
        item {
            ObsidianChromeMatteCard(
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 4.dp,
                borderWidth = 0.75.dp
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
                        onSelect = onSelectSubject,
                        modifier = Modifier.weight(1f),
                        testTag = "stu_subject_filter"
                    )
                    CreamDropdownSelector(
                        label = "Month",
                        selectedValue = selectedMonth,
                        options = monthOptions,
                        onSelect = onSelectMonth,
                        modifier = Modifier.weight(1f),
                        testTag = "stu_month_filter"
                    )
                }
            }
        }

        // 4 Symmetrical KPI Cards (2x2) with "Overall Average Excluding Absent" replacing Attendance
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                ) {
                    val totalValue = if (studentMonthlyPerf.recordedWeeksCount == 0) {
                        "—"
                    } else {
                        "${AcademicCalculations.formatMarkNumber(studentMonthlyPerf.monthlyTotalScored)} / ${AcademicCalculations.formatMarkNumber(studentMonthlyPerf.monthlyTotalMax)}"
                    }
                    val totalSubtitle = when {
                        studentMonthlyPerf.recordedWeeksCount == 0 -> "No tests recorded yet"
                        studentMonthlyPerf.absentCount > 0 ->
                            "${studentMonthlyPerf.attendedCount} attended · ${studentMonthlyPerf.absentCount} absent (0)"
                        else -> "${studentMonthlyPerf.attendedCount} tests attended"
                    }

                    KpiCard(
                        label = if (isAllMonths) "Cumulative Score" else if (isAllSubjects) "Monthly Total" else "$selectedSubject Score",
                        value = totalValue,
                        subtitle = totalSubtitle,
                        valueColor = if (studentMonthlyPerf.isAllAbsent) BrandColors.OnNavyDanger else BrandColors.PureWhite,
                        modifier = Modifier.weight(1f)
                    )

                    val avgValue = if (studentMonthlyPerf.recordedWeeksCount == 0) {
                        "—"
                    } else {
                        "${AcademicCalculations.formatMarkNumber(studentMonthlyPerf.overallAverageMarks)} / test"
                    }
                    val avgSubtitle = when {
                        studentMonthlyPerf.recordedWeeksCount == 0 -> "No tests yet"
                        studentMonthlyPerf.absentCount > 0 -> "Includes ${studentMonthlyPerf.absentCount} absent as 0"
                        else -> "Across ${studentMonthlyPerf.recordedWeeksCount} tests"
                    }

                    KpiCard(
                        label = "Overall Average",
                        value = avgValue,
                        subtitle = avgSubtitle,
                        valueColor = BrandColors.PureWhite,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                ) {
                    val pctValue = if (studentMonthlyPerf.recordedWeeksCount == 0) {
                        "—"
                    } else {
                        String.format(Locale.US, "%.2f%%", studentMonthlyPerf.monthlyPercentage)
                    }
                    KpiCard(
                        label = if (isAllMonths) "Overall Percentage" else "Monthly Percentage",
                        value = pctValue,
                        subtitle = if (studentMonthlyPerf.absentCount > 0) "$monthLabel\nAbsent counted as 0" else monthLabel,
                        valueColor = if (studentMonthlyPerf.isAllAbsent) BrandColors.OnNavyDanger else BrandColors.AquaIce,
                        modifier = Modifier.weight(1f)
                    )

                    val exclAvgValue = if (studentMonthlyPerf.attendedCount == 0) {
                        "—"
                    } else {
                        "${AcademicCalculations.formatMarkNumber(studentMonthlyPerf.averageExcludingAbsent)} / test"
                    }
                    KpiCard(
                        label = "Overall Average Excluding Absent",
                        value = exclAvgValue,
                        subtitle = if (studentMonthlyPerf.attendedCount == 0) {
                            "0 attended tests\n$monthLabel"
                        } else {
                            "${studentMonthlyPerf.attendedCount} attended tests\n$monthLabel"
                        },
                        valueColor = BrandColors.OnNavyHighlight,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Full-Length Weekly Attendance Strip (Sunday -> Saturday)
        item {
            WeeklyAttendanceStripCard(
                strip = weeklyStrip,
                onPrevWeek = { stripWeekOffset -= 1 },
                onNextWeek = { stripWeekOffset += 1 }
            )
        }

        // Complete Bordered Student Report Table (visible horizontal & vertical rows/columns + dual averages)
        item {
            StudentReportTableCard(
                performance = studentMonthlyPerf,
                attendance = studentPersonalAttendance,
                monthLabel = monthLabel,
                scheduleHeading = scheduleHeading
            )
        }

        // Interactive Performance & Monthly Progress Charts
        item {
            ChartCard(
                subtitle = if (showWeeklyChart) {
                    "${if (isAllSubjects) "Test schedule" else selectedSubject} percentage · $monthLabel (Tap any bar for marks)"
                } else {
                    "Month-by-month improvement or depreciation vs previous attended month"
                },
                showWeeklyChart = showWeeklyChart,
                onToggleChart = onToggleChart,
                weeklyLabel = if (isAllMonths) "Month Bars" else "Weekly Bars",
                monthlyLabel = "Monthly Progress",
                weeklyData = weeklyChartData,
                monthlyData = monthlyChartData
            )
        }

        // Monthly Color-Coded Attendance Calendar (Single-line compact legend)
        item {
            AttendanceCalendarCard(
                selectedMonthFilter = selectedMonth,
                monthLabel = monthLabel,
                records = studentDailyLog,
                summary = studentPersonalAttendance
            )
        }
    }

    if (reportCardDialogOpen) {
        StudentReportCardDialog(
            student = loggedInStudent,
            batchName = activeBatchName,
            monthLabel = monthLabel,
            performance = studentFullMonthPerf,
            attendance = studentPersonalAttendance,
            onDismiss = { reportCardDialogOpen = false },
            onDownloadPdf = {
                reportCardDialogOpen = false
                scope.launch {
                    val file = withContext(Dispatchers.IO) {
                        ReportExporter.exportStudentReportCardPDF(
                            context = context,
                            student = loggedInStudent,
                            batchName = activeBatchName,
                            monthLabel = monthLabel,
                            performance = studentFullMonthPerf,
                            attendance = studentPersonalAttendance
                        )
                    }
                    onExportFeedback("Exported $file")
                }
            }
        )
    }
}

@Composable
private fun WeeklyAttendanceStripCard(
    strip: WeeklyAttendanceStrip,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit
) {
    ObsidianChromeMatteCard(
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 4.dp,
        borderWidth = 0.75.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weekly_attendance_strip_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Weekly Attendance Status",
                        style = MaterialTheme.typography.titleMedium,
                        color = BrandColors.PureWhite
                    )
                    Text(
                        text = strip.weekRangeLabel,
                        fontFamily = MontserratFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = BrandColors.OnNavyMuted
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevWeek) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous week",
                            tint = BrandColors.WarmIvory
                        )
                    }
                    IconButton(onClick = onNextWeek) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next week",
                            tint = BrandColors.WarmIvory
                        )
                    }
                }
            }

            // 7 Symmetrical Day Slots: Sunday -> Saturday
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                strip.days.forEach { cell ->
                    val statusBg = when (cell.status) {
                        StudentAttendanceStatus.PRESENT -> BrandColors.EmeraldSuccess
                        StudentAttendanceStatus.LATE -> BrandColors.AmberWarning
                        StudentAttendanceStatus.ABSENT -> BrandColors.RedAbsentBg
                        null -> BrandColors.InputCream
                    }
                    val statusFg = when (cell.status) {
                        StudentAttendanceStatus.PRESENT,
                        StudentAttendanceStatus.ABSENT -> Color.White
                        StudentAttendanceStatus.LATE -> BrandColors.AmberOnFill
                        null -> BrandColors.InkMuted
                    }
                    val statusShort = when (cell.status) {
                        StudentAttendanceStatus.PRESENT -> "P"
                        StudentAttendanceStatus.LATE -> "L"
                        StudentAttendanceStatus.ABSENT -> "A"
                        null -> "—"
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        // Crisp bright day header badge: Red 'S' for Sunday, Black block letter for Mon-Sat
                        Surface(
                            color = BrandColors.BrightBadgeSurface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = cell.dayLabel,
                                fontFamily = MontserratFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (cell.isSunday) BrandColors.BrightBadgeRedInk else BrandColors.BrightBadgeBlackInk,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 5.dp)
                            )
                        }

                        // Color-coded status box with date number
                        Surface(
                            color = statusBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 2.dp)
                            ) {
                                Text(
                                    text = cell.dayOfMonth,
                                    fontFamily = MontserratFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusFg,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = statusShort,
                                    fontFamily = MontserratFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = statusFg.copy(alpha = if (cell.status != null) 0.95f else 0.7f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = BrandColors.WarmIvory.copy(alpha = 0.22f))

            // Evenly spread Legend Box
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(BrandColors.InputCream)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                StripLegendDot(color = BrandColors.EmeraldSuccess, label = "Green - Present")
                StripLegendDot(color = BrandColors.AmberWarning, label = "Yellow - Late")
                StripLegendDot(color = BrandColors.RedAbsentBg, label = "Red - Absent")
            }
        }
    }
}

@Composable
private fun StripLegendDot(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = BrandColors.InkSecondary,
            maxLines = 1
        )
    }
}
