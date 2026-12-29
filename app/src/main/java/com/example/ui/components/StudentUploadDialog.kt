package com.example.ui.components

import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.config.InstituteConfig
import com.example.data.ParsedImportResult
import com.example.data.StudentImportParser
import com.example.domain.AcademicCalculations
import com.example.model.Batch
import com.example.model.Student
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StudentUploadDialog(
    batches: List<Batch>,
    existingStudents: List<Student>,
    initialTab: Int = 0, // 0 = Excel/PDF Upload, 1 = Add/Edit Student
    editingStudent: Student? = null,
    onImportConfirmed: (ParsedImportResult) -> Unit,
    onSaveSingleStudent: (originalStudentId: String?, student: Student) -> Unit,
    onDeleteStudent: ((studentId: String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember(initialTab, editingStudent) {
        mutableIntStateOf(if (editingStudent != null) 1 else initialTab)
    }
    var confirmDeleteOpen by remember { mutableStateOf(false) }

    // Excel / PDF upload state
    var isParsing by remember { mutableStateOf(false) }
    var parseError by remember { mutableStateOf("") }
    var parsedResult by remember { mutableStateOf<ParsedImportResult?>(null) }

    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            isParsing = true
            parseError = ""
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        StudentImportParser.parseUri(context, uri, batches, existingStudents)
                    }
                    parsedResult = result
                } catch (e: Exception) {
                    parseError = e.localizedMessage ?: "Failed to read the selected spreadsheet or PDF."
                } finally {
                    isParsing = false
                }
            }
        }
    }

    // Manual Add / Edit Student state
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var stuName by remember(editingStudent) { mutableStateOf(editingStudent?.name ?: "") }
    var stuBatchId by remember(editingStudent, batches) {
        mutableStateOf(editingStudent?.batchId ?: batches.firstOrNull()?.id ?: "batch-x-cbse-1")
    }
    var stuUserId by remember(editingStudent) { mutableStateOf(editingStudent?.id ?: "") }
    var userIdManuallyEdited by remember(editingStudent) { mutableStateOf(editingStudent != null) }
    var stuPassword by remember(editingStudent) {
        mutableStateOf(editingStudent?.password ?: InstituteConfig.DEFAULT_PARENT_PASSWORD)
    }
    var passwordManuallyEdited by remember(editingStudent) { mutableStateOf(editingStudent != null) }

    var fatherName by remember(editingStudent) {
        mutableStateOf(
            editingStudent?.fatherName?.ifBlank { editingStudent.parentName } ?: ""
        )
    }
    var fatherPhone by remember(editingStudent) {
        mutableStateOf(
            editingStudent?.fatherPhone?.ifBlank { editingStudent.phone } ?: ""
        )
    }
    var motherName by remember(editingStudent) { mutableStateOf(editingStudent?.motherName ?: "") }
    var motherPhone by remember(editingStudent) { mutableStateOf(editingStudent?.motherPhone ?: "") }

    var stuSchool by remember(editingStudent) { mutableStateOf(editingStudent?.schoolName ?: "") }
    var stuJoined by remember(editingStudent) { mutableStateOf(editingStudent?.joinedDate ?: today) }
    var manualError by remember { mutableStateOf("") }

    fun autoGeneratedUserId(batchId: String, name: String): String {
        return AcademicCalculations.generateStudentUserId(
            batchIdOrName = batchId,
            studentName = name.ifBlank { "student" },
            existingStudents = existingStudents,
            excludeStudentId = editingStudent?.id
        )
    }

    fun autoGeneratedPassword(fPhone: String, mPhone: String): String {
        return AcademicCalculations.generateStudentPassword(fPhone.ifBlank { mPhone })
    }

    val effectiveUserId = if (userIdManuallyEdited) {
        stuUserId.trim().uppercase(Locale.ROOT)
    } else {
        autoGeneratedUserId(stuBatchId, stuName)
    }
    val effectivePassword = if (passwordManuallyEdited) {
        stuPassword.trim().uppercase(Locale.ROOT)
    } else {
        autoGeneratedPassword(fatherPhone, motherPhone)
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = BrandColors.InputCream,
        unfocusedContainerColor = BrandColors.InputCream,
        focusedBorderColor = BrandColors.Crimson,
        unfocusedBorderColor = BrandColors.OutlineStrong
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ObsidianChromeOpaqueMatteCard(
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 14.dp,
            borderWidth = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 20.dp)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingStudent != null) "Edit Student Record" else "Add & Upload Student Data",
                                style = MaterialTheme.typography.titleLarge,
                                color = BrandColors.PureWhite
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (editingStudent != null) {
                                    "Update student profile, Father & Mother details, and Parent login credentials"
                                } else {
                                    "Attach Excel (.xlsx/.csv) or PDF sheets, or enter a student manually"
                                },
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = BrandColors.AquaIce
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close dialog", tint = BrandColors.PureWhite)
                        }
                    }
                }
                HorizontalDivider(color = BrandColors.OceanTeal.copy(alpha = 0.45f))

                if (editingStudent == null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BrandColors.InputCream)
                            .padding(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 42.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (activeTab == 0) BrandColors.Crimson else Color.Transparent)
                                .clickable { activeTab = 0 }
                                .testTag("tab_upload_sheet")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.UploadFile,
                                contentDescription = null,
                                tint = if (activeTab == 0) Color.White else BrandColors.InkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Excel / PDF",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (activeTab == 0) Color.White else BrandColors.InkPrimary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 42.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (activeTab == 1) BrandColors.Crimson else Color.Transparent)
                                .clickable { activeTab = 1 }
                                .testTag("tab_manual_student")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PersonAdd,
                                contentDescription = null,
                                tint = if (activeTab == 1) Color.White else BrandColors.InkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add Student",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (activeTab == 1) Color.White else BrandColors.InkPrimary
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    if (activeTab == 0 && editingStudent == null) {
                        Surface(
                            color = BrandColors.InputCream,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text(
                                    text = "Supported Sheets & Columns",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.InkPrimary
                                )
                                Text(
                                    text = "• Excel (.xlsx / .csv) with multiple batch sheets or PDF score sheets\n" +
                                        "• Detects Student Name, Batch, Father & Mother Name/Phone, School Name, Attendance, and Weekly Marks\n" +
                                        "• Auto-generates User IDs (26XCBSEAADYA, 26XICSEAAPTI, 26IXCBSEAARUSH) & Parent Passwords (THYNK12345 default)",
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = BrandColors.InkSecondary
                                )
                            }
                        }

                        Button(
                            onClick = {
                                documentLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/vnd.ms-excel",
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "application/pdf"
                                    )
                                )
                            },
                            enabled = !isParsing,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.Crimson,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("choose_excel_pdf_button")
                        ) {
                            if (isParsing) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Reading File...", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Choose Excel (.xlsx/.csv) or PDF", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (parseError.isNotBlank()) {
                            Text(
                                text = parseError,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.RedAbsentBg
                            )
                        }

                        parsedResult?.let { res ->
                            Surface(
                                color = BrandColors.InputCream,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = BrandColors.EmeraldDark, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "${res.fileName} (${res.sourceFormat})",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandColors.InkPrimary
                                        )
                                    }
                                    Text(
                                        text = "Detected: ${res.students.size} students · ${res.weeklyScores.size} test scores · ${res.studentAttendance.size} attendance logs",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BrandColors.EmeraldDark
                                    )
                                    if (res.students.isNotEmpty()) {
                                        HorizontalDivider(color = BrandColors.OutlineSubtle)
                                        Text(
                                            text = "Preview (first ${minOf(5, res.students.size)} students):",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = BrandColors.InkSecondary
                                        )
                                        res.students.take(5).forEach { st ->
                                            val bName = res.batches.firstOrNull { it.id == st.batchId }?.name ?: st.batchId
                                            Text(
                                                text = "${st.name} ($bName) · ID: ${st.id} · Pwd: ${st.password}${if (st.schoolName.isNotBlank()) " · ${st.schoolName}" else ""}",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 11.sp,
                                                color = BrandColors.InkPrimary
                                            )
                                        }
                                    }
                                    res.warnings.forEach { w ->
                                        Text(
                                            text = "Note: $w",
                                            fontSize = 11.5.sp,
                                            color = BrandColors.AmberDark
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Manual Student Add / Edit Form
                        OutlinedTextField(
                            value = stuName,
                            onValueChange = {
                                stuName = it
                                manualError = ""
                            },
                            label = { Text("Student Full Name *") },
                            placeholder = { Text("e.g. Ananya S Raman") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = textFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_student_name")
                        )

                        CreamDropdownSelector(
                            label = "Batch *",
                            selectedValue = stuBatchId,
                            options = batches.map { SelectOption(it.id, it.name) },
                            onSelect = { stuBatchId = it },
                            testTag = "manual_student_batch"
                        )

                        // Mother Details Section
                        Surface(
                            color = BrandColors.InputCream.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = "Mother's Details",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.CrimsonDark
                                )
                                OutlinedTextField(
                                    value = motherName,
                                    onValueChange = { motherName = it; manualError = "" },
                                    label = { Text("Mother's Name") },
                                    placeholder = { Text("e.g. Lakshmi Raman") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = textFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_mother_name")
                                )
                                OutlinedTextField(
                                    value = motherPhone,
                                    onValueChange = { motherPhone = it; manualError = "" },
                                    label = { Text("Mother's Phone Number") },
                                    placeholder = { Text("e.g. +91 98450 12345") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = textFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_mother_phone")
                                )
                            }
                        }

                        // Father Details Section
                        Surface(
                            color = BrandColors.InputCream.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    text = "Father's Details",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.CrimsonDark
                                )
                                OutlinedTextField(
                                    value = fatherName,
                                    onValueChange = { fatherName = it; manualError = "" },
                                    label = { Text("Father's Name") },
                                    placeholder = { Text("e.g. Ramanathan S") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = textFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_father_name")
                                )
                                OutlinedTextField(
                                    value = fatherPhone,
                                    onValueChange = { fatherPhone = it; manualError = "" },
                                    label = { Text("Father's Phone Number") },
                                    placeholder = { Text("e.g. +91 98450 54321") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = textFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_father_phone")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = stuSchool,
                            onValueChange = { stuSchool = it },
                            label = { Text("School Name") },
                            placeholder = { Text("e.g. National Public School") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = textFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_student_school")
                        )

                        DatePickerField(
                            label = "Joined Date",
                            dateString = stuJoined,
                            onDateSelected = { stuJoined = it }
                        )

                        // Editable Parent Login Credentials Section
                        Surface(
                            color = BrandColors.InputCream,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "Parent Portal Login Credentials (Editable)",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.CrimsonDark
                                )
                                Text(
                                    text = "Changing the User ID or Password syncs across the cloud portal so parents sign in immediately with the updated credentials.",
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = BrandColors.InkSecondary
                                )

                                OutlinedTextField(
                                    value = effectiveUserId,
                                    onValueChange = { next ->
                                        userIdManuallyEdited = true
                                        stuUserId = next.filter { !it.isWhitespace() }.uppercase(Locale.ROOT).take(48)
                                        manualError = ""
                                    },
                                    label = { Text("Parent User ID *") },
                                    placeholder = { Text("e.g. 26XCBSEAADYA") },
                                    trailingIcon = {
                                        TextButton(
                                            onClick = {
                                                userIdManuallyEdited = false
                                                stuUserId = autoGeneratedUserId(stuBatchId, stuName)
                                                manualError = ""
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Auto", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        keyboardType = KeyboardType.Ascii
                                    ),
                                    textStyle = TextStyle(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 13.5.sp,
                                        color = BrandColors.InkPrimary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = textFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_student_userid")
                                )

                                OutlinedTextField(
                                    value = effectivePassword,
                                    onValueChange = { next ->
                                        passwordManuallyEdited = true
                                        stuPassword = next.filter { it.isLetterOrDigit() }.uppercase(Locale.ROOT).take(20)
                                        manualError = ""
                                    },
                                    label = { Text("Parent Password *") },
                                    placeholder = { Text("e.g. THYNK12345 (5-20 chars)") },
                                    trailingIcon = {
                                        TextButton(
                                            onClick = {
                                                passwordManuallyEdited = false
                                                stuPassword = autoGeneratedPassword(fatherPhone, motherPhone)
                                                manualError = ""
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Auto", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        keyboardType = KeyboardType.Ascii
                                    ),
                                    textStyle = TextStyle(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 13.5.sp,
                                        color = BrandColors.InkPrimary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = textFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_student_password")
                                )
                            }
                        }

                        if (manualError.isNotBlank()) {
                            Text(
                                text = manualError,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.RedAbsentBg
                            )
                        }
                    }
                }

                HorizontalDivider(color = BrandColors.OutlineSubtle)
                val isEditWithDelete = editingStudent != null && onDeleteStudent != null
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (isEditWithDelete) {
                        OutlinedButton(
                            onClick = { confirmDeleteOpen = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.75.dp, BrandColors.RedAbsentBg.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = BrandColors.RedAbsentSurface,
                                contentColor = BrandColors.RedAbsentBg
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("delete_student_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete student",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Delete",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.75.dp, BrandColors.OutlineStrong.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = BrandColors.InputCream,
                            contentColor = BrandColors.InkPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cancel_student_dialog_button")
                    ) {
                        Text(
                            text = "Cancel",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (activeTab == 0 && editingStudent == null) {
                        val currentParsed = parsedResult
                        val ready = currentParsed != null && (
                            currentParsed.students.isNotEmpty() ||
                                currentParsed.weeklyScores.isNotEmpty() ||
                                currentParsed.studentAttendance.isNotEmpty()
                            )
                        Button(
                            onClick = {
                                currentParsed?.let {
                                    onImportConfirmed(it)
                                    onDismiss()
                                }
                            },
                            enabled = ready,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.Crimson,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("confirm_import_button")
                        ) {
                            Text(
                                text = "Import & Sync",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                val cleanName = stuName.trim()
                                if (cleanName.isEmpty()) {
                                    manualError = "Student name is required."
                                    return@Button
                                }
                                val idCheck = AcademicCalculations.validateStudentUserId(
                                    userId = effectiveUserId,
                                    existingStudents = existingStudents,
                                    originalStudentId = editingStudent?.id
                                )
                                if (!idCheck.valid) {
                                    manualError = idCheck.error ?: "Invalid Student User ID."
                                    return@Button
                                }
                                val pwdCheck = AcademicCalculations.validateParentPassword(effectivePassword)
                                if (!pwdCheck.valid) {
                                    manualError = pwdCheck.error ?: "Invalid Parent Password."
                                    return@Button
                                }

                                val cleanFatherName = fatherName.trim()
                                val cleanFatherPhone = fatherPhone.trim()
                                val cleanMotherName = motherName.trim()
                                val cleanMotherPhone = motherPhone.trim()
                                val combinedParent = cleanFatherName
                                    .ifBlank { cleanMotherName }
                                    .ifBlank { "Parent of ${cleanName.substringBefore(' ')}" }
                                val combinedPhone = cleanFatherPhone.ifBlank { cleanMotherPhone }

                                val student = Student(
                                    id = idCheck.value ?: effectiveUserId,
                                    name = cleanName,
                                    batchId = stuBatchId,
                                    password = pwdCheck.value ?: effectivePassword,
                                    parentName = combinedParent,
                                    phone = combinedPhone,
                                    schoolName = stuSchool.trim(),
                                    joinedDate = stuJoined,
                                    motherName = cleanMotherName,
                                    motherPhone = cleanMotherPhone,
                                    fatherName = cleanFatherName,
                                    fatherPhone = cleanFatherPhone
                                )
                                onSaveSingleStudent(editingStudent?.id, student)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.Crimson,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(if (isEditWithDelete) 1f else 1.35f)
                                .height(48.dp)
                                .testTag("save_manual_student_button")
                        ) {
                            Text(
                                text = if (editingStudent != null) "Save & Sync" else "Add & Sync",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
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

    if (confirmDeleteOpen && editingStudent != null && onDeleteStudent != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteOpen = false },
            containerColor = BrandColors.WarmIvorySoft,
            titleContentColor = BrandColors.InkPrimary,
            textContentColor = BrandColors.InkSecondary,
            title = {
                Text("Delete Student Record?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Remove ${editingStudent.name} (${editingStudent.id}) along with their attendance and test score history from the portal?",
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteOpen = false
                        onDeleteStudent(editingStudent.id)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.RedAbsentBg,
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete Permanently", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteOpen = false }) {
                    Text("Cancel", color = BrandColors.InkSecondary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
