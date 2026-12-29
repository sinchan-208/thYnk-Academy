package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.domain.StudentAttendanceSummary
import com.example.domain.StudentMonthlyPerformance
import com.example.ui.theme.BrandColors
import com.example.ui.theme.MontserratFamily
import java.util.Locale

@Composable
fun StudentReportTableCard(
    performance: StudentMonthlyPerformance,
    attendance: StudentAttendanceSummary,
    monthLabel: String,
    scheduleHeading: String,
    modifier: Modifier = Modifier
) {
    val isAllMonths = performance.month == InstituteConfig.ALL_MONTHS_KEY
    val scrollState = rememberScrollState()

    val wPeriod = 98.dp
    val wSubject = 114.dp
    val wTitle = 186.dp
    val wMarks = 86.dp
    val wMax = 76.dp
    val wPct = 98.dp
    val wStatus = 96.dp

    ObsidianChromeMatteCard(
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 4.dp,
        borderWidth = 0.75.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("student_report_table_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Complete Student Test Report Table",
                style = MaterialTheme.typography.titleMedium,
                color = BrandColors.PureWhite
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (performance.weeks.isEmpty()) {
                Surface(
                    color = BrandColors.InputCream,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No test scores recorded for $monthLabel yet.",
                        fontSize = 13.sp,
                        color = BrandColors.InkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 12.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, BrandColors.OutlineStrong, RoundedCornerShape(12.dp))
                        .horizontalScroll(scrollState)
                ) {
                    // Header Row with Deep Midnight Navy and Aqua Ice crisp dividers
                    Row(
                        modifier = Modifier
                            .height(IntrinsicSize.Max)
                            .background(com.example.ui.theme.ObsidianChrome.chromeBarGradient())
                    ) {
                        TableHeaderCell("Period", wPeriod, TextAlign.Start)
                        GridVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                        TableHeaderCell("Subject", wSubject, TextAlign.Center)
                        GridVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                        TableHeaderCell("Test Title", wTitle, TextAlign.Start)
                        GridVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                        TableHeaderCell("Marks Scored", wMarks, TextAlign.Center)
                        GridVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                        TableHeaderCell("Max Marks", wMax, TextAlign.Center)
                        GridVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                        TableHeaderCell("Percentage", wPct, TextAlign.Center)
                        GridVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                        TableHeaderCell("Status", wStatus, TextAlign.Center)
                    }

                    HorizontalDivider(thickness = 1.dp, color = BrandColors.OutlineStrong)

                    val sortedWeeks = performance.weeks.sortedWith(
                        compareBy<com.example.domain.WeekScoreSlot> { it.monthKey }.thenBy { it.week }
                    )
                    sortedWeeks.forEachIndexed { idx, w ->
                        val periodLabel = if (isAllMonths && w.monthKey.isNotBlank()) {
                            val mShort = InstituteConfig.AVAILABLE_MONTHS.firstOrNull { it.key == w.monthKey }?.shortCode
                                ?: w.monthKey
                            "$mShort · T${w.week}"
                        } else {
                            "Week ${w.week}"
                        }
                        val rowBg = when {
                            w.isAbsent -> BrandColors.RedAbsentSurface.copy(alpha = 0.7f)
                            idx % 2 == 1 -> BrandColors.InputCream.copy(alpha = 0.65f)
                            else -> BrandColors.CardCream
                        }
                        val marksText = when {
                            w.isAbsent -> "Absent"
                            w.hasRecord -> AcademicCalculations.formatMarkNumber(w.marksScored)
                            else -> "—"
                        }
                        val maxText = if (w.hasRecord) {
                            AcademicCalculations.formatMarkNumber(w.maxMarks)
                        } else {
                            "—"
                        }
                        val pctText = when {
                            w.isAbsent -> "Absent"
                            w.percentage != null -> String.format(Locale.US, "%.2f%%", w.percentage)
                            else -> "—"
                        }
                        val statusText = when {
                            w.isAbsent -> "Absent"
                            w.hasRecord -> "Present"
                            else -> "Pending"
                        }

                        Row(
                            modifier = Modifier
                                .height(IntrinsicSize.Max)
                                .background(rowBg)
                        ) {
                            TableBodyCell(
                                text = periodLabel,
                                width = wPeriod,
                                textAlign = TextAlign.Start,
                                fontWeight = FontWeight.SemiBold,
                                textColor = BrandColors.InkPrimary
                            )
                            GridVDivider(BrandColors.OutlineStrong)
                            TableBodyCell(
                                text = w.subject,
                                width = wSubject,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.SemiBold,
                                textColor = BrandColors.CrimsonDark
                            )
                            GridVDivider(BrandColors.OutlineStrong)
                            TableBodyCell(
                                text = w.testTitle,
                                width = wTitle,
                                textAlign = TextAlign.Start,
                                textColor = BrandColors.InkPrimary
                            )
                            GridVDivider(BrandColors.OutlineStrong)
                            TableBodyCell(
                                text = marksText,
                                width = wMarks,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,
                                textColor = if (w.isAbsent) BrandColors.RedAbsentBg else BrandColors.InkPrimary
                            )
                            GridVDivider(BrandColors.OutlineStrong)
                            TableBodyCell(
                                text = maxText,
                                width = wMax,
                                textAlign = TextAlign.Center,
                                textColor = BrandColors.InkSecondary
                            )
                            GridVDivider(BrandColors.OutlineStrong)
                            TableBodyCell(
                                text = pctText,
                                width = wPct,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,
                                textColor = if (w.isAbsent) BrandColors.RedAbsentBg else BrandColors.CrimsonDark
                            )
                            GridVDivider(BrandColors.OutlineStrong)
                            TableStatusCell(
                                status = statusText,
                                isAbsent = w.isAbsent,
                                isPresent = w.hasRecord && !w.isAbsent,
                                width = wStatus
                            )
                        }
                        HorizontalDivider(thickness = 1.dp, color = BrandColors.OutlineStrong)
                    }

                    // Summary Footer Row (Absent counted as 0 in total & percentage)
                    val totalScoredText = if (performance.recordedWeeksCount == 0) {
                        "—"
                    } else {
                        AcademicCalculations.formatMarkNumber(performance.monthlyTotalScored)
                    }
                    val totalMaxText = if (performance.recordedWeeksCount == 0) {
                        "—"
                    } else {
                        AcademicCalculations.formatMarkNumber(performance.monthlyTotalMax)
                    }
                    val overallPctText = if (performance.recordedWeeksCount == 0) {
                        "—"
                    } else {
                        String.format(Locale.US, "%.2f%%", performance.monthlyPercentage)
                    }

                    Row(
                        modifier = Modifier
                            .height(IntrinsicSize.Max)
                            .background(BrandColors.AquaIceSoft)
                    ) {
                        TableBodyCell(
                            text = "TOTAL",
                            width = wPeriod,
                            textAlign = TextAlign.Start,
                            fontWeight = FontWeight.Bold,
                            textColor = BrandColors.InkPrimary
                        )
                        GridVDivider(BrandColors.OutlineStrong)
                        TableBodyCell(
                            text = "${performance.attendedCount}/${performance.recordedWeeksCount}",
                            width = wSubject,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            textColor = BrandColors.InkPrimary
                        )
                        GridVDivider(BrandColors.OutlineStrong)
                        TableBodyCell(
                            text = if (performance.absentCount > 0) {
                                "${performance.absentCount} absent counted as 0"
                            } else {
                                "All recorded tests attended"
                            },
                            width = wTitle,
                            textAlign = TextAlign.Start,
                            fontWeight = FontWeight.Medium,
                            textColor = BrandColors.InkSecondary
                        )
                        GridVDivider(BrandColors.OutlineStrong)
                        TableBodyCell(
                            text = totalScoredText,
                            width = wMarks,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            textColor = BrandColors.InkPrimary
                        )
                        GridVDivider(BrandColors.OutlineStrong)
                        TableBodyCell(
                            text = totalMaxText,
                            width = wMax,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            textColor = BrandColors.InkSecondary
                        )
                        GridVDivider(BrandColors.OutlineStrong)
                        TableBodyCell(
                            text = overallPctText,
                            width = wPct,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            textColor = BrandColors.CrimsonDark
                        )
                        GridVDivider(BrandColors.OutlineStrong)
                        TableBodyCell(
                            text = String.format(Locale.US, "Att %.2f%%", attendance.attendancePercentage),
                            width = wStatus,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            textColor = BrandColors.EmeraldDark
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Symmetrical Dual Averages Summary Box
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                ) {
                    ReportAverageStatCard(
                        title = "Overall Average",
                        value = if (performance.recordedWeeksCount == 0) {
                            "—"
                        } else {
                            "${AcademicCalculations.formatMarkNumber(performance.overallAverageMarks)} / test"
                        },
                        caption = "Includes absent as 0\n(${performance.recordedWeeksCount} tests)",
                        valueColor = BrandColors.PureWhite,
                        accentColor = BrandColors.OceanTeal,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    ReportAverageStatCard(
                        title = "Test Average Excluding Absent Days",
                        value = if (performance.attendedCount == 0) {
                            "—"
                        } else {
                            "${AcademicCalculations.formatMarkNumber(performance.averageExcludingAbsent)} / test"
                        },
                        caption = if (performance.attendedCount == 0) {
                            "0 tests attended\n(${performance.recordedWeeksCount} total)"
                        } else {
                            "Across ${performance.attendedCount}\nattended tests"
                        },
                        valueColor = BrandColors.AquaIce,
                        accentColor = BrandColors.AquaIce,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportAverageStatCard(
    title: String,
    value: String,
    caption: String,
    valueColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = BrandColors.DeepNavy,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 46.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = MontserratFamily,
                    fontSize = 11.sp,
                    lineHeight = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandColors.AquaIce,
                    textAlign = TextAlign.Center,
                    maxLines = 3
                )
            }

            HorizontalDivider(
                color = BrandColors.AquaIce.copy(alpha = 0.35f),
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .fillMaxWidth(0.55f)
            )

            Text(
                text = value,
                fontFamily = MontserratFamily,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = caption,
                fontFamily = MontserratFamily,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = BrandColors.PureWhite.copy(alpha = 0.80f),
                textAlign = TextAlign.Center,
                minLines = 2,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun GridVDivider(color: Color) {
    VerticalDivider(
        thickness = 1.dp,
        color = color,
        modifier = Modifier.fillMaxHeight()
    )
}

@Composable
private fun TableHeaderCell(
    text: String,
    width: Dp,
    textAlign: TextAlign = TextAlign.Start
) {
    val contentAlignment = when (textAlign) {
        TextAlign.Center -> Alignment.Center
        TextAlign.End -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    Box(
        contentAlignment = contentAlignment,
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = textAlign
        )
    }
}

@Composable
private fun TableBodyCell(
    text: String,
    width: Dp,
    textAlign: TextAlign = TextAlign.Start,
    fontWeight: FontWeight = FontWeight.Normal,
    textColor: Color = BrandColors.InkPrimary
) {
    val contentAlignment = when (textAlign) {
        TextAlign.Center -> Alignment.Center
        TextAlign.End -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    Box(
        contentAlignment = contentAlignment,
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = fontWeight,
            color = textColor,
            textAlign = textAlign
        )
    }
}

@Composable
private fun TableStatusCell(
    status: String,
    isAbsent: Boolean,
    isPresent: Boolean,
    width: Dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        val bg = when {
            isAbsent -> BrandColors.RedAbsentSurface
            isPresent -> BrandColors.EmeraldSurface
            else -> BrandColors.InputCream
        }
        val fg = when {
            isAbsent -> BrandColors.RedAbsentBg
            isPresent -> BrandColors.EmeraldDark
            else -> BrandColors.InkMuted
        }
        Surface(
            color = bg,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = status,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}
