package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MonthlyComparisonPoint
import com.example.domain.WeeklyChartPoint
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@Composable
fun PerformanceBarChart(
    points: List<WeeklyChartPoint>,
    modifier: Modifier = Modifier
) {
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
                color = BrandColors.InkSecondary
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Value labels above chart area
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp, end = 8.dp)
        ) {
            points.forEach { pt ->
                Text(
                    text = String.format(Locale.US, "%.0f%%", pt.avgPercentage),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandColors.CrimsonDark,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
        ) {
            // Y-Axis ticks
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .height(168.dp)
            ) {
                Text("100%", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = BrandColors.InkMuted)
                Text("50%", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = BrandColors.InkMuted)
                Text("0%", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = BrandColors.InkMuted)
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(vertical = 6.dp)
            ) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                val gridColor = Color(0x220F172A)

                // Horizontal gridlines at 0%, 50%, 100%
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
                val barWidth = (slotWidth * 0.48f).coerceAtMost(56.dp.toPx())
                val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                points.forEachIndexed { idx, pt ->
                    val pct = (pt.avgPercentage / 100.0).coerceIn(0.0, 1.0).toFloat()
                    val barHeight = size.height * pct
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val top = size.height - barHeight

                    if (barHeight > 0f) {
                        drawRoundRect(
                            color = BrandColors.Crimson,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // X-Axis Labels
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp, end = 8.dp)
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = BrandColors.InkSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun PerformanceLineChart(
    points: List<MonthlyComparisonPoint>,
    modifier: Modifier = Modifier
) {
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
                color = BrandColors.InkSecondary
            )
        }
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp, end = 8.dp)
        ) {
            points.forEach { pt ->
                Text(
                    text = String.format(Locale.US, "%.1f%%", pt.percentage),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandColors.CrimsonDark,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .height(168.dp)
            ) {
                Text("100%", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = BrandColors.InkMuted)
                Text("50%", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = BrandColors.InkMuted)
                Text("0%", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = BrandColors.InkMuted)
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(vertical = 8.dp)
            ) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                val gridColor = Color(0x220F172A)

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
                val coords = points.mapIndexed { idx, pt ->
                    val x = idx * slotWidth + slotWidth / 2f
                    val pct = (pt.percentage / 100.0).coerceIn(0.0, 1.0).toFloat()
                    val y = size.height * (1f - pct)
                    Offset(x, y)
                }

                if (coords.size > 1) {
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            lineTo(coords[i].x, coords[i].y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = BrandColors.Crimson,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                coords.forEach { pt ->
                    drawCircle(
                        color = BrandColors.CardCream,
                        radius = 6.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = BrandColors.Crimson,
                        radius = 4.5.dp.toPx(),
                        center = pt
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp, end = 8.dp)
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.monthLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = BrandColors.InkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
