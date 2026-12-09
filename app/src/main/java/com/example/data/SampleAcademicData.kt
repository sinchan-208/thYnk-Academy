package com.example.data

import com.example.config.InstituteConfig
import com.example.model.AcademicDataState
import com.example.model.Batch
import com.example.model.InquiryStatus
import com.example.model.MaterialFileType
import com.example.model.RegistrationInquiry
import com.example.model.StaffAttendanceRecord
import com.example.model.StaffAttendanceStatus
import com.example.model.StaffMember
import com.example.model.Student
import com.example.model.StudentAttendanceRecord
import com.example.model.StudentAttendanceStatus
import com.example.model.StudyMaterial
import com.example.model.WeeklyTestScore
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object SampleAcademicData {

    private val subjectList = InstituteConfig.DEFAULT_SUBJECTS

    private val batches = listOf(
        Batch(
            id = "batch-10-cbse-a",
            name = "Class 10 CBSE · BATCH - 01",
            className = "Class 10 CBSE",
            batchCode = "BATCH - 01",
            subjects = subjectList
        ),
        Batch(
            id = "batch-10-cbse-b",
            name = "Class 10 CBSE · BATCH - 02",
            className = "Class 10 CBSE",
            batchCode = "BATCH - 02",
            subjects = subjectList
        ),
        Batch(
            id = "batch-10-cbse-c",
            name = "Class 10 CBSE · BATCH - 03",
            className = "Class 10 CBSE",
            batchCode = "BATCH - 03",
            subjects = subjectList
        ),
        Batch(
            id = "batch-10-icse-a",
            name = "Class 10 ICSE · BATCH - 01",
            className = "Class 10 ICSE",
            batchCode = "BATCH - 01",
            subjects = subjectList
        ),
        Batch(
            id = "batch-10-icse-b",
            name = "Class 10 ICSE · BATCH - 02",
            className = "Class 10 ICSE",
            batchCode = "BATCH - 02",
            subjects = subjectList
        ),
        Batch(
            id = "batch-9-cbse-a",
            name = "Class 9 CBSE · BATCH - 01",
            className = "Class 9 CBSE",
            batchCode = "BATCH - 01",
            subjects = subjectList
        )
    )

    private val firstNames = listOf(
        "Aarav", "Diya", "Rohan", "Ananya", "Kabir", "Ishita", "Vivaan", "Saanvi", "Arjun", "Mira",
        "Aditya", "Kavya", "Reyansh", "Aadhya", "Vihaan", "Pari", "Krishna", "Navya", "Siddharth", "Riya",
        "Aryan", "Myra", "Dhruv", "Tara", "Ishaan", "Anika", "Pranav", "Niharika", "Shaurya", "Meera",
        "Yash", "Tanvi", "Karthik", "Sneha", "Devansh", "Pooja", "Nikhil", "Shreya", "Harsh", "Aditi",
        "Rishabh", "Nandini", "Varun", "Aishwarya", "Kunal", "Zoya", "Gaurav", "Ira", "Omkar", "Lavanya",
        "Manav", "Chhavi", "Tejas", "Suhani", "Parth", "Bhavya", "Ayush", "Kriti", "Vedant", "Manya"
    )

    private val lastNames = listOf(
        "Sharma", "Nair", "Kulkarni", "Verma", "Mehta", "Rao", "Iyer", "Joshi", "Deshmukh", "Menon",
        "Patel", "Reddy", "Gupta", "Kapoor", "Sinha", "Bhat", "Hegde", "Shetty", "Gowda", "Deshpande",
        "Malhotra", "Krishnan", "Chatterjee", "Banerjee", "Bose", "Chopra", "Khanna", "Bansal", "Saxena", "Mishra"
    )

    private val parentFirstNames = listOf(
        "Rajesh", "Meera", "Suresh", "Vikram", "Neha", "Prakash", "Lakshmi", "Deepak", "Kavita", "Arvind",
        "Harish", "Aparna", "Manjunath", "Ramesh", "Sunita", "Ashok", "Priya", "Anand", "Rekha", "Sanjay",
        "Nitin", "Geeta", "Mahesh", "Shobha", "Vinod", "Radha", "Girish", "Seema", "Rakesh", "Usha"
    )

    private fun buildStudents(): List<Student> {
        val students = mutableListOf<Student>()
        val usedNames = mutableSetOf<String>()
        var globalIdx = 1

        batches.forEachIndexed { bIdx, batch ->
            for (i in 0 until 30) {
                var fIdx = (bIdx * 17 + i * 7) % firstNames.size
                var lIdx = (bIdx * 11 + i * 5) % lastNames.size
                var fullName = "${firstNames[fIdx]} ${lastNames[lIdx]}"

                var attempts = 0
                while (usedNames.contains(fullName) && attempts < 200) {
                    fIdx = (fIdx + 1) % firstNames.size
                    if (attempts % firstNames.size == 0) {
                        lIdx = (lIdx + 1) % lastNames.size
                    }
                    fullName = "${firstNames[fIdx]} ${lastNames[lIdx]}"
                    attempts += 1
                }
                usedNames.add(fullName)

                val parentFirst = parentFirstNames[(bIdx * 7 + i * 3) % parentFirstNames.size]
                val lastName = fullName.substringAfter(' ')
                val numCode = 100 + globalIdx
                val phoneSuffix = (11200 + globalIdx).toString().padStart(5, '0')
                val day = ((i % 20) + 5).toString().padStart(2, '0')

                students.add(
                    Student(
                        id = "STU-$numCode",
                        name = fullName,
                        batchId = batch.id,
                        password = "98450$phoneSuffix",
                        parentName = "$parentFirst $lastName",
                        phone = "+91 98450 $phoneSuffix",
                        joinedDate = "2026-04-$day"
                    )
                )
                globalIdx += 1
            }
        }
        return students
    }

    private val staff = listOf(
        StaffMember("STF-01", "Dr. Raghavendra Bhat", "Senior Mathematics Faculty", "Mathematics"),
        StaffMember("STF-02", "Prof. Sunita Krishnan", "Physics Lead Faculty", "Physics"),
        StaffMember("STF-03", "Ms. Priya Malhotra", "Chemistry Faculty", "Chemistry"),
        StaffMember("STF-04", "Mr. Karthik Hegde", "Biology & Lab Coordinator", "Biology"),
        StaffMember("STF-05", "Mrs. Nandini Kapoor", "Academic Coordinator & Admin", "Administration")
    )

    private fun buildWeeklyScores(students: List<Student>): List<WeeklyTestScore> {
        val scores = mutableListOf<WeeklyTestScore>()
        val topicMap = mapOf(
            "Class 10 CBSE" to mapOf(
                1 to "Quadratic Equations & Roots",
                2 to "Chemical Reactions & Equations",
                3 to "Light: Reflection & Refraction",
                4 to "Life Processes & Circulation"
            ),
            "Class 10 ICSE" to mapOf(
                1 to "GST, Banking & Quadratic Equations",
                2 to "Periodic Properties & Bonding",
                3 to "Force, Work & Calorimetry",
                4 to "Transpiration & Photosynthesis"
            ),
            "Class 9 CBSE" to mapOf(
                1 to "Polynomials & Number Systems",
                2 to "Atoms, Molecules & Matter",
                3 to "Laws of Motion & Gravitation",
                4 to "Cell Organelles & Tissues"
            )
        )
        val maxMatrix = mapOf(1 to 20.0, 2 to 25.0, 3 to 30.0, 4 to 25.0)
        val batchClassLookup = batches.associate { it.id to it.className }
        val months = listOf("2026-11" to -0.04, "2026-12" to 0.0)

        for ((monthKey, offset) in months) {
            students.forEachIndexed { stIdx, student ->
                val className = batchClassLookup[student.batchId] ?: "Class 10 CBSE"
                val base = 0.72 + ((stIdx * 7) % 23) * 0.01

                for (week in InstituteConfig.WEEKS) {
                    val subject = InstituteConfig.WEEKLY_SUBJECT_SCHEDULE[week] ?: "Mathematics"
                    val testTitle = topicMap[className]?.get(week) ?: "Week $week Test"
                    val maxMarks = maxMatrix[week] ?: 25.0
                    val isAbsent =
                        (stIdx % 19 == 4 && monthKey == "2026-12" && week == 2) ||
                            (stIdx % 23 == 8 && monthKey == "2026-11" && week == 1)

                    val jitter = (((week * 3 + stIdx) % 7) - 3) * 0.015
                    val ratio = min(0.98, max(0.55, base + offset + jitter))
                    val marksScored = if (isAbsent) null else (maxMarks * ratio).roundToInt().toDouble()
                    val dayStr = (week * 6).toString().padStart(2, '0')

                    scores.add(
                        WeeklyTestScore(
                            id = "${student.batchId}_${monthKey}_${week}_${student.id}",
                            studentId = student.id,
                            batchId = student.batchId,
                            subject = subject,
                            month = monthKey,
                            week = week,
                            testTitle = testTitle,
                            maxMarks = maxMarks,
                            marksScored = marksScored,
                            isAbsent = isAbsent,
                            updatedAt = "$monthKey-${dayStr}T10:30:00Z"
                        )
                    )
                }
            }
        }
        return scores
    }

    private fun buildStudentAttendance(students: List<Student>): List<StudentAttendanceRecord> {
        val records = mutableListOf<StudentAttendanceRecord>()
        val novDays = listOf(
            "2026-11-02", "2026-11-04", "2026-11-06", "2026-11-09", "2026-11-11",
            "2026-11-13", "2026-11-16", "2026-11-18", "2026-11-20"
        )
        val decDays = listOf(
            "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
            "2026-12-07", "2026-12-08", "2026-12-09"
        )
        val allDays = novDays + decDays
        allDays.forEachIndexed { dIdx, date ->
            students.forEachIndexed { stIdx, st ->
                val seed = (dIdx * 7 + stIdx * 3) % 19
                val status = when (seed) {
                    0 -> StudentAttendanceStatus.ABSENT
                    5 -> StudentAttendanceStatus.LATE
                    else -> StudentAttendanceStatus.PRESENT
                }
                records.add(
                    StudentAttendanceRecord(
                        id = "${st.batchId}_${date}_${st.id}",
                        studentId = st.id,
                        batchId = st.batchId,
                        date = date,
                        status = status
                    )
                )
            }
        }
        return records
    }

    private fun buildStaffAttendance(): List<StaffAttendanceRecord> {
        val records = mutableListOf<StaffAttendanceRecord>()
        val decDays = listOf(
            "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
            "2026-12-07", "2026-12-08", "2026-12-09"
        )
        for (date in decDays) {
            for (member in staff) {
                var status = StaffAttendanceStatus.PRESENT
                var remarks = ""
                if (date == "2026-12-09" && member.id == "STF-04") {
                    status = StaffAttendanceStatus.HALF_DAY
                    remarks = "Morning biology lab review; afternoon leave"
                } else if (date == "2026-12-08" && member.id == "STF-03") {
                    status = StaffAttendanceStatus.ABSENT
                    remarks = "Medical leave"
                }
                records.add(
                    StaffAttendanceRecord(
                        id = "${date}_${member.id}",
                        staffId = member.id,
                        date = date,
                        status = status,
                        remarks = remarks
                    )
                )
            }
        }
        return records
    }

    private val materials = listOf(
        StudyMaterial(
            id = "MAT-001",
            title = "Quadratic Equations — Discriminant & Roots Formula Sheet",
            className = "Class 10 CBSE",
            subject = "Mathematics",
            week = 1,
            fileType = MaterialFileType.PDF,
            uploadDate = "2026-12-01",
            summary = "Complete derivation of the quadratic formula, nature of roots table, and 12 solved CBSE board problems.",
            contentBody = "1. Standard Form: ax² + bx + c = 0 (a ≠ 0)\n2. Discriminant (D) = b² - 4ac\n   - D > 0: Two distinct real roots\n   - D = 0: Two equal real roots (x = -b / 2a)\n   - D < 0: No real roots\n\nPractice Set:\nQ1. Find k so that 2x² + kx + 3 = 0 has two equal real roots.\nQ2. A train travels 360 km at uniform speed. If the speed had been 5 km/h more, it would take 1 hour less. Find the original speed.",
            uploadedBy = "Dr. Raghavendra Bhat"
        ),
        StudyMaterial(
            id = "MAT-002",
            title = "Light: Reflection, Ray Diagrams & Mirror Formula Notes",
            className = "Class 10 CBSE",
            subject = "Physics",
            week = 1,
            fileType = MaterialFileType.DOC,
            uploadDate = "2026-12-02",
            summary = "Sign conventions for spherical mirrors, magnification rules, and all 6 concave mirror ray positions.",
            contentBody = "New Cartesian Sign Convention:\n• Object is always placed to the left of the mirror.\n• All distances parallel to principal axis are measured from pole P.\n• Mirror Formula: 1/v + 1/u = 1/f\n• Magnification: m = h'/h = -v/u\n\nRefraction & Snell's Law:\n• sin(i) / sin(r) = constant (n₂₁)\n• Lens Formula: 1/v - 1/u = 1/f\n• Power of lens P = 1/f (in metres), unit: Dioptre (D).",
            uploadedBy = "Prof. Sunita Krishnan"
        ),
        StudyMaterial(
            id = "MAT-003",
            title = "Carbon & Its Compounds — Functional Groups & Homologous Series",
            className = "Class 10 CBSE",
            subject = "Chemistry",
            week = 3,
            fileType = MaterialFileType.WORKSHEET,
            uploadDate = "2026-12-06",
            summary = "IUPAC nomenclature rules, covalent bonding in hydrocarbons, and esterification reactions worksheet.",
            contentBody = "Homologous Series General Formulas:\n• Alkanes: CₙH₂ₙ₊₂\n• Alkenes: CₙH₂ₙ\n• Alkynes: CₙH₂ₙ₋₂\n\nWorksheet Questions:\n1. Draw electron-dot structures for ethanoic acid and propanone.\n2. Distinguish between addition and substitution reactions with balanced chemical equations.",
            uploadedBy = "Ms. Priya Malhotra"
        ),
        StudyMaterial(
            id = "MAT-004",
            title = "Life Processes — Nutrition, Respiration & Nephron Diagrams",
            className = "Class 10 CBSE",
            subject = "Biology",
            week = 2,
            fileType = MaterialFileType.PDF,
            uploadDate = "2026-12-04",
            summary = "Labeled diagrams of human heart, double circulation pathway, and aerobic vs anaerobic breakdown.",
            contentBody = "Key Biology Concepts:\n1. Photosynthesis Equation: 6CO₂ + 12H₂O -> C₆H₁₂O₆ + 6O₂ + 6H₂O (in sunlight + chlorophyll)\n2. Double Circulation separates oxygenated and deoxygenated blood efficiently.\n3. Nephron filtration steps: Glomerular filtration, selective reabsorption, tubular secretion.",
            uploadedBy = "Mr. Karthik Hegde"
        ),
        StudyMaterial(
            id = "MAT-005",
            title = "GST, Banking & Recurring Deposit Sums (ICSE Board Pack)",
            className = "Class 10 ICSE",
            subject = "Mathematics",
            week = 1,
            fileType = MaterialFileType.WORKSHEET,
            uploadDate = "2026-12-02",
            summary = "ICSE-pattern commercial mathematics worksheet with step-by-step maturity value formulas.",
            contentBody = "Recurring Deposit Maturity Formula:\n• Interest I = P × [n(n + 1) / (2 × 12)] × (r / 100)\n• Maturity Value MV = P × n + I\n\nPractice Problems:\n1. Calculate intra-state CGST and SGST on an article listed at ₹4,500 at 18% GST.\n2. Find the rate of interest if ₹800/month deposited for 18 months yields ₹15,540.",
            uploadedBy = "Dr. Raghavendra Bhat"
        ),
        StudyMaterial(
            id = "MAT-006",
            title = "Calorimetry, Specific Heat & Latent Heat Numericals (ICSE)",
            className = "Class 10 ICSE",
            subject = "Physics",
            week = 2,
            fileType = MaterialFileType.PDF,
            uploadDate = "2026-12-04",
            summary = "Principle of mixtures, heating curve of ice to steam, and high-yield ICSE numerical derivations.",
            contentBody = "Heat Equations:\n• Q = m × c × Δt (Temperature change)\n• Q = m × L (Phase change at constant temperature)\n• Principle of Calorimetry: Heat lost by hot body = Heat gained by cold body.",
            uploadedBy = "Prof. Sunita Krishnan"
        ),
        StudyMaterial(
            id = "MAT-007",
            title = "Mole Concept, Avogadro’s Law & Empirical Formula Notes (ICSE)",
            className = "Class 10 ICSE",
            subject = "Chemistry",
            week = 3,
            fileType = MaterialFileType.DOC,
            uploadDate = "2026-12-05",
            summary = "Vapour density to molecular weight relation, percentage composition, and stoichiometric ratios.",
            contentBody = "Core ICSE Formulas:\n• Molecular Mass = 2 × Vapour Density\n• 1 Mole at STP occupies 22.4 litres\n• Empirical Formula × n = Molecular Formula",
            uploadedBy = "Ms. Priya Malhotra"
        ),
        StudyMaterial(
            id = "MAT-008",
            title = "Transpiration, Photosynthesis & Guard Cell Mechanism (ICSE)",
            className = "Class 10 ICSE",
            subject = "Biology",
            week = 4,
            fileType = MaterialFileType.PDF,
            uploadDate = "2026-12-07",
            summary = "Ganong’s potometer experiments, light-dependent vs dark reactions, and stomatal opening physiology.",
            contentBody = "1. Light Reaction occurs in thylakoids (photolysis of water).\n2. Dark Reaction (Calvin Cycle) occurs in stroma of chloroplast.\n3. Potometer measures rate of water uptake proportional to transpiration.",
            uploadedBy = "Mr. Karthik Hegde"
        ),
        StudyMaterial(
            id = "MAT-009",
            title = "Polynomials — Algebraic Identities & Remainder Theorem",
            className = "Class 9 CBSE",
            subject = "Mathematics",
            week = 2,
            fileType = MaterialFileType.PDF,
            uploadDate = "2026-12-03",
            summary = "Factor theorem step-by-step examples and cubic polynomial factorization guide for Class 9.",
            contentBody = "Core Identities:\n1. (x + y + z)² = x² + y² + z² + 2xy + 2yz + 2zx\n2. (x + y)³ = x³ + y³ + 3xy(x + y)\n3. x³ + y³ + z³ - 3xyz = (x + y + z)(x² + y² + z² - xy - yz - zx)\n\nWorked Example:\nFactorize x³ - 23x² + 142x - 120 using trial root x = 1 and long division.",
            uploadedBy = "Dr. Raghavendra Bhat"
        ),
        StudyMaterial(
            id = "MAT-010",
            title = "Newton’s Laws of Motion & Momentum Conservation",
            className = "Class 9 CBSE",
            subject = "Physics",
            week = 2,
            fileType = MaterialFileType.DOC,
            uploadDate = "2026-12-04",
            summary = "Conceptual notes on inertia, F = ma derivations, recoil velocity problems, and free-body diagrams.",
            contentBody = "1. First Law (Inertia): A body continues in its state of rest or uniform motion unless acted on by an unbalanced external force.\n2. Second Law: Rate of change of momentum is proportional to applied force. F = m(v - u)/t = ma.\n3. Third Law: Every action has an equal and opposite reaction acting on two different bodies.\n\nConservation of Momentum:\nm₁u₁ + m₂u₂ = m₁v₁ + m₂v₂",
            uploadedBy = "Prof. Sunita Krishnan"
        ),
        StudyMaterial(
            id = "MAT-011",
            title = "Atoms, Molecules & Mole Numericals Worksheet",
            className = "Class 9 CBSE",
            subject = "Chemistry",
            week = 3,
            fileType = MaterialFileType.WORKSHEET,
            uploadDate = "2026-12-06",
            summary = "Laws of chemical combination, criss-cross valency formulas, and molar mass calculations.",
            contentBody = "Key Rules:\n• Law of Conservation of Mass & Law of Constant Proportions\n• Avogadro Number Nₐ = 6.022 × 10²³\n• Number of moles n = Given Mass / Molar Mass",
            uploadedBy = "Ms. Priya Malhotra"
        ),
        StudyMaterial(
            id = "MAT-012",
            title = "Cell Organelles & Plant vs Animal Tissues Summary",
            className = "Class 9 CBSE",
            subject = "Biology",
            week = 1,
            fileType = MaterialFileType.PDF,
            uploadDate = "2026-12-02",
            summary = "Mitochondria, Golgi apparatus, meristematic tissues, and xylem vs phloem comparisons.",
            contentBody = "Cell Organelle Highlights:\n• Mitochondria: ATP synthesis (powerhouse of cell)\n• Lysosomes: Intracellular digestion\n• Meristematic Tissues: Apical, Lateral, Intercalary.",
            uploadedBy = "Mr. Karthik Hegde"
        )
    )

    private val registrations = listOf(
        RegistrationInquiry(
            id = "REG-201",
            fullName = "Devansh Nair",
            parentName = "Harish Nair",
            phone = "+91 98451 77810",
            currentGrade = "Class 10 CBSE",
            targetBatchId = "batch-10-cbse-a",
            subjectsInterested = listOf("Mathematics", "Physics"),
            expectedJoiningDate = "2026-12-15",
            status = InquiryStatus.DEMO_SCHEDULED,
            remarks = "Scheduled Mathematics trial class on Thursday 4:30 PM.",
            createdAt = "2026-12-06"
        ),
        RegistrationInquiry(
            id = "REG-202",
            fullName = "Tanvi Deshpande",
            parentName = "Aparna Deshpande",
            phone = "+91 98451 77824",
            currentGrade = "Class 9 CBSE",
            targetBatchId = "batch-9-cbse-a",
            subjectsInterested = listOf("Mathematics", "Physics", "Chemistry", "Biology"),
            expectedJoiningDate = "2026-12-12",
            status = InquiryStatus.FEE_PENDING,
            remarks = "Parents reviewed syllabus; registration fee installment due Friday.",
            createdAt = "2026-12-04"
        ),
        RegistrationInquiry(
            id = "REG-203",
            fullName = "Pranav Gowda",
            parentName = "Manjunath Gowda",
            phone = "+91 98451 77839",
            currentGrade = "Class 10 ICSE",
            targetBatchId = "batch-10-icse-a",
            subjectsInterested = listOf("Physics", "Chemistry"),
            expectedJoiningDate = "2026-12-18",
            status = InquiryStatus.NEW_INQUIRY,
            remarks = "Looking for ICSE board revision and weekly mock tests.",
            createdAt = "2026-12-08"
        ),
        RegistrationInquiry(
            id = "REG-204",
            fullName = "Niharika Shetty",
            parentName = "Ramesh Shetty",
            phone = "+91 98451 77855",
            currentGrade = "Class 10 CBSE",
            targetBatchId = "batch-10-cbse-b",
            subjectsInterested = listOf("Chemistry", "Biology"),
            expectedJoiningDate = "2026-12-10",
            status = InquiryStatus.NEW_INQUIRY,
            remarks = "Referred by parent community; requested evening batch timing.",
            createdAt = "2026-12-09"
        )
    )

    fun createInitialAcademicData(): AcademicDataState {
        val students = buildStudents()
        return AcademicDataState(
            version = 4,
            batches = batches,
            students = students,
            staff = staff,
            studentAttendance = buildStudentAttendance(students),
            staffAttendance = buildStaffAttendance(),
            weeklyScores = buildWeeklyScores(students),
            materials = materials,
            registrations = registrations
        )
    }
}
