package com.example

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AuthSession
import com.example.model.TabKey
import com.example.ui.components.PageFlipContainer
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
import kotlinx.coroutines.launch

private enum class AppRouteStage(val order: Int) {
    SPLASH(0),
    LOGIN(1),
    PORTAL(2)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enableMaxRefreshRate()
        setContent {
            ThynkAcademyTheme {
                val vm: AcademicViewModel = viewModel()
                val showSplash by vm.showSplash.collectAsStateWithLifecycle()
                val data by vm.data.collectAsStateWithLifecycle()
                val session by vm.session.collectAsStateWithLifecycle()
                val activeTab by vm.activeTab.collectAsStateWithLifecycle()
                val isOnline by vm.isOnline.collectAsStateWithLifecycle()

                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()

                // Preserve last active session briefly while Portal flips back cleanly to Login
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

                val routeStage = when {
                    showSplash -> AppRouteStage.SPLASH
                    session == null -> AppRouteStage.LOGIN
                    else -> AppRouteStage.PORTAL
                }

                PageFlipContainer(
                    targetState = routeStage,
                    orderProvider = { it.order },
                    durationMillis = 650
                ) { stage ->
                    when (stage) {
                        AppRouteStage.SPLASH -> {
                            SplashScreen(onComplete = vm::completeSplash)
                        }

                        AppRouteStage.LOGIN -> {
                            LoginScreen(
                                batches = data.batches,
                                students = data.students,
                                onPublisherLogin = vm::loginPublisher,
                                onStudentLogin = vm::loginStudent
                            )
                        }

                        AppRouteStage.PORTAL -> {
                            val activeSession = session ?: lastActiveSession
                            if (activeSession != null) {
                                // Strict security guardrail: never render admin tabs when logged in as student
                                val safeTab = if (
                                    activeSession is AuthSession.StudentSession &&
                                    (activeTab == TabKey.MARKS_ATTENDANCE || activeTab == TabKey.REGISTRATIONS)
                                ) {
                                    TabKey.DASHBOARD
                                } else {
                                    activeTab
                                }

                                // Handle system back from secondary tabs back to Dashboard
                                BackHandler(enabled = safeTab != TabKey.DASHBOARD) {
                                    vm.selectTab(TabKey.DASHBOARD)
                                }

                                AppShell(
                                    session = activeSession,
                                    activeTab = safeTab,
                                    isOnline = isOnline,
                                    snackbarHostState = snackbarHostState,
                                    onSelectTab = vm::selectTab,
                                    onLogout = vm::logout,
                                    onResetSampleData = {
                                        vm.resetSampleData()
                                        showNotice("Sample data restored.")
                                    }
                                ) { innerPadding ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)
                                    ) {
                                        PageFlipContainer(
                                            targetState = safeTab,
                                            orderProvider = { it.ordinal },
                                            durationMillis = 560,
                                            pageBackground = BrandColors.WarmParchment
                                        ) { tab ->
                                            when (tab) {
                                                TabKey.DASHBOARD -> {
                                                    DashboardScreen(
                                                        data = data,
                                                        session = activeSession,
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
                                                            onExportFeedback = ::showNotice
                                                        )
                                                    }
                                                }

                                                TabKey.REGISTRATIONS -> {
                                                    if (activeSession is AuthSession.Publisher) {
                                                        RegistrationsScreen(
                                                            data = data,
                                                            onAddOrUpdateInquiry = vm::addOrUpdateInquiry,
                                                            onConfirmAndEnroll = vm::confirmAndEnroll,
                                                            onExportFeedback = ::showNotice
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
            }
        }
    }

    private fun enableMaxRefreshRate() {
        try {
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

            if (highestMode != null) {
                val params = window.attributes
                params.preferredDisplayModeId = highestMode.modeId
                params.preferredRefreshRate = highestMode.refreshRate
                window.attributes = params
            }
        } catch (_: Exception) {
            // Keep platform default refresh rate if display query fails
        }
    }
}
