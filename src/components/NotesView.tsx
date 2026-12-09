import React, { useMemo, useState } from 'react';
import {
  BookOpen,
  Download,
  ExternalLink,
  FileText,
  Lock,
  Plus,
  Search,
  Upload,
  X,
} from 'lucide-react';
import {
  CLASS_NAMES,
  DEFAULT_SUBJECTS,
  WEEKS,
  type ClassName,
} from '../config/institute';
import type {
  AcademicDataState,
  AuthSession,
  MaterialFileType,
  StudyMaterial,
} from '../types/academic';
import { getBatchClassName } from '../utils/calculations';

interface NotesViewProps {
  data: AcademicDataState;
  session: AuthSession;
  onAddMaterial: (material: StudyMaterial) => void;
}

export const NotesView: React.FC<NotesViewProps> = ({
  data,
  session,
  onAddMaterial,
}) => {
  const isPublisher = session.role === 'publisher';

  const studentClassName: ClassName | null = useMemo(() => {
    if (session.role !== 'student') return null;
    const fromBatch = getBatchClassName(data.batches, session.batchId);
    if (
      fromBatch === 'Class 10 CBSE' ||
      fromBatch === 'Class 10 ICSE' ||
      fromBatch === 'Class 9 CBSE'
    ) {
      return fromBatch;
    }
    return session.className;
  }, [session, data.batches]);

  const [classFilter, setClassFilter] = useState<string>('ALL');
  const [subjectFilter, setSubjectFilter] = useState<string>('ALL');
  const [weekFilter, setWeekFilter] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  const [previewMaterial, setPreviewMaterial] = useState<StudyMaterial | null>(null);
  const [uploadModalOpen, setUploadModalOpen] = useState(false);

  // Upload form state (Publisher only)
  const [title, setTitle] = useState('');
  const [targetClassName, setTargetClassName] = useState<ClassName>(CLASS_NAMES[0]);
  const [subject, setSubject] = useState<string>(DEFAULT_SUBJECTS[0]);
  const [week, setWeek] = useState<1 | 2 | 3 | 4>(1);
  const [fileType, setFileType] = useState<MaterialFileType>('PDF');
  const [summary, setSummary] = useState('');
  const [contentBody, setContentBody] = useState('');
  const [externalLink, setExternalLink] = useState('');
  const [attachmentName, setAttachmentName] = useState('');
  const [attachmentDataUrl, setAttachmentDataUrl] = useState('');
  const [formError, setFormError] = useState('');

  // Strict class-scoped access guardrail: students only see materials of their own class
  const accessibleMaterials = useMemo(() => {
    if (!isPublisher && studentClassName) {
      return data.materials.filter((m) => m.className === studentClassName);
    }
    return data.materials;
  }, [data.materials, isPublisher, studentClassName]);

  const filteredMaterials = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return accessibleMaterials
      .filter((m) => {
        if (isPublisher && classFilter !== 'ALL' && m.className !== classFilter) return false;
        if (subjectFilter !== 'ALL' && m.subject !== subjectFilter) return false;
        if (weekFilter !== 'ALL' && m.week !== Number(weekFilter)) return false;
        if (q) {
          return (
            m.title.toLowerCase().includes(q) ||
            m.summary.toLowerCase().includes(q) ||
            m.subject.toLowerCase().includes(q)
          );
        }
        return true;
      })
      .sort((a, b) => b.uploadDate.localeCompare(a.uploadDate));
  }, [accessibleMaterials, isPublisher, classFilter, subjectFilter, weekFilter, searchQuery]);

  const handleFileAttach = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setAttachmentName(file.name);
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setAttachmentDataUrl(reader.result);
      }
    };
    reader.readAsDataURL(file);
  };

  const handleUploadSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!isPublisher) return;
    if (!title.trim()) {
      setFormError('Please enter a material title.');
      return;
    }
    if (!summary.trim() && !contentBody.trim() && !attachmentName && !externalLink.trim()) {
      setFormError('Add notes content, a summary, a link, or attach a file.');
      return;
    }

    const newMaterial: StudyMaterial = {
      id: `MAT-${Date.now().toString().slice(-5)}`,
      title: title.trim(),
      className: targetClassName,
      subject,
      week,
      fileType,
      uploadDate: new Date().toISOString().slice(0, 10),
      summary: summary.trim() || 'Uploaded study material for class reference.',
      contentBody:
        contentBody.trim() ||
        (attachmentName
          ? `Attached file: ${attachmentName}. Use the download button below to save a copy.`
          : 'Refer to the linked study resource below.'),
      externalLink: externalLink.trim() || undefined,
      attachmentName: attachmentName || undefined,
      attachmentDataUrl: attachmentDataUrl || undefined,
      uploadedBy: 'Academic Publisher',
    };

    onAddMaterial(newMaterial);
    setTitle('');
    setSummary('');
    setContentBody('');
    setExternalLink('');
    setAttachmentName('');
    setAttachmentDataUrl('');
    setFormError('');
    setUploadModalOpen(false);
  };

  const handleOpenPreview = (item: StudyMaterial) => {
    if (!isPublisher && studentClassName && item.className !== studentClassName) {
      return;
    }
    setPreviewMaterial(item);
  };

  const handleDownloadMaterial = (material: StudyMaterial) => {
    if (!isPublisher && studentClassName && material.className !== studentClassName) {
      return;
    }
    if (material.attachmentDataUrl) {
      const a = document.createElement('a');
      a.href = material.attachmentDataUrl;
      a.download = material.attachmentName || `${material.id}.pdf`;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      return;
    }

    const textContent = [
      material.title,
      `Class: ${material.className} | Subject: ${material.subject} | Week ${material.week}`,
      `Uploaded: ${material.uploadDate} by ${material.uploadedBy}`,
      '',
      material.summary,
      '',
      material.contentBody,
      material.externalLink ? `\nReference Link: ${material.externalLink}` : '',
    ].join('\n');

    const blob = new Blob([textContent], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${material.className.toLowerCase().replace(/\s+/g, '_')}_${material.subject.toLowerCase()}_week${material.week}.txt`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  };

  return (
    <div className="space-y-6" data-testid="notes-library">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">
            Notes &amp; Worksheets Library
          </h1>
          <p className="mt-1 text-sm text-slate-700">
            {isPublisher
              ? 'Read-only weekly study materials, formula sheets, and practice worksheets across all classes'
              : `Read-only weekly notes and worksheets scoped exclusively to ${studentClassName}`}
          </p>
        </div>

        {isPublisher ? (
          <button
            type="button"
            onClick={() => setUploadModalOpen(true)}
            className="hidden sm:inline-flex items-center gap-2 rounded-xl bg-[#cd0046] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#a60039] transition-colors whitespace-nowrap shrink-0 min-h-[44px]"
          >
            <Plus className="w-4 h-4" aria-hidden="true" />
            <span>Upload Material</span>
          </button>
        ) : (
          <div className="inline-flex items-center gap-2 rounded-xl border border-[#cd0046]/30 bg-[#fffae5] px-3.5 py-2 text-xs font-bold text-[#9e0036] shrink-0">
            <Lock className="w-3.5 h-3.5" aria-hidden="true" />
            <span>{studentClassName} Only</span>
          </div>
        )}
      </div>

      {/* Filters & Search */}
      <section className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
        <div>
          <label htmlFor="notes-class" className="block text-xs font-semibold text-slate-800">
            Class
          </label>
          {isPublisher ? (
            <select
              id="notes-class"
              value={classFilter}
              onChange={(e) => setClassFilter(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
            >
              <option value="ALL">All Classes</option>
              {CLASS_NAMES.map((cls) => (
                <option key={cls} value={cls}>
                  {cls}
                </option>
              ))}
            </select>
          ) : (
            <div
              id="notes-class"
              aria-label="Assigned class"
              className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4]/75 px-3 py-2.5 text-sm font-semibold text-slate-900 min-h-[44px] flex items-center justify-between"
            >
              <span>{studentClassName}</span>
              <Lock className="w-3.5 h-3.5 text-slate-600" aria-hidden="true" />
            </div>
          )}
        </div>

        <div>
          <label htmlFor="notes-subject" className="block text-xs font-semibold text-slate-800">
            Subject
          </label>
          <select
            id="notes-subject"
            value={subjectFilter}
            onChange={(e) => setSubjectFilter(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
          >
            <option value="ALL">All Subjects</option>
            {DEFAULT_SUBJECTS.map((subj) => (
              <option key={subj} value={subj}>
                {subj}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label htmlFor="notes-week" className="block text-xs font-semibold text-slate-800">
            Week
          </label>
          <select
            id="notes-week"
            value={weekFilter}
            onChange={(e) => setWeekFilter(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
          >
            <option value="ALL">All Weeks</option>
            {WEEKS.map((w) => (
              <option key={w} value={String(w)}>
                Week {w}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label htmlFor="notes-search" className="block text-xs font-semibold text-slate-800">
            Keyword Search
          </label>
          <div className="mt-1.5 relative">
            <Search
              className="w-4 h-4 text-slate-600 absolute left-3 top-1/2 -translate-y-1/2"
              aria-hidden="true"
            />
            <input
              id="notes-search"
              type="search"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Topic or title..."
              className="w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] pl-9 pr-3 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
            />
          </div>
        </div>
      </section>

      {/* Material Grid */}
      {filteredMaterials.length === 0 ? (
        <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-10 text-center">
          <BookOpen className="w-8 h-8 text-slate-600 mx-auto" aria-hidden="true" />
          <h2 className="mt-3 font-display text-base font-bold text-slate-900">
            No study materials match these filters
          </h2>
          <p className="mt-1 text-sm text-slate-700">
            Try clearing the keyword search or selecting All Weeks.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {filteredMaterials.map((item) => (
            <article
              key={item.id}
              className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-5 flex flex-col justify-between hover:border-[#cd0046]/45 transition-colors"
            >
              <div>
                <div className="flex items-center justify-between gap-2 text-xs text-slate-700">
                  <span className="font-bold text-[#9e0036]">
                    {item.subject} · Week {item.week}
                  </span>
                  <span className="font-mono-tabular font-semibold text-slate-800">
                    {item.fileType}
                  </span>
                </div>

                <h2 className="mt-2.5 font-display text-base font-bold text-slate-900 leading-snug">
                  {item.title}
                </h2>

                <p className="mt-2 text-sm text-slate-800 line-clamp-3 leading-relaxed">
                  {item.summary}
                </p>
              </div>

              <div className="mt-5 pt-3.5 border-t border-slate-900/10 flex items-center justify-between gap-3">
                <div className="text-xs text-slate-700 truncate">
                  {item.className} ·{' '}
                  <span className="font-mono-tabular">{item.uploadDate}</span>
                </div>

                <button
                  type="button"
                  onClick={() => handleOpenPreview(item)}
                  className="inline-flex items-center gap-1.5 rounded-lg bg-[#cd0046] hover:bg-[#a60039] px-3 py-2 text-xs font-semibold text-white transition-colors whitespace-nowrap shrink-0 min-h-[38px]"
                >
                  <FileText className="w-3.5 h-3.5" aria-hidden="true" />
                  <span>Read</span>
                </button>
              </div>
            </article>
          ))}
        </div>
      )}

      {/* Publisher Mobile Floating Upload Button */}
      {isPublisher && (
        <button
          type="button"
          onClick={() => setUploadModalOpen(true)}
          aria-label="Upload Material"
          className="sm:hidden fixed bottom-20 right-4 z-30 inline-flex items-center gap-2 rounded-2xl bg-[#cd0046] px-4 py-3 text-sm font-semibold text-white shadow-lg hover:bg-[#a60039] active:scale-95 transition min-h-[48px]"
        >
          <Plus className="w-4 h-4" aria-hidden="true" />
          <span>Upload Material</span>
        </button>
      )}

      {/* In-App Reader / Preview Modal (Non-Editable) */}
      {previewMaterial && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="reader-title"
          className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-slate-950/55 sm:p-4 backdrop-blur-xs"
        >
          <div className="w-full sm:max-w-2xl max-h-[88vh] flex flex-col rounded-t-3xl sm:rounded-3xl bg-[#fffae5] border border-slate-900/20 shadow-2xl overflow-hidden">
            <div className="px-6 py-4 border-b border-slate-900/15 flex items-start justify-between gap-4">
              <div>
                <p className="text-xs font-bold text-[#9e0036]">
                  {previewMaterial.className} · {previewMaterial.subject} · Week {previewMaterial.week} · {previewMaterial.fileType}
                </p>
                <h3 id="reader-title" className="mt-1 font-display text-lg font-bold text-slate-900">
                  {previewMaterial.title}
                </h3>
                <p className="mt-0.5 text-xs text-slate-700">
                  Published {previewMaterial.uploadDate} by {previewMaterial.uploadedBy}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setPreviewMaterial(null)}
                aria-label="Close material reader"
                className="p-2 rounded-xl text-slate-700 hover:bg-[#f4eed4] hover:text-slate-950 min-h-[44px] min-w-[44px] flex items-center justify-center shrink-0"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="p-6 overflow-y-auto space-y-4">
              <div className="rounded-xl bg-[#f4eed4] border border-slate-900/15 p-4 text-sm text-slate-800">
                <p className="font-semibold text-slate-900 mb-1">Overview</p>
                <p>{previewMaterial.summary}</p>
              </div>

              <div className="whitespace-pre-wrap font-sans text-sm leading-relaxed text-slate-900 bg-[#f4eed4]/70 border border-slate-900/15 rounded-xl p-4">
                {previewMaterial.contentBody}
              </div>

              {previewMaterial.attachmentName && (
                <div className="rounded-xl bg-[#cd0046]/10 border border-[#cd0046]/30 px-4 py-3 flex items-center justify-between text-xs text-[#9e0036]">
                  <span className="font-semibold truncate">
                    Attachment: {previewMaterial.attachmentName}
                  </span>
                </div>
              )}

              {previewMaterial.externalLink && (
                <a
                  href={previewMaterial.externalLink}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-2 text-sm font-bold text-[#9e0036] hover:underline"
                >
                  <ExternalLink className="w-4 h-4" aria-hidden="true" />
                  <span>Open Linked Resource</span>
                </a>
              )}
            </div>

            <div className="px-6 py-4 border-t border-slate-900/15 bg-[#f4eed4] flex items-center justify-end gap-3">
              <button
                type="button"
                onClick={() => setPreviewMaterial(null)}
                className="rounded-xl border border-slate-900/15 bg-[#fffae5] px-4 py-2.5 text-sm font-semibold text-slate-900 hover:bg-[#f4eed4] min-h-[44px]"
              >
                Close
              </button>
              <button
                type="button"
                onClick={() => handleDownloadMaterial(previewMaterial)}
                className="inline-flex items-center gap-2 rounded-xl bg-[#cd0046] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#a60039] min-h-[44px]"
              >
                <Download className="w-4 h-4" aria-hidden="true" />
                <span>Download Material</span>
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Publisher Upload Modal */}
      {isPublisher && uploadModalOpen && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="upload-modal-title"
          className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-slate-950/55 sm:p-4 backdrop-blur-xs"
        >
          <div className="w-full sm:max-w-xl max-h-[90vh] flex flex-col rounded-t-3xl sm:rounded-3xl bg-[#fffae5] border border-slate-900/20 shadow-2xl overflow-hidden">
            <div className="px-6 py-4 border-b border-slate-900/15 flex items-center justify-between">
              <h3 id="upload-modal-title" className="font-display text-lg font-bold text-slate-900">
                Publish Study Material
              </h3>
              <button
                type="button"
                onClick={() => setUploadModalOpen(false)}
                aria-label="Close upload modal"
                className="p-2 rounded-xl text-slate-700 hover:bg-[#f4eed4] min-h-[44px] min-w-[44px] flex items-center justify-center"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <form onSubmit={handleUploadSubmit} className="p-6 overflow-y-auto space-y-4">
              <div>
                <label htmlFor="mat-title" className="block text-xs font-semibold text-slate-800">
                  Material Title *
                </label>
                <input
                  id="mat-title"
                  type="text"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="e.g. Electromagnetic Induction Formula Sheet"
                  className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label htmlFor="mat-class" className="block text-xs font-semibold text-slate-800">
                    Target Class
                  </label>
                  <select
                    id="mat-class"
                    value={targetClassName}
                    onChange={(e) => setTargetClassName(e.target.value as ClassName)}
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3 py-2.5 text-sm text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  >
                    {CLASS_NAMES.map((cls) => (
                      <option key={cls} value={cls}>
                        {cls}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="mat-subject" className="block text-xs font-semibold text-slate-800">
                    Subject
                  </label>
                  <select
                    id="mat-subject"
                    value={subject}
                    onChange={(e) => setSubject(e.target.value)}
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3 py-2.5 text-sm text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  >
                    {DEFAULT_SUBJECTS.map((s) => (
                      <option key={s} value={s}>
                        {s}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="mat-week" className="block text-xs font-semibold text-slate-800">
                    Week
                  </label>
                  <select
                    id="mat-week"
                    value={week}
                    onChange={(e) => setWeek(Number(e.target.value) as 1 | 2 | 3 | 4)}
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3 py-2.5 text-sm text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  >
                    {WEEKS.map((w) => (
                      <option key={w} value={w}>
                        Week {w}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label htmlFor="mat-type" className="block text-xs font-semibold text-slate-800">
                    Material Type
                  </label>
                  <select
                    id="mat-type"
                    value={fileType}
                    onChange={(e) => setFileType(e.target.value as MaterialFileType)}
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3 py-2.5 text-sm text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  >
                    <option value="PDF">PDF</option>
                    <option value="Doc">Doc</option>
                    <option value="Worksheet">Worksheet</option>
                  </select>
                </div>
              </div>

              <div>
                <label htmlFor="mat-summary" className="block text-xs font-semibold text-slate-800">
                  Short Summary
                </label>
                <input
                  id="mat-summary"
                  type="text"
                  value={summary}
                  onChange={(e) => setSummary(e.target.value)}
                  placeholder="Key topics covered in this note or worksheet"
                  className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                />
              </div>

              <div>
                <label htmlFor="mat-body" className="block text-xs font-semibold text-slate-800">
                  Notes / Worksheet Content
                </label>
                <textarea
                  id="mat-body"
                  rows={4}
                  value={contentBody}
                  onChange={(e) => setContentBody(e.target.value)}
                  placeholder="Paste formulas, practice questions, or reading notes..."
                  className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none"
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label htmlFor="mat-link" className="block text-xs font-semibold text-slate-800">
                    Optional Resource Link
                  </label>
                  <input
                    id="mat-link"
                    type="url"
                    value={externalLink}
                    onChange={(e) => setExternalLink(e.target.value)}
                    placeholder="https://..."
                    className="mt-1.5 w-full rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                  />
                </div>
                <div>
                  <label htmlFor="mat-file" className="block text-xs font-semibold text-slate-800">
                    Attach File (Optional)
                  </label>
                  <label
                    htmlFor="mat-file"
                    className="mt-1.5 flex items-center gap-2 rounded-xl border border-dashed border-slate-900/30 bg-[#f4eed4] px-3.5 py-2.5 text-xs font-medium text-slate-800 hover:bg-[#ebe3c3] cursor-pointer min-h-[44px]"
                  >
                    <Upload className="w-4 h-4 text-slate-700 shrink-0" aria-hidden="true" />
                    <span className="truncate">
                      {attachmentName || 'Choose PDF / Doc'}
                    </span>
                    <input
                      id="mat-file"
                      type="file"
                      accept=".pdf,.doc,.docx,.txt,.png,.jpg"
                      onChange={handleFileAttach}
                      className="sr-only"
                    />
                  </label>
                </div>
              </div>

              {formError && (
                <p role="alert" className="text-sm font-semibold text-[#9e0036]">
                  {formError}
                </p>
              )}

              <div className="pt-2 flex items-center justify-end gap-3">
                <button
                  type="button"
                  onClick={() => setUploadModalOpen(false)}
                  className="rounded-xl border border-slate-900/15 bg-[#f4eed4] px-4 py-2.5 text-sm font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="rounded-xl bg-[#cd0046] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#a60039] min-h-[44px]"
                >
                  Publish Material
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
