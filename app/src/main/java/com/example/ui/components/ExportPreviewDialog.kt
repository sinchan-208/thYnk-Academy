package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.export.ExportFormat
import com.example.export.ExportPreviewPayload
import com.example.export.ExportTablePreview
import com.example.export.ReportExporter
import com.example.ui.theme.BrandColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExportPreviewDialog(
    payload: ExportPreviewPayload,
    onDownloaded: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ObsidianChromeOpaqueMatteCard(
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 14.dp,
            borderWidth = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.90f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header with Title, Download, and Close
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(com.example.ui.theme.ObsidianChrome.darkChromeMatteGradient(alpha = 1.0f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                    ) {
                        val icon = when (payload.format) {
                            ExportFormat.PDF -> Icons.Filled.PictureAsPdf
                            ExportFormat.EXCEL -> Icons.Filled.TableChart
                            ExportFormat.WORD -> Icons.Filled.Description
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = payload.format.label,
                            tint = BrandColors.AquaIce,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${payload.format.label} Preview",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandColors.PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = payload.displayName,
                                fontSize = 11.sp,
                                color = BrandColors.AquaIce,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = {
                                if (isDownloading) return@Button
                                isDownloading = true
                                scope.launch {
                                    val savedMsg = withContext(Dispatchers.IO) {
                                        ReportExporter.downloadExportToDevice(
                                            context = context,
                                            sourceFile = payload.file,
                                            displayName = payload.displayName,
                                            mimeType = payload.format.mimeType
                                        )
                                    }
                                    isDownloading = false
                                    onDownloaded(savedMsg)
                                }
                            },
                            enabled = !isDownloading,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.OceanTeal,
                                contentColor = BrandColors.PureWhite
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("export_preview_download_button")
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(
                                    color = BrandColors.PureWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = "Download",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Download",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("export_preview_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close preview",
                                tint = BrandColors.PureWhite
                            )
                        }
                    }
                }
                HorizontalDivider(color = BrandColors.OceanTeal.copy(alpha = 0.5f))

                // Body: PDF rendered pages or formatted Excel/Word table preview
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(BrandColors.WarmParchment)
                ) {
                    if (payload.format == ExportFormat.PDF) {
                        PdfDocumentPreviewBody(filePath = payload.file.absolutePath)
                    } else if (payload.tablePreview != null) {
                        TableDocumentPreviewBody(preview = payload.tablePreview)
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize().padding(24.dp)
                        ) {
                            Text(
                                text = "Preview ready. Tap Download to save ${payload.displayName}.",
                                fontSize = 13.5.sp,
                                color = BrandColors.InkPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfDocumentPreviewBody(filePath: String) {
    val pages = remember { mutableStateListOf<Bitmap>() }
    var isLoading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf("") }

    DisposableEffect(filePath) {
        var closed = false
        val thread = Thread {
            val rendered = mutableListOf<Bitmap>()
            var pfd: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            try {
                pfd = ParcelFileDescriptor.open(java.io.File(filePath), ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd)
                val count = renderer.pageCount.coerceAtMost(20)
                for (i in 0 until count) {
                    if (closed) break
                    val page = renderer.openPage(i)
                    val targetWidth = 1400
                    val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1).toFloat()
                    val bmpWidth = targetWidth
                    val bmpHeight = (page.height * scale).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.RGB_565)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    rendered.add(bmp)
                }
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    if (!closed) {
                        pages.clear()
                        pages.addAll(rendered)
                        isLoading = false
                    } else {
                        rendered.forEach { it.recycle() }
                    }
                }
            } catch (e: Exception) {
                rendered.forEach { it.recycle() }
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    if (!closed) {
                        errorText = "Unable to render PDF preview: ${e.message ?: "Unknown error"}"
                        isLoading = false
                    }
                }
            } finally {
                runCatching { renderer?.close() }
                runCatching { pfd?.close() }
            }
        }
        thread.start()

        onDispose {
            closed = true
            pages.forEach { runCatching { if (!it.isRecycled) it.recycle() } }
            pages.clear()
        }
    }

    when {
        isLoading -> {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = BrandColors.DeepNavy)
                    Text("Rendering PDF preview...", fontSize = 13.sp, color = BrandColors.InkSecondary)
                }
            }
        }
        errorText.isNotBlank() -> {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Text(errorText, color = BrandColors.RedAbsentBg, textAlign = TextAlign.Center, fontSize = 13.sp)
            }
        }
        else -> {
            val hScroll = rememberScrollState()
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(hScroll)
            ) {
                itemsIndexed(pages) { idx, bmp ->
                    val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .width(if (ratio > 1.1f) 760.dp else 520.dp)
                    ) {
                        Column {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF Page ${idx + 1}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(ratio)
                            )
                            Text(
                                text = "Page ${idx + 1} of ${pages.size}",
                                fontSize = 10.sp,
                                color = BrandColors.InkMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BrandColors.InputCream)
                                    .padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableDocumentPreviewBody(preview: ExportTablePreview) {
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()

    val colWidths: List<Dp> = remember(preview.headers, preview.rows) {
        preview.headers.indices.map { cIdx ->
            val headerLen = preview.headers.getOrNull(cIdx)?.length ?: 4
            val maxCellLen = preview.rows.maxOfOrNull { it.getOrNull(cIdx)?.length ?: 0 } ?: 4
            val longest = maxOf(headerLen, maxCellLen)
            when {
                cIdx in preview.leftAlignedCols -> (longest * 8 + 26).coerceIn(135, 230).dp
                headerLen <= 4 && maxCellLen <= 5 -> 58.dp
                else -> (longest * 7 + 22).coerceIn(72, 165).dp
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Surface(
            color = BrandColors.PureWhite,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = preview.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandColors.DeepNavy
                )
                if (preview.subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = preview.subtitle,
                        fontSize = 11.5.sp,
                        color = BrandColors.InkSecondary
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(BrandColors.PureWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BrandColors.OutlineStrong, RoundedCornerShape(10.dp))
                .horizontalScroll(hScroll)
                .verticalScroll(vScroll)
        ) {
            Column {
                // Header Row — all headers centered
                Row(
                    modifier = Modifier.background(BrandColors.DeepNavy)
                ) {
                    preview.headers.forEachIndexed { cIdx, header ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(colWidths[cIdx])
                                .border(0.5.dp, BrandColors.OceanTeal.copy(alpha = 0.5f))
                                .padding(horizontal = 6.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = header,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandColors.PureWhite,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Data Rows — Student Name left-aligned, all others centered, single-line
                preview.rows.forEachIndexed { rIdx, row ->
                    val bg = if (rIdx % 2 == 1) BrandColors.InputCream else BrandColors.PureWhite
                    Row(modifier = Modifier.background(bg)) {
                        preview.headers.indices.forEach { cIdx ->
                            val value = row.getOrNull(cIdx).orEmpty()
                            val isLeft = cIdx in preview.leftAlignedCols
                            val isAbsent = value.equals("AB", ignoreCase = true) || value.equals("Absent", ignoreCase = true)
                            Box(
                                contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.Center,
                                modifier = Modifier
                                    .width(colWidths[cIdx])
                                    .border(0.5.dp, BrandColors.OutlineSubtle)
                                    .padding(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = value,
                                    fontSize = 11.sp,
                                    fontWeight = if (isAbsent || isLeft) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isAbsent) BrandColors.RedAbsentBg else BrandColors.InkPrimary,
                                    textAlign = if (isLeft) TextAlign.Start else TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
