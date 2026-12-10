package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AcademicStorage
import com.example.data.SampleAcademicData
import com.example.domain.AcademicCalculations
import com.example.model.AcademicDataState
import com.example.model.AuthSession
import com.example.model.InquiryStatus
import com.example.model.RegistrationInquiry
import com.example.model.StaffAttendanceRecord
import com.example.model.Student
import com.example.model.StudentAttendanceRecord
import com.example.model.StudyMaterial
import com.example.model.TabKey
import com.example.model.WeeklyTestScore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AcademicViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = AcademicStorage(application.applicationContext)

    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    private val _data = MutableStateFlow(SampleAcademicData.createInitialAcademicData())
    val data: StateFlow<AcademicDataState> = _data.asStateFlow()

    private val _session = MutableStateFlow<AuthSession?>(null)
    val session: StateFlow<AuthSession?> = _session.asStateFlow()

    private val _activeTab = MutableStateFlow(TabKey.DASHBOARD)
    val activeTab: StateFlow<TabKey> = _activeTab.asStateFlow()

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    init {
        viewModelScope.launch {
            _data.value = storage.loadAcademicData()
            _session.value = storage.loadAuthSession()
        }
        observeNetworkStatus(application.applicationContext)
    }

    private fun observeNetworkStatus(context: Context) {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val activeNet = cm.activeNetwork
            val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
            _isOnline.value = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isOnline.value = true
                }

                override fun onLost(network: Network) {
                    _isOnline.value = false
                }
            })
        } catch (_: Exception) {
            _isOnline.value = true
        }
    }

    fun completeSplash() {
        _showSplash.value = false
    }

    fun loginPublisher() {
        val newSession = AuthSession.Publisher(displayName = "Teacher")
        _session.value = newSession
        _activeTab.value = TabKey.DASHBOARD
        viewModelScope.launch { storage.saveAuthSession(newSession) }
    }

    fun loginStudent(student: Student) {
        val batch = _data.value.batches.firstOrNull { it.id == student.batchId }
        val newSession = AuthSession.StudentSession(
            studentId = student.id,
            batchId = student.batchId,
            className = batch?.className ?: "Class 10 CBSE",
            displayName = student.name
        )
        _session.value = newSession
        _activeTab.value = TabKey.DASHBOARD
        viewModelScope.launch { storage.saveAuthSession(newSession) }
    }

    fun logout() {
        _session.value = null
        _activeTab.value = TabKey.DASHBOARD
        viewModelScope.launch { storage.saveAuthSession(null) }
    }

    fun selectTab(tab: TabKey) {
        val current = _session.value
        if (current is AuthSession.StudentSession &&
            (tab == TabKey.MARKS_ATTENDANCE || tab == TabKey.REGISTRATIONS)
        ) {
            _activeTab.value = TabKey.DASHBOARD
            return
        }
        _activeTab.value = tab
    }

    fun resetSampleData() {
        viewModelScope.launch {
            _data.value = storage.resetAcademicData()
        }
    }

    fun addMaterial(material: StudyMaterial) {
        val updated = _data.value.copy(
            materials = listOf(material) + _data.value.materials
        )
        updateData(updated)
    }

    fun updateStudentAttendance(records: List<StudentAttendanceRecord>) {
        val updated = _data.value.copy(studentAttendance = records)
        updateData(updated)
    }

    fun updateStaffAttendance(records: List<StaffAttendanceRecord>) {
        val updated = _data.value.copy(staffAttendance = records)
        updateData(updated)
    }

    fun saveWeeklyScores(scores: List<WeeklyTestScore>) {
        val updated = _data.value.copy(weeklyScores = scores)
        updateData(updated)
    }

    fun addOrUpdateInquiry(inquiry: RegistrationInquiry) {
        val currentRegs = _data.value.registrations
        val exists = currentRegs.any { it.id == inquiry.id }
        val nextRegs = if (exists) {
            currentRegs.map { if (it.id == inquiry.id) inquiry else it }
        } else {
            listOf(inquiry) + currentRegs
        }
        updateData(_data.value.copy(registrations = nextRegs))
    }

    fun confirmAndEnroll(inquiryId: String): Pair<String, String>? {
        val current = _data.value
        val inquiry = current.registrations.firstOrNull { it.id == inquiryId } ?: return null
        if (inquiry.enrolledStudentId != null) return null

        val (studentId, password) = AcademicCalculations.generateNextStudentId(current.students)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val newStudent = Student(
            id = studentId,
            name = inquiry.fullName,
            batchId = inquiry.targetBatchId,
            password = password,
            parentName = inquiry.parentName,
            phone = inquiry.phone,
            joinedDate = today
        )

        val updated = current.copy(
            students = current.students + newStudent,
            registrations = current.registrations.map { r ->
                if (r.id == inquiryId) {
                    r.copy(status = InquiryStatus.CONFIRMED, enrolledStudentId = studentId)
                } else {
                    r
                }
            }
        )
        updateData(updated)
        return studentId to password
    }

    private fun updateData(next: AcademicDataState) {
        _data.value = next
        viewModelScope.launch {
            storage.saveAcademicData(next)
        }
    }
}
