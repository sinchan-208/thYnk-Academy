import { describe, it, before, after, beforeEach } from 'node:test';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing');
const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  getDocs,
  query,
  where,
  arrayUnion,
  serverTimestamp,
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/firestore');

const PROJECT_ID = 'com-aistudio-habittracke-54c55';
const DATABASE_ID = 'ai-studio-android-thynkaca-c09856f5-b9c6-43d7-b997-6c421d16af54';
const ACADEMY_ID = 'thynk_academy';

function sha256(s) {
  return createHash('sha256').update(s).digest('hex');
}

const TEACHER_CODE_HASH = sha256('THYNK2026A');
const STUDENT_ID = '26XCBSE.ananyasraman';
const STUDENT_PWD = 'THYNK10032';
const GRANT_HASH = sha256(`${STUDENT_ID.toLowerCase()}:${STUDENT_PWD.toUpperCase()}`);
const OTHER_STUDENT_ID = '26XCBSE.aadyashetty';
const OTHER_GRANT_HASH = sha256(`${OTHER_STUDENT_ID.toLowerCase()}:THYNK10031`);

let testEnv;

describe('Life Coaching Centre Firestore Security Rules', () => {
  before(async () => {
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        databaseId: DATABASE_ID,
        rules: readFileSync('firestore.rules', 'utf8'),
        host: '127.0.0.1',
        port: 8085,
      },
    });
  });

  after(async () => {
    await testEnv.cleanup();
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  function dbFor(uid, email = null) {
    if (!uid) return testEnv.unauthenticatedContext().firestore();
    const claims = email ? { email, email_verified: true } : {};
    return testEnv.authenticatedContext(uid, claims).firestore();
  }

  async function seedTeacherAcademy(adminUid = 'admin_uid') {
    const adminDb = dbFor(adminUid, 'sin.gokumui@gmail.com');

    await assertSucceeds(
      setDoc(doc(adminDb, 'users', adminUid), {
        userId: adminUid,
        email: 'sin.gokumui@gmail.com',
        activeRole: 'teacher',
        linkedAcademyId: ACADEMY_ID,
        linkedStudentDocId: '',
        linkedClassName: '',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID), {
        academyId: ACADEMY_ID,
        name: 'Life Coaching Centre',
        ownerUid: adminUid,
        teacherUids: [adminUid],
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'private', 'config'), {
        teacherCodeHash: TEACHER_CODE_HASH,
        updatedBy: adminUid,
        updatedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'batches', 'batch-x-cbse-1'), {
        id: 'batch-x-cbse-1',
        name: 'X CBSE - I',
        className: 'Class 10 CBSE',
        batchCode: 'X CBSE - I',
        subjects: ['Mathematics', 'Physics', 'Chemistry', 'Biology'],
        teacherUid: adminUid,
        updatedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'students', STUDENT_ID), {
        id: STUDENT_ID,
        name: 'Ananya S Raman',
        batchId: 'batch-x-cbse-1',
        parentName: 'Raman S',
        phone: '+91 98450 10032',
        motherName: 'Lakshmi Raman',
        motherPhone: '+91 98450 10033',
        fatherName: 'Raman S',
        fatherPhone: '+91 98450 10032',
        schoolName: 'National Public School',
        joinedDate: '2026-06-01',
        teacherUid: adminUid,
        parentUids: [],
        claimHash: '',
        updatedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'students', OTHER_STUDENT_ID), {
        id: OTHER_STUDENT_ID,
        name: 'Aadya Shetty',
        batchId: 'batch-x-cbse-1',
        parentName: 'Shetty S',
        phone: '+91 98450 10031',
        schoolName: 'Delhi Public School',
        joinedDate: '2026-06-01',
        teacherUid: adminUid,
        parentUids: [],
        claimHash: '',
        updatedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'student_secrets', STUDENT_ID), {
        studentDocId: STUDENT_ID,
        credentialHash: GRANT_HASH,
        password: STUDENT_PWD,
        teacherUid: adminUid,
        updatedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'credential_index', GRANT_HASH), {
        academyId: ACADEMY_ID,
        studentDocId: STUDENT_ID,
        batchId: 'batch-x-cbse-1',
        className: 'Class 10 CBSE',
        teacherUid: adminUid,
        updatedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'scores', `batch-x-cbse-1_2026-06_1_${STUDENT_ID}`), {
        id: `batch-x-cbse-1_2026-06_1_${STUDENT_ID}`,
        studentId: STUDENT_ID,
        studentDocId: STUDENT_ID,
        batchId: 'batch-x-cbse-1',
        subject: 'Mathematics',
        month: '2026-06',
        week: 1,
        testTitle: 'Month 01 · Mathematics',
        maxMarks: 20,
        marksScored: 20,
        isAbsent: false,
        updatedAt: '2026-06-06T10:30:00Z',
        teacherUid: adminUid,
        syncedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'scores', `batch-x-cbse-1_2026-06_1_${OTHER_STUDENT_ID}`), {
        id: `batch-x-cbse-1_2026-06_1_${OTHER_STUDENT_ID}`,
        studentId: OTHER_STUDENT_ID,
        studentDocId: OTHER_STUDENT_ID,
        batchId: 'batch-x-cbse-1',
        subject: 'Mathematics',
        month: '2026-06',
        week: 1,
        testTitle: 'Month 01 · Mathematics',
        maxMarks: 20,
        marksScored: 14,
        isAbsent: false,
        updatedAt: '2026-06-06T10:30:00Z',
        teacherUid: adminUid,
        syncedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'student_attendance', `batch-x-cbse-1_2026-12-09_${STUDENT_ID}`), {
        id: `batch-x-cbse-1_2026-12-09_${STUDENT_ID}`,
        studentId: STUDENT_ID,
        studentDocId: STUDENT_ID,
        batchId: 'batch-x-cbse-1',
        date: '2026-12-09',
        statusLabel: 'Present',
        teacherUid: adminUid,
        syncedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'materials', 'MAT-001'), {
        id: 'MAT-001',
        title: 'Quadratic Equations',
        className: 'Class 10 CBSE',
        subject: 'Mathematics',
        week: 1,
        fileTypeLabel: 'PDF',
        uploadDate: '2026-12-01',
        summary: 'Formula sheet',
        contentBody: 'Discriminant D = b^2 - 4ac',
        externalLink: null,
        attachmentName: null,
        uploadedBy: 'Teacher',
        teacherUid: adminUid,
        syncedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'materials', 'MAT-009'), {
        id: 'MAT-009',
        title: 'ICSE GST Pack',
        className: 'Class 10 ICSE',
        subject: 'Mathematics',
        week: 1,
        fileTypeLabel: 'PDF',
        uploadDate: '2026-12-01',
        summary: 'ICSE sheet',
        contentBody: 'GST formulas',
        externalLink: null,
        attachmentName: null,
        uploadedBy: 'Teacher',
        teacherUid: adminUid,
        syncedAt: serverTimestamp(),
      })
    );

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'registrations', 'REG-201'), {
        id: 'REG-201',
        fullName: 'Devansh Nair',
        parentName: 'Harish Nair',
        phone: '+91 98451 77810',
        currentGrade: 'Class 10 CBSE',
        targetBatchId: 'batch-x-cbse-1',
        subjectsInterested: ['Mathematics'],
        expectedJoiningDate: '2026-12-15',
        statusLabel: 'Demo Class Scheduled',
        remarks: 'Thursday 4:30 PM',
        enrolledStudentId: null,
        createdAt: '2026-12-06',
        teacherUid: adminUid,
        syncedAt: serverTimestamp(),
      })
    );
  }

  it('denies all unauthenticated reads and writes', async () => {
    await seedTeacherAcademy();
    const anonDb = dbFor(null);

    await assertFails(getDoc(doc(anonDb, 'users', 'admin_uid')));
    await assertFails(getDoc(doc(anonDb, 'academies', ACADEMY_ID, 'students', STUDENT_ID)));
    await assertFails(getDoc(doc(anonDb, 'credential_index', GRANT_HASH)));
    await assertFails(getDocs(collection(anonDb, 'academies', ACADEMY_ID, 'materials')));
  });

  it('prevents cross-user /users read and write and blocks role spoofing', async () => {
    await seedTeacherAcademy();
    const attackerDb = dbFor('attacker_uid', 'attacker@gmail.com');

    await assertFails(getDoc(doc(attackerDb, 'users', 'admin_uid')));
    await assertFails(
      setDoc(doc(attackerDb, 'users', 'admin_uid'), {
        userId: 'admin_uid',
        email: 'attacker@gmail.com',
        activeRole: 'teacher',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      })
    );

    // Even if attacker writes activeRole: 'teacher' on their own /users doc, they cannot access academy data
    await assertSucceeds(
      setDoc(doc(attackerDb, 'users', 'attacker_uid'), {
        userId: 'attacker_uid',
        email: 'attacker@gmail.com',
        activeRole: 'teacher',
        linkedAcademyId: ACADEMY_ID,
        linkedStudentDocId: '',
        linkedClassName: '',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      })
    );
    await assertFails(getDocs(collection(attackerDb, 'academies', ACADEMY_ID, 'students')));
    await assertFails(getDocs(collection(attackerDb, 'academies', ACADEMY_ID, 'registrations')));
    await assertFails(getDoc(doc(attackerDb, 'academies', ACADEMY_ID, 'private', 'config')));
  });

  it('allows verified Admin initialization and claim ONLY with valid teacherClaimProof', async () => {
    const firstTeacherDb = dbFor('sinchan_uid', 'sinchanv208@gmail.com');

    // Without valid proof, non-admin cannot initialize academy workspace
    await assertFails(
      setDoc(doc(firstTeacherDb, 'academies', ACADEMY_ID), {
        academyId: ACADEMY_ID,
        name: 'LIFE COACHING CENTRE',
        ownerUid: 'sinchan_uid',
        teacherUids: ['sinchan_uid'],
        teacherClaimProof: sha256('WRONGPASS1'),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      })
    );

    // Valid current Admin proof THYNK67890 initializes academy workspace cleanly
    await assertSucceeds(
      setDoc(doc(firstTeacherDb, 'academies', ACADEMY_ID), {
        academyId: ACADEMY_ID,
        name: 'LIFE COACHING CENTRE',
        ownerUid: 'sinchan_uid',
        teacherUids: ['sinchan_uid'],
        teacherClaimProof: sha256('THYNK67890'),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      })
    );

    await testEnv.clearFirestore();
    await seedTeacherAcademy();
    const secondTeacherDb = dbFor('teacher2_uid', 'sinchanv208@gmail.com');

    // Wrong proof fails even on existing academy
    await assertFails(
      updateDoc(doc(secondTeacherDb, 'academies', ACADEMY_ID), {
        teacherUids: arrayUnion('teacher2_uid'),
        teacherClaimProof: sha256('WRONGPASS1'),
        updatedAt: serverTimestamp(),
      })
    );

    // Correct current Admin proof succeeds even if private/config still held older TEACHER_CODE_HASH
    await assertSucceeds(
      updateDoc(doc(secondTeacherDb, 'academies', ACADEMY_ID), {
        teacherUids: arrayUnion('teacher2_uid'),
        teacherClaimProof: sha256('THYNK67890'),
        updatedAt: serverTimestamp(),
      })
    );

    // Second teacher can now read students
    await assertSucceeds(getDocs(collection(secondTeacherDb, 'academies', ACADEMY_ID, 'students')));
  });

  it('allows a parent with valid credentials to claim and read ONLY their own child data', async () => {
    await seedTeacherAcademy();
    const parentDb = dbFor('parent1_uid', 'parent1@gmail.com');

    // Parent cannot list credential_index (scraping blocked)
    await assertFails(getDocs(collection(parentDb, 'credential_index')));

    // Parent looks up single grantHash doc (zero PII)
    const idxSnap = await assertSucceeds(getDoc(doc(parentDb, 'credential_index', GRANT_HASH)));
    if (!idxSnap.exists()) throw new Error('Expected credential index doc to exist');

    // Parent cannot claim student with wrong claimHash
    await assertFails(
      updateDoc(doc(parentDb, 'academies', ACADEMY_ID, 'students', STUDENT_ID), {
        parentUids: arrayUnion('parent1_uid'),
        claimHash: sha256('wrong'),
        updatedAt: serverTimestamp(),
      })
    );

    // Parent cannot overwrite PII fields on student doc while claiming
    await assertFails(
      updateDoc(doc(parentDb, 'academies', ACADEMY_ID, 'students', STUDENT_ID), {
        parentUids: arrayUnion('parent1_uid'),
        claimHash: GRANT_HASH,
        phone: '+91 00000 00000',
        updatedAt: serverTimestamp(),
      })
    );

    // Parent claims ONLY their child with matching claimHash
    await assertSucceeds(
      updateDoc(doc(parentDb, 'academies', ACADEMY_ID, 'students', STUDENT_ID), {
        parentUids: arrayUnion('parent1_uid'),
        claimHash: GRANT_HASH,
        updatedAt: serverTimestamp(),
      })
    );

    // Save linked academy/class metadata on own /users profile
    await assertSucceeds(
      setDoc(doc(parentDb, 'users', 'parent1_uid'), {
        userId: 'parent1_uid',
        email: 'parent1@gmail.com',
        activeRole: 'parent',
        linkedAcademyId: ACADEMY_ID,
        linkedStudentDocId: STUDENT_ID,
        linkedClassName: 'Class 10 CBSE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      })
    );

    // Scoped student query succeeds; unfiltered or other student read fails!
    await assertSucceeds(
      getDocs(
        query(
          collection(parentDb, 'academies', ACADEMY_ID, 'students'),
          where('parentUids', 'array-contains', 'parent1_uid')
        )
      )
    );
    await assertFails(getDocs(collection(parentDb, 'academies', ACADEMY_ID, 'students')));
    await assertFails(getDoc(doc(parentDb, 'academies', ACADEMY_ID, 'students', OTHER_STUDENT_ID)));

    // Scoped scores & attendance queries for own child succeed; unfiltered or other child fails!
    await assertSucceeds(
      getDocs(
        query(
          collection(parentDb, 'academies', ACADEMY_ID, 'scores'),
          where('studentDocId', '==', STUDENT_ID)
        )
      )
    );
    await assertSucceeds(
      getDocs(
        query(
          collection(parentDb, 'academies', ACADEMY_ID, 'student_attendance'),
          where('studentDocId', '==', STUDENT_ID)
        )
      )
    );
    await assertFails(getDocs(collection(parentDb, 'academies', ACADEMY_ID, 'scores')));
    await assertFails(
      getDocs(
        query(
          collection(parentDb, 'academies', ACADEMY_ID, 'scores'),
          where('studentDocId', '==', OTHER_STUDENT_ID)
        )
      )
    );

    // Class-scoped materials query succeeds; other class & registrations fail!
    await assertSucceeds(
      getDocs(
        query(
          collection(parentDb, 'academies', ACADEMY_ID, 'materials'),
          where('className', '==', 'Class 10 CBSE')
        )
      )
    );
    await assertFails(
      getDocs(
        query(
          collection(parentDb, 'academies', ACADEMY_ID, 'materials'),
          where('className', '==', 'Class 10 ICSE')
        )
      )
    );
    await assertFails(getDocs(collection(parentDb, 'academies', ACADEMY_ID, 'registrations')));
    await assertFails(getDocs(collection(parentDb, 'academies', ACADEMY_ID, 'student_secrets')));
    await assertFails(
      deleteDoc(doc(parentDb, 'academies', ACADEMY_ID, 'students', STUDENT_ID))
    );
  });

  it('allows teacher to rotate student User ID and password while keeping student_secrets private', async () => {
    await seedTeacherAcademy();
    const adminDb = dbFor('admin_uid', 'sin.gokumui@gmail.com');
    const parentDb = dbFor('parent2_uid', 'parent2@gmail.com');

    const rotatedId = '26CBSEANANYANEW';
    const rotatedPwd = 'THYNK99887';
    const rotatedHash = sha256(`${rotatedId.toLowerCase()}:${rotatedPwd.toUpperCase()}`);

    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'students', rotatedId), {
        id: rotatedId,
        name: 'Ananya S Raman',
        batchId: 'batch-x-cbse-1',
        parentName: 'Raman S',
        phone: '+91 98450 10032',
        motherName: 'Lakshmi Raman',
        motherPhone: '+91 98450 10033',
        fatherName: 'Raman S',
        fatherPhone: '+91 98450 10032',
        schoolName: 'National Public School',
        joinedDate: '2026-06-01',
        teacherUid: 'admin_uid',
        parentUids: [],
        claimHash: rotatedHash,
        updatedAt: serverTimestamp(),
      })
    );
    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'student_secrets', rotatedId), {
        studentDocId: rotatedId,
        credentialHash: rotatedHash,
        password: rotatedPwd,
        teacherUid: 'admin_uid',
        updatedAt: serverTimestamp(),
      })
    );
    await assertSucceeds(
      setDoc(doc(adminDb, 'credential_index', rotatedHash), {
        academyId: ACADEMY_ID,
        studentDocId: rotatedId,
        batchId: 'batch-x-cbse-1',
        className: 'Class 10 CBSE',
        teacherUid: 'admin_uid',
        updatedAt: serverTimestamp(),
      })
    );
    await assertSucceeds(deleteDoc(doc(adminDb, 'credential_index', GRANT_HASH)));

    // Old hash no longer resolves; parent cannot read secrets directly
    const oldSnap = await assertSucceeds(getDoc(doc(parentDb, 'credential_index', GRANT_HASH)));
    if (oldSnap.exists()) throw new Error('Expected rotated old credential_index doc to be deleted');
    await assertFails(getDoc(doc(parentDb, 'academies', ACADEMY_ID, 'student_secrets', rotatedId)));

    // Parent can claim with new rotated credentials
    await assertSucceeds(getDoc(doc(parentDb, 'credential_index', rotatedHash)));
    await assertSucceeds(
      updateDoc(doc(parentDb, 'academies', ACADEMY_ID, 'students', rotatedId), {
        parentUids: arrayUnion('parent2_uid'),
        claimHash: rotatedHash,
        updatedAt: serverTimestamp(),
      })
    );
  });

  it('rejects oversized or malformed payloads even from a teacher', async () => {
    await seedTeacherAcademy();
    const adminDb = dbFor('admin_uid', 'sin.gokumui@gmail.com');

    await assertFails(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'scores', 'bad_score'), {
        id: 'bad_score',
        studentId: STUDENT_ID,
        studentDocId: STUDENT_ID,
        batchId: 'batch-x-cbse-1',
        subject: 'Mathematics',
        month: '2026-06',
        week: 1,
        testTitle: 'Test',
        maxMarks: 20,
        marksScored: 25, // > maxMarks!
        isAbsent: false,
        updatedAt: '2026-06-06T10:30:00Z',
        teacherUid: 'admin_uid',
        syncedAt: serverTimestamp(),
      })
    );

    // Oversized material Base64 payload (> 950k chars) rejected
    await assertFails(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'materials', 'MAT-BIG'), {
        id: 'MAT-BIG',
        title: 'Oversized Notes',
        className: 'Class 10 CBSE',
        subject: 'Mathematics',
        week: 1,
        month: '2026-12',
        fileTypeLabel: 'PDF',
        uploadDate: '2026-12-10',
        summary: 'Too big',
        contentBody: 'Body',
        externalLink: null,
        attachmentName: 'big.pdf',
        attachmentBase64: 'A'.repeat(950005),
        uploadedBy: 'Admin',
        teacherUid: 'admin_uid',
        syncedAt: serverTimestamp(),
      })
    );
  });

  it('scopes notifications to own student and class while allowing Admin staff & student CRUD', async () => {
    await seedTeacherAcademy();
    const adminDb = dbFor('admin_uid', 'sin.gokumui@gmail.com');
    const parentDb = dbFor('parent1_uid', 'parent1@gmail.com');

    // Parent claims own student
    await assertSucceeds(getDoc(doc(parentDb, 'credential_index', GRANT_HASH)));
    await assertSucceeds(
      updateDoc(doc(parentDb, 'academies', ACADEMY_ID, 'students', STUDENT_ID), {
        parentUids: arrayUnion('parent1_uid'),
        claimHash: GRANT_HASH,
        updatedAt: serverTimestamp(),
      })
    );
    await assertSucceeds(
      setDoc(doc(parentDb, 'users', 'parent1_uid'), {
        userId: 'parent1_uid',
        email: 'parent1@gmail.com',
        activeRole: 'parent',
        linkedAcademyId: ACADEMY_ID,
        linkedStudentDocId: STUDENT_ID,
        linkedClassName: 'Class 10 CBSE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      })
    );

    // Admin publishes notifications + staff + disambiguation index
    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'notifications', 'notif_student_1'), {
        id: 'notif_student_1',
        typeLabel: 'Marks Update',
        scopeKey: `student:${STUDENT_ID}`,
        title: 'Marks Updated',
        message: 'Mathematics score posted.',
        targetBatchId: 'batch-x-cbse-1',
        targetStudentId: STUDENT_ID,
        targetClassName: 'Class 10 CBSE',
        createdAtMs: 1765000000000,
        createdDateLabel: '2026-12-10',
        createdBy: 'Admin',
        teacherUid: 'admin_uid',
        syncedAt: serverTimestamp(),
      })
    );
    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'notifications', 'notif_other_student'), {
        id: 'notif_other_student',
        typeLabel: 'Daily Attendance',
        scopeKey: `student:${OTHER_STUDENT_ID}`,
        title: 'Attendance Updated',
        message: 'Other student attendance.',
        targetBatchId: 'batch-x-cbse-1',
        targetStudentId: OTHER_STUDENT_ID,
        targetClassName: 'Class 10 CBSE',
        createdAtMs: 1765000001000,
        createdDateLabel: '2026-12-10',
        createdBy: 'Admin',
        teacherUid: 'admin_uid',
        syncedAt: serverTimestamp(),
      })
    );
    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'notifications', 'notif_class_cbse'), {
        id: 'notif_class_cbse',
        typeLabel: 'New Notes',
        scopeKey: 'class:Class 10 CBSE',
        title: 'New Notes Uploaded',
        message: 'Chapter PDF posted.',
        targetBatchId: '',
        targetStudentId: '',
        targetClassName: 'Class 10 CBSE',
        createdAtMs: 1765000002000,
        createdDateLabel: '2026-12-10',
        createdBy: 'Admin',
        teacherUid: 'admin_uid',
        syncedAt: serverTimestamp(),
      })
    );
    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'notifications', 'notif_class_icse'), {
        id: 'notif_class_icse',
        typeLabel: 'New Notes',
        scopeKey: 'class:Class 10 ICSE',
        title: 'ICSE Notes',
        message: 'ICSE PDF.',
        targetBatchId: '',
        targetStudentId: '',
        targetClassName: 'Class 10 ICSE',
        createdAtMs: 1765000003000,
        createdDateLabel: '2026-12-10',
        createdBy: 'Admin',
        teacherUid: 'admin_uid',
        syncedAt: serverTimestamp(),
      })
    );

    // Parent can read ONLY their own student & class notifications
    await assertSucceeds(
      getDocs(
        query(
          collection(parentDb, 'academies', ACADEMY_ID, 'notifications'),
          where('scopeKey', '==', `student:${STUDENT_ID}`)
        )
      )
    );
    await assertSucceeds(
      getDocs(
        query(
          collection(parentDb, 'academies', ACADEMY_ID, 'notifications'),
          where('scopeKey', '==', 'class:Class 10 CBSE')
        )
      )
    );
    await assertFails(
      getDocs(
        query(
          collection(parentDb, 'academies', ACADEMY_ID, 'notifications'),
          where('scopeKey', '==', `student:${OTHER_STUDENT_ID}`)
        )
      )
    );
    await assertFails(
      getDocs(
        query(
          collection(parentDb, 'academies', ACADEMY_ID, 'notifications'),
          where('scopeKey', '==', 'class:Class 10 ICSE')
        )
      )
    );

    // Admin can add/delete staff and delete student; Parent cannot
    await assertSucceeds(
      setDoc(doc(adminDb, 'academies', ACADEMY_ID, 'staff', 'STF-10'), {
        id: 'STF-10',
        name: 'Prof. Vivek Rao',
        roleTitle: 'Senior Faculty',
        department: 'Physics',
        teacherUid: 'admin_uid',
        syncedAt: serverTimestamp(),
      })
    );
    await assertFails(deleteDoc(doc(parentDb, 'academies', ACADEMY_ID, 'staff', 'STF-10')));
    await assertSucceeds(deleteDoc(doc(adminDb, 'academies', ACADEMY_ID, 'staff', 'STF-10')));
    await assertSucceeds(deleteDoc(doc(adminDb, 'academies', ACADEMY_ID, 'students', OTHER_STUDENT_ID)));
  });

  it('scales to concurrent sharded Admin and Parent logins beyond legacy 50/30 caps with zero contention', async () => {
    await seedTeacherAcademy();

    // Wrong teacher proof or UID spoofing fails on sharded /teachers/{uid}
    const intruderDb = dbFor('bad_teacher_uid', 'bad@gmail.com');
    await assertFails(
      setDoc(doc(intruderDb, 'academies', ACADEMY_ID, 'teachers', 'bad_teacher_uid'), {
        uid: 'bad_teacher_uid',
        email: 'bad@gmail.com',
        teacherClaimProof: sha256('WRONGPASS1'),
        updatedAt: serverTimestamp(),
      })
    );

    // 60 different Google Admin accounts claim concurrently in parallel (> old 50-UID cap!)
    await Promise.all(
      Array.from({ length: 60 }, (_, idx) => {
        const uid = `concurrent_admin_${idx}`;
        const email = `admin${idx}@gmail.com`;
        const db = dbFor(uid, email);
        return assertSucceeds(
          setDoc(doc(db, 'academies', ACADEMY_ID, 'teachers', uid), {
            uid,
            email,
            teacherClaimProof: sha256('THYNK67890'),
            updatedAt: serverTimestamp(),
          })
        );
      })
    );
    await assertSucceeds(
      getDocs(collection(dbFor('concurrent_admin_59', 'admin59@gmail.com'), 'academies', ACADEMY_ID, 'students'))
    );

    // Wrong parent claimHash fails on sharded /parent_grants/{uid}
    const badParentDb = dbFor('bad_parent_uid', 'badparent@gmail.com');
    await assertFails(
      setDoc(doc(badParentDb, 'academies', ACADEMY_ID, 'parent_grants', 'bad_parent_uid'), {
        uid: 'bad_parent_uid',
        studentDocId: STUDENT_ID,
        batchId: 'batch-x-cbse-1',
        className: 'Class 10 CBSE',
        claimHash: sha256('wrong'),
        updatedAt: serverTimestamp(),
      })
    );

    // 45 different Google Parent accounts claim the SAME student concurrently (> old 30-UID cap!)
    await Promise.all(
      Array.from({ length: 45 }, (_, idx) => {
        const uid = `concurrent_parent_${idx}`;
        const db = dbFor(uid, `parent${idx}@gmail.com`);
        return assertSucceeds(
          setDoc(doc(db, 'academies', ACADEMY_ID, 'parent_grants', uid), {
            uid,
            studentDocId: STUDENT_ID,
            batchId: 'batch-x-cbse-1',
            className: 'Class 10 CBSE',
            claimHash: GRANT_HASH,
            updatedAt: serverTimestamp(),
          })
        );
      })
    );

    // Parent #44 reads own student directly via O(1) getDoc, scoped scores, and class materials; other student fails
    const lastParentDb = dbFor('concurrent_parent_44', 'parent44@gmail.com');
    await assertSucceeds(getDoc(doc(lastParentDb, 'academies', ACADEMY_ID, 'students', STUDENT_ID)));
    await assertFails(getDoc(doc(lastParentDb, 'academies', ACADEMY_ID, 'students', OTHER_STUDENT_ID)));
    await assertSucceeds(
      getDocs(
        query(
          collection(lastParentDb, 'academies', ACADEMY_ID, 'scores'),
          where('studentDocId', '==', STUDENT_ID)
        )
      )
    );
    await assertSucceeds(
      getDocs(
        query(
          collection(lastParentDb, 'academies', ACADEMY_ID, 'materials'),
          where('className', '==', 'Class 10 CBSE')
        )
      )
    );
    await assertFails(
      getDocs(
        query(
          collection(lastParentDb, 'academies', ACADEMY_ID, 'materials'),
          where('className', '==', 'Class 10 ICSE')
        )
      )
    );
  });
});
