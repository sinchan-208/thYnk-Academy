package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.config.InstituteConfig
import com.example.ui.theme.BrandColors
import com.example.ui.theme.MontserratFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class EmblemVariant {
    LIGHT,
    DARK
}

@Composable
fun AcademicEmblem(
    size: Dp = 40.dp,
    animated: Boolean = false,
    variant: EmblemVariant = EmblemVariant.DARK,
    modifier: Modifier = Modifier
) {
    val outerStroke = if (variant == EmblemVariant.LIGHT) Color.White else BrandColors.Crimson
    val innerStroke = if (variant == EmblemVariant.LIGHT) Color.White else BrandColors.CrimsonDark
    val accentFill = if (variant == EmblemVariant.LIGHT) Color.White else BrandColors.Crimson

    val scaleAnim = remember { Animatable(if (animated) 0.82f else 1f) }
    val progressAnim = remember { Animatable(if (animated) 0f else 1f) }

    LaunchedEffect(animated) {
        if (animated) {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing)
            )
        }
    }

    Canvas(
        modifier = modifier
            .size(size)
            .scale(scaleAnim.value)
    ) {
        val sx = this.size.width / 80f
        val sy = this.size.height / 80f
        val progress = progressAnim.value

        fun drawPartialPath(fullPath: Path, color: Color, strokeWidth: Float, roundCap: Boolean = false) {
            val stroke = Stroke(
                width = strokeWidth * sx,
                cap = if (roundCap) StrokeCap.Round else StrokeCap.Butt,
                join = StrokeJoin.Round
            )
            if (progress >= 0.99f) {
                drawPath(fullPath, color = color, style = stroke)
            } else {
                val measure = PathMeasure()
                measure.setPath(fullPath, false)
                val seg = Path()
                measure.getSegment(0f, measure.length * progress, seg, true)
                drawPath(seg, color = color, style = stroke)
            }
        }

        // Hexagonal Shield
        val hexPath = Path().apply {
            moveTo(40f * sx, 6f * sy)
            lineTo(69f * sx, 22.5f * sy)
            lineTo(69f * sx, 57.5f * sy)
            lineTo(40f * sx, 74f * sy)
            lineTo(11f * sx, 57.5f * sy)
            lineTo(11f * sx, 22.5f * sy)
            close()
        }
        drawPartialPath(hexPath, outerStroke, 3.5f)

        // Apex Prism / A-Frame
        val prismPath = Path().apply {
            moveTo(40f * sx, 19f * sy)
            lineTo(58f * sx, 55f * sy)
            lineTo(22f * sx, 55f * sy)
            close()
        }
        drawPartialPath(prismPath, innerStroke, 3.2f)

        // Crossbar
        val crossPath = Path().apply {
            moveTo(30f * sx, 45f * sy)
            lineTo(50f * sx, 45f * sy)
        }
        drawPartialPath(crossPath, outerStroke, 3.2f, roundCap = true)

        // Zenith Node
        drawCircle(
            color = accentFill,
            radius = 3.5f * sx,
            center = Offset(40f * sx, 33f * sy),
            alpha = if (animated) progress else 1f
        )
    }
}

@Composable
fun InstituteLogoImage(
    modifier: Modifier = Modifier,
    contentDescription: String = "${InstituteConfig.INSTITUTE_NAME} Logo"
) {
    Image(
        painter = painterResource(id = R.drawable.ic_institute_logo),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier.aspectRatio(1000f / 542f)
    )
}

@Composable
fun InstituteWordmark(
    color: Color = BrandColors.InkPrimary,
    fontSize: TextUnit = 18.sp,
    textAlign: androidx.compose.ui.text.style.TextAlign = androidx.compose.ui.text.style.TextAlign.Start,
    modifier: Modifier = Modifier
) {
    val text = remember(color, fontSize) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    fontFamily = MontserratFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = fontSize,
                    color = color
                )
            ) {
                append("LIFE")
            }
            append(" ")
            withStyle(
                SpanStyle(
                    fontFamily = MontserratFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = fontSize,
                    color = color
                )
            ) {
                append("COACHING CENTRE")
            }
        }
    }
    Text(
        text = text,
        textAlign = textAlign,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

data class SelectOption<T>(
    val value: T,
    val label: String
)

@Composable
fun <T> CreamDropdownSelector(
    label: String,
    selectedValue: T,
    options: List<SelectOption<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    lockedBadge: Boolean = false,
    showTrailingIcon: Boolean = enabled || lockedBadge,
    testTag: String = "",
    accentColor: Color = BrandColors.OutlineStrong
) {
    val onDark = LocalOnDarkSurface.current
    val labelColor = if (onDark) BrandColors.WarmIvory else accentColor
    val boxBorderColor = when {
        !enabled -> if (onDark) BrandColors.WarmIvory.copy(alpha = 0.25f) else BrandColors.OutlineSubtle
        onDark -> BrandColors.WarmIvory.copy(alpha = 0.40f)
        else -> accentColor
    }
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.value == selectedValue }?.label ?: ""

    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = labelColor,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (enabled) BrandColors.InputCream else BrandColors.InputCream.copy(alpha = 0.84f))
                    .border(
                        width = 0.75.dp,
                        color = boxBorderColor,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .then(
                        if (enabled) {
                            Modifier.clickable { expanded = true }
                        } else {
                            Modifier
                        }
                    )
                    .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = selectedLabel,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    fontWeight = if (enabled) FontWeight.Medium else FontWeight.SemiBold,
                    color = accentColor,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (showTrailingIcon) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (lockedBadge) Icons.Filled.Lock else Icons.Filled.ExpandMore,
                        contentDescription = if (lockedBadge) "Locked" else "Open $label options",
                        tint = BrandColors.InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (enabled) {
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.background(BrandColors.CardCream)
                ) {
                    options.forEach { opt ->
                        val isSelected = opt.value == selectedValue
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = opt.label,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) accentColor else BrandColors.InkPrimary
                                )
                            },
                            onClick = {
                                expanded = false
                                onSelect(opt.value)
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    dateString: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    val onDark = LocalOnDarkSurface.current
    var openDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (onDark) BrandColors.WarmIvory else BrandColors.InkPrimary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(BrandColors.InputCream)
                .border(
                    width = 0.75.dp,
                    color = if (onDark) BrandColors.WarmIvory.copy(alpha = 0.40f) else BrandColors.OutlineStrong,
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable { openDialog = true }
                .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = dateString,
                fontFamily = MontserratFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = BrandColors.InkPrimary
            )
            Icon(
                imageVector = Icons.Filled.CalendarToday,
                contentDescription = "Select date",
                tint = BrandColors.CrimsonDark,
                modifier = Modifier.size(18.dp)
            )
        }
    }

    if (openDialog) {
        val initialMillis = remember(dateString) {
            try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                sdf.parse(dateString)?.time
            } catch (_: Exception) {
                null
            }
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        val pickerColors = DatePickerDefaults.colors(
            containerColor = BrandColors.CardCream,
            titleContentColor = BrandColors.InkPrimary,
            headlineContentColor = BrandColors.InkPrimary,
            weekdayContentColor = BrandColors.InkSecondary,
            subheadContentColor = BrandColors.InkSecondary,
            yearContentColor = BrandColors.InkPrimary,
            currentYearContentColor = BrandColors.CrimsonDark,
            selectedYearContentColor = Color.White,
            selectedYearContainerColor = BrandColors.Crimson,
            dayContentColor = BrandColors.InkPrimary,
            selectedDayContentColor = Color.White,
            selectedDayContainerColor = BrandColors.Crimson,
            todayContentColor = BrandColors.CrimsonDark,
            todayDateBorderColor = BrandColors.Crimson
        )
        DatePickerDialog(
            onDismissRequest = { openDialog = false },
            colors = pickerColors,
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onDateSelected(sdf.format(Date(millis)))
                        }
                        openDialog = false
                    }
                ) {
                    Text("Select", color = BrandColors.Crimson, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { openDialog = false }) {
                    Text("Cancel", color = BrandColors.InkSecondary)
                }
            }
        ) {
            DatePicker(state = state, colors = pickerColors)
        }
    }
}

@Composable
fun ExportBarButtons(
    enabled: Boolean = true,
    compact: Boolean = false,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    onExportWord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enabledContainer = BrandColors.DeepNavy
    val disabledContainer = BrandColors.InputCream
    val borderColor = if (enabled) BrandColors.OceanTeal.copy(alpha = 0.22f) else BrandColors.OutlineSubtle.copy(alpha = 0.35f)
    val buttonColors = ButtonDefaults.outlinedButtonColors(
        containerColor = enabledContainer,
        contentColor = BrandColors.PureWhite,
        disabledContainerColor = disabledContainer,
        disabledContentColor = BrandColors.InkMuted
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedButton(
            onClick = onExportPdf,
            enabled = enabled,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(0.75.dp, borderColor),
            colors = buttonColors,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("export_pdf_button")
        ) {
            Icon(
                imageVector = Icons.Filled.PictureAsPdf,
                contentDescription = "Export PDF",
                tint = if (enabled) BrandColors.AquaIce else BrandColors.InkMuted,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Export PDF",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedButton(
            onClick = onExportExcel,
            enabled = enabled,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(0.75.dp, borderColor),
            colors = buttonColors,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("export_excel_button")
        ) {
            Icon(
                imageVector = Icons.Filled.TableChart,
                contentDescription = "Export Excel",
                tint = if (enabled) BrandColors.OnNavySuccess else BrandColors.InkMuted,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Export Excel",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedButton(
            onClick = onExportWord,
            enabled = enabled,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(0.75.dp, borderColor),
            colors = buttonColors,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("export_word_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Description,
                contentDescription = "Export Word",
                tint = if (enabled) BrandColors.AquaIce else BrandColors.InkMuted,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Export Word",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OfflineIndicatorBanner(
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !isOnline,
        enter = fadeIn() + slideInVertically { it },
        modifier = modifier
    ) {
        Surface(
            color = BrandColors.AmberWarning,
            contentColor = BrandColors.AmberOnFill,
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 4.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.WifiOff,
                    contentDescription = "Offline Mode",
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Offline Mode — Local data active",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
