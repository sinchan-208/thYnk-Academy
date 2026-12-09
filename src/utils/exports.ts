import jsPDF from 'jspdf';
import autoTable from 'jspdf-autotable';
import * as XLSX from 'xlsx';
import {
  AlignmentType,
  BorderStyle,
  Document,
  HeadingLevel,
  Packer,
  Paragraph,
  Table,
  TableCell,
  TableRow,
  TextRun,
  WidthType,
} from 'docx';
import { INSTITUTE_NAME, INSTITUTE_SUBTITLE } from '../config/institute';
import type {
  RegistrationInquiry,
  StaffAttendanceRecord,
  StaffMember,
  Student,
  StudentAttendanceRecord,
} from '../types/academic';
import type {
  StudentAttendanceSummary,
  StudentMonthlyPerformance,
} from './calculations';

function triggerBlobDownload(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function formattedTimestamp(): string {
  return new Date().toLocaleString('en-IN', {
    year: 'numeric',
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function slugify(input: string): string {
  return input
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_|_$/g, '');
}

function addPdfHeader(doc: jsPDF, title: string, subtitle: string): number {
  doc.setFillColor(205, 0, 70); // #CD0046
  doc.rect(0, 0, doc.internal.pageSize.getWidth(), 28, 'F');
  doc.setTextColor(255, 255, 255);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(15);
  doc.text(INSTITUTE_NAME, 14, 12);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(9);
  doc.text(INSTITUTE_SUBTITLE, 14, 18);
  doc.text(`Generated: ${formattedTimestamp()}`, doc.internal.pageSize.getWidth() - 14, 18, {
    align: 'right',
  });

  doc.setTextColor(15, 23, 42);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(13);
  doc.text(title, 14, 38);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(9.5);
  doc.setTextColor(71, 85, 105);
  doc.text(subtitle, 14, 44);
  return 50;
}

async function buildDocxTableDocument(
  reportTitle: string,
  metaLine: string,
  headers: string[],
  rows: Array<Array<string | number>>
): Promise<Blob> {
  const headerRow = new TableRow({
    tableHeader: true,
    children: headers.map(
      (h) =>
        new TableCell({
          shading: { fill: 'CD0046' },
          children: [
            new Paragraph({
              children: [new TextRun({ text: h, bold: true, color: 'FFFFFF', size: 19 })],
            }),
          ],
        })
    ),
  });

  const bodyRows = rows.map(
    (row) =>
      new TableRow({
        children: row.map(
          (cell) =>
            new TableCell({
              borders: {
                top: { style: BorderStyle.SINGLE, size: 1, color: 'CBD5E1' },
                bottom: { style: BorderStyle.SINGLE, size: 1, color: 'CBD5E1' },
                left: { style: BorderStyle.SINGLE, size: 1, color: 'CBD5E1' },
                right: { style: BorderStyle.SINGLE, size: 1, color: 'CBD5E1' },
              },
              children: [
                new Paragraph({
                  children: [new TextRun({ text: String(cell), size: 19, color: '0F172A' })],
                }),
              ],
            })
        ),
      })
  );

  const doc = new Document({
    sections: [
      {
        children: [
          new Paragraph({
            heading: HeadingLevel.HEADING_1,
            children: [
              new TextRun({
                text: INSTITUTE_NAME,
                bold: true,
                color: 'CD0046',
                size: 32,
              }),
            ],
          }),
          new Paragraph({
            children: [
              new TextRun({
                text: `${INSTITUTE_SUBTITLE} · Generated ${formattedTimestamp()}`,
                color: '475569',
                size: 18,
              }),
            ],
            spacing: { after: 200 },
          }),
          new Paragraph({
            heading: HeadingLevel.HEADING_2,
            children: [new TextRun({ text: reportTitle, bold: true, size: 24, color: '0F172A' })],
          }),
          new Paragraph({
            children: [new TextRun({ text: metaLine, size: 20, color: '334155' })],
            spacing: { after: 240 },
          }),
          new Table({
            width: { size: 100, type: WidthType.PERCENTAGE },
            rows: [headerRow, ...bodyRows],
          }),
          new Paragraph({
            alignment: AlignmentType.RIGHT,
            spacing: { before: 280 },
            children: [
              new TextRun({
                text: `Official Record — ${INSTITUTE_NAME}`,
                italics: true,
                size: 17,
                color: '64748B',
              }),
            ],
          }),
        ],
      },
    ],
  });

  return Packer.toBlob(doc);
}

// 1. Academic Performance Report Exports (PDF / XLSX / DOCX)
export interface AcademicExportRow {
  performance: StudentMonthlyPerformance;
  attendance: StudentAttendanceSummary;
}

export function exportAcademicReportPDF(
  rows: AcademicExportRow[],
  batchName: string,
  subject: string,
  monthLabel: string
): void {
  const isAll = subject === 'ALL';
  const subjectHeading = isAll ? 'Monthly 4-Test Schedule (Math, Chem, Phys, Bio)' : subject;
  const weekHeads = isAll
    ? ['W1 (Math)', 'W2 (Chem)', 'W3 (Phys)', 'W4 (Bio)']
    : ['Week 1', 'Week 2', 'Week 3', 'Week 4'];

  const doc = new jsPDF({ orientation: 'landscape' });
  const startY = addPdfHeader(
    doc,
    `Academic Performance & Attendance Report — ${subjectHeading}`,
    `Batch: ${batchName}  |  Month: ${monthLabel}  |  Students: ${rows.length}`
  );

  autoTable(doc, {
    startY,
    head: [
      [
        'Student Name',
        ...weekHeads,
        'Monthly Total',
        '4-Test Avg',
        'Monthly %',
        'Attendance',
      ],
    ],
    body: rows.map(({ performance: p, attendance: a }) => [
      p.studentName,
      p.weeks[0].displayText,
      p.weeks[1].displayText,
      p.weeks[2].displayText,
      p.weeks[3].displayText,
      `${p.monthlyTotalScored} / ${p.monthlyTotalMax}`,
      `${p.monthlyAverageMarks}`,
      `${p.monthlyPercentage.toFixed(2)}%`,
      `${a.daysPresent + a.daysLate}/${a.totalWorkingDays} (${a.attendancePercentage.toFixed(1)}%)`,
    ]),
    styles: { fontSize: 9, cellPadding: 3 },
    headStyles: { fillColor: [205, 0, 70], textColor: 255, fontStyle: 'bold' },
    alternateRowStyles: { fillColor: [248, 250, 252] },
  });

  doc.save(`${slugify(batchName)}_${slugify(isAll ? 'monthly_all_subjects' : subject)}_${slugify(monthLabel)}_report.pdf`);
}

export function exportAcademicReportExcel(
  rows: AcademicExportRow[],
  batchName: string,
  subject: string,
  monthLabel: string
): void {
  const isAll = subject === 'ALL';
  const subjectHeading = isAll ? 'Monthly 4-Test Schedule (Math, Chem, Phys, Bio)' : subject;
  const weekHeads = isAll
    ? ['Week 1 (Math)', 'Week 2 (Chem)', 'Week 3 (Phys)', 'Week 4 (Bio)']
    : ['Week 1', 'Week 2', 'Week 3', 'Week 4'];

  const sheetRows = [
    [INSTITUTE_NAME, INSTITUTE_SUBTITLE],
    ['Academic Performance & Attendance Report'],
    ['Batch', batchName, 'Schedule', subjectHeading, 'Month', monthLabel, 'Exported', formattedTimestamp()],
    [],
    [
      'Student Name',
      ...weekHeads,
      'Total Scored',
      'Total Max',
      '4-Test Avg Marks',
      'Monthly Percentage (%)',
      'Days Attended',
      'Total Working Days',
      'Attendance (%)',
    ],
    ...rows.map(({ performance: p, attendance: a }) => [
      p.studentName,
      p.weeks[0].displayText,
      p.weeks[1].displayText,
      p.weeks[2].displayText,
      p.weeks[3].displayText,
      p.monthlyTotalScored,
      p.monthlyTotalMax,
      p.monthlyAverageMarks,
      p.monthlyPercentage,
      a.daysPresent + a.daysLate,
      a.totalWorkingDays,
      a.attendancePercentage,
    ]),
  ];

  const ws = XLSX.utils.aoa_to_sheet(sheetRows);
  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, 'Academic Report');
  XLSX.writeFile(wb, `${slugify(batchName)}_${slugify(isAll ? 'monthly_all_subjects' : subject)}_${slugify(monthLabel)}_report.xlsx`);
}

export async function exportAcademicReportWord(
  rows: AcademicExportRow[],
  batchName: string,
  subject: string,
  monthLabel: string
): Promise<void> {
  const isAll = subject === 'ALL';
  const subjectHeading = isAll ? 'Monthly 4-Test Schedule (Math, Chem, Phys, Bio)' : subject;
  const weekHeads = isAll
    ? ['W1 (Math)', 'W2 (Chem)', 'W3 (Phys)', 'W4 (Bio)']
    : ['W1', 'W2', 'W3', 'W4'];

  const blob = await buildDocxTableDocument(
    `Academic Performance Report — ${subjectHeading}`,
    `Batch: ${batchName} · Month: ${monthLabel} · Total Students: ${rows.length}`,
    [
      'Student Name',
      ...weekHeads,
      'Total',
      '4-Test Avg',
      'Monthly %',
      'Attendance',
    ],
    rows.map(({ performance: p, attendance: a }) => [
      p.studentName,
      p.weeks[0].displayText,
      p.weeks[1].displayText,
      p.weeks[2].displayText,
      p.weeks[3].displayText,
      `${p.monthlyTotalScored}/${p.monthlyTotalMax}`,
      `${p.monthlyAverageMarks}`,
      `${p.monthlyPercentage.toFixed(2)}%`,
      `${a.daysPresent + a.daysLate}/${a.totalWorkingDays} (${a.attendancePercentage.toFixed(1)}%)`,
    ])
  );
  triggerBlobDownload(blob, `${slugify(batchName)}_${slugify(isAll ? 'monthly_all_subjects' : subject)}_${slugify(monthLabel)}_report.docx`);
}

// 2. Student Personal Report Card PDF
export function exportStudentReportCardPDF(
  student: Student,
  batchName: string,
  monthLabel: string,
  performance: StudentMonthlyPerformance,
  attendance: StudentAttendanceSummary
): void {
  const doc = new jsPDF();
  const startY = addPdfHeader(
    doc,
    `Student Academic Report Card — ${monthLabel}`,
    `${student.name}  |  Batch: ${batchName}  |  Guardian: ${student.parentName}`
  );

  autoTable(doc, {
    startY,
    head: [['Week', 'Subject', 'Test Topic', 'Max Marks', 'Marks Scored', 'Percentage']],
    body: performance.weeks.map((w) => [
      `Week ${w.week}`,
      w.subject,
      w.testTitle,
      w.hasRecord ? String(w.maxMarks) : '—',
      w.isAbsent ? 'Absent' : w.hasRecord ? String(w.marksScored) : '—',
      w.hasRecord
        ? `${((w.marksScored / Math.max(1, w.maxMarks)) * 100).toFixed(2)}%`
        : '—',
    ]),
    styles: { fontSize: 9.5, cellPadding: 3.5 },
    headStyles: { fillColor: [205, 0, 70], textColor: 255, fontStyle: 'bold' },
  });

  const finalY = (doc as unknown as { lastAutoTable?: { finalY?: number } }).lastAutoTable?.finalY ?? 120;
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(11);
  doc.setTextColor(15, 23, 42);
  doc.text(`Monthly Score Summary (${monthLabel})`, 14, finalY + 14);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(10);
  doc.text(
    `Monthly Total: ${performance.monthlyTotalScored}/${performance.monthlyTotalMax}  |  4-Test Average: ${performance.monthlyAverageMarks}  |  Monthly %: ${performance.monthlyPercentage.toFixed(2)}%`,
    14,
    finalY + 22
  );

  doc.setFont('helvetica', 'bold');
  doc.setFontSize(11);
  doc.text(`Attendance Summary (${monthLabel})`, 14, finalY + 34);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(10);
  doc.text(
    `Present: ${attendance.daysPresent}  |  Late: ${attendance.daysLate}  |  Absent: ${attendance.daysAbsent}  |  Working Days: ${attendance.totalWorkingDays}  |  Rate: ${attendance.attendancePercentage.toFixed(1)}%`,
    14,
    finalY + 42
  );

  doc.save(`${slugify(student.name)}_${slugify(monthLabel)}_report_card.pdf`);
}

// 3. Attendance Register Exports (Student + Staff)
export function exportStudentAttendancePDF(
  students: Student[],
  records: StudentAttendanceRecord[],
  batchName: string,
  date: string
): void {
  const doc = new jsPDF();
  const startY = addPdfHeader(
    doc,
    'Student Daily Attendance Register',
    `Batch: ${batchName}  |  Date: ${date}  |  Enrolled: ${students.length}`
  );

  autoTable(doc, {
    startY,
    head: [['Student Name', 'Parent / Guardian', 'Status']],
    body: students.map((st) => {
      const rec = records.find((r) => r.studentId === st.id && r.date === date);
      return [st.name, st.parentName, rec?.status ?? 'Unmarked'];
    }),
    styles: { fontSize: 10, cellPadding: 3.5 },
    headStyles: { fillColor: [205, 0, 70], textColor: 255 },
  });

  doc.save(`attendance_${slugify(batchName)}_${date}.pdf`);
}

export function exportStudentAttendanceExcel(
  students: Student[],
  records: StudentAttendanceRecord[],
  batchName: string,
  date: string
): void {
  const rows = [
    [INSTITUTE_NAME, 'Student Daily Attendance Register'],
    ['Batch', batchName, 'Date', date, 'Exported', formattedTimestamp()],
    [],
    ['Student Name', 'Parent / Guardian', 'Phone', 'Status'],
    ...students.map((st) => {
      const rec = records.find((r) => r.studentId === st.id && r.date === date);
      return [st.name, st.parentName, st.phone, rec?.status ?? 'Unmarked'];
    }),
  ];
  const ws = XLSX.utils.aoa_to_sheet(rows);
  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, 'Attendance');
  XLSX.writeFile(wb, `attendance_${slugify(batchName)}_${date}.xlsx`);
}

export async function exportStudentAttendanceWord(
  students: Student[],
  records: StudentAttendanceRecord[],
  batchName: string,
  date: string
): Promise<void> {
  const blob = await buildDocxTableDocument(
    'Student Daily Attendance Register',
    `Batch: ${batchName} · Date: ${date}`,
    ['Student Name', 'Parent / Guardian', 'Status'],
    students.map((st) => {
      const rec = records.find((r) => r.studentId === st.id && r.date === date);
      return [st.name, st.parentName, rec?.status ?? 'Unmarked'];
    })
  );
  triggerBlobDownload(blob, `attendance_${slugify(batchName)}_${date}.docx`);
}

export function exportStaffAttendancePDF(
  staff: StaffMember[],
  records: StaffAttendanceRecord[],
  date: string
): void {
  const doc = new jsPDF();
  const startY = addPdfHeader(
    doc,
    'Staff Daily Attendance Register',
    `Date: ${date}  |  Total Staff: ${staff.length}`
  );
  autoTable(doc, {
    startY,
    head: [['Staff ID', 'Name', 'Department', 'Role', 'Status', 'Remarks']],
    body: staff.map((m) => {
      const rec = records.find((r) => r.staffId === m.id && r.date === date);
      return [m.id, m.name, m.department, m.roleTitle, rec?.status ?? 'Unmarked', rec?.remarks ?? '—'];
    }),
    styles: { fontSize: 9.5, cellPadding: 3 },
    headStyles: { fillColor: [205, 0, 70], textColor: 255 },
  });
  doc.save(`staff_attendance_${date}.pdf`);
}

export function exportStaffAttendanceExcel(
  staff: StaffMember[],
  records: StaffAttendanceRecord[],
  date: string
): void {
  const rows = [
    [INSTITUTE_NAME, 'Staff Daily Attendance Register'],
    ['Date', date, 'Exported', formattedTimestamp()],
    [],
    ['Staff ID', 'Name', 'Department', 'Role', 'Status', 'Remarks'],
    ...staff.map((m) => {
      const rec = records.find((r) => r.staffId === m.id && r.date === date);
      return [m.id, m.name, m.department, m.roleTitle, rec?.status ?? 'Unmarked', rec?.remarks ?? ''];
    }),
  ];
  const ws = XLSX.utils.aoa_to_sheet(rows);
  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, 'Staff Attendance');
  XLSX.writeFile(wb, `staff_attendance_${date}.xlsx`);
}

export async function exportStaffAttendanceWord(
  staff: StaffMember[],
  records: StaffAttendanceRecord[],
  date: string
): Promise<void> {
  const blob = await buildDocxTableDocument(
    'Staff Daily Attendance Register',
    `Date: ${date}`,
    ['Staff ID', 'Name', 'Department', 'Status', 'Remarks'],
    staff.map((m) => {
      const rec = records.find((r) => r.staffId === m.id && r.date === date);
      return [m.id, m.name, m.department, rec?.status ?? 'Unmarked', rec?.remarks ?? '—'];
    })
  );
  triggerBlobDownload(blob, `staff_attendance_${date}.docx`);
}

// 4. Registrations List Exports
export function exportRegistrationsPDF(
  inquiries: RegistrationInquiry[],
  batchNameLookup: (id: string) => string
): void {
  const doc = new jsPDF({ orientation: 'landscape' });
  const startY = addPdfHeader(
    doc,
    'Upcoming Student Admissions & Registrations Tracker',
    `Total Records: ${inquiries.length}`
  );
  autoTable(doc, {
    startY,
    head: [['ID', 'Student Name', 'Parent', 'Phone', 'Grade', 'Target Batch', 'Subjects', 'Joining Date', 'Status', 'Remarks']],
    body: inquiries.map((inq) => [
      inq.id,
      inq.fullName,
      inq.parentName,
      inq.phone,
      inq.currentGrade,
      batchNameLookup(inq.targetBatchId),
      inq.subjectsInterested.join(', '),
      inq.expectedJoiningDate,
      inq.status,
      inq.remarks || '—',
    ]),
    styles: { fontSize: 8.5, cellPadding: 2.8 },
    headStyles: { fillColor: [205, 0, 70], textColor: 255 },
  });
  doc.save(`registrations_${new Date().toISOString().slice(0, 10)}.pdf`);
}

export function exportRegistrationsExcel(
  inquiries: RegistrationInquiry[],
  batchNameLookup: (id: string) => string
): void {
  const rows = [
    [INSTITUTE_NAME, 'Upcoming Student Admissions & Registrations Tracker'],
    ['Exported', formattedTimestamp(), 'Total Records', inquiries.length],
    [],
    ['Full Name', 'Parent/Guardian', 'Phone', 'Class', 'Target Batch', 'Subjects', 'Expected Joining', 'Status', 'Remarks'],
    ...inquiries.map((inq) => [
      inq.fullName,
      inq.parentName,
      inq.phone,
      inq.currentGrade,
      batchNameLookup(inq.targetBatchId),
      inq.subjectsInterested.join(', '),
      inq.expectedJoiningDate,
      inq.status,
      inq.remarks,
    ]),
  ];
  const ws = XLSX.utils.aoa_to_sheet(rows);
  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, 'Registrations');
  XLSX.writeFile(wb, `registrations_${new Date().toISOString().slice(0, 10)}.xlsx`);
}

export async function exportRegistrationsWord(
  inquiries: RegistrationInquiry[],
  batchNameLookup: (id: string) => string
): Promise<void> {
  const blob = await buildDocxTableDocument(
    'Upcoming Student Admissions & Registrations',
    `Total Inquiries: ${inquiries.length}`,
    ['ID', 'Student Name', 'Parent', 'Phone', 'Target Batch', 'Joining Date', 'Status'],
    inquiries.map((inq) => [
      inq.id,
      inq.fullName,
      inq.parentName,
      inq.phone,
      batchNameLookup(inq.targetBatchId),
      inq.expectedJoiningDate,
      inq.status,
    ])
  );
  triggerBlobDownload(blob, `registrations_${new Date().toISOString().slice(0, 10)}.docx`);
}
