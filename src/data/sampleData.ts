import { DEFAULT_SUBJECTS, WEEKLY_SUBJECT_SCHEDULE, type ClassName } from '../config/institute';
import type {
  AcademicDataState,
  Batch,
  MaxMarksOption,
  RegistrationInquiry,
  StaffAttendanceRecord,
  StaffMember,
  Student,
  StudentAttendanceRecord,
  StudyMaterial,
  WeeklyTestScore,
} from '../types/academic';

const SUBJECT_LIST = [...DEFAULT_SUBJECTS];

const BATCHES: Batch[] = [
  {
    id: 'batch-10-cbse-a',
    name: 'Class 10 CBSE · BATCH - 01',
    className: 'Class 10 CBSE',
    batchCode: 'BATCH - 01',
    subjects: SUBJECT_LIST,
  },
  {
    id: 'batch-10-cbse-b',
    name: 'Class 10 CBSE · BATCH - 02',
    className: 'Class 10 CBSE',
    batchCode: 'BATCH - 02',
    subjects: SUBJECT_LIST,
  },
  {
    id: 'batch-10-cbse-c',
    name: 'Class 10 CBSE · BATCH - 03',
    className: 'Class 10 CBSE',
    batchCode: 'BATCH - 03',
    subjects: SUBJECT_LIST,
  },
  {
    id: 'batch-10-icse-a',
    name: 'Class 10 ICSE · BATCH - 01',
    className: 'Class 10 ICSE',
    batchCode: 'BATCH - 01',
    subjects: SUBJECT_LIST,
  },
  {
    id: 'batch-10-icse-b',
    name: 'Class 10 ICSE · BATCH - 02',
    className: 'Class 10 ICSE',
    batchCode: 'BATCH - 02',
    subjects: SUBJECT_LIST,
  },
  {
    id: 'batch-9-cbse-a',
    name: 'Class 9 CBSE · BATCH - 01',
    className: 'Class 9 CBSE',
    batchCode: 'BATCH - 01',
    subjects: SUBJECT_LIST,
  },
];

const FIRST_NAMES = [
  'Aarav', 'Diya', 'Rohan', 'Ananya', 'Kabir', 'Ishita', 'Vivaan', 'Saanvi', 'Arjun', 'Mira',
  'Aditya', 'Kavya', 'Reyansh', 'Aadhya', 'Vihaan', 'Pari', 'Krishna', 'Navya', 'Siddharth', 'Riya',
  'Aryan', 'Myra', 'Dhruv', 'Tara', 'Ishaan', 'Anika', 'Pranav', 'Niharika', 'Shaurya', 'Meera',
  'Yash', 'Tanvi', 'Karthik', 'Sneha', 'Devansh', 'Pooja', 'Nikhil', 'Shreya', 'Harsh', 'Aditi',
  'Rishabh', 'Nandini', 'Varun', 'Aishwarya', 'Kunal', 'Zoya', 'Gaurav', 'Ira', 'Omkar', 'Lavanya',
  'Manav', 'Chhavi', 'Tejas', 'Suhani', 'Parth', 'Bhavya', 'Ayush', 'Kriti', 'Vedant', 'Manya',
];

const LAST_NAMES = [
  'Sharma', 'Nair', 'Kulkarni', 'Verma', 'Mehta', 'Rao', 'Iyer', 'Joshi', 'Deshmukh', 'Menon',
  'Patel', 'Reddy', 'Gupta', 'Kapoor', 'Sinha', 'Bhat', 'Hegde', 'Shetty', 'Gowda', 'Deshpande',
  'Malhotra', 'Krishnan', 'Chatterjee', 'Banerjee', 'Bose', 'Chopra', 'Khanna', 'Bansal', 'Saxena', 'Mishra',
];

const PARENT_FIRST_NAMES = [
  'Rajesh', 'Meera', 'Suresh', 'Vikram', 'Neha', 'Prakash', 'Lakshmi', 'Deepak', 'Kavita', 'Arvind',
  'Harish', 'Aparna', 'Manjunath', 'Ramesh', 'Sunita', 'Ashok', 'Priya', 'Anand', 'Rekha', 'Sanjay',
  'Nitin', 'Geeta', 'Mahesh', 'Shobha', 'Vinod', 'Radha', 'Girish', 'Seema', 'Rakesh', 'Usha',
];

function buildStudents(): Student[] {
  const students: Student[] = [];
  const usedNames = new Set<string>();
  let globalIdx = 1;

  for (let bIdx = 0; bIdx < BATCHES.length; bIdx++) {
    const batch = BATCHES[bIdx];
    for (let i = 0; i < 30; i++) {
      let fIdx = (bIdx * 17 + i * 7) % FIRST_NAMES.length;
      let lIdx = (bIdx * 11 + i * 5) % LAST_NAMES.length;
      let fullName = `${FIRST_NAMES[fIdx]} ${LAST_NAMES[lIdx]}`;

      // Ensure all 180 student names are distinct across the institute
      let attempts = 0;
      while (usedNames.has(fullName) && attempts < 200) {
        fIdx = (fIdx + 1) % FIRST_NAMES.length;
        if (attempts % FIRST_NAMES.length === 0) {
          lIdx = (lIdx + 1) % LAST_NAMES.length;
        }
        fullName = `${FIRST_NAMES[fIdx]} ${LAST_NAMES[lIdx]}`;
        attempts += 1;
      }
      usedNames.add(fullName);

      const parentFirst = PARENT_FIRST_NAMES[(bIdx * 7 + i * 3) % PARENT_FIRST_NAMES.length];
      const lastName = fullName.split(' ')[1];
      const numCode = 100 + globalIdx;
      const phoneSuffix = String(11200 + globalIdx).padStart(5, '0');

      students.push({
        id: `STU-${numCode}`,
        name: fullName,
        batchId: batch.id,
        password: `98450${phoneSuffix}`,
        parentName: `${parentFirst} ${lastName}`,
        phone: `+91 98450 ${phoneSuffix}`,
        joinedDate: `2026-04-${String((i % 20) + 5).padStart(2, '0')}`,
      });

      globalIdx += 1;
    }
  }

  return students;
}

const STUDENTS: Student[] = buildStudents();

const STAFF: StaffMember[] = [
  { id: 'STF-01', name: 'Dr. Raghavendra Bhat', roleTitle: 'Senior Mathematics Faculty', department: 'Mathematics' },
  { id: 'STF-02', name: 'Prof. Sunita Krishnan', roleTitle: 'Physics Lead Faculty', department: 'Physics' },
  { id: 'STF-03', name: 'Ms. Priya Malhotra', roleTitle: 'Chemistry Faculty', department: 'Chemistry' },
  { id: 'STF-04', name: 'Mr. Karthik Hegde', roleTitle: 'Biology & Lab Coordinator', department: 'Biology' },
  { id: 'STF-05', name: 'Mrs. Nandini Kapoor', roleTitle: 'Academic Coordinator & Admin', department: 'Administration' },
];

function buildWeeklyScores(): WeeklyTestScore[] {
  const scores: WeeklyTestScore[] = [];

  // 1 test per week (4 tests per month):
  // Week 1: Mathematics, Week 2: Chemistry, Week 3: Physics, Week 4: Biology
  const topicMap: Record<ClassName, Record<1 | 2 | 3 | 4, string>> = {
    'Class 10 CBSE': {
      1: 'Quadratic Equations & Roots',
      2: 'Chemical Reactions & Equations',
      3: 'Light: Reflection & Refraction',
      4: 'Life Processes & Circulation',
    },
    'Class 10 ICSE': {
      1: 'GST, Banking & Quadratic Equations',
      2: 'Periodic Properties & Bonding',
      3: 'Force, Work & Calorimetry',
      4: 'Transpiration & Photosynthesis',
    },
    'Class 9 CBSE': {
      1: 'Polynomials & Number Systems',
      2: 'Atoms, Molecules & Matter',
      3: 'Laws of Motion & Gravitation',
      4: 'Cell Organelles & Tissues',
    },
  };

  // Sample adjustable max marks per week (20, 25, 30, 25 = 100 total)
  const maxMatrix: Record<1 | 2 | 3 | 4, MaxMarksOption> = {
    1: 20,
    2: 25,
    3: 30,
    4: 25,
  };

  const batchClassLookup = new Map(BATCHES.map((b) => [b.id, b.className]));

  const months = [
    { key: '2026-11', offset: -0.04 },
    { key: '2026-12', offset: 0.0 },
  ];

  for (const month of months) {
    for (let stIdx = 0; stIdx < STUDENTS.length; stIdx++) {
      const student = STUDENTS[stIdx];
      const className = batchClassLookup.get(student.batchId) ?? 'Class 10 CBSE';
      const base = 0.72 + ((stIdx * 7) % 23) * 0.01;

      for (const week of [1, 2, 3, 4] as const) {
        const subject = WEEKLY_SUBJECT_SCHEDULE[week];
        const testTitle = topicMap[className][week];
        const maxMarks = maxMatrix[week];
        const isAbsent =
          (stIdx % 19 === 4 && month.key === '2026-12' && week === 2) ||
          (stIdx % 23 === 8 && month.key === '2026-11' && week === 1);

        const jitter = ((week * 3 + stIdx) % 7 - 3) * 0.015;
        const ratio = Math.min(0.98, Math.max(0.55, base + month.offset + jitter));
        const marksScored = isAbsent ? null : Math.round(maxMarks * ratio);

        scores.push({
          id: `${student.batchId}_${month.key}_${week}_${student.id}`,
          studentId: student.id,
          batchId: student.batchId,
          subject,
          month: month.key,
          week,
          testTitle,
          maxMarks,
          marksScored,
          isAbsent,
          updatedAt: `${month.key}-${String(week * 6).padStart(2, '0')}T10:30:00Z`,
        });
      }
    }
  }

  return scores;
}

function buildStudentAttendance(): StudentAttendanceRecord[] {
  const records: StudentAttendanceRecord[] = [];
  const novDays = ['2026-11-02', '2026-11-04', '2026-11-06', '2026-11-09', '2026-11-11', '2026-11-13', '2026-11-16', '2026-11-18', '2026-11-20'];
  const decDays = ['2026-12-01', '2026-12-02', '2026-12-03', '2026-12-04', '2026-12-07', '2026-12-08', '2026-12-09'];

  const allDays = [...novDays, ...decDays];
  for (let dIdx = 0; dIdx < allDays.length; dIdx++) {
    const date = allDays[dIdx];
    for (let stIdx = 0; stIdx < STUDENTS.length; stIdx++) {
      const st = STUDENTS[stIdx];
      const seed = (dIdx * 7 + stIdx * 3) % 19;
      let status: 'Present' | 'Absent' | 'Late' = 'Present';
      if (seed === 0) status = 'Absent';
      else if (seed === 5) status = 'Late';

      records.push({
        id: `${st.batchId}_${date}_${st.id}`,
        studentId: st.id,
        batchId: st.batchId,
        date,
        status,
      });
    }
  }
  return records;
}

function buildStaffAttendance(): StaffAttendanceRecord[] {
  const records: StaffAttendanceRecord[] = [];
  const decDays = ['2026-12-01', '2026-12-02', '2026-12-03', '2026-12-04', '2026-12-07', '2026-12-08', '2026-12-09'];

  for (let dIdx = 0; dIdx < decDays.length; dIdx++) {
    const date = decDays[dIdx];
    for (let sIdx = 0; sIdx < STAFF.length; sIdx++) {
      const member = STAFF[sIdx];
      let status: 'Present' | 'Absent' | 'Half-Day / Leave' = 'Present';
      let remarks = '';
      if (date === '2026-12-09' && member.id === 'STF-04') {
        status = 'Half-Day / Leave';
        remarks = 'Morning biology lab review; afternoon leave';
      } else if (date === '2026-12-08' && member.id === 'STF-03') {
        status = 'Absent';
        remarks = 'Medical leave';
      }

      records.push({
        id: `${date}_${member.id}`,
        staffId: member.id,
        date,
        status,
        remarks,
      });
    }
  }
  return records;
}

const MATERIALS: StudyMaterial[] = [
  {
    id: 'MAT-001',
    title: 'Quadratic Equations — Discriminant & Roots Formula Sheet',
    className: 'Class 10 CBSE',
    subject: 'Mathematics',
    week: 1,
    fileType: 'PDF',
    uploadDate: '2026-12-01',
    summary: 'Complete derivation of the quadratic formula, nature of roots table, and 12 solved CBSE board problems.',
    contentBody:
      '1. Standard Form: ax² + bx + c = 0 (a ≠ 0)\n2. Discriminant (D) = b² - 4ac\n   - D > 0: Two distinct real roots\n   - D = 0: Two equal real roots (x = -b / 2a)\n   - D < 0: No real roots\n\nPractice Set:\nQ1. Find k so that 2x² + kx + 3 = 0 has two equal real roots.\nQ2. A train travels 360 km at uniform speed. If the speed had been 5 km/h more, it would take 1 hour less. Find the original speed.',
    uploadedBy: 'Dr. Raghavendra Bhat',
  },
  {
    id: 'MAT-002',
    title: 'Light: Reflection, Ray Diagrams & Mirror Formula Notes',
    className: 'Class 10 CBSE',
    subject: 'Physics',
    week: 1,
    fileType: 'Doc',
    uploadDate: '2026-12-02',
    summary: 'Sign conventions for spherical mirrors, magnification rules, and all 6 concave mirror ray positions.',
    contentBody:
      'New Cartesian Sign Convention:\n• Object is always placed to the left of the mirror.\n• All distances parallel to principal axis are measured from pole P.\n• Mirror Formula: 1/v + 1/u = 1/f\n• Magnification: m = h\'/h = -v/u\n\nRefraction & Snell\'s Law:\n• sin(i) / sin(r) = constant (n₂₁)\n• Lens Formula: 1/v - 1/u = 1/f\n• Power of lens P = 1/f (in metres), unit: Dioptre (D).',
    uploadedBy: 'Prof. Sunita Krishnan',
  },
  {
    id: 'MAT-003',
    title: 'Carbon & Its Compounds — Functional Groups & Homologous Series',
    className: 'Class 10 CBSE',
    subject: 'Chemistry',
    week: 3,
    fileType: 'Worksheet',
    uploadDate: '2026-12-06',
    summary: 'IUPAC nomenclature rules, covalent bonding in hydrocarbons, and esterification reactions worksheet.',
    contentBody:
      'Homologous Series General Formulas:\n• Alkanes: CₙH₂ₙ₊₂\n• Alkenes: CₙH₂ₙ\n• Alkynes: CₙH₂ₙ₋₂\n\nWorksheet Questions:\n1. Draw electron-dot structures for ethanoic acid and propanone.\n2. Distinguish between addition and substitution reactions with balanced chemical equations.',
    uploadedBy: 'Ms. Priya Malhotra',
  },
  {
    id: 'MAT-004',
    title: 'Life Processes — Nutrition, Respiration & Nephron Diagrams',
    className: 'Class 10 CBSE',
    subject: 'Biology',
    week: 2,
    fileType: 'PDF',
    uploadDate: '2026-12-04',
    summary: 'Labeled diagrams of human heart, double circulation pathway, and aerobic vs anaerobic breakdown.',
    contentBody:
      'Key Biology Concepts:\n1. Photosynthesis Equation: 6CO₂ + 12H₂O -> C₆H₁₂O₆ + 6O₂ + 6H₂O (in sunlight + chlorophyll)\n2. Double Circulation separates oxygenated and deoxygenated blood efficiently.\n3. Nephron filtration steps: Glomerular filtration, selective reabsorption, tubular secretion.',
    uploadedBy: 'Mr. Karthik Hegde',
  },
  {
    id: 'MAT-005',
    title: 'GST, Banking & Recurring Deposit Sums (ICSE Board Pack)',
    className: 'Class 10 ICSE',
    subject: 'Mathematics',
    week: 1,
    fileType: 'Worksheet',
    uploadDate: '2026-12-02',
    summary: 'ICSE-pattern commercial mathematics worksheet with step-by-step maturity value formulas.',
    contentBody:
      'Recurring Deposit Maturity Formula:\n• Interest I = P × [n(n + 1) / (2 × 12)] × (r / 100)\n• Maturity Value MV = P × n + I\n\nPractice Problems:\n1. Calculate intra-state CGST and SGST on an article listed at ₹4,500 at 18% GST.\n2. Find the rate of interest if ₹800/month deposited for 18 months yields ₹15,540.',
    uploadedBy: 'Dr. Raghavendra Bhat',
  },
  {
    id: 'MAT-006',
    title: 'Calorimetry, Specific Heat & Latent Heat Numericals (ICSE)',
    className: 'Class 10 ICSE',
    subject: 'Physics',
    week: 2,
    fileType: 'PDF',
    uploadDate: '2026-12-04',
    summary: 'Principle of mixtures, heating curve of ice to steam, and high-yield ICSE numerical derivations.',
    contentBody:
      'Heat Equations:\n• Q = m × c × Δt (Temperature change)\n• Q = m × L (Phase change at constant temperature)\n• Principle of Calorimetry: Heat lost by hot body = Heat gained by cold body.',
    uploadedBy: 'Prof. Sunita Krishnan',
  },
  {
    id: 'MAT-007',
    title: 'Mole Concept, Avogadro’s Law & Empirical Formula Notes (ICSE)',
    className: 'Class 10 ICSE',
    subject: 'Chemistry',
    week: 3,
    fileType: 'Doc',
    uploadDate: '2026-12-05',
    summary: 'Vapour density to molecular weight relation, percentage composition, and stoichiometric ratios.',
    contentBody:
      'Core ICSE Formulas:\n• Molecular Mass = 2 × Vapour Density\n• 1 Mole at STP occupies 22.4 litres\n• Empirical Formula × n = Molecular Formula',
    uploadedBy: 'Ms. Priya Malhotra',
  },
  {
    id: 'MAT-008',
    title: 'Transpiration, Photosynthesis & Guard Cell Mechanism (ICSE)',
    className: 'Class 10 ICSE',
    subject: 'Biology',
    week: 4,
    fileType: 'PDF',
    uploadDate: '2026-12-07',
    summary: 'Ganong’s potometer experiments, light-dependent vs dark reactions, and stomatal opening physiology.',
    contentBody:
      '1. Light Reaction occurs in thylakoids (photolysis of water).\n2. Dark Reaction (Calvin Cycle) occurs in stroma of chloroplast.\n3. Potometer measures rate of water uptake proportional to transpiration.',
    uploadedBy: 'Mr. Karthik Hegde',
  },
  {
    id: 'MAT-009',
    title: 'Polynomials — Algebraic Identities & Remainder Theorem',
    className: 'Class 9 CBSE',
    subject: 'Mathematics',
    week: 2,
    fileType: 'PDF',
    uploadDate: '2026-12-03',
    summary: 'Factor theorem step-by-step examples and cubic polynomial factorization guide for Class 9.',
    contentBody:
      'Core Identities:\n1. (x + y + z)² = x² + y² + z² + 2xy + 2yz + 2zx\n2. (x + y)³ = x³ + y³ + 3xy(x + y)\n3. x³ + y³ + z³ - 3xyz = (x + y + z)(x² + y² + z² - xy - yz - zx)\n\nWorked Example:\nFactorize x³ - 23x² + 142x - 120 using trial root x = 1 and long division.',
    uploadedBy: 'Dr. Raghavendra Bhat',
  },
  {
    id: 'MAT-010',
    title: 'Newton’s Laws of Motion & Momentum Conservation',
    className: 'Class 9 CBSE',
    subject: 'Physics',
    week: 2,
    fileType: 'Doc',
    uploadDate: '2026-12-04',
    summary: 'Conceptual notes on inertia, F = ma derivations, recoil velocity problems, and free-body diagrams.',
    contentBody:
      '1. First Law (Inertia): A body continues in its state of rest or uniform motion unless acted on by an unbalanced external force.\n2. Second Law: Rate of change of momentum is proportional to applied force. F = m(v - u)/t = ma.\n3. Third Law: Every action has an equal and opposite reaction acting on two different bodies.\n\nConservation of Momentum:\nm₁u₁ + m₂u₂ = m₁v₁ + m₂v₂',
    uploadedBy: 'Prof. Sunita Krishnan',
  },
  {
    id: 'MAT-011',
    title: 'Atoms, Molecules & Mole Numericals Worksheet',
    className: 'Class 9 CBSE',
    subject: 'Chemistry',
    week: 3,
    fileType: 'Worksheet',
    uploadDate: '2026-12-06',
    summary: 'Laws of chemical combination, criss-cross valency formulas, and molar mass calculations.',
    contentBody:
      'Key Rules:\n• Law of Conservation of Mass & Law of Constant Proportions\n• Avogadro Number Nₐ = 6.022 × 10²³\n• Number of moles n = Given Mass / Molar Mass',
    uploadedBy: 'Ms. Priya Malhotra',
  },
  {
    id: 'MAT-012',
    title: 'Cell Organelles & Plant vs Animal Tissues Summary',
    className: 'Class 9 CBSE',
    subject: 'Biology',
    week: 1,
    fileType: 'PDF',
    uploadDate: '2026-12-02',
    summary: 'Mitochondria, Golgi apparatus, meristematic tissues, and xylem vs phloem comparisons.',
    contentBody:
      'Cell Organelle Highlights:\n• Mitochondria: ATP synthesis (powerhouse of cell)\n• Lysosomes: Intracellular digestion\n• Meristematic Tissues: Apical, Lateral, Intercalary.',
    uploadedBy: 'Mr. Karthik Hegde',
  },
];

const REGISTRATIONS: RegistrationInquiry[] = [
  {
    id: 'REG-201',
    fullName: 'Devansh Nair',
    parentName: 'Harish Nair',
    phone: '+91 98451 77810',
    currentGrade: 'Class 10 CBSE',
    targetBatchId: 'batch-10-cbse-a',
    subjectsInterested: ['Mathematics', 'Physics'],
    expectedJoiningDate: '2026-12-15',
    status: 'Demo Class Scheduled',
    remarks: 'Scheduled Mathematics trial class on Thursday 4:30 PM.',
    createdAt: '2026-12-06',
  },
  {
    id: 'REG-202',
    fullName: 'Tanvi Deshpande',
    parentName: 'Aparna Deshpande',
    phone: '+91 98451 77824',
    currentGrade: 'Class 9 CBSE',
    targetBatchId: 'batch-9-cbse-a',
    subjectsInterested: ['Mathematics', 'Physics', 'Chemistry', 'Biology'],
    expectedJoiningDate: '2026-12-12',
    status: 'Fee Pending',
    remarks: 'Parents reviewed syllabus; registration fee installment due Friday.',
    createdAt: '2026-12-04',
  },
  {
    id: 'REG-203',
    fullName: 'Pranav Gowda',
    parentName: 'Manjunath Gowda',
    phone: '+91 98451 77839',
    currentGrade: 'Class 10 ICSE',
    targetBatchId: 'batch-10-icse-a',
    subjectsInterested: ['Physics', 'Chemistry'],
    expectedJoiningDate: '2026-12-18',
    status: 'New Inquiry',
    remarks: 'Looking for ICSE board revision and weekly mock tests.',
    createdAt: '2026-12-08',
  },
  {
    id: 'REG-204',
    fullName: 'Niharika Shetty',
    parentName: 'Ramesh Shetty',
    phone: '+91 98451 77855',
    currentGrade: 'Class 10 CBSE',
    targetBatchId: 'batch-10-cbse-b',
    subjectsInterested: ['Chemistry', 'Biology'],
    expectedJoiningDate: '2026-12-10',
    status: 'New Inquiry',
    remarks: 'Referred by parent community; requested evening batch timing.',
    createdAt: '2026-12-09',
  },
];

export function createInitialAcademicData(): AcademicDataState {
  return {
    version: 4,
    batches: BATCHES,
    students: STUDENTS,
    staff: STAFF,
    studentAttendance: buildStudentAttendance(),
    staffAttendance: buildStaffAttendance(),
    weeklyScores: buildWeeklyScores(),
    materials: MATERIALS,
    registrations: REGISTRATIONS,
  };
}
