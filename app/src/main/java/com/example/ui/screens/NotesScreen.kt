package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.domain.AcademicCalculations
import com.example.model.AcademicDataState
import com.example.model.AuthSession
import com.example.model.MaterialFileType
import com.example.model.StudyMaterial
import com.example.ui.components.CreamDropdownSelector
import com.example.ui.components.SecureNotesViewerDialog
import com.example.ui.components.SelectOption
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotesScreen(
    data: AcademicDataState,
    session: AuthSession,
    onAddMaterial: (StudyMaterial) -> Unit,
    onExportFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isPublisher = session is AuthSession.Publisher
    val studentSession = session as? AuthSession.StudentSession

    val studentClassName = remember(session, data.batches) {
        if (studentSession == null) null
        else {
            val fromBatch = AcademicCalculations.getBatchClassName(data.batches, studentSession.batchId)
            if (InstituteConfig.CLASS_NAMES.contains(fromBatch)) fromBatch else studentSession.className
        }
    }

    val scope = rememberCoroutineScope()
    var classFilter by remember { mutableStateOf("ALL") }
    var subjectFilter by remember { mutableStateOf("ALL") }
    var weekFilter by remember { mutableStateOf("ALL") }
    var monthFilter by remember { mutableStateOf(InstituteConfig.ALL_MONTHS_KEY) }

    var previewMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var uploadModalOpen by remember { mutableStateOf(false) }

    // Upload form state
    var title by remember { mutableStateOf("") }
    var targetClassName by remember { mutableStateOf(InstituteConfig.CLASS_NAMES.first()) }
    var subject by remember { mutableStateOf(InstituteConfig.DEFAULT_SUBJECTS.first()) }
    var week by remember { mutableIntStateOf(1) }
    var uploadMonthKey by remember { mutableStateOf(InstituteConfig.AVAILABLE_MONTHS.last().key) }
    var fileType by remember { mutableStateOf(MaterialFileType.PDF) }
    var summary by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf("") }
    var attachmentUri by remember { mutableStateOf("") }
    var attachmentSizeLabel by remember { mutableStateOf("") }
    var attachmentBase64 by remember { mutableStateOf("") }
    var isCopyingAttachment by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf("") }

    val maxAttachmentBytes = 100L * 1024L * 1024L // 100 MB
    val inlineSyncLimitBytes = 550L * 1024L // Firestore safe inline PDF limit (~550 KB)

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            formError = ""
            isCopyingAttachment = true
            var resolvedName = uri.lastPathSegment?.substringAfterLast('/') ?: "chapter_notes.pdf"
            var reportedSize = -1L
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { resolvedName = it }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }
            }
            if (reportedSize > maxAttachmentBytes) {
                attachmentName = ""
                attachmentUri = ""
                attachmentSizeLabel = ""
                attachmentBase64 = ""
                isCopyingAttachment = false
                formError = "Attached file exceeds the 100 MB limit. Please select a file up to 100 MB."
                onExportFeedback("Attachment too large (>100 MB)")
                return@rememberLauncherForActivityResult
            }
            scope.launch {
                val copyRes = withContext(Dispatchers.IO) {
                    runCatching {
                        val dir = java.io.File(context.filesDir, "study_materials").apply { mkdirs() }
                        val safeName = resolvedName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                        val dest = java.io.File(dir, "${System.currentTimeMillis()}_$safeName")
                        var total = 0L
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            java.io.FileOutputStream(dest).use { output ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read == -1) break
                                    total += read
                                    if (total > maxAttachmentBytes) {
                                        dest.delete()
                                        throw IllegalArgumentException("File exceeds 100 MB limit.")
                                    }
                                    output.write(buf, 0, read)
                                }
                            }
                        } ?: throw IllegalStateException("Could not open selected file.")

                        val b64 = if (total in 1..inlineSyncLimitBytes && resolvedName.endsWith(".pdf", ignoreCase = true)) {
                            Base64.encodeToString(dest.readBytes(), Base64.NO_WRAP)
                        } else {
                            ""
                        }
                        Triple(dest.absolutePath, total, b64)
                    }
                }
                isCopyingAttachment = false
                copyRes.fold(
                    onSuccess = { (path, sizeBytes, b64) ->
                        attachmentUri = path
                        attachmentName = resolvedName
                        attachmentBase64 = b64
                        val mb = sizeBytes / (1024.0 * 1024.0)
                        attachmentSizeLabel = if (mb >= 1.0) {
                            String.format(Locale.US, "%.2f MB", mb)
                        } else {
                            String.format(Locale.US, "%.1f KB", (sizeBytes / 1024.0).coerceAtLeast(0.1))
                        }
                    },
                    onFailure = { err ->
                        attachmentName = ""
                        attachmentUri = ""
                        attachmentSizeLabel = ""
                        attachmentBase64 = ""
                        formError = err.localizedMessage ?: "Failed to attach file. Please try again."
                        onExportFeedback("Attachment failed")
                    }
                )
            }
        }
    }

    val accessibleMaterials = remember(data.materials, isPublisher, studentClassName) {
        if (!isPublisher && studentClassName != null) {
            data.materials.filter { it.className == studentClassName }
        } else {
            data.materials
        }
    }

    val filteredMaterials = remember(accessibleMaterials, isPublisher, classFilter, subjectFilter, weekFilter, monthFilter) {
        accessibleMaterials
            .filter { m ->
                (!isPublisher || classFilter == "ALL" || m.className == classFilter) &&
                    (subjectFilter == "ALL" || m.subject == subjectFilter) &&
                    (weekFilter == "ALL" || m.week.toString() == weekFilter) &&
                    (monthFilter == InstituteConfig.ALL_MONTHS_KEY || m.resolvedMonthKey == monthFilter)
            }
            .sortedByDescending { it.uploadDate }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = if (isPublisher) 88.dp else 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("notes_library")
        ) {
            // Header
            item {
                com.example.ui.components.ObsidianChromeDarkCard(
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 6.dp,
                    borderWidth = 0.75.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Notes & Worksheets Library",
                                style = MaterialTheme.typography.headlineMedium,
                                color = BrandColors.PureWhite
                            )
                            Text(
                                text = if (isPublisher) {
                                    "Weekly study materials, formula sheets, and practice worksheets across all classes"
                                } else {
                                    "Screen-capture protected weekly PDF notes & worksheets for $studentClassName (view-only, no downloads)"
                                },
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = BrandColors.AquaIce
                            )
                        }

                        if (!isPublisher && studentClassName != null) {
                            Surface(
                                color = BrandColors.DeepNavyElevated,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = BrandColors.AquaIce,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "$studentClassName Only",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandColors.AquaIce
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Filters
            item {
                com.example.ui.components.ObsidianChromeMatteCard(
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 4.dp,
                    borderWidth = 0.75.dp
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            if (isPublisher) {
                                CreamDropdownSelector(
                                    label = "Class",
                                    selectedValue = classFilter,
                                    options = listOf(SelectOption("ALL", "All Classes")) +
                                        InstituteConfig.CLASS_NAMES.map { SelectOption(it, it) },
                                    onSelect = { classFilter = it },
                                    modifier = Modifier.weight(1f),
                                    testTag = "notes_class_filter"
                                )
                            } else {
                                CreamDropdownSelector(
                                    label = "Class",
                                    selectedValue = studentClassName ?: "",
                                    options = listOf(SelectOption(studentClassName ?: "", studentClassName ?: "")),
                                    onSelect = {},
                                    enabled = false,
                                    lockedBadge = true,
                                    modifier = Modifier.weight(1f),
                                    testTag = "notes_class_locked"
                                )
                            }
                            CreamDropdownSelector(
                                label = "Subject",
                                selectedValue = subjectFilter,
                                options = listOf(SelectOption("ALL", "All Subjects")) +
                                    InstituteConfig.DEFAULT_SUBJECTS.map { SelectOption(it, it) },
                                onSelect = { subjectFilter = it },
                                modifier = Modifier.weight(1f),
                                testTag = "notes_subject_filter"
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            CreamDropdownSelector(
                                label = "Week",
                                selectedValue = weekFilter,
                                options = listOf(SelectOption("ALL", "All Weeks")) +
                                    InstituteConfig.WEEKS.map { SelectOption(it.toString(), "Week $it") },
                                onSelect = { weekFilter = it },
                                modifier = Modifier.weight(1f),
                                testTag = "notes_week_filter"
                            )
                            CreamDropdownSelector(
                                label = "Month",
                                selectedValue = monthFilter,
                                options = listOf(SelectOption(InstituteConfig.ALL_MONTHS_KEY, "All Months")) +
                                    InstituteConfig.AVAILABLE_MONTHS.map { SelectOption(it.key, it.label) },
                                onSelect = { monthFilter = it },
                                modifier = Modifier.weight(1f),
                                testTag = "notes_month_filter"
                            )
                        }
                    }
                }
            }

            if (filteredMaterials.isEmpty()) {
                item {
                    com.example.ui.components.ObsidianChromeMatteCard(
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 4.dp,
                        borderWidth = 0.75.dp
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = BrandColors.WarmIvory,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No study materials match these filters",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandColors.PureWhite,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Try selecting All Months or All Weeks to view more chapters.",
                                fontSize = 13.sp,
                                color = BrandColors.OnNavyMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(
                    items = filteredMaterials,
                    key = { it.id },
                    contentType = { "study_material_card" }
                ) { item ->
                    val monthTag = InstituteConfig.AVAILABLE_MONTHS
                        .firstOrNull { it.key == item.resolvedMonthKey }
                        ?.shortCode
                        ?: item.resolvedMonthKey
                    com.example.ui.components.ObsidianChromeMatteCard(
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 4.dp,
                        borderWidth = 0.75.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                if (isPublisher || studentClassName == null || item.className == studentClassName) {
                                    previewMaterial = item
                                }
                            }
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${item.subject} · Week ${item.week} · $monthTag",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.OnNavyHighlight
                                )
                                Text(
                                    text = item.fileType.label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.WarmIvory
                                )
                            }

                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandColors.PureWhite
                            )

                            Text(
                                text = item.summary,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = BrandColors.OnNavyMuted,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            HorizontalDivider(color = BrandColors.WarmIvory.copy(alpha = 0.22f))

                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${item.className} · ${item.uploadDate}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = BrandColors.OnNavyMuted,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (isPublisher || studentClassName == null || item.className == studentClassName) {
                                            previewMaterial = item
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrandColors.WarmIvory,
                                        contentColor = BrandColors.OxfordNavy
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("read_material_${item.id}")
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open PDF", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isPublisher) {
            FloatingActionButton(
                onClick = { uploadModalOpen = true },
                containerColor = BrandColors.Crimson,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("upload_material_fab")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Upload Material")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload Material", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    // Screenshot-Proof, Zero-Download In-App PDF Reader Modal
    previewMaterial?.let { mat ->
        SecureNotesViewerDialog(
            material = mat,
            onDismiss = { previewMaterial = null }
        )
    }

    // Publisher Upload Modal
    if (isPublisher && uploadModalOpen) {
        Dialog(
            onDismissRequest = { uploadModalOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            com.example.ui.components.ObsidianChromeOpaqueMatteCard(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 14.dp,
                borderWidth = 0.dp,
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .padding(vertical = 24.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(com.example.ui.theme.ObsidianChrome.darkChromeMatteGradient(alpha = 1.0f))
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = "Publish Study Material",
                                style = MaterialTheme.typography.titleLarge,
                                color = BrandColors.PureWhite
                            )
                            IconButton(onClick = { uploadModalOpen = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close upload modal", tint = BrandColors.PureWhite)
                            }
                        }
                    }
                    HorizontalDivider(color = BrandColors.OceanTeal.copy(alpha = 0.45f))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Material Title *") },
                            placeholder = { Text("e.g. Electromagnetic Induction Formula Sheet") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BrandColors.InputCream,
                                unfocusedContainerColor = BrandColors.InputCream,
                                focusedBorderColor = BrandColors.Crimson,
                                unfocusedBorderColor = BrandColors.OutlineStrong
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upload_title_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            CreamDropdownSelector(
                                label = "Target Class",
                                selectedValue = targetClassName,
                                options = InstituteConfig.CLASS_NAMES.map { SelectOption(it, it) },
                                onSelect = { targetClassName = it },
                                modifier = Modifier.weight(1f)
                            )
                            CreamDropdownSelector(
                                label = "Subject",
                                selectedValue = subject,
                                options = InstituteConfig.DEFAULT_SUBJECTS.map { SelectOption(it, it) },
                                onSelect = { subject = it },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            CreamDropdownSelector(
                                label = "Week",
                                selectedValue = week,
                                options = InstituteConfig.WEEKS.map { SelectOption(it, "Week $it") },
                                onSelect = { week = it },
                                modifier = Modifier.weight(1f)
                            )
                            CreamDropdownSelector(
                                label = "Month",
                                selectedValue = uploadMonthKey,
                                options = InstituteConfig.AVAILABLE_MONTHS.map { SelectOption(it.key, it.label) },
                                onSelect = { uploadMonthKey = it },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        CreamDropdownSelector(
                            label = "Material Type",
                            selectedValue = fileType,
                            options = MaterialFileType.entries.map { SelectOption(it, it.label) },
                            onSelect = { fileType = it },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = summary,
                            onValueChange = { summary = it },
                            label = { Text("Short Summary") },
                            placeholder = { Text("Key topics covered in this note or worksheet") },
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

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BrandColors.InputCream)
                                .border(1.dp, BrandColors.OutlineStrong, RoundedCornerShape(12.dp))
                                .clickable(enabled = !isCopyingAttachment) {
                                    filePickerLauncher.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "text/plain",
                                            "application/msword",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            "image/*"
                                        )
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, tint = BrandColors.InkSecondary)
                            Text(
                                text = when {
                                    isCopyingAttachment -> "Attaching file..."
                                    attachmentName.isNotBlank() && attachmentSizeLabel.isNotBlank() -> "$attachmentName ($attachmentSizeLabel)"
                                    attachmentName.isNotBlank() -> attachmentName
                                    else -> "Attach PDF / Document (Up to 100 MB)"
                                },
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = BrandColors.InkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (formError.isNotEmpty()) {
                            Text(
                                text = formError,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.RedAbsentBg
                            )
                        }
                    }

                    HorizontalDivider(color = BrandColors.OutlineSubtle)
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { uploadModalOpen = false },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = BrandColors.InputCream),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Cancel", color = BrandColors.InkPrimary, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            enabled = !isCopyingAttachment,
                            onClick = {
                                if (title.isBlank()) {
                                    formError = "Please enter a material title."
                                    return@Button
                                }
                                if (summary.isBlank() && attachmentName.isBlank()) {
                                    formError = "Add a short summary or attach a file (up to 100 MB)."
                                    return@Button
                                }
                                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                val mat = StudyMaterial(
                                    id = "MAT-${System.currentTimeMillis().toString().takeLast(5)}",
                                    title = title.trim(),
                                    className = targetClassName,
                                    subject = subject,
                                    week = week,
                                    month = uploadMonthKey,
                                    fileType = fileType,
                                    uploadDate = today,
                                    summary = summary.trim().ifEmpty { "Uploaded study material for class reference." },
                                    contentBody = if (attachmentName.isNotBlank()) {
                                        "Attached document: $attachmentName${if (attachmentSizeLabel.isNotBlank()) " ($attachmentSizeLabel)" else ""}."
                                    } else {
                                        summary.trim()
                                    },
                                    attachmentName = attachmentName.ifEmpty { null },
                                    attachmentUri = attachmentUri.ifEmpty { null },
                                    attachmentBase64 = attachmentBase64.ifEmpty { null },
                                    uploadedBy = "Admin"
                                )
                                onAddMaterial(mat)
                                title = ""
                                summary = ""
                                attachmentName = ""
                                attachmentUri = ""
                                attachmentSizeLabel = ""
                                attachmentBase64 = ""
                                formError = ""
                                uploadModalOpen = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.Crimson,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("publish_material_submit")
                        ) {
                            Text("Publish Material", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
