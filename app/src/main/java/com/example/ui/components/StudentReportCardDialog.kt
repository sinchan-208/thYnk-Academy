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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.domain.StudentAttendanceSummary
import com.example.domain.StudentMonthlyPerformance
import com.example.model.Student
import com.example.ui.theme.BrandColors
import java.util.Locale

@Composable
fun StudentReportCardDialog(
    student: Student,
    batchName: String,
    monthLabel: String,
    performance: StudentMonthlyPerformance,
    attendance: StudentAttendanceSummary,
    onDismiss: () -> Unit,
    onDownloadPdf: () -> Unit
) {
    val isAllMonths = performance.month == InstituteConfig.ALL_MONTHS_KEY
    val sortedWeeks = performance.weeks.sortedWith(
        compareBy<com.example.domain.WeekScoreSlot> { it.monthKey }.thenBy { it.week }
    )
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()

    val wPeriod = 92.dp
    val wSubject = 112.dp
    val wTopic = 176.dp
    val wMax = 84.dp
    val wScored = 96.dp
    val wPct = 96.dp

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ObsidianChromeOpaqueMatteCard(
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 14.dp,
            borderWidth = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 760.dp)
                .testTag("student_report_card_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Institute Logo & Report Card Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(com.example.ui.theme.ObsidianChrome.darkChromeMatteGradient(alpha = 1.0f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Surface(
                            color = BrandColors.PureWhite,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            InstituteLogoImage(
                                modifier = Modifier
                                    .height(44.dp)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = InstituteConfig.INSTITUTE_NAME,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandColors.PureWhite
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Official Student Academic Report Card",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = BrandColors.AquaIce
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close report card",
                                tint = BrandColors.PureWhite
                            )
                        }
                    }
                }

                // Scrollable Body
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(vScroll)
                        .padding(16.dp)
                ) {
                    // Clean Student Metadata Box (No Parent Name)
                    Surface(
                        color = BrandColors.InputCream,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = student.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandColors.RoyalNavy
                            )
                            Text(
                                text = "User ID: ${student.id}",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.RoyalNavy
                            )
                            Text(
                                text = "Batch: $batchName",
                                fontSize = 12.5.sp,
                                color = BrandColors.InkSecondary
                            )
                            if (student.schoolName.isNotBlank()) {
                                Text(
                                    text = "School: ${student.schoolName}",
                                    fontSize = 12.5.sp,
                                    color = BrandColors.InkSecondary
                                )
                            }
                            Text(
                                text = "Report Period: $monthLabel",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = BrandColors.RoyalNavy
                            )
                        }
                    }

                    // Dual Average & Summary KPIs
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                    ) {
                        ReportMetricTile(
                            title = "Cumulative Score",
                            value = if (performance.recordedWeeksCount == 0) {
                                "—"
                            } else {
                                "${AcademicCalculations.formatMarkNumber(performance.monthlyTotalScored)} / ${AcademicCalculations.formatMarkNumber(performance.monthlyTotalMax)}"
                            },
                            subtitle = String.format(Locale.US, "Overall: %.2f%%", performance.monthlyPercentage),
                            accentColor = BrandColors.RoyalNavy,
                            modifier = Modifier.weight(1f)
                        )
                        ReportMetricTile(
                            title = "Attendance",
                            value = String.format(Locale.US, "%.2f%%", attendance.attendancePercentage),
                            subtitle = "${attendance.daysPresent}P · ${attendance.daysLate}L · ${attendance.daysAbsent}A (${attendance.totalWorkingDays} days)",
                            accentColor = BrandColors.EmeraldDark,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                    ) {
                        ReportMetricTile(
                            title = "Overall Average",
                            value = if (performance.recordedWeeksCount == 0) {
                                "—"
                            } else {
                                "${AcademicCalculations.formatMarkNumber(performance.overallAverageMarks)} / test"
                            },
                            subtitle = "Absent counted as 0 (${performance.recordedWeeksCount} tests)",
                            accentColor = BrandColors.RoyalNavy,
                            modifier = Modifier.weight(1f)
                        )
                        ReportMetricTile(
                            title = "Test Average Excluding Absent Days",
                            value = if (performance.attendedCount == 0) {
                                "—"
                            } else {
                                "${AcademicCalculations.formatMarkNumber(performance.averageExcludingAbsent)} / test"
                            },
                            subtitle = "${performance.attendedCount} attended tests",
                            accentColor = BrandColors.EmeraldDark,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Report Table with Visible Grid & Centered Columns (Subject, Max Marks, Marks Scored, Percentage)
                    if (sortedWeeks.isEmpty()) {
                        Surface(
                            color = BrandColors.InputCream,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No tests recorded for $monthLabel.",
                                fontSize = 13.sp,
                                color = BrandColors.InkSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, BrandColors.RoyalNavy, RoundedCornerShape(12.dp))
                                .horizontalScroll(hScroll)
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(IntrinsicSize.Max)
                                    .background(BrandColors.RoyalNavy)
                            ) {
                                ReportHeaderCell("Period", wPeriod, TextAlign.Start)
                                ReportVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                                ReportHeaderCell("Subject", wSubject, TextAlign.Center)
                                ReportVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                                ReportHeaderCell("Test Topic", wTopic, TextAlign.Start)
                                ReportVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                                ReportHeaderCell("Max Marks", wMax, TextAlign.Center)
                                ReportVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                                ReportHeaderCell("Marks Scored", wScored, TextAlign.Center)
                                ReportVDivider(BrandColors.AquaIce.copy(alpha = 0.32f))
                                ReportHeaderCell("Percentage", wPct, TextAlign.Center)
                            }
                            HorizontalDivider(thickness = 1.dp, color = BrandColors.RoyalNavy)

                            sortedWeeks.forEachIndexed { idx, w ->
                                val wkLabel = if (isAllMonths && w.monthKey.isNotBlank()) {
                                    val mCode = InstituteConfig.AVAILABLE_MONTHS.firstOrNull { it.key == w.monthKey }?.shortCode
                                        ?: w.monthKey
                                    "$mCode · T${w.week}"
                                } else {
                                    "Week ${w.week}"
                                }
                                val rowBg = when {
                                    w.isAbsent -> BrandColors.RedAbsentSurface.copy(alpha = 0.7f)
                                    idx % 2 == 1 -> BrandColors.InputCream.copy(alpha = 0.65f)
                                    else -> BrandColors.CardCream
                                }
                                Row(
                                    modifier = Modifier
                                        .height(IntrinsicSize.Max)
                                        .background(rowBg)
                                ) {
                                    ReportBodyCell(wkLabel, wPeriod, TextAlign.Start, FontWeight.SemiBold, BrandColors.RoyalNavy)
                                    ReportVDivider(BrandColors.RoyalNavy)
                                    ReportBodyCell(w.subject, wSubject, TextAlign.Center, FontWeight.SemiBold, BrandColors.RoyalNavy)
                                    ReportVDivider(BrandColors.RoyalNavy)
                                    ReportBodyCell(w.testTitle, wTopic, TextAlign.Start, FontWeight.Normal, BrandColors.RoyalNavy)
                                    ReportVDivider(BrandColors.RoyalNavy)
                                    ReportBodyCell(
                                        text = if (w.hasRecord) AcademicCalculations.formatMarkNumber(w.maxMarks) else "—",
                                        width = wMax,
                                        textAlign = TextAlign.Center,
                                        fontWeight = FontWeight.Normal,
                                        textColor = BrandColors.InkSecondary
                                    )
                                    ReportVDivider(BrandColors.RoyalNavy)
                                    ReportBodyCell(
                                        text = when {
                                            w.isAbsent -> "Absent"
                                            w.hasRecord -> AcademicCalculations.formatMarkNumber(w.marksScored)
                                            else -> "—"
                                        },
                                        width = wScored,
                                        textAlign = TextAlign.Center,
                                        fontWeight = FontWeight.Bold,
                                        textColor = if (w.isAbsent) BrandColors.RedAbsentBg else BrandColors.RoyalNavy
                                    )
                                    ReportVDivider(BrandColors.RoyalNavy)
                                    ReportBodyCell(
                                        text = when {
                                            w.isAbsent -> "Absent"
                                            w.percentage != null -> String.format(Locale.US, "%.2f%%", w.percentage)
                                            else -> "—"
                                        },
                                        width = wPct,
                                        textAlign = TextAlign.Center,
                                        fontWeight = FontWeight.Bold,
                                        textColor = if (w.isAbsent) BrandColors.RedAbsentBg else BrandColors.RoyalNavy
                                    )
                                }
                                HorizontalDivider(thickness = 1.dp, color = BrandColors.RoyalNavy)
                            }

                            // Summary Row
                            Row(
                                modifier = Modifier
                                    .height(IntrinsicSize.Max)
                                    .background(BrandColors.AquaIceSoft)
                            ) {
                                ReportBodyCell("TOTAL", wPeriod, TextAlign.Start, FontWeight.Bold, BrandColors.RoyalNavy)
                                ReportVDivider(BrandColors.RoyalNavy)
                                ReportBodyCell("${performance.attendedCount}/${performance.recordedWeeksCount}", wSubject, TextAlign.Center, FontWeight.Bold, BrandColors.RoyalNavy)
                                ReportVDivider(BrandColors.RoyalNavy)
                                ReportBodyCell(
                                    text = if (performance.absentCount > 0) "${performance.absentCount} absent counted as 0" else "All tests attended",
                                    width = wTopic,
                                    textAlign = TextAlign.Start,
                                    fontWeight = FontWeight.Medium,
                                    textColor = BrandColors.InkSecondary
                                )
                                ReportVDivider(BrandColors.RoyalNavy)
                                ReportBodyCell(
                                    text = if (performance.recordedWeeksCount == 0) "—" else AcademicCalculations.formatMarkNumber(performance.monthlyTotalMax),
                                    width = wMax,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.Bold,
                                    textColor = BrandColors.InkSecondary
                                )
                                ReportVDivider(BrandColors.RoyalNavy)
                                ReportBodyCell(
                                    text = if (performance.recordedWeeksCount == 0) "—" else AcademicCalculations.formatMarkNumber(performance.monthlyTotalScored),
                                    width = wScored,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.Bold,
                                    textColor = BrandColors.RoyalNavy
                                )
                                ReportVDivider(BrandColors.RoyalNavy)
                                ReportBodyCell(
                                    text = if (performance.recordedWeeksCount == 0) "—" else String.format(Locale.US, "%.2f%%", performance.monthlyPercentage),
                                    width = wPct,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.Bold,
                                    textColor = BrandColors.RoyalNavy
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = BrandColors.OutlineSubtle)

                // Footer Buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, BrandColors.RoyalNavy.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .weight(0.38f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Close", fontWeight = FontWeight.SemiBold, color = BrandColors.RoyalNavy)
                    }
                    Button(
                        onClick = onDownloadPdf,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandColors.RoyalNavy,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(0.62f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("dialog_download_report_card_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Download Student Report Card",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMetricTile(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = BrandColors.InputCream,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxHeight()
                .padding(10.dp)
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                color = BrandColors.RoyalNavy
            )
            Text(
                text = value,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                lineHeight = 13.5.sp,
                color = BrandColors.InkSecondary
            )
        }
    }
}

@Composable
private fun ReportVDivider(color: Color) {
    VerticalDivider(
        thickness = 1.dp,
        color = color,
        modifier = Modifier.fillMaxHeight()
    )
}

@Composable
private fun ReportHeaderCell(
    text: String,
    width: Dp,
    textAlign: TextAlign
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
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = textAlign
        )
    }
}

@Composable
private fun ReportBodyCell(
    text: String,
    width: Dp,
    textAlign: TextAlign,
    fontWeight: FontWeight,
    textColor: Color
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
            .padding(horizontal = 8.dp, vertical = 9.dp)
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
