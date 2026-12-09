import { createInitialAcademicData } from '../data/sampleData';
import type { AcademicDataState, AuthSession } from '../types/academic';

const DATA_STORAGE_KEY = 'thynk_academy_data_v4';
const SESSION_STORAGE_KEY = 'thynk_academy_session_v4';

export function loadAcademicData(): AcademicDataState {
  try {
    const raw = localStorage.getItem(DATA_STORAGE_KEY);
    if (!raw) {
      const initial = createInitialAcademicData();
      localStorage.setItem(DATA_STORAGE_KEY, JSON.stringify(initial));
      return initial;
    }
    const parsed = JSON.parse(raw) as AcademicDataState;
    if (
      !parsed ||
      typeof parsed !== 'object' ||
      parsed.version !== 4 ||
      !Array.isArray(parsed.students) ||
      !Array.isArray(parsed.batches)
    ) {
      const initial = createInitialAcademicData();
      localStorage.setItem(DATA_STORAGE_KEY, JSON.stringify(initial));
      return initial;
    }
    return {
      ...parsed,
      students: parsed.students.map((st, idx) => ({
        ...st,
        password:
          st.password && /^\d{10}$/.test(st.password)
            ? st.password
            : `98450${String(11201 + idx).padStart(5, '0')}`,
      })),
    };
  } catch {
    return createInitialAcademicData();
  }
}

export function saveAcademicData(data: AcademicDataState): void {
  try {
    localStorage.setItem(DATA_STORAGE_KEY, JSON.stringify(data));
  } catch {
    // Ignore storage quota errors gracefully
  }
}

export function resetAcademicData(): AcademicDataState {
  const fresh = createInitialAcademicData();
  saveAcademicData(fresh);
  return fresh;
}

export function loadAuthSession(): AuthSession | null {
  try {
    const raw = localStorage.getItem(SESSION_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as AuthSession;
    if (!parsed || (parsed.role !== 'publisher' && parsed.role !== 'student')) {
      return null;
    }
    if (parsed.role === 'student' && !parsed.className) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

export function saveAuthSession(session: AuthSession | null): void {
  try {
    if (!session) {
      localStorage.removeItem(SESSION_STORAGE_KEY);
    } else {
      localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
    }
  } catch {
    // Ignore storage errors
  }
}
