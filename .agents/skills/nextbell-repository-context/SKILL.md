---
name: nextbell-repository-context
description: Understands the NextBell repository, identifies the correct app/client/source of truth, maps important modules, and prevents changes to the wrong platform. Use at the start of NextBell work or whenever the target component is unclear.
---

# NextBell Repository Context

Before changing code, orient yourself using the current branch and repository state.

## Product architecture

NextBell is a multi-client student planner:

- `android/app/`: the primary native Android student app. It is Java, not Kotlin, with Java 17 and Android SDK 36.
- `android/admin/`: a separate native Android Admin companion. Do not mix its application ID, build outputs, or release process with the student app.
- `desktop/`: the Electron desktop shell and packaging configuration.
- Root `src/`: a legacy Vite + React browser prototype. It is not the native Android app and is not the authoritative Android timetable engine.
- Firebase Auth and Cloud Firestore are optional cloud-sync services shared by supported clients.
- `docs/timetables/`: source-sheet catalogues/transcriptions. These are staging/source evidence, not automatically active timetable data.

## Primary source files

Inspect only the relevant files, but use this map to navigate:

- Android entry/UI: `android/app/src/main/java/com/nealaringale/nextbell/MainActivity.java`
- NMIET baseline schedule: `TimetableData.java`
- NMIET division datasets: `FirstYearTimetableData.java`
- College catalog and routing: `CollegeCatalog.java`, `CollegeScheduleData.java`
- DYP schedule: `DyPatilTimetableData.java`
- Attendance: `AttendanceStore.java`
- Planner: `StudentPlannerStore.java`, `StudentPlannerScheduler.java`
- Finance: `ExpenseStore.java`, `RecurringExpenseStore.java`
- SMS: `SmsTransactionParser.java`, `SmsTransactionReceiver.java`, `SmsTransactionService.java`
- Firebase: `FirebaseSyncManager.java`, root `firestore.rules`
- Widget/notifications: `NextClassWidgetProvider.java`, `NotificationScheduler.java`, receivers in the same package
- Android tests: `android/app/src/test/java/com/nealaringale/nextbell/`
- Desktop entry: `desktop/main.cjs`, `desktop/preload.cjs`, `desktop/README.md`
- React client: `src/App.jsx`, `src/cloudSync.js`, `src/backupUtils.js`, `src/styles.css`
- CI: `.github/workflows/android.yml`, `desktop.yml`, and other workflow files.

## Mandatory orientation checklist

1. Confirm the active branch and inspect `git status`; preserve uncommitted user work.
2. Read the nearest README and relevant Gradle/package configuration.
3. Trace the actual call path and persistence model before editing.
4. Check whether the behaviour belongs to Android, Admin, desktop Electron, or the legacy browser prototype.
5. Check corresponding tests and release constraints.
6. Keep client capabilities distinct. The desktop 0.7.2 client does not implement Android SMS ingestion, notification-listener access, Android alarms, or the Android home-screen widget. Its React timetable currently supports NMIET Division B only; do not imply desktop timetable parity with Android's NMIET A–P and DYP A–T datasets.

## Safety rules

- Do not assume a filename or README statement is current when code/configuration contradicts it. Reconcile against the active branch and latest code.
- Do not port a feature between clients by copying code blindly; identify platform APIs and data-contract compatibility first.
- Do not change package IDs, preference keys, backup schema, Firestore document paths, signing setup, or release versioning as incidental cleanup.
- Do not create mock functionality and describe it as production-ready.
- Before completion, list changed files, tests run, tests not run, and any remaining platform limitations.
