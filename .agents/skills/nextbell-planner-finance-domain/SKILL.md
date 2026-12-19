---
name: nextbell-planner-finance-domain
description: Safely changes NextBell attendance, assignment/exam/task planner, expense and income tracking, budgets, recurring expenses, SMS-parsed transactions, and backup/restore domain logic. Use for student records or financial features.
---

# NextBell Planner and Finance Domain

## Domain boundaries

- Attendance is a record of actual scheduled sessions, not an inferred count of all past timetable periods.
- Planner items include assignments, exams, and tasks with due dates and completion state.
- Finance includes expenses and income, daily and weekly controls, recurring-expense suggestions/rules, and parsed bank/UPI transaction records.
- Android stores data locally by default. Cloud sync is optional.
- Desktop currently supports manual finance entry and does not have Android SMS receivers/listener access.
- JSON backup/restore is cross-client and must remain compatible with Android's `LocalDataBackup.java` typed preference envelope and desktop `src/backupUtils.js`.

## Invariants

1. Preserve stable record IDs and date/time formats.
2. Avoid double-counting manually entered expenses and automatically parsed transactions; preserve duplicate fingerprints and source metadata.
3. Keep currency amounts in the existing smallest-unit representation (paise) where the current code uses it. Do not casually switch between rupees and paise.
4. Treat credit/income and debit/expense direction explicitly. Do not classify by amount sign alone unless the existing parser contract proves that is correct.
5. Keep category, merchant, source, payment mode, and recurrence semantics consistent across clients.
6. Do not count a planned or unrecorded class as an attended/absent session. Preserve the actual-session attendance model.
7. Bunk estimates and attendance targets must use the same course/session denominator as existing behaviour.
8. Recurrence generation must be idempotent and must not create duplicate future transactions.
9. Validate dates around month changes, leap days, year boundaries, and IST midnight.
10. Preserve unknown typed preference fields in cross-client backup round trips; do not discard settings a client does not currently expose.

## Implementation workflow

Inspect the relevant store/parser/service and its tests before editing. Prefer pure, unit-testable transformations for calculations and parsing. Add tests for rounding, empty values, invalid data, duplicates, negative/zero amounts, date boundaries, recurrence timing, and backwards-compatible backups. Never use real user financial data in fixtures or logs.
