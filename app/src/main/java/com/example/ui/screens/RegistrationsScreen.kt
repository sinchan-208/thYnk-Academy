package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.export.ReportExporter
import com.example.model.AcademicDataState
import com.example.model.InquiryStatus
import com.example.model.RegistrationInquiry
import com.example.ui.components.CreamDropdownSelector
import com.example.ui.components.DatePickerField
import com.example.ui.components.ExportBarButtons
import com.example.ui.components.SelectOption
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegistrationsScreen(
    data: AcademicDataState,
    onAddOrUpdateInquiry: (RegistrationInquiry) -> Unit,
    onConfirmAndEnroll: (String) -> Pair<String, String>?,
    onExportFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var statusFilter by remember { mutableStateOf("ALL") }
    var batchFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var formOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var enrollBanner by remember { mutableStateOf("") }

    // Form fields
    var fullName by remember { mutableStateOf("") }
    var parentName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var currentGrade by remember { mutableStateOf(InstituteConfig.CLASS_NAMES.first()) }
    var targetBatchId by remember(data.batches) {
        mutableStateOf(data.batches.firstOrNull()?.id ?: "batch-10-cbse-a")
    }
    var subjectsInterested by remember { mutableStateOf(listOf("Mathematics", "Physics")) }
    var expectedJoiningDate by remember { mutableStateOf("2026-12-15") }
    var status by remember { mutableStateOf(InquiryStatus.NEW_INQUIRY) }
    var remarks by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf("") }

    val filteredInquiries = remember(data.registrations, statusFilter, batchFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        data.registrations
            .filter { inq ->
                (statusFilter == "ALL" || inq.status.label == statusFilter) &&
                    (batchFilter == "ALL" || inq.targetBatchId == batchFilter) &&
                    (q.isEmpty() ||
                        inq.fullName.lowercase(Locale.ROOT).contains(q) ||
                        inq.parentName.lowercase(Locale.ROOT).contains(q) ||
                        inq.phone.lowercase(Locale.ROOT).contains(q))
            }
            .sortedByDescending { it.createdAt }
    }

    fun openNewForm() {
        editingId = null
        fullName = ""
        parentName = ""
        phone = ""
        currentGrade = InstituteConfig.CLASS_NAMES.first()
        targetBatchId = data.batches.firstOrNull()?.id ?: "batch-10-cbse-a"
        subjectsInterested = listOf("Mathematics", "Physics")
        expectedJoiningDate = "2026-12-15"
        status = InquiryStatus.NEW_INQUIRY
        remarks = ""
        formError = ""
        formOpen = true
    }

    fun openEditForm(inq: RegistrationInquiry) {
        editingId = inq.id
        fullName = inq.fullName
        parentName = inq.parentName
        phone = inq.phone
        currentGrade = inq.currentGrade
        targetBatchId = inq.targetBatchId
        subjectsInterested = inq.subjectsInterested
        expectedJoiningDate = inq.expectedJoiningDate
        status = inq.status
        remarks = inq.remarks
        formError = ""
        formOpen = true
    }

    fun batchNameLookup(id: String): String = AcademicCalculations.getBatchName(data.batches, id)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("registrations_view")
    ) {
        // Header + Exports + Add Inquiry
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    Text(
                        text = "Student Admissions & Registrations",
                        style = MaterialTheme.typography.headlineMedium,
                        color = BrandColors.InkPrimary
                    )
                    Text(
                        text = "Track upcoming student inquiries and confirm admissions directly into active batches",
                        fontSize = 13.5.sp,
                        color = BrandColors.InkSecondary
                    )
                }

                ExportBarButtons(
                    enabled = filteredInquiries.isNotEmpty(),
                    compact = true,
                    onExportPdf = {
                        val file = ReportExporter.exportRegistrationsPDF(context, filteredInquiries, ::batchNameLookup)
                        onExportFeedback("Exported $file")
                    },
                    onExportExcel = {
                        val file = ReportExporter.exportRegistrationsExcel(context, filteredInquiries, ::batchNameLookup)
                        onExportFeedback("Exported $file")
                    },
                    onExportWord = {
                        val file = ReportExporter.exportRegistrationsWord(context, filteredInquiries, ::batchNameLookup)
                        onExportFeedback("Exported $file")
                    }
                )

                Button(
                    onClick = ::openNewForm,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.Crimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
                        .testTag("add_inquiry_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Inquiry", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (enrollBanner.isNotEmpty()) {
            item {
                Surface(
                    color = BrandColors.InputCream,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrandColors.EmeraldSuccess.copy(alpha = 0.35f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = enrollBanner,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = BrandColors.EmeraldDark,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { enrollBanner = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss enrollment notice", tint = BrandColors.EmeraldDark)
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
                        CreamDropdownSelector(
                            label = "Inquiry Status",
                            selectedValue = statusFilter,
                            options = listOf(SelectOption("ALL", "All Statuses")) +
                                InquiryStatus.entries.map { SelectOption(it.label, it.label) },
                            onSelect = { statusFilter = it },
                            modifier = Modifier.weight(1f),
                            testTag = "reg_status_filter"
                        )
                        CreamDropdownSelector(
                            label = "Target Batch",
                            selectedValue = batchFilter,
                            options = listOf(SelectOption("ALL", "All Target Batches")) +
                                data.batches.map { SelectOption(it.id, it.name) },
                            onSelect = { batchFilter = it },
                            modifier = Modifier.weight(1f),
                            testTag = "reg_batch_filter"
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search Name or Phone") },
                        placeholder = { Text("Student, parent, or phone...", fontSize = 13.sp, color = BrandColors.InkMuted) },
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
                            .testTag("reg_search_input")
                    )
                }
            }
        }

        if (filteredInquiries.isEmpty()) {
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
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = BrandColors.InkMuted, modifier = Modifier.size(34.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No registration inquiries found",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrandColors.InkPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Add a new prospective student inquiry or adjust the filters above.",
                            fontSize = 13.sp,
                            color = BrandColors.InkSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredInquiries, key = { it.id }) { inq ->
                val isConfirmed = inq.status == InquiryStatus.CONFIRMED && !inq.enrolledStudentId.isNullOrBlank()
                val statusColor = when (inq.status) {
                    InquiryStatus.CONFIRMED -> BrandColors.EmeraldDark
                    InquiryStatus.FEE_PENDING -> BrandColors.AmberDark
                    InquiryStatus.DEMO_SCHEDULED -> BrandColors.CrimsonDark
                    InquiryStatus.NEW_INQUIRY -> BrandColors.InkPrimary
                }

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
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = inq.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BrandColors.InkPrimary
                                )
                                Text(
                                    text = "${inq.id} · Guardian: ${inq.parentName} · ${inq.phone}",
                                    fontSize = 12.sp,
                                    color = BrandColors.InkSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = inq.status.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }

                        HorizontalDivider(color = BrandColors.OutlineSubtle)

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Target Batch", fontSize = 11.sp, color = BrandColors.InkMuted)
                                Text(batchNameLookup(inq.targetBatchId), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.InkPrimary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Current Grade", fontSize = 11.sp, color = BrandColors.InkMuted)
                                Text(inq.currentGrade, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.InkPrimary)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Expected Joining", fontSize = 11.sp, color = BrandColors.InkMuted)
                                Text(inq.expectedJoiningDate, fontFamily = JetBrainsMonoFamily, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.InkPrimary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Subjects", fontSize = 11.sp, color = BrandColors.InkMuted)
                                Text(inq.subjectsInterested.joinToString(", "), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.InkPrimary)
                            }
                        }

                        if (inq.remarks.isNotBlank()) {
                            Text(
                                text = "Remarks: ${inq.remarks}",
                                fontSize = 12.5.sp,
                                color = BrandColors.InkSecondary
                            )
                        }

                        HorizontalDivider(color = BrandColors.OutlineSubtle)

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { openEditForm(inq) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = BrandColors.InputCream,
                                    contentColor = BrandColors.InkPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Edit Details", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }

                            if (isConfirmed) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = BrandColors.EmeraldDark, modifier = Modifier.size(16.dp))
                                    val enrolledIdSuffix = inq.enrolledStudentId?.let { " · $it" } ?: ""
                                    Text("Enrolled$enrolledIdSuffix", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.EmeraldDark)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        val creds = onConfirmAndEnroll(inq.id)
                                        if (creds != null) {
                                            val (newUserId, pwd) = creds
                                            enrollBanner = "Enrolled ${inq.fullName} into ${batchNameLookup(inq.targetBatchId)} (User ID: $newUserId · 10-Digit Password: $pwd)."
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrandColors.EmeraldSuccess,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("enroll_button_${inq.id}")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Confirm & Enroll", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Registration Modal
    if (formOpen) {
        Dialog(
            onDismissRequest = { formOpen = false },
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
                            text = if (editingId != null) "Edit Registration Inquiry" else "New Prospective Student Inquiry",
                            style = MaterialTheme.typography.titleLarge,
                            color = BrandColors.InkPrimary
                        )
                        IconButton(onClick = { formOpen = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close registration form", tint = BrandColors.InkSecondary)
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
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name *") },
                            placeholder = { Text("Student full name") },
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
                                .testTag("inq_name_input")
                        )

                        OutlinedTextField(
                            value = parentName,
                            onValueChange = { parentName = it },
                            label = { Text("Parent / Guardian Name *") },
                            placeholder = { Text("Parent name") },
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
                                .testTag("inq_parent_input")
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone Number *") },
                            placeholder = { Text("+91 98...") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BrandColors.InputCream,
                                unfocusedContainerColor = BrandColors.InputCream,
                                focusedBorderColor = BrandColors.Crimson,
                                unfocusedBorderColor = BrandColors.OutlineStrong
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inq_phone_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            CreamDropdownSelector(
                                label = "Class",
                                selectedValue = currentGrade,
                                options = InstituteConfig.CLASS_NAMES.map { SelectOption(it, it) },
                                onSelect = { currentGrade = it },
                                modifier = Modifier.weight(1f)
                            )
                            CreamDropdownSelector(
                                label = "Target Batch",
                                selectedValue = targetBatchId,
                                options = data.batches.map { SelectOption(it.id, it.name) },
                                onSelect = { targetBatchId = it },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        DatePickerField(
                            label = "Expected Joining Date",
                            dateString = expectedJoiningDate,
                            onDateSelected = { expectedJoiningDate = it }
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Subjects Interested",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.InkPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InstituteConfig.DEFAULT_SUBJECTS.forEach { subj ->
                                    val selected = subjectsInterested.contains(subj)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) BrandColors.Crimson else BrandColors.InputCream)
                                            .border(
                                                1.dp,
                                                if (selected) BrandColors.Crimson else BrandColors.OutlineSubtle,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                subjectsInterested = if (selected) {
                                                    subjectsInterested - subj
                                                } else {
                                                    subjectsInterested + subj
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = subj,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) Color.White else BrandColors.InkPrimary
                                        )
                                    }
                                }
                            }
                        }

                        CreamDropdownSelector(
                            label = "Inquiry Status",
                            selectedValue = status,
                            options = InquiryStatus.entries.map { SelectOption(it, it.label) },
                            onSelect = { status = it }
                        )

                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            label = { Text("Remarks") },
                            placeholder = { Text("Counseling notes, demo feedback, or fee schedule...") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BrandColors.InputCream,
                                unfocusedContainerColor = BrandColors.InputCream,
                                focusedBorderColor = BrandColors.Crimson,
                                unfocusedBorderColor = BrandColors.OutlineStrong
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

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
                            onClick = { formOpen = false },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = BrandColors.InputCream)
                        ) {
                            Text("Cancel", color = BrandColors.InkPrimary, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                if (fullName.isBlank() || parentName.isBlank() || phone.isBlank()) {
                                    formError = "Full Name, Parent/Guardian Name, and Phone Number are required."
                                    return@Button
                                }
                                if (subjectsInterested.isEmpty()) {
                                    formError = "Select at least one subject of interest."
                                    return@Button
                                }
                                val existing = editingId?.let { id ->
                                    data.registrations.firstOrNull { it.id == id }
                                }
                                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                val record = RegistrationInquiry(
                                    id = existing?.id ?: "REG-${System.currentTimeMillis().toString().takeLast(4)}",
                                    fullName = fullName.trim(),
                                    parentName = parentName.trim(),
                                    phone = phone.trim(),
                                    currentGrade = currentGrade.trim().ifEmpty { InstituteConfig.CLASS_NAMES.first() },
                                    targetBatchId = targetBatchId,
                                    subjectsInterested = subjectsInterested,
                                    expectedJoiningDate = expectedJoiningDate,
                                    status = status,
                                    remarks = remarks.trim(),
                                    enrolledStudentId = existing?.enrolledStudentId,
                                    createdAt = existing?.createdAt ?: today
                                )
                                onAddOrUpdateInquiry(record)
                                formOpen = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.Crimson,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("save_inquiry_submit")
                        ) {
                            Text(
                                text = if (editingId != null) "Save Changes" else "Save Inquiry",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
