package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Save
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.domain.ScoreDraftEntry
import com.example.export.AcademicExportRow
import com.example.export.ReportExporter
import com.example.model.AcademicDataState
import com.example.model.StaffAttendanceRecord
import com.example.model.StaffAttendanceStatus
import com.example.model.StudentAttendanceRecord
import com.example.model.StudentAttendanceStatus
import com.example.model.WeeklyTestScore
import com.example.ui.components.CreamDropdownSelector
import com.example.ui.components.DatePickerField
import com.example.ui.components.ExportBarButtons
import com.example.ui.components.PageFlipContainer
import com.example.ui.components.SelectOption
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MarksAttSubTab(val label: String, val icon: ImageVector) {
    STUDENT_ATTENDANCE("Student Daily Attendance", Icons.Filled.CalendarMonth),
    STAFF_ATTENDANCE("Staff Daily Attendance", Icons.Filled.Badge),
    WEEKLY_MARKS("Weekly Test Marks Entry", Icons.Filled.EditNote)
}

private data class SavedAttendanceDateItem(
    val batchId: String,
    val date: String,
    val count: Int
)

private data class SavedTestGroupItem(
    val batchId: String,
    val subject: String,
    val month: String,
    val week: Int,
    val testTitle: String,
    val maxMarks: Double,
    val count: Int
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MarksAttendanceScreen(
    data: AcademicDataState,
    onUpdateStudentAttendance: (List<StudentAttendanceRecord>) -> Unit,
    onUpdateStaffAttendance: (List<StaffAttendanceRecord>) -> Unit,
    onSaveWeeklyScores: (List<WeeklyTestScore>) -> Unit,
    onExportFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todayDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var subTab by remember { mutableStateOf(MarksAttSubTab.STUDENT_ATTENDANCE) }
    var recordsModalOpen by remember { mutableStateOf(false) }

    // Student Attendance State
    var attBatchId by remember(data.batches) {
        mutableStateOf(data.batches.firstOrNull()?.id ?: "batch-10-cbse-a")
    }
    var attDate by remember { mutableStateOf(todayDate) }
    var attDraft by remember { mutableStateOf<Map<String, StudentAttendanceStatus?>>(emptyMap()) }
    var attBanner by remember { mutableStateOf("") }

    // Staff Attendance State
    var staffDate by remember { mutableStateOf(todayDate) }
    var staffStatusDraft by remember { mutableStateOf<Map<String, StaffAttendanceStatus?>>(emptyMap()) }
    var staffRemarksDraft by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var staffBanner by remember { mutableStateOf("") }

    // Weekly Marks State
    var marksBatchId by remember(data.batches) {
        mutableStateOf(data.batches.firstOrNull()?.id ?: "batch-10-cbse-a")
    }
    var marksMonth by remember { mutableStateOf(InstituteConfig.AVAILABLE_MONTHS.last().key) }
    var marksWeek by remember { mutableIntStateOf(1) }
    var marksSubject by remember { mutableStateOf(InstituteConfig.WEEKLY_SUBJECT_SCHEDULE[1] ?: "Mathematics") }
    var maxMarksRaw by remember { mutableStateOf("20") }
    var maxMarksError by remember { mutableStateOf("") }
    var testTitle by remember { mutableStateOf("Week 1 Assessment") }
    var scoreInputs by remember { mutableStateOf<Map<String, ScoreDraftEntry>>(emptyMap()) }
    var marksSavedNotice by remember { mutableStateOf("") }

    val parsedMaxMarks = remember(maxMarksRaw) {
        val check = AcademicCalculations.validateMaxMarksInput(maxMarksRaw)
        if (check.valid && check.value != null) check.value else 20.0
    }

    val attBatchStudents = remember(data.students, attBatchId) {
        data.students.filter { it.batchId == attBatchId }
    }
    val marksBatchStudents = remember(data.students, marksBatchId) {
        data.students.filter { it.batchId == marksBatchId }
    }
    val matchingWeeklyScores = remember(data.weeklyScores, marksBatchId, marksMonth, marksWeek, marksSubject) {
        data.weeklyScores.filter {
            it.batchId == marksBatchId &&
                it.month == marksMonth &&
                it.week == marksWeek &&
                it.subject == marksSubject
        }
    }

    // Sync Student Attendance Draft
    LaunchedEffect(attBatchId, attDate, attBatchStudents, data.studentAttendance) {
        val next = mutableMapOf<String, StudentAttendanceStatus?>()
        for (st in attBatchStudents) {
            val rec = data.studentAttendance.firstOrNull {
                it.batchId == attBatchId && it.date == attDate && it.studentId == st.id
            }
            next[st.id] = rec?.status
        }
        attDraft = next
    }

    // Sync Staff Attendance Draft
    LaunchedEffect(staffDate, data.staff, data.staffAttendance) {
        val nextS = mutableMapOf<String, StaffAttendanceStatus?>()
        val nextR = mutableMapOf<String, String>()
        for (m in data.staff) {
            val rec = data.staffAttendance.firstOrNull { it.staffId == m.id && it.date == staffDate }
            nextS[m.id] = rec?.status
            nextR[m.id] = rec?.remarks ?: ""
        }
        staffStatusDraft = nextS
        staffRemarksDraft = nextR
    }

    // Sync Weekly Marks Draft
    LaunchedEffect(marksSubject, marksWeek, marksBatchId, marksMonth, marksBatchStudents, matchingWeeklyScores) {
        if (matchingWeeklyScores.isNotEmpty()) {
            maxMarksRaw = AcademicCalculations.formatMarkNumber(matchingWeeklyScores.first().maxMarks)
            maxMarksError = ""
            testTitle = matchingWeeklyScores.first().testTitle
        } else {
            testTitle = "$marksSubject · Week $marksWeek Test"
        }

        val next = mutableMapOf<String, ScoreDraftEntry>()
        for (st in marksBatchStudents) {
            val existing = matchingWeeklyScores.firstOrNull { it.studentId == st.id }
            if (existing != null) {
                next[st.id] = ScoreDraftEntry(
                    raw = if (existing.isAbsent || existing.marksScored == null) {
                        ""
                    } else {
                        AcademicCalculations.formatMarkNumber(existing.marksScored)
                    },
                    isAbsent = existing.isAbsent
                )
            } else {
                next[st.id] = ScoreDraftEntry()
            }
        }
        scoreInputs = next
    }

    val attEditCount = remember(attBatchStudents, data.studentAttendance, attDraft, attBatchId, attDate) {
        AcademicCalculations.countStudentAttendanceEdits(
            attBatchStudents, data.studentAttendance, attDraft, attBatchId, attDate
        )
    }

    val staffEditCount = remember(data.staff, data.staffAttendance, staffStatusDraft, staffRemarksDraft, staffDate) {
        AcademicCalculations.countStaffAttendanceEdits(
            data.staff, data.staffAttendance, staffStatusDraft, staffRemarksDraft, staffDate
        )
    }

    val marksHasEdits = remember(marksBatchStudents, matchingWeeklyScores, scoreInputs, testTitle, maxMarksRaw) {
        AcademicCalculations.hasWeeklyScoreEdits(
            marksBatchStudents, matchingWeeklyScores, scoreInputs, testTitle, maxMarksRaw
        )
    }

    val savedAttendanceDates = remember(data.studentAttendance) {
        data.studentAttendance
            .groupBy { it.batchId to it.date }
            .map { (key, list) -> SavedAttendanceDateItem(key.first, key.second, list.size) }
            .sortedByDescending { it.date }
    }

    val savedTestGroups = remember(data.weeklyScores) {
        data.weeklyScores
            .groupBy { listOf(it.batchId, it.subject, it.month, it.week.toString()).joinToString("|") }
            .map { (_, list) ->
                val first = list.first()
                SavedTestGroupItem(
                    batchId = first.batchId,
                    subject = first.subject,
                    month = first.month,
                    week = first.week,
                    testTitle = first.testTitle,
                    maxMarks = first.maxMarks,
                    count = list.size
                )
            }
            .sortedWith(compareByDescending<SavedTestGroupItem> { it.month }.thenByDescending { it.week })
    }

    val marksExportRows = remember(marksBatchStudents, marksMonth, data.weeklyScores, data.studentAttendance) {
        marksBatchStudents.map { st ->
            AcademicExportRow(
                performance = AcademicCalculations.computeStudentMonthlyPerformance(
                    st, "ALL", marksMonth, data.weeklyScores
                ),
                attendance = AcademicCalculations.computeStudentAttendanceSummary(
                    st.id, marksMonth, data.studentAttendance
                )
            )
        }
    }

    val marksMonthLabel = InstituteConfig.AVAILABLE_MONTHS.firstOrNull { it.key == marksMonth }?.label ?: marksMonth
    val batchOptions = remember(data.batches) { data.batches.map { SelectOption(it.id, it.name) } }

    fun saveStudentAttendance() {
        val merged = AcademicCalculations.mergeStudentAttendanceDraft(
            attBatchStudents, data.studentAttendance, attDraft, attBatchId, attDate
        )
        onUpdateStudentAttendance(merged)
        attBanner = "Saved student attendance for $attDate."
    }

    fun discardStudentAttendance() {
        val next = mutableMapOf<String, StudentAttendanceStatus?>()
        for (st in attBatchStudents) {
            next[st.id] = data.studentAttendance.firstOrNull {
                it.batchId == attBatchId && it.date == attDate && it.studentId == st.id
            }?.status
        }
        attDraft = next
        attBanner = ""
    }

    fun saveStaffAttendance() {
        val merged = AcademicCalculations.mergeStaffAttendanceDraft(
            data.staff, data.staffAttendance, staffStatusDraft, staffRemarksDraft, staffDate
        )
        onUpdateStaffAttendance(merged)
        staffBanner = "Saved staff attendance for $staffDate."
    }

    fun discardStaffAttendance() {
        val nextS = mutableMapOf<String, StaffAttendanceStatus?>()
        val nextR = mutableMapOf<String, String>()
        for (m in data.staff) {
            val rec = data.staffAttendance.firstOrNull { it.staffId == m.id && it.date == staffDate }
            nextS[m.id] = rec?.status
            nextR[m.id] = rec?.remarks ?: ""
        }
        staffStatusDraft = nextS
        staffRemarksDraft = nextR
        staffBanner = ""
    }

    fun handleMaxMarksRawChange(raw: String) {
        maxMarksRaw = raw
        val check = AcademicCalculations.validateMaxMarksInput(raw)
        if (!check.valid || check.value == null) {
            maxMarksError = check.error ?: "Invalid max marks"
            marksSavedNotice = ""
            return
        }
        maxMarksError = ""
        val nextMax = check.value
        val updatedInputs = scoreInputs.mapValues { (_, item) ->
            if (!item.isAbsent && item.raw.trim().isNotEmpty()) {
                val sc = AcademicCalculations.validateWeeklyScoreInput(item.raw, nextMax)
                item.copy(error = if (sc.valid) null else sc.error)
            } else {
                item
            }
        }
        scoreInputs = updatedInputs
        marksSavedNotice = ""
    }

    fun saveWeeklyMarks() {
        val maxCheck = AcademicCalculations.validateMaxMarksInput(maxMarksRaw)
        if (!maxCheck.valid || maxCheck.value == null) {
            maxMarksError = maxCheck.error ?: "Enter a valid maximum marks value."
            marksSavedNotice = ""
            return
        }
        val validMax = maxCheck.value
        var hasErrors = false
        val nextInputs = scoreInputs.toMutableMap()
        val newRecords = mutableListOf<WeeklyTestScore>()
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())

        for (st in marksBatchStudents) {
            val entry = nextInputs[st.id] ?: ScoreDraftEntry()
            if (entry.isAbsent) {
                newRecords.add(
                    WeeklyTestScore(
                        id = "${marksBatchId}_${marksMonth}_${marksWeek}_${st.id}",
                        studentId = st.id,
                        batchId = marksBatchId,
                        subject = marksSubject,
                        month = marksMonth,
                        week = marksWeek,
                        testTitle = testTitle.trim().ifEmpty { "Week $marksWeek Test" },
                        maxMarks = validMax,
                        marksScored = null,
                        isAbsent = true,
                        updatedAt = nowIso
                    )
                )
            } else {
                val v = AcademicCalculations.validateWeeklyScoreInput(entry.raw, validMax)
                if (!v.valid || v.value == null) {
                    hasErrors = true
                    nextInputs[st.id] = entry.copy(error = v.error)
                } else {
                    newRecords.add(
                        WeeklyTestScore(
                            id = "${marksBatchId}_${marksMonth}_${marksWeek}_${st.id}",
                            studentId = st.id,
                            batchId = marksBatchId,
                            subject = marksSubject,
                            month = marksMonth,
                            week = marksWeek,
                            testTitle = testTitle.trim().ifEmpty { "Week $marksWeek Test" },
                            maxMarks = validMax,
                            marksScored = v.value,
                            isAbsent = false,
                            updatedAt = nowIso
                        )
                    )
                }
            }
        }

        if (hasErrors) {
            scoreInputs = nextInputs
            marksSavedNotice = ""
            return
        }

        val merged = data.weeklyScores.filterNot {
            it.batchId == marksBatchId && it.month == marksMonth && it.week == marksWeek
        } + newRecords
        onSaveWeeklyScores(merged)
        marksSavedNotice = "Saved Week $marksWeek $marksSubject marks (out of ${AcademicCalculations.formatMarkNumber(validMax)}) for ${marksBatchStudents.size} students."
    }

    fun discardWeeklyMarks() {
        if (matchingWeeklyScores.isNotEmpty()) {
            maxMarksRaw = AcademicCalculations.formatMarkNumber(matchingWeeklyScores.first().maxMarks)
            testTitle = matchingWeeklyScores.first().testTitle
        } else {
            testTitle = "$marksSubject · Week $marksWeek Test"
        }
        maxMarksError = ""
        val next = mutableMapOf<String, ScoreDraftEntry>()
        for (st in marksBatchStudents) {
            val existing = matchingWeeklyScores.firstOrNull { it.studentId == st.id }
            if (existing != null) {
                next[st.id] = ScoreDraftEntry(
                    raw = if (existing.isAbsent || existing.marksScored == null) "" else AcademicCalculations.formatMarkNumber(existing.marksScored),
                    isAbsent = existing.isAbsent
                )
            } else {
                next[st.id] = ScoreDraftEntry()
            }
        }
        scoreInputs = next
        marksSavedNotice = ""
    }

    PageFlipContainer(
        targetState = subTab,
        orderProvider = { it.ordinal },
        durationMillis = 540,
        pageBackground = BrandColors.WarmParchment,
        modifier = modifier
            .fillMaxSize()
            .testTag("marks_attendance_view")
    ) { activeSubTab ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = "Marks & Attendance Entry",
                            style = MaterialTheme.typography.headlineMedium,
                            color = BrandColors.InkPrimary
                        )
                        Text(
                            text = "Publisher workspace for daily attendance registers and weekly test scores",
                            fontSize = 13.5.sp,
                            color = BrandColors.InkSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = { recordsModalOpen = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BrandColors.OutlineSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = BrandColors.CardCream,
                            contentColor = BrandColors.InkPrimary
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("view_all_records_button")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = BrandColors.Crimson, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Edit / View All Records", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // 3 Sub-Tabs
            item {
                Surface(
                    color = BrandColors.CardCream,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        MarksAttSubTab.entries.forEach { tab ->
                            val active = activeSubTab == tab
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) BrandColors.Crimson else Color.Transparent)
                                    .clickable { subTab = tab }
                                    .testTag("subtab_${tab.name.lowercase()}")
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (active) Color.White else BrandColors.InkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = tab.label,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) Color.White else BrandColors.InkPrimary
                                )
                            }
                        }
                    }
                }
            }

            // ==================== SUB-TAB 1: STUDENT ATTENDANCE ====================
            if (activeSubTab == MarksAttSubTab.STUDENT_ATTENDANCE) {
            item {
                Surface(
                    color = BrandColors.CardCream,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        CreamDropdownSelector(
                            label = "Batch",
                            selectedValue = attBatchId,
                            options = batchOptions,
                            onSelect = {
                                attBatchId = it
                                attBanner = ""
                            },
                            testTag = "att_batch_filter"
                        )
                        DatePickerField(
                            label = "Attendance Date",
                            dateString = attDate,
                            onDateSelected = {
                                attDate = it
                                attBanner = ""
                            },
                            testTag = "att_date_picker"
                        )
                        Button(
                            onClick = {
                                val next = attBatchStudents.associate { it.id to StudentAttendanceStatus.PRESENT }
                                attDraft = next
                                attBanner = ""
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.EmeraldSuccess,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("mark_all_present_button")
                        ) {
                            Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mark All Present", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        ExportBarButtons(
                            compact = true,
                            onExportPdf = {
                                val batchName = AcademicCalculations.getBatchName(data.batches, attBatchId)
                                val file = ReportExporter.exportStudentAttendancePDF(context, attBatchStudents, data.studentAttendance, batchName, attDate)
                                onExportFeedback("Exported $file")
                            },
                            onExportExcel = {
                                val batchName = AcademicCalculations.getBatchName(data.batches, attBatchId)
                                val file = ReportExporter.exportStudentAttendanceExcel(context, attBatchStudents, data.studentAttendance, batchName, attDate)
                                onExportFeedback("Exported $file")
                            },
                            onExportWord = {
                                val batchName = AcademicCalculations.getBatchName(data.batches, attBatchId)
                                val file = ReportExporter.exportStudentAttendanceWord(context, attBatchStudents, data.studentAttendance, batchName, attDate)
                                onExportFeedback("Exported $file")
                            }
                        )
                    }
                }
            }

            if (attEditCount > 0) {
                stickyHeader {
                    UnsavedChangesBar(
                        message = "$attEditCount unsaved attendance ${if (attEditCount == 1) "edit" else "edits"} for $attDate",
                        saveLabel = "Save Attendance",
                        onDiscard = ::discardStudentAttendance,
                        onSave = ::saveStudentAttendance
                    )
                }
            }

            if (attBanner.isNotEmpty()) {
                item {
                    SuccessNoticeBanner(attBanner)
                }
            }

            items(attBatchStudents, key = { it.id }) { st ->
                val status = attDraft[st.id]
                Surface(
                    color = BrandColors.CardCream,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Column {
                            Text(st.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.InkPrimary)
                            Text("Parent: ${st.parentName}", fontSize = 12.sp, color = BrandColors.InkSecondary)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StudentAttendanceStatus.entries.forEach { option ->
                                val active = status == option
                                val bgColor = when {
                                    active && option == StudentAttendanceStatus.PRESENT -> BrandColors.EmeraldSuccess
                                    active && option == StudentAttendanceStatus.ABSENT -> BrandColors.Crimson
                                    active && option == StudentAttendanceStatus.LATE -> BrandColors.AmberWarning
                                    else -> BrandColors.InputCream
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bgColor)
                                        .border(
                                            1.dp,
                                            if (active) bgColor else BrandColors.OutlineSubtle,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            attDraft = attDraft + (st.id to option)
                                            attBanner = ""
                                        }
                                        .padding(vertical = 8.dp, horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = option.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) Color.White else BrandColors.InkPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = ::saveStudentAttendance,
                    enabled = attEditCount > 0,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.Crimson,
                        contentColor = Color.White,
                        disabledContainerColor = BrandColors.InputCream,
                        disabledContentColor = BrandColors.InkMuted
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("save_student_attendance_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (attEditCount > 0) "Save Attendance ($attEditCount)" else "Attendance Saved",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // ==================== SUB-TAB 2: STAFF ATTENDANCE ====================
        if (activeSubTab == MarksAttSubTab.STAFF_ATTENDANCE) {
            item {
                Surface(
                    color = BrandColors.CardCream,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        DatePickerField(
                            label = "Staff Attendance Date",
                            dateString = staffDate,
                            onDateSelected = {
                                staffDate = it
                                staffBanner = ""
                            },
                            testTag = "staff_date_picker"
                        )
                        ExportBarButtons(
                            compact = true,
                            onExportPdf = {
                                val file = ReportExporter.exportStaffAttendancePDF(context, data.staff, data.staffAttendance, staffDate)
                                onExportFeedback("Exported $file")
                            },
                            onExportExcel = {
                                val file = ReportExporter.exportStaffAttendanceExcel(context, data.staff, data.staffAttendance, staffDate)
                                onExportFeedback("Exported $file")
                            },
                            onExportWord = {
                                val file = ReportExporter.exportStaffAttendanceWord(context, data.staff, data.staffAttendance, staffDate)
                                onExportFeedback("Exported $file")
                            }
                        )
                    }
                }
            }

            if (staffEditCount > 0) {
                stickyHeader {
                    UnsavedChangesBar(
                        message = "$staffEditCount unsaved staff attendance ${if (staffEditCount == 1) "edit" else "edits"} for $staffDate",
                        saveLabel = "Save Staff Attendance",
                        onDiscard = ::discardStaffAttendance,
                        onSave = ::saveStaffAttendance
                    )
                }
            }

            if (staffBanner.isNotEmpty()) {
                item {
                    SuccessNoticeBanner(staffBanner)
                }
            }

            items(data.staff, key = { it.id }) { member ->
                val status = staffStatusDraft[member.id]
                val remark = staffRemarksDraft[member.id] ?: ""
                Surface(
                    color = BrandColors.CardCream,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Column {
                            Text(member.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.InkPrimary)
                            Text(
                                text = "${member.id} · ${member.roleTitle} · ${member.department}",
                                fontSize = 12.sp,
                                color = BrandColors.InkSecondary
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StaffAttendanceStatus.entries.forEach { option ->
                                val active = status == option
                                val bgColor = when {
                                    active && option == StaffAttendanceStatus.PRESENT -> BrandColors.EmeraldSuccess
                                    active && option == StaffAttendanceStatus.ABSENT -> BrandColors.Crimson
                                    active && option == StaffAttendanceStatus.HALF_DAY -> BrandColors.AmberWarning
                                    else -> BrandColors.InputCream
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bgColor)
                                        .border(
                                            1.dp,
                                            if (active) bgColor else BrandColors.OutlineSubtle,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            staffStatusDraft = staffStatusDraft + (member.id to option)
                                            staffBanner = ""
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = option.shortLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) Color.White else BrandColors.InkPrimary
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = remark,
                            onValueChange = { next ->
                                staffRemarksDraft = staffRemarksDraft + (member.id to next)
                                staffBanner = ""
                            },
                            placeholder = { Text("Optional remarks (e.g., Afternoon leave, substitution note)", fontSize = 12.sp, color = BrandColors.InkMuted) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.5.sp, color = BrandColors.InkPrimary),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BrandColors.InputCream,
                                unfocusedContainerColor = BrandColors.InputCream,
                                focusedBorderColor = BrandColors.Crimson,
                                unfocusedBorderColor = BrandColors.OutlineSubtle
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = ::saveStaffAttendance,
                    enabled = staffEditCount > 0,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.Crimson,
                        contentColor = Color.White,
                        disabledContainerColor = BrandColors.InputCream,
                        disabledContentColor = BrandColors.InkMuted
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("save_staff_attendance_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (staffEditCount > 0) "Save Staff Attendance ($staffEditCount)" else "Staff Attendance Saved",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // ==================== SUB-TAB 3: WEEKLY TEST MARKS ENTRY ====================
        if (activeSubTab == MarksAttSubTab.WEEKLY_MARKS) {
            item {
                Surface(
                    color = BrandColors.CardCream,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        CreamDropdownSelector(
                            label = "Batch",
                            selectedValue = marksBatchId,
                            options = batchOptions,
                            onSelect = {
                                marksBatchId = it
                                marksSavedNotice = ""
                            }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            CreamDropdownSelector(
                                label = "Month",
                                selectedValue = marksMonth,
                                options = InstituteConfig.AVAILABLE_MONTHS.map { SelectOption(it.key, it.label) },
                                onSelect = {
                                    marksMonth = it
                                    marksSavedNotice = ""
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CreamDropdownSelector(
                                label = "Week",
                                selectedValue = marksWeek,
                                options = InstituteConfig.WEEKS.map {
                                    SelectOption(it, "Week $it (${InstituteConfig.WEEKLY_SUBJECT_SCHEDULE[it]})")
                                },
                                onSelect = { nextWeek ->
                                    marksWeek = nextWeek
                                    marksSubject = InstituteConfig.WEEKLY_SUBJECT_SCHEDULE[nextWeek] ?: "Mathematics"
                                    marksSavedNotice = ""
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        CreamDropdownSelector(
                            label = "Test Subject",
                            selectedValue = marksSubject,
                            options = InstituteConfig.DEFAULT_SUBJECTS.map { SelectOption(it, it) },
                            onSelect = {
                                marksSubject = it
                                marksSavedNotice = ""
                            }
                        )

                        OutlinedTextField(
                            value = testTitle,
                            onValueChange = {
                                testTitle = it
                                marksSavedNotice = ""
                            },
                            label = { Text("Test Topic / Title") },
                            placeholder = { Text("e.g. Quadratic Equations") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BrandColors.InputCream,
                                unfocusedContainerColor = BrandColors.InputCream,
                                focusedBorderColor = BrandColors.Crimson,
                                unfocusedBorderColor = BrandColors.OutlineStrong
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Maximum Marks (Adjustable)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.InkPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = maxMarksRaw,
                                    onValueChange = ::handleMaxMarksRawChange,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = TextStyle(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (maxMarksError.isNotEmpty()) BrandColors.CrimsonDark else BrandColors.InkPrimary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = BrandColors.InputCream,
                                        unfocusedContainerColor = BrandColors.InputCream,
                                        focusedBorderColor = BrandColors.Crimson,
                                        unfocusedBorderColor = if (maxMarksError.isNotEmpty()) BrandColors.Crimson else BrandColors.OutlineStrong
                                    ),
                                    modifier = Modifier
                                        .width(96.dp)
                                        .testTag("max_marks_input")
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    listOf(20, 25, 30, 50, 100).forEach { preset ->
                                        val isPresetActive = parsedMaxMarks == preset.toDouble() && maxMarksError.isEmpty()
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isPresetActive) BrandColors.Crimson else BrandColors.InputCream)
                                                .border(
                                                    1.dp,
                                                    if (isPresetActive) BrandColors.Crimson else BrandColors.OutlineSubtle,
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable { handleMaxMarksRawChange(preset.toString()) }
                                        ) {
                                            Text(
                                                text = preset.toString(),
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isPresetActive) Color.White else BrandColors.InkPrimary
                                            )
                                        }
                                    }
                                }
                            }
                            if (maxMarksError.isNotEmpty()) {
                                Text(
                                    text = maxMarksError,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.CrimsonDark
                                )
                            }
                        }

                        ExportBarButtons(
                            compact = true,
                            onExportPdf = {
                                val batchName = AcademicCalculations.getBatchName(data.batches, marksBatchId)
                                val file = ReportExporter.exportAcademicReportPDF(context, marksExportRows, batchName, "ALL", marksMonthLabel)
                                onExportFeedback("Exported $file")
                            },
                            onExportExcel = {
                                val batchName = AcademicCalculations.getBatchName(data.batches, marksBatchId)
                                val file = ReportExporter.exportAcademicReportExcel(context, marksExportRows, batchName, "ALL", marksMonthLabel)
                                onExportFeedback("Exported $file")
                            },
                            onExportWord = {
                                val batchName = AcademicCalculations.getBatchName(data.batches, marksBatchId)
                                val file = ReportExporter.exportAcademicReportWord(context, marksExportRows, batchName, "ALL", marksMonthLabel)
                                onExportFeedback("Exported $file")
                            }
                        )
                    }
                }
            }

            if (marksHasEdits) {
                stickyHeader {
                    UnsavedChangesBar(
                        message = "Unsaved edits for Week $marksWeek ($marksSubject)",
                        saveLabel = "Save Weekly Scores",
                        onDiscard = ::discardWeeklyMarks,
                        onSave = ::saveWeeklyMarks
                    )
                }
            }

            if (marksSavedNotice.isNotEmpty()) {
                item {
                    SuccessNoticeBanner(marksSavedNotice)
                }
            }

            items(marksBatchStudents, key = { it.id }) { st ->
                val entry = scoreInputs[st.id] ?: ScoreDraftEntry()
                val maxLabel = AcademicCalculations.formatMarkNumber(parsedMaxMarks)
                Surface(
                    color = BrandColors.CardCream,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = st.name,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.InkPrimary,
                                modifier = Modifier.weight(1f)
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = if (entry.isAbsent) "" else entry.raw,
                                    onValueChange = { raw ->
                                        val check = if (raw.trim().isEmpty()) null
                                        else AcademicCalculations.validateWeeklyScoreInput(raw, parsedMaxMarks)
                                        scoreInputs = scoreInputs + (st.id to ScoreDraftEntry(
                                            raw = raw,
                                            isAbsent = false,
                                            error = if (check == null || check.valid) null else check.error
                                        ))
                                        marksSavedNotice = ""
                                    },
                                    enabled = !entry.isAbsent,
                                    placeholder = {
                                        Text(
                                            text = if (entry.isAbsent) "Absent" else "0–$maxLabel",
                                            fontSize = 12.sp,
                                            color = BrandColors.InkMuted
                                        )
                                    },
                                    suffix = {
                                        Text(
                                            text = "/$maxLabel",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 11.5.sp,
                                            color = BrandColors.InkSecondary
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    textStyle = TextStyle(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (entry.error != null) BrandColors.CrimsonDark else BrandColors.InkPrimary
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = BrandColors.InputCream,
                                        unfocusedContainerColor = BrandColors.InputCream,
                                        disabledContainerColor = BrandColors.BorderCream,
                                        focusedBorderColor = BrandColors.Crimson,
                                        unfocusedBorderColor = if (entry.error != null) BrandColors.Crimson else BrandColors.OutlineStrong
                                    ),
                                    modifier = Modifier.width(126.dp)
                                )

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (entry.isAbsent) BrandColors.Crimson else BrandColors.InputCream)
                                        .border(
                                            1.dp,
                                            if (entry.isAbsent) BrandColors.Crimson else BrandColors.OutlineSubtle,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            val nextAbsent = !entry.isAbsent
                                            scoreInputs = scoreInputs + (st.id to ScoreDraftEntry(
                                                raw = if (nextAbsent) "" else entry.raw,
                                                isAbsent = nextAbsent,
                                                error = null
                                            ))
                                            marksSavedNotice = ""
                                        }
                                        .padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = if (entry.isAbsent) "Absent ✓" else "Absent",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (entry.isAbsent) Color.White else BrandColors.InkPrimary
                                    )
                                }
                            }
                        }
                        if (entry.error != null) {
                            Text(
                                text = entry.error,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.CrimsonDark
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = ::saveWeeklyMarks,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.Crimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("save_weekly_scores_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Weekly Scores", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        }
    }

    // Edit / View All Records Modal
    if (recordsModalOpen) {
        Dialog(
            onDismissRequest = { recordsModalOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = BrandColors.CardCream,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, BrandColors.OutlineStrong),
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .padding(vertical = 24.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Saved Attendance & Weekly Test Records",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandColors.InkPrimary
                            )
                            Text(
                                text = "Select any saved register or test to open and edit immediately",
                                fontSize = 12.sp,
                                color = BrandColors.InkSecondary
                            )
                        }
                        IconButton(onClick = { recordsModalOpen = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close saved records modal", tint = BrandColors.InkSecondary)
                        }
                    }
                    HorizontalDivider(color = BrandColors.OutlineSubtle)

                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "SAVED WEEKLY TESTS (${savedTestGroups.size})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandColors.InkSecondary
                        )
                        Surface(
                            color = BrandColors.InputCream.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                        ) {
                            Column {
                                savedTestGroups.forEachIndexed { idx, g ->
                                    if (idx > 0) HorizontalDivider(color = BrandColors.OutlineSubtle)
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                marksBatchId = g.batchId
                                                marksSubject = g.subject
                                                marksMonth = g.month
                                                marksWeek = g.week
                                                subTab = MarksAttSubTab.WEEKLY_MARKS
                                                recordsModalOpen = false
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${g.subject} · Week ${g.week} (${g.testTitle})",
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = BrandColors.InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${AcademicCalculations.getBatchName(data.batches, g.batchId)} · ${g.month} · Max ${AcademicCalculations.formatMarkNumber(g.maxMarks)}",
                                                fontSize = 11.5.sp,
                                                color = BrandColors.InkSecondary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Edit →",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandColors.CrimsonDark
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "SAVED STUDENT ATTENDANCE DATES (${savedAttendanceDates.size})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandColors.InkSecondary
                        )
                        Surface(
                            color = BrandColors.InputCream.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                        ) {
                            Column {
                                savedAttendanceDates.take(12).forEachIndexed { idx, d ->
                                    if (idx > 0) HorizontalDivider(color = BrandColors.OutlineSubtle)
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                attBatchId = d.batchId
                                                attDate = d.date
                                                subTab = MarksAttSubTab.STUDENT_ATTENDANCE
                                                recordsModalOpen = false
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = d.date,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = BrandColors.InkPrimary
                                            )
                                            Text(
                                                text = "${AcademicCalculations.getBatchName(data.batches, d.batchId)} · ${d.count} marked",
                                                fontSize = 11.5.sp,
                                                color = BrandColors.InkSecondary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Open →",
                                            fontSize = 12.sp,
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
    }
}

@Composable
private fun UnsavedChangesBar(
    message: String,
    saveLabel: String,
    onDiscard: () -> Unit,
    onSave: () -> Unit
) {
    Surface(
        color = BrandColors.CardCream,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, BrandColors.Crimson),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Text(
                text = message,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = BrandColors.InkPrimary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDiscard,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = BrandColors.InputCream,
                        contentColor = BrandColors.InkPrimary
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Discard", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onSave,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.Crimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(saveLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SuccessNoticeBanner(text: String) {
    Surface(
        color = BrandColors.InputCream,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BrandColors.EmeraldSuccess.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = BrandColors.EmeraldDark,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
