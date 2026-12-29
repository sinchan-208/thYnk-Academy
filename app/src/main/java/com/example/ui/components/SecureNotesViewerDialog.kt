package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.config.InstituteConfig
import com.example.model.StudyMaterial
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private sealed interface ViewerContent {
    data class Pdf(
        val session: PdfRenderSession,
        val pageCount: Int
    ) : ViewerContent

    data class TextPreview(
        val title: String,
        val body: String
    ) : ViewerContent

    data class ImagePreview(
        val bitmap: ImageBitmap
    ) : ViewerContent

    data class FileSummary(
        val fileName: String,
        val fileSizeLabel: String,
        val message: String
    ) : ViewerContent
}

private class PdfRenderSession(
    private val fileToDelete: File?,
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer
) : Closeable {
    private val mutex = Mutex()
    @Volatile
    private var closed = false

    val pageCount: Int
        get() = if (closed) 0 else runCatching { renderer.pageCount }.getOrDefault(0)

    suspend fun renderPage(index: Int, maxWidth: Int = 860): ImageBitmap? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (closed) return@withContext null
            try {
                if (index < 0 || index >= renderer.pageCount) return@withContext null
                renderer.openPage(index).use { page ->
                    val safeW = page.width.coerceAtLeast(1)
                    val safeH = page.height.coerceAtLeast(1)
                    val aspect = safeH.toFloat() / safeW.toFloat()
                    val targetWidth = maxWidth.coerceIn(480, 1080)
                    val targetHeight = (targetWidth * aspect).toInt().coerceIn(320, 1800)
                    // RGB_565 halves RAM usage compared to ARGB_8888, eliminating OOM crashes on large PDFs
                    val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.RGB_565)
                    Canvas(bmp).drawColor(AndroidColor.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp.asImageBitmap()
                }
            } catch (_: Throwable) {
                null
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { renderer.close() }
        runCatching { pfd.close() }
        fileToDelete?.let { file ->
            runCatching { file.delete() }
        }
    }
}

/**
 * Screenshot & screen-recording-proof, zero-download in-app PDF & document reader for Notes & Worksheets.
 * Renders PDF pages lazily on-demand in RGB_565 to support large attachments (up to 100 MB) without crashing
 * or recycling active Compose bitmaps.
 */
@Composable
fun SecureNotesViewerDialog(
    material: StudyMaterial,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf("") }
    var viewerContent by remember { mutableStateOf<ViewerContent?>(null) }

    DisposableEffect(context) {
        val window = context.findActivity()?.window
        val wasAlreadySecure =
            ((window?.attributes?.flags ?: 0) and WindowManager.LayoutParams.FLAG_SECURE) != 0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (!wasAlreadySecure) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    DisposableEffect(viewerContent) {
        val activePdf = (viewerContent as? ViewerContent.Pdf)?.session
        onDispose {
            activePdf?.close()
        }
    }

    LaunchedEffect(material.id, material.attachmentUri, material.attachmentBase64) {
        isLoading = true
        loadError = ""
        val result = withContext(Dispatchers.IO) {
            prepareViewerContent(context, material)
        }
        result.fold(
            onSuccess = { content ->
                viewerContent = content
                isLoading = false
            },
            onFailure = { err ->
                loadError = err.localizedMessage ?: "Unable to open this protected document."
                isLoading = false
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            color = BrandColors.WarmParchment,
            modifier = Modifier
                .fillMaxSize()
                .testTag("secure_notes_viewer")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = BrandColors.DeepNavy,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = material.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BrandColors.PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = BrandColors.AquaIce,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "${material.subject} · Week ${material.week} · Screen-Capture Protected",
                                        fontSize = 11.sp,
                                        color = BrandColors.AquaIce,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { zoomScale = (zoomScale - 0.25f).coerceAtLeast(1f) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ZoomOut,
                                        contentDescription = "Zoom out",
                                        tint = BrandColors.PureWhite
                                    )
                                }
                                Text(
                                    text = "${(zoomScale * 100).toInt()}%",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.AquaIce
                                )
                                IconButton(
                                    onClick = { zoomScale = (zoomScale + 0.25f).coerceAtMost(2.5f) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ZoomIn,
                                        contentDescription = "Zoom in",
                                        tint = BrandColors.PureWhite
                                    )
                                }
                                IconButton(onClick = onDismiss) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close protected reader",
                                        tint = BrandColors.PureWhite
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = BrandColors.OceanTeal.copy(alpha = 0.45f))
                    }
                }

                // Body
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom != 1f) {
                                    zoomScale = (zoomScale * zoom).coerceIn(1f, 2.5f)
                                }
                            }
                        }
                ) {
                    when {
                        isLoading -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = BrandColors.Crimson)
                                Text(
                                    text = "Opening protected document...",
                                    fontSize = 13.sp,
                                    color = BrandColors.InkSecondary
                                )
                            }
                        }
                        loadError.isNotEmpty() -> {
                            Text(
                                text = loadError,
                                fontSize = 13.5.sp,
                                color = BrandColors.RedAbsentBg,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                        viewerContent is ViewerContent.Pdf -> {
                            val pdf = viewerContent as ViewerContent.Pdf
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = zoomScale,
                                        scaleY = zoomScale
                                    )
                            ) {
                                items(
                                    count = pdf.pageCount,
                                    key = { idx -> "${material.id}_page_$idx" },
                                    contentType = { "pdf_page" }
                                ) { index ->
                                    LazyPdfPageCard(
                                        session = pdf.session,
                                        pageIndex = index,
                                        totalPages = pdf.pageCount,
                                        material = material
                                    )
                                }
                            }
                        }
                        viewerContent is ViewerContent.TextPreview -> {
                            val textContent = viewerContent as ViewerContent.TextPreview
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp)
                            ) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(18.dp)
                                    ) {
                                        Text(
                                            text = textContent.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = BrandColors.DeepNavy
                                        )
                                        HorizontalDivider(color = BrandColors.OutlineSubtle)
                                        Text(
                                            text = textContent.body,
                                            fontSize = 13.5.sp,
                                            lineHeight = 21.sp,
                                            color = BrandColors.InkPrimary
                                        )
                                    }
                                }
                            }
                        }
                        viewerContent is ViewerContent.ImagePreview -> {
                            val img = viewerContent as ViewerContent.ImagePreview
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp)
                            ) {
                                Image(
                                    bitmap = img.bitmap,
                                    contentDescription = material.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = zoomScale,
                                            scaleY = zoomScale
                                        )
                                )
                            }
                        }
                        viewerContent is ViewerContent.FileSummary -> {
                            val info = viewerContent as ViewerContent.FileSummary
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Description,
                                        contentDescription = null,
                                        tint = BrandColors.OceanTeal,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = info.fileName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = BrandColors.DeepNavy,
                                        textAlign = TextAlign.Center
                                    )
                                    if (info.fileSizeLabel.isNotBlank()) {
                                        Text(
                                            text = info.fileSizeLabel,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 12.sp,
                                            color = BrandColors.InkSecondary
                                        )
                                    }
                                    Text(
                                        text = info.message,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        color = BrandColors.InkSecondary,
                                        textAlign = TextAlign.Center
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

@Composable
private fun LazyPdfPageCard(
    session: PdfRenderSession,
    pageIndex: Int,
    totalPages: Int,
    material: StudyMaterial
) {
    var pageBitmap by remember(session, pageIndex) { mutableStateOf<ImageBitmap?>(null) }
    var renderDone by remember(session, pageIndex) { mutableStateOf(false) }

    LaunchedEffect(session, pageIndex) {
        if (pageBitmap == null) {
            pageBitmap = session.renderPage(pageIndex)
            renderDone = true
        }
    }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(10.dp),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            val bmp = pageBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Page ${pageIndex + 1} of ${material.title}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.72f)
                        .background(Color.White)
                ) {
                    if (!renderDone) {
                        CircularProgressIndicator(
                            color = BrandColors.OceanTeal,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    } else {
                        Text(
                            text = "Unable to render page ${pageIndex + 1}",
                            fontSize = 12.5.sp,
                            color = BrandColors.InkMuted
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BrandColors.InputCream)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Read-Only · ${material.className}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = BrandColors.InkSecondary
                )
                Text(
                    text = "Page ${pageIndex + 1} / $totalPages",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandColors.InkPrimary
                )
            }
        }
    }
}

private fun isPdfHeader(file: File): Boolean {
    if (!file.exists() || file.length() < 5L) return false
    return runCatching {
        FileInputStream(file).use { input ->
            val header = ByteArray(5)
            val read = input.read(header)
            read == 5 &&
                header[0] == '%'.code.toByte() &&
                header[1] == 'P'.code.toByte() &&
                header[2] == 'D'.code.toByte() &&
                header[3] == 'F'.code.toByte() &&
                header[4] == '-'.code.toByte()
        }
    }.getOrDefault(false)
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.2f MB", mb)
    } else {
        val kb = bytes / 1024.0
        String.format(Locale.US, "%.1f KB", kb)
    }
}

private fun isImageFileName(name: String): Boolean {
    val lower = name.lowercase(Locale.ROOT)
    return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp")
}

private fun isTextFileName(name: String): Boolean {
    val lower = name.lowercase(Locale.ROOT)
    return lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".csv")
}

private fun decodeSampledImage(file: File, maxDim: Int = 1400): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    } catch (_: Throwable) {
        null
    }
}

private fun prepareViewerContent(
    context: Context,
    material: StudyMaterial
): Result<ViewerContent> {
    val safeName = material.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val displayName = material.attachmentName?.takeIf { it.isNotBlank() } ?: material.title
    var tempFile: File? = null
    var sourceFile: File? = null

    try {
        // 1. Check direct local file URI/path (preferred for large attachments up to 100 MB)
        val uriStr = material.attachmentUri?.trim().orEmpty()
        if (uriStr.isNotEmpty()) {
            val localCandidate = when {
                uriStr.startsWith("/") -> File(uriStr)
                uriStr.startsWith("file://") -> Uri.parse(uriStr).path?.let { File(it) }
                else -> null
            }
            if (localCandidate != null && localCandidate.exists() && localCandidate.length() > 0L) {
                sourceFile = localCandidate
            } else if (uriStr.startsWith("content://")) {
                val out = File(context.cacheDir, "secure_view_$safeName.bin")
                val copied = runCatching {
                    val uri = Uri.parse(uriStr)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(out).use { output ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                    }
                    out.exists() && out.length() > 0L
                }.getOrDefault(false)
                if (copied) {
                    tempFile = out
                    sourceFile = out
                } else {
                    runCatching { out.delete() }
                }
            }
        }

        // 2. Check Base64 inline payload (for cloud-synced PDFs <= 650 KB)
        if (sourceFile == null) {
            val b64 = material.attachmentBase64?.trim().orEmpty()
            if (b64.isNotEmpty()) {
                val out = File(context.cacheDir, "secure_view_$safeName.pdf")
                val decoded = runCatching {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    if (bytes.isNotEmpty()) {
                        out.writeBytes(bytes)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (decoded) {
                    tempFile = out
                    sourceFile = out
                } else {
                    runCatching { out.delete() }
                }
            }
        }

        // 3. If we have a real attached file, open based on format
        if (sourceFile != null && sourceFile.exists() && sourceFile.length() > 0L) {
            val fileToOpen = sourceFile
            if (isPdfHeader(fileToOpen)) {
                val pfd = ParcelFileDescriptor.open(fileToOpen, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = try {
                    PdfRenderer(pfd)
                } catch (e: Throwable) {
                    runCatching { pfd.close() }
                    throw e
                }
                val pageCount = renderer.pageCount
                if (pageCount > 0) {
                    return Result.success(
                        ViewerContent.Pdf(
                            session = PdfRenderSession(tempFile, pfd, renderer),
                            pageCount = pageCount
                        )
                    )
                } else {
                    runCatching { renderer.close() }
                    runCatching { pfd.close() }
                }
            } else if (isImageFileName(displayName)) {
                val bmp = decodeSampledImage(fileToOpen)
                tempFile?.let { runCatching { it.delete() } }
                if (bmp != null) {
                    return Result.success(ViewerContent.ImagePreview(bmp.asImageBitmap()))
                }
            } else if (isTextFileName(displayName)) {
                val text = runCatching {
                    fileToOpen.inputStream().bufferedReader().use { reader ->
                        val chars = CharArray(120_000)
                        val count = reader.read(chars)
                        if (count > 0) String(chars, 0, count) else ""
                    }
                }.getOrDefault("")
                tempFile?.let { runCatching { it.delete() } }
                if (text.isNotBlank()) {
                    return Result.success(ViewerContent.TextPreview(displayName, text))
                }
            } else {
                val sizeLabel = formatFileSize(fileToOpen.length())
                tempFile?.let { runCatching { it.delete() } }
                return Result.success(
                    ViewerContent.FileSummary(
                        fileName = displayName,
                        fileSizeLabel = sizeLabel,
                        message = material.summary.ifBlank {
                            "This file format is attached securely. Open PDF, image, or text files for in-app viewing."
                        }
                    )
                )
            }
        }

        // 4. Fallback: render clean study sheet PDF from material metadata/content
        tempFile?.let { runCatching { it.delete() } }
        val generatedFile = File(context.cacheDir, "secure_view_gen_$safeName.pdf")
        generateStudyNotePdfFile(material, generatedFile)
        val pfd = ParcelFileDescriptor.open(generatedFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = try {
            PdfRenderer(pfd)
        } catch (e: Throwable) {
            runCatching { pfd.close() }
            runCatching { generatedFile.delete() }
            throw e
        }
        val count = renderer.pageCount
        if (count > 0) {
            return Result.success(
                ViewerContent.Pdf(
                    session = PdfRenderSession(generatedFile, pfd, renderer),
                    pageCount = count
                )
            )
        } else {
            runCatching { renderer.close() }
            runCatching { pfd.close() }
            runCatching { generatedFile.delete() }
            return Result.success(
                ViewerContent.TextPreview(
                    title = material.title,
                    body = buildFallbackText(material)
                )
            )
        }
    } catch (_: Throwable) {
        tempFile?.let { runCatching { it.delete() } }
        return Result.success(
            ViewerContent.TextPreview(
                title = material.title,
                body = buildFallbackText(material)
            )
        )
    }
}

private fun buildFallbackText(material: StudyMaterial): String = buildString {
    if (material.summary.isNotBlank()) {
        appendLine("SUMMARY")
        appendLine(material.summary.trim())
        appendLine()
    }
    if (!material.attachmentName.isNullOrBlank()) {
        appendLine("ATTACHMENT")
        appendLine(material.attachmentName)
        appendLine()
    }
    if (material.contentBody.isNotBlank()) {
        appendLine("NOTES")
        append(material.contentBody.trim())
    }
}.ifBlank { "No preview content available for this material." }

private fun generateStudyNotePdfFile(material: StudyMaterial, outFile: File) {
    val doc = PdfDocument()
    try {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44f
        val contentWidth = (pageWidth - margin * 2).toInt().coerceAtLeast(100)

        val headerPaint = Paint().apply { color = AndroidColor.rgb(20, 40, 65) }
        val brandTitlePaint = Paint().apply {
            color = AndroidColor.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = AndroidColor.rgb(229, 222, 210)
            textSize = 11f
            isAntiAlias = true
        }
        val titlePaint = TextPaint().apply {
            color = AndroidColor.rgb(20, 40, 65)
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val metaPaint = TextPaint().apply {
            color = AndroidColor.rgb(73, 11, 26)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = AndroidColor.rgb(20, 40, 65)
            textSize = 12f
            isAntiAlias = true
        }
        val watermarkPaint = Paint().apply {
            color = AndroidColor.argb(26, 121, 141, 166)
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val fullBody = buildFallbackText(material)
        val safeTitle = material.title.ifBlank { "Study Material" }

        val bodyLayout = StaticLayout.Builder.obtain(
            fullBody,
            0,
            fullBody.length,
            bodyPaint,
            contentWidth
        ).setLineSpacing(5f, 1.15f).build()

        var currentLine = 0
        var pageNumber = 1

        while (currentLine < bodyLayout.lineCount || pageNumber == 1) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(AndroidColor.WHITE)

            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 64f, headerPaint)
            canvas.drawText(InstituteConfig.INSTITUTE_NAME, margin, 29f, brandTitlePaint)
            canvas.drawText(
                "${material.className} · ${material.subject} · Week ${material.week} (${material.fileType.label})",
                margin,
                48f,
                subPaint
            )

            var y = 92f
            if (pageNumber == 1) {
                val titleLayout = StaticLayout.Builder.obtain(
                    safeTitle,
                    0,
                    safeTitle.length,
                    titlePaint,
                    contentWidth
                ).build()
                canvas.save()
                canvas.translate(margin, y)
                titleLayout.draw(canvas)
                canvas.restore()
                y += titleLayout.height + 10f

                canvas.drawText(
                    "Published: ${material.uploadDate}   ·   By ${material.uploadedBy}",
                    margin,
                    y,
                    metaPaint
                )
                y += 22f
            }

            val maxBottom = pageHeight - 54f
            while (currentLine < bodyLayout.lineCount) {
                val lineHeight = (bodyLayout.getLineBottom(currentLine) - bodyLayout.getLineTop(currentLine)).toFloat()
                if (y + lineHeight > maxBottom) break
                val lineStart = bodyLayout.getLineStart(currentLine).coerceIn(0, fullBody.length)
                val lineEnd = bodyLayout.getLineEnd(currentLine).coerceIn(lineStart, fullBody.length)
                val lineText = fullBody.substring(lineStart, lineEnd).trimEnd('\n')
                canvas.drawText(lineText, margin, y + bodyPaint.textSize, bodyPaint)
                y += lineHeight
                currentLine++
            }

            canvas.save()
            canvas.rotate(-28f, pageWidth / 2f, pageHeight / 2f)
            canvas.drawText("${InstituteConfig.INSTITUTE_NAME} PROTECTED", 110f, pageHeight / 2f, watermarkPaint)
            canvas.restore()

            doc.finishPage(page)
            pageNumber++
            if (currentLine >= bodyLayout.lineCount) break
        }

        FileOutputStream(outFile).use { stream ->
            doc.writeTo(stream)
        }
    } finally {
        runCatching { doc.close() }
    }
}
