import React, { useMemo, useState } from 'react';
import {
  ArrowRight,
  Eye,
  EyeOff,
  GraduationCap,
  Lock,
  ShieldCheck,
  UserCheck,
} from 'lucide-react';
import { DEMO_PUBLISHER_PIN, INSTITUTE_SUBTITLE } from '../config/institute';
import type { AuthSession, Batch, Student } from '../types/academic';
import { validateSixDigitPin, validateTenDigitPassword } from '../utils/calculations';
import { AcademicEmblem } from './AcademicEmblem';
import { InstituteWordmark } from './InstituteWordmark';

interface LoginScreenProps {
  batches: Batch[];
  students: Student[];
  onLogin: (session: AuthSession) => void;
}

export const LoginScreen: React.FC<LoginScreenProps> = ({
  batches,
  students,
  onLogin,
}) => {
  const [activeRoleTab, setActiveRoleTab] = useState<'publisher' | 'student'>('publisher');

  // Publisher state (6-digit PIN)
  const [pin, setPin] = useState('');
  const [pinError, setPinError] = useState('');

  // Student state (Select Batch + Student Name + 10-digit Password)
  const [selectedBatchId, setSelectedBatchId] = useState(batches[0]?.id ?? '');
  const batchStudents = useMemo(
    () => students.filter((s) => s.batchId === selectedBatchId),
    [students, selectedBatchId]
  );
  const [selectedStudentId, setSelectedStudentId] = useState(
    () => students.find((s) => s.batchId === (batches[0]?.id ?? ''))?.id ?? ''
  );
  const [studentPassword, setStudentPassword] = useState('');
  const [showStudentPassword, setShowStudentPassword] = useState(false);
  const [studentError, setStudentError] = useState('');

  const selectedStudent = useMemo(
    () => students.find((s) => s.id === selectedStudentId && s.batchId === selectedBatchId) ?? null,
    [students, selectedStudentId, selectedBatchId]
  );

  const activeDemoPassword = selectedStudent?.password ?? '9845011201';

  const handleBatchChange = (newBatchId: string) => {
    setSelectedBatchId(newBatchId);
    const first = students.find((s) => s.batchId === newBatchId);
    setSelectedStudentId(first?.id ?? '');
    setStudentPassword('');
    setStudentError('');
  };

  const handlePublisherSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const pinFormat = validateSixDigitPin(pin);
    if (!pinFormat.valid) {
      setPinError(pinFormat.error || 'Please enter a valid 6-digit PIN.');
      return;
    }
    if (pin.trim() !== DEMO_PUBLISHER_PIN) {
      setPinError('Incorrect 6-digit PIN. Please check the demo PIN and try again.');
      return;
    }
    setPinError('');
    onLogin({
      role: 'publisher',
      displayName: 'Academic Publisher',
    });
  };

  const handleStudentSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setStudentError('');

    const targetStudent = students.find(
      (s) => s.id === selectedStudentId && s.batchId === selectedBatchId
    );
    if (!targetStudent) {
      setStudentError('Please select a valid batch and student.');
      return;
    }

    const passwordFormat = validateTenDigitPassword(studentPassword);
    if (!passwordFormat.valid) {
      setStudentError(passwordFormat.error || 'Password must be exactly 10 digits.');
      return;
    }

    if (studentPassword.trim() !== targetStudent.password) {
      setStudentError('Incorrect 10-digit password for the selected student.');
      return;
    }

    const batch = batches.find((b) => b.id === targetStudent.batchId);
    onLogin({
      role: 'student',
      studentId: targetStudent.id,
      batchId: targetStudent.batchId,
      className: batch?.className ?? 'Class 10 CBSE',
      displayName: targetStudent.name,
    });
  };

  return (
    <div className="min-h-screen bg-[#f6f0d8] flex flex-col justify-center px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto w-full max-w-4xl grid grid-cols-1 lg:grid-cols-12 gap-8 items-stretch">
        {/* Left Institute Identity Panel */}
        <section className="lg:col-span-5 rounded-3xl bg-[#cd0046] p-7 sm:p-8 text-white flex flex-col justify-between shadow-lg">
          <div>
            <div className="flex items-center gap-3.5">
              <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-[#fffae5]/15 ring-1 ring-[#fffae5]/35 shrink-0">
                <AcademicEmblem size={32} variant="light" />
              </div>
              <div>
                <h1 className="text-2xl text-white leading-none">
                  <InstituteWordmark />
                </h1>
                <p className="text-xs font-semibold text-[#fffae5]">{INSTITUTE_SUBTITLE}</p>
              </div>
            </div>

            <h2 className="mt-8 font-display text-2xl sm:text-3xl font-bold leading-tight text-white">
              Unified Academic &amp; Attendance Workspace
            </h2>
            <p className="mt-3 text-sm leading-relaxed text-[#fffae5]">
              Track weekly assessments across Mathematics, Physics, Chemistry, and Biology, verify daily attendance, distribute class-wise worksheets, and manage student admissions from one mobile-ready portal.
            </p>
          </div>

          <div className="mt-8 pt-6 border-t border-[#fffae5]/25 grid grid-cols-2 gap-4 text-xs text-[#fffae5]">
            <div>
              <p className="font-semibold text-white">Active Batches</p>
              <p className="mt-0.5 font-mono-tabular">{batches.length} Class Batches</p>
            </div>
            <div>
              <p className="font-semibold text-white">Enrolled Roster</p>
              <p className="mt-0.5 font-mono-tabular">{students.length} Students</p>
            </div>
          </div>
        </section>

        {/* Right Role Login Card */}
        <section className="lg:col-span-7 rounded-3xl bg-[#fffae5] border border-slate-900/15 p-6 sm:p-8 flex flex-col justify-between shadow-md">
          <div>
            <div className="flex items-center justify-between gap-4">
              <div>
                <h2 className="font-display text-xl font-bold text-slate-900">Sign in to Portal</h2>
                <p className="mt-1 text-sm text-slate-700">
                  Choose your access role to continue
                </p>
              </div>
            </div>

            {/* Segmented Role Switcher */}
            <div
              role="tablist"
              aria-label="Login Role"
              className="mt-6 grid grid-cols-2 gap-1.5 rounded-xl bg-[#f4eed4] border border-slate-900/10 p-1.5"
            >
              <button
                type="button"
                role="tab"
                aria-selected={activeRoleTab === 'publisher'}
                onClick={() => {
                  setActiveRoleTab('publisher');
                  setPinError('');
                }}
                className={`flex items-center justify-center gap-1.5 sm:gap-2 rounded-lg px-2 sm:px-3 py-2.5 text-xs sm:text-sm font-semibold transition-colors min-h-[44px] whitespace-nowrap ${
                  activeRoleTab === 'publisher'
                    ? 'bg-[#cd0046] text-white shadow-xs'
                    : 'text-slate-800 hover:text-slate-950'
                }`}
              >
                <ShieldCheck className="w-4 h-4 shrink-0" aria-hidden="true" />
                Publisher / Teacher
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={activeRoleTab === 'student'}
                onClick={() => {
                  setActiveRoleTab('student');
                  setStudentError('');
                }}
                className={`flex items-center justify-center gap-1.5 sm:gap-2 rounded-lg px-2 sm:px-3 py-2.5 text-xs sm:text-sm font-semibold transition-colors min-h-[44px] whitespace-nowrap ${
                  activeRoleTab === 'student'
                    ? 'bg-[#cd0046] text-white shadow-xs'
                    : 'text-slate-800 hover:text-slate-950'
                }`}
              >
                <GraduationCap className="w-4 h-4 shrink-0" aria-hidden="true" />
                Student Portal
              </button>
            </div>

            {activeRoleTab === 'publisher' ? (
              <form onSubmit={handlePublisherSubmit} className="mt-6 space-y-5">
                <div className="rounded-2xl bg-[#f4eed4] border border-slate-900/10 p-4 text-xs text-slate-800 leading-relaxed">
                  Full administrative access to Dashboard analytics, Study Notes publishing, Attendance &amp; Weekly Marks entry, and Admissions tracker.
                </div>

                <div>
                  <label
                    htmlFor="publisher-pin"
                    className="block text-sm font-semibold text-slate-900"
                  >
                    Publisher 6-Digit Access PIN
                  </label>
                  <div className="mt-2 relative">
                    <Lock
                      className="w-4 h-4 text-slate-600 absolute left-3.5 top-1/2 -translate-y-1/2"
                      aria-hidden="true"
                    />
                    <input
                      id="publisher-pin"
                      type="password"
                      inputMode="numeric"
                      maxLength={6}
                      value={pin}
                      onChange={(e) => {
                        const digitsOnly = e.target.value.replace(/\D/g, '').slice(0, 6);
                        setPin(digitsOnly);
                        if (pinError) setPinError('');
                      }}
                      placeholder="Enter 6-digit PIN"
                      className="w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] pl-10 pr-4 py-3 text-base font-mono-tabular tracking-widest text-slate-900 placeholder:tracking-normal placeholder:font-sans placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none focus:ring-2 focus:ring-[#cd0046]/25 min-h-[48px]"
                    />
                  </div>
                  <div className="mt-2 flex items-center justify-between text-xs">
                    <span className="text-slate-700">
                      Demo PIN: <strong className="font-mono-tabular text-slate-950">{DEMO_PUBLISHER_PIN}</strong>
                    </span>
                    <button
                      type="button"
                      onClick={() => {
                        setPin(DEMO_PUBLISHER_PIN);
                        setPinError('');
                      }}
                      className="font-bold text-[#9e0036] hover:underline py-1"
                    >
                      Fill Demo PIN
                    </button>
                  </div>
                </div>

                {pinError && (
                  <p role="alert" className="text-sm font-semibold text-[#9e0036]">
                    {pinError}
                  </p>
                )}

                <button
                  type="submit"
                  className="w-full flex items-center justify-center gap-2 rounded-xl bg-[#cd0046] px-5 py-3.5 text-sm font-semibold text-white hover:bg-[#a60039] active:scale-[0.99] transition min-h-[48px]"
                >
                  <span>Unlock Publisher Dashboard</span>
                  <ArrowRight className="w-4 h-4" aria-hidden="true" />
                </button>
              </form>
            ) : (
              <form onSubmit={handleStudentSubmit} className="mt-6 space-y-4">
                <p className="text-xs font-medium text-slate-700">
                  Read-only access to your individual performance, personal attendance &amp; class notes
                </p>

                <div className="space-y-4">
                  <div>
                    <label
                      htmlFor="student-batch"
                      className="block text-sm font-semibold text-slate-900"
                    >
                      Select Batch
                    </label>
                    <select
                      id="student-batch"
                      value={selectedBatchId}
                      onChange={(e) => handleBatchChange(e.target.value)}
                      className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-3 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none focus:ring-2 focus:ring-[#cd0046]/25 min-h-[48px]"
                    >
                      {batches.map((b) => (
                        <option key={b.id} value={b.id}>
                          {b.name}
                        </option>
                      ))}
                    </select>
                  </div>

                  <div>
                    <label
                      htmlFor="student-select"
                      className="block text-sm font-semibold text-slate-900"
                    >
                      Student Name
                    </label>
                    <select
                      id="student-select"
                      value={selectedStudentId}
                      onChange={(e) => {
                        setSelectedStudentId(e.target.value);
                        setStudentPassword('');
                        setStudentError('');
                      }}
                      className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-3 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none focus:ring-2 focus:ring-[#cd0046]/25 min-h-[48px]"
                    >
                      {batchStudents.map((st) => (
                        <option key={st.id} value={st.id}>
                          {st.name}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                {/* 10-Digit Student Password */}
                <div>
                  <label
                    htmlFor="student-password"
                    className="block text-sm font-semibold text-slate-900"
                  >
                    Password (10 digits)
                  </label>
                  <div className="mt-1.5 relative">
                    <Lock
                      className="w-4 h-4 text-slate-600 absolute left-3.5 top-1/2 -translate-y-1/2"
                      aria-hidden="true"
                    />
                    <input
                      id="student-password"
                      type={showStudentPassword ? 'text' : 'password'}
                      inputMode="numeric"
                      maxLength={10}
                      value={studentPassword}
                      onChange={(e) => {
                        const digitsOnly = e.target.value.replace(/\D/g, '').slice(0, 10);
                        setStudentPassword(digitsOnly);
                        if (studentError) setStudentError('');
                      }}
                      placeholder="Enter 10-digit student password"
                      className="w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] pl-10 pr-11 py-3 text-sm font-mono-tabular tracking-wider text-slate-900 placeholder:tracking-normal placeholder:font-sans placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none focus:ring-2 focus:ring-[#cd0046]/25 min-h-[48px]"
                    />
                    <button
                      type="button"
                      onClick={() => setShowStudentPassword((v) => !v)}
                      aria-label={showStudentPassword ? 'Hide password' : 'Show password'}
                      className="absolute right-2.5 top-1/2 -translate-y-1/2 p-1.5 text-slate-600 hover:text-slate-900 rounded-lg"
                    >
                      {showStudentPassword ? (
                        <EyeOff className="w-4 h-4" />
                      ) : (
                        <Eye className="w-4 h-4" />
                      )}
                    </button>
                  </div>
                  <div className="mt-2 flex items-center justify-between text-xs gap-2">
                    <span className="text-slate-700">
                      Demo Password:{' '}
                      <strong className="font-mono-tabular text-slate-950">
                        {activeDemoPassword}
                      </strong>
                    </span>
                    <button
                      type="button"
                      onClick={() => {
                        setStudentPassword(activeDemoPassword);
                        setStudentError('');
                      }}
                      className="font-bold text-[#9e0036] hover:underline py-1 shrink-0"
                    >
                      Fill Demo Password
                    </button>
                  </div>
                </div>

                {studentError && (
                  <p role="alert" className="text-sm font-semibold text-[#9e0036]">
                    {studentError}
                  </p>
                )}

                <button
                  type="submit"
                  className="w-full flex items-center justify-center gap-2 rounded-xl bg-[#cd0046] px-5 py-3.5 text-sm font-semibold text-white hover:bg-[#a60039] active:scale-[0.99] transition min-h-[48px]"
                >
                  <UserCheck className="w-4 h-4" aria-hidden="true" />
                  <span>Open Student Portal</span>
                </button>
              </form>
            )}
          </div>

          <p className="mt-6 pt-4 border-t border-slate-900/15 text-xs text-slate-700">
            Data persists locally on your device for instant offline-ready operation.
          </p>
        </section>
      </div>
    </div>
  );
};
