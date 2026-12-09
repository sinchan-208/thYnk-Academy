package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AuthSession
import com.example.model.TabKey
import com.example.ui.screens.AppShell
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MarksAttendanceScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.RegistrationsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.ThynkAcademyTheme
import com.example.viewmodel.AcademicViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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

                fun showNotice(msg: String) {
                    scope.launch {
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                when {
                    showSplash -> {
                        SplashScreen(onComplete = vm::completeSplash)
                    }

                    session == null -> {
                        LoginScreen(
                            batches = data.batches,
                            students = data.students,
                            onPublisherLogin = vm::loginPublisher,
                            onStudentLogin = vm::loginStudent
                        )
                    }

                    else -> {
                        val activeSession = session!!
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
                                when (safeTab) {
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
