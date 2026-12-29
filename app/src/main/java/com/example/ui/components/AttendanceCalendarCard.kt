package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.InstituteConfig
import com.example.domain.StudentAttendanceSummary
import com.example.model.StudentAttendanceRecord
import com.example.model.StudentAttendanceStatus
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceCalendarCard(
    selectedMonthFilter: String,
    monthLabel: String,
    records: List<StudentAttendanceRecord>,
    summary: StudentAttendanceSummary,
    modifier: Modifier = Modifier
) {
    val availableMonths = remember(records, selectedMonthFilter) {
        if (selectedMonthFilter != InstituteConfig.ALL_MONTHS_KEY) {
            listOf(selectedMonthFilter)
        } else {
            val fromRecords = records
                .mapNotNull { rec ->
                    if (rec.date.length >= 7 && rec.date[4] == '-') rec.date.substring(0, 7) else null
                }
                .distinct()
                .sortedDescending()
            fromRecords.ifEmpty { listOf(InstituteConfig.AVAILABLE_MONTHS.last().key) }
        }
    }

    var activeCalendarMonth by remember(selectedMonthFilter, availableMonths) {
        mutableStateOf(availableMonths.first())
    }
    var selectedDate by remember(activeCalendarMonth) { mutableStateOf<String?>(null) }

    val recordByDate = remember(records) {
        records.associateBy { it.date }
    }

    val calendarCells = remember(activeCalendarMonth) {
        buildMonthCalendarCells(activeCalendarMonth)
    }

    val monthDisplayTitle = remember(activeCalendarMonth) {
        formatYearMonthTitle(activeCalendarMonth)
    }

    ObsidianChromeMatteCard(
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 4.dp,
        borderWidth = 0.75.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("attendance_calendar_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Daily Attendance Calendar",
                style = MaterialTheme.typography.titleMedium,
                color = BrandColors.PureWhite
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "$monthLabel:",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = BrandColors.WarmIvory,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Present: ${summary.daysPresent}  ·  Late: ${summary.daysLate}  ·  Absent: ${summary.daysAbsent}",
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = BrandColors.OnNavyMuted,
                maxLines = 1,
                softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Compact Single-Line Unhighlighted Color Legends
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("attendance_calendar_legend")
            ) {
                CalendarLegendItem(
                    swatchColor = BrandColors.EmeraldSuccess,
                    label = "Green - Present"
                )
                CalendarLegendItem(
                    swatchColor = BrandColors.RedAbsentBg,
                    label = "Red - Absent"
                )
                CalendarLegendItem(
                    swatchColor = BrandColors.AmberWarning,
                    label = "Yellow - Late"
                )
            }

            if (availableMonths.size > 1) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    availableMonths.forEach { ym ->
                        val active = ym == activeCalendarMonth
                        val chipLabel = formatYearMonthShort(ym)
                        Surface(
                            color = if (active) BrandColors.Crimson else BrandColors.InputCream,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { activeCalendarMonth = ym }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = chipLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) Color.White else BrandColors.InkPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                color = BrandColors.WarmIvorySoft.copy(alpha = 0.94f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = monthDisplayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = BrandColors.InkPrimary,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    // Day-of-week header
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { dow ->
                            Text(
                                text = dow,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandColors.InkSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = BrandColors.OutlineSubtle)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Calendar weeks (7 columns)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        calendarCells.chunked(7).forEach { weekCells ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                weekCells.forEach { cell ->
                                    if (cell == null) {
                                        Spacer(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                        )
                                    } else {
                                        val rec = recordByDate[cell.isoDate]
                                        val isSelected = selectedDate == cell.isoDate
                                        val bgColor = when (rec?.status) {
                                            StudentAttendanceStatus.PRESENT -> BrandColors.EmeraldSuccess
                                            StudentAttendanceStatus.ABSENT -> BrandColors.RedAbsentBg
                                            StudentAttendanceStatus.LATE -> BrandColors.AmberWarning
                                            null -> BrandColors.CardCream
                                        }
                                        val textColor = when (rec?.status) {
                                            StudentAttendanceStatus.PRESENT,
                                            StudentAttendanceStatus.ABSENT -> Color.White
                                            StudentAttendanceStatus.LATE -> BrandColors.AmberOnFill
                                            null -> BrandColors.InkMuted
                                        }
                                        val borderColor = when {
                                            isSelected -> BrandColors.InkPrimary
                                            rec == null -> BrandColors.OutlineSubtle
                                            else -> bgColor
                                        }

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(bgColor)
                                                .then(
                                                    if (isSelected) {
                                                        Modifier.border(
                                                            width = 1.8.dp,
                                                            color = BrandColors.InkPrimary,
                                                            shape = RoundedCornerShape(10.dp)
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .clickable {
                                                    selectedDate = if (selectedDate == cell.isoDate) null else cell.isoDate
                                                }
                                        ) {
                                            Text(
                                                text = cell.dayOfMonth.toString(),
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 12.sp,
                                                fontWeight = if (rec != null) FontWeight.Bold else FontWeight.Medium,
                                                color = textColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            selectedDate?.let { picked ->
                val rec = recordByDate[picked]
                Spacer(modifier = Modifier.height(10.dp))
                val badgeBg = when (rec?.status) {
                    StudentAttendanceStatus.PRESENT -> BrandColors.EmeraldSurface
                    StudentAttendanceStatus.ABSENT -> BrandColors.RedAbsentSurface
                    StudentAttendanceStatus.LATE -> BrandColors.YellowLateSurface
                    null -> BrandColors.InputCream
                }
                val badgeFg = when (rec?.status) {
                    StudentAttendanceStatus.PRESENT -> BrandColors.EmeraldDark
                    StudentAttendanceStatus.ABSENT -> BrandColors.RedAbsentBg
                    StudentAttendanceStatus.LATE -> BrandColors.AmberDark
                    null -> BrandColors.InkSecondary
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = picked,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandColors.InkPrimary
                        )
                        Text(
                            text = rec?.status?.label ?: "No class attendance recorded",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                }
            }

            if (records.isEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "No attendance entries recorded for $monthLabel.",
                    fontSize = 12.5.sp,
                    color = BrandColors.OnNavyMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun CalendarLegendItem(
    swatchColor: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(swatchColor)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = BrandColors.OnNavyMuted,
            maxLines = 1
        )
    }
}

private data class CalendarDayCell(
    val dayOfMonth: Int,
    val isoDate: String
)

private fun buildMonthCalendarCells(yearMonth: String): List<CalendarDayCell?> {
    val parts = yearMonth.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val month = (parts.getOrNull(1)?.toIntOrNull() ?: 12).coerceIn(1, 12)

    val cal = Calendar.getInstance(Locale.US).apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val leadingBlanks = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

    val list = mutableListOf<CalendarDayCell?>()
    repeat(leadingBlanks) { list.add(null) }
    val ymPrefix = String.format(Locale.US, "%04d-%02d", year, month)
    for (day in 1..daysInMonth) {
        list.add(
            CalendarDayCell(
                dayOfMonth = day,
                isoDate = "$ymPrefix-${day.toString().padStart(2, '0')}"
            )
        )
    }
    while (list.size % 7 != 0) {
        list.add(null)
    }
    return list
}

private fun formatYearMonthTitle(yearMonth: String): String {
    return try {
        val inFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val outFmt = SimpleDateFormat("MMMM yyyy", Locale.US)
        val date = inFmt.parse(yearMonth)
        if (date != null) outFmt.format(date) else yearMonth
    } catch (_: Exception) {
        yearMonth
    }
}

private fun formatYearMonthShort(yearMonth: String): String {
    return try {
        val inFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val outFmt = SimpleDateFormat("MMM yyyy", Locale.US)
        val date = inFmt.parse(yearMonth)
        if (date != null) outFmt.format(date) else yearMonth
    } catch (_: Exception) {
        yearMonth
    }
}
