package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MonthlyComparisonPoint
import com.example.domain.WeeklyChartPoint
import com.example.ui.components.ObsidianChromeDarkCard
import com.example.ui.components.ObsidianChromeMatteCard
import com.example.ui.components.PerformanceBarChart
import com.example.ui.components.PerformanceProgressBarChart
import com.example.ui.theme.BrandColors
import com.example.ui.theme.MontserratFamily
import com.example.ui.theme.ObsidianChrome

@Composable
internal fun KpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    smallValueText: Boolean = false
) {
    ObsidianChromeDarkCard(
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 5.dp,
        borderWidth = 0.75.dp,
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxHeight()
                .padding(14.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = BrandColors.AlabasterGrey
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column {
                Text(
                    text = value,
                    fontFamily = MontserratFamily,
                    fontSize = if (smallValueText) 15.5.sp else 19.sp,
                    lineHeight = if (smallValueText) 20.sp else 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = valueColor
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = BrandColors.PureWhite.copy(alpha = 0.84f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ChartCard(
    subtitle: String,
    showWeeklyChart: Boolean,
    onToggleChart: (Boolean) -> Unit,
    weeklyLabel: String,
    monthlyLabel: String,
    weeklyData: List<WeeklyChartPoint>,
    monthlyData: List<MonthlyComparisonPoint>
) {
    ObsidianChromeMatteCard(
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 4.dp,
        borderWidth = 0.75.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Performance Trend Chart",
                style = MaterialTheme.typography.titleMedium,
                color = BrandColors.PureWhite
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = BrandColors.OnNavyMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BrandColors.PureWhite.copy(alpha = 0.14f))
                    .padding(4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (showWeeklyChart) {
                                Modifier.background(BrandColors.WarmIvory)
                            } else {
                                Modifier.background(Color.Transparent)
                            }
                        )
                        .clickable { onToggleChart(true) }
                        .padding(vertical = 8.dp, horizontal = 10.dp)
                ) {
                    Text(
                        text = weeklyLabel,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (showWeeklyChart) BrandColors.OxfordNavy else BrandColors.WarmIvory
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (!showWeeklyChart) {
                                Modifier.background(BrandColors.WarmIvory)
                            } else {
                                Modifier.background(Color.Transparent)
                            }
                        )
                        .clickable { onToggleChart(false) }
                        .padding(vertical = 8.dp, horizontal = 10.dp)
                ) {
                    Text(
                        text = monthlyLabel,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (!showWeeklyChart) BrandColors.OxfordNavy else BrandColors.WarmIvory
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            if (showWeeklyChart) {
                PerformanceBarChart(points = weeklyData)
            } else {
                PerformanceProgressBarChart(points = monthlyData)
            }
        }
    }
}

@Composable
internal fun StaffStatChip(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
        ) {
            Text(
                text = count.toString(),
                fontFamily = MontserratFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
    }
}
