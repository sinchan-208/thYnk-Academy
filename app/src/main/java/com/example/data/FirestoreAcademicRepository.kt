package com.example.data

import android.content.Context
import com.example.R
import com.example.config.InstituteConfig
import com.example.domain.AcademicCalculations
import com.example.model.AcademicDataState
import com.example.model.AcademyNotification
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
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.random.Random

data class DisambiguationCandidate(
    val studentDocId: String,
    val displayName: String
)

sealed class ParentClaimResult {
    data class Success(val student: Student, val className: String) : ParentClaimResult()
    data class MultipleMatches(val candidates: List<DisambiguationCandidate>) : ParentClaimResult()
    data class InvalidCredentials(val message: String) : ParentClaimResult()
    data class Error(val message: String) : ParentClaimResult()
}

data class CloudParentBundle(
    val student: Student,
    val batches: List<Batch>,
    val scores: List<WeeklyTestScore>,
    val attendance: List<StudentAttendanceRecord>,
    val materials: List<StudyMaterial>,
    val notifications: List<AcademyNotification> = emptyList()
)

data class LegacyMigrationResult(
    val movedCount: Int = 0,
    val deletedCount: Int = 0,
    val remainingLegacyCount: Int = 0
)

class FirestoreAcademicRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth
    private val academyId = InstituteConfig.DEFAULT_ACADEMY_ID
    private val academyDoc: DocumentReference get() = db.collection("academies").document(academyId)

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Google Sign-In is required before accessing cloud data.")
    }

    private fun safeDocId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return cleaned.take(115).ifBlank { "doc_${System.currentTimeMillis()}" }
    }

    suspend fun ensureUserDocument(
        activeRole: String = "",
        linkedAcademyId: String? = null,
        linkedStudentDocId: String? = null,
        linkedClassName: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val email = auth.currentUser?.email ?: ""
        val path = "users/$uid"
        return try {
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists() || snap.getTimestamp("createdAt") == null) {
                if (snap.exists()) {
                    ref.delete().await()
                }
                val payload = hashMapOf<String, Any>(
                    "userId" to uid,
                    "email" to email,
                    "activeRole" to activeRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!linkedAcademyId.isNullOrBlank()) payload["linkedAcademyId"] = linkedAcademyId
                if (!linkedStudentDocId.isNullOrBlank()) payload["linkedStudentDocId"] = linkedStudentDocId
                if (!linkedClassName.isNullOrBlank()) payload["linkedClassName"] = linkedClassName
                ref.set(payload).await()
            } else {
                val updates = hashMapOf<String, Any>(
                    "userId" to uid,
                    "email" to email,
                    "activeRole" to activeRole.ifBlank { snap.getString("activeRole") ?: "" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!linkedAcademyId.isNullOrBlank()) updates["linkedAcademyId"] = linkedAcademyId
                if (!linkedStudentDocId.isNullOrBlank()) updates["linkedStudentDocId"] = linkedStudentDocId
                if (!linkedClassName.isNullOrBlank()) updates["linkedClassName"] = linkedClassName
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun <T> withTransientRetry(
        maxAttempts: Int = 3,
        block: suspend () -> T
    ): T {
        var attempt = 0
        var delayMs = 65L
        while (true) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                val transient = e.code == FirebaseFirestoreException.Code.ABORTED ||
                    e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
                    e.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
                attempt++
                if (!transient || attempt >= maxAttempts) throw e
                delay(delayMs + Random.nextLong(15L, 55L))
                delayMs *= 2
            }
        }
    }

    private fun prepareUserWriteInBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        uid: String,
        email: String,
        userSnap: DocumentSnapshot?,
        activeRole: String,
        linkedAcademyId: String? = null,
        linkedStudentDocId: String? = null,
        linkedClassName: String? = null
    ) {
        val ref = db.collection("users").document(uid)
        val hasValidCreatedAt = userSnap != null && userSnap.exists() && userSnap.getTimestamp("createdAt") != null
        if (!hasValidCreatedAt) {
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "email" to email,
                "activeRole" to activeRole,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!linkedAcademyId.isNullOrBlank()) payload["linkedAcademyId"] = linkedAcademyId
            if (!linkedStudentDocId.isNullOrBlank()) payload["linkedStudentDocId"] = linkedStudentDocId
            if (!linkedClassName.isNullOrBlank()) payload["linkedClassName"] = linkedClassName
            batch.set(ref, payload)
        } else {
            val updates = hashMapOf<String, Any>(
                "userId" to uid,
                "email" to email,
                "activeRole" to activeRole.ifBlank { userSnap?.getString("activeRole") ?: "" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!linkedAcademyId.isNullOrBlank()) updates["linkedAcademyId"] = linkedAcademyId
            if (!linkedStudentDocId.isNullOrBlank()) updates["linkedStudentDocId"] = linkedStudentDocId
            if (!linkedClassName.isNullOrBlank()) updates["linkedClassName"] = linkedClassName
            batch.update(ref, updates)
        }
    }

    private suspend fun deleteUserDocIfMissingCreatedAt(uid: String, userSnap: DocumentSnapshot?): DocumentSnapshot? {
        if (userSnap != null && userSnap.exists() && userSnap.getTimestamp("createdAt") == null) {
            withTransientRetry {
                db.collection("users").document(uid).delete().await()
            }
            return null
        }
        return userSnap
    }

    /**
     * Zero-contention sharded Teacher/Admin claim: writes ONLY to per-UID teachers/{uid} + users/{uid}
     * in a single atomic batch so 10,000+ simultaneous Google logins scale with zero document hotspots.
     */
    suspend fun claimTeacherRoleFast(password: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val email = auth.currentUser?.email ?: ""
        val proofHash = AcademicCalculations.sha256Hex(password.trim())

        return try {
            val rawUserSnap = withTransientRetry {
                db.collection("users").document(uid).get().await()
            }
            val userSnap = deleteUserDocIfMissingCreatedAt(uid, rawUserSnap)

            // 1. Atomic single-batch claim on sharded teachers/{uid} + users/{uid} (ZERO shared-doc contention)
            withTransientRetry {
                val claimBatch = db.batch()
                claimBatch.set(
                    academyDoc.collection("teachers").document(uid),
                    hashMapOf(
                        "uid" to uid,
                        "email" to email,
                        "teacherClaimProof" to proofHash,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                prepareUserWriteInBatch(
                    batch = claimBatch,
                    uid = uid,
                    email = email,
                    userSnap = userSnap,
                    activeRole = "teacher",
                    linkedAcademyId = academyId
                )
                claimBatch.commit().await()
            }

            // 2. Verify academy root & private/config in parallel; write ONLY if missing or stale
            val (academySnap, privateSnap) = coroutineScope {
                val aDef = async {
                    try {
                        academyDoc.get().await()
                    } catch (_: Exception) {
                        null
                    }
                }
                val pDef = async {
                    try {
                        academyDoc.collection("private").document("config").get().await()
                    } catch (_: Exception) {
                        null
                    }
                }
                aDef.await() to pDef.await()
            }

            if (academySnap == null || !academySnap.exists()) {
                try {
                    val initBatch = db.batch()
                    initBatch.set(
                        academyDoc,
                        hashMapOf(
                            "academyId" to academyId,
                            "name" to InstituteConfig.INSTITUTE_NAME,
                            "ownerUid" to uid,
                            "teacherUids" to listOf(uid),
                            "teacherClaimProof" to proofHash,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    initBatch.set(
                        academyDoc.collection("private").document("config"),
                        hashMapOf(
                            "teacherCodeHash" to proofHash,
                            "seedSchemaVersion" to InstituteConfig.DATA_SCHEMA_VERSION.toLong(),
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    initBatch.commit().await()
                } catch (_: FirebaseFirestoreException) {
                    // Another concurrent admin initialized the workspace simultaneously; safe to proceed
                }
            } else {
                if (academySnap.getString("name") != InstituteConfig.INSTITUTE_NAME) {
                    try {
                        academyDoc.update(
                            mapOf(
                                "name" to InstituteConfig.INSTITUTE_NAME,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (_: Exception) {
                    }
                }
                val savedHash = privateSnap?.getString("teacherCodeHash") ?: ""
                if (privateSnap == null || !privateSnap.exists() || savedHash != proofHash) {
                    try {
                        academyDoc.collection("private").document("config").set(
                            hashMapOf(
                                "teacherCodeHash" to proofHash,
                                "seedSchemaVersion" to (privateSnap?.getLong("seedSchemaVersion")
                                    ?: InstituteConfig.DATA_SCHEMA_VERSION.toLong()),
                                "updatedBy" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (_: Exception) {
                    }
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "academies/$academyId/teachers/$uid")
            Result.failure(e)
        }
    }

    /**
     * Runs after opening the Teacher dashboard: seeds empty cloud workspace or migrates
     * older credential schemas to DATA_SCHEMA_VERSION so parent logins never use stale hashes.
     */
    suspend fun ensureTeacherDataSeededAndMigrated(
        password: String,
        localFallbackState: AcademicDataState
    ): Result<Boolean> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val proofHash = AcademicCalculations.sha256Hex(password.trim())

        return try {
            val (firstStudentSnap, privateSnap) = coroutineScope {
                val stDef = async {
                    withTransientRetry { academyDoc.collection("students").limit(1).get().await() }
                }
                val privDef = async {
                    withTransientRetry { academyDoc.collection("private").document("config").get().await() }
                }
                stDef.await() to privDef.await()
            }
            if (firstStudentSnap.isEmpty) {
                syncFullState(localFallbackState).getOrThrow()
                academyDoc.collection("private").document("config").set(
                    hashMapOf(
                        "teacherCodeHash" to proofHash,
                        "seedSchemaVersion" to InstituteConfig.DATA_SCHEMA_VERSION.toLong(),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            } else {
                val currentVersion = (privateSnap.getLong("seedSchemaVersion") ?: 5L).toInt()
                val hasAnyLegacy = hasLegacyPrefixDocsInCloud()
                if (currentVersion >= InstituteConfig.DATA_SCHEMA_VERSION && !hasAnyLegacy) {
                    return Result.success(false)
                }
                val migration = migrateLegacyPrefixesNonDestructively(uid)
                if (currentVersion < InstituteConfig.DATA_SCHEMA_VERSION) {
                    val refreshedStudentDocs = withTransientRetry { academyDoc.collection("students").get().await().documents }
                    migrateToCurrentSchemaIfNeeded(
                        uid = uid,
                        proofHash = proofHash,
                        studentDocs = refreshedStudentDocs,
                        localFallbackState = localFallbackState
                    )
                }
                Result.success(migration.movedCount > 0 || migration.deletedCount > 0 || currentVersion < InstituteConfig.DATA_SCHEMA_VERSION)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "academies/$academyId")
            Result.failure(e)
        }
    }

    suspend fun claimTeacherAccessAndSeedIfEmpty(
        password: String,
        localFallbackState: AcademicDataState
    ): Result<Boolean> {
        val roleRes = claimTeacherRoleFast(password)
        if (roleRes.isFailure) return Result.failure(roleRes.exceptionOrNull() ?: Exception("Claim failed"))
        return ensureTeacherDataSeededAndMigrated(password, localFallbackState)
    }

    private suspend fun hasLegacyPrefixDocsInCloud(): Boolean {
        val (studentDocs, secretDocs, scoreDocs, attDocs, regDocs, notifDocs, grantDocs) = fetchAllMigrationDocs()
        return studentDocs.any { d ->
            AcademicCalculations.isLegacyStudentId(d.id) ||
                AcademicCalculations.isLegacyStudentId(d.getString("id") ?: "")
        } || secretDocs.any { d ->
            AcademicCalculations.isLegacyStudentId(d.id) ||
                AcademicCalculations.isLegacyStudentId(d.getString("studentDocId") ?: "")
        } || scoreDocs.any { d ->
            AcademicCalculations.isLegacyStudentId(d.getString("studentId") ?: "") ||
                AcademicCalculations.isLegacyStudentId(d.getString("studentDocId") ?: "") ||
                AcademicCalculations.containsLegacyStudentPrefix(d.id)
        } || attDocs.any { d ->
            AcademicCalculations.isLegacyStudentId(d.getString("studentId") ?: "") ||
                AcademicCalculations.isLegacyStudentId(d.getString("studentDocId") ?: "") ||
                AcademicCalculations.containsLegacyStudentPrefix(d.id)
        } || regDocs.any { d ->
            AcademicCalculations.isLegacyStudentId(d.getString("enrolledStudentId") ?: "")
        } || notifDocs.any { d ->
            val targetId = d.getString("targetStudentId") ?: ""
            val scopeKey = d.getString("scopeKey") ?: ""
            AcademicCalculations.isLegacyStudentId(targetId) ||
                AcademicCalculations.migrateLegacyScopeKey(scopeKey) != scopeKey ||
                AcademicCalculations.containsLegacyStudentPrefix(d.id) ||
                AcademicCalculations.containsLegacyStudentPrefix(d.getString("id") ?: "")
        } || grantDocs.any { d ->
            AcademicCalculations.isLegacyStudentId(d.getString("studentDocId") ?: "")
        }
    }

    private suspend fun fetchAllMigrationDocs(): Septuple<
        List<DocumentSnapshot>,
        List<DocumentSnapshot>,
        List<DocumentSnapshot>,
        List<DocumentSnapshot>,
        List<DocumentSnapshot>,
        List<DocumentSnapshot>,
        List<DocumentSnapshot>
        > = coroutineScope {
        val stDef = async { withTransientRetry { academyDoc.collection("students").get().await().documents } }
        val secDef = async {
            try {
                withTransientRetry { academyDoc.collection("student_secrets").get().await().documents }
            } catch (_: Exception) {
                emptyList()
            }
        }
        val scDef = async { withTransientRetry { academyDoc.collection("scores").get().await().documents } }
        val atDef = async { withTransientRetry { academyDoc.collection("student_attendance").get().await().documents } }
        val rgDef = async { withTransientRetry { academyDoc.collection("registrations").get().await().documents } }
        val ntDef = async { withTransientRetry { academyDoc.collection("notifications").get().await().documents } }
        val grDef = async {
            try {
                withTransientRetry { academyDoc.collection("parent_grants").get().await().documents }
            } catch (_: Exception) {
                emptyList()
            }
        }
        Septuple(
            stDef.await(),
            secDef.await(),
            scDef.await(),
            atDef.await(),
            rgDef.await(),
            ntDef.await(),
            grDef.await()
        )
    }

    suspend fun migrateLegacyPrefixesAndDeleteOld(uid: String? = null): Result<LegacyMigrationResult> {
        val path = "academies/$academyId"
        return try {
            val result = migrateLegacyPrefixesNonDestructively(uid)
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCurrentTeacherState(): Result<AcademicDataState> {
        val path = "academies/$academyId"
        return try {
            requireUserId()
            val (studentDocs, secretDocs, scoreDocs, attDocs, regDocs, notifDocs, _) = fetchAllMigrationDocs()
            val (batchDocs, staffDocs, staffAttDocs, materialDocs) = coroutineScope {
                val bDef = async { withTransientRetry { academyDoc.collection("batches").get().await().documents } }
                val sfDef = async { withTransientRetry { academyDoc.collection("staff").get().await().documents } }
                val sfaDef = async { withTransientRetry { academyDoc.collection("staff_attendance").get().await().documents } }
                val mDef = async { withTransientRetry { academyDoc.collection("materials").get().await().documents } }
                Quad(bDef.await(), sfDef.await(), sfaDef.await(), mDef.await())
            }
            val secretsById = secretDocs.associateBy { it.id }
            val state = AcademicDataState(
                version = InstituteConfig.DATA_SCHEMA_VERSION,
                batches = batchDocs.mapNotNull(::snapToBatch).sortedBy { it.name },
                students = studentDocs.mapNotNull { doc ->
                    snapToStudent(doc, secretsById[doc.id]?.getString("password"))
                }.sortedBy { it.name },
                staff = staffDocs.mapNotNull(::snapToStaff).sortedBy { it.id },
                weeklyScores = scoreDocs.mapNotNull(::snapToScore),
                studentAttendance = attDocs.mapNotNull(::snapToStudentAttendance),
                staffAttendance = staffAttDocs.mapNotNull(::snapToStaffAttendance),
                materials = materialDocs.mapNotNull(::snapToMaterial)
                    .filterNot { it.id in InstituteConfig.LEGACY_DEMO_MATERIAL_IDS }
                    .sortedByDescending { it.uploadDate },
                registrations = regDocs.mapNotNull(::snapToRegistration).sortedByDescending { it.createdAt },
                notifications = notifDocs.mapNotNull(::snapToNotification).sortedByDescending { it.createdAtMs }
            )
            Result.success(state)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    /**
     * Losslessly moves every student profile, password secret, parentUids list, credential_index,
     * test score, attendance log, registration link, and notification stored under `26CBSE<name>`
     * or `26ICSE<name>` into `26XCBSE<name>` / `26XICSE<name>`. Writes all target docs FIRST and
     * only deletes old legacy docs (plus verified-existing old credential_index entries & stale
     * legacy parent_grants) AFTER all target writes succeed.
     */
    suspend fun migrateLegacyPrefixesNonDestructively(uid: String? = null): LegacyMigrationResult {
        val actorUid = uid?.takeIf { it.isNotBlank() } ?: requireUserId()

        val (studentDocs, secretDocs, scoreDocs, attDocs, regDocs, notifDocs, grantDocs) = fetchAllMigrationDocs()
        val batchDocs = withTransientRetry { academyDoc.collection("batches").get().await().documents }

        val secretsById = secretDocs.associateBy { it.id }
        val studentsByDocId = studentDocs.associateBy { it.id }
        val batchClassById = batchDocs.mapNotNull(::snapToBatch).associate { it.id to it.className }
        val writeOps = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
        val indexOverwriteOps = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
        val deleteRefs = mutableListOf<DocumentReference>()
        val candidateLegacyIndexHashes = linkedSetOf<String>()
        val finalStudents = mutableListOf<Student>()
        var movedRecords = 0

        // 1. Migrate legacy student docs + secrets + merge parentUids
        val legacyStudentDocs = studentDocs.filter { doc ->
            val idField = doc.getString("id") ?: doc.id
            AcademicCalculations.isLegacyStudentId(doc.id) || AcademicCalculations.isLegacyStudentId(idField)
        }
        val legacyOldDocIds = legacyStudentDocs.map { it.id }.toSet()
        val handledSecretDocIds = mutableSetOf<String>()
        val handledTargetDocIds = mutableSetOf<String>()

        for (oldDoc in legacyStudentDocs) {
            val oldRawId = oldDoc.getString("id") ?: oldDoc.id
            val newId = AcademicCalculations.migrateLegacyStudentId(oldRawId)
            val newDocId = safeDocId(newId)
            if (newDocId == oldDoc.id && newId == oldRawId) continue

            val oldSecretSnap = secretsById[oldDoc.id]
            if (oldSecretSnap != null) handledSecretDocIds.add(oldDoc.id)
            val existingNewDoc = studentsByDocId[newDocId]
            val existingNewSecret = secretsById[newDocId]

            val oldStudent = snapToStudent(oldDoc, oldSecretSnap?.getString("password")) ?: continue
            val newStudentExisting = existingNewDoc?.let { snapToStudent(it, existingNewSecret?.getString("password")) }

            val resolvedPassword = run {
                val oldPwd = oldSecretSnap?.getString("password")?.trim()?.takeIf { it.length in 4..32 }
                val newPwd = existingNewSecret?.getString("password")?.trim()?.takeIf { it.length in 4..32 }
                when {
                    oldPwd != null && !oldPwd.equals(InstituteConfig.DEFAULT_PARENT_PASSWORD, ignoreCase = true) -> oldPwd
                    newPwd != null && !newPwd.equals(InstituteConfig.DEFAULT_PARENT_PASSWORD, ignoreCase = true) -> newPwd
                    oldPwd != null -> oldPwd
                    newPwd != null -> newPwd
                    else -> oldStudent.password.trim().take(32).ifBlank { InstituteConfig.DEFAULT_PARENT_PASSWORD }
                }
            }

            // Preserve custom/non-blank fields from old legacy student first so no real data is lost
            val mergedStudent = if (newStudentExisting != null) {
                newStudentExisting.copy(
                    id = newId,
                    name = oldStudent.name.ifBlank { newStudentExisting.name }.take(140).ifBlank { newId },
                    batchId = oldStudent.batchId.ifBlank { newStudentExisting.batchId }.take(120),
                    password = resolvedPassword,
                    parentName = oldStudent.parentName.ifBlank { newStudentExisting.parentName }.take(140),
                    phone = oldStudent.phone.ifBlank { newStudentExisting.phone }.take(40),
                    schoolName = oldStudent.schoolName.ifBlank { newStudentExisting.schoolName }.take(160),
                    joinedDate = oldStudent.joinedDate.ifBlank { newStudentExisting.joinedDate }.take(32),
                    motherName = oldStudent.motherName.ifBlank { newStudentExisting.motherName }.take(140),
                    motherPhone = oldStudent.motherPhone.ifBlank { newStudentExisting.motherPhone }.take(40),
                    fatherName = oldStudent.fatherName.ifBlank { newStudentExisting.fatherName }.take(140),
                    fatherPhone = oldStudent.fatherPhone.ifBlank { newStudentExisting.fatherPhone }.take(40)
                )
            } else {
                oldStudent.copy(
                    id = newId,
                    name = oldStudent.name.take(140).ifBlank { newId },
                    batchId = oldStudent.batchId.take(120),
                    password = resolvedPassword,
                    parentName = oldStudent.parentName.take(140),
                    phone = oldStudent.phone.take(40),
                    schoolName = oldStudent.schoolName.take(160),
                    joinedDate = oldStudent.joinedDate.take(32),
                    motherName = oldStudent.motherName.take(140),
                    motherPhone = oldStudent.motherPhone.take(40),
                    fatherName = oldStudent.fatherName.take(140),
                    fatherPhone = oldStudent.fatherPhone.take(40)
                )
            }

            val oldParents = (oldDoc.get("parentUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val newParents = (existingNewDoc?.get("parentUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val mergedParents = (oldParents + newParents).distinct().take(30)
            val newHash = AcademicCalculations.credentialHash(mergedStudent.id, mergedStudent.password)

            writeOps.add(
                academyDoc.collection("students").document(newDocId) to
                    studentPayload(mergedStudent, actorUid, mergedParents, newHash)
            )
            writeOps.add(
                academyDoc.collection("student_secrets").document(newDocId) to
                    secretPayload(newDocId, newHash, mergedStudent.password, actorUid)
            )
            handledTargetDocIds.add(newDocId)
            finalStudents.add(mergedStudent)

            // Queue candidate old credential_index hashes to verify & delete safely
            listOfNotNull(
                oldSecretSnap?.getString("credentialHash"),
                oldDoc.getString("claimHash"),
                AcademicCalculations.credentialHash(oldRawId, oldStudent.password),
                AcademicCalculations.credentialHash(oldDoc.id, oldStudent.password)
            ).filter { it.isNotBlank() && it != newHash }.forEach {
                candidateLegacyIndexHashes.add(it)
            }
            deleteRefs.add(academyDoc.collection("students").document(oldDoc.id))
            if (oldSecretSnap != null) {
                deleteRefs.add(academyDoc.collection("student_secrets").document(oldDoc.id))
            }
            movedRecords++
        }

        // 1b. Handle orphaned legacy student_secrets docs whose student doc was already moved or removed
        for (secDoc in secretDocs) {
            if (secDoc.id in handledSecretDocIds) continue
            val rawStudentDocId = secDoc.getString("studentDocId") ?: secDoc.id
            if (!AcademicCalculations.isLegacyStudentId(secDoc.id) && !AcademicCalculations.isLegacyStudentId(rawStudentDocId)) {
                continue
            }
            val newId = AcademicCalculations.migrateLegacyStudentId(rawStudentDocId)
            val newDocId = safeDocId(newId)
            val existingNewSecret = secretsById[newDocId]
            val oldPwd = secDoc.getString("password")?.trim()?.takeIf { it.length in 4..32 }
            val existingNewPwd = existingNewSecret?.getString("password")?.trim()?.takeIf { it.length in 4..32 }

            if (existingNewSecret == null || (oldPwd != null && !oldPwd.equals(InstituteConfig.DEFAULT_PARENT_PASSWORD, ignoreCase = true) && (existingNewPwd == null || existingNewPwd.equals(InstituteConfig.DEFAULT_PARENT_PASSWORD, ignoreCase = true)))) {
                val chosenPwd = oldPwd ?: existingNewPwd ?: InstituteConfig.DEFAULT_PARENT_PASSWORD
                val newHash = AcademicCalculations.credentialHash(newId, chosenPwd)
                writeOps.add(
                    academyDoc.collection("student_secrets").document(newDocId) to
                        secretPayload(newDocId, newHash, chosenPwd, actorUid)
                )
            }
            secDoc.getString("credentialHash")?.takeIf { it.isNotBlank() }?.let { candidateLegacyIndexHashes.add(it) }
            if (newDocId != secDoc.id) {
                deleteRefs.add(academyDoc.collection("student_secrets").document(secDoc.id))
            }
            movedRecords++
        }

        // Include non-legacy students so batch+firstName credential_index disambiguation stays intact
        studentDocs.forEach { doc ->
            if (doc.id !in legacyOldDocIds && doc.id !in handledTargetDocIds) {
                snapToStudent(doc, secretsById[doc.id]?.getString("password"))?.let { finalStudents.add(it) }
            }
        }
        if (legacyStudentDocs.isNotEmpty()) {
            appendCredentialIndexOps(indexOverwriteOps, finalStudents, batchClassById, actorUid)
        }

        // 2. Migrate legacy scores without losing any marks (sanitize against firestore.rules constraints)
        val scoresById = scoreDocs.associateBy { it.id }
        for (scDoc in scoreDocs) {
            val oldStId = scDoc.getString("studentId") ?: ""
            val oldStDocId = scDoc.getString("studentDocId") ?: oldStId
            val needsMove = AcademicCalculations.isLegacyStudentId(oldStId) ||
                AcademicCalculations.isLegacyStudentId(oldStDocId) ||
                AcademicCalculations.containsLegacyStudentPrefix(scDoc.id)
            if (!needsMove) continue

            val parsed = snapToScore(scDoc) ?: continue
            val sourceOldId = oldStId.ifBlank { oldStDocId }
            val newStudentId = AcademicCalculations.migrateLegacyStudentId(parsed.studentId.ifBlank { sourceOldId })
            val newStudentDocId = safeDocId(newStudentId)
            val newScoreId = AcademicCalculations.migrateLegacyRecordId(parsed.id, sourceOldId, newStudentId)
                .take(140)
            val newScoreDocId = safeDocId(
                AcademicCalculations.migrateLegacyRecordId(scDoc.id, oldStDocId, newStudentDocId)
            )
            val safeMax = parsed.maxMarks.takeIf { it.isFinite() && it > 0.0 && it <= 1000.0 } ?: 20.0
            val safeWeek = parsed.week.coerceIn(1, 12)
            val safeMarks = if (parsed.isAbsent) {
                null
            } else {
                parsed.marksScored?.takeIf { it.isFinite() }?.coerceIn(0.0, safeMax)
            }
            val migratedScore = parsed.copy(
                id = newScoreId,
                studentId = newStudentId,
                batchId = parsed.batchId.take(120),
                subject = parsed.subject.take(60),
                month = parsed.month.take(40),
                week = safeWeek,
                testTitle = parsed.testTitle.ifBlank { "Week $safeWeek Test" }.take(200),
                maxMarks = safeMax,
                marksScored = safeMarks,
                updatedAt = parsed.updatedAt.ifBlank { "2026-12-01T00:00:00Z" }.take(64)
            )

            val existingTargetSnap = if (newScoreDocId != scDoc.id) scoresById[newScoreDocId] else null
            val existingTarget = existingTargetSnap?.let(::snapToScore)
            val oldSyncedMs = scDoc.getTimestamp("syncedAt")?.toDate()?.time ?: 0L
            val targetSyncedMs = existingTargetSnap?.getTimestamp("syncedAt")?.toDate()?.time ?: 0L

            val shouldWriteTarget = existingTarget == null ||
                migratedScore.updatedAt > existingTarget.updatedAt ||
                (migratedScore.updatedAt == existingTarget.updatedAt && oldSyncedMs >= targetSyncedMs) ||
                (!migratedScore.isAbsent && existingTarget.isAbsent) ||
                (migratedScore.marksScored != null && existingTarget.marksScored == null)

            if (shouldWriteTarget) {
                writeOps.add(
                    academyDoc.collection("scores").document(newScoreDocId) to
                        scorePayload(migratedScore, newStudentDocId, actorUid)
                )
            }
            if (newScoreDocId != scDoc.id) {
                deleteRefs.add(academyDoc.collection("scores").document(scDoc.id))
            }
            movedRecords++
        }

        // 3. Migrate legacy student attendance logs (compare syncedAt so newer real status wins)
        val attById = attDocs.associateBy { it.id }
        for (attDoc in attDocs) {
            val oldStId = attDoc.getString("studentId") ?: ""
            val oldStDocId = attDoc.getString("studentDocId") ?: oldStId
            val needsMove = AcademicCalculations.isLegacyStudentId(oldStId) ||
                AcademicCalculations.isLegacyStudentId(oldStDocId) ||
                AcademicCalculations.containsLegacyStudentPrefix(attDoc.id)
            if (!needsMove) continue

            val parsed = snapToStudentAttendance(attDoc) ?: continue
            val sourceOldId = oldStId.ifBlank { oldStDocId }
            val newStudentId = AcademicCalculations.migrateLegacyStudentId(parsed.studentId.ifBlank { sourceOldId })
            val newStudentDocId = safeDocId(newStudentId)
            val newAttId = AcademicCalculations.migrateLegacyRecordId(parsed.id, sourceOldId, newStudentId)
                .take(160)
            val newAttDocId = safeDocId(
                AcademicCalculations.migrateLegacyRecordId(attDoc.id, oldStDocId, newStudentDocId)
            )
            val migratedRec = parsed.copy(
                id = newAttId,
                studentId = newStudentId,
                batchId = parsed.batchId.take(120),
                date = parsed.date.take(32)
            )

            val existingTargetSnap = if (newAttDocId != attDoc.id) attById[newAttDocId] else null
            val oldSyncedMs = attDoc.getTimestamp("syncedAt")?.toDate()?.time ?: 0L
            val targetSyncedMs = existingTargetSnap?.getTimestamp("syncedAt")?.toDate()?.time ?: 0L
            if (existingTargetSnap == null || oldSyncedMs >= targetSyncedMs) {
                writeOps.add(
                    academyDoc.collection("student_attendance").document(newAttDocId) to
                        studentAttendancePayload(migratedRec, newStudentDocId, actorUid)
                )
            }
            if (newAttDocId != attDoc.id) {
                deleteRefs.add(academyDoc.collection("student_attendance").document(attDoc.id))
            }
            movedRecords++
        }

        // 4. Update registrations pointing to legacy enrolledStudentId
        for (regDoc in regDocs) {
            val enrolled = regDoc.getString("enrolledStudentId") ?: continue
            if (!AcademicCalculations.isLegacyStudentId(enrolled)) continue
            val parsed = snapToRegistration(regDoc) ?: continue
            val updated = parsed.copy(enrolledStudentId = AcademicCalculations.migrateLegacyStudentId(enrolled))
            writeOps.add(
                academyDoc.collection("registrations").document(regDoc.id) to
                    registrationPayload(updated, actorUid)
            )
            movedRecords++
        }

        // 5. Update notifications targeting legacy student IDs / scopeKeys / doc IDs
        for (nDoc in notifDocs) {
            val targetId = nDoc.getString("targetStudentId") ?: ""
            val scopeKey = nDoc.getString("scopeKey") ?: ""
            val idField = nDoc.getString("id") ?: nDoc.id
            val newTarget = if (targetId.isNotBlank()) AcademicCalculations.migrateLegacyStudentId(targetId) else targetId
            val newScope = AcademicCalculations.migrateLegacyScopeKey(scopeKey)
            val newId = AcademicCalculations.migrateLegacyRecordId(idField, targetId, newTarget).take(140)
            val newNotifDocId = safeDocId(AcademicCalculations.migrateLegacyRecordId(nDoc.id, targetId, newTarget))
            if (newTarget == targetId && newScope == scopeKey && newId == idField && newNotifDocId == nDoc.id) continue
            val parsed = snapToNotification(nDoc) ?: continue
            val updated = parsed.copy(id = newId, targetStudentId = newTarget, scopeKey = newScope)
            writeOps.add(
                academyDoc.collection("notifications").document(newNotifDocId) to
                    notificationPayload(updated, actorUid)
            )
            if (newNotifDocId != nDoc.id) {
                deleteRefs.add(academyDoc.collection("notifications").document(nDoc.id))
            }
            movedRecords++
        }

        // 6. Remove stale parent_grants still pointing at legacy 26CBSE*/26ICSE* studentDocIds
        for (grDoc in grantDocs) {
            val grStudentDocId = grDoc.getString("studentDocId") ?: continue
            if (AcademicCalculations.isLegacyStudentId(grStudentDocId)) {
                deleteRefs.add(academyDoc.collection("parent_grants").document(grDoc.id))
            }
        }

        // Commit ALL target writes FIRST; if any write fails, abort without deleting old data!
        if (writeOps.isNotEmpty()) {
            commitWriteOps(writeOps)
        }
        if (indexOverwriteOps.isNotEmpty()) {
            commitOverwriteOps(indexOverwriteOps)
        }

        // Verify candidate credential_index docs actually exist & belong to this academy before deleting
        // (avoids PERMISSION_DENIED on resource.data.academyId when a hash doc is absent)
        val validNewHashes = finalStudents
            .map { AcademicCalculations.credentialHash(it.id, it.password) }
            .toSet()
        for (oldHash in candidateLegacyIndexHashes) {
            if (oldHash in validNewHashes) continue
            try {
                val idxRef = db.collection("credential_index").document(oldHash)
                val idxSnap = idxRef.get().await()
                if (idxSnap.exists() && idxSnap.getString("academyId") == academyId) {
                    val idxStudentDocId = idxSnap.getString("studentDocId") ?: ""
                    if (idxStudentDocId.isBlank() || AcademicCalculations.isLegacyStudentId(idxStudentDocId)) {
                        deleteRefs.add(idxRef)
                    }
                }
            } catch (_: Exception) {
                // Skip unreadable index entry rather than aborting legacy doc deletion
            }
        }

        // Delete ALL old 26CBSE* / 26ICSE* documents ONLY after all writes succeeded
        var deletedCount = 0
        val distinctDeletes = deleteRefs.distinctBy { it.path }
        for (chunk in distinctDeletes.chunked(380)) {
            try {
                val batch = db.batch()
                for (ref in chunk) {
                    batch.delete(ref)
                }
                batch.commit().await()
                deletedCount += chunk.size
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Fallback to per-doc delete so one missing/restricted doc never leaves the rest alive
                for (ref in chunk) {
                    try {
                        ref.delete().await()
                        deletedCount++
                    } catch (_: Exception) {
                        // Tracked via remainingLegacyCount below
                    }
                }
            }
        }

        val remainingLegacy = if (movedRecords > 0 || deletedCount > 0) {
            try {
                countRemainingLegacyDocs()
            } catch (_: Exception) {
                0
            }
        } else {
            0
        }

        return LegacyMigrationResult(
            movedCount = movedRecords,
            deletedCount = deletedCount,
            remainingLegacyCount = remainingLegacy
        )
    }

    private suspend fun countRemainingLegacyDocs(): Int {
        val (studentDocs, secretDocs, scoreDocs, attDocs, regDocs, notifDocs, grantDocs) = fetchAllMigrationDocs()
        var count = 0
        count += studentDocs.count { AcademicCalculations.isLegacyStudentId(it.id) || AcademicCalculations.isLegacyStudentId(it.getString("id") ?: "") }
        count += secretDocs.count { AcademicCalculations.isLegacyStudentId(it.id) || AcademicCalculations.isLegacyStudentId(it.getString("studentDocId") ?: "") }
        count += scoreDocs.count {
            AcademicCalculations.isLegacyStudentId(it.getString("studentId") ?: "") ||
                AcademicCalculations.isLegacyStudentId(it.getString("studentDocId") ?: "") ||
                AcademicCalculations.containsLegacyStudentPrefix(it.id)
        }
        count += attDocs.count {
            AcademicCalculations.isLegacyStudentId(it.getString("studentId") ?: "") ||
                AcademicCalculations.isLegacyStudentId(it.getString("studentDocId") ?: "") ||
                AcademicCalculations.containsLegacyStudentPrefix(it.id)
        }
        count += regDocs.count { AcademicCalculations.isLegacyStudentId(it.getString("enrolledStudentId") ?: "") }
        count += notifDocs.count {
            val targetId = it.getString("targetStudentId") ?: ""
            val scopeKey = it.getString("scopeKey") ?: ""
            AcademicCalculations.isLegacyStudentId(targetId) ||
                AcademicCalculations.migrateLegacyScopeKey(scopeKey) != scopeKey ||
                AcademicCalculations.containsLegacyStudentPrefix(it.id)
        }
        count += grantDocs.count { AcademicCalculations.isLegacyStudentId(it.getString("studentDocId") ?: "") }
        return count
    }

    private suspend fun migrateToCurrentSchemaIfNeeded(
        uid: String,
        proofHash: String,
        studentDocs: List<DocumentSnapshot>,
        localFallbackState: AcademicDataState
    ) {
        val privateRef = academyDoc.collection("private").document("config")
        val privateSnap = privateRef.get().await()
        val currentVersion = (privateSnap.getLong("seedSchemaVersion") ?: 5L).toInt()
        if (currentVersion >= InstituteConfig.DATA_SCHEMA_VERSION) return

        val deleteRefs = mutableListOf<DocumentReference>()
        var hasDottedLegacyDocs = false

        for (doc in studentDocs) {
            if (doc.id.contains(".")) {
                hasDottedLegacyDocs = true
                deleteRefs.add(academyDoc.collection("students").document(doc.id))
                deleteRefs.add(academyDoc.collection("student_secrets").document(doc.id))
            }
        }

        for (legacyMatId in InstituteConfig.LEGACY_DEMO_MATERIAL_IDS) {
            deleteRefs.add(academyDoc.collection("materials").document(legacyMatId))
        }

        if (hasDottedLegacyDocs) {
            val scoreDocs = academyDoc.collection("scores").get().await().documents
            for (sc in scoreDocs) {
                val stDocId = sc.getString("studentDocId") ?: ""
                if (stDocId.contains(".") || sc.id.contains(".")) {
                    deleteRefs.add(academyDoc.collection("scores").document(sc.id))
                }
            }
            val attDocs = academyDoc.collection("student_attendance").get().await().documents
            for (att in attDocs) {
                val stDocId = att.getString("studentDocId") ?: ""
                if (stDocId.contains(".") || att.id.contains(".")) {
                    deleteRefs.add(academyDoc.collection("student_attendance").document(att.id))
                }
            }
        }

        for (chunk in deleteRefs.chunked(380)) {
            val batch = db.batch()
            for (ref in chunk) {
                batch.delete(ref)
            }
            batch.commit().await()
        }

        if (hasDottedLegacyDocs) {
            syncFullState(localFallbackState).getOrThrow()
        } else {
            val remoteBatches = academyDoc.collection("batches").get().await().documents.mapNotNull(::snapToBatch)
            val classById = (localFallbackState.batches + remoteBatches).associate { it.id to it.className }
            val legacyPlaceholderPhone = Regex("^\\+91 98450 10\\d{3}$")
            val existingSecrets = try {
                academyDoc.collection("student_secrets").get().await().documents.associate { it.id to it }
            } catch (_: Exception) {
                emptyMap()
            }
            val writeOps = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            val refreshedStudents = mutableListOf<Student>()

            for (doc in studentDocs) {
                val existing = snapToStudent(doc) ?: continue
                val docId = doc.id
                val existingSecretSnap = existingSecrets[docId]
                val savedSecretPwd = existingSecretSnap?.getString("password")?.trim()?.takeIf { it.isNotBlank() }
                val existingClaimHash = doc.getString("claimHash") ?: ""
                val isLegacyPlaceholder = existing.phone.isBlank() || legacyPlaceholderPhone.matches(existing.phone.trim())

                val cleanedPhone = if (legacyPlaceholderPhone.matches(existing.phone.trim())) "" else existing.phone
                val targetPwd = when {
                    savedSecretPwd == null -> AcademicCalculations.generateStudentPassword(
                        cleanedPhone.ifBlank { existing.fatherPhone.ifBlank { existing.motherPhone } }
                    )
                    savedSecretPwd.equals("THYNK66872", ignoreCase = true) && isLegacyPlaceholder ->
                        InstituteConfig.DEFAULT_PARENT_PASSWORD
                    else -> savedSecretPwd
                }
                val updatedStudent = existing.copy(
                    phone = cleanedPhone,
                    password = targetPwd
                )
                refreshedStudents.add(updatedStudent)

                val newHash = AcademicCalculations.credentialHash(existing.id, targetPwd)
                val needsStudentRefresh = existingClaimHash != newHash ||
                    existingSecretSnap?.getString("credentialHash") != newHash ||
                    isLegacyPlaceholder

                if (needsStudentRefresh) {
                    val existingParents = (doc.get("parentUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    writeOps.add(
                        academyDoc.collection("students").document(docId) to
                            studentPayload(updatedStudent, uid, existingParents, newHash)
                    )
                    writeOps.add(
                        academyDoc.collection("student_secrets").document(docId) to
                            secretPayload(docId, newHash, updatedStudent.password, uid)
                    )
                }
            }
            // Always ensure v10 batch+firstName credential_index pointers exist for all students
            appendCredentialIndexOps(writeOps, refreshedStudents, classById, uid)
            if (writeOps.isNotEmpty()) {
                commitWriteOps(writeOps)
            }
        }

        privateRef.set(
            hashMapOf(
                "teacherCodeHash" to proofHash,
                "seedSchemaVersion" to InstituteConfig.DATA_SCHEMA_VERSION.toLong(),
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /**
     * Verifies Parent Batch + First Name + Password against zero-PII credential_index/{grantHash}
     * and writes ONLY to sharded parent_grants/{uid} + users/{uid} in a single atomic batch,
     * eliminating student-doc hotspots and scaling cleanly to 10,000+ simultaneous logins.
     */
    suspend fun resolveAndClaimParentStudent(
        batchId: String,
        firstName: String,
        password: String,
        selectedStudentDocIdOverride: String? = null,
        fallbackStudentIdHint: String? = null
    ): ParentClaimResult {
        val currentUser = auth.currentUser
        val uid = currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return ParentClaimResult.Error("Please sign in with Google first.")
        val email = currentUser.email ?: ""
        val cleanBatch = batchId.trim()
        val cleanName = firstName.trim()
        val cleanPwd = password.trim().uppercase(Locale.ROOT)
        val primaryHash = if (cleanBatch.isNotBlank() && cleanBatch != "ALL") {
            AcademicCalculations.batchFirstNameCredentialHash(cleanBatch, cleanName, cleanPwd)
        } else {
            AcademicCalculations.credentialHash(cleanName, cleanPwd)
        }
        val indexPath = "credential_index/$primaryHash"

        return try {
            val (primarySnap, userSnap) = coroutineScope {
                val idxDef = async {
                    withTransientRetry { db.collection("credential_index").document(primaryHash).get().await() }
                }
                val usrDef = async {
                    withTransientRetry { db.collection("users").document(uid).get().await() }
                }
                idxDef.await() to usrDef.await()
            }

            var indexSnap = primarySnap
            if (!indexSnap.exists() && !fallbackStudentIdHint.isNullOrBlank()) {
                val hintHash = AcademicCalculations.credentialHash(fallbackStudentIdHint, cleanPwd)
                val hintSnap = withTransientRetry { db.collection("credential_index").document(hintHash).get().await() }
                if (hintSnap.exists()) {
                    indexSnap = hintSnap
                }
            }
            if (!indexSnap.exists()) {
                return ParentClaimResult.InvalidCredentials(
                    "Invalid batch, student first name, or password. Verify credentials with Admin."
                )
            }

            val candidateDocIds = (indexSnap.get("candidateDocIds") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.filter { it.isNotBlank() }
                ?: emptyList()
            val candidateNames = (indexSnap.get("candidateNames") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.filter { it.isNotBlank() }
                ?: emptyList()

            if (candidateDocIds.size > 1 && selectedStudentDocIdOverride.isNullOrBlank()) {
                val choices = candidateDocIds.mapIndexed { idx, docId ->
                    DisambiguationCandidate(
                        studentDocId = docId,
                        displayName = candidateNames.getOrNull(idx) ?: docId
                    )
                }
                return ParentClaimResult.MultipleMatches(choices)
            }

            val targetAcademyId = indexSnap.getString("academyId") ?: academyId
            val primaryDocId = indexSnap.getString("studentDocId")
                ?: return ParentClaimResult.Error("Student record reference is incomplete.")
            val studentDocId = selectedStudentDocIdOverride
                ?.takeIf { candidateDocIds.isEmpty() || candidateDocIds.contains(it) || it == primaryDocId }
                ?: primaryDocId
            val resolvedBatchId = indexSnap.getString("batchId")?.takeIf { it.isNotBlank() } ?: cleanBatch
            val className = indexSnap.getString("className") ?: "Class 10 CBSE"
            val secretClaimHash = AcademicCalculations.credentialHash(studentDocId, cleanPwd)

            val targetAcademyRef = db.collection("academies").document(targetAcademyId)
            val grantRef = targetAcademyRef.collection("parent_grants").document(uid)
            val stuRef = targetAcademyRef.collection("students").document(studentDocId)

            val cleanUserSnap = deleteUserDocIfMissingCreatedAt(uid, userSnap)

            withTransientRetry {
                val claimBatch = db.batch()
                claimBatch.set(
                    grantRef,
                    hashMapOf(
                        "uid" to uid,
                        "studentDocId" to studentDocId,
                        "batchId" to resolvedBatchId,
                        "className" to className,
                        "claimHash" to secretClaimHash,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                prepareUserWriteInBatch(
                    batch = claimBatch,
                    uid = uid,
                    email = email,
                    userSnap = cleanUserSnap,
                    activeRole = "parent",
                    linkedAcademyId = targetAcademyId,
                    linkedStudentDocId = studentDocId,
                    linkedClassName = className
                )
                claimBatch.commit().await()
            }

            val stuSnap = withTransientRetry { stuRef.get().await() }
            val student = snapToStudent(stuSnap, overridePassword = cleanPwd)
                ?: return ParentClaimResult.Error("Unable to load student profile after verification.")
            ParentClaimResult.Success(student = student, className = className)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, indexPath)
            ParentClaimResult.Error(friendlyFirestoreMessage(e))
        }
    }

    // ==================== TEACHER REAL-TIME OBSERVER ====================

    fun observeTeacherData(): Flow<AcademicDataState> = flow {
        val uid = requireUserId()
        val batchesFlow = academyDoc.collection("batches")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToBatch) }
        val studentsRawFlow = academyDoc.collection("students")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents }
        val secretsFlow = academyDoc.collection("student_secrets")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val pwd = doc.getString("password")?.takeIf { it.isNotBlank() }
                    if (pwd != null) doc.id to pwd else null
                }.toMap()
            }
        val studentsFlow = combine(studentsRawFlow, secretsFlow) { docs, secretsMap ->
            docs.mapNotNull { doc -> snapToStudent(doc, secretsMap[doc.id]) }
        }
        val staffFlow = academyDoc.collection("staff")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToStaff) }
        val scoresFlow = academyDoc.collection("scores")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToScore) }
        val stuAttFlow = academyDoc.collection("student_attendance")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToStudentAttendance) }
        val staffAttFlow = academyDoc.collection("staff_attendance")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToStaffAttendance) }
        val materialsFlow = academyDoc.collection("materials")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToMaterial) }
        val registrationsFlow = academyDoc.collection("registrations")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToRegistration) }
        val notificationsFlow = academyDoc.collection("notifications")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToNotification) }

        val firstHalf = combine(batchesFlow, studentsFlow, staffFlow, scoresFlow) { b, st, sf, sc ->
            Quad(b, st, sf, sc)
        }
        val secondHalf = combine(stuAttFlow, staffAttFlow, materialsFlow, registrationsFlow, notificationsFlow) { sa, sfa, m, r, n ->
            Penta(sa, sfa, m, r, n)
        }

        emitAll(
            combine(firstHalf, secondHalf) { q1, q2 ->
                AcademicDataState(
                    version = InstituteConfig.DATA_SCHEMA_VERSION,
                    batches = q1.first.sortedBy { it.name },
                    students = q1.second.sortedBy { it.name },
                    staff = q1.third.sortedBy { it.id },
                    weeklyScores = q1.fourth,
                    studentAttendance = q2.first,
                    staffAttendance = q2.second,
                    materials = q2.third
                        .filterNot { it.id in InstituteConfig.LEGACY_DEMO_MATERIAL_IDS }
                        .sortedByDescending { it.uploadDate },
                    registrations = q2.fourth.sortedByDescending { it.createdAt },
                    notifications = q2.fifth.sortedByDescending { it.createdAtMs }
                )
            }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "academies/$academyId")
                    }
                    throw error
                }
        )
    }

    // ==================== PARENT SCOPED REAL-TIME OBSERVER ====================

    fun observeParentData(studentDocId: String, className: String): Flow<CloudParentBundle?> = flow {
        val uid = requireUserId()
        require(studentDocId.isNotBlank()) { "Parent observation requires a student document ID." }

        val studentFlow = academyDoc.collection("students")
            .document(studentDocId)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                if (snap.exists()) snapToStudent(snap) else null
            }
        val batchesFlow = academyDoc.collection("batches")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToBatch) }
        val scoresFlow = academyDoc.collection("scores")
            .whereEqualTo("studentDocId", studentDocId)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToScore) }
        val attFlow = academyDoc.collection("student_attendance")
            .whereEqualTo("studentDocId", studentDocId)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToStudentAttendance) }
        val materialsFlow = academyDoc.collection("materials")
            .whereEqualTo("className", className)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToMaterial) }
        val studentNotifFlow = academyDoc.collection("notifications")
            .whereEqualTo("scopeKey", "student:$studentDocId")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToNotification) }
        val classNotifFlow = academyDoc.collection("notifications")
            .whereEqualTo("scopeKey", "class:$className")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.documents.mapNotNull(::snapToNotification) }

        val notificationsFlow = combine(studentNotifFlow, classNotifFlow) { stNotifs, clsNotifs ->
            (stNotifs + clsNotifs)
                .filter { n ->
                    when (n.type) {
                        NotificationType.ATTENDANCE,
                        NotificationType.MARKS -> n.scopeKey == "student:$studentDocId"
                        NotificationType.NOTES -> n.scopeKey == "class:$className"
                    }
                }
                .distinctBy { it.id }
                .sortedByDescending { it.createdAtMs }
        }

        val coreFlow = combine(studentFlow, batchesFlow, scoresFlow, attFlow, materialsFlow) { st, b, sc, att, mat ->
            if (st == null) null else CloudParentBundle(st, b.sortedBy { it.name }, sc, att, mat.sortedByDescending { it.uploadDate })
        }

        emitAll(
            combine(coreFlow, notificationsFlow) { bundle, notifs ->
                bundle?.copy(notifications = notifs)
            }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "academies/$academyId/students/$studentDocId")
                    }
                    throw error
                }
        )
    }

    // ==================== CHUNKED BATCHED CLOUD WRITES ====================

    private suspend fun commitWriteOps(ops: List<Pair<DocumentReference, Map<String, Any>>>) {
        for (chunk in ops.chunked(380)) {
            val batch = db.batch()
            for ((ref, data) in chunk) {
                batch.set(ref, data, SetOptions.merge())
            }
            batch.commit().await()
        }
    }

    private suspend fun commitOverwriteOps(ops: List<Pair<DocumentReference, Map<String, Any>>>) {
        for (chunk in ops.chunked(380)) {
            val batch = db.batch()
            for ((ref, data) in chunk) {
                batch.set(ref, data)
            }
            batch.commit().await()
        }
    }

    private fun appendCredentialIndexOps(
        ops: MutableList<Pair<DocumentReference, Map<String, Any>>>,
        students: List<Student>,
        batchClassById: Map<String, String>,
        uid: String
    ) {
        students.forEach { st ->
            val docId = safeDocId(st.id)
            val cls = batchClassById[st.batchId] ?: "Class 10 CBSE"
            val idHash = AcademicCalculations.credentialHash(st.id, st.password)
            ops.add(db.collection("credential_index").document(idHash) to indexPayload(docId, st.batchId, cls, uid))
        }

        val byBatchNamePwd = students.groupBy { st ->
            AcademicCalculations.batchFirstNameCredentialHash(st.batchId, st.name, st.password)
        }
        byBatchNamePwd.forEach { (batchHash, group) ->
            val primary = group.first()
            val primaryDocId = safeDocId(primary.id)
            val cls = batchClassById[primary.batchId] ?: "Class 10 CBSE"
            val candidateDocIds = if (group.size > 1) group.map { safeDocId(it.id) }.take(10) else null
            val candidateNames = if (group.size > 1) group.map { it.name }.take(10) else null
            ops.add(
                db.collection("credential_index").document(batchHash) to
                    indexPayload(
                        studentDocId = primaryDocId,
                        batchId = primary.batchId,
                        className = cls,
                        uid = uid,
                        candidateDocIds = candidateDocIds,
                        candidateNames = candidateNames
                    )
            )
        }
    }

    suspend fun syncFullState(state: AcademicDataState): Result<Unit> {
        val path = "academies/$academyId"
        return try {
            val uid = requireUserId()
            val ops = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            val existingParentUidsByStudent = fetchExistingParentUids()
            val batchClassById = state.batches.associate { it.id to it.className }

            state.batches.forEach { b ->
                ops.add(academyDoc.collection("batches").document(safeDocId(b.id)) to batchPayload(b, uid))
            }
            state.students.forEach { st ->
                val docId = safeDocId(st.id)
                val parents = existingParentUidsByStudent[docId] ?: emptyList()
                val hash = AcademicCalculations.credentialHash(st.id, st.password)
                ops.add(academyDoc.collection("students").document(docId) to studentPayload(st, uid, parents, hash))
                ops.add(academyDoc.collection("student_secrets").document(docId) to secretPayload(docId, hash, st.password, uid))
            }
            appendCredentialIndexOps(ops, state.students, batchClassById, uid)

            state.staff.forEach { m ->
                ops.add(academyDoc.collection("staff").document(safeDocId(m.id)) to staffPayload(m, uid))
            }
            state.materials.forEach { m ->
                ops.add(academyDoc.collection("materials").document(safeDocId(m.id)) to materialPayload(m, uid))
            }
            state.registrations.forEach { r ->
                ops.add(academyDoc.collection("registrations").document(safeDocId(r.id)) to registrationPayload(r, uid))
            }
            state.weeklyScores.forEach { sc ->
                ops.add(academyDoc.collection("scores").document(safeDocId(sc.id)) to scorePayload(sc, safeDocId(sc.studentId), uid))
            }
            state.studentAttendance.forEach { rec ->
                ops.add(academyDoc.collection("student_attendance").document(safeDocId(rec.id)) to studentAttendancePayload(rec, safeDocId(rec.studentId), uid))
            }
            state.staffAttendance.forEach { rec ->
                ops.add(academyDoc.collection("staff_attendance").document(safeDocId(rec.id)) to staffAttendancePayload(rec, uid))
            }
            state.notifications.forEach { n ->
                ops.add(academyDoc.collection("notifications").document(safeDocId(n.id)) to notificationPayload(n, uid))
            }

            commitWriteOps(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncImportedEntities(
        batches: List<Batch>,
        students: List<Student>,
        scores: List<WeeklyTestScore>,
        attendance: List<StudentAttendanceRecord>,
        allBatches: List<Batch>,
        allStudents: List<Student> = students
    ): Result<Unit> {
        val path = "academies/$academyId"
        return try {
            val uid = requireUserId()
            val ops = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            val existingParents = fetchExistingParentUids()
            val classById = (allBatches + batches).associate { it.id to it.className }

            batches.forEach { b ->
                ops.add(academyDoc.collection("batches").document(safeDocId(b.id)) to batchPayload(b, uid))
            }
            students.forEach { st ->
                val docId = safeDocId(st.id)
                val parents = existingParents[docId] ?: emptyList()
                val hash = AcademicCalculations.credentialHash(st.id, st.password)
                ops.add(academyDoc.collection("students").document(docId) to studentPayload(st, uid, parents, hash))
                ops.add(academyDoc.collection("student_secrets").document(docId) to secretPayload(docId, hash, st.password, uid))
            }
            appendCredentialIndexOps(ops, allStudents.ifEmpty { students }, classById, uid)
            scores.forEach { sc ->
                ops.add(academyDoc.collection("scores").document(safeDocId(sc.id)) to scorePayload(sc, safeDocId(sc.studentId), uid))
            }
            attendance.forEach { rec ->
                ops.add(academyDoc.collection("student_attendance").document(safeDocId(rec.id)) to studentAttendancePayload(rec, safeDocId(rec.studentId), uid))
            }

            commitWriteOps(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertStudent(student: Student, className: String, batchStudents: List<Student> = listOf(student)): Result<Unit> {
        return saveEditedStudent(
            originalStudentId = null,
            updatedStudent = student,
            className = className,
            batchStudents = batchStudents,
            updatedScoresForStudent = emptyList(),
            updatedAttendanceForStudent = emptyList(),
            updatedRegistrations = emptyList()
        )
    }

    suspend fun saveEditedStudent(
        originalStudentId: String?,
        updatedStudent: Student,
        className: String,
        batchStudents: List<Student>,
        updatedScoresForStudent: List<WeeklyTestScore>,
        updatedAttendanceForStudent: List<StudentAttendanceRecord>,
        updatedRegistrations: List<RegistrationInquiry>,
        oldStudentSnapshot: Student? = null,
        oldBatchClassName: String = className
    ): Result<Unit> {
        val newDocId = safeDocId(updatedStudent.id)
        val oldDocId = originalStudentId?.takeIf { it.isNotBlank() }?.let(::safeDocId) ?: newDocId
        val isRenamed = oldDocId != newDocId
        val path = "academies/$academyId/students/$newDocId"
        return try {
            val uid = requireUserId()
            val sourceDocId = if (isRenamed) oldDocId else newDocId
            val oldStudentSnap = try {
                academyDoc.collection("students").document(sourceDocId).get().await()
            } catch (_: Exception) {
                null
            }
            val oldSecretSnap = try {
                academyDoc.collection("student_secrets").document(sourceDocId).get().await()
            } catch (_: Exception) {
                null
            }
            val newDocExistingParents = if (isRenamed) {
                try {
                    (academyDoc.collection("students").document(newDocId).get().await()
                        .get("parentUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                } catch (_: Exception) {
                    emptyList()
                }
            } else {
                emptyList()
            }
            val oldParents = (oldStudentSnap?.get("parentUids") as? List<*>)
                ?.mapNotNull { it as? String }
                ?: emptyList()
            val mergedParents = (oldParents + newDocExistingParents).distinct()

            val oldHash = oldSecretSnap?.getString("credentialHash")
                ?: oldStudentSnap?.getString("claimHash")
                ?: ""
            val newHash = AcademicCalculations.credentialHash(updatedStudent.id, updatedStudent.password)

            val writeOps = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            writeOps.add(
                academyDoc.collection("students").document(newDocId) to
                    studentPayload(updatedStudent, uid, mergedParents, newHash)
            )
            writeOps.add(
                academyDoc.collection("student_secrets").document(newDocId) to
                    secretPayload(newDocId, newHash, updatedStudent.password, uid)
            )

            // Update both UserID hash and Batch+FirstName hash group cleanly
            val effectiveBatchStudents = batchStudents.ifEmpty { listOf(updatedStudent) }
            val classMap = mapOf(updatedStudent.batchId to className)
            appendCredentialIndexOps(writeOps, effectiveBatchStudents, classMap, uid)

            val deleteRefs = mutableListOf<DocumentReference>()
            if (oldHash.isNotBlank() && oldHash != newHash) {
                try {
                    val idxRef = db.collection("credential_index").document(oldHash)
                    if (idxRef.get().await().exists()) {
                        deleteRefs.add(idxRef)
                    }
                } catch (_: Exception) {
                }
            }
            if (oldStudentSnapshot != null) {
                val oldBatchNameHash = AcademicCalculations.batchFirstNameCredentialHash(
                    oldStudentSnapshot.batchId,
                    oldStudentSnapshot.name,
                    oldStudentSnapshot.password
                )
                val newBatchNameHash = AcademicCalculations.batchFirstNameCredentialHash(
                    updatedStudent.batchId,
                    updatedStudent.name,
                    updatedStudent.password
                )
                if (oldBatchNameHash != newBatchNameHash) {
                    val remainingSharingOld = batchStudents.filter {
                        AcademicCalculations.batchFirstNameCredentialHash(it.batchId, it.name, it.password) == oldBatchNameHash
                    }
                    if (remainingSharingOld.isEmpty()) {
                        try {
                            val idxRef = db.collection("credential_index").document(oldBatchNameHash)
                            if (idxRef.get().await().exists()) {
                                deleteRefs.add(idxRef)
                            }
                        } catch (_: Exception) {
                        }
                    } else {
                        appendCredentialIndexOps(
                            writeOps,
                            remainingSharingOld,
                            mapOf(oldStudentSnapshot.batchId to oldBatchClassName),
                            uid
                        )
                    }
                }
            }

            if (isRenamed) {
                updatedScoresForStudent.forEach { sc ->
                    writeOps.add(
                        academyDoc.collection("scores").document(safeDocId(sc.id)) to
                            scorePayload(sc, newDocId, uid)
                    )
                }
                updatedAttendanceForStudent.forEach { rec ->
                    writeOps.add(
                        academyDoc.collection("student_attendance").document(safeDocId(rec.id)) to
                            studentAttendancePayload(rec, newDocId, uid)
                    )
                }
                updatedRegistrations.forEach { reg ->
                    writeOps.add(
                        academyDoc.collection("registrations").document(safeDocId(reg.id)) to
                            registrationPayload(reg, uid)
                    )
                }

                if (oldStudentSnap?.exists() == true) {
                    deleteRefs.add(academyDoc.collection("students").document(oldDocId))
                }
                if (oldSecretSnap?.exists() == true) {
                    deleteRefs.add(academyDoc.collection("student_secrets").document(oldDocId))
                }
                try {
                    val oldScores = academyDoc.collection("scores")
                        .whereEqualTo("studentDocId", oldDocId)
                        .get().await().documents
                    oldScores.forEach { d ->
                        val newScoreDocId = updatedScoresForStudent
                            .firstOrNull { it.month == d.getString("month") && it.week == (d.getLong("week")?.toInt() ?: -1) }
                            ?.let { safeDocId(it.id) }
                        if (d.id != newScoreDocId) {
                            deleteRefs.add(academyDoc.collection("scores").document(d.id))
                        }
                    }
                } catch (_: Exception) {
                }
                try {
                    val oldAtt = academyDoc.collection("student_attendance")
                        .whereEqualTo("studentDocId", oldDocId)
                        .get().await().documents
                    oldAtt.forEach { d ->
                        deleteRefs.add(academyDoc.collection("student_attendance").document(d.id))
                    }
                } catch (_: Exception) {
                }
            }

            commitWriteOps(writeOps)
            for (chunk in deleteRefs.chunked(380)) {
                val batch = db.batch()
                for (ref in chunk) {
                    batch.delete(ref)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(
        student: Student,
        className: String,
        remainingBatchStudents: List<Student>
    ): Result<Unit> {
        val docId = safeDocId(student.id)
        val path = "academies/$academyId/students/$docId"
        return try {
            val uid = requireUserId()
            val deleteRefs = mutableListOf<DocumentReference>(
                academyDoc.collection("students").document(docId),
                academyDoc.collection("student_secrets").document(docId),
                db.collection("credential_index").document(AcademicCalculations.credentialHash(student.id, student.password))
            )

            val batchHash = AcademicCalculations.batchFirstNameCredentialHash(student.batchId, student.name, student.password)
            val sharingBatchHash = remainingBatchStudents.filter {
                AcademicCalculations.batchFirstNameCredentialHash(it.batchId, it.name, it.password) == batchHash
            }
            if (sharingBatchHash.isEmpty()) {
                deleteRefs.add(db.collection("credential_index").document(batchHash))
            } else {
                val writeOps = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                appendCredentialIndexOps(writeOps, sharingBatchHash, mapOf(student.batchId to className), uid)
                commitWriteOps(writeOps)
            }

            try {
                academyDoc.collection("scores").whereEqualTo("studentDocId", docId).get().await().documents.forEach { d ->
                    deleteRefs.add(academyDoc.collection("scores").document(d.id))
                }
            } catch (_: Exception) {
            }
            try {
                academyDoc.collection("student_attendance").whereEqualTo("studentDocId", docId).get().await().documents.forEach { d ->
                    deleteRefs.add(academyDoc.collection("student_attendance").document(d.id))
                }
            } catch (_: Exception) {
            }

            for (chunk in deleteRefs.chunked(380)) {
                val batch = db.batch()
                for (ref in chunk) {
                    batch.delete(ref)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertStaff(member: StaffMember): Result<Unit> {
        val docId = safeDocId(member.id)
        val path = "academies/$academyId/staff/$docId"
        return try {
            val uid = requireUserId()
            academyDoc.collection("staff").document(docId)
                .set(staffPayload(member, uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStaff(staffId: String): Result<Unit> {
        val docId = safeDocId(staffId)
        val path = "academies/$academyId/staff/$docId"
        return try {
            requireUserId()
            val deleteRefs = mutableListOf<DocumentReference>(
                academyDoc.collection("staff").document(docId)
            )
            try {
                academyDoc.collection("staff_attendance").whereEqualTo("staffId", staffId).get().await().documents.forEach { d ->
                    deleteRefs.add(academyDoc.collection("staff_attendance").document(d.id))
                }
            } catch (_: Exception) {
            }
            for (chunk in deleteRefs.chunked(380)) {
                val batch = db.batch()
                for (ref in chunk) batch.delete(ref)
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMaterial(material: StudyMaterial): Result<Unit> {
        val docId = safeDocId(material.id)
        val path = "academies/$academyId/materials/$docId"
        return try {
            val uid = requireUserId()
            academyDoc.collection("materials").document(docId)
                .set(materialPayload(material, uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveNotifications(notifications: List<AcademyNotification>): Result<Unit> {
        if (notifications.isEmpty()) return Result.success(Unit)
        val path = "academies/$academyId/notifications"
        return try {
            val uid = requireUserId()
            val ops = notifications.map { n ->
                academyDoc.collection("notifications").document(safeDocId(n.id)) to
                    notificationPayload(n, uid)
            }
            commitWriteOps(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotifications(notificationIds: List<String>): Result<Unit> {
        if (notificationIds.isEmpty()) return Result.success(Unit)
        val path = "academies/$academyId/notifications"
        return try {
            requireUserId()
            val refs = notificationIds.distinct().map { id ->
                academyDoc.collection("notifications").document(safeDocId(id))
            }
            for (chunk in refs.chunked(380)) {
                val batch = db.batch()
                for (ref in chunk) {
                    batch.delete(ref)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStudentAttendanceRecords(records: List<StudentAttendanceRecord>): Result<Unit> {
        val path = "academies/$academyId/student_attendance"
        return try {
            val uid = requireUserId()
            val ops = records.map { rec ->
                academyDoc.collection("student_attendance").document(safeDocId(rec.id)) to
                    studentAttendancePayload(rec, safeDocId(rec.studentId), uid)
            }
            commitWriteOps(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStaffAttendanceRecords(records: List<StaffAttendanceRecord>): Result<Unit> {
        val path = "academies/$academyId/staff_attendance"
        return try {
            val uid = requireUserId()
            val ops = records.map { rec ->
                academyDoc.collection("staff_attendance").document(safeDocId(rec.id)) to
                    staffAttendancePayload(rec, uid)
            }
            commitWriteOps(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveWeeklyScoreRecords(scores: List<WeeklyTestScore>): Result<Unit> {
        val path = "academies/$academyId/scores"
        return try {
            val uid = requireUserId()
            val ops = scores.map { sc ->
                academyDoc.collection("scores").document(safeDocId(sc.id)) to
                    scorePayload(sc, safeDocId(sc.studentId), uid)
            }
            commitWriteOps(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveRegistration(inquiry: RegistrationInquiry): Result<Unit> {
        val docId = safeDocId(inquiry.id)
        val path = "academies/$academyId/registrations/$docId"
        return try {
            val uid = requireUserId()
            academyDoc.collection("registrations").document(docId)
                .set(registrationPayload(inquiry, uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRegistration(inquiryId: String): Result<Unit> {
        val docId = safeDocId(inquiryId)
        val path = "academies/$academyId/registrations/$docId"
        return try {
            requireUserId()
            academyDoc.collection("registrations").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun fetchExistingParentUids(): Map<String, List<String>> {
        return try {
            val snap = academyDoc.collection("students").get().await()
            snap.documents.associate { doc ->
                val parents = (doc.get("parentUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                doc.id to parents
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    // ==================== PAYLOAD BUILDERS (1:1 WITH firestore.rules) ====================

    private fun batchPayload(b: Batch, uid: String): Map<String, Any> = hashMapOf(
        "id" to b.id,
        "name" to b.name,
        "className" to b.className,
        "batchCode" to b.batchCode,
        "subjects" to b.subjects,
        "teacherUid" to uid,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun studentPayload(
        st: Student,
        uid: String,
        parentUids: List<String>,
        claimHash: String
    ): Map<String, Any> = hashMapOf(
        "id" to st.id,
        "name" to st.name,
        "batchId" to st.batchId,
        "parentName" to st.parentName,
        "phone" to st.phone,
        "motherName" to st.motherName,
        "motherPhone" to st.motherPhone,
        "fatherName" to st.fatherName,
        "fatherPhone" to st.fatherPhone,
        "schoolName" to st.schoolName,
        "joinedDate" to st.joinedDate,
        "teacherUid" to uid,
        "parentUids" to parentUids,
        "claimHash" to claimHash,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun secretPayload(
        studentDocId: String,
        credentialHash: String,
        password: String,
        uid: String
    ): Map<String, Any> = hashMapOf(
        "studentDocId" to studentDocId,
        "credentialHash" to credentialHash,
        "password" to password,
        "teacherUid" to uid,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun indexPayload(
        studentDocId: String,
        batchId: String,
        className: String,
        uid: String,
        candidateDocIds: List<String>? = null,
        candidateNames: List<String>? = null
    ): Map<String, Any> {
        val map = hashMapOf<String, Any>(
            "academyId" to academyId,
            "studentDocId" to studentDocId,
            "batchId" to batchId,
            "className" to className,
            "teacherUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!candidateDocIds.isNullOrEmpty()) map["candidateDocIds"] = candidateDocIds
        if (!candidateNames.isNullOrEmpty()) map["candidateNames"] = candidateNames
        return map
    }

    private fun scorePayload(sc: WeeklyTestScore, studentDocId: String, uid: String): Map<String, Any> {
        val map = hashMapOf<String, Any>(
            "id" to sc.id,
            "studentId" to sc.studentId,
            "studentDocId" to studentDocId,
            "batchId" to sc.batchId,
            "subject" to sc.subject,
            "month" to sc.month,
            "week" to sc.week,
            "testTitle" to sc.testTitle,
            "maxMarks" to sc.maxMarks,
            "isAbsent" to sc.isAbsent,
            "updatedAt" to sc.updatedAt.ifBlank { "2026-12-01T00:00:00Z" },
            "teacherUid" to uid,
            "syncedAt" to FieldValue.serverTimestamp()
        )
        sc.marksScored?.let { map["marksScored"] = it }
        return map
    }

    private fun studentAttendancePayload(
        rec: StudentAttendanceRecord,
        studentDocId: String,
        uid: String
    ): Map<String, Any> = hashMapOf(
        "id" to rec.id,
        "studentId" to rec.studentId,
        "studentDocId" to studentDocId,
        "batchId" to rec.batchId,
        "date" to rec.date,
        "statusLabel" to rec.status.label,
        "teacherUid" to uid,
        "syncedAt" to FieldValue.serverTimestamp()
    )

    private fun materialPayload(mat: StudyMaterial, uid: String): Map<String, Any> {
        val map = hashMapOf<String, Any>(
            "id" to mat.id,
            "title" to mat.title,
            "className" to mat.className,
            "subject" to mat.subject,
            "week" to mat.week,
            "fileTypeLabel" to mat.fileType.label,
            "uploadDate" to mat.uploadDate,
            "month" to mat.resolvedMonthKey,
            "summary" to mat.summary,
            "contentBody" to mat.contentBody,
            "uploadedBy" to mat.uploadedBy,
            "teacherUid" to uid,
            "syncedAt" to FieldValue.serverTimestamp()
        )
        mat.externalLink?.takeIf { it.isNotBlank() }?.let { map["externalLink"] = it }
        mat.attachmentName?.takeIf { it.isNotBlank() }?.let { map["attachmentName"] = it }
        mat.attachmentBase64?.takeIf { it.isNotBlank() && it.length <= 940_000 }?.let { map["attachmentBase64"] = it }
        return map
    }

    private fun notificationPayload(n: AcademyNotification, uid: String): Map<String, Any> {
        val normalizedScope = if (n.scopeKey.startsWith("student:")) {
            "student:${safeDocId(n.scopeKey.removePrefix("student:"))}"
        } else {
            n.scopeKey
        }
        return hashMapOf(
            "id" to n.id,
            "typeLabel" to n.type.label,
            "scopeKey" to normalizedScope,
            "title" to n.title,
            "message" to n.message,
            "targetBatchId" to n.targetBatchId,
            "targetClassName" to n.targetClassName,
            "targetStudentId" to n.targetStudentId,
            "createdAtMs" to n.createdAtMs,
            "createdDateLabel" to n.createdDateLabel,
            "createdBy" to n.createdBy,
            "teacherUid" to uid,
            "syncedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun staffPayload(m: StaffMember, uid: String): Map<String, Any> = hashMapOf(
        "id" to m.id,
        "name" to m.name,
        "roleTitle" to m.roleTitle,
        "department" to m.department,
        "teacherUid" to uid,
        "syncedAt" to FieldValue.serverTimestamp()
    )

    private fun staffAttendancePayload(rec: StaffAttendanceRecord, uid: String): Map<String, Any> = hashMapOf(
        "id" to rec.id,
        "staffId" to rec.staffId,
        "date" to rec.date,
        "statusLabel" to rec.status.label,
        "remarks" to rec.remarks,
        "teacherUid" to uid,
        "syncedAt" to FieldValue.serverTimestamp()
    )

    private fun registrationPayload(reg: RegistrationInquiry, uid: String): Map<String, Any> {
        val map = hashMapOf<String, Any>(
            "id" to reg.id,
            "fullName" to reg.fullName,
            "parentName" to reg.parentName,
            "phone" to reg.phone,
            "currentGrade" to reg.currentGrade,
            "targetBatchId" to reg.targetBatchId,
            "subjectsInterested" to reg.subjectsInterested,
            "expectedJoiningDate" to reg.expectedJoiningDate,
            "statusLabel" to reg.status.label,
            "remarks" to reg.remarks,
            "createdAt" to reg.createdAt,
            "schoolName" to reg.schoolName,
            "fatherPhone" to reg.fatherPhone,
            "motherPhone" to reg.motherPhone,
            "pendingInstallmentOption" to reg.pendingInstallmentOption,
            "installmentPaidType" to reg.installmentPaidType,
            "paymentEntryState" to reg.paymentEntryState,
            "amountPaid" to reg.amountPaid,
            "amountToBePaid" to reg.amountToBePaid,
            "remainingAmount" to reg.remainingAmount,
            "modeOfPayment" to reg.modeOfPayment,
            "teacherUid" to uid,
            "syncedAt" to FieldValue.serverTimestamp()
        )
        reg.enrolledStudentId?.takeIf { it.isNotBlank() }?.let { map["enrolledStudentId"] = it }
        return map
    }

    // ==================== SNAPSHOT DESERIALIZERS ====================

    private fun snapToBatch(doc: DocumentSnapshot): Batch? {
        val id = doc.getString("id") ?: doc.id
        val name = doc.getString("name") ?: return null
        val className = doc.getString("className") ?: return null
        val batchCode = doc.getString("batchCode") ?: name
        val subjects = (doc.get("subjects") as? List<*>)?.mapNotNull { it as? String }
            ?: InstituteConfig.DEFAULT_SUBJECTS
        return Batch(id = id, name = name, className = className, batchCode = batchCode, subjects = subjects)
    }

    private fun snapToStudent(doc: DocumentSnapshot, overridePassword: String? = null): Student? {
        val id = doc.getString("id") ?: doc.id
        val name = doc.getString("name") ?: return null
        val batchId = doc.getString("batchId") ?: return null
        val phone = doc.getString("phone") ?: ""
        val fatherPhone = doc.getString("fatherPhone") ?: ""
        val motherPhone = doc.getString("motherPhone") ?: ""
        val resolvedPwd = overridePassword?.takeIf { it.isNotBlank() }
            ?: AcademicCalculations.generateStudentPassword(phone.ifBlank { fatherPhone.ifBlank { motherPhone } })
        return Student(
            id = id,
            name = name,
            batchId = batchId,
            password = resolvedPwd,
            parentName = doc.getString("parentName") ?: "",
            phone = phone,
            schoolName = doc.getString("schoolName") ?: "",
            joinedDate = doc.getString("joinedDate") ?: "",
            motherName = doc.getString("motherName") ?: "",
            motherPhone = motherPhone,
            fatherName = doc.getString("fatherName") ?: "",
            fatherPhone = fatherPhone
        )
    }

    private fun snapToScore(doc: DocumentSnapshot): WeeklyTestScore? {
        val id = doc.getString("id") ?: doc.id
        val studentId = doc.getString("studentId") ?: return null
        val batchId = doc.getString("batchId") ?: return null
        val subject = doc.getString("subject") ?: return null
        val month = doc.getString("month") ?: return null
        val week = (doc.get("week") as? Number)?.toInt() ?: return null
        val maxMarks = (doc.get("maxMarks") as? Number)?.toDouble() ?: 20.0
        val marksScored = (doc.get("marksScored") as? Number)?.toDouble()
        val isAbsent = doc.getBoolean("isAbsent") ?: (marksScored == null)
        return WeeklyTestScore(
            id = id,
            studentId = studentId,
            batchId = batchId,
            subject = subject,
            month = month,
            week = week,
            testTitle = doc.getString("testTitle") ?: "Week $week Test",
            maxMarks = maxMarks,
            marksScored = if (isAbsent) null else marksScored,
            isAbsent = isAbsent,
            updatedAt = doc.getString("updatedAt") ?: ""
        )
    }

    private fun snapToStudentAttendance(doc: DocumentSnapshot): StudentAttendanceRecord? {
        val id = doc.getString("id") ?: doc.id
        val studentId = doc.getString("studentId") ?: return null
        val batchId = doc.getString("batchId") ?: return null
        val date = doc.getString("date") ?: return null
        val label = doc.getString("statusLabel") ?: "Present"
        return StudentAttendanceRecord(
            id = id,
            studentId = studentId,
            batchId = batchId,
            date = date,
            status = StudentAttendanceStatus.fromLabel(label) ?: StudentAttendanceStatus.PRESENT
        )
    }

    private fun snapToStaff(doc: DocumentSnapshot): StaffMember? {
        val id = doc.getString("id") ?: doc.id
        val name = doc.getString("name") ?: return null
        return StaffMember(
            id = id,
            name = name,
            roleTitle = doc.getString("roleTitle") ?: "",
            department = doc.getString("department") ?: ""
        )
    }

    private fun snapToStaffAttendance(doc: DocumentSnapshot): StaffAttendanceRecord? {
        val id = doc.getString("id") ?: doc.id
        val staffId = doc.getString("staffId") ?: return null
        val date = doc.getString("date") ?: return null
        val label = doc.getString("statusLabel") ?: "Present"
        return StaffAttendanceRecord(
            id = id,
            staffId = staffId,
            date = date,
            status = StaffAttendanceStatus.fromLabel(label) ?: StaffAttendanceStatus.PRESENT,
            remarks = doc.getString("remarks") ?: ""
        )
    }

    private fun snapToMaterial(doc: DocumentSnapshot): StudyMaterial? {
        val id = doc.getString("id") ?: doc.id
        val title = doc.getString("title") ?: return null
        val className = doc.getString("className") ?: return null
        val subject = doc.getString("subject") ?: return null
        val week = (doc.get("week") as? Number)?.toInt() ?: 1
        return StudyMaterial(
            id = id,
            title = title,
            className = className,
            subject = subject,
            week = week,
            fileType = MaterialFileType.fromLabel(doc.getString("fileTypeLabel") ?: "PDF"),
            uploadDate = doc.getString("uploadDate") ?: "",
            summary = doc.getString("summary") ?: "",
            contentBody = doc.getString("contentBody") ?: "",
            externalLink = doc.getString("externalLink"),
            attachmentName = doc.getString("attachmentName"),
            attachmentUri = null,
            uploadedBy = doc.getString("uploadedBy") ?: "Admin",
            month = doc.getString("month") ?: "",
            attachmentBase64 = doc.getString("attachmentBase64")
        )
    }

    private fun snapToRegistration(doc: DocumentSnapshot): RegistrationInquiry? {
        val id = doc.getString("id") ?: doc.id
        val fullName = doc.getString("fullName") ?: return null
        val subs = (doc.get("subjectsInterested") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return RegistrationInquiry(
            id = id,
            fullName = fullName,
            parentName = doc.getString("parentName") ?: "",
            phone = doc.getString("phone") ?: "",
            currentGrade = doc.getString("currentGrade") ?: "",
            targetBatchId = doc.getString("targetBatchId") ?: "",
            subjectsInterested = subs,
            expectedJoiningDate = doc.getString("expectedJoiningDate") ?: "",
            status = InquiryStatus.fromLabel(doc.getString("statusLabel") ?: "New Inquiry"),
            remarks = doc.getString("remarks") ?: "",
            enrolledStudentId = doc.getString("enrolledStudentId"),
            createdAt = doc.getString("createdAt") ?: "",
            schoolName = doc.getString("schoolName") ?: "",
            fatherPhone = doc.getString("fatherPhone") ?: "",
            motherPhone = doc.getString("motherPhone") ?: "",
            pendingInstallmentOption = doc.getString("pendingInstallmentOption") ?: "",
            installmentPaidType = doc.getString("installmentPaidType") ?: "",
            paymentEntryState = doc.getString("paymentEntryState") ?: "",
            amountPaid = doc.getString("amountPaid") ?: "",
            amountToBePaid = doc.getString("amountToBePaid") ?: "",
            remainingAmount = doc.getString("remainingAmount") ?: "",
            modeOfPayment = doc.getString("modeOfPayment") ?: ""
        )
    }

    private fun snapToNotification(doc: DocumentSnapshot): AcademyNotification? {
        val id = doc.getString("id") ?: doc.id
        val title = doc.getString("title") ?: return null
        val scopeKey = doc.getString("scopeKey") ?: return null
        return AcademyNotification(
            id = id,
            type = NotificationType.fromLabel(doc.getString("typeLabel") ?: "New Notes"),
            scopeKey = scopeKey,
            title = title,
            message = doc.getString("message") ?: "",
            targetBatchId = doc.getString("targetBatchId") ?: "",
            targetClassName = doc.getString("targetClassName") ?: "",
            targetStudentId = doc.getString("targetStudentId") ?: "",
            createdAtMs = (doc.get("createdAtMs") as? Number)?.toLong() ?: 0L,
            createdDateLabel = doc.getString("createdDateLabel") ?: "",
            createdBy = doc.getString("createdBy") ?: "Admin"
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
    private data class Penta<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
    private data class Septuple<A, B, C, D, E, F, G>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E,
        val sixth: F,
        val seventh: G
    )
}
