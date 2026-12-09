package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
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
import com.example.export.ReportExporter
import com.example.model.AcademicDataState
import com.example.model.AuthSession
import com.example.model.MaterialFileType
import com.example.model.StudyMaterial
import com.example.ui.components.CreamDropdownSelector
import com.example.ui.components.SelectOption
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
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

    var classFilter by remember { mutableStateOf("ALL") }
    var subjectFilter by remember { mutableStateOf("ALL") }
    var weekFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    var previewMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var uploadModalOpen by remember { mutableStateOf(false) }

    // Upload form state
    var title by remember { mutableStateOf("") }
    var targetClassName by remember { mutableStateOf(InstituteConfig.CLASS_NAMES.first()) }
    var subject by remember { mutableStateOf(InstituteConfig.DEFAULT_SUBJECTS.first()) }
    var week by remember { mutableIntStateOf(1) }
    var fileType by remember { mutableStateOf(MaterialFileType.PDF) }
    var summary by remember { mutableStateOf("") }
    var contentBody by remember { mutableStateOf("") }
    var externalLink by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf("") }
    var attachmentUri by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf("") }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            attachmentUri = uri.toString()
            var resolvedName = uri.lastPathSegment ?: "attachment"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    resolvedName = cursor.getString(idx)
                }
            }
            attachmentName = resolvedName
        }
    }

    val accessibleMaterials = remember(data.materials, isPublisher, studentClassName) {
        if (!isPublisher && studentClassName != null) {
            data.materials.filter { it.className == studentClassName }
        } else {
            data.materials
        }
    }

    val filteredMaterials = remember(accessibleMaterials, isPublisher, classFilter, subjectFilter, weekFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        accessibleMaterials
            .filter { m ->
                (!isPublisher || classFilter == "ALL" || m.className == classFilter) &&
                    (subjectFilter == "ALL" || m.subject == subjectFilter) &&
                    (weekFilter == "ALL" || m.week.toString() == weekFilter) &&
                    (q.isEmpty() ||
                        m.title.lowercase(Locale.ROOT).contains(q) ||
                        m.summary.lowercase(Locale.ROOT).contains(q) ||
                        m.subject.lowercase(Locale.ROOT).contains(q))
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = "Notes & Worksheets Library",
                            style = MaterialTheme.typography.headlineMedium,
                            color = BrandColors.InkPrimary
                        )
                        Text(
                            text = if (isPublisher) {
                                "Read-only weekly study materials, formula sheets, and practice worksheets across all classes"
                            } else {
                                "Read-only weekly notes and worksheets scoped exclusively to $studentClassName"
                            },
                            fontSize = 13.5.sp,
                            color = BrandColors.InkSecondary
                        )
                    }

                    if (!isPublisher && studentClassName != null) {
                        Surface(
                            color = BrandColors.CardCream,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BrandColors.Crimson.copy(alpha = 0.35f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = BrandColors.CrimsonDark,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "$studentClassName Only",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.CrimsonDark
                                )
                            }
                        }
                    }
                }
            }

            // Filters
            item {
                Surface(
                    color = BrandColors.CardCream,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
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
                                modifier = Modifier.weight(0.45f),
                                testTag = "notes_week_filter"
                            )
                            Column(modifier = Modifier.weight(0.55f)) {
                                Text(
                                    text = "Keyword Search",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.InkPrimary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Topic or title...", fontSize = 13.sp, color = BrandColors.InkMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Search, contentDescription = null, tint = BrandColors.InkMuted, modifier = Modifier.size(18.dp))
                                    },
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
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("notes_search_input")
                                )
                            }
                        }
                    }
                }
            }

            if (filteredMaterials.isEmpty()) {
                item {
                    Surface(
                        color = BrandColors.CardCream,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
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
                                tint = BrandColors.InkMuted,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No study materials match these filters",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandColors.InkPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Try clearing the keyword search or selecting All Weeks.",
                                fontSize = 13.sp,
                                color = BrandColors.InkSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredMaterials, key = { it.id }) { item ->
                    Surface(
                        color = BrandColors.CardCream,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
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
                                    text = "${item.subject} · Week ${item.week}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.CrimsonDark
                                )
                                Text(
                                    text = item.fileType.label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.InkPrimary
                                )
                            }

                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandColors.InkPrimary
                            )

                            Text(
                                text = item.summary,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = BrandColors.InkSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            HorizontalDivider(color = BrandColors.OutlineSubtle)

                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${item.className} · ${item.uploadDate}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    color = BrandColors.InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                                        containerColor = BrandColors.Crimson,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("read_material_${item.id}")
                                ) {
                                    Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Read", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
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

    // In-App Reader Modal
    previewMaterial?.let { mat ->
        Dialog(
            onDismissRequest = { previewMaterial = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = BrandColors.CardCream,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, BrandColors.OutlineStrong),
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .padding(vertical = 24.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${mat.className} · ${mat.subject} · Week ${mat.week} · ${mat.fileType.label}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandColors.CrimsonDark
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = mat.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = BrandColors.InkPrimary
                            )
                            Text(
                                text = "Published ${mat.uploadDate} by ${mat.uploadedBy}",
                                fontSize = 12.sp,
                                color = BrandColors.InkSecondary
                            )
                        }
                        IconButton(onClick = { previewMaterial = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close material reader", tint = BrandColors.InkSecondary)
                        }
                    }
                    HorizontalDivider(color = BrandColors.OutlineSubtle)

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        Surface(
                            color = BrandColors.InputCream,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Overview", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BrandColors.InkPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(mat.summary, fontSize = 13.5.sp, color = BrandColors.InkSecondary)
                            }
                        }

                        Surface(
                            color = BrandColors.InputCream.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                        ) {
                            Text(
                                text = mat.contentBody,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                color = BrandColors.InkPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            )
                        }

                        if (!mat.attachmentName.isNullOrBlank()) {
                            Surface(
                                color = BrandColors.Crimson.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BrandColors.Crimson.copy(alpha = 0.30f))
                            ) {
                                Text(
                                    text = "Attachment: ${mat.attachmentName}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.CrimsonDark,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                )
                            }
                        }

                        if (!mat.externalLink.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clickable {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(mat.externalLink))
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                            onExportFeedback("Unable to open link")
                                        }
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = BrandColors.CrimsonDark,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Open Linked Resource",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.CrimsonDark
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = BrandColors.OutlineSubtle)
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BrandColors.InputCream)
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { previewMaterial = null },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = BrandColors.CardCream)
                        ) {
                            Text("Close", color = BrandColors.InkPrimary, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                val file = ReportExporter.downloadStudyMaterial(context, mat)
                                onExportFeedback("Saved $file")
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.Crimson,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("download_material_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download Material", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    // Publisher Upload Modal
    if (isPublisher && uploadModalOpen) {
        Dialog(
            onDismissRequest = { uploadModalOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = BrandColors.CardCream,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, BrandColors.OutlineStrong),
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .padding(vertical = 24.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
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
                            color = BrandColors.InkPrimary
                        )
                        IconButton(onClick = { uploadModalOpen = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close upload modal", tint = BrandColors.InkSecondary)
                        }
                    }
                    HorizontalDivider(color = BrandColors.OutlineSubtle)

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
                                label = "Material Type",
                                selectedValue = fileType,
                                options = MaterialFileType.entries.map { SelectOption(it, it.label) },
                                onSelect = { fileType = it },
                                modifier = Modifier.weight(1f)
                            )
                        }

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

                        OutlinedTextField(
                            value = contentBody,
                            onValueChange = { contentBody = it },
                            label = { Text("Notes / Worksheet Content") },
                            placeholder = { Text("Paste formulas, practice questions, or reading notes...") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BrandColors.InputCream,
                                unfocusedContainerColor = BrandColors.InputCream,
                                focusedBorderColor = BrandColors.Crimson,
                                unfocusedBorderColor = BrandColors.OutlineStrong
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upload_body_input")
                        )

                        OutlinedTextField(
                            value = externalLink,
                            onValueChange = { externalLink = it },
                            label = { Text("Optional Resource Link") },
                            placeholder = { Text("https://...") },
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
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BrandColors.InputCream)
                                .border(1.dp, BrandColors.OutlineStrong, RoundedCornerShape(12.dp))
                                .clickable {
                                    filePickerLauncher.launch(arrayOf("application/pdf", "text/plain", "image/*", "application/*"))
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, tint = BrandColors.InkSecondary)
                            Text(
                                text = attachmentName.ifBlank { "Attach File (Optional) — Choose PDF / Doc" },
                                fontSize = 13.sp,
                                color = BrandColors.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (formError.isNotEmpty()) {
                            Text(
                                text = formError,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.CrimsonDark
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
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = BrandColors.InputCream)
                        ) {
                            Text("Cancel", color = BrandColors.InkPrimary, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                if (title.isBlank()) {
                                    formError = "Please enter a material title."
                                    return@Button
                                }
                                if (summary.isBlank() && contentBody.isBlank() && attachmentName.isBlank() && externalLink.isBlank()) {
                                    formError = "Add notes content, a summary, a link, or attach a file."
                                    return@Button
                                }
                                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                val mat = StudyMaterial(
                                    id = "MAT-${System.currentTimeMillis().toString().takeLast(5)}",
                                    title = title.trim(),
                                    className = targetClassName,
                                    subject = subject,
                                    week = week,
                                    fileType = fileType,
                                    uploadDate = today,
                                    summary = summary.trim().ifEmpty { "Uploaded study material for class reference." },
                                    contentBody = contentBody.trim().ifEmpty {
                                        if (attachmentName.isNotEmpty()) {
                                            "Attached file: $attachmentName. Use the download button below to save a copy."
                                        } else {
                                            "Refer to the linked study resource below."
                                        }
                                    },
                                    externalLink = externalLink.trim().ifEmpty { null },
                                    attachmentName = attachmentName.ifEmpty { null },
                                    attachmentUri = attachmentUri.ifEmpty { null },
                                    uploadedBy = "Academic Publisher"
                                )
                                onAddMaterial(mat)
                                title = ""
                                summary = ""
                                contentBody = ""
                                externalLink = ""
                                attachmentName = ""
                                attachmentUri = ""
                                formError = ""
                                uploadModalOpen = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.Crimson,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("publish_material_submit")
                        ) {
                            Text("Publish Material", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
