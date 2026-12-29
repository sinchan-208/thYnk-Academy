package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.config.InstituteConfig
import com.example.model.AcademicDataState
import com.example.model.AcademyNotification
import com.example.model.AuthSession
import com.example.model.Batch
import com.example.model.InquiryStatus
import com.example.model.MaterialFileType
import com.example.model.NotificationType
import com.example.model.RegistrationInquiry
import com.example.model.StaffAttendanceRecord
import com.example.model.StaffAttendanceStatus
import com.example.model.StaffMember
import com.example.model.Student
import com.example.model.StudentAttendanceRecord
import com.example.model.StudentAttendanceStatus
import com.example.model.StudyMaterial
import com.example.model.WeeklyTestScore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.authDataStore by preferencesDataStore(name = "thynk_academy_prefs")

class AcademicStorage(private val context: Context) {

    private val writeMutex = Mutex()
    private val pendingLock = Any()

    @Volatile
    private var pendingSaveSnapshot: AcademicDataState? = null
    private val dataFile: File
        get() = File(context.filesDir, "thynk_academy_data_v10.json")

    private val sessionKey = stringPreferencesKey("thynk_academy_session_v7")
    private val lastNotifReadKey = longPreferencesKey("thynk_academy_last_notif_read_ms_v1")

    suspend fun loadAcademicData(): AcademicDataState {
        return try {
            val raw = withContext(Dispatchers.IO) {
                if (!dataFile.exists()) null else dataFile.readText()
            }
            if (raw.isNullOrBlank()) {
                val initial = SampleAcademicData.createInitialAcademicData()
                saveAcademicData(initial)
                return initial
            }
            val parsed = withContext(Dispatchers.Default) {
                parseAcademicData(JSONObject(raw))
            }
            if (parsed == null || parsed.students.isEmpty() || parsed.batches.isEmpty()) {
                val initial = SampleAcademicData.createInitialAcademicData()
                saveAcademicData(initial)
                return initial
            }
            val (migrated, movedCount) = com.example.domain.AcademicCalculations.migrateLegacyAcademicData(parsed)
            if (movedCount > 0 || parsed.version != InstituteConfig.DATA_SCHEMA_VERSION) {
                saveAcademicData(migrated)
            }
            migrated
        } catch (_: Exception) {
            SampleAcademicData.createInitialAcademicData()
        }
    }

    suspend fun saveAcademicData(data: AcademicDataState) {
        synchronized(pendingLock) {
            pendingSaveSnapshot = data
        }
        writeMutex.withLock {
            while (true) {
                val snapshot = synchronized(pendingLock) {
                    val next = pendingSaveSnapshot
                    pendingSaveSnapshot = null
                    next
                } ?: break
                try {
                    val json = withContext(Dispatchers.Default) {
                        serializeAcademicData(snapshot).toString()
                    }
                    withContext(Dispatchers.IO) {
                        val temp = File(context.filesDir, "thynk_academy_data_v10.tmp")
                        temp.writeText(json)
                        temp.renameTo(dataFile)
                    }
                } catch (_: Exception) {
                    // Ignore write errors gracefully
                }
            }
        }
    }

    suspend fun resetAcademicData(): AcademicDataState {
        val fresh = SampleAcademicData.createInitialAcademicData()
        saveAcademicData(fresh)
        return fresh
    }

    suspend fun loadAuthSession(expectedFirebaseUid: String = ""): AuthSession? {
        return try {
            val prefs = context.authDataStore.data.first()
            val raw = prefs[sessionKey] ?: return null
            val obj = JSONObject(raw)
            val savedUid = obj.optString("firebaseUid", "")
            if (expectedFirebaseUid.isNotBlank() && savedUid.isNotBlank() && savedUid != expectedFirebaseUid) {
                return null
            }
            when (obj.optString("role")) {
                "publisher" -> {
                    val savedName = obj.optString("displayName", "Admin")
                    val normalized = if (savedName.equals("Teacher", ignoreCase = true) ||
                        savedName.equals("Academic Publisher", ignoreCase = true)
                    ) {
                        "Admin"
                    } else {
                        savedName
                    }
                    AuthSession.Publisher(displayName = normalized)
                }
                "student" -> {
                    val studentId = obj.optString("studentId")
                    val batchId = obj.optString("batchId")
                    val className = obj.optString("className")
                    val displayName = obj.optString("displayName")
                    if (studentId.isBlank() || batchId.isBlank() || className.isBlank()) {
                        null
                    } else {
                        AuthSession.StudentSession(
                            studentId = com.example.domain.AcademicCalculations.migrateLegacyStudentId(studentId),
                            batchId = batchId,
                            className = className,
                            displayName = displayName
                        )
                    }
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveAuthSession(session: AuthSession?, firebaseUid: String = "") {
        try {
            context.authDataStore.edit { prefs ->
                if (session == null) {
                    prefs.remove(sessionKey)
                } else {
                    val obj = JSONObject()
                    if (firebaseUid.isNotBlank()) {
                        obj.put("firebaseUid", firebaseUid)
                    }
                    when (session) {
                        is AuthSession.Publisher -> {
                            obj.put("role", "publisher")
                            obj.put("displayName", session.displayName)
                        }
                        is AuthSession.StudentSession -> {
                            obj.put("role", "student")
                            obj.put("studentId", session.studentId)
                            obj.put("batchId", session.batchId)
                            obj.put("className", session.className)
                            obj.put("displayName", session.displayName)
                        }
                    }
                    prefs[sessionKey] = obj.toString()
                }
            }
        } catch (_: Exception) {
            // Ignore DataStore errors
        }
    }

    suspend fun loadLastNotifReadAtMs(uid: String = ""): Long {
        val key = if (uid.isBlank()) {
            lastNotifReadKey
        } else {
            longPreferencesKey("thynk_academy_last_notif_read_ms_${uid}")
        }
        return try {
            val prefs = context.authDataStore.data.first()
            prefs[key] ?: prefs[lastNotifReadKey] ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    suspend fun saveLastNotifReadAtMs(timestampMs: Long, uid: String = "") {
        val key = if (uid.isBlank()) {
            lastNotifReadKey
        } else {
            longPreferencesKey("thynk_academy_last_notif_read_ms_${uid}")
        }
        try {
            context.authDataStore.edit { prefs ->
                prefs[key] = timestampMs
                if (uid.isBlank()) prefs[lastNotifReadKey] = timestampMs
            }
        } catch (_: Exception) {
            // Ignore
        }
    }

    suspend fun loadClearedNotifBeforeMs(uid: String = ""): Long {
        val key = longPreferencesKey("thynk_academy_cleared_notif_ms_${uid.ifBlank { "default" }}")
        return try {
            context.authDataStore.data.first()[key] ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    suspend fun saveClearedNotifBeforeMs(timestampMs: Long, uid: String = "") {
        val key = longPreferencesKey("thynk_academy_cleared_notif_ms_${uid.ifBlank { "default" }}")
        try {
            context.authDataStore.edit { prefs ->
                prefs[key] = timestampMs
            }
        } catch (_: Exception) {
            // Ignore
        }
    }

    private fun serializeAcademicData(data: AcademicDataState): JSONObject {
        val root = JSONObject()
        root.put("version", data.version)

        root.put("batches", JSONArray().apply {
            data.batches.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("name", b.name)
                    put("className", b.className)
                    put("batchCode", b.batchCode)
                    put("subjects", JSONArray(b.subjects))
                })
            }
        })

        root.put("students", JSONArray().apply {
            data.students.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("batchId", s.batchId)
                    put("password", s.password)
                    put("parentName", s.parentName)
                    put("phone", s.phone)
                    put("schoolName", s.schoolName)
                    put("joinedDate", s.joinedDate)
                    put("motherName", s.motherName)
                    put("motherPhone", s.motherPhone)
                    put("fatherName", s.fatherName)
                    put("fatherPhone", s.fatherPhone)
                })
            }
        })

        root.put("staff", JSONArray().apply {
            data.staff.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("roleTitle", m.roleTitle)
                    put("department", m.department)
                })
            }
        })

        root.put("studentAttendance", JSONArray().apply {
            data.studentAttendance.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("studentId", r.studentId)
                    put("batchId", r.batchId)
                    put("date", r.date)
                    put("status", r.status.label)
                })
            }
        })

        root.put("staffAttendance", JSONArray().apply {
            data.staffAttendance.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("staffId", r.staffId)
                    put("date", r.date)
                    put("status", r.status.label)
                    put("remarks", r.remarks)
                })
            }
        })

        root.put("weeklyScores", JSONArray().apply {
            data.weeklyScores.forEach { sc ->
                put(JSONObject().apply {
                    put("id", sc.id)
                    put("studentId", sc.studentId)
                    put("batchId", sc.batchId)
                    put("subject", sc.subject)
                    put("month", sc.month)
                    put("week", sc.week)
                    put("testTitle", sc.testTitle)
                    put("maxMarks", sc.maxMarks)
                    if (sc.marksScored != null) put("marksScored", sc.marksScored) else put("marksScored", JSONObject.NULL)
                    put("isAbsent", sc.isAbsent)
                    put("updatedAt", sc.updatedAt)
                })
            }
        })

        root.put("materials", JSONArray().apply {
            data.materials.forEach { mat ->
                put(JSONObject().apply {
                    put("id", mat.id)
                    put("title", mat.title)
                    put("className", mat.className)
                    put("subject", mat.subject)
                    put("week", mat.week)
                    put("fileType", mat.fileType.label)
                    put("uploadDate", mat.uploadDate)
                    put("summary", mat.summary)
                    put("contentBody", mat.contentBody)
                    mat.externalLink?.let { put("externalLink", it) }
                    mat.attachmentName?.let { put("attachmentName", it) }
                    mat.attachmentUri?.let { put("attachmentUri", it) }
                    put("month", mat.resolvedMonthKey)
                    mat.attachmentBase64?.let { put("attachmentBase64", it) }
                    put("uploadedBy", mat.uploadedBy)
                })
            }
        })

        root.put("registrations", JSONArray().apply {
            data.registrations.forEach { reg ->
                put(JSONObject().apply {
                    put("id", reg.id)
                    put("fullName", reg.fullName)
                    put("parentName", reg.parentName)
                    put("phone", reg.phone)
                    put("currentGrade", reg.currentGrade)
                    put("targetBatchId", reg.targetBatchId)
                    put("subjectsInterested", JSONArray(reg.subjectsInterested))
                    put("expectedJoiningDate", reg.expectedJoiningDate)
                    put("status", reg.status.label)
                    put("remarks", reg.remarks)
                    reg.enrolledStudentId?.let { put("enrolledStudentId", it) }
                    put("createdAt", reg.createdAt)
                    put("schoolName", reg.schoolName)
                    put("fatherPhone", reg.fatherPhone)
                    put("motherPhone", reg.motherPhone)
                    put("pendingInstallmentOption", reg.pendingInstallmentOption)
                    put("installmentPaidType", reg.installmentPaidType)
                    put("paymentEntryState", reg.paymentEntryState)
                    put("amountPaid", reg.amountPaid)
                    put("amountToBePaid", reg.amountToBePaid)
                    put("remainingAmount", reg.remainingAmount)
                    put("modeOfPayment", reg.modeOfPayment)
                })
            }
        })

        root.put("notifications", JSONArray().apply {
            data.notifications.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("type", n.type.label)
                    put("scopeKey", n.scopeKey)
                    put("title", n.title)
                    put("message", n.message)
                    put("targetBatchId", n.targetBatchId)
                    put("targetClassName", n.targetClassName)
                    put("targetStudentId", n.targetStudentId)
                    put("createdAtMs", n.createdAtMs)
                    put("createdDateLabel", n.createdDateLabel)
                    put("createdBy", n.createdBy)
                })
            }
        })

        return root
    }

    private fun parseAcademicData(root: JSONObject): AcademicDataState? {
        val version = root.optInt("version", 0)
        val batchesArr = root.optJSONArray("batches") ?: return null
        val studentsArr = root.optJSONArray("students") ?: return null
        val staffArr = root.optJSONArray("staff") ?: return null
        val stuAttArr = root.optJSONArray("studentAttendance") ?: return null
        val staffAttArr = root.optJSONArray("staffAttendance") ?: return null
        val scoresArr = root.optJSONArray("weeklyScores") ?: return null
        val materialsArr = root.optJSONArray("materials") ?: return null
        val regArr = root.optJSONArray("registrations") ?: return null

        val batches = buildList {
            for (i in 0 until batchesArr.length()) {
                val o = batchesArr.getJSONObject(i)
                val subsArr = o.optJSONArray("subjects")
                val subs = buildList {
                    if (subsArr != null) {
                        for (j in 0 until subsArr.length()) add(subsArr.getString(j))
                    }
                }
                add(
                    Batch(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        className = o.getString("className"),
                        batchCode = o.getString("batchCode"),
                        subjects = subs
                    )
                )
            }
        }

        val students = buildList {
            for (i in 0 until studentsArr.length()) {
                val o = studentsArr.getJSONObject(i)
                val phone = o.getString("phone")
                val fatherPhone = o.optString("fatherPhone", "")
                val motherPhone = o.optString("motherPhone", "")
                val rawPwd = o.optString("password", "").trim()
                val pwd = if (rawPwd.isNotBlank()) {
                    rawPwd
                } else {
                    com.example.domain.AcademicCalculations.generateStudentPassword(
                        phone.ifBlank { fatherPhone.ifBlank { motherPhone } }
                    )
                }
                add(
                    Student(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        batchId = o.getString("batchId"),
                        password = pwd,
                        parentName = o.getString("parentName"),
                        phone = phone,
                        schoolName = o.optString("schoolName", ""),
                        joinedDate = o.getString("joinedDate"),
                        motherName = o.optString("motherName", ""),
                        motherPhone = motherPhone,
                        fatherName = o.optString("fatherName", ""),
                        fatherPhone = fatherPhone
                    )
                )
            }
        }

        val staff = buildList {
            for (i in 0 until staffArr.length()) {
                val o = staffArr.getJSONObject(i)
                add(
                    StaffMember(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        roleTitle = o.getString("roleTitle"),
                        department = o.getString("department")
                    )
                )
            }
        }

        val studentAttendance = buildList {
            for (i in 0 until stuAttArr.length()) {
                val o = stuAttArr.getJSONObject(i)
                val status = StudentAttendanceStatus.fromLabel(o.getString("status"))
                    ?: StudentAttendanceStatus.PRESENT
                add(
                    StudentAttendanceRecord(
                        id = o.getString("id"),
                        studentId = o.getString("studentId"),
                        batchId = o.getString("batchId"),
                        date = o.getString("date"),
                        status = status
                    )
                )
            }
        }

        val staffAttendance = buildList {
            for (i in 0 until staffAttArr.length()) {
                val o = staffAttArr.getJSONObject(i)
                val status = StaffAttendanceStatus.fromLabel(o.getString("status"))
                    ?: StaffAttendanceStatus.PRESENT
                add(
                    StaffAttendanceRecord(
                        id = o.getString("id"),
                        staffId = o.getString("staffId"),
                        date = o.getString("date"),
                        status = status,
                        remarks = o.optString("remarks", "")
                    )
                )
            }
        }

        val weeklyScores = buildList {
            for (i in 0 until scoresArr.length()) {
                val o = scoresArr.getJSONObject(i)
                val isAbsent = o.optBoolean("isAbsent", false)
                val marks = if (o.isNull("marksScored")) null else o.optDouble("marksScored", 0.0)
                add(
                    WeeklyTestScore(
                        id = o.getString("id"),
                        studentId = o.getString("studentId"),
                        batchId = o.getString("batchId"),
                        subject = o.getString("subject"),
                        month = o.getString("month"),
                        week = o.getInt("week"),
                        testTitle = o.getString("testTitle"),
                        maxMarks = o.getDouble("maxMarks"),
                        marksScored = marks,
                        isAbsent = isAbsent,
                        updatedAt = o.getString("updatedAt")
                    )
                )
            }
        }

        val materials = buildList {
            for (i in 0 until materialsArr.length()) {
                val o = materialsArr.getJSONObject(i)
                add(
                    StudyMaterial(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        className = o.getString("className"),
                        subject = o.getString("subject"),
                        week = o.getInt("week"),
                        fileType = MaterialFileType.fromLabel(o.optString("fileType", "PDF")),
                        uploadDate = o.getString("uploadDate"),
                        summary = o.getString("summary"),
                        contentBody = o.getString("contentBody"),
                        externalLink = o.optString("externalLink", "").ifBlank { null },
                        attachmentName = o.optString("attachmentName", "").ifBlank { null },
                        attachmentUri = o.optString("attachmentUri", "").ifBlank { null },
                        uploadedBy = o.getString("uploadedBy"),
                        month = o.optString("month", ""),
                        attachmentBase64 = o.optString("attachmentBase64", "").ifBlank { null }
                    )
                )
            }
        }

        val registrations = buildList {
            for (i in 0 until regArr.length()) {
                val o = regArr.getJSONObject(i)
                val subsArr = o.optJSONArray("subjectsInterested")
                val subs = buildList {
                    if (subsArr != null) {
                        for (j in 0 until subsArr.length()) add(subsArr.getString(j))
                    }
                }
                add(
                    RegistrationInquiry(
                        id = o.getString("id"),
                        fullName = o.getString("fullName"),
                        parentName = o.getString("parentName"),
                        phone = o.getString("phone"),
                        currentGrade = o.getString("currentGrade"),
                        targetBatchId = o.getString("targetBatchId"),
                        subjectsInterested = subs,
                        expectedJoiningDate = o.getString("expectedJoiningDate"),
                        status = InquiryStatus.fromLabel(o.optString("status", "New Inquiry")),
                        remarks = o.optString("remarks", ""),
                        enrolledStudentId = o.optString("enrolledStudentId", "").ifBlank { null },
                        createdAt = o.getString("createdAt"),
                        schoolName = o.optString("schoolName", ""),
                        fatherPhone = o.optString("fatherPhone", ""),
                        motherPhone = o.optString("motherPhone", ""),
                        pendingInstallmentOption = o.optString("pendingInstallmentOption", ""),
                        installmentPaidType = o.optString("installmentPaidType", ""),
                        paymentEntryState = o.optString("paymentEntryState", ""),
                        amountPaid = o.optString("amountPaid", ""),
                        amountToBePaid = o.optString("amountToBePaid", ""),
                        remainingAmount = o.optString("remainingAmount", ""),
                        modeOfPayment = o.optString("modeOfPayment", "")
                    )
                )
            }
        }

        val notifArr = root.optJSONArray("notifications")
        val notifications = buildList {
            if (notifArr != null) {
                for (i in 0 until notifArr.length()) {
                    val o = notifArr.getJSONObject(i)
                    add(
                        AcademyNotification(
                            id = o.getString("id"),
                            type = NotificationType.fromLabel(o.optString("type", "New Notes")),
                            scopeKey = o.getString("scopeKey"),
                            title = o.getString("title"),
                            message = o.getString("message"),
                            targetBatchId = o.optString("targetBatchId", ""),
                            targetClassName = o.optString("targetClassName", ""),
                            targetStudentId = o.optString("targetStudentId", ""),
                            createdAtMs = o.optLong("createdAtMs", 0L),
                            createdDateLabel = o.optString("createdDateLabel", ""),
                            createdBy = o.optString("createdBy", "Admin")
                        )
                    )
                }
            }
        }

        return AcademicDataState(
            version = version,
            batches = batches,
            students = students,
            staff = staff,
            studentAttendance = studentAttendance,
            staffAttendance = staffAttendance,
            weeklyScores = weeklyScores,
            materials = materials,
            registrations = registrations,
            notifications = notifications
        )
    }
}
