package com.example

import android.app.Application
import android.content.Context
import android.graphics.Color as AndroidColor
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AuthSession
import com.example.model.Student
import com.example.model.TabKey
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutGoogle
import com.example.ui.components.SmoothGlideContainer
import com.example.ui.components.StudentUploadDialog
import com.example.ui.screens.AppShell
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MarksAttendanceScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.RegistrationsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.BrandColors
import com.example.ui.theme.ThynkAcademyTheme
import com.example.viewmodel.AcademicViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class AppRouteStage(val order: Int) {
    SPLASH(0),
    GOOGLE_AUTH(1),
    LOGIN(2),
    PORTAL(3)
}

class MainActivity : ComponentActivity() {
    private var displayListener: DisplayManager.DisplayListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        window.decorView.post {
            enableMaxRefreshRate()
        }
        val displayManager = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        if (displayManager != null) {
            val listener = object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) = Unit
                override fun onDisplayRemoved(displayId: Int) = Unit
                override fun onDisplayChanged(displayId: Int) {
                    enableMaxRefreshRate()
                }
            }
            displayManager.registerDisplayListener(listener, null)
            displayListener = listener
        }
        setContent {
            ThynkAcademyTheme {
                val context = LocalContext.current
                val application = context.applicationContext as Application
                val credentialManager = remember(context) { CredentialManager.create(context) }
                val scope = rememberCoroutineScope()

                var showSplash by remember { mutableStateOf(true) }
                var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
                val rootView = LocalView.current

                LaunchedEffect(showSplash, currentUser) {
                    if (showSplash || currentUser == null) {
                        val ctrl = WindowCompat.getInsetsController(window, rootView)
                        ctrl.isAppearanceLightStatusBars = true
                        ctrl.isAppearanceLightNavigationBars = true
                    }
                }

                DisposableEffect(Unit) {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        currentUser = auth.currentUser
                    }
                    Firebase.auth.addAuthStateListener(listener)
                    onDispose { Firebase.auth.removeAuthStateListener(listener) }
                }

                val firebaseUser = currentUser
                if (showSplash) {
                    SplashScreen(onComplete = { showSplash = false })
                } else if (firebaseUser == null) {
                    AuthScreen(
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                    )
                } else {
                    val uid = firebaseUser.uid
                    val email = firebaseUser.email ?: ""

                    key(uid) {
                        val vm: AcademicViewModel = viewModel(
                            key = uid,
                            factory = AcademicViewModel.Factory(application, uid, email)
                        )
                        val data by vm.data.collectAsStateWithLifecycle()
                        val session by vm.session.collectAsStateWithLifecycle()
                        val activeTab by vm.activeTab.collectAsStateWithLifecycle()
                        val isOnline by vm.isOnline.collectAsStateWithLifecycle()
                        val isAuthBusy by vm.isAuthenticatingPortal.collectAsStateWithLifecycle()
                        val isSyncing by vm.isSyncingCloud.collectAsStateWithLifecycle()
                        val cloudMessage by vm.cloudMessage.collectAsStateWithLifecycle()
                        val visibleNotifications by vm.visibleNotifications.collectAsStateWithLifecycle()
                        val unreadCount by vm.unreadNotificationsCount.collectAsStateWithLifecycle()

                        val snackbarHostState = remember { SnackbarHostState() }
                        var uploadDialogOpen by remember { mutableStateOf(false) }
                        var uploadDialogInitialTab by remember { mutableStateOf(0) }
                        var editingStudent by remember { mutableStateOf<Student?>(null) }

                        LaunchedEffect(cloudMessage) {
                            val msg = cloudMessage
                            if (!msg.isNullOrBlank()) {
                                snackbarHostState.showSnackbar(msg)
                                vm.clearCloudMessage()
                            }
                        }

                        var lastActiveSession by remember { mutableStateOf<AuthSession?>(null) }
                        LaunchedEffect(session) {
                            if (session != null) {
                                lastActiveSession = session
                            }
                        }

                        fun showNotice(msg: String) {
                            scope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }

                        fun handleGoogleSignOut() {
                            vm.logout()
                            signOutGoogle(
                                credentialManager = credentialManager,
                                scope = scope,
                                onBeforeAuthSignOut = { vm.cancelCloudListeners() },
                                onSignOutComplete = { currentUser = null }
                            )
                        }

                        val routeStage = if (session == null) AppRouteStage.LOGIN else AppRouteStage.PORTAL

                        LaunchedEffect(routeStage) {
                            val lightSystemBars = routeStage != AppRouteStage.PORTAL
                            val ctrl = WindowCompat.getInsetsController(window, rootView)
                            ctrl.isAppearanceLightStatusBars = lightSystemBars
                            ctrl.isAppearanceLightNavigationBars = lightSystemBars
                        }

                        SmoothGlideContainer(
                            targetState = routeStage,
                            orderProvider = { it.order },
                            durationMillis = 280
                        ) { stage ->
                            when (stage) {
                                AppRouteStage.SPLASH,
                                AppRouteStage.GOOGLE_AUTH -> Unit

                                AppRouteStage.LOGIN -> {
                                    LoginScreen(
                                        batches = data.batches,
                                        students = data.students,
                                        googleEmail = email,
                                        isBusy = isAuthBusy,
                                        onTeacherLogin = vm::loginTeacher,
                                        onParentLogin = vm::loginParent,
                                        onSignOutGoogle = ::handleGoogleSignOut
                                    )
                                }

                                AppRouteStage.PORTAL -> {
                                    val activeSession = session ?: lastActiveSession
                                    if (activeSession != null) {
                                        val safeTab = if (
                                            activeSession is AuthSession.StudentSession &&
                                            (activeTab == TabKey.MARKS_ATTENDANCE || activeTab == TabKey.REGISTRATIONS)
                                        ) {
                                            TabKey.DASHBOARD
                                        } else {
                                            activeTab
                                        }

                                        val isParentNotesProtected =
                                            activeSession is AuthSession.StudentSession && safeTab == TabKey.NOTES
                                        DisposableEffect(isParentNotesProtected) {
                                            if (isParentNotesProtected) {
                                                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                                            } else {
                                                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                                            }
                                            onDispose {
                                                if (isParentNotesProtected) {
                                                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                                                }
                                            }
                                        }

                                        BackHandler(enabled = safeTab != TabKey.DASHBOARD) {
                                            vm.selectTab(TabKey.DASHBOARD)
                                        }

                                        AppShell(
                                            session = activeSession,
                                            activeTab = safeTab,
                                            isOnline = isOnline,
                                            isSyncingCloud = isSyncing,
                                            notifications = visibleNotifications,
                                            unreadNotificationsCount = unreadCount,
                                            snackbarHostState = snackbarHostState,
                                            onSelectTab = vm::selectTab,
                                            onLogout = vm::logout,
                                            onMarkNotificationsRead = vm::markNotificationsRead,
                                            onClearAllNotifications = vm::clearAllNotifications,
                                            onSyncCloud = vm::syncAllToCloud,
                                            onOpenUploadModal = {
                                                editingStudent = null
                                                uploadDialogInitialTab = 0
                                                uploadDialogOpen = true
                                            },
                                            onSignOutGoogle = ::handleGoogleSignOut
                                        ) { innerPadding ->
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(innerPadding)
                                            ) {
                                                SmoothGlideContainer(
                                                    targetState = safeTab,
                                                    orderProvider = { it.ordinal },
                                                    durationMillis = 240
                                                ) { tab ->
                                                    when (tab) {
                                                        TabKey.DASHBOARD -> {
                                                            DashboardScreen(
                                                                data = data,
                                                                session = activeSession,
                                                                onOpenUploadSheet = {
                                                                    editingStudent = null
                                                                    uploadDialogInitialTab = 0
                                                                    uploadDialogOpen = true
                                                                },
                                                                onOpenAddStudent = {
                                                                    editingStudent = null
                                                                    uploadDialogInitialTab = 1
                                                                    uploadDialogOpen = true
                                                                },
                                                                onEditStudent = { st ->
                                                                    editingStudent = st
                                                                    uploadDialogInitialTab = 1
                                                                    uploadDialogOpen = true
                                                                },
                                                                onExportFeedback = ::showNotice
                                                            )
                                                        }

                                                        TabKey.NOTES -> {
                                                            NotesScreen(
                                                                data = data,
                                                                session = activeSession,
                                                                onAddMaterial = vm::addMaterial,
                                                                onExportFeedback = ::showNotice
                                                            )
                                                        }

                                                        TabKey.MARKS_ATTENDANCE -> {
                                                            if (activeSession is AuthSession.Publisher) {
                                                                MarksAttendanceScreen(
                                                                    data = data,
                                                                    onUpdateStudentAttendance = vm::updateStudentAttendance,
                                                                    onUpdateStaffAttendance = vm::updateStaffAttendance,
                                                                    onSaveWeeklyScores = vm::saveWeeklyScores,
                                                                    onAddOrUpdateStaff = vm::addOrUpdateStaff,
                                                                    onDeleteStaff = vm::deleteStaff,
                                                                    onOpenUploadSheet = {
                                                                        editingStudent = null
                                                                        uploadDialogInitialTab = 0
                                                                        uploadDialogOpen = true
                                                                    },
                                                                    onExportFeedback = ::showNotice
                                                                )
                                                            }
                                                        }

                                                        TabKey.REGISTRATIONS -> {
                                                            if (activeSession is AuthSession.Publisher) {
                                                                RegistrationsScreen(
                                                                    data = data,
                                                                    onAddOrUpdateInquiry = vm::addOrUpdateInquiry,
                                                                    onDeleteInquiry = vm::deleteInquiry,
                                                                    onConfirmAndEnroll = vm::confirmAndEnroll,
                                                                    onExportFeedback = ::showNotice
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (uploadDialogOpen && activeSession is AuthSession.Publisher) {
                                            StudentUploadDialog(
                                                batches = data.batches,
                                                existingStudents = data.students,
                                                initialTab = uploadDialogInitialTab,
                                                editingStudent = editingStudent,
                                                onImportConfirmed = vm::importParsedData,
                                                onSaveSingleStudent = { origId, stu ->
                                                    vm.addOrUpdateStudent(origId, stu)
                                                },
                                                onDeleteStudent = { studentId ->
                                                    vm.deleteStudent(studentId)
                                                },
                                                onDismiss = {
                                                    uploadDialogOpen = false
                                                    editingStudent = null
                                                }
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
    }

    override fun onResume() {
        super.onResume()
        enableMaxRefreshRate()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enableMaxRefreshRate()
        }
    }

    override fun onDestroy() {
        displayListener?.let { listener ->
            (getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)
                ?.unregisterDisplayListener(listener)
        }
        displayListener = null
        super.onDestroy()
    }

    private fun enableMaxRefreshRate() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                window.isFrameRatePowerSavingsBalanced = false
            }
            val targetDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                this.display
            } else {
                null
            } ?: (getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)
                ?.getDisplay(Display.DEFAULT_DISPLAY)

            val currentMode = targetDisplay?.mode ?: return
            val highestMode = targetDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }

            val params = window.attributes
            var updated = false
            if (highestMode != null) {
                if (params.preferredDisplayModeId != highestMode.modeId) {
                    params.preferredDisplayModeId = highestMode.modeId
                    updated = true
                }
                if (params.preferredRefreshRate != highestMode.refreshRate) {
                    params.preferredRefreshRate = highestMode.refreshRate
                    updated = true
                }
            }
            if (updated) {
                window.attributes = params
            }
        } catch (_: Exception) {
            // Keep platform default refresh rate if display query fails
        }
    }
}
