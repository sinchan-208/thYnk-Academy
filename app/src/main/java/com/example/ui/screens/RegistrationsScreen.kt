package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.export.ExportFormat
import com.example.export.ExportPreviewPayload
import com.example.export.ReportExporter
import com.example.model.AcademicDataState
import com.example.model.InquiryStatus
import com.example.model.RegistrationInquiry
import com.example.ui.components.CreamDropdownSelector
import com.example.ui.components.DatePickerField
import com.example.ui.components.ExportBarButtons
import com.example.ui.components.ExportPreviewDialog
import com.example.ui.components.SelectOption
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BATCH_SLOT_OPTIONS = listOf("BATCH - 01", "BATCH - 02", "BATCH - 03", "BATCH - 04")
private val ADMISSION_PAYMENT_OPTIONS = listOf(
    "1st Installment",
    "Full payment",
    "Incomplete payment"
)
private val SECOND_INSTALLMENT_PAYMENT_OPTIONS = listOf(
    "2nd Installment",
    "Incomplete payment"
)
private val PAYMENT_ENTRY_OPTIONS = listOf("Enter Amount", "Pending")
private val PAYMENT_MODES = listOf("Cash", "UPI")

private fun formatBatchSlotLabel(rawBatchIdOrLabel: String): String {
    val clean = rawBatchIdOrLabel.trim().uppercase(Locale.ROOT)
    return when {
        clean in BATCH_SLOT_OPTIONS -> clean
        clean.endsWith("-1") || clean.endsWith("- I") || clean.contains("01") -> "BATCH - 01"
        clean.endsWith("-2") || clean.endsWith("- II") || clean.contains("02") -> "BATCH - 02"
        clean.endsWith("-3") || clean.endsWith("- III") || clean.contains("03") -> "BATCH - 03"
        clean.endsWith("-4") || clean.endsWith("- IV") || clean.contains("04") -> "BATCH - 04"
        else -> "BATCH - 01"
    }
}

private fun paymentOptionsForType(type: InquiryStatus): List<String> = when (type) {
    InquiryStatus.ADMISSION -> ADMISSION_PAYMENT_OPTIONS
    InquiryStatus.SECOND_INSTALLMENT -> SECOND_INSTALLMENT_PAYMENT_OPTIONS
    InquiryStatus.NEW_INQUIRY -> emptyList()
}

private fun computeRemainingAmount(amountToBePaid: String, amountPaid: String): String {
    val total = amountToBePaid.trim().replace(",", "").toDoubleOrNull() ?: 0.0
    val paid = amountPaid.trim().replace(",", "").toDoubleOrNull() ?: 0.0
    val diff = (total - paid).coerceAtLeast(0.0)
    return if (amountToBePaid.isBlank() && amountPaid.isBlank()) {
        ""
    } else {
        AcademicCalculations.formatMarkNumber(diff)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegistrationsScreen(
    data: AcademicDataState,
    onAddOrUpdateInquiry: (RegistrationInquiry) -> Unit,
    onDeleteInquiry: (String) -> Unit,
    onConfirmAndEnroll: (String) -> Pair<String, String>?,
    onExportFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var statusFilter by remember { mutableStateOf("ALL") }
    var batchFilter by remember { mutableStateOf("ALL") }
    var dateFilter by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var formOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var deletingInquiry by remember { mutableStateOf<RegistrationInquiry?>(null) }
    var exportPreview by remember { mutableStateOf<ExportPreviewPayload?>(null) }
    var enrollBanner by remember { mutableStateOf("") }

    // Form fields (in exact requested order)
    var status by remember { mutableStateOf(InquiryStatus.NEW_INQUIRY) }
    var fullName by remember { mutableStateOf("") }
    var currentGrade by remember { mutableStateOf(InstituteConfig.CLASS_NAMES.first()) }
    var targetBatchSlot by remember { mutableStateOf(BATCH_SLOT_OPTIONS.first()) }
    var schoolName by remember { mutableStateOf("") }
    var fatherPhone by remember { mutableStateOf("") }
    var motherPhone by remember { mutableStateOf("") }
    var selectedDate by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    var installmentPaidType by remember { mutableStateOf("") }
    var paymentEntryState by remember { mutableStateOf("Enter Amount") }
    var amountPaid by remember { mutableStateOf("") }
    var amountToBePaid by remember { mutableStateOf("") }
    var modeOfPayment by remember { mutableStateOf(PAYMENT_MODES.first()) }
    var remarks by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf("") }

    val remainingAmount = remember(amountToBePaid, amountPaid) {
        computeRemainingAmount(amountToBePaid, amountPaid)
    }

    val filteredInquiries = remember(
        data.registrations,
        statusFilter,
        batchFilter,
        dateFilter,
        searchQuery
    ) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        val dFilter = dateFilter.trim()
        data.registrations
            .filter { inq ->
                val matchesStatus = statusFilter == "ALL" || inq.status.label == statusFilter
                val slotLabel = formatBatchSlotLabel(inq.targetBatchId)
                val matchesBatch = batchFilter == "ALL" || slotLabel == batchFilter
                val matchesDate = dFilter.isEmpty() ||
                    inq.expectedJoiningDate.trim() == dFilter ||
                    inq.createdAt.trim() == dFilter
                val matchesSearch = q.isEmpty() ||
                    inq.fullName.lowercase(Locale.ROOT).contains(q) ||
                    inq.parentName.lowercase(Locale.ROOT).contains(q) ||
                    inq.phone.lowercase(Locale.ROOT).contains(q) ||
                    inq.fatherPhone.lowercase(Locale.ROOT).contains(q) ||
                    inq.motherPhone.lowercase(Locale.ROOT).contains(q) ||
                    inq.schoolName.lowercase(Locale.ROOT).contains(q)
                matchesStatus && matchesBatch && matchesDate && matchesSearch
            }
            .sortedByDescending { it.expectedJoiningDate.ifBlank { it.createdAt } }
    }

    fun openNewForm() {
        editingId = null
        status = InquiryStatus.NEW_INQUIRY
        fullName = ""
        currentGrade = InstituteConfig.CLASS_NAMES.first()
        targetBatchSlot = BATCH_SLOT_OPTIONS.first()
        schoolName = ""
        fatherPhone = ""
        motherPhone = ""
        selectedDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        installmentPaidType = ""
        paymentEntryState = "Enter Amount"
        amountPaid = ""
        amountToBePaid = ""
        modeOfPayment = PAYMENT_MODES.first()
        remarks = ""
        formError = ""
        formOpen = true
    }

    fun openEditForm(inq: RegistrationInquiry) {
        editingId = inq.id
        status = inq.status
        fullName = inq.fullName
        currentGrade = inq.currentGrade.ifBlank { InstituteConfig.CLASS_NAMES.first() }
        targetBatchSlot = formatBatchSlotLabel(inq.targetBatchId)
        schoolName = inq.schoolName
        fatherPhone = inq.fatherPhone.ifBlank { inq.phone }
        motherPhone = inq.motherPhone
        selectedDate = inq.expectedJoiningDate.ifBlank {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }
        val validOptions = paymentOptionsForType(inq.status)
        installmentPaidType = if (inq.installmentPaidType in validOptions) inq.installmentPaidType else ""
        paymentEntryState = inq.paymentEntryState.ifBlank { "Enter Amount" }
        amountPaid = inq.amountPaid
        amountToBePaid = inq.amountToBePaid
        modeOfPayment = inq.modeOfPayment.ifBlank { PAYMENT_MODES.first() }
        remarks = inq.remarks
        formError = ""
        formOpen = true
    }

    fun batchDisplayLookup(id: String): String = formatBatchSlotLabel(id)

    fun resolveActualBatchId(grade: String, slotLabel: String): String {
        val normGrade = grade.lowercase(Locale.ROOT)
        val suffix = Regex("(\\d+)\\s*$").find(slotLabel.trim())
            ?.groupValues?.getOrNull(1)?.trimStart('0')?.ifBlank { "1" } ?: "1"
        val classBatches = data.batches.filter { it.className.equals(grade, ignoreCase = true) }
        return classBatches.firstOrNull { it.id.endsWith("-$suffix") }?.id
            ?: classBatches.firstOrNull()?.id
            ?: data.batches.firstOrNull {
                val n = it.id.lowercase(Locale.ROOT)
                (normGrade.contains("ix") && n.contains("ix")) ||
                    (normGrade.contains("icse") && n.contains("icse")) ||
                    (normGrade.contains("10 cbse") && n.contains("x-cbse"))
            }?.id
            ?: data.batches.firstOrNull()?.id
            ?: "batch-x-cbse-1"
    }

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
                com.example.ui.components.ObsidianChromeDarkCard(
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 6.dp,
                    borderWidth = 0.75.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Student Admissions & Registrations",
                            style = MaterialTheme.typography.headlineMedium,
                            color = BrandColors.PureWhite
                        )
                        Text(
                            text = "Track student inquiries, admissions, and fee installments across active batches",
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = BrandColors.AquaIce
                        )
                    }
                }

                ExportBarButtons(
                    enabled = filteredInquiries.isNotEmpty(),
                    compact = true,
                    onExportPdf = {
                        val snapshot = filteredInquiries
                        scope.launch {
                            val preview = withContext(Dispatchers.IO) {
                                ReportExporter.buildRegistrationsPreview(context, ExportFormat.PDF, snapshot, ::batchDisplayLookup)
                            }
                            exportPreview = preview
                        }
                    },
                    onExportExcel = {
                        val snapshot = filteredInquiries
                        scope.launch {
                            val preview = withContext(Dispatchers.IO) {
                                ReportExporter.buildRegistrationsPreview(context, ExportFormat.EXCEL, snapshot, ::batchDisplayLookup)
                            }
                            exportPreview = preview
                        }
                    },
                    onExportWord = {
                        val snapshot = filteredInquiries
                        scope.launch {
                            val preview = withContext(Dispatchers.IO) {
                                ReportExporter.buildRegistrationsPreview(context, ExportFormat.WORD, snapshot, ::batchDisplayLookup)
                            }
                            exportPreview = preview
                        }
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
                        .defaultMinSize(minHeight = 48.dp)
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
                    shape = RoundedCornerShape(12.dp)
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

        // Filters + Search by Date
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
                        CreamDropdownSelector(
                            label = "Inquiry Type",
                            selectedValue = statusFilter,
                            options = listOf(SelectOption("ALL", "All Types")) +
                                InquiryStatus.entries.map { SelectOption(it.label, it.label) },
                            onSelect = { statusFilter = it },
                            modifier = Modifier.weight(1f),
                            testTag = "reg_status_filter"
                        )
                        CreamDropdownSelector(
                            label = "Target Batch",
                            selectedValue = batchFilter,
                            options = listOf(SelectOption("ALL", "All Batches")) +
                                BATCH_SLOT_OPTIONS.map { SelectOption(it, it) },
                            onSelect = { batchFilter = it },
                            modifier = Modifier.weight(1f),
                            testTag = "reg_batch_filter"
                        )
                    }

                    // Search by Date
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DatePickerField(
                            label = "Search by Date",
                            dateString = dateFilter.ifBlank { "All dates" },
                            onDateSelected = { dateFilter = it },
                            modifier = Modifier.weight(1f),
                            testTag = "reg_search_by_date"
                        )
                        if (dateFilter.isNotBlank()) {
                            OutlinedButton(
                                onClick = { dateFilter = "" },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = BrandColors.InputCream,
                                    contentColor = BrandColors.DeepNavy
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .height(56.dp)
                                    .testTag("reg_clear_date_filter")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear date filter", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Clear", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search Name, School or Phone") },
                        placeholder = { Text("Student, school, or phone...", fontSize = 13.sp, color = BrandColors.InkMuted) },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = BrandColors.InkMuted, modifier = Modifier.size(18.dp))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BrandColors.InputCream,
                            unfocusedContainerColor = BrandColors.InputCream,
                            focusedTextColor = BrandColors.OxfordNavy,
                            unfocusedTextColor = BrandColors.OxfordNavy,
                            focusedLabelColor = BrandColors.WarmIvory,
                            unfocusedLabelColor = BrandColors.InkMuted,
                            focusedBorderColor = BrandColors.WarmIvory,
                            unfocusedBorderColor = BrandColors.WarmIvory.copy(alpha = 0.45f)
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
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = BrandColors.WarmIvory, modifier = Modifier.size(34.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No registration inquiries found",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrandColors.PureWhite,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Add a new student inquiry or adjust the filters above.",
                            fontSize = 13.sp,
                            color = BrandColors.OnNavyMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = filteredInquiries,
                key = { it.id },
                contentType = { "inquiry_card" }
            ) { inq ->
                val isEnrolled = inq.status == InquiryStatus.ADMISSION && !inq.enrolledStudentId.isNullOrBlank()
                val statusColor = when (inq.status) {
                    InquiryStatus.ADMISSION -> BrandColors.OnNavySuccess
                    InquiryStatus.SECOND_INSTALLMENT -> BrandColors.OnNavyHighlight
                    InquiryStatus.NEW_INQUIRY -> BrandColors.WarmIvory
                }

                com.example.ui.components.ObsidianChromeMatteCard(
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 4.dp,
                    borderWidth = 0.75.dp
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
                                    color = BrandColors.PureWhite
                                )
                                val phoneDisplay = buildList {
                                    if (inq.fatherPhone.isNotBlank()) add("F: ${inq.fatherPhone}")
                                    if (inq.motherPhone.isNotBlank()) add("M: ${inq.motherPhone}")
                                    if (isEmpty() && inq.phone.isNotBlank()) add(inq.phone)
                                }.joinToString(" · ")
                                Text(
                                    text = "${inq.id}${if (phoneDisplay.isNotBlank()) " · $phoneDisplay" else ""}",
                                    fontSize = 12.sp,
                                    color = BrandColors.OnNavyMuted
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

                        HorizontalDivider(color = BrandColors.WarmIvory.copy(alpha = 0.22f))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (inq.status == InquiryStatus.ADMISSION) "Selected Batch" else "Target Batch",
                                    fontSize = 11.sp,
                                    color = BrandColors.OnNavyMuted
                                )
                                Text(
                                    batchDisplayLookup(inq.targetBatchId),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.PureWhite
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Class", fontSize = 11.sp, color = BrandColors.OnNavyMuted)
                                Text(
                                    inq.currentGrade,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.PureWhite
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("School Name", fontSize = 11.sp, color = BrandColors.OnNavyMuted)
                                Text(
                                    inq.schoolName.ifBlank { "—" },
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.PureWhite
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Date", fontSize = 11.sp, color = BrandColors.OnNavyMuted)
                                Text(
                                    inq.expectedJoiningDate.ifBlank { inq.createdAt },
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BrandColors.PureWhite
                                )
                            }
                        }

                        if ((inq.status == InquiryStatus.ADMISSION || inq.status == InquiryStatus.SECOND_INSTALLMENT) &&
                            inq.installmentPaidType.isNotBlank()
                        ) {
                            Surface(
                                color = BrandColors.InputCream,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "Payment Status: ${inq.installmentPaidType}" +
                                            if (inq.modeOfPayment.isNotBlank()) " · Mode: ${inq.modeOfPayment}" else "",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandColors.DeepNavy
                                    )
                                    val detail = if (inq.installmentPaidType == "Incomplete payment") {
                                        "Total: ₹${inq.amountToBePaid.ifBlank { "0" }}  ·  Paid: ₹${inq.amountPaid.ifBlank { "0" }}  ·  Remaining: ₹${inq.remainingAmount.ifBlank { "0" }}"
                                    } else if (inq.paymentEntryState == "Pending") {
                                        "Status: Pending"
                                    } else if (inq.amountPaid.isNotBlank()) {
                                        "Amount: ₹${inq.amountPaid}"
                                    } else {
                                        ""
                                    }
                                    if (detail.isNotBlank()) {
                                        Text(
                                            text = detail,
                                            fontSize = 12.sp,
                                            color = BrandColors.InkSecondary
                                        )
                                    }
                                }
                            }
                        }

                        if (inq.remarks.isNotBlank()) {
                            Text(
                                text = "Remarks: ${inq.remarks}",
                                fontSize = 12.5.sp,
                                color = BrandColors.OnNavyMuted
                            )
                        }

                        HorizontalDivider(color = BrandColors.WarmIvory.copy(alpha = 0.22f))

                        // Manage Inquiries row: Edit, Delete, Confirm & Enroll
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("edit_inquiry_${inq.id}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit inquiry", modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }

                            OutlinedButton(
                                onClick = { deletingInquiry = inq },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.75.dp, BrandColors.RedAbsentBg.copy(alpha = 0.32f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = BrandColors.InputCream,
                                    contentColor = BrandColors.RedAbsentBg
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("delete_inquiry_${inq.id}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete inquiry", modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            if (isEnrolled) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = BrandColors.OnNavySuccess, modifier = Modifier.size(16.dp))
                                    val enrolledIdSuffix = if (inq.enrolledStudentId.isNotBlank()) " · ${inq.enrolledStudentId}" else ""
                                    Text("Enrolled$enrolledIdSuffix", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.OnNavySuccess, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        val creds = onConfirmAndEnroll(inq.id)
                                        if (creds != null) {
                                            val (newUserId, pwd) = creds
                                            enrollBanner = "Enrolled ${inq.fullName} into ${batchDisplayLookup(inq.targetBatchId)} (User ID: $newUserId · Password: $pwd)."
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrandColors.EmeraldSuccess,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("enroll_button_${inq.id}")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Enroll", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog
    val toDelete = deletingInquiry
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingInquiry = null },
            containerColor = BrandColors.WarmIvorySoft,
            title = {
                Text("Delete Inquiry?", color = BrandColors.DeepNavy, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Remove the inquiry for ${toDelete.fullName} (${toDelete.id}) from all admin devices?",
                    color = BrandColors.InkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInquiry(toDelete.id)
                        deletingInquiry = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.RedAbsentBg,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_delete_inquiry_button")
                ) {
                    Text("Delete", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingInquiry = null }) {
                    Text("Cancel", color = BrandColors.InkPrimary)
                }
            }
        )
    }

    // Export Preview Dialog (view first, download only when requested)
    val preview = exportPreview
    if (preview != null) {
        ExportPreviewDialog(
            payload = preview,
            onDownloaded = { msg -> onExportFeedback(msg) },
            onDismiss = { exportPreview = null }
        )
    }

    // Add / Edit Registration Modal — exact requested field order
    if (formOpen) {
        Dialog(
            onDismissRequest = { formOpen = false },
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
                                text = if (editingId != null) "Edit / Manage Inquiry" else "Add Inquiry",
                                style = MaterialTheme.typography.titleLarge,
                                color = BrandColors.PureWhite,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { formOpen = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close registration form", tint = BrandColors.PureWhite)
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
                        // i. Inquiry Type (ONLY 3 options: New Inquiry, Admission, Second Installment)
                        CreamDropdownSelector(
                            label = "Inquiry Type",
                            selectedValue = status,
                            options = InquiryStatus.entries.map { SelectOption(it, it.label) },
                            onSelect = { next ->
                                status = next
                                val allowed = paymentOptionsForType(next)
                                if (installmentPaidType !in allowed) {
                                    installmentPaidType = ""
                                }
                            },
                            testTag = "inq_type_dropdown"
                        )

                        // ii. Full Name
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

                        // iii. Class and Target Batch / Selected Batch (one single line, BATCH - 01..04)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            CreamDropdownSelector(
                                label = "Class",
                                selectedValue = currentGrade,
                                options = InstituteConfig.CLASS_NAMES.map { SelectOption(it, it) },
                                onSelect = { currentGrade = it },
                                modifier = Modifier.weight(1f)
                            )
                            CreamDropdownSelector(
                                label = if (status == InquiryStatus.ADMISSION) "Selected Batch" else "Target Batch",
                                selectedValue = targetBatchSlot,
                                options = BATCH_SLOT_OPTIONS.map { SelectOption(it, it) },
                                onSelect = { targetBatchSlot = it },
                                modifier = Modifier.weight(1f),
                                testTag = "inq_batch_dropdown"
                            )
                        }

                        // iv. School Name
                        OutlinedTextField(
                            value = schoolName,
                            onValueChange = { schoolName = it },
                            label = { Text("School Name") },
                            placeholder = { Text("Current school name") },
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
                                .testTag("inq_school_input")
                        )

                        // v. Father's and Mother's phone numbers
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = fatherPhone,
                                onValueChange = { fatherPhone = it },
                                label = { Text("Father's Phone", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("98...") },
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
                                    .weight(1f)
                                    .testTag("inq_father_phone_input")
                            )
                            OutlinedTextField(
                                value = motherPhone,
                                onValueChange = { motherPhone = it },
                                label = { Text("Mother's Phone", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("98...") },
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
                                    .weight(1f)
                                    .testTag("inq_mother_phone_input")
                            )
                        }

                        // vi. Date (Select from calendar)
                        DatePickerField(
                            label = "Date",
                            dateString = selectedDate,
                            onDateSelected = { selectedDate = it },
                            testTag = "inq_date_picker"
                        )

                        // Payment Status section (Admission & Second Installment with filtered options)
                        val availablePaymentOptions = paymentOptionsForType(status)
                        if (availablePaymentOptions.isNotEmpty()) {
                            Surface(
                                color = BrandColors.WarmParchment,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Text(
                                        text = "Payment Status",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandColors.DeepNavy
                                    )

                                    // Symmetrical grid for allowed Payment Status options
                                    val chunked = availablePaymentOptions.chunked(2)
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        chunked.forEach { rowOpts ->
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                rowOpts.forEach { opt ->
                                                    OptionTile(
                                                        label = opt,
                                                        selected = installmentPaidType == opt,
                                                        onClick = { installmentPaidType = opt },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (installmentPaidType.isNotBlank()) {
                                        HorizontalDivider(color = BrandColors.OutlineSubtle)

                                        if (installmentPaidType == "Incomplete payment") {
                                            OutlinedTextField(
                                                value = amountToBePaid,
                                                onValueChange = { amountToBePaid = it },
                                                label = { Text("Enter amount to be paid") },
                                                placeholder = { Text("0") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                shape = RoundedCornerShape(12.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedContainerColor = BrandColors.InputCream,
                                                    unfocusedContainerColor = BrandColors.InputCream,
                                                    focusedBorderColor = BrandColors.Crimson,
                                                    unfocusedBorderColor = BrandColors.OutlineStrong
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("inq_amount_to_be_paid")
                                            )
                                            OutlinedTextField(
                                                value = amountPaid,
                                                onValueChange = { amountPaid = it },
                                                label = { Text("Amount paid") },
                                                placeholder = { Text("0") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                shape = RoundedCornerShape(12.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedContainerColor = BrandColors.InputCream,
                                                    unfocusedContainerColor = BrandColors.InputCream,
                                                    focusedBorderColor = BrandColors.Crimson,
                                                    unfocusedBorderColor = BrandColors.OutlineStrong
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("inq_amount_paid")
                                            )
                                            OutlinedTextField(
                                                value = remainingAmount.ifBlank { "0" },
                                                onValueChange = {},
                                                readOnly = true,
                                                label = { Text("Remaining amount (Auto)") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedContainerColor = BrandColors.AquaIceSoft,
                                                    unfocusedContainerColor = BrandColors.AquaIceSoft,
                                                    focusedBorderColor = BrandColors.OceanTeal,
                                                    unfocusedBorderColor = BrandColors.OceanTeal
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("inq_remaining_amount")
                                            )
                                        } else {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                                PAYMENT_ENTRY_OPTIONS.forEach { opt ->
                                                    OptionTile(
                                                        label = opt,
                                                        selected = paymentEntryState == opt,
                                                        onClick = { paymentEntryState = opt },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                            if (paymentEntryState == "Enter Amount") {
                                                OutlinedTextField(
                                                    value = amountPaid,
                                                    onValueChange = { amountPaid = it },
                                                    label = { Text("Amount (₹)") },
                                                    placeholder = { Text("Enter amount") },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedContainerColor = BrandColors.InputCream,
                                                        unfocusedContainerColor = BrandColors.InputCream,
                                                        focusedBorderColor = BrandColors.Crimson,
                                                        unfocusedBorderColor = BrandColors.OutlineStrong
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("inq_single_amount_input")
                                                )
                                            }
                                        }

                                        // Mode of Payment (Cash / UPI)
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = "Mode of Payment",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = BrandColors.DeepNavy
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                                PAYMENT_MODES.forEach { mode ->
                                                    OptionTile(
                                                        label = mode,
                                                        selected = modeOfPayment == mode,
                                                        onClick = { modeOfPayment = mode },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            label = { Text("Remarks (Optional)") },
                            placeholder = { Text("Counseling notes or additional details...") },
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
                            onClick = { formOpen = false },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = BrandColors.InputCream),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Cancel", color = BrandColors.InkPrimary, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                if (fullName.isBlank()) {
                                    formError = "Please enter the student's Full Name."
                                    return@Button
                                }
                                if (fatherPhone.isBlank() && motherPhone.isBlank()) {
                                    formError = "Please enter Father's or Mother's phone number."
                                    return@Button
                                }
                                val existing = editingId?.let { id ->
                                    data.registrations.firstOrNull { it.id == id }
                                }
                                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                val hasPaymentSection = status == InquiryStatus.ADMISSION || status == InquiryStatus.SECOND_INSTALLMENT
                                val isIncomplete = hasPaymentSection && installmentPaidType == "Incomplete payment"
                                val resolvedBatchId = resolveActualBatchId(currentGrade, targetBatchSlot)
                                val record = RegistrationInquiry(
                                    id = existing?.id ?: "REG-${System.currentTimeMillis().toString().takeLast(6)}",
                                    fullName = fullName.trim(),
                                    parentName = existing?.parentName?.takeIf { it.isNotBlank() }
                                        ?: "Parent of ${fullName.trim().substringBefore(' ')}",
                                    phone = fatherPhone.trim().ifBlank { motherPhone.trim() },
                                    currentGrade = currentGrade.trim().ifEmpty { InstituteConfig.CLASS_NAMES.first() },
                                    targetBatchId = resolvedBatchId,
                                    subjectsInterested = existing?.subjectsInterested?.takeIf { it.isNotEmpty() }
                                        ?: InstituteConfig.DEFAULT_SUBJECTS,
                                    expectedJoiningDate = selectedDate,
                                    status = status,
                                    remarks = remarks.trim(),
                                    enrolledStudentId = existing?.enrolledStudentId,
                                    createdAt = existing?.createdAt ?: today,
                                    schoolName = schoolName.trim(),
                                    fatherPhone = fatherPhone.trim(),
                                    motherPhone = motherPhone.trim(),
                                    pendingInstallmentOption = "",
                                    installmentPaidType = if (hasPaymentSection) installmentPaidType else "",
                                    paymentEntryState = if (hasPaymentSection && !isIncomplete) paymentEntryState else "",
                                    amountPaid = if (hasPaymentSection && (isIncomplete || paymentEntryState == "Enter Amount")) amountPaid.trim() else "",
                                    amountToBePaid = if (isIncomplete) amountToBePaid.trim() else "",
                                    remainingAmount = if (isIncomplete) remainingAmount else "",
                                    modeOfPayment = if (hasPaymentSection && installmentPaidType.isNotBlank()) modeOfPayment else ""
                                )
                                onAddOrUpdateInquiry(record)
                                formOpen = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.Crimson,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("save_inquiry_submit")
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

@Composable
private fun OptionTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) BrandColors.DeepNavy else BrandColors.InputCream)
            .border(
                width = 1.dp,
                color = if (selected) BrandColors.DeepNavy else BrandColors.OutlineSubtle,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) BrandColors.PureWhite else BrandColors.InkPrimary,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis
        )
    }
}
