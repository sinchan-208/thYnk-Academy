// Firebase Web SDK v11 modular client — synced 1:1 with the Android app's
// named Firestore database and zero-trust firestore.rules.

import { initializeApp } from 'https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js';
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut
} from 'https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js';
import {
  initializeFirestore,
  getFirestore,
  persistentLocalCache,
  doc,
  collection,
  query,
  where,
  getDoc,
  deleteDoc,
  writeBatch,
  serverTimestamp,
  onSnapshot
} from 'https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js';

import {
  INSTITUTE_CONFIG,
  DEFAULT_BATCHES,
  batchFirstNameCredentialHash,
  credentialHash,
  getBatchClassName
} from './calculations.js';

export const FIREBASE_CONFIG = Object.freeze({
  apiKey: 'AIzaSyDuwWqn9oYGyHAHynOK3U_ZuyOLyLXJmC8',
  authDomain: 'com-aistudio-habittracke-54c55.firebaseapp.com',
  projectId: 'com-aistudio-habittracke-54c55',
  storageBucket: 'com-aistudio-habittracke-54c55.firebasestorage.app',
  messagingSenderId: '805702062135',
  appId: '1:805702062135:web:c09856f5b9c643d7b9976c421d16af54'
});

export const DATABASE_ID = 'ai-studio-android-thynkaca-c09856f5-b9c6-43d7b997-6c421d16af54';
export const ACADEMY_ID = INSTITUTE_CONFIG.ACADEMY_ID;

const app = initializeApp(FIREBASE_CONFIG);
const auth = getAuth(app);

let db;
try {
  db = initializeFirestore(
    app,
    { localCache: persistentLocalCache() },
    DATABASE_ID
  );
} catch {
  db = getFirestore(app, DATABASE_ID);
}

const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: 'select_account' });

export function getCurrentUser() {
  return auth.currentUser;
}

export function onAuthChange(callback) {
  return onAuthStateChanged(auth, callback);
}

export async function handleRedirectResult() {
  try {
    const result = await getRedirectResult(auth);
    return { user: result?.user || null, error: null };
  } catch (err) {
    return { user: null, error: friendlyAuthError(err) };
  }
}

export async function signInWithGoogle() {
  try {
    const result = await signInWithPopup(auth, googleProvider);
    return { ok: true, user: result.user, redirected: false };
  } catch (err) {
    const code = String(err?.code || '');
    if (
      code === 'auth/popup-blocked' ||
      code === 'auth/operation-not-supported-in-this-environment'
    ) {
      await signInWithRedirect(auth, googleProvider);
      return { ok: true, user: null, redirected: true };
    }
    if (code === 'auth/popup-closed-by-user' || code === 'auth/cancelled-popup-request') {
      return { ok: false, cancelled: true, error: 'Google sign-in was cancelled. Tap again when ready.' };
    }
    return { ok: false, cancelled: false, error: friendlyAuthError(err) };
  }
}

export async function signOutUser() {
  await signOut(auth);
}

export function friendlyAuthError(err) {
  const code = String(err?.code || '');
  switch (code) {
    case 'auth/unauthorized-domain':
      return 'This web domain is not yet authorized in Firebase Authentication. Ask Admin to add it under Authorized domains.';
    case 'auth/network-request-failed':
      return 'No internet connection. Please check your network and try again.';
    case 'auth/popup-blocked':
      return 'Pop-up blocked by browser. Redirecting to Google Sign-In...';
    case 'auth/too-many-requests':
      return 'Too many attempts. Please wait a moment and try again.';
    case 'auth/user-disabled':
      return 'This Google account has been disabled.';
    default:
      return err?.message || 'Unable to sign in with Google right now.';
  }
}

export function friendlyFirestoreError(err) {
  const code = String(err?.code || '');
  if (code === 'permission-denied') {
    return 'Access denied. Please verify your child credentials with Admin and sign in again.';
  }
  if (code === 'unavailable' || code === 'deadline-exceeded') {
    return 'Cloud sync is temporarily unavailable. Check your internet connection and retry.';
  }
  if (code === 'unauthenticated') {
    return 'Your sign-in session expired. Please sign in with Google again.';
  }
  return err?.message || 'Unable to reach the academy server right now.';
}

function snapToStudent(snap) {
  if (!snap.exists()) return null;
  const d = snap.data() || {};
  return {
    id: d.id || snap.id,
    name: d.name || '',
    batchId: d.batchId || '',
    parentName: d.parentName || '',
    phone: d.phone || '',
    schoolName: d.schoolName || '',
    joinedDate: d.joinedDate || '',
    motherName: d.motherName || '',
    motherPhone: d.motherPhone || '',
    fatherName: d.fatherName || '',
    fatherPhone: d.fatherPhone || ''
  };
}

function snapToBatch(snap) {
  const d = snap.data() || {};
  return {
    id: d.id || snap.id,
    name: d.name || snap.id,
    className: d.className || 'Class 10 CBSE',
    batchCode: d.batchCode || d.name || snap.id,
    subjects: Array.isArray(d.subjects) ? d.subjects : INSTITUTE_CONFIG.DEFAULT_SUBJECTS
  };
}

function snapToScore(snap) {
  const d = snap.data() || {};
  return {
    id: d.id || snap.id,
    studentId: d.studentId || d.studentDocId || '',
    studentDocId: d.studentDocId || d.studentId || '',
    batchId: d.batchId || '',
    subject: d.subject || 'Mathematics',
    month: d.month || '',
    week: Number(d.week) || 1,
    testTitle: d.testTitle || '',
    maxMarks: Number(d.maxMarks) > 0 ? Number(d.maxMarks) : 20,
    marksScored: d.marksScored === null || d.marksScored === undefined ? null : Number(d.marksScored),
    isAbsent: Boolean(d.isAbsent),
    updatedAt: d.updatedAt || ''
  };
}

function snapToAttendance(snap) {
  const d = snap.data() || {};
  return {
    id: d.id || snap.id,
    studentId: d.studentId || d.studentDocId || '',
    studentDocId: d.studentDocId || d.studentId || '',
    batchId: d.batchId || '',
    date: d.date || '',
    statusLabel: d.statusLabel || 'Present'
  };
}

function snapToMaterial(snap) {
  const d = snap.data() || {};
  return {
    id: d.id || snap.id,
    title: d.title || 'Untitled Material',
    className: d.className || '',
    subject: d.subject || 'Mathematics',
    week: Number(d.week) || 1,
    fileTypeLabel: d.fileTypeLabel || 'PDF Note',
    uploadDate: d.uploadDate || '',
    month: d.month || '',
    summary: d.summary || '',
    contentBody: d.contentBody || '',
    externalLink: d.externalLink || '',
    attachmentName: d.attachmentName || '',
    attachmentBase64: d.attachmentBase64 || '',
    uploadedBy: d.uploadedBy || 'Faculty'
  };
}

function snapToNotification(snap) {
  const d = snap.data() || {};
  return {
    id: d.id || snap.id,
    typeLabel: d.typeLabel || 'Marks Update',
    scopeKey: d.scopeKey || '',
    title: d.title || '',
    message: d.message || '',
    targetBatchId: d.targetBatchId || '',
    targetClassName: d.targetClassName || '',
    targetStudentId: d.targetStudentId || '',
    createdAtMs: Number(d.createdAtMs) || 0,
    createdDateLabel: d.createdDateLabel || '',
    createdBy: d.createdBy || 'Admin'
  };
}

function prepareUserWriteInBatch(batch, { uid, email, userSnap, linkedAcademyId, linkedStudentDocId, linkedClassName }) {
  const userRef = doc(db, 'users', uid);
  const existingData = userSnap.exists() ? userSnap.data() : null;
  const hasTimestampCreatedAt =
    existingData &&
    existingData.createdAt &&
    typeof existingData.createdAt.toMillis === 'function';

  if (hasTimestampCreatedAt) {
    batch.update(userRef, {
      userId: uid,
      email: email || '',
      activeRole: 'parent',
      linkedAcademyId,
      linkedStudentDocId,
      linkedClassName,
      updatedAt: serverTimestamp()
    });
  } else {
    batch.set(userRef, {
      userId: uid,
      email: email || '',
      activeRole: 'parent',
      linkedAcademyId,
      linkedStudentDocId,
      linkedClassName,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  }
}

/**
 * Verifies Batch + Student First Name + Password against zero-PII credential_index/{hash},
 * then atomically writes sharded parent_grants/{uid} + users/{uid} (exact 1:1 with Android).
 */
export async function resolveAndClaimParentStudent({
  batchId,
  firstName,
  password,
  selectedStudentDocIdOverride = null
}) {
  const user = auth.currentUser;
  if (!user) {
    return { status: 'error', message: 'Please sign in with Google first.' };
  }

  const cleanBatch = String(batchId || '').trim();
  const cleanName = String(firstName || '').trim();
  const cleanPwd = String(password || '').trim().toUpperCase();

  if (!cleanBatch) {
    return { status: 'invalid', message: 'Please select your child’s batch.' };
  }
  if (!cleanName) {
    return { status: 'invalid', message: 'Please enter your child’s first name.' };
  }
  if (!cleanPwd) {
    return { status: 'invalid', message: 'Please enter your parent password.' };
  }

  try {
    const primaryHash = await batchFirstNameCredentialHash(cleanBatch, cleanName, cleanPwd);
    const [primarySnap, userSnap] = await Promise.all([
      getDoc(doc(db, 'credential_index', primaryHash)),
      getDoc(doc(db, 'users', user.uid))
    ]);

    let indexSnap = primarySnap;
    // Fallback if parent accidentally enters their child's full User ID (e.g. 26XCBSE...)
    if (!indexSnap.exists()) {
      const idHash = await credentialHash(cleanName, cleanPwd);
      const idSnap = await getDoc(doc(db, 'credential_index', idHash));
      if (idSnap.exists()) {
        indexSnap = idSnap;
      }
    }

    if (!indexSnap.exists()) {
      return {
        status: 'invalid',
        message: 'Invalid batch, student first name, or password. Please verify with Admin.'
      };
    }

    const idxData = indexSnap.data() || {};
    const candidateDocIds = Array.isArray(idxData.candidateDocIds)
      ? idxData.candidateDocIds.filter((x) => typeof x === 'string' && x.trim().length > 0)
      : [];
    const candidateNames = Array.isArray(idxData.candidateNames)
      ? idxData.candidateNames.filter((x) => typeof x === 'string' && x.trim().length > 0)
      : [];

    if (candidateDocIds.length > 1 && !selectedStudentDocIdOverride) {
      return {
        status: 'multiple',
        candidates: candidateDocIds.map((docId, i) => ({
          studentDocId: docId,
          displayName: candidateNames[i] || docId
        }))
      };
    }

    const targetAcademyId = idxData.academyId || ACADEMY_ID;
    const primaryDocId = idxData.studentDocId;
    if (!primaryDocId) {
      return { status: 'error', message: 'Student record reference is incomplete.' };
    }
    const studentDocId =
      selectedStudentDocIdOverride &&
      (candidateDocIds.length === 0 ||
        candidateDocIds.includes(selectedStudentDocIdOverride) ||
        selectedStudentDocIdOverride === primaryDocId)
        ? selectedStudentDocIdOverride
        : primaryDocId;

    const resolvedBatchId = idxData.batchId || cleanBatch;
    const className = idxData.className || getBatchClassName(DEFAULT_BATCHES, resolvedBatchId);
    const secretClaimHash = await credentialHash(studentDocId, cleanPwd);

    const userRef = doc(db, 'users', user.uid);
    let safeUserSnap = userSnap;
    if (userSnap.exists()) {
      const existingData = userSnap.data();
      const hasValidCreatedAt =
        existingData &&
        existingData.createdAt &&
        typeof existingData.createdAt.toMillis === 'function';
      if (!hasValidCreatedAt) {
        await deleteDoc(userRef);
        safeUserSnap = { exists: () => false, data: () => null };
      }
    }

    const claimBatch = writeBatch(db);
    claimBatch.set(doc(db, 'academies', targetAcademyId, 'parent_grants', user.uid), {
      uid: user.uid,
      studentDocId,
      batchId: resolvedBatchId,
      className,
      claimHash: secretClaimHash,
      updatedAt: serverTimestamp()
    });
    prepareUserWriteInBatch(claimBatch, {
      uid: user.uid,
      email: user.email || '',
      userSnap: safeUserSnap,
      linkedAcademyId: targetAcademyId,
      linkedStudentDocId: studentDocId,
      linkedClassName: className
    });
    await claimBatch.commit();

    const stuSnap = await getDoc(doc(db, 'academies', targetAcademyId, 'students', studentDocId));
    const student = snapToStudent(stuSnap);
    if (!student) {
      return {
        status: 'error',
        message: 'Unable to load student profile after verification. Please contact Admin.'
      };
    }

    return {
      status: 'success',
      grant: {
        academyId: targetAcademyId,
        studentDocId,
        batchId: student.batchId || resolvedBatchId,
        className
      },
      student
    };
  } catch (err) {
    return {
      status: 'error',
      message: friendlyFirestoreError(err)
    };
  }
}

/**
 * Checks if the signed-in Google user already has an active, valid parent grant
 * in Firestore so returning parents skip re-entering credentials on page reload.
 */
export async function loadSavedParentGrant() {
  const user = auth.currentUser;
  if (!user) return null;

  try {
    const grantSnap = await getDoc(doc(db, 'academies', ACADEMY_ID, 'parent_grants', user.uid));
    if (!grantSnap.exists()) return null;
    const g = grantSnap.data() || {};
    if (!g.studentDocId) return null;

    const stuSnap = await getDoc(doc(db, 'academies', ACADEMY_ID, 'students', g.studentDocId));
    const student = snapToStudent(stuSnap);
    if (!student) return null;

    return {
      academyId: ACADEMY_ID,
      studentDocId: g.studentDocId,
      batchId: student.batchId || g.batchId || '',
      className: g.className || getBatchClassName(DEFAULT_BATCHES, student.batchId || g.batchId || ''),
      student
    };
  } catch {
    return null;
  }
}

/**
 * Subscribes to all 7 scoped real-time Firestore listeners allowed by firestore.rules.
 * Returns a single unsubscribe() function to cleanly tear down all listeners.
 */
export function subscribeParentBundle({
  academyId = ACADEMY_ID,
  studentDocId,
  className,
  onUpdate,
  onError
}) {
  const state = {
    student: null,
    batches: [...DEFAULT_BATCHES],
    scores: [],
    attendance: [],
    materials: [],
    studentNotifications: [],
    classNotifications: [],
    loaded: {
      student: false,
      batches: false,
      scores: false,
      attendance: false,
      materials: false,
      studentNotifs: false,
      classNotifs: false
    },
    lastSyncMs: Date.now()
  };

  let closed = false;
  const emit = () => {
    if (closed) return;
    state.lastSyncMs = Date.now();
    const mergedNotifs = [...state.studentNotifications, ...state.classNotifications];
    const allReady = Object.values(state.loaded).every(Boolean);
    onUpdate({
      student: state.student,
      batches: state.batches,
      scores: state.scores,
      attendance: state.attendance,
      materials: state.materials,
      notifications: mergedNotifs,
      allReady,
      lastSyncMs: state.lastSyncMs
    });
  };

  const handleErr = (label) => (err) => {
    if (closed) return;
    if (typeof onError === 'function') {
      onError(label, friendlyFirestoreError(err), err);
    }
  };

  const unsubs = [
    onSnapshot(
      doc(db, 'academies', academyId, 'students', studentDocId),
      (snap) => {
        state.student = snapToStudent(snap);
        state.loaded.student = true;
        emit();
      },
      handleErr('student')
    ),
    onSnapshot(
      collection(db, 'academies', academyId, 'batches'),
      (snap) => {
        const list = snap.docs.map(snapToBatch);
        state.batches = list.length > 0 ? list : [...DEFAULT_BATCHES];
        state.loaded.batches = true;
        emit();
      },
      handleErr('batches')
    ),
    onSnapshot(
      query(
        collection(db, 'academies', academyId, 'scores'),
        where('studentDocId', '==', studentDocId)
      ),
      (snap) => {
        state.scores = snap.docs.map(snapToScore);
        state.loaded.scores = true;
        emit();
      },
      handleErr('scores')
    ),
    onSnapshot(
      query(
        collection(db, 'academies', academyId, 'student_attendance'),
        where('studentDocId', '==', studentDocId)
      ),
      (snap) => {
        state.attendance = snap.docs.map(snapToAttendance);
        state.loaded.attendance = true;
        emit();
      },
      handleErr('attendance')
    ),
    onSnapshot(
      query(
        collection(db, 'academies', academyId, 'materials'),
        where('className', '==', className)
      ),
      (snap) => {
        state.materials = snap.docs.map(snapToMaterial);
        state.loaded.materials = true;
        emit();
      },
      handleErr('materials')
    ),
    onSnapshot(
      query(
        collection(db, 'academies', academyId, 'notifications'),
        where('scopeKey', '==', `student:${studentDocId}`)
      ),
      (snap) => {
        state.studentNotifications = snap.docs.map(snapToNotification);
        state.loaded.studentNotifs = true;
        emit();
      },
      handleErr('student_notifications')
    ),
    onSnapshot(
      query(
        collection(db, 'academies', academyId, 'notifications'),
        where('scopeKey', '==', `class:${className}`)
      ),
      (snap) => {
        state.classNotifications = snap.docs.map(snapToNotification);
        state.loaded.classNotifs = true;
        emit();
      },
      handleErr('class_notifications')
    )
  ];

  return () => {
    closed = true;
    unsubs.forEach((fn) => {
      try {
        fn();
      } catch {
        // Ignore teardown errors
      }
    });
  };
}
