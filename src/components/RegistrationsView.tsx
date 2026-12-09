import React, { useMemo, useState } from 'react';
import {
  CheckCircle2,
  Edit3,
  FileSpreadsheet,
  FileText,
  FileType2,
  Plus,
  Search,
  UserPlus,
  X,
} from 'lucide-react';
import { CLASS_NAMES, DEFAULT_SUBJECTS } from '../config/institute';
import type {
  AcademicDataState,
  InquiryStatus,
  RegistrationInquiry,
} from '../types/academic';
import { getBatchName } from '../utils/calculations';
import {
  exportRegistrationsExcel,
  exportRegistrationsPDF,
  exportRegistrationsWord,
} from '../utils/exports';

interface RegistrationsViewProps {
  data: AcademicDataState;
  onAddOrUpdateInquiry: (inquiry: RegistrationInquiry) => void;
  onConfirmAndEnroll: (inquiryId: string) => { password: string } | null;
}

const INQUIRY_STATUSES: InquiryStatus[] = [
  'New Inquiry',
  'Demo Class Scheduled',
  'Fee Pending',
  'Confirmed',
];

export const RegistrationsView: React.FC<RegistrationsViewProps> = ({
  data,
  onAddOrUpdateInquiry,
  onConfirmAndEnroll,
}) => {
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [batchFilter, setBatchFilter] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [enrollBanner, setEnrollBanner] = useState('');

  // Form fields
  const [fullName, setFullName] = useState('');
  const [parentName, setParentName] = useState('');
  const [phone, setPhone] = useState('');
  const [currentGrade, setCurrentGrade] = useState<string>(CLASS_NAMES[0]);
  const [targetBatchId, setTargetBatchId] = useState(data.batches[0]?.id ?? 'batch-10-cbse-a');
  const [subjectsInterested, setSubjectsInterested] = useState<string[]>([
    'Mathematics',
    'Physics',
  ]);
  const [expectedJoiningDate, setExpectedJoiningDate] = useState('2026-12-15');
  const [status, setStatus] = useState<InquiryStatus>('New Inquiry');
  const [remarks, setRemarks] = useState('');
  const [formError, setFormError] = useState('');

  const filteredInquiries = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return data.registrations
      .filter((inq) => {
        if (statusFilter !== 'ALL' && inq.status !== statusFilter) return false;
        if (batchFilter !== 'ALL' && inq.targetBatchId !== batchFilter) return false;
        if (q) {
          return (
            inq.fullName.toLowerCase().includes(q) ||
            inq.parentName.toLowerCase().includes(q) ||
            inq.phone.toLowerCase().includes(q)
          );
        }
        return true;
      })
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  }, [data.registrations, statusFilter, batchFilter, searchQuery]);

  const openNewForm = () => {
    setEditingId(null);
    setFullName('');
    setParentName('');
    setPhone('');
    setCurrentGrade(CLASS_NAMES[0]);
    setTargetBatchId(data.batches[0]?.id ?? 'batch-10-cbse-a');
    setSubjectsInterested(['Mathematics', 'Physics']);
    setExpectedJoiningDate('2026-12-15');
    setStatus('New Inquiry');
    setRemarks('');
    setFormError('');
    setFormOpen(true);
  };

  const openEditForm = (inq: RegistrationInquiry) => {
    setEditingId(inq.id);
    setFullName(inq.fullName);
    setParentName(inq.parentName);
    setPhone(inq.phone);
    setCurrentGrade(inq.currentGrade);
    setTargetBatchId(inq.targetBatchId);
    setSubjectsInterested(inq.subjectsInterested);
    setExpectedJoiningDate(inq.expectedJoiningDate);
    setStatus(inq.status);
    setRemarks(inq.remarks);
    setFormError('');
    setFormOpen(true);
  };

  const toggleSubject = (subj: string) => {
    setSubjectsInterested((prev) =>
      prev.includes(subj) ? prev.filter((s) => s !== subj) : [...prev, subj]
    );
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!fullName.trim() || !parentName.trim() || !phone.trim()) {
      setFormError('Full Name, Parent/Guardian Name, and Phone Number are required.');
      return;
    }
    if (subjectsInterested.length === 0) {
      setFormError('Select at least one subject of interest.');
      return;
    }

    const existing = editingId
      ? data.registrations.find((r) => r.id === editingId)
      : undefined;

    const record: RegistrationInquiry = {
      id: existing?.id ?? `REG-${Date.now().toString().slice(-4)}`,
      fullName: fullName.trim(),
      parentName: parentName.trim(),
      phone: phone.trim(),
      currentGrade: currentGrade.trim() || CLASS_NAMES[0],
      targetBatchId,
      subjectsInterested,
      expectedJoiningDate,
      status,
      remarks: remarks.trim(),
      enrolledStudentId: existing?.enrolledStudentId,
      createdAt: existing?.createdAt ?? new Date().toISOString().slice(0, 10),
    };

    onAddOrUpdateInquiry(record);
    setFormOpen(false);
  };

  const handleEnrollClick = (inq: RegistrationInquiry) => {
    const result = onConfirmAndEnroll(inq.id);
    if (result) {
      setEnrollBanner(
        `Enrolled ${inq.fullName} into ${getBatchName(data.batches, inq.targetBatchId)} (10-Digit Password: ${result.password}).`
      );
    }
  };

  const batchNameLookup = (id: string) => getBatchName(data.batches, id);

  return (
    <div className="space-y-6" data-testid="registrations-view">
      {/* Header & Exports */}
      <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">
            Student Admissions &amp; Registrations
          </h1>
          <p className="mt-1 text-sm text-slate-700">
            Track upcoming student inquiries and confirm admissions directly into active batches
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => exportRegistrationsPDF(filteredInquiries, batchNameLookup)}
            disabled={filteredInquiries.length === 0}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#fffae5] px-3 py-2 text-xs font-semibold text-slate-900 hover:bg-[#f4eed4] disabled:opacity-50 min-h-[42px]"
          >
            <FileText className="w-4 h-4 text-[#9e0036]" aria-hidden="true" />
            <span>PDF</span>
          </button>
          <button
            type="button"
            onClick={() => exportRegistrationsExcel(filteredInquiries, batchNameLookup)}
            disabled={filteredInquiries.length === 0}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#fffae5] px-3 py-2 text-xs font-semibold text-slate-900 hover:bg-[#f4eed4] disabled:opacity-50 min-h-[42px]"
          >
            <FileSpreadsheet className="w-4 h-4 text-emerald-900" aria-hidden="true" />
            <span>Excel</span>
          </button>
          <button
            type="button"
            onClick={() => exportRegistrationsWord(filteredInquiries, batchNameLookup)}
            disabled={filteredInquiries.length === 0}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#fffae5] px-3 py-2 text-xs font-semibold text-slate-900 hover:bg-[#f4eed4] disabled:opacity-50 min-h-[42px]"
          >
            <FileType2 className="w-4 h-4 text-[#cd0046]" aria-hidden="true" />
            <span>Word</span>
          </button>
          <button
            type="button"
            onClick={openNewForm}
            className="inline-flex items-center gap-2 rounded-xl bg-[#cd0046] px-4 py-2.5 text-xs font-semibold text-white hover:bg-[#a60039] transition-colors whitespace-nowrap min-h-[42px]"
          >
            <Plus className="w-4 h-4" aria-hidden="true" />
            <span>Add Inquiry</span>
          </button>
        </div>
      </div>

      {enrollBanner && (
        <div
          role="status"
          className="rounded-xl bg-[#f4eed4] border border-emerald-800/30 px-4 py-3 text-sm font-medium text-emerald-950 flex items-center justify-between gap-3"
        >
          <span>{enrollBanner}</span>
          <button
            type="button"
            onClick={() => setEnrollBanner('')}
            aria-label="Dismiss enrollment notice"
            className="text-emerald-900 hover:text-emerald-950 p-1"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      )}

      {/* Filters */}
      <section className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4 grid grid-cols-1 sm:grid-cols-3 gap-3">
        <div>
          <label htmlFor="reg-status" className="block text-xs font-semibold text-slate-800">
            Inquiry Status
          </label>
          <select
            id="reg-status"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
          >
            <option value="ALL">All Statuses</option>
            {INQUIRY_STATUSES.map((st) => (
              <option key={st} value={st}>
                {st}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label htmlFor="reg-batch" className="block text-xs font-semibold text-slate-800">
            Target Batch
          </label>
          <select
            id="reg-batch"
            value={batchFilter}
            onChange={(e) => setBatchFilter(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
          >
            <option value="ALL">All Target Batches</option>
            {data.batches.map((b) => (
              <option key={b.id} value={b.id}>
                {b.name}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label htmlFor="reg-search" className="block text-xs font-semibold text-slate-800">
            Search Name or Phone
          </label>
          <div className="mt-1.5 relative">
            <Search
              className="w-4 h-4 text-slate-600 absolute left-3 top-1/2 -translate-y-1/2"
              aria-hidden="true"
            />
            <input
              id="reg-search"
              type="search"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Student, parent, or phone..."
              className="w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] pl-9 pr-3 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
            />
          </div>
        </div>
      </section>

      {/* Inquiry Cards List */}
      {filteredInquiries.length === 0 ? (
        <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-10 text-center">
          <UserPlus className="w-8 h-8 text-slate-600 mx-auto" aria-hidden="true" />
          <h2 className="mt-3 font-display text-base font-bold text-slate-900">
            No registration inquiries found
          </h2>
          <p className="mt-1 text-sm text-slate-700">
            Add a new prospective student inquiry or adjust the filters above.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {filteredInquiries.map((inq) => {
            const isConfirmed = inq.status === 'Confirmed' && !!inq.enrolledStudentId;
            return (
              <article
                key={inq.id}
                className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-5 flex flex-col justify-between gap-4"
              >
                <div>
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <h2 className="font-display text-base font-bold text-slate-900">
                        {inq.fullName}
                      </h2>
                      <p className="mt-0.5 text-xs text-slate-700">
                        <span className="font-mono-tabular">{inq.id}</span> · Guardian:{' '}
                        {inq.parentName} · <span className="font-mono-tabular">{inq.phone}</span>
                      </p>
                    </div>
                    <span
                      className={`text-xs font-bold whitespace-nowrap ${
                        inq.status === 'Confirmed'
                          ? 'text-emerald-900'
                          : inq.status === 'Fee Pending'
                          ? 'text-amber-900'
                          : inq.status === 'Demo Class Scheduled'
                          ? 'text-[#9e0036]'
                          : 'text-slate-800'
                      }`}
                    >
                      {inq.status}
                    </span>
                  </div>

                  <div className="mt-3 pt-3 border-t border-slate-900/10 grid grid-cols-2 gap-y-2 gap-x-4 text-xs text-slate-700">
                    <div>
                      <span className="text-slate-600">Target Batch:</span>{' '}
                      <strong className="text-slate-900">
                        {batchNameLookup(inq.targetBatchId)}
                      </strong>
                    </div>
                    <div>
                      <span className="text-slate-600">Current Grade:</span>{' '}
                      <strong className="text-slate-900">{inq.currentGrade}</strong>
                    </div>
                    <div>
                      <span className="text-slate-600">Expected Joining:</span>{' '}
                      <strong className="font-mono-tabular text-slate-900">
                        {inq.expectedJoiningDate}
                      </strong>
                    </div>
                    <div>
                      <span className="text-slate-600">Subjects:</span>{' '}
                      <strong className="text-slate-900">
                        {inq.subjectsInterested.join(', ')}
                      </strong>
                    </div>
                  </div>

                  {inq.remarks && (
                    <p className="mt-3 text-xs text-slate-800 leading-relaxed">
                      Remarks: {inq.remarks}
                    </p>
                  )}
                </div>

                <div className="pt-3 border-t border-slate-900/10 flex flex-wrap items-center justify-between gap-2">
                  <button
                    type="button"
                    onClick={() => openEditForm(inq)}
                    className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3.5 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[40px]"
                  >
                    <Edit3 className="w-3.5 h-3.5" aria-hidden="true" />
                    <span>Edit Details</span>
                  </button>

                  {isConfirmed ? (
                    <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-emerald-900">
                      <CheckCircle2 className="w-4 h-4" aria-hidden="true" />
                      Enrolled
                    </span>
                  ) : (
                    <button
                      type="button"
                      onClick={() => handleEnrollClick(inq)}
                      className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-700 px-4 py-2 text-xs font-semibold text-white hover:bg-emerald-800 transition-colors min-h-[40px]"
                    >
                      <CheckCircle2 className="w-3.5 h-3.5" aria-hidden="true" />
                      <span>Confirm &amp; Enroll</span>
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      {/* Add / Edit Registration Modal */}
      {formOpen && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="reg-modal-title"
          className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-slate-950/55 sm:p-4 backdrop-blur-xs"
        >
          <div className="w-full sm:max-w-xl max-h-[90vh] flex flex-col rounded-t-3xl sm:rounded-3xl bg-[#fffae5] border border-slate-900/20 shadow-2xl overflow-hidden">
            <div className="px-6 py-4 border-b border-slate-900/15 flex items-center justify-between">
              <h3 id="reg-modal-title" className="font-display text-lg font-bold text-slate-900">
                {editingId ? 'Edit Registration Inquiry' : 'New Prospective Student Inquiry'}
              </h3>
              <button
                type="button"
                onClick={() => setFormOpen(false)}
                aria-label="Close registration form"
                className="p-2 rounded-xl text-slate-700 hover:bg-[#f4eed4] min-h-[44px] min-w-[44px] flex items-center justify-center"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <form onSubmit={handleSubmit} className="p-6 overflow-y-auto space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label htmlFor="inq-name" className="block text-xs font-semibold text-slate-800">
                    Full Name *
                  </label>
                  <input
                    id="inq-name"
                    type="text"
                    value={fullName}
                    onChange={(e) => setFullName(e.target.value)}
                    placeholder="Student full name"
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  />
                </div>

                <div>
                  <label htmlFor="inq-parent" className="block text-xs font-semibold text-slate-800">
                    Parent / Guardian Name *
                  </label>
                  <input
                    id="inq-parent"
                    type="text"
                    value={parentName}
                    onChange={(e) => setParentName(e.target.value)}
                    placeholder="Parent name"
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  />
                </div>

                <div>
                  <label htmlFor="inq-phone" className="block text-xs font-semibold text-slate-800">
                    Phone Number *
                  </label>
                  <input
                    id="inq-phone"
                    type="tel"
                    value={phone}
                    onChange={(e) => setPhone(e.target.value)}
                    placeholder="+91 98..."
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2.5 text-sm font-mono-tabular text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  />
                </div>

                <div>
                  <label htmlFor="inq-grade" className="block text-xs font-semibold text-slate-800">
                    Class
                  </label>
                  <select
                    id="inq-grade"
                    value={currentGrade}
                    onChange={(e) => setCurrentGrade(e.target.value)}
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2.5 text-sm text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  >
                    {CLASS_NAMES.map((cls) => (
                      <option key={cls} value={cls}>
                        {cls}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="inq-batch" className="block text-xs font-semibold text-slate-800">
                    Target Batch
                  </label>
                  <select
                    id="inq-batch"
                    value={targetBatchId}
                    onChange={(e) => setTargetBatchId(e.target.value)}
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3 py-2.5 text-sm text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  >
                    {data.batches.map((b) => (
                      <option key={b.id} value={b.id}>
                        {b.name}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="inq-join-date" className="block text-xs font-semibold text-slate-800">
                    Expected Joining Date
                  </label>
                  <input
                    id="inq-join-date"
                    type="date"
                    value={expectedJoiningDate}
                    onChange={(e) => setExpectedJoiningDate(e.target.value)}
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3 py-2.5 text-sm font-mono-tabular text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  />
                </div>
              </div>

              <div>
                <span className="block text-xs font-semibold text-slate-800">
                  Subjects Interested
                </span>
                <div className="mt-2 flex flex-wrap gap-2">
                  {DEFAULT_SUBJECTS.map((subj) => {
                    const selected = subjectsInterested.includes(subj);
                    return (
                      <button
                        key={subj}
                        type="button"
                        aria-pressed={selected}
                        onClick={() => toggleSubject(subj)}
                        className={`rounded-xl border px-3.5 py-2 text-xs font-semibold transition-colors min-h-[40px] ${
                          selected
                            ? 'bg-[#cd0046] border-[#cd0046] text-white'
                            : 'bg-[#f4eed4] border-slate-900/15 text-slate-900 hover:bg-[#ebe3c3]'
                        }`}
                      >
                        {subj}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <label htmlFor="inq-status-select" className="block text-xs font-semibold text-slate-800">
                  Inquiry Status
                </label>
                <select
                  id="inq-status-select"
                  value={status}
                  onChange={(e) => setStatus(e.target.value as InquiryStatus)}
                  className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3 py-2.5 text-sm text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                >
                  {INQUIRY_STATUSES.map((st) => (
                    <option key={st} value={st}>
                      {st}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="inq-remarks" className="block text-xs font-semibold text-slate-800">
                  Remarks
                </label>
                <textarea
                  id="inq-remarks"
                  rows={2}
                  value={remarks}
                  onChange={(e) => setRemarks(e.target.value)}
                  placeholder="Counseling notes, demo feedback, or fee schedule..."
                  className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none"
                />
              </div>

              {formError && (
                <p role="alert" className="text-sm font-semibold text-[#9e0036]">
                  {formError}
                </p>
              )}

              <div className="pt-2 flex items-center justify-end gap-3">
                <button
                  type="button"
                  onClick={() => setFormOpen(false)}
                  className="rounded-xl border border-slate-900/15 bg-[#f4eed4] px-4 py-2.5 text-sm font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="rounded-xl bg-[#cd0046] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#a60039] min-h-[44px]"
                >
                  {editingId ? 'Save Changes' : 'Save Inquiry'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
