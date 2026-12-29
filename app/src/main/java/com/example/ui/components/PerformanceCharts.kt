package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.domain.MonthlyComparisonPoint
import com.example.domain.WeeklyChartPoint
import com.example.ui.theme.BrandColors
import com.example.ui.theme.MontserratFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

@Composable
fun PerformanceBarChart(
    points: List<WeeklyChartPoint>,
    modifier: Modifier = Modifier
) {
    val onDark = LocalOnDarkSurface.current
    val primaryText = if (onDark) BrandColors.PureWhite else BrandColors.InkPrimary
    val secondaryText = if (onDark) BrandColors.OnNavyMuted else BrandColors.InkSecondary
    val mutedText = if (onDark) BrandColors.OnNavyMuted.copy(alpha = 0.85f) else BrandColors.InkMuted
    val highlightText = if (onDark) BrandColors.OnNavyHighlight else BrandColors.CrimsonDark
    val absentText = if (onDark) BrandColors.OnNavyDanger else BrandColors.RedAbsentBg

    if (points.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            Text(
                text = "No weekly test scores recorded yet.",
                fontSize = 13.sp,
                color = secondaryText
            )
        }
        return
    }

    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val selectedPoint = selectedIndex?.let { points.getOrNull(it) }
    val hScroll = rememberScrollState()

    Column(modifier = modifier.fillMaxWidth()) {
        if (selectedPoint != null) {
            ChartSelectionCallout(
                title = selectedPoint.detailTitle.ifBlank { "${selectedPoint.label} · ${selectedPoint.subject}" },
                subtitle = selectedPoint.subject,
                marksLabel = if (selectedPoint.isAbsent) {
                    "Absent (0)"
                } else {
                    "${AcademicCalculations.formatMarkNumber(selectedPoint.totalScored)} / ${AcademicCalculations.formatMarkNumber(selectedPoint.totalMax)}"
                },
                percentageLabel = if (selectedPoint.isAbsent) {
                    "Absent"
                } else {
                    String.format(Locale.US, "%.2f%%", selectedPoint.avgPercentage)
                },
                isAbsent = selectedPoint.isAbsent,
                onClear = { selectedIndex = null }
            )
        } else {
            Surface(
                color = BrandColors.InputCream,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = null,
                        tint = BrandColors.CrimsonDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tap any bar below to inspect marks scored and exact percentage.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = BrandColors.InkSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            // Fixed Y-Axis column aligned to Canvas height
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.width(40.dp).padding(end = 6.dp)
            ) {
                Spacer(modifier = Modifier.height(22.dp))
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.height(180.dp)
                ) {
                    Text("100%", fontFamily = MontserratFamily, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = mutedText)
                    Text("50%", fontFamily = MontserratFamily, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = mutedText)
                    Text("0%", fontFamily = MontserratFamily, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = mutedText)
                }
            }

            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                val minSlotWidth = 60.dp
                val contentWidth = maxOf(maxWidth, minSlotWidth * points.size)
                val needsScroll = contentWidth > maxWidth

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (needsScroll) Modifier.horizontalScroll(hScroll) else Modifier)
                        .width(contentWidth)
                ) {
                    // Value labels row aligned 1:1 above each bar
                    Row(modifier = Modifier.fillMaxWidth().height(20.dp)) {
                        points.forEachIndexed { idx, pt ->
                            val isSelected = selectedIndex == idx
                            Text(
                                text = if (pt.isAbsent) "AB" else String.format(Locale.US, "%.2f%%", pt.avgPercentage),
                                fontFamily = MontserratFamily,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = when {
                                    pt.isAbsent -> absentText
                                    isSelected -> highlightText
                                    else -> primaryText
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedIndex = if (selectedIndex == idx) null else idx }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .padding(vertical = 4.dp)
                            .testTag("interactive_bar_chart_canvas")
                            .pointerInput(points) {
                                detectTapGestures { offset ->
                                    if (points.isNotEmpty() && size.width > 0) {
                                        val slotWidth = size.width.toFloat() / points.size
                                        val tapped = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                        selectedIndex = if (selectedIndex == tapped) null else tapped
                                    }
                                }
                            }
                    ) {
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                        val gridColor = if (onDark) {
                            BrandColors.WarmIvory.copy(alpha = 0.28f)
                        } else {
                            BrandColors.OutlineStrong.copy(alpha = 0.7f)
                        }

                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val y = size.height * (1f - frac)
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.5f,
                                pathEffect = if (frac > 0f) dashEffect else null
                            )
                        }

                        val slotWidth = size.width / points.size
                        val barWidth = (slotWidth * 0.46f).coerceIn(18.dp.toPx(), 42.dp.toPx())
                        val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                        points.forEachIndexed { idx, pt ->
                            val isSelected = selectedIndex == idx
                            val hasAnySelection = selectedIndex != null
                            val left = idx * slotWidth + (slotWidth - barWidth) / 2f

                            if (isSelected) {
                                drawRoundRect(
                                    color = if (onDark) BrandColors.PureWhite.copy(alpha = 0.16f) else BrandColors.AquaIce.copy(alpha = 0.52f),
                                    topLeft = Offset(idx * slotWidth + 4.dp.toPx(), 0f),
                                    size = Size(slotWidth - 8.dp.toPx(), size.height),
                                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                )
                            }

                            if (pt.isAbsent) {
                                val absentHeight = 14.dp.toPx()
                                val top = size.height - absentHeight
                                drawRoundRect(
                                    color = if (!hasAnySelection || isSelected) {
                                        if (onDark) BrandColors.OnNavyDanger else BrandColors.RedAbsentBg.copy(alpha = 0.90f)
                                    } else {
                                        BrandColors.RedAbsentBg.copy(alpha = 0.40f)
                                    },
                                    topLeft = Offset(left, top),
                                    size = Size(barWidth, absentHeight),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                            } else {
                                val pct = (pt.avgPercentage / 100.0).coerceIn(0.0, 1.0).toFloat()
                                val barHeight = size.height * pct
                                val top = size.height - barHeight
                                if (barHeight > 0f) {
                                    val barAlpha = if (!hasAnySelection || isSelected) 1f else 0.45f
                                    val barBrush = if (onDark) {
                                        if (isSelected) {
                                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                                colors = listOf(
                                                    BrandColors.OnNavyHighlight,
                                                    BrandColors.WarmIvory
                                                ),
                                                startY = top,
                                                endY = top + barHeight
                                            )
                                        } else {
                                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                                colors = listOf(
                                                    BrandColors.WarmIvory.copy(alpha = barAlpha * 0.95f),
                                                    BrandColors.SteelBlueLight.copy(alpha = barAlpha * 0.88f)
                                                ),
                                                startY = top,
                                                endY = top + barHeight
                                            )
                                        }
                                    } else if (isSelected) {
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            colors = listOf(
                                                BrandColors.Burgundy,
                                                BrandColors.OxfordNavy,
                                                BrandColors.SteelBlue
                                            ),
                                            startY = top,
                                            endY = top + barHeight
                                        )
                                    } else {
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            colors = listOf(
                                                BrandColors.OxfordNavy.copy(alpha = barAlpha),
                                                BrandColors.SteelBlue.copy(alpha = barAlpha * 0.92f)
                                            ),
                                            startY = top,
                                            endY = top + barHeight
                                        )
                                    }
                                    drawRoundRect(
                                        brush = barBrush,
                                        topLeft = Offset(left, top),
                                        size = Size(barWidth, barHeight),
                                        cornerRadius = corner
                                    )
                                    if (isSelected) {
                                        drawRoundRect(
                                            color = BrandColors.WarmIvory.copy(alpha = 0.90f),
                                            topLeft = Offset(left, top),
                                            size = Size(barWidth, barHeight),
                                            cornerRadius = corner,
                                            style = Stroke(width = 1.6.dp.toPx())
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // X-Axis Labels aligned 1:1 beneath each bar
                    Row(modifier = Modifier.fillMaxWidth()) {
                        points.forEachIndexed { idx, pt ->
                            val isSelected = selectedIndex == idx
                            Text(
                                text = pt.label,
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) highlightText else secondaryText,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 2.dp)
                                    .clickable { selectedIndex = if (selectedIndex == idx) null else idx }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            ChartLegendSwatch(color = if (onDark) BrandColors.WarmIvory else BrandColors.DeepNavy, label = "Scored %")
            ChartLegendSwatch(color = if (onDark) BrandColors.OnNavyDanger else BrandColors.RedAbsentBg, label = "AB = Absent (Counted as 0)")
        }
    }
}

@Composable
fun PerformanceProgressBarChart(
    points: List<MonthlyComparisonPoint>,
    modifier: Modifier = Modifier
) {
    val onDark = LocalOnDarkSurface.current
    val primaryText = if (onDark) BrandColors.PureWhite else BrandColors.InkPrimary
    val secondaryText = if (onDark) BrandColors.OnNavyMuted else BrandColors.InkSecondary
    val mutedText = if (onDark) BrandColors.OnNavyMuted.copy(alpha = 0.8f) else BrandColors.InkMuted
    val gainColor = if (onDark) BrandColors.OnNavySuccess else BrandColors.EmeraldDark
    val lossColor = if (onDark) BrandColors.OnNavyDanger else BrandColors.RedAbsentBg
    val highlightText = if (onDark) BrandColors.OnNavyHighlight else BrandColors.CrimsonDark

    if (points.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            Text(
                text = "No monthly comparison data available.",
                fontSize = 13.sp,
                color = secondaryText
            )
        }
        return
    }

    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    var compareMode by remember(points) { mutableStateOf(false) }
    var comparedIndices by remember(points) { mutableStateOf<Set<Int>>(emptySet()) }

    val selectedPoint = if (!compareMode) selectedIndex?.let { points.getOrNull(it) } else null
    val hScroll = rememberScrollState()

    val maxAbsDelta = points
        .filter { !it.isBaseline && !it.isAbsent }
        .maxOfOrNull { abs(it.progressDelta) }
        ?: 0.0
    val yBound = (ceil(maxAbsDelta.coerceAtLeast(10.0) / 10.0) * 10.0)
        .coerceIn(10.0, 100.0)
        .toFloat()

    fun onBarTapped(idx: Int) {
        if (compareMode) {
            comparedIndices = if (comparedIndices.contains(idx)) {
                comparedIndices - idx
            } else {
                comparedIndices + idx
            }
        } else {
            selectedIndex = if (selectedIndex == idx) null else idx
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Compare Toggle Header Row
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (compareMode) {
                    "Select 2+ month bars below to compare performance"
                } else {
                    "Monthly net change (ignores absent tests)"
                },
                fontSize = 11.5.sp,
                color = secondaryText,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = {
                    val next = !compareMode
                    compareMode = next
                    if (next) {
                        selectedIndex = null
                    } else {
                        comparedIndices = emptySet()
                    }
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    0.75.dp,
                    if (onDark) BrandColors.WarmIvory.copy(alpha = 0.45f) else BrandColors.DeepNavy.copy(alpha = 0.25f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = when {
                        compareMode && onDark -> BrandColors.Burgundy
                        compareMode -> BrandColors.DeepNavy
                        else -> BrandColors.WarmIvorySoft
                    },
                    contentColor = if (compareMode) BrandColors.PureWhite else BrandColors.OxfordNavy
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("compare_months_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CompareArrows,
                    contentDescription = "Compare months",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (compareMode) "Exit Compare" else "Compare",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (compareMode) {
            MonthComparisonPanel(
                points = points,
                comparedIndices = comparedIndices,
                onClearSelection = { comparedIndices = emptySet() }
            )
        } else if (selectedPoint != null) {
            val deltaLabel = when {
                selectedPoint.isAbsent -> "All Absent"
                selectedPoint.isBaseline -> String.format(Locale.US, "Base %.2f%%", selectedPoint.percentage)
                selectedPoint.progressDelta > 0 -> String.format(Locale.US, "+%.2f%% Improved", selectedPoint.progressDelta)
                selectedPoint.progressDelta < 0 -> String.format(Locale.US, "%.2f%% Depreciated", selectedPoint.progressDelta)
                else -> "0.00% No Change"
            }
            val subText = when {
                selectedPoint.isAbsent -> "Excluded from progress against prior attended marks"
                selectedPoint.isBaseline -> "Starting Baseline Month · Attended Avg: ${String.format(Locale.US, "%.2f%%", selectedPoint.percentage)}"
                else -> {
                    val prev = String.format(Locale.US, "%.2f%%", selectedPoint.previousPercentage ?: 0.0)
                    val curr = String.format(Locale.US, "%.2f%%", selectedPoint.percentage)
                    "Prev Attended: $prev  ->  This Month: $curr"
                }
            }
            ChartSelectionCallout(
                title = InstituteConfig.monthLabel(selectedPoint.monthKey),
                subtitle = subText,
                marksLabel = if (selectedPoint.isAbsent) {
                    "Absent (Ignored)"
                } else {
                    "${AcademicCalculations.formatMarkNumber(selectedPoint.totalScored)} / ${AcademicCalculations.formatMarkNumber(selectedPoint.totalMax)}"
                },
                percentageLabel = deltaLabel,
                isAbsent = selectedPoint.isAbsent || (!selectedPoint.isBaseline && selectedPoint.progressDelta < 0),
                isPositive = !selectedPoint.isAbsent && !selectedPoint.isBaseline && selectedPoint.progressDelta > 0,
                onClear = { selectedIndex = null }
            )
        } else {
            Surface(
                color = BrandColors.InputCream,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = null,
                        tint = BrandColors.CrimsonDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tap any bar for details, or tap Compare to contrast any months side by side.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = BrandColors.InkSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            // Fixed Y-axis on the left (+bound%, 0%, -bound%)
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.width(44.dp).padding(end = 6.dp)
            ) {
                Spacer(modifier = Modifier.height(26.dp))
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.height(188.dp)
                ) {
                    Text("+${yBound.toInt()}%", fontFamily = MontserratFamily, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = gainColor)
                    Text("0%", fontFamily = MontserratFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = primaryText)
                    Text("-${yBound.toInt()}%", fontFamily = MontserratFamily, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = lossColor)
                }
            }

            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                val minSlotWidth = 64.dp
                val contentWidth = maxOf(maxWidth, minSlotWidth * points.size)
                val needsScroll = contentWidth > maxWidth

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (needsScroll) Modifier.horizontalScroll(hScroll) else Modifier)
                        .width(contentWidth)
                ) {
                    // Clean numeric progress delta row above bars
                    Row(modifier = Modifier.fillMaxWidth().height(22.dp)) {
                        points.forEachIndexed { idx, pt ->
                            val isSelected = if (compareMode) comparedIndices.contains(idx) else selectedIndex == idx
                            val labelText = when {
                                pt.isAbsent -> "AB"
                                pt.isBaseline -> "Base"
                                pt.progressDelta > 0 -> String.format(Locale.US, "+%.2f%%", pt.progressDelta)
                                pt.progressDelta < 0 -> String.format(Locale.US, "%.2f%%", pt.progressDelta)
                                else -> "0.00%"
                            }
                            val textColor = when {
                                pt.isAbsent -> lossColor
                                pt.isBaseline -> secondaryText
                                pt.progressDelta > 0 -> gainColor
                                pt.progressDelta < 0 -> lossColor
                                else -> mutedText
                            }
                            Text(
                                text = labelText,
                                fontFamily = MontserratFamily,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                color = if (isSelected && compareMode) highlightText else textColor,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onBarTapped(idx) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(188.dp)
                            .padding(vertical = 4.dp)
                            .testTag("interactive_progress_bar_chart_canvas")
                            .pointerInput(points, compareMode) {
                                detectTapGestures { offset ->
                                    if (points.isNotEmpty() && size.width > 0) {
                                        val slotWidth = size.width.toFloat() / points.size
                                        val tapped = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                        onBarTapped(tapped)
                                    }
                                }
                            }
                    ) {
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                        val gridColor = if (onDark) BrandColors.WarmIvory.copy(alpha = 0.28f) else BrandColors.OutlineStrong.copy(alpha = 0.7f)
                        val zeroLineColor = if (onDark) BrandColors.WarmIvory.copy(alpha = 0.75f) else BrandColors.OutlineStrong
                        val zeroY = size.height / 2f

                        drawLine(
                            color = gridColor,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1.5f,
                            pathEffect = dashEffect
                        )
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.5f,
                            pathEffect = dashEffect
                        )
                        drawLine(
                            color = zeroLineColor,
                            start = Offset(0f, zeroY),
                            end = Offset(size.width, zeroY),
                            strokeWidth = 2f
                        )

                        val slotWidth = size.width / points.size
                        val barWidth = (slotWidth * 0.46f).coerceIn(18.dp.toPx(), 42.dp.toPx())
                        val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                        points.forEachIndexed { idx, pt ->
                            val isSelected = if (compareMode) comparedIndices.contains(idx) else selectedIndex == idx
                            val hasAnySelection = if (compareMode) comparedIndices.isNotEmpty() else selectedIndex != null
                            val left = idx * slotWidth + (slotWidth - barWidth) / 2f

                            if (isSelected) {
                                drawRoundRect(
                                    color = if (onDark) BrandColors.PureWhite.copy(alpha = 0.16f) else if (compareMode) BrandColors.AquaIce.copy(alpha = 0.50f) else BrandColors.AquaIceSoft,
                                    topLeft = Offset(idx * slotWidth + 4.dp.toPx(), 0f),
                                    size = Size(slotWidth - 8.dp.toPx(), size.height),
                                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                )
                            }

                            if (pt.isAbsent) {
                                val h = 10.dp.toPx()
                                drawRoundRect(
                                    color = BrandColors.RedAbsentBg.copy(alpha = if (isSelected || !hasAnySelection) 0.85f else 0.35f),
                                    topLeft = Offset(left, zeroY - h / 2f),
                                    size = Size(barWidth, h),
                                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                                )
                            } else if (pt.isBaseline) {
                                val h = 12.dp.toPx()
                                drawRoundRect(
                                    color = if (isSelected) BrandColors.InkPrimary else BrandColors.InkMuted.copy(alpha = 0.70f),
                                    topLeft = Offset(left, zeroY - h / 2f),
                                    size = Size(barWidth, h),
                                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                                )
                            } else {
                                val frac = (abs(pt.progressDelta).toFloat() / yBound).coerceIn(0f, 1f)
                                val halfH = size.height / 2f
                                val rawBarH = halfH * frac
                                val barH = if (pt.progressDelta == 0.0) 6.dp.toPx() else rawBarH.coerceAtLeast(10.dp.toPx())
                                val baseColor = when {
                                    pt.progressDelta > 0 -> BrandColors.EmeraldSuccess
                                    pt.progressDelta < 0 -> BrandColors.RedAbsentBg
                                    else -> BrandColors.InkMuted
                                }
                                val drawColor = when {
                                    isSelected -> baseColor
                                    hasAnySelection -> baseColor.copy(alpha = 0.42f)
                                    else -> baseColor
                                }
                                val topY = when {
                                    pt.progressDelta > 0 -> zeroY - barH
                                    pt.progressDelta < 0 -> zeroY
                                    else -> zeroY - barH / 2f
                                }

                                drawRoundRect(
                                    color = drawColor,
                                    topLeft = Offset(left, topY),
                                    size = Size(barWidth, barH),
                                    cornerRadius = corner
                                )
                                if (isSelected) {
                                    drawRoundRect(
                                        color = if (onDark) BrandColors.PureWhite else BrandColors.InkPrimary,
                                        topLeft = Offset(left, topY),
                                        size = Size(barWidth, barH),
                                        cornerRadius = corner,
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Month Labels beneath bars
                    Row(modifier = Modifier.fillMaxWidth()) {
                        points.forEachIndexed { idx, pt ->
                            val isSelected = if (compareMode) comparedIndices.contains(idx) else selectedIndex == idx
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 2.dp)
                                    .clickable { onBarTapped(idx) }
                            ) {
                                Text(
                                    text = pt.monthLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) highlightText else primaryText,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (pt.isAbsent) "AB" else String.format(Locale.US, "%.1f%%", pt.percentage),
                                    fontSize = 9.5.sp,
                                    color = if (pt.isAbsent) lossColor else secondaryText,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            ChartLegendSwatch(color = BrandColors.EmeraldSuccess, label = "Improved (+)")
            ChartLegendSwatch(color = if (onDark) BrandColors.OnNavyDanger else BrandColors.RedAbsentBg, label = "Depreciated (-)")
            ChartLegendSwatch(color = if (onDark) BrandColors.OnNavyMuted else BrandColors.InkMuted, label = "Baseline")
        }
    }
}

@Composable
private fun MonthComparisonPanel(
    points: List<MonthlyComparisonPoint>,
    comparedIndices: Set<Int>,
    onClearSelection: () -> Unit
) {
    val selectedList = comparedIndices
        .sorted()
        .mapNotNull { idx -> points.getOrNull(idx) }

    Surface(
        color = BrandColors.InputCream,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("month_comparison_panel")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (selectedList.size < 2) {
                        "Month Comparison (${selectedList.size}/2+ selected)"
                    } else {
                        "Direct Comparison (${selectedList.size} months)"
                    },
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandColors.InkPrimary
                )
                if (selectedList.isNotEmpty()) {
                    TextButton(
                        onClick = onClearSelection,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Clear", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.DeepNavy)
                    }
                }
            }

            if (selectedList.isEmpty()) {
                Text(
                    text = "Tap any 2 or more month bars in the chart below to compare their attended marks and percentages.",
                    fontSize = 12.sp,
                    color = BrandColors.InkSecondary
                )
            } else {
                selectedList.forEach { pt ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(BrandColors.CardCream)
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = InstituteConfig.monthLabel(pt.monthKey),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandColors.InkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (pt.isAbsent) {
                                "Absent (Ignored)"
                            } else {
                                "${AcademicCalculations.formatMarkNumber(pt.totalScored)}/${AcademicCalculations.formatMarkNumber(pt.totalMax)}"
                            },
                            fontFamily = MontserratFamily,
                            fontSize = 11.5.sp,
                            color = BrandColors.InkSecondary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (pt.isAbsent) "AB" else String.format(Locale.US, "%.2f%%", pt.percentage),
                            fontFamily = MontserratFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (pt.isAbsent) BrandColors.RedAbsentBg else BrandColors.CrimsonDark
                        )
                    }
                }

                val validAttended = selectedList.filter { !it.isAbsent }
                if (validAttended.size >= 2) {
                    val first = validAttended.first()
                    val last = validAttended.last()
                    val netDiff = AcademicCalculations.roundTo2(last.percentage - first.percentage)
                    val isGain = netDiff >= 0.0
                    val diffColor = if (isGain) BrandColors.EmeraldDark else BrandColors.RedAbsentBg
                    val diffBg = if (isGain) BrandColors.EmeraldSurface else BrandColors.RedAbsentSurface

                    HorizontalDivider(color = BrandColors.OutlineSubtle)
                    Surface(
                        color = diffBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "${first.monthLabel} (${String.format(Locale.US, "%.2f%%", first.percentage)}) -> ${last.monthLabel} (${String.format(Locale.US, "%.2f%%", last.percentage)})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.InkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (netDiff > 0) {
                                    String.format(Locale.US, "+%.2f%%", netDiff)
                                } else {
                                    String.format(Locale.US, "%.2f%%", netDiff)
                                },
                                fontFamily = MontserratFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = diffColor
                            )
                        }
                    }
                } else if (selectedList.size >= 2) {
                    Text(
                        text = "Select at least 2 months with attended tests to compute direct % change.",
                        fontSize = 11.5.sp,
                        color = BrandColors.AmberDark
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartLegendSwatch(
    color: Color,
    label: String
) {
    val onDark = LocalOnDarkSurface.current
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
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = if (onDark) BrandColors.OnNavyMuted else BrandColors.InkSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun ChartSelectionCallout(
    title: String,
    subtitle: String,
    marksLabel: String,
    percentageLabel: String,
    isAbsent: Boolean,
    isPositive: Boolean = false,
    onClear: () -> Unit
) {
    val accent = when {
        isPositive -> BrandColors.EmeraldDark
        isAbsent -> BrandColors.RedAbsentBg
        else -> BrandColors.DeepNavy
    }
    val container = when {
        isPositive -> BrandColors.EmeraldSurface
        isAbsent -> BrandColors.RedAbsentSurface
        else -> BrandColors.AquaIceSoft
    }
    val badgeBg = when {
        isPositive -> BrandColors.EmeraldSuccess
        isAbsent -> BrandColors.RedAbsentBg
        else -> BrandColors.DeepNavy
    }

    Surface(
        color = container,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_selection_callout")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandColors.InkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = BrandColors.InkSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = BrandColors.CardCream,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Marks: $marksLabel",
                            fontFamily = MontserratFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandColors.InkPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = percentageLabel,
                            fontFamily = MontserratFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onClear
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Clear selected chart point",
                    tint = BrandColors.InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
