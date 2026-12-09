import React, { useState } from 'react';
import {
  BookOpen,
  ClipboardCheck,
  LayoutDashboard,
  LogOut,
  MoreVertical,
  RotateCcw,
  UserPlus,
} from 'lucide-react';
import type { AuthSession, TabKey } from '../types/academic';
import { AcademicEmblem } from './AcademicEmblem';
import { InstituteWordmark } from './InstituteWordmark';
import { OfflineIndicator } from './OfflineIndicator';
import { PWAInstallButton } from './PWAInstallButton';

interface AppShellProps {
  session: AuthSession;
  activeTab: TabKey;
  onSelectTab: (tab: TabKey) => void;
  onLogout: () => void;
  onResetSampleData: () => void;
  children: React.ReactNode;
}

interface NavItem {
  key: TabKey;
  label: string;
  shortLabel: string;
  icon: React.ComponentType<{ className?: string }>;
}

const PUBLISHER_TABS: NavItem[] = [
  { key: 'dashboard', label: 'Dashboard', shortLabel: 'Dashboard', icon: LayoutDashboard },
  { key: 'notes', label: 'Notes & Worksheets', shortLabel: 'Notes', icon: BookOpen },
  {
    key: 'marks-attendance',
    label: 'Marks & Attendance',
    shortLabel: 'Marks & Att.',
    icon: ClipboardCheck,
  },
  { key: 'registrations', label: 'Registrations', shortLabel: 'Admissions', icon: UserPlus },
];

const STUDENT_TABS: NavItem[] = [
  { key: 'dashboard', label: 'Dashboard', shortLabel: 'Dashboard', icon: LayoutDashboard },
  { key: 'notes', label: 'Notes & Worksheets', shortLabel: 'Notes', icon: BookOpen },
];

export const AppShell: React.FC<AppShellProps> = ({
  session,
  activeTab,
  onSelectTab,
  onLogout,
  onResetSampleData,
  children,
}) => {
  const [menuOpen, setMenuOpen] = useState(false);
  const [confirmReset, setConfirmReset] = useState(false);

  const navItems = session.role === 'publisher' ? PUBLISHER_TABS : STUDENT_TABS;

  return (
    <div className="min-h-screen bg-[#f6f0d8] text-slate-900 flex flex-col">
      {/* Sticky Top App Bar (56px height) */}
      <header className="sticky top-0 z-30 h-14 bg-[#fffae5]/95 backdrop-blur-md border-b border-slate-900/15">
        <div className="mx-auto max-w-7xl h-full px-4 sm:px-6 flex items-center justify-between gap-4">
          {/* Left: Institute Mark + Tagline */}
          <div className="flex items-center gap-3 min-w-0">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#cd0046]/12 border border-[#cd0046]/25 shrink-0">
              <AcademicEmblem size={22} variant="dark" />
            </div>
            <div className="min-w-0">
              <div className="text-base sm:text-lg text-slate-900 truncate whitespace-nowrap leading-tight">
                <InstituteWordmark />
              </div>
              <div className="text-[11px] font-semibold text-slate-700 truncate whitespace-nowrap">
                Beyond Rote
              </div>
            </div>
          </div>

          {/* Right: Contextual Actions */}
          <div className="flex items-center gap-2 shrink-0">
            <PWAInstallButton />

            {session.role === 'publisher' && (
              <div className="relative">
                <button
                  type="button"
                  aria-label="Publisher options"
                  aria-expanded={menuOpen}
                  onClick={() => setMenuOpen((o) => !o)}
                  className="inline-flex items-center justify-center rounded-lg border border-slate-900/15 bg-[#f4eed4] text-slate-800 hover:bg-[#ebe3c3] min-h-[40px] min-w-[40px] transition-colors"
                >
                  <MoreVertical className="w-4 h-4" />
                </button>
                {menuOpen && (
                  <>
                    <div
                      className="fixed inset-0 z-30"
                      onClick={() => setMenuOpen(false)}
                    />
                    <div className="absolute right-0 mt-2 w-56 rounded-2xl bg-[#fffae5] border border-slate-900/20 shadow-lg py-1.5 z-40">
                      <button
                        type="button"
                        onClick={() => {
                          setMenuOpen(false);
                          setConfirmReset(true);
                        }}
                        className="w-full flex items-center gap-2.5 px-4 py-2.5 text-left text-sm font-semibold text-slate-800 hover:bg-[#f4eed4] min-h-[44px]"
                      >
                        <RotateCcw className="w-4 h-4 text-slate-700" aria-hidden="true" />
                        <span>Reset Sample Data</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setMenuOpen(false);
                          onLogout();
                        }}
                        className="w-full flex items-center gap-2.5 px-4 py-2.5 text-left text-sm font-semibold text-[#9e0036] hover:bg-[#cd0046]/10 min-h-[44px]"
                      >
                        <LogOut className="w-4 h-4" aria-hidden="true" />
                        <span>Switch Role / Logout</span>
                      </button>
                    </div>
                  </>
                )}
              </div>
            )}

            <button
              type="button"
              onClick={onLogout}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-900/15 bg-[#f4eed4] px-3 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] transition-colors whitespace-nowrap shrink-0 min-h-[40px]"
            >
              <LogOut className="w-3.5 h-3.5" aria-hidden="true" />
              <span>Switch Role</span>
            </button>
          </div>
        </div>
      </header>

      {/* Main Layout: Desktop Left Nav Rail + Scrollable Content */}
      <div className="flex-1 mx-auto w-full max-w-7xl flex">
        <aside className="hidden lg:flex lg:w-64 lg:flex-col lg:shrink-0 lg:border-r lg:border-slate-900/15 lg:bg-[#fffae5] lg:py-6 lg:px-4">
          <nav aria-label="Main navigation" className="space-y-1.5">
            {navItems.map((item) => {
              const Icon = item.icon;
              const isActive = activeTab === item.key;
              return (
                <button
                  key={item.key}
                  type="button"
                  onClick={() => onSelectTab(item.key)}
                  aria-current={isActive ? 'page' : undefined}
                  className={`w-full flex items-center gap-3 rounded-xl px-3.5 py-3 text-sm font-semibold transition-colors min-h-[44px] whitespace-nowrap ${
                    isActive
                      ? 'bg-[#cd0046] text-white'
                      : 'text-slate-800 hover:bg-[#f4eed4] hover:text-slate-950'
                  }`}
                >
                  <Icon className="w-4 h-4 shrink-0" aria-hidden="true" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </nav>

          <div className="mt-auto pt-6 border-t border-slate-900/15 px-2">
            <p className="text-xs font-bold text-slate-900">
              {session.role === 'publisher' ? 'Administrator Mode' : 'Student View'}
            </p>
            <p className="mt-1 text-xs text-slate-700 leading-relaxed">
              {session.role === 'publisher' ? (
                'All marks, attendance, notes, and admission workflows unlocked.'
              ) : (
                <>
                  Read - Only
                  <br />
                  Personal Academic and Attendance Report AND Study Materials
                </>
              )}
            </p>
          </div>
        </aside>

        <main className="flex-1 min-w-0 px-4 py-5 sm:px-6 lg:px-8 pb-24 lg:pb-10">
          {children}
        </main>
      </div>

      {/* Fixed Mobile Bottom Tab Bar (64px height, hidden on lg+) */}
      <nav
        aria-label="Mobile bottom navigation"
        className="lg:hidden fixed bottom-0 left-0 right-0 z-40 bg-[#fffae5]/95 backdrop-blur-md border-t border-slate-900/15 pb-safe"
      >
        <div
          className={`grid h-16 items-center ${
            navItems.length === 4 ? 'grid-cols-4' : 'grid-cols-2'
          }`}
        >
          {navItems.map((item) => {
            const Icon = item.icon;
            const isActive = activeTab === item.key;
            return (
              <button
                key={item.key}
                type="button"
                onClick={() => onSelectTab(item.key)}
                aria-current={isActive ? 'page' : undefined}
                className={`flex flex-col items-center justify-center h-full px-1 transition-colors min-h-[44px] ${
                  isActive ? 'text-[#cd0046]' : 'text-slate-700 hover:text-slate-950'
                }`}
              >
                <Icon
                  className={`w-5 h-5 ${isActive ? 'stroke-[2.4]' : 'stroke-[1.9]'}`}
                  aria-hidden="true"
                />
                <span
                  className={`mt-1 text-[11px] leading-none truncate max-w-full ${
                    isActive ? 'font-bold text-[#cd0046]' : 'font-semibold'
                  }`}
                >
                  {item.shortLabel}
                </span>
              </button>
            );
          })}
        </div>
      </nav>

      {/* Confirm Reset Sample Data Modal */}
      {confirmReset && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="reset-dialog-title"
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/55 p-4 backdrop-blur-xs"
        >
          <div className="w-full max-w-sm rounded-2xl bg-[#fffae5] p-6 border border-slate-900/20 shadow-xl">
            <h3 id="reset-dialog-title" className="font-display text-lg font-bold text-slate-900">
              Reset Sample Data?
            </h3>
            <p className="mt-2 text-sm text-slate-700 leading-relaxed">
              This restores all batches, students, attendance registers, weekly scores, notes, and registration inquiries back to the default sample dataset.
            </p>
            <div className="mt-6 flex items-center justify-end gap-3">
              <button
                type="button"
                onClick={() => setConfirmReset(false)}
                className="rounded-xl border border-slate-900/15 bg-[#f4eed4] px-4 py-2.5 text-sm font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px]"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  onResetSampleData();
                  setConfirmReset(false);
                }}
                className="rounded-xl bg-[#cd0046] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#a60039] min-h-[44px]"
              >
                Reset Data
              </button>
            </div>
          </div>
        </div>
      )}

      <OfflineIndicator />
    </div>
  );
};
