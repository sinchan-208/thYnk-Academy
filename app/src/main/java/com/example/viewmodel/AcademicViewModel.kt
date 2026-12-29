package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.config.InstituteConfig
import com.example.data.AcademicStorage
import com.example.data.DisambiguationCandidate
import com.example.data.FirestoreAcademicRepository
import com.example.data.ParentClaimResult
import com.example.data.ParsedImportResult
import com.example.data.SampleAcademicData
import com.example.data.friendlyFirestoreMessage
import com.example.domain.AcademicCalculations
import com.example.model.AcademicDataState
import com.example.model.AcademyNotification
import com.example.model.AuthSession
import com.example.model.InquiryStatus
import com.example.model.NotificationType
import com.example.model.RegistrationInquiry
import com.example.model.StaffAttendanceRecord
import com.example.model.StaffMember
import com.example.model.Student
import com.example.model.StudentAttendanceRecord
import com.example.model.StudyMaterial
import com.example.model.TabKey
import com.example.model.WeeklyTestScore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class ParentLoginOutcome {
    data object Success : ParentLoginOutcome()
    data class MultipleMatches(val candidates: List<DisambiguationCandidate>) : ParentLoginOutcome()
    data class Error(val message: String) : ParentLoginOutcome()
}

class AcademicViewModel(
    application: Application,
    private val firebaseUid: String,
    private val firebaseEmail: String
) : AndroidViewModel(application) {

    private val storage = AcademicStorage(application.applicationContext)
    private val cloudRepo = FirestoreAcademicRepository(application.applicationContext)

    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    private val _data = MutableStateFlow(
        AcademicDataState(
            batches = SampleAcademicData.initialBatches,
            students = emptyList(),
            staff = emptyList(),
            studentAttendance = emptyList(),
            staffAttendance = emptyList(),
            weeklyScores = emptyList(),
            materials = emptyList(),
            registrations = emptyList()
        )
    )
    val data: StateFlow<AcademicDataState> = _data.asStateFlow()

    private val _session = MutableStateFlow<AuthSession?>(null)
    val session: StateFlow<AuthSession?> = _session.asStateFlow()

    private val _activeTab = MutableStateFlow(TabKey.DASHBOARD)
    val activeTab: StateFlow<TabKey> = _activeTab.asStateFlow()

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isAuthenticatingPortal = MutableStateFlow(false)
    val isAuthenticatingPortal: StateFlow<Boolean> = _isAuthenticatingPortal.asStateFlow()

    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud: StateFlow<Boolean> = _isSyncingCloud.asStateFlow()

    private val _cloudMessage = MutableStateFlow<String?>(null)
    val cloudMessage: StateFlow<String?> = _cloudMessage.asStateFlow()

    private val _lastNotifReadAtMs = MutableStateFlow(0L)
    private val _clearedNotifBeforeMs = MutableStateFlow(0L)

    val visibleNotifications: StateFlow<List<AcademyNotification>> =
        combine(_data, _clearedNotifBeforeMs, _session) { state, clearedBefore, activeSession ->
            state.notifications.filter { n ->
                if (n.createdAtMs <= clearedBefore) return@filter false
                when (activeSession) {
                    is AuthSession.StudentSession -> when (n.type) {
                        NotificationType.ATTENDANCE,
                        NotificationType.MARKS -> n.targetStudentId.equals(activeSession.studentId, ignoreCase = true) ||
                            n.scopeKey.equals("student:${activeSession.studentId}", ignoreCase = true)
                        NotificationType.NOTES -> n.targetClassName.trim().equals(activeSession.className.trim(), ignoreCase = true) ||
                            n.scopeKey.equals("class:${activeSession.className.trim()}", ignoreCase = true)
                    }
                    else -> true
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val unreadNotificationsCount: StateFlow<Int> =
        combine(visibleNotifications, _lastNotifReadAtMs) { visible, lastRead ->
            visible.count { it.createdAtMs > lastRead }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private var cloudObserverJob: Job? = null

    init {
        viewModelScope.launch {
            _lastNotifReadAtMs.value = storage.loadLastNotifReadAtMs(firebaseUid)
            _clearedNotifBeforeMs.value = storage.loadClearedNotifBeforeMs(firebaseUid)
            _data.value = storage.loadAcademicData()
            val savedSession = storage.loadAuthSession(expectedFirebaseUid = firebaseUid)
            _session.value = savedSession
            if (savedSession != null) {
                attachCloudListenerForSession(savedSession)
            }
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

    fun clearCloudMessage() {
        _cloudMessage.value = null
    }

    fun markNotificationsRead() {
        val newest = _data.value.notifications.maxOfOrNull { it.createdAtMs } ?: System.currentTimeMillis()
        val markTs = maxOf(newest, System.currentTimeMillis())
        _lastNotifReadAtMs.value = markTs
        viewModelScope.launch {
            storage.saveLastNotifReadAtMs(markTs, firebaseUid)
        }
    }

    fun clearAllNotifications() {
        val currentState = _data.value
        val newest = currentState.notifications.maxOfOrNull { it.createdAtMs } ?: 0L
        val clearTs = maxOf(newest, System.currentTimeMillis())
        _clearedNotifBeforeMs.value = clearTs
        if (_lastNotifReadAtMs.value < clearTs) {
            _lastNotifReadAtMs.value = clearTs
        }

        val isAdmin = _session.value is AuthSession.Publisher
        val toDeleteIds = if (isAdmin) {
            currentState.notifications.filter { it.createdAtMs <= clearTs }.map { it.id }
        } else {
            emptyList()
        }

        if (isAdmin && toDeleteIds.isNotEmpty()) {
            val remaining = currentState.notifications.filter { it.createdAtMs > clearTs }
            updateDataLocally(currentState.copy(notifications = remaining))
        }

        viewModelScope.launch {
            storage.saveClearedNotifBeforeMs(clearTs, firebaseUid)
            storage.saveLastNotifReadAtMs(_lastNotifReadAtMs.value, firebaseUid)
            if (isAdmin && toDeleteIds.isNotEmpty() && _isOnline.value && firebaseUid.isNotBlank()) {
                val res = cloudRepo.deleteNotifications(toDeleteIds)
                if (res.isFailure) {
                    _cloudMessage.value = friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception("Unable to clear notifications online"))
                }
            }
        }
    }

    fun cancelCloudListeners() {
        cloudObserverJob?.cancel()
        cloudObserverJob = null
    }

    fun loginTeacher(password: String, onResult: (String?) -> Unit) {
        if (_isAuthenticatingPortal.value) return
        viewModelScope.launch {
            _isAuthenticatingPortal.value = true
            try {
                val newSession = AuthSession.Publisher(displayName = "Admin")
                val roleRes = if (_isOnline.value && firebaseUid.isNotBlank()) {
                    cloudRepo.claimTeacherRoleFast(password)
                } else {
                    Result.success(Unit)
                }

                if (roleRes.isFailure && _isOnline.value) {
                    val err = roleRes.exceptionOrNull()
                    val msg = if (err != null) friendlyFirestoreMessage(err) else "Unable to authorize Admin access in cloud."
                    if (msg.contains("Permission denied", ignoreCase = true) ||
                        msg.contains("not been initialized", ignoreCase = true)
                    ) {
                        onResult(msg)
                        return@launch
                    }
                }

                val restoredRoster = if (_data.value.students.size <= 1) {
                    storage.loadAcademicData()
                } else {
                    _data.value
                }
                _data.value = restoredRoster
                _session.value = newSession
                _activeTab.value = TabKey.DASHBOARD
                storage.saveAuthSession(newSession, firebaseUid)
                attachCloudListenerForSession(newSession)
                onResult(null)

                if (_isOnline.value && firebaseUid.isNotBlank()) {
                    viewModelScope.launch {
                        _isSyncingCloud.value = true
                        val seedRes = cloudRepo.ensureTeacherDataSeededAndMigrated(
                            password = password,
                            localFallbackState = restoredRoster
                        )
                        _isSyncingCloud.value = false
                        if (seedRes.getOrNull() == true) {
                            _cloudMessage.value = "Cloud workspace synced (${_data.value.students.size} students)."
                        } else if (seedRes.isFailure) {
                            val err = seedRes.exceptionOrNull()
                            if (err != null) {
                                _cloudMessage.value = friendlyFirestoreMessage(err)
                            }
                        }
                    }
                }
            } finally {
                _isAuthenticatingPortal.value = false
            }
        }
    }

    fun loginParent(
        selectedBatchId: String,
        firstName: String,
        password: String,
        chosenStudentDocId: String? = null,
        onResult: (ParentLoginOutcome) -> Unit
    ) {
        val cleanBatch = selectedBatchId.trim()
        val trimmedName = firstName.trim()
        val trimmedPwd = password.trim().uppercase(Locale.ROOT)
        if (_isAuthenticatingPortal.value) return
        viewModelScope.launch {
            if (cleanBatch.isBlank() || cleanBatch == "ALL") {
                onResult(ParentLoginOutcome.Error("Please select your student's batch."))
                return@launch
            }
            if (trimmedName.isBlank() || trimmedPwd.isBlank()) {
                onResult(ParentLoginOutcome.Error("Enter student first name and password."))
                return@launch
            }

            _isAuthenticatingPortal.value = true
            try {
                val cachedRoster = if (_data.value.students.size <= 1) {
                    storage.loadAcademicData()
                } else {
                    _data.value
                }

                val localMatches = findLocalParentStudentsIn(
                    students = cachedRoster.students,
                    selectedBatchId = cleanBatch,
                    firstName = trimmedName,
                    passwordUpper = trimmedPwd
                )
                val exactLocalMatch = if (!chosenStudentDocId.isNullOrBlank()) {
                    localMatches.firstOrNull { it.id.equals(chosenStudentDocId, ignoreCase = true) }
                } else if (localMatches.size == 1) {
                    localMatches.first()
                } else {
                    null
                }

                var matchedStudent: Student? = null
                var matchedClassName: String? = null

                if (_isOnline.value && firebaseUid.isNotBlank()) {
                    when (
                        val claim = cloudRepo.resolveAndClaimParentStudent(
                            batchId = cleanBatch,
                            firstName = trimmedName,
                            password = trimmedPwd,
                            selectedStudentDocIdOverride = chosenStudentDocId,
                            fallbackStudentIdHint = exactLocalMatch?.id
                        )
                    ) {
                        is ParentClaimResult.Success -> {
                            if (claim.student.batchId != cleanBatch) {
                                onResult(ParentLoginOutcome.Error("This student belongs to a different batch."))
                                return@launch
                            }
                            matchedStudent = claim.student
                            matchedClassName = claim.className
                        }
                        is ParentClaimResult.MultipleMatches -> {
                            onResult(ParentLoginOutcome.MultipleMatches(claim.candidates))
                            return@launch
                        }
                        is ParentClaimResult.InvalidCredentials -> {
                            // When online, never bypass cloud verification with stale cached passwords
                            // (doing so also causes PERMISSION_DENIED because no parent_grants/{uid} exists).
                            onResult(ParentLoginOutcome.Error(claim.message))
                            return@launch
                        }
                        is ParentClaimResult.Error -> {
                            // When online, surface the real cloud error rather than entering a session
                            // without a verified parent_grants/{uid} document.
                            onResult(ParentLoginOutcome.Error(claim.message))
                            return@launch
                        }
                    }
                } else {
                    if (localMatches.size > 1 && chosenStudentDocId.isNullOrBlank()) {
                        onResult(
                            ParentLoginOutcome.MultipleMatches(
                                localMatches.map { DisambiguationCandidate(it.id, it.name) }
                            )
                        )
                        return@launch
                    }
                    val fallback = exactLocalMatch
                    if (fallback == null) {
                        onResult(
                            ParentLoginOutcome.Error(
                                "Invalid batch, student first name, or password."
                            )
                        )
                        return@launch
                    }
                    matchedStudent = fallback
                    matchedClassName = AcademicCalculations.getBatchClassName(cachedRoster.batches, fallback.batchId)
                }

                val st = matchedStudent
                val cls = matchedClassName.ifBlank { "Class 10 CBSE" }
                _data.value = cachedRoster.copy(students = listOf(st))

                val newSession = AuthSession.StudentSession(
                    studentId = st.id,
                    batchId = st.batchId,
                    className = cls,
                    displayName = st.name
                )
                _session.value = newSession
                _activeTab.value = TabKey.DASHBOARD
                storage.saveAuthSession(newSession, firebaseUid)
                attachCloudListenerForSession(newSession)
                onResult(ParentLoginOutcome.Success)
            } finally {
                _isAuthenticatingPortal.value = false
            }
        }
    }

    private fun findLocalParentStudentsIn(
        students: List<Student>,
        selectedBatchId: String,
        firstName: String,
        passwordUpper: String
    ): List<Student> {
        val targetSlug = AcademicCalculations.studentNameSlug(firstName)
        return students.filter { st ->
            st.batchId == selectedBatchId &&
                st.password.equals(passwordUpper, ignoreCase = true) &&
                (AcademicCalculations.studentNameSlug(st.name).equals(targetSlug, ignoreCase = true) ||
                    st.id.equals(firstName.trim(), ignoreCase = true))
        }
    }

    @OptIn(FlowPreview::class)
    private fun attachCloudListenerForSession(activeSession: AuthSession) {
        cloudObserverJob?.cancel()
        if (firebaseUid.isBlank()) return

        cloudObserverJob = viewModelScope.launch {
            when (activeSession) {
                is AuthSession.Publisher -> {
                    cloudRepo.observeTeacherData()
                        .conflate()
                        .debounce(60)
                        .catch { error ->
                            if (error is CancellationException && error.cause == null) throw error
                            _cloudMessage.value = friendlyFirestoreMessage(error)
                        }
                        .collect { remote ->
                            if (remote.students.isNotEmpty() || remote.batches.isNotEmpty()) {
                                val localUriById = _data.value.materials
                                    .mapNotNull { m -> m.attachmentUri?.takeIf { it.isNotBlank() }?.let { m.id to it } }
                                    .toMap()
                                val mergedMaterials = remote.materials
                                    .filterNot { it.id in InstituteConfig.LEGACY_DEMO_MATERIAL_IDS }
                                    .map { m ->
                                        if (m.attachmentUri.isNullOrBlank() && localUriById.containsKey(m.id)) {
                                            m.copy(attachmentUri = localUriById[m.id])
                                        } else {
                                            m
                                        }
                                    }
                                val rawNext = remote.copy(
                                    batches = remote.batches.ifEmpty { _data.value.batches },
                                    staff = remote.staff.ifEmpty { _data.value.staff },
                                    materials = mergedMaterials
                                )
                                val (cleanNext, _) = AcademicCalculations.migrateLegacyAcademicData(rawNext)
                                _data.value = cleanNext
                                storage.saveAcademicData(cleanNext)
                            }
                        }
                }
                is AuthSession.StudentSession -> {
                    cloudRepo.observeParentData(
                        studentDocId = activeSession.studentId,
                        className = activeSession.className
                    )
                        .conflate()
                        .debounce(60)
                        .catch { error ->
                            if (error is CancellationException && error.cause == null) throw error
                            _cloudMessage.value = friendlyFirestoreMessage(error)
                        }
                        .collect { bundle ->
                            if (bundle != null) {
                                val current = _data.value
                                _data.value = current.copy(
                                    batches = bundle.batches.ifEmpty { current.batches },
                                    students = listOf(bundle.student),
                                    weeklyScores = bundle.scores,
                                    studentAttendance = bundle.attendance,
                                    materials = bundle.materials.filterNot { it.id in InstituteConfig.LEGACY_DEMO_MATERIAL_IDS },
                                    notifications = bundle.notifications
                                )
                            }
                        }
                }
            }
        }
    }

    fun logout() {
        val wasParent = _session.value is AuthSession.StudentSession
        cancelCloudListeners()
        _session.value = null
        _activeTab.value = TabKey.DASHBOARD
        viewModelScope.launch {
            storage.saveAuthSession(null)
            if (wasParent) {
                _data.value = storage.loadAcademicData()
            }
        }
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

    fun syncAllToCloud() {
        if (_isSyncingCloud.value) return
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                // 1. Migrate local snapshot first so zero legacy 26CBSE/26ICSE IDs remain in memory or disk
                val (localMigrated, localMoved) = AcademicCalculations.migrateLegacyAcademicData(_data.value)
                if (localMoved > 0) {
                    _data.value = localMigrated
                    storage.saveAcademicData(localMigrated)
                }

                // 2. Migrate & delete old 26CBSE/26ICSE cloud records FIRST; never swallow errors
                val migrationRes = cloudRepo.migrateLegacyPrefixesAndDeleteOld()
                if (migrationRes.isFailure) {
                    val err = migrationRes.exceptionOrNull() ?: Exception("Legacy migration failed")
                    _cloudMessage.value = "Legacy 26CBSE/26ICSE migration failed: ${friendlyFirestoreMessage(err)}"
                    return@launch
                }
                val migration = migrationRes.getOrThrow()

                // 3. If cloud migration moved/deleted records, merge authoritative cloud state with local edits
                //    so stale local fields never overwrite freshly migrated 26XCBSE/26XICSE cloud data.
                val stateToSync = if (migration.movedCount > 0 || migration.deletedCount > 0) {
                    val cloudState = cloudRepo.fetchCurrentTeacherState().getOrNull()
                    if (cloudState != null) {
                        mergeMigratedCloudWithLocal(cloudState, localMigrated)
                    } else {
                        localMigrated
                    }
                } else {
                    localMigrated
                }

                _data.value = stateToSync
                storage.saveAcademicData(stateToSync)

                val res = cloudRepo.syncFullState(stateToSync)
                _cloudMessage.value = if (res.isSuccess) {
                    val legacyNote = when {
                        migration.remainingLegacyCount > 0 ->
                            " (migrated ${migration.movedCount}, deleted ${migration.deletedCount}; ${migration.remainingLegacyCount} legacy records still pending)"
                        localMoved + migration.movedCount + migration.deletedCount > 0 ->
                            " (migrated ${localMoved + migration.movedCount} & deleted ${migration.deletedCount} old 26CBSE/26ICSE records)"
                        else -> ""
                    }
                    "Synced online: ${stateToSync.registrations.size} inquiries, ${stateToSync.students.size} students, ${stateToSync.weeklyScores.size} marks, ${stateToSync.studentAttendance.size} attendance logs, ${stateToSync.materials.size} notes$legacyNote."
                } else {
                    friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception("Sync failed"))
                }
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    private fun mergeMigratedCloudWithLocal(
        cloudState: AcademicDataState,
        localState: AcademicDataState
    ): AcademicDataState {
        val (cleanCloud, _) = AcademicCalculations.migrateLegacyAcademicData(cloudState)
        val (cleanLocal, _) = AcademicCalculations.migrateLegacyAcademicData(localState)

        val studentsById = cleanCloud.students.associateBy { it.id.uppercase(Locale.ROOT) }.toMutableMap()
        cleanLocal.students.forEach { st ->
            val key = st.id.uppercase(Locale.ROOT)
            val existing = studentsById[key]
            if (existing == null) {
                studentsById[key] = st
            } else {
                studentsById[key] = existing.copy(
                    parentName = existing.parentName.ifBlank { st.parentName },
                    phone = existing.phone.ifBlank { st.phone },
                    schoolName = existing.schoolName.ifBlank { st.schoolName },
                    motherName = existing.motherName.ifBlank { st.motherName },
                    motherPhone = existing.motherPhone.ifBlank { st.motherPhone },
                    fatherName = existing.fatherName.ifBlank { st.fatherName },
                    fatherPhone = existing.fatherPhone.ifBlank { st.fatherPhone },
                    password = when {
                        existing.password.isNotBlank() && !existing.password.equals(InstituteConfig.DEFAULT_PARENT_PASSWORD, ignoreCase = true) -> existing.password
                        st.password.isNotBlank() && !st.password.equals(InstituteConfig.DEFAULT_PARENT_PASSWORD, ignoreCase = true) -> st.password
                        else -> existing.password.ifBlank { st.password }
                    }
                )
            }
        }

        val scoresByKey = cleanCloud.weeklyScores.associateBy { AcademicCalculations.scoreCompositeKey(it) }.toMutableMap()
        cleanLocal.weeklyScores.forEach { sc ->
            val k = AcademicCalculations.scoreCompositeKey(sc)
            val existing = scoresByKey[k]
            if (existing == null || sc.updatedAt > existing.updatedAt) {
                scoresByKey[k] = sc
            }
        }

        val attByKey = cleanCloud.studentAttendance.associateBy { AcademicCalculations.attendanceCompositeKey(it) }.toMutableMap()
        cleanLocal.studentAttendance.forEach { rec ->
            val k = AcademicCalculations.attendanceCompositeKey(rec)
            if (!attByKey.containsKey(k)) {
                attByKey[k] = rec
            }
        }

        val regsById = cleanCloud.registrations.associateBy { it.id }.toMutableMap()
        cleanLocal.registrations.forEach { reg ->
            if (!regsById.containsKey(reg.id)) regsById[reg.id] = reg
        }

        val matsById = cleanCloud.materials.associateBy { it.id }.toMutableMap()
        cleanLocal.materials.forEach { m ->
            val existing = matsById[m.id]
            if (existing == null) {
                matsById[m.id] = m
            } else if (existing.attachmentUri.isNullOrBlank() && !m.attachmentUri.isNullOrBlank()) {
                matsById[m.id] = existing.copy(attachmentUri = m.attachmentUri)
            }
        }

        val notifsById = cleanCloud.notifications.associateBy { it.id }.toMutableMap()
        cleanLocal.notifications.forEach { n ->
            if (!notifsById.containsKey(n.id)) notifsById[n.id] = n
        }

        return cleanCloud.copy(
            version = InstituteConfig.DATA_SCHEMA_VERSION,
            batches = cleanCloud.batches.ifEmpty { cleanLocal.batches },
            students = studentsById.values.sortedBy { it.name },
            staff = cleanCloud.staff.ifEmpty { cleanLocal.staff },
            weeklyScores = scoresByKey.values.toList(),
            studentAttendance = attByKey.values.toList(),
            staffAttendance = cleanCloud.staffAttendance.ifEmpty { cleanLocal.staffAttendance },
            materials = matsById.values
                .filterNot { it.id in InstituteConfig.LEGACY_DEMO_MATERIAL_IDS }
                .sortedByDescending { it.uploadDate },
            registrations = regsById.values.sortedByDescending { it.createdAt },
            notifications = notifsById.values.sortedByDescending { it.createdAtMs }
        )
    }

    fun importParsedData(parsed: ParsedImportResult) {
        val current = _data.value
        val batchMap = current.batches.associateBy { it.id }.toMutableMap()
        parsed.batches.forEach { batchMap[it.id] = it }

        val studentMap = current.students.associateBy { it.id.lowercase(Locale.ROOT) }.toMutableMap()
        parsed.students.forEach { studentMap[it.id.lowercase(Locale.ROOT)] = it }

        val scoreMap = current.weeklyScores.associateBy { AcademicCalculations.scoreCompositeKey(it) }.toMutableMap()
        parsed.weeklyScores.forEach { scoreMap[AcademicCalculations.scoreCompositeKey(it)] = it }

        val attMap = current.studentAttendance.associateBy { AcademicCalculations.attendanceCompositeKey(it) }.toMutableMap()
        parsed.studentAttendance.forEach { attMap[AcademicCalculations.attendanceCompositeKey(it)] = it }

        val nextState = current.copy(
            batches = batchMap.values.toList(),
            students = studentMap.values.sortedBy { it.name },
            weeklyScores = scoreMap.values.toList(),
            studentAttendance = attMap.values.toList()
        )
        val changedAttendance = AcademicCalculations.detectChangedAttendance(
            previousRecords = current.studentAttendance,
            nextRecords = parsed.studentAttendance
        )
        val changedScores = AcademicCalculations.detectChangedWeeklyScores(
            previousScores = current.weeklyScores,
            nextScores = parsed.weeklyScores
        )

        val nowMs = System.currentTimeMillis()
        val dateToday = todayIso()
        val attNotifs = changedAttendance.mapIndexed { idx, rec ->
            val cls = AcademicCalculations.getBatchClassName(nextState.batches, rec.batchId)
            AcademyNotification(
                id = "NTF-ATT-${rec.id}-$nowMs-$idx",
                type = NotificationType.ATTENDANCE,
                scopeKey = "student:${rec.studentId}",
                title = "Daily Attendance · ${rec.date}",
                message = "Marked ${rec.status.label} on ${rec.date}.",
                targetBatchId = rec.batchId,
                targetClassName = cls,
                targetStudentId = rec.studentId,
                createdAtMs = nowMs + idx,
                createdDateLabel = dateToday,
                createdBy = "Admin"
            )
        }
        val scoreNotifs = changedScores.mapIndexed { idx, sc ->
            val cls = AcademicCalculations.getBatchClassName(nextState.batches, sc.batchId)
            val resultText = if (sc.isAbsent) {
                "Absent"
            } else {
                "${AcademicCalculations.formatMarkNumber(sc.marksScored ?: 0.0)} / ${AcademicCalculations.formatMarkNumber(sc.maxMarks)}"
            }
            AcademyNotification(
                id = "NTF-MRK-${sc.id}-$nowMs-$idx",
                type = NotificationType.MARKS,
                scopeKey = "student:${sc.studentId}",
                title = "Marks Updated · ${sc.subject}",
                message = "${sc.testTitle}: $resultText",
                targetBatchId = sc.batchId,
                targetClassName = cls,
                targetStudentId = sc.studentId,
                createdAtMs = nowMs + attNotifs.size + idx,
                createdDateLabel = dateToday,
                createdBy = "Admin"
            )
        }
        val importNotifs = attNotifs + scoreNotifs
        val stateWithNotifs = if (importNotifs.isEmpty()) {
            nextState
        } else {
            nextState.copy(
                notifications = (importNotifs.reversed() + nextState.notifications).distinctBy { it.id }.take(150)
            )
        }
        updateDataLocally(stateWithNotifs)

        viewModelScope.launch {
            _isSyncingCloud.value = true
            val res = cloudRepo.syncImportedEntities(
                batches = parsed.batches,
                students = parsed.students,
                scores = parsed.weeklyScores,
                attendance = parsed.studentAttendance,
                allBatches = stateWithNotifs.batches,
                allStudents = stateWithNotifs.students
            )
            if (importNotifs.isNotEmpty()) {
                cloudRepo.saveNotifications(importNotifs)
            }
            _isSyncingCloud.value = false
            _cloudMessage.value = if (res.isSuccess) {
                "Imported & synced ${parsed.students.size} students, ${parsed.weeklyScores.size} marks, ${parsed.studentAttendance.size} attendance logs."
            } else {
                "Imported locally; cloud sync error: ${friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception())}"
            }
        }
    }

    fun addOrUpdateStudent(originalStudentId: String?, student: Student) {
        val current = _data.value
        val normalizedOrigId = originalStudentId?.trim()?.takeIf { it.isNotBlank() }
        val oldSnapshot = if (normalizedOrigId != null) {
            current.students.firstOrNull { it.id.equals(normalizedOrigId, ignoreCase = true) }
        } else {
            current.students.firstOrNull { it.id.equals(student.id, ignoreCase = true) }
        }
        val isRenamed = normalizedOrigId != null && !normalizedOrigId.equals(student.id, ignoreCase = true)

        val updatedStudents = current.students
            .filterNot {
                it.id.equals(student.id, ignoreCase = true) ||
                    (normalizedOrigId != null && it.id.equals(normalizedOrigId, ignoreCase = true))
            }
            .plus(student)
            .sortedBy { it.name }

        val updatedScores = if (isRenamed && normalizedOrigId != null) {
            current.weeklyScores.map { sc ->
                if (sc.studentId.equals(normalizedOrigId, ignoreCase = true)) {
                    sc.copy(
                        id = "${sc.batchId}_${sc.month}_${sc.week}_${student.id}",
                        studentId = student.id
                    )
                } else {
                    sc
                }
            }
        } else {
            current.weeklyScores
        }

        val updatedAttendance = if (isRenamed && normalizedOrigId != null) {
            current.studentAttendance.map { rec ->
                if (rec.studentId.equals(normalizedOrigId, ignoreCase = true)) {
                    rec.copy(
                        id = "${rec.batchId}_${rec.date}_${student.id}",
                        studentId = student.id
                    )
                } else {
                    rec
                }
            }
        } else {
            current.studentAttendance
        }

        val updatedRegs = if (isRenamed && normalizedOrigId != null) {
            current.registrations.map { reg ->
                if (reg.enrolledStudentId != null && reg.enrolledStudentId.equals(normalizedOrigId, ignoreCase = true)) {
                    reg.copy(enrolledStudentId = student.id)
                } else {
                    reg
                }
            }
        } else {
            current.registrations
        }

        updateDataLocally(
            current.copy(
                students = updatedStudents,
                weeklyScores = updatedScores,
                studentAttendance = updatedAttendance,
                registrations = updatedRegs
            )
        )

        val className = AcademicCalculations.getBatchClassName(current.batches, student.batchId)
            .ifBlank { "Class 10 CBSE" }
        val oldClassName = oldSnapshot?.let {
            AcademicCalculations.getBatchClassName(current.batches, it.batchId).ifBlank { className }
        } ?: className
        val batchStudents = updatedStudents.filter { it.batchId == student.batchId || it.batchId == oldSnapshot?.batchId }
        val scoresForStudent = updatedScores.filter { it.studentId.equals(student.id, ignoreCase = true) }
        val attForStudent = updatedAttendance.filter { it.studentId.equals(student.id, ignoreCase = true) }
        val regsChanged = if (isRenamed && normalizedOrigId != null) {
            updatedRegs.filter { it.enrolledStudentId.equals(student.id, ignoreCase = true) }
        } else {
            emptyList()
        }

        viewModelScope.launch {
            _isSyncingCloud.value = true
            val res = cloudRepo.saveEditedStudent(
                originalStudentId = normalizedOrigId,
                updatedStudent = student,
                className = className,
                batchStudents = batchStudents,
                updatedScoresForStudent = scoresForStudent,
                updatedAttendanceForStudent = attForStudent,
                updatedRegistrations = regsChanged,
                oldStudentSnapshot = oldSnapshot,
                oldBatchClassName = oldClassName
            )
            _isSyncingCloud.value = false
            _cloudMessage.value = if (res.isSuccess) {
                "Updated ${student.name} (ID: ${student.id} · Pwd: ${student.password}) & synced online."
            } else {
                "Saved locally; cloud sync error: ${friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception())}"
            }
        }
    }

    fun deleteStudent(studentId: String) {
        val current = _data.value
        val target = current.students.firstOrNull { it.id.equals(studentId, ignoreCase = true) } ?: return
        val remainingStudents = current.students.filterNot { it.id.equals(target.id, ignoreCase = true) }
        val remainingScores = current.weeklyScores.filterNot { it.studentId.equals(target.id, ignoreCase = true) }
        val remainingAttendance = current.studentAttendance.filterNot { it.studentId.equals(target.id, ignoreCase = true) }
        val remainingRegs = current.registrations.map { reg ->
            if (reg.enrolledStudentId?.equals(target.id, ignoreCase = true) == true) {
                reg.copy(enrolledStudentId = null)
            } else {
                reg
            }
        }

        updateDataLocally(
            current.copy(
                students = remainingStudents,
                weeklyScores = remainingScores,
                studentAttendance = remainingAttendance,
                registrations = remainingRegs
            )
        )

        val className = AcademicCalculations.getBatchClassName(current.batches, target.batchId).ifBlank { "Class 10 CBSE" }
        val remainingInBatch = remainingStudents.filter { it.batchId == target.batchId }

        viewModelScope.launch {
            _isSyncingCloud.value = true
            val res = cloudRepo.deleteStudent(target, className, remainingInBatch)
            _isSyncingCloud.value = false
            _cloudMessage.value = if (res.isSuccess) {
                "Removed student ${target.name} from roster & cloud."
            } else {
                "Removed locally; cloud error: ${friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception())}"
            }
        }
    }

    fun addOrUpdateStaff(member: StaffMember) {
        val current = _data.value
        val exists = current.staff.any { it.id.equals(member.id, ignoreCase = true) }
        val nextStaff = if (exists) {
            current.staff.map { if (it.id.equals(member.id, ignoreCase = true)) member else it }
        } else {
            (current.staff + member).sortedBy { it.id }
        }
        updateDataLocally(current.copy(staff = nextStaff))
        viewModelScope.launch {
            val res = cloudRepo.upsertStaff(member)
            if (res.isSuccess) {
                _cloudMessage.value = "Staff record saved for ${member.name}."
            } else {
                _cloudMessage.value = friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception())
            }
        }
    }

    fun deleteStaff(staffId: String) {
        val current = _data.value
        val target = current.staff.firstOrNull { it.id.equals(staffId, ignoreCase = true) } ?: return
        val nextStaff = current.staff.filterNot { it.id.equals(staffId, ignoreCase = true) }
        val nextAtt = current.staffAttendance.filterNot { it.staffId.equals(staffId, ignoreCase = true) }
        updateDataLocally(current.copy(staff = nextStaff, staffAttendance = nextAtt))
        viewModelScope.launch {
            val res = cloudRepo.deleteStaff(staffId)
            if (res.isSuccess) {
                _cloudMessage.value = "Removed staff member ${target.name}."
            } else {
                _cloudMessage.value = friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception())
            }
        }
    }

    fun addMaterial(material: StudyMaterial) {
        val currentState = _data.value
        val alreadyExists = currentState.materials.any { it.id == material.id }
        val nowMs = System.currentTimeMillis()
        val notif = if (!alreadyExists) {
            AcademyNotification(
                id = "NTF-MAT-${material.id}-$nowMs",
                type = NotificationType.NOTES,
                scopeKey = "class:${material.className}",
                title = "New Notes Uploaded · ${material.subject}",
                message = "Week ${material.week}: ${material.title} (${material.className})",
                targetBatchId = "",
                targetClassName = material.className,
                targetStudentId = "",
                createdAtMs = nowMs,
                createdDateLabel = material.uploadDate.ifBlank { todayIso() },
                createdBy = "Admin"
            )
        } else {
            null
        }
        val updated = currentState.copy(
            materials = listOf(material) + currentState.materials.filterNot { it.id == material.id },
            notifications = if (notif != null) {
                (listOf(notif) + currentState.notifications).take(150)
            } else {
                currentState.notifications
            }
        )
        updateDataLocally(updated)
        viewModelScope.launch {
            val res = cloudRepo.saveMaterial(material)
            if (notif != null) {
                cloudRepo.saveNotifications(listOf(notif))
            }
            if (res.isSuccess) {
                _cloudMessage.value = "Published ${material.title} & notified ${material.className} parents."
            } else {
                _cloudMessage.value = friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception())
            }
        }
    }

    fun updateStudentAttendance(records: List<StudentAttendanceRecord>) {
        val changed = AcademicCalculations.detectChangedAttendance(
            previousRecords = _data.value.studentAttendance,
            nextRecords = records
        )
        val nowMs = System.currentTimeMillis()
        val dateToday = todayIso()
        val newNotifs = changed.mapIndexed { idx, rec ->
            val cls = AcademicCalculations.getBatchClassName(_data.value.batches, rec.batchId)
            AcademyNotification(
                id = "NTF-ATT-${rec.id}-$nowMs-$idx",
                type = NotificationType.ATTENDANCE,
                scopeKey = "student:${rec.studentId}",
                title = "Daily Attendance · ${rec.date}",
                message = "Marked ${rec.status.label} on ${rec.date}.",
                targetBatchId = rec.batchId,
                targetClassName = cls,
                targetStudentId = rec.studentId,
                createdAtMs = nowMs + idx,
                createdDateLabel = dateToday,
                createdBy = "Admin"
            )
        }
        updateDataLocally(
            _data.value.copy(
                studentAttendance = records,
                notifications = if (newNotifs.isEmpty()) {
                    _data.value.notifications
                } else {
                    (newNotifs.reversed() + _data.value.notifications).distinctBy { it.id }.take(150)
                }
            )
        )
        if (changed.isNotEmpty()) {
            viewModelScope.launch {
                val res = cloudRepo.saveStudentAttendanceRecords(changed)
                if (newNotifs.isNotEmpty()) {
                    cloudRepo.saveNotifications(newNotifs)
                }
                _cloudMessage.value = if (res.isSuccess) {
                    val count = changed.map { it.studentId }.distinct().size
                    val batchIds = changed.map { it.batchId }.distinct()
                    val allUpdated = batchIds.size == 1 &&
                        _data.value.students.count { it.batchId == batchIds.first() }.let { total -> total > 0 && count >= total }
                    if (allUpdated) {
                        "Attendance saved & notified all $count students in batch."
                    } else {
                        "Attendance saved & notified $count updated ${if (count == 1) "student" else "students"}."
                    }
                } else {
                    friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception())
                }
            }
        }
    }

    fun updateStaffAttendance(records: List<StaffAttendanceRecord>) {
        val prevMap = _data.value.staffAttendance.associateBy { it.id }
        val changed = records.filter { prevMap[it.id] != it }
        updateDataLocally(_data.value.copy(staffAttendance = records))
        if (changed.isNotEmpty()) {
            viewModelScope.launch {
                cloudRepo.saveStaffAttendanceRecords(changed)
            }
        }
    }

    fun saveWeeklyScores(scores: List<WeeklyTestScore>) {
        val changed = AcademicCalculations.detectChangedWeeklyScores(
            previousScores = _data.value.weeklyScores,
            nextScores = scores
        )
        val nowMs = System.currentTimeMillis()
        val dateToday = todayIso()
        val newNotifs = changed.mapIndexed { idx, sc ->
            val cls = AcademicCalculations.getBatchClassName(_data.value.batches, sc.batchId)
            val resultText = if (sc.isAbsent) {
                "Absent"
            } else {
                "${AcademicCalculations.formatMarkNumber(sc.marksScored ?: 0.0)} / ${AcademicCalculations.formatMarkNumber(sc.maxMarks)}"
            }
            AcademyNotification(
                id = "NTF-MRK-${sc.id}-$nowMs-$idx",
                type = NotificationType.MARKS,
                scopeKey = "student:${sc.studentId}",
                title = "Marks Updated · ${sc.subject}",
                message = "${sc.testTitle}: $resultText",
                targetBatchId = sc.batchId,
                targetClassName = cls,
                targetStudentId = sc.studentId,
                createdAtMs = nowMs + idx,
                createdDateLabel = dateToday,
                createdBy = "Admin"
            )
        }
        updateDataLocally(
            _data.value.copy(
                weeklyScores = scores,
                notifications = if (newNotifs.isEmpty()) {
                    _data.value.notifications
                } else {
                    (newNotifs.reversed() + _data.value.notifications).distinctBy { it.id }.take(150)
                }
            )
        )
        if (changed.isNotEmpty()) {
            viewModelScope.launch {
                val res = cloudRepo.saveWeeklyScoreRecords(changed)
                if (newNotifs.isNotEmpty()) {
                    cloudRepo.saveNotifications(newNotifs)
                }
                _cloudMessage.value = if (res.isSuccess) {
                    val count = changed.map { it.studentId }.distinct().size
                    val batchIds = changed.map { it.batchId }.distinct()
                    val allUpdated = batchIds.size == 1 &&
                        _data.value.students.count { it.batchId == batchIds.first() }.let { total -> total > 0 && count >= total }
                    if (allUpdated) {
                        "Marks saved & notified all $count students in batch."
                    } else {
                        "Marks saved & notified $count updated ${if (count == 1) "student" else "students"}."
                    }
                } else {
                    friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception())
                }
            }
        }
    }

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun addOrUpdateInquiry(inquiry: RegistrationInquiry) {
        val currentRegs = _data.value.registrations
        val exists = currentRegs.any { it.id == inquiry.id }
        val nextRegs = if (exists) {
            currentRegs.map { if (it.id == inquiry.id) inquiry else it }
        } else {
            listOf(inquiry) + currentRegs
        }
        updateDataLocally(_data.value.copy(registrations = nextRegs))
        viewModelScope.launch {
            _isSyncingCloud.value = true
            val res = cloudRepo.saveRegistration(inquiry)
            _isSyncingCloud.value = false
            _cloudMessage.value = if (res.isSuccess) {
                if (exists) {
                    "Updated inquiry for ${inquiry.fullName} & synced online."
                } else {
                    "Saved inquiry for ${inquiry.fullName} & synced online."
                }
            } else {
                "Saved locally; cloud sync error: ${friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception())}"
            }
        }
    }

    fun deleteInquiry(inquiryId: String) {
        val currentRegs = _data.value.registrations
        val target = currentRegs.firstOrNull { it.id == inquiryId } ?: return
        val nextRegs = currentRegs.filterNot { it.id == inquiryId }
        updateDataLocally(_data.value.copy(registrations = nextRegs))
        viewModelScope.launch {
            _isSyncingCloud.value = true
            val res = cloudRepo.deleteRegistration(inquiryId)
            _isSyncingCloud.value = false
            _cloudMessage.value = if (res.isSuccess) {
                "Deleted inquiry for ${target.fullName}."
            } else {
                "Deleted locally; cloud sync error: ${friendlyFirestoreMessage(res.exceptionOrNull() ?: Exception())}"
            }
        }
    }

    fun confirmAndEnroll(inquiryId: String): Pair<String, String>? {
        val current = _data.value
        val inquiry = current.registrations.firstOrNull { it.id == inquiryId } ?: return null
        if (inquiry.enrolledStudentId != null) return null

        val resolvedBatchId = current.batches.firstOrNull { it.id == inquiry.targetBatchId }?.id
            ?: run {
                val grade = inquiry.currentGrade.lowercase(Locale.ROOT)
                val suffix = Regex("(\\d+)\\s*$").find(inquiry.targetBatchId.trim())
                    ?.groupValues?.getOrNull(1)?.trimStart('0')?.ifBlank { "1" } ?: "1"
                val gradeMatches = current.batches.filter { it.className.equals(inquiry.currentGrade, ignoreCase = true) }
                gradeMatches.firstOrNull { it.id.endsWith("-$suffix") }?.id
                    ?: gradeMatches.firstOrNull()?.id
                    ?: current.batches.firstOrNull {
                        val n = it.id.lowercase(Locale.ROOT)
                        (grade.contains("ix") && n.contains("ix")) ||
                            (grade.contains("icse") && n.contains("icse")) ||
                            (grade.contains("10 cbse") && n.contains("x-cbse"))
                    }?.id
                    ?: current.batches.firstOrNull()?.id
                    ?: "batch-x-cbse-1"
            }

        val (studentId, password) = AcademicCalculations.generateNextStudentId(
            students = current.students,
            batchIdOrName = resolvedBatchId,
            studentName = inquiry.fullName,
            phone = inquiry.phone
        )
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val newStudent = Student(
            id = studentId,
            name = inquiry.fullName,
            batchId = resolvedBatchId,
            password = password,
            parentName = inquiry.parentName,
            phone = inquiry.phone,
            joinedDate = today
        )
        val updatedInquiry = inquiry.copy(
            targetBatchId = resolvedBatchId,
            status = InquiryStatus.ADMISSION,
            enrolledStudentId = studentId
        )

        val updated = current.copy(
            students = (current.students + newStudent).sortedBy { it.name },
            registrations = current.registrations.map { r ->
                if (r.id == inquiryId) updatedInquiry else r
            }
        )
        updateDataLocally(updated)

        val className = AcademicCalculations.getBatchClassName(current.batches, newStudent.batchId)
            .ifBlank { "Class 10 CBSE" }
        val batchStudents = updated.students.filter { it.batchId == newStudent.batchId }
        viewModelScope.launch {
            val stRes = cloudRepo.upsertStudent(newStudent, className, batchStudents)
            val regRes = cloudRepo.saveRegistration(updatedInquiry)
            if (stRes.isFailure || regRes.isFailure) {
                val err = stRes.exceptionOrNull() ?: regRes.exceptionOrNull() ?: Exception("Sync failed")
                _cloudMessage.value = "Enrolled locally; cloud sync error: ${friendlyFirestoreMessage(err)}"
            }
        }
        return studentId to password
    }

    private fun updateDataLocally(next: AcademicDataState) {
        _data.value = next
        viewModelScope.launch {
            storage.saveAcademicData(next)
        }
    }

    class Factory(
        private val application: Application,
        private val firebaseUid: String,
        private val firebaseEmail: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AcademicViewModel(application, firebaseUid, firebaseEmail) as T
        }
    }
}
