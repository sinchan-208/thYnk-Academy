import { useCallback, useEffect, useState } from 'react';
import { AppShell } from './components/AppShell';
import { DashboardView } from './components/DashboardView';
import { LoginScreen } from './components/LoginScreen';
import { MarksAttendanceView } from './components/MarksAttendanceView';
import { NotesView } from './components/NotesView';
import { RegistrationsView } from './components/RegistrationsView';
import { SplashScreen } from './components/SplashScreen';
import type {
  AcademicDataState,
  AuthSession,
  RegistrationInquiry,
  StaffAttendanceRecord,
  Student,
  StudentAttendanceRecord,
  StudyMaterial,
  TabKey,
  WeeklyTestScore,
} from './types/academic';
import { generateNextStudentId } from './utils/calculations';
import {
  loadAcademicData,
  loadAuthSession,
  resetAcademicData,
  saveAcademicData,
  saveAuthSession,
} from './utils/storage';

export default function App() {
  const [showSplash, setShowSplash] = useState(() => {
    if (typeof window !== 'undefined') {
      const params = new URLSearchParams(window.location.search);
      if (params.get('autostart') === '1') return false;
    }
    return true;
  });

  const [data, setData] = useState<AcademicDataState>(() => loadAcademicData());
  const [session, setSession] = useState<AuthSession | null>(() => loadAuthSession());
  const [activeTab, setActiveTab] = useState<TabKey>('dashboard');

  useEffect(() => {
    saveAcademicData(data);
  }, [data]);

  useEffect(() => {
    saveAuthSession(session);
  }, [session]);

  const handleSplashComplete = useCallback(() => {
    setShowSplash(false);
  }, []);

  const handleLogin = (newSession: AuthSession) => {
    setSession(newSession);
    setActiveTab('dashboard');
  };

  const handleLogout = () => {
    setSession(null);
    setActiveTab('dashboard');
  };

  const handleSelectTab = (tab: TabKey) => {
    // Enforce strict role-based guardrail
    if (session?.role === 'student' && (tab === 'marks-attendance' || tab === 'registrations')) {
      setActiveTab('dashboard');
      return;
    }
    setActiveTab(tab);
  };

  const handleResetSampleData = () => {
    const fresh = resetAcademicData();
    setData(fresh);
  };

  const handleAddMaterial = (material: StudyMaterial) => {
    setData((prev) => ({
      ...prev,
      materials: [material, ...prev.materials],
    }));
  };

  const handleUpdateStudentAttendance = (records: StudentAttendanceRecord[]) => {
    setData((prev) => ({
      ...prev,
      studentAttendance: records,
    }));
  };

  const handleUpdateStaffAttendance = (records: StaffAttendanceRecord[]) => {
    setData((prev) => ({
      ...prev,
      staffAttendance: records,
    }));
  };

  const handleSaveWeeklyScores = (scores: WeeklyTestScore[]) => {
    setData((prev) => ({
      ...prev,
      weeklyScores: scores,
    }));
  };

  const handleAddOrUpdateInquiry = (inquiry: RegistrationInquiry) => {
    setData((prev) => {
      const exists = prev.registrations.some((r) => r.id === inquiry.id);
      return {
        ...prev,
        registrations: exists
          ? prev.registrations.map((r) => (r.id === inquiry.id ? inquiry : r))
          : [inquiry, ...prev.registrations],
      };
    });
  };

  const handleConfirmAndEnroll = (inquiryId: string) => {
    const inquiry = data.registrations.find((r) => r.id === inquiryId);
    if (!inquiry || inquiry.enrolledStudentId) return null;

    const { id: studentId, password } = generateNextStudentId(data.students);
    const newStudent: Student = {
      id: studentId,
      name: inquiry.fullName,
      batchId: inquiry.targetBatchId,
      password,
      parentName: inquiry.parentName,
      phone: inquiry.phone,
      joinedDate: new Date().toISOString().slice(0, 10),
    };

    setData((prev) => ({
      ...prev,
      students: [...prev.students, newStudent],
      registrations: prev.registrations.map((r) =>
        r.id === inquiryId
          ? { ...r, status: 'Confirmed', enrolledStudentId: studentId }
          : r
      ),
    }));

    return { password };
  };

  if (showSplash) {
    return <SplashScreen onComplete={handleSplashComplete} />;
  }

  if (!session) {
    return (
      <LoginScreen
        batches={data.batches}
        students={data.students}
        onLogin={handleLogin}
      />
    );
  }

  // Strict security guardrail: never render admin views when logged in as student
  const safeTab: TabKey =
    session.role === 'student' &&
    (activeTab === 'marks-attendance' || activeTab === 'registrations')
      ? 'dashboard'
      : activeTab;

  return (
    <AppShell
      session={session}
      activeTab={safeTab}
      onSelectTab={handleSelectTab}
      onLogout={handleLogout}
      onResetSampleData={handleResetSampleData}
    >
      {safeTab === 'dashboard' && <DashboardView data={data} session={session} />}

      {safeTab === 'notes' && (
        <NotesView
          data={data}
          session={session}
          onAddMaterial={handleAddMaterial}
        />
      )}

      {safeTab === 'marks-attendance' && session.role === 'publisher' && (
        <MarksAttendanceView
          data={data}
          onUpdateStudentAttendance={handleUpdateStudentAttendance}
          onUpdateStaffAttendance={handleUpdateStaffAttendance}
          onSaveWeeklyScores={handleSaveWeeklyScores}
        />
      )}

      {safeTab === 'registrations' && session.role === 'publisher' && (
        <RegistrationsView
          data={data}
          onAddOrUpdateInquiry={handleAddOrUpdateInquiry}
          onConfirmAndEnroll={handleConfirmAndEnroll}
        />
      )}
    </AppShell>
  );
}
