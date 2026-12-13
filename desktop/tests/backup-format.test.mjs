import assert from 'node:assert/strict';
import test from 'node:test';
import { readFile } from 'node:fs/promises';
import { createBackupJson, parseBackupFile } from '../../src/backupUtils.js';

test('desktop backup uses Android typed preferences and round-trips records', () => {
  const source = {
    profile: { name: 'Neal Aringale', rollNo: 34, division: 'B', college: 'NMIET' },
    attendance: [{ key: '2026-12-14|fpl|08:20', subject: 'FPL', date: '2026-12-14', status: 'PRESENT' }],
    tasks: [{ id: 1001, title: 'Finish lab journal', course: 'FPL', type: 'TASK', dueDate: '2026-12-20', completed: false, priority: 'HIGH' }],
    expenses: [{ id: 2001, amountPaise: 12500, category: 'Food & Drinks', date: '2026-12-14', paymentMode: 'UPI', direction: 'DEBIT' }],
    recurringExpenses: [{ id: 3001, title: 'Rent', amountPaise: 950000, dayOfMonth: 1, category: 'Rent & Accommodation', paymentMode: 'UPI', active: true }],
    themeIndex: 2,
    attendanceTarget: 80,
    dailyLimitPaise: 60000,
  };

  const json = createBackupJson(source);
  const document = JSON.parse(json);
  assert.equal(document.format, 'com.nealaringale.nextbell.backup');
  assert.equal(document.schemaVersion, 1);
  assert.equal(document.preferences.name.type, 'string');
  assert.equal(document.preferences.roll_number.type, 'integer');
  assert.equal(document.preferences.expenses_v1.type, 'string');

  const result = parseBackupFile(json);
  assert.equal(result.success, true);
  assert.equal(result.data.profile.name, 'Neal Aringale');
  assert.equal(result.data.profile.rollNo, 34);
  assert.deepEqual(result.data.attendance, source.attendance);
  assert.deepEqual(result.data.tasks, source.tasks);
  assert.deepEqual(result.data.expenses, source.expenses);
  assert.deepEqual(result.data.recurringExpenses, source.recurringExpenses);
  assert.equal(result.data.attendanceTarget, 80);
  assert.equal(result.data.dailyLimitPaise, 60000);
});

test('import accepts Android LocalDataBackup typed values', () => {
  const androidStyle = {
    format: 'com.nealaringale.nextbell.backup',
    schemaVersion: 1,
    preferences: {
      name: { type: 'string', value: 'Neal' },
      roll_number: { type: 'integer', value: 34 },
      division: { type: 'string', value: 'B' },
      college_id: { type: 'string', value: 'NMIET' },
      practical_group: { type: 'string', value: '' },
      theme: { type: 'integer', value: 0 },
      attendance_target_percent: { type: 'integer', value: 75 },
      attendance_sessions_v1: { type: 'string', value: '[{"key":"a","subject":"FPL","date":"2026-12-14","status":"PRESENT"}]' },
      student_planner_items_v1: { type: 'string', value: '[]' },
      expenses_v1: { type: 'string', value: '[]' },
      recurring_expenses_v1: { type: 'string', value: '[]' },
      expense_daily_limit: { type: 'long', value: 50000 },
      expense_weekly_allowance: { type: 'long', value: 250000 },
      sms_transaction_tracking_enabled: { type: 'boolean', value: true },
      scheduled_alarm_ids: { type: 'string_set', value: ['alarm-1', 'alarm-2'] },
    },
  };
  const result = parseBackupFile(JSON.stringify(androidStyle));
  assert.equal(result.success, true);
  assert.equal(result.data.profile.college, 'NMIET');
  assert.equal(result.data.attendance.length, 1);
  assert.equal(result.data.dailyLimitPaise, 50000);
  assert.deepEqual(result.data.backupExtras, {
    expense_weekly_allowance: { type: 'long', value: 250000 },
    sms_transaction_tracking_enabled: { type: 'boolean', value: true },
    scheduled_alarm_ids: { type: 'string_set', value: ['alarm-1', 'alarm-2'] },
  });

  const desktopRoundTrip = JSON.parse(createBackupJson({
    profile: result.data.profile,
    backupExtras: result.data.backupExtras,
  }));
  assert.deepEqual(
    desktopRoundTrip.preferences.expense_weekly_allowance,
    androidStyle.preferences.expense_weekly_allowance
  );
  assert.deepEqual(
    desktopRoundTrip.preferences.scheduled_alarm_ids,
    androidStyle.preferences.scheduled_alarm_ids
  );
});

test('import remains compatible with legacy untyped browser backups', () => {
  const legacy = {
    format: 'com.nealaringale.nextbell.backup',
    schemaVersion: 1,
    preferences: {
      name: 'Legacy Student',
      roll_number: 12,
      division: 'B',
      theme: 1,
      attendance_sessions_v1: '[]',
      student_planner_items_v1: '[]',
      expenses_v1: '[]',
      expense_daily_limit: 25000,
    },
  };
  const result = parseBackupFile(JSON.stringify(legacy));
  assert.equal(result.success, true);
  assert.equal(result.data.profile.name, 'Legacy Student');
  assert.equal(result.data.themeIndex, 1);
  assert.equal(result.data.dailyLimitPaise, 25000);
});

test('malformed backup returns an error instead of throwing', () => {
  const result = parseBackupFile('{not-json');
  assert.equal(result.success, false);
  assert.match(result.error, /JSON|property|position/i);
});

test('packaged Electron entry bypasses the legacy file:// browser warning', async () => {
  const html = await readFile(new URL('../../index.html', import.meta.url), 'utf8');
  assert.match(html, /window\.location\.protocol === 'file:' && !window\.nextbellDesktop/);
  assert.match(html, /https:\/\/www\.gstatic\.com\/firebasejs\/13\.2\.0\/firebase-app-compat\.js/);
  assert.match(html, /firebase-auth-compat\.js/);
  assert.match(html, /firebase-firestore-compat\.js/);
  assert.match(html, /src="\.\/src\/main\.jsx"/);
});
