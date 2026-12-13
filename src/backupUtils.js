// NextBell Backup & Restore.
// Exports Android's typed preference envelope and imports both Android and
// legacy browser-prototype backups.

export const BACKUP_FORMAT = 'com.nealaringale.nextbell.backup';
export const SCHEMA_VERSION = 1;
const MAX_BACKUP_BYTES = 1_048_576;

const encoded = (type, value) => ({ type, value });

function parseJsonArray(value, label) {
  if (Array.isArray(value)) return value;
  if (typeof value !== 'string' || !value.trim()) return [];
  const parsed = JSON.parse(value);
  if (!Array.isArray(parsed)) throw new Error(`Backup ${label} must be an array.`);
  return parsed;
}

function decodePreference(value) {
  if (value && typeof value === 'object' && typeof value.type === 'string'
      && Object.prototype.hasOwnProperty.call(value, 'value')) {
    switch (value.type) {
      case 'string': return String(value.value ?? '');
      case 'boolean': return value.value === true;
      case 'integer':
      case 'long':
      case 'float': {
        const number = Number(value.value);
        if (!Number.isFinite(number)) throw new Error('Backup contains an invalid number.');
        return number;
      }
      case 'string_set':
        if (!Array.isArray(value.value) || value.value.some((item) => typeof item !== 'string')) {
          throw new Error('Backup contains an invalid string set.');
        }
        return value.value;
      default: throw new Error(`Unsupported backup preference type: ${value.type}`);
    }
  }
  return value;
}

function readPreference(preferences, key, fallback) {
  if (!Object.prototype.hasOwnProperty.call(preferences, key)) return fallback;
  const value = decodePreference(preferences[key]);
  return value === undefined || value === null ? fallback : value;
}

function safeNumber(value, fallback, minimum = 0) {
  const number = Number(value);
  return Number.isFinite(number) && number >= minimum ? number : fallback;
}

export function createBackupJson({
  profile = {},
  attendance = [],
  tasks = [],
  expenses = [],
  recurringExpenses = [],
  themeIndex = 0,
  attendanceTarget = 75,
  dailyLimitPaise = 50000,
  weeklyAllowancePaise = 0,
  backupExtras = {},
} = {}) {
  const collegeId = String(profile.collegeId || profile.college || 'NMIET').toUpperCase();
  const preserved = backupExtras && typeof backupExtras === 'object' && !Array.isArray(backupExtras)
    ? backupExtras : {};
  const preferences = {
    ...preserved,
    name: encoded('string', String(profile.name || 'Student')),
    roll_number: encoded('integer', safeNumber(profile.rollNo, 34, 1)),
    division: encoded('string', String(profile.division || 'B').toUpperCase()),
    college_id: encoded('string', collegeId),
    practical_group: encoded('string', String(profile.practicalGroup || '')),
    theme: encoded('integer', safeNumber(themeIndex, 0)),
    attendance_target_percent: encoded('integer', safeNumber(attendanceTarget, 75, 50)),
    attendance_sessions_v1: encoded('string', JSON.stringify(Array.isArray(attendance) ? attendance : [])),
    student_planner_items_v1: encoded('string', JSON.stringify(Array.isArray(tasks) ? tasks : [])),
    expenses_v1: encoded('string', JSON.stringify(Array.isArray(expenses) ? expenses : [])),
    recurring_expenses_v1: encoded('string', JSON.stringify(Array.isArray(recurringExpenses) ? recurringExpenses : [])),
    expense_daily_limit: encoded('long', safeNumber(dailyLimitPaise, 50000)),
    expense_weekly_allowance: encoded('long', safeNumber(weeklyAllowancePaise, 0)),
  };

  return JSON.stringify({
    format: BACKUP_FORMAT,
    schemaVersion: SCHEMA_VERSION,
    createdAt: new Date().toISOString(),
    appVersion: '0.7.2-desktop',
    preferences,
  }, null, 2);
}

export async function downloadBackupFile(backupString, fileName = 'nextbell-backup.json') {
  if (typeof backupString !== 'string'
      || new TextEncoder().encode(backupString).byteLength > MAX_BACKUP_BYTES) {
    throw new Error('This backup is larger than the supported 1 MB limit.');
  }

  if (typeof window !== 'undefined' && window.nextbellDesktop?.saveBackup) {
    return window.nextbellDesktop.saveBackup({ json: backupString, fileName });
  }

  const blob = new Blob([backupString], { type: 'application/json' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
  return { saved: true, fileName };
}

export function parseBackupFile(jsonString) {
  try {
    if (typeof jsonString !== 'string'
        || new TextEncoder().encode(jsonString).byteLength > MAX_BACKUP_BYTES) {
      throw new Error('Backup file is empty or larger than the supported 1 MB limit.');
    }

    const document = JSON.parse(jsonString);
    if (!document || typeof document !== 'object'
        || document.format !== BACKUP_FORMAT
        || document.schemaVersion !== SCHEMA_VERSION
        || !document.preferences) {
      throw new Error('Not a recognized NextBell backup format.');
    }

    const raw = document.preferences || {};
    if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
      throw new Error('Backup preferences are missing or invalid.');
    }
    const preferences = {};
    for (const [key, value] of Object.entries(raw)) preferences[key] = decodePreference(value);

    const knownKeys = new Set([
      'name', 'roll_number', 'division', 'college_id', 'college', 'practical_group',
      'theme', 'attendance_target_percent', 'attendance_sessions_v1',
      'student_planner_items_v1', 'expenses_v1', 'recurring_expenses_v1',
      'expense_daily_limit', 'expense_weekly_allowance',
    ]);
    const backupExtras = {};
    for (const [key, value] of Object.entries(raw)) {
      // Keep Android's original typed envelope for settings the desktop client
      // does not expose, so restoring a desktop-exported backup does not erase them.
      if (!knownKeys.has(key) && value && typeof value === 'object'
          && typeof value.type === 'string') {
        backupExtras[key] = value;
      }
    }

    const college = String(readPreference(preferences, 'college_id',
      readPreference(preferences, 'college', 'NMIET'))).toUpperCase();

    const profile = {
      name: String(readPreference(preferences, 'name', 'Student')),
      rollNo: safeNumber(readPreference(preferences, 'roll_number', 34), 34, 1),
      division: String(readPreference(preferences, 'division', 'B')).toUpperCase(),
      college,
      collegeId: college,
      practicalGroup: String(readPreference(preferences, 'practical_group', '')),
      year: 'FE 2026–27',
    };

    const attendance = parseJsonArray(readPreference(preferences, 'attendance_sessions_v1', []), 'attendance');
    const tasks = parseJsonArray(readPreference(preferences, 'student_planner_items_v1', []), 'planner tasks');
    const expenses = parseJsonArray(readPreference(preferences, 'expenses_v1', []), 'expenses');
    const recurringExpenses = parseJsonArray(readPreference(preferences, 'recurring_expenses_v1', []), 'recurring expenses');

    return {
      success: true,
      data: {
        profile,
        themeIndex: safeNumber(readPreference(preferences, 'theme', 0), 0),
        attendanceTarget: safeNumber(readPreference(preferences, 'attendance_target_percent', 75), 75, 50),
        attendance,
        tasks,
        expenses,
        recurringExpenses,
        backupExtras,
        dailyLimitPaise: safeNumber(readPreference(preferences, 'expense_daily_limit', 50000), 50000),
        weeklyAllowancePaise: safeNumber(readPreference(preferences, 'expense_weekly_allowance', 0), 0),
      },
    };
  } catch (error) {
    return { success: false, error: error?.message || 'Invalid backup JSON file' };
  }
}
