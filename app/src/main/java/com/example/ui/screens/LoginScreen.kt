package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.model.Batch
import com.example.model.Student
import com.example.model.UserRole
import com.example.ui.components.AcademicEmblem
import com.example.ui.components.CreamDropdownSelector
import com.example.ui.components.EmblemVariant
import com.example.ui.components.InstituteWordmark
import com.example.ui.components.SelectOption
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun LoginScreen(
    batches: List<Batch>,
    students: List<Student>,
    onPublisherLogin: () -> Unit,
    onStudentLogin: (Student) -> Unit
) {
    var activeRoleTab by remember { mutableStateOf(UserRole.PUBLISHER) }

    // Publisher state
    var pin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }

    // Student state
    var selectedBatchId by remember(batches) { mutableStateOf(batches.firstOrNull()?.id ?: "") }
    val batchStudents = remember(students, selectedBatchId) {
        students.filter { it.batchId == selectedBatchId }
    }
    var selectedStudentId by remember(batchStudents) {
        mutableStateOf(batchStudents.firstOrNull()?.id ?: "")
    }
    var studentPassword by remember { mutableStateOf("") }
    var showStudentPassword by remember { mutableStateOf(false) }
    var studentError by remember { mutableStateOf("") }

    val selectedStudent = remember(students, selectedStudentId, selectedBatchId) {
        students.firstOrNull { it.id == selectedStudentId && it.batchId == selectedBatchId }
    }
    val activeDemoPassword = selectedStudent?.password ?: "9845011201"

    fun submitPublisher() {
        val check = AcademicCalculations.validateSixDigitPin(pin)
        if (!check.valid) {
            pinError = check.error ?: "Please enter a valid 6-digit PIN."
            return
        }
        if (pin.trim() != InstituteConfig.DEMO_PUBLISHER_PIN) {
            pinError = "Incorrect 6-digit PIN. Please check the demo PIN and try again."
            return
        }
        pinError = ""
        onPublisherLogin()
    }

    fun submitStudent() {
        studentError = ""
        val target = students.firstOrNull { it.id == selectedStudentId && it.batchId == selectedBatchId }
        if (target == null) {
            studentError = "Please select a valid batch and student."
            return
        }
        val pwdCheck = AcademicCalculations.validateTenDigitPassword(studentPassword)
        if (!pwdCheck.valid) {
            studentError = pwdCheck.error ?: "Password must be exactly 10 digits."
            return
        }
        if (studentPassword.trim() != target.password) {
            studentError = "Incorrect 10-digit password for the selected student."
            return
        }
        onStudentLogin(target)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandColors.WarmParchment)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val isWide = maxWidth >= 780.dp
        val scrollState = rememberScrollState()

        Box(
            contentAlignment = if (isWide) Alignment.Center else Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            if (isWide) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.widthIn(max = 980.dp)
                ) {
                    IdentityHeroCard(
                        batchCount = batches.size,
                        studentCount = students.size,
                        modifier = Modifier.weight(0.44f)
                    )
                    LoginFormCard(
                        activeRoleTab = activeRoleTab,
                        onSelectRole = { role ->
                            activeRoleTab = role
                            pinError = ""
                            studentError = ""
                        },
                        pin = pin,
                        onPinChange = { next ->
                            pin = next.filter { it.isDigit() }.take(6)
                            if (pinError.isNotEmpty()) pinError = ""
                        },
                        pinError = pinError,
                        onFillDemoPin = {
                            pin = InstituteConfig.DEMO_PUBLISHER_PIN
                            pinError = ""
                        },
                        onSubmitPublisher = ::submitPublisher,
                        batches = batches,
                        selectedBatchId = selectedBatchId,
                        onBatchChange = { nextBatch ->
                            selectedBatchId = nextBatch
                            selectedStudentId = students.firstOrNull { it.batchId == nextBatch }?.id ?: ""
                            studentPassword = ""
                            studentError = ""
                        },
                        batchStudents = batchStudents,
                        selectedStudentId = selectedStudentId,
                        onStudentChange = { nextStudent ->
                            selectedStudentId = nextStudent
                            studentPassword = ""
                            studentError = ""
                        },
                        studentPassword = studentPassword,
                        onStudentPasswordChange = { next ->
                            studentPassword = next.filter { it.isDigit() }.take(10)
                            if (studentError.isNotEmpty()) studentError = ""
                        },
                        showStudentPassword = showStudentPassword,
                        onToggleShowPassword = { showStudentPassword = !showStudentPassword },
                        activeDemoPassword = activeDemoPassword,
                        onFillDemoPassword = {
                            studentPassword = activeDemoPassword
                            studentError = ""
                        },
                        studentError = studentError,
                        onSubmitStudent = ::submitStudent,
                        modifier = Modifier.weight(0.56f)
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                ) {
                    IdentityHeroCard(
                        batchCount = batches.size,
                        studentCount = students.size,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LoginFormCard(
                        activeRoleTab = activeRoleTab,
                        onSelectRole = { role ->
                            activeRoleTab = role
                            pinError = ""
                            studentError = ""
                        },
                        pin = pin,
                        onPinChange = { next ->
                            pin = next.filter { it.isDigit() }.take(6)
                            if (pinError.isNotEmpty()) pinError = ""
                        },
                        pinError = pinError,
                        onFillDemoPin = {
                            pin = InstituteConfig.DEMO_PUBLISHER_PIN
                            pinError = ""
                        },
                        onSubmitPublisher = ::submitPublisher,
                        batches = batches,
                        selectedBatchId = selectedBatchId,
                        onBatchChange = { nextBatch ->
                            selectedBatchId = nextBatch
                            selectedStudentId = students.firstOrNull { it.batchId == nextBatch }?.id ?: ""
                            studentPassword = ""
                            studentError = ""
                        },
                        batchStudents = batchStudents,
                        selectedStudentId = selectedStudentId,
                        onStudentChange = { nextStudent ->
                            selectedStudentId = nextStudent
                            studentPassword = ""
                            studentError = ""
                        },
                        studentPassword = studentPassword,
                        onStudentPasswordChange = { next ->
                            studentPassword = next.filter { it.isDigit() }.take(10)
                            if (studentError.isNotEmpty()) studentError = ""
                        },
                        showStudentPassword = showStudentPassword,
                        onToggleShowPassword = { showStudentPassword = !showStudentPassword },
                        activeDemoPassword = activeDemoPassword,
                        onFillDemoPassword = {
                            studentPassword = activeDemoPassword
                            studentError = ""
                        },
                        studentError = studentError,
                        onSubmitStudent = ::submitStudent,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun IdentityHeroCard(
    batchCount: Int,
    studentCount: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        color = BrandColors.Crimson,
        contentColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(BrandColors.CardCream.copy(alpha = 0.15f))
                        .border(1.dp, BrandColors.CardCream.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                ) {
                    AcademicEmblem(size = 30.dp, variant = EmblemVariant.LIGHT)
                }
                Column {
                    InstituteWordmark(color = Color.White, fontSize = 22.sp)
                    Text(
                        text = InstituteConfig.INSTITUTE_SUBTITLE,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandColors.CardCream
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "Unified Academic & Attendance Workspace",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Track weekly assessments across Mathematics, Physics, Chemistry, and Biology, verify daily attendance, distribute class-wise worksheets, and manage student admissions from one mobile-ready portal.",
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                color = BrandColors.CardCream
            )

            Spacer(modifier = Modifier.height(22.dp))
            HorizontalDivider(color = BrandColors.CardCream.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Active Batches",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = "$batchCount Class Batches",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = BrandColors.CardCream
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enrolled Roster",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = "$studentCount Students",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = BrandColors.CardCream
                    )
                }
            }
        }
    }
}

@Composable
private fun LoginFormCard(
    activeRoleTab: UserRole,
    onSelectRole: (UserRole) -> Unit,
    pin: String,
    onPinChange: (String) -> Unit,
    pinError: String,
    onFillDemoPin: () -> Unit,
    onSubmitPublisher: () -> Unit,
    batches: List<Batch>,
    selectedBatchId: String,
    onBatchChange: (String) -> Unit,
    batchStudents: List<Student>,
    selectedStudentId: String,
    onStudentChange: (String) -> Unit,
    studentPassword: String,
    onStudentPasswordChange: (String) -> Unit,
    showStudentPassword: Boolean,
    onToggleShowPassword: () -> Unit,
    activeDemoPassword: String,
    onFillDemoPassword: () -> Unit,
    studentError: String,
    onSubmitStudent: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = BrandColors.CardCream,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, BrandColors.OutlineSubtle),
        shadowElevation = 3.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = "Sign in to Portal",
                style = MaterialTheme.typography.titleLarge,
                color = BrandColors.InkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Choose your access role to continue",
                fontSize = 13.sp,
                color = BrandColors.InkSecondary
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Segmented Role Switcher
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BrandColors.InputCream)
                    .border(1.dp, BrandColors.OutlineSubtle, RoundedCornerShape(14.dp))
                    .padding(6.dp)
            ) {
                val isPub = activeRoleTab == UserRole.PUBLISHER
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isPub) BrandColors.Crimson else Color.Transparent)
                        .clickable { onSelectRole(UserRole.PUBLISHER) }
                        .testTag("role_tab_publisher")
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = if (isPub) Color.White else BrandColors.InkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Publisher / Teacher",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPub) Color.White else BrandColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val isStu = activeRoleTab == UserRole.STUDENT
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isStu) BrandColors.Crimson else Color.Transparent)
                        .clickable { onSelectRole(UserRole.STUDENT) }
                        .testTag("role_tab_student")
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.School,
                        contentDescription = null,
                        tint = if (isStu) Color.White else BrandColors.InkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Student Portal",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isStu) Color.White else BrandColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (activeRoleTab == UserRole.PUBLISHER) {
                Surface(
                    color = BrandColors.InputCream,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle)
                ) {
                    Text(
                        text = "Full administrative access to Dashboard analytics, Study Notes publishing, Attendance & Weekly Marks entry, and Admissions tracker.",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = BrandColors.InkPrimary,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Publisher 6-Digit Access PIN",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = BrandColors.InkPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = pin,
                    onValueChange = onPinChange,
                    placeholder = { Text("Enter 6-digit PIN", color = BrandColors.InkMuted) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = BrandColors.InkMuted
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSubmitPublisher() }),
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 16.sp,
                        letterSpacing = 4.sp,
                        color = BrandColors.InkPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BrandColors.InputCream,
                        unfocusedContainerColor = BrandColors.InputCream,
                        focusedBorderColor = BrandColors.Crimson,
                        unfocusedBorderColor = BrandColors.OutlineStrong
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("publisher_pin_input")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Demo PIN: ${InstituteConfig.DEMO_PUBLISHER_PIN}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = BrandColors.InkSecondary
                    )
                    TextButton(
                        onClick = onFillDemoPin,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("fill_demo_pin_button")
                    ) {
                        Text(
                            text = "Fill Demo PIN",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandColors.CrimsonDark
                        )
                    }
                }

                if (pinError.isNotEmpty()) {
                    Text(
                        text = pinError,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandColors.CrimsonDark,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onSubmitPublisher,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.Crimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("publisher_login_button")
                ) {
                    Text(
                        text = "Unlock Publisher Dashboard",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Text(
                    text = "Read-only access to your individual performance, personal attendance & class notes",
                    fontSize = 12.5.sp,
                    color = BrandColors.InkSecondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                CreamDropdownSelector(
                    label = "Select Batch",
                    selectedValue = selectedBatchId,
                    options = batches.map { SelectOption(it.id, it.name) },
                    onSelect = onBatchChange,
                    testTag = "student_batch_dropdown"
                )

                Spacer(modifier = Modifier.height(12.dp))

                CreamDropdownSelector(
                    label = "Student Name",
                    selectedValue = selectedStudentId,
                    options = batchStudents.map { SelectOption(it.id, it.name) },
                    onSelect = onStudentChange,
                    testTag = "student_name_dropdown"
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Password (10 digits)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = BrandColors.InkPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = studentPassword,
                    onValueChange = onStudentPasswordChange,
                    placeholder = { Text("Enter 10-digit student password", color = BrandColors.InkMuted) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = BrandColors.InkMuted
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = onToggleShowPassword) {
                            Icon(
                                imageVector = if (showStudentPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showStudentPassword) "Hide password" else "Show password",
                                tint = BrandColors.InkMuted
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (showStudentPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSubmitStudent() }),
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 14.sp,
                        letterSpacing = 1.5.sp,
                        color = BrandColors.InkPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BrandColors.InputCream,
                        unfocusedContainerColor = BrandColors.InputCream,
                        focusedBorderColor = BrandColors.Crimson,
                        unfocusedBorderColor = BrandColors.OutlineStrong
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_password_input")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Demo Password: $activeDemoPassword",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.5.sp,
                        color = BrandColors.InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onFillDemoPassword,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("fill_demo_password_button")
                    ) {
                        Text(
                            text = "Fill Demo Password",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandColors.CrimsonDark
                        )
                    }
                }

                if (studentError.isNotEmpty()) {
                    Text(
                        text = studentError,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandColors.CrimsonDark,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onSubmitStudent,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.Crimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("student_login_button")
                ) {
                    Text(
                        text = "Open Student Portal",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = BrandColors.OutlineSubtle)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Data persists locally on your device for instant offline-ready operation.",
                fontSize = 12.sp,
                color = BrandColors.InkSecondary
            )
        }
    }
}
