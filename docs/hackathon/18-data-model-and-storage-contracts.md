# 18 — Data Model and Storage Contracts

## 1. Purpose

This document maps current storage ownership and invariants. It describes the implementation on the hackathon branch; it is not a stable external API or an SQL schema.

## 2. Storage overview

| Surface | Persistence | Synchronisation | Offline behaviour |
|---|---|---|---|
| Android Student | App-private SharedPreferences and local app files | No automatic cloud sync | Core flows are local; Study Coach is optional network capability |
| Android Admin | Local SharedPreferences draft state | No cloud publishing/team sync | Draft editing remains local |
| Browser companion | Browser localStorage and service-worker Cache Storage | Separate from Android/Admin | Existing app shell can reopen after first successful load; data is browser-profile local |

There is no shared account identity or central student-record service in the current branch.

## 3. Android preference store

The Student app uses the SharedPreferences file named nextbell_profile for profile and feature data. PaymentAlertService.PREFS_NAME identifies this shared file; it is not a separate payment database.

| Store/service | Responsibility | Primary consumer |
|---|---|---|
| TimetableRepository | Selects approved custom timetable or institution data | Screens, reminders and widget |
| CustomTimetableStore | Persists approved custom timetable representation | Timetable import/repository |
| AttendanceStore | Records attendance sessions and derives summaries/targets | Attendance/timetable UI |
| StudentPlannerStore | Stores assignment/exam/task items | Study screen and reminder scheduler |
| ExpenseStore | Stores expense/income, duplicate detection and spending calculations | Money screen/payment processor |
| RecurringExpenseStore | Stores recurring transaction rules and generation | Money screen |
| PaymentAlertService | Converts validated notification parse into derived expense and diagnostics | Notification listener |
| StudyCoachUsageStore | Local daily request counter | Study Coach activity |

Prefer these domain/store classes over adding more persistence logic to the already large MainActivity. UI should validate/present actions; the store/domain layer owns record conversion and invariants.

## 4. Timetable contract

### Inputs
- Bundled institution timetable data selected through the college catalogue.
- User-selected timetable document imported locally.

### Precedence
TimetableRepository checks whether CustomTimetableStore has an approved schedule. If so, the custom schedule is active. Otherwise the selected profile is routed to bundled institution data.

### Invariants
- Extracted timetable is provisional until reviewed and confirmed.
- Institution/division/roll/batch context must be validated before activation.
- TimetableRepository is the canonical query path; consumers should not reimplement source selection.
- OCR confidence is not a substitute for human confirmation.
- Bundled timetable data can age as institutions update schedules.

## 5. Attendance contract

Attendance is a student-maintained ledger, not verified institutional data.

The store records a session identity so repeated actions can be deduplicated. Derived values include attended sessions, held sessions, attendance ratio/percentage and target-related values.

Keep source session records available so summaries can be recomputed after corrections. Do not persist floating-point values as the source of truth for counts or percentages.

## 6. Planner contract

The planner stores dated assignments, exams and tasks. StudentPlannerScheduler creates local alarms and PlannerReminderReceiver rechecks the current item before showing a deadline reminder. Completing/deleting an item must cancel or prevent an obsolete reminder.

The planner does not import assignments from an LMS, email or college portal.

## 7. Money and notification-derived transaction contract

### Currency
Amounts are stored as integer paise. Convert to rupees only for display. Avoid float/double as monetary storage.

### Manual ledger
Manual transaction entry remains the dependable fallback. The store handles categorisation, direction, dates, payment mode, budget/limit summaries and recurring rules.

### Notification path
~~~text
Android notification callback
  -> exact package allowlist
  -> app tracking and OS access checks
  -> financial-content heuristic
  -> bounded worker queue
  -> PaymentAlertService
  -> PaymentTransactionParser.parseNotification(...)
  -> ExpenseStore.insertIfAbsent(...)
  -> local Money ledger
~~~

Only derived fields are written to the ledger. The raw notification preview is transient input and must not become a preference, log, analytics payload or backup field.

The parser class name PaymentTransactionParser reflects historical parser code and fixtures. The current Android platform integration does not request SMS permissions, receive SMS broadcasts or read an SMS inbox.

### Idempotency
The parser builds a fingerprint from visible transaction attributes. ExpenseStore checks for a matching record before insertion. Keep duplicate detection at the store boundary; do not depend on Android delivering a callback exactly once.

### Limits
Notification previews may omit fields, repeat text or change format. The source allowlist is explicit and conservative, so valid providers can be missed. There is no bank API connection or guaranteed reconciliation.

## 8. Backup file contract

### Format
- MIME type: application/json
- Format identifier: com.nealaringale.nextbell.backup
- Current schema version: 1
- Maximum input size: 1 MiB
- Maximum preference entries: 2,000
- Encoded preference values carry an explicit type tag.

### Portable vs protected state
Portable values are selected through LocalDataBackup.isPortablePreferenceKey. Protected keys include payment-notification opt-in, listener/diagnostic state, Study Coach usage state, App Check state and Firebase runtime keys. Historical schema-v1 backups may include protected keys; the reader ignores those after validating that each key is well formed.

### Restore behaviour
Restore validates the document and merges portable keys over the existing preference store. It does not clear all preferences. It removes the previous-version SMS tracking preference and sets current payment-notification tracking to false. Android notification access is a system setting and is never granted by backup import.

### Security properties
- Input size and entry count are bounded.
- Schema and value types are checked.
- Malformed/protected keys cannot restore consent.
- Unsupported values are rejected.
- Validation happens before the editor commit.
- Exported JSON is readable and is not encrypted by the app.

Future format changes require tests for current export/import, previous-schema import, malformed input, unknown schema, oversized input, protected-key injection and no-mutation-on-failure.

## 9. Browser storage contract

The browser companion uses localStorage for browser-side state and the service worker for static app-shell caching. These stores do not sync with Android.

Safe storage helpers catch storage access/quota/security exceptions so unavailable localStorage does not crash a call site. They do not create a durable fallback database. The UI must not imply that data was saved when a storage write failed.

## 10. Schema evolution rules

- Treat persisted data as untrusted input, even when it was written by the app.
- Add a schema version before incompatible backup changes.
- Never silently reinterpret a legacy key with a new meaning.
- Preserve explicit consent boundaries during migration.
- Add compatibility tests before removing legacy keys.
- Keep money in integer paise.
- Keep raw notification payloads out of persistent state.
- Update this contract, privacy documentation and tests in the same change.
