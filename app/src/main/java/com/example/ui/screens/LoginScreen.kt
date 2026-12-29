package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.InstituteConfig
import com.example.data.DisambiguationCandidate
import com.example.domain.AcademicCalculations
import com.example.model.Batch
import com.example.model.Student
import com.example.model.UserRole
import com.example.ui.components.CreamDropdownSelector
import com.example.ui.components.InstituteLogoImage
import com.example.ui.components.ObsidianChromeDarkCard
import com.example.ui.components.ObsidianChromeMatteCard
import com.example.ui.components.SelectOption
import com.example.ui.components.obsidianChromeBackdrop
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianChrome
import com.example.viewmodel.ParentLoginOutcome

@Composable
fun LoginScreen(
    batches: List<Batch>,
    students: List<Student>,
    googleEmail: String,
    isBusy: Boolean,
    onTeacherLogin: (password: String, onResult: (String?) -> Unit) -> Unit,
    onParentLogin: (
        selectedBatchId: String,
        firstName: String,
        password: String,
        chosenStudentDocId: String?,
        onResult: (ParentLoginOutcome) -> Unit
    ) -> Unit,
    onSignOutGoogle: () -> Unit
) {
    var activeRoleTab by remember { mutableStateOf(UserRole.PUBLISHER) }

    // Admin state
    var adminPassword by remember { mutableStateOf("") }
    var showAdminPassword by remember { mutableStateOf(false) }
    var adminError by remember { mutableStateOf("") }

    // Parent state (Batch + First Name + Password)
    var selectedBatchId by remember { mutableStateOf("") }
    var parentFirstName by remember { mutableStateOf("") }
    var parentPassword by remember { mutableStateOf("") }
    var showParentPassword by remember { mutableStateOf(false) }
    var parentError by remember { mutableStateOf("") }
    var disambiguationCandidates by remember { mutableStateOf<List<DisambiguationCandidate>?>(null) }

    fun submitAdmin() {
        val check = AcademicCalculations.validateTeacherPassword(adminPassword)
        if (!check.valid) {
            adminError = check.error ?: "Password must be 10 characters with both letters and numbers."
            return
        }
        if (adminPassword.trim() != InstituteConfig.TEACHER_ACCESS_PASSWORD) {
            adminError = "Incorrect password. Please check the password and try again."
            return
        }
        adminError = ""
        onTeacherLogin(adminPassword.trim()) { err ->
            if (!err.isNullOrBlank()) {
                adminError = err
            }
        }
    }

    fun executeParentLogin(chosenStudentDocId: String? = null) {
        val trimmedFirstName = parentFirstName.trim()
        onParentLogin(
            selectedBatchId,
            trimmedFirstName,
            parentPassword.trim(),
            chosenStudentDocId
        ) { outcome ->
            when (outcome) {
                is ParentLoginOutcome.Success -> {
                    parentError = ""
                    disambiguationCandidates = null
                }
                is ParentLoginOutcome.MultipleMatches -> {
                    parentError = ""
                    disambiguationCandidates = outcome.candidates
                }
                is ParentLoginOutcome.Error -> {
                    disambiguationCandidates = null
                    parentError = outcome.message
                }
            }
        }
    }

    fun submitParent() {
        parentError = ""
        if (selectedBatchId.isBlank()) {
            parentError = "Please select your student's batch."
            return
        }
        val trimmedFirstName = parentFirstName.trim()
        if (trimmedFirstName.isEmpty()) {
            parentError = "Please enter your student's first name (e.g. Aadya)."
            return
        }
        val pwdCheck = AcademicCalculations.validateParentPassword(parentPassword)
        if (!pwdCheck.valid) {
            parentError = pwdCheck.error ?: "Password must be 5-20 letters or numbers."
            return
        }
        executeParentLogin(chosenStudentDocId = null)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .obsidianChromeBackdrop()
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
                            adminError = ""
                            parentError = ""
                        },
                        googleEmail = googleEmail,
                        isBusy = isBusy,
                        adminPassword = adminPassword,
                        onAdminPasswordChange = { next ->
                            adminPassword = next.filter { it.isLetterOrDigit() }.take(10)
                            if (adminError.isNotEmpty()) adminError = ""
                        },
                        showAdminPassword = showAdminPassword,
                        onToggleShowAdminPassword = { showAdminPassword = !showAdminPassword },
                        adminError = adminError,
                        onSubmitAdmin = ::submitAdmin,
                        batches = batches,
                        selectedBatchId = selectedBatchId,
                        onBatchChange = { nextBatch ->
                            selectedBatchId = nextBatch
                            parentError = ""
                        },
                        parentFirstName = parentFirstName,
                        onParentFirstNameChange = { next ->
                            parentFirstName = next.filter { !it.isWhitespace() }.take(32)
                            if (parentError.isNotEmpty()) parentError = ""
                        },
                        parentPassword = parentPassword,
                        onParentPasswordChange = { next ->
                            parentPassword = next.filter { it.isLetterOrDigit() }.uppercase().take(20)
                            if (parentError.isNotEmpty()) parentError = ""
                        },
                        showParentPassword = showParentPassword,
                        onToggleShowParentPassword = { showParentPassword = !showParentPassword },
                        parentError = parentError,
                        onSubmitParent = ::submitParent,
                        onSignOutGoogle = onSignOutGoogle,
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
                            adminError = ""
                            parentError = ""
                        },
                        googleEmail = googleEmail,
                        isBusy = isBusy,
                        adminPassword = adminPassword,
                        onAdminPasswordChange = { next ->
                            adminPassword = next.filter { it.isLetterOrDigit() }.take(10)
                            if (adminError.isNotEmpty()) adminError = ""
                        },
                        showAdminPassword = showAdminPassword,
                        onToggleShowAdminPassword = { showAdminPassword = !showAdminPassword },
                        adminError = adminError,
                        onSubmitAdmin = ::submitAdmin,
                        batches = batches,
                        selectedBatchId = selectedBatchId,
                        onBatchChange = { nextBatch ->
                            selectedBatchId = nextBatch
                            parentError = ""
                        },
                        parentFirstName = parentFirstName,
                        onParentFirstNameChange = { next ->
                            parentFirstName = next.filter { !it.isWhitespace() }.take(32)
                            if (parentError.isNotEmpty()) parentError = ""
                        },
                        parentPassword = parentPassword,
                        onParentPasswordChange = { next ->
                            parentPassword = next.filter { it.isLetterOrDigit() }.uppercase().take(20)
                            if (parentError.isNotEmpty()) parentError = ""
                        },
                        showParentPassword = showParentPassword,
                        onToggleShowParentPassword = { showParentPassword = !showParentPassword },
                        parentError = parentError,
                        onSubmitParent = ::submitParent,
                        onSignOutGoogle = onSignOutGoogle,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    val candidates = disambiguationCandidates
    if (!candidates.isNullOrEmpty()) {
        AlertDialog(
            onDismissRequest = { disambiguationCandidates = null },
            containerColor = BrandColors.CardCream,
            titleContentColor = BrandColors.RoyalNavy,
            textContentColor = BrandColors.InkSecondary,
            title = {
                Text(
                    text = "Select Student Profile",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Multiple students named \"$parentFirstName\" exist in this batch. Choose your child's full name:",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = BrandColors.InkSecondary
                    )
                    candidates.forEach { candidate ->
                        Surface(
                            color = BrandColors.InputCream,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.75.dp, BrandColors.RoyalNavy.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    disambiguationCandidates = null
                                    executeParentLogin(chosenStudentDocId = candidate.studentDocId)
                                }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                Text(
                                    text = candidate.displayName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.RoyalNavy
                                )
                                Text(
                                    text = "ID: ${candidate.studentDocId}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.5.sp,
                                    color = BrandColors.InkSecondary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { disambiguationCandidates = null }) {
                    Text("Cancel", color = BrandColors.RoyalNavy, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun IdentityHeroCard(
    batchCount: Int,
    studentCount: Int,
    modifier: Modifier = Modifier
) {
    val unifiedHeroFontSize = 13.sp
    val unifiedHeroLineHeight = 19.sp

    ObsidianChromeDarkCard(
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 8.dp,
        borderWidth = 0.75.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Surface(
                color = BrandColors.PureWhite.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                InstituteLogoImage(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "UNIFIED ACADEMIC & ATTENDANCE WORKSPACE",
                fontSize = unifiedHeroFontSize,
                lineHeight = unifiedHeroLineHeight,
                fontWeight = FontWeight.Bold,
                color = BrandColors.AquaIce
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "AN APP BUILT TO:\n" +
                    "Track Weekly Assessments across Mathematics, Physics, Chemistry, and Biology;\n" +
                    "Verify Daily Attendance & Weekly Status;\n" +
                    "Read Class-Wise Study Notes & Worksheets Securely;\n" +
                    "Receive Instant Alerts for Attendance, Marks & New Notes.",
                fontSize = unifiedHeroFontSize,
                lineHeight = unifiedHeroLineHeight,
                color = BrandColors.PureWhite.copy(alpha = 0.92f)
            )

            Spacer(modifier = Modifier.height(22.dp))
            HorizontalDivider(color = BrandColors.AquaIce.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Active Batches",
                        fontSize = unifiedHeroFontSize,
                        lineHeight = unifiedHeroLineHeight,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandColors.AquaIce
                    )
                    Text(
                        text = "$batchCount Classes",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = unifiedHeroFontSize,
                        lineHeight = unifiedHeroLineHeight,
                        fontWeight = FontWeight.Bold,
                        color = BrandColors.PureWhite
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enrolled Cohort",
                        fontSize = unifiedHeroFontSize,
                        lineHeight = unifiedHeroLineHeight,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandColors.AquaIce
                    )
                    Text(
                        text = "$studentCount Students",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = unifiedHeroFontSize,
                        lineHeight = unifiedHeroLineHeight,
                        fontWeight = FontWeight.Bold,
                        color = BrandColors.PureWhite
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
    googleEmail: String,
    isBusy: Boolean,
    adminPassword: String,
    onAdminPasswordChange: (String) -> Unit,
    showAdminPassword: Boolean,
    onToggleShowAdminPassword: () -> Unit,
    adminError: String,
    onSubmitAdmin: () -> Unit,
    batches: List<Batch>,
    selectedBatchId: String,
    onBatchChange: (String) -> Unit,
    parentFirstName: String,
    onParentFirstNameChange: (String) -> Unit,
    parentPassword: String,
    onParentPasswordChange: (String) -> Unit,
    showParentPassword: Boolean,
    onToggleShowParentPassword: () -> Unit,
    parentError: String,
    onSubmitParent: () -> Unit,
    onSignOutGoogle: () -> Unit,
    modifier: Modifier = Modifier
) {
    ObsidianChromeMatteCard(
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 5.dp,
        borderWidth = 0.75.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = "Sign in to Portal",
                style = MaterialTheme.typography.titleLarge,
                color = BrandColors.PureWhite
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Choose Admin or Parent access to continue",
                fontSize = 13.sp,
                color = BrandColors.OnNavyMuted
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Segmented Role Switcher (Admin / Parent)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BrandColors.PureWhite.copy(alpha = 0.14f))
                    .padding(6.dp)
            ) {
                val isAdmin = activeRoleTab == UserRole.PUBLISHER
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (isAdmin) {
                                Modifier.background(BrandColors.WarmIvory)
                            } else {
                                Modifier.background(Color.Transparent)
                            }
                        )
                        .clickable { onSelectRole(UserRole.PUBLISHER) }
                        .testTag("role_tab_admin")
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = if (isAdmin) BrandColors.OxfordNavy else BrandColors.WarmIvory,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Admin",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isAdmin) BrandColors.OxfordNavy else BrandColors.WarmIvory
                    )
                }

                val isParent = activeRoleTab == UserRole.STUDENT
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (isParent) {
                                Modifier.background(BrandColors.WarmIvory)
                            } else {
                                Modifier.background(Color.Transparent)
                            }
                        )
                        .clickable { onSelectRole(UserRole.STUDENT) }
                        .testTag("role_tab_parent")
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FamilyRestroom,
                        contentDescription = null,
                        tint = if (isParent) BrandColors.OxfordNavy else BrandColors.WarmIvory,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Parent",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isParent) BrandColors.OxfordNavy else BrandColors.WarmIvory
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            AnimatedContent(
                targetState = activeRoleTab,
                transitionSpec = {
                    val forward = targetState == UserRole.STUDENT
                    (slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { w ->
                        if (forward) w / 6 else -w / 6
                    } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { w ->
                            if (forward) -w / 6 else w / 6
                        } + fadeOut(tween(180)))
                },
                label = "login_role_switch",
                modifier = Modifier.animateContentSize(
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                )
            ) { currentRole ->
                if (currentRole == UserRole.PUBLISHER) {
                    Column {
                        Text(
                            text = "ADMIN PASSWORD",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandColors.WarmIvory
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = adminPassword,
                            onValueChange = onAdminPasswordChange,
                            placeholder = { Text("Enter 10-character admin password", color = BrandColors.InkMuted) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = BrandColors.InkMuted
                                )
                            },
                            trailingIcon = {
                                IconButton(onClick = onToggleShowAdminPassword) {
                                    Icon(
                                        imageVector = if (showAdminPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showAdminPassword) "Hide password" else "Show password",
                                        tint = BrandColors.InkMuted
                                    )
                                }
                            },
                            singleLine = true,
                            visualTransformation = if (showAdminPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSubmitAdmin() }),
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 14.sp,
                                letterSpacing = 1.5.sp,
                                color = BrandColors.RoyalNavy
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BrandColors.InputCream,
                                unfocusedContainerColor = BrandColors.InputCream,
                                focusedBorderColor = BrandColors.WarmIvory,
                                unfocusedBorderColor = BrandColors.WarmIvory.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("publisher_pin_input")
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Manage students & staff, upload Excel/PDF sheets, publish marks & attendance, and broadcast alerts.",
                            fontSize = 12.sp,
                            color = BrandColors.OnNavyMuted
                        )

                        if (adminError.isNotEmpty()) {
                            Text(
                                text = adminError,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.OnNavyDanger,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onSubmitAdmin,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.WarmIvory,
                                contentColor = BrandColors.OxfordNavy,
                                disabledContainerColor = BrandColors.WarmIvory.copy(alpha = 0.55f),
                                disabledContentColor = BrandColors.OxfordNavy
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("publisher_login_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = BrandColors.OxfordNavy,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Connecting...", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            } else {
                                Text(
                                    text = "Unlock Admin Dashboard",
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
                        }
                    }
                } else {
                    Column {
                        Text(
                            text = "Select your child's batch and enter their first name & password to access their live report card and notes.",
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = BrandColors.OnNavyMuted
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        CreamDropdownSelector(
                            label = "Select Batch",
                            selectedValue = selectedBatchId,
                            options = listOf(SelectOption("", "Select Batch...")) +
                                batches.map { SelectOption(it.id, it.name) },
                            onSelect = onBatchChange,
                            testTag = "parent_batch_dropdown",
                            accentColor = BrandColors.RoyalNavy
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Student Name (First Name Only)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandColors.WarmIvory
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedTextField(
                            value = parentFirstName,
                            onValueChange = onParentFirstNameChange,
                            placeholder = { Text("e.g. Aadya", color = BrandColors.InkMuted) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = BrandColors.InkMuted
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 14.sp,
                                color = BrandColors.RoyalNavy
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BrandColors.InputCream,
                                unfocusedContainerColor = BrandColors.InputCream,
                                focusedBorderColor = BrandColors.WarmIvory,
                                unfocusedBorderColor = BrandColors.WarmIvory.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_user_id_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Password",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandColors.WarmIvory
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedTextField(
                            value = parentPassword,
                            onValueChange = onParentPasswordChange,
                            placeholder = { Text("Enter password (default THYNK12345)", color = BrandColors.InkMuted) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = BrandColors.InkMuted
                                )
                            },
                            trailingIcon = {
                                IconButton(onClick = onToggleShowParentPassword) {
                                    Icon(
                                        imageVector = if (showParentPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showParentPassword) "Hide password" else "Show password",
                                        tint = BrandColors.InkMuted
                                    )
                                }
                            },
                            singleLine = true,
                            visualTransformation = if (showParentPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSubmitParent() }),
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 14.sp,
                                letterSpacing = 1.2.sp,
                                color = BrandColors.RoyalNavy
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BrandColors.InputCream,
                                unfocusedContainerColor = BrandColors.InputCream,
                                focusedBorderColor = BrandColors.WarmIvory,
                                unfocusedBorderColor = BrandColors.WarmIvory.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_password_input")
                        )

                        if (parentError.isNotEmpty()) {
                            Text(
                                text = parentError,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandColors.OnNavyDanger,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onSubmitParent,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.WarmIvory,
                                contentColor = BrandColors.OxfordNavy,
                                disabledContainerColor = BrandColors.WarmIvory.copy(alpha = 0.55f),
                                disabledContentColor = BrandColors.OxfordNavy
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("student_login_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = BrandColors.OxfordNavy,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Verifying...", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            } else {
                                Text(
                                    text = "Open Parent Dashboard",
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
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = BrandColors.WarmIvory.copy(alpha = 0.22f))
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (googleEmail.isNotBlank()) "Google: $googleEmail" else "Connected to Cloud Sync",
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = BrandColors.OnNavyMuted,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onSignOutGoogle,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("sign_out_google_button")
                ) {
                    Text(
                        text = "Change Account",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandColors.WarmIvory
                    )
                }
            }
        }
    }
}
