# 15 — Project File Structure

## 1. Structure principles

The repository contains three application surfaces and their supporting data/build assets. The hackathon documentation has been grouped under `docs/hackathon/` to make the submission easier to navigate.

The application source paths have intentionally **not** been moved. Gradle module paths, Vite entry points, static privacy/legal pages, the Pages workflow and timetable data references depend on their existing locations. This is a documentation/organisation improvement rather than a risky source-tree migration.

## 2. Repository map

```text
NextBell/
├── README.md
├── .gitignore
├── SECURITY.md
├── CONTRIBUTING.md
├── .github/
│   ├── workflows/
│   │   ├── android.yml
│   │   ├── deploy.yml
│   │   ├── publish-student-apk.yml
│   │   └── web-local-check.yml
│   ├── dependabot.yml
│   ├── PLAY_STORE_RELEASE.md
│   └── STABLE_SIGNING_SETUP.md
│
├── android/
│   ├── build.gradle
│   ├── settings.gradle
│   ├── gradle.properties
│   ├── app/
│   │   ├── build.gradle
│   │   ├── proguard-rules.pro
│   │   └── src/
│   │       ├── main/
│   │       │   ├── AndroidManifest.xml
│   │       │   ├── java/com/nealaringale/nextbell/
│   │       │   │   ├── MainActivity.java
│   │       │   │   ├── TimetableRepository.java
│   │       │   │   ├── TimetableData.java
│   │       │   │   ├── CollegeCatalog.java
│   │       │   │   ├── CollegeScheduleData.java
│   │       │   │   ├── FirstYearTimetableData.java
│   │       │   │   ├── DyPatilTimetableData.java
│   │       │   │   ├── TimetableImportActivity.java
│   │       │   │   ├── TimetableAiService.java
│   │       │   │   ├── TimetableGridParser.java
│   │       │   │   ├── CustomTimetableStore.java
│   │       │   │   ├── AttendanceStore.java
│   │       │   │   ├── StudentPlannerStore.java
│   │       │   │   ├── ExpenseStore.java
│   │       │   │   ├── RecurringExpenseStore.java
│   │       │   │   ├── PaymentTransactionParser.java
│   │       │   │   ├── PaymentAlertService.java
│   │       │   │   ├── TransactionNotificationAccess.java
│   │       │   │   ├── TransactionNotificationListener.java
│   │       │   │   ├── NotificationScheduler.java
│   │       │   │   ├── ClassReminderReceiver.java
│   │       │   │   ├── StudentPlannerScheduler.java
│   │       │   │   ├── PlannerReminderReceiver.java
│   │       │   │   ├── ExpenseDailyAlertReceiver.java
│   │       │   │   ├── LiveStatusReceiver.java
│   │       │   │   ├── BootReceiver.java
│   │       │   │   ├── NextClassWidgetProvider.java
│   │       │   │   └── LocalDataBackup.java
│   │       │   └── res/
│   │       │       ├── drawable/
│   │       │       ├── layout/
│   │       │       ├── mipmap-anydpi-v26/
│   │       │       ├── values/
│   │       │       ├── values-v31/
│   │       │       └── xml/
│   │       └── test/java/com/nealaringale/nextbell/
│   │           ├── AttendanceStoreTest.java
│   │           ├── CollegeTimetableDataTest.java
│   │           ├── DyPatilTimetableDataTest.java
│   │           ├── ExpenseStoreTest.java
│   │           ├── FirstYearTimetableDataTest.java
│   │           ├── LocalDataBackupTest.java
│   │           ├── PaymentAlertServiceTest.java
│   │           ├── RecurringExpenseStoreTest.java
│   │           ├── PaymentTransactionParserTest.java
│   │           ├── StudentPlannerStoreTest.java
│   │           ├── StudyCoachInputPolicyTest.java
│   │           ├── TimetableDataTest.java
│   │           └── TransactionNotificationAccessTest.java
│   │           ├── RecurringExpenseStoreTest.java
│   │           ├── PaymentTransactionParserTest.java
│   │           ├── StudentPlannerStoreTest.java
│   │           └── TimetableDataTest.java
│   └── admin/
│       ├── build.gradle
│       └── src/main/
│           ├── AndroidManifest.xml
│           └── java/com/nealaringale/nextbelladmin/AdminActivity.java
│
├── src/
│   ├── main.jsx
│   ├── App.jsx
│   ├── data.js
│   ├── backupUtils.js
│   └── styles.css
│
├── public/
│   ├── service-worker.js
│   ├── privacy-policy.html
│   └── delete-account.html
│
├── docs/
│   ├── .nojekyll
│   ├── index.html
│   ├── favicon.svg
│   ├── AI_TIMETABLE_IMPORT.md
│   ├── timetables/
│   │   ├── ... official source JSON/transcriptions ...
│   └── hackathon/
│       ├── README.md
│       ├── 01-executive-summary.md
│       ├── 02-problem-and-challenge-alignment.md
│       ├── 03-product-scope-and-user-journeys.md
│       ├── 04-feature-specification.md
│       ├── 05-system-architecture.md
│       ├── 06-timetable-import-engineering.md
│       ├── 07-data-protection-and-privacy.md
│       ├── 08-web-and-admin-applications.md
│       ├── 09-testing-and-validation.md
│       ├── 10-build-run-and-ci.md
│       ├── 11-live-demo-script.md
│       ├── 12-presentation-notes.md
│       ├── 13-limitations-and-roadmap.md
│       ├── 14-submission-checklist.md
│       ├── 15-project-file-structure.md
│       ├── 16-google-services-and-ai-study-coach.md
│       ├── 17-security-threat-model.md
│       ├── 18-data-model-and-storage-contracts.md
│       ├── 19-developer-onboarding.md
│       ├── 20-quality-assurance-and-device-test-matrix.md
│       ├── 21-release-and-submission-runbook.md
│       ├── 22-architecture-decision-records.md
│       └── 23-judging-evidence-map.md
│
├── index.html
├── package.json
├── package-lock.json
├── vite.config.js
└── firebase.json
```

The tree above is a functional map, not a complete listing of every drawable/test/resource file.

## 3. Android module responsibilities

| File/group | Responsibility |
|---|---|
| `MainActivity.java` | Main UI shell, navigation, Home/Week/Study/Money/Settings flows |
| `TimetableRepository.java` | Single timetable routing point |
| `CollegeCatalog.java` | Institution IDs, names and supported profile choices |
| `CollegeScheduleData.java` | Division/group validation and routing |
| `TimetableData.java`, `FirstYearTimetableData.java`, `DyPatilTimetableData.java` | Bundled timetable definitions and filters |
| `TimetableImportActivity.java` | Document selection, extraction preview, editing and activation |
| `TimetableAiService.java` | Local document intake/OCR, text-position parsing and normalisation |
| `TimetableGridParser.java` | Layout-aware ruled-grid parsing |
| `CustomTimetableStore.java` | Approved personal timetable persistence |
| `AttendanceStore.java` | Attendance session ledger and summary calculations |
| `StudentPlannerStore.java` | Assignment/exam/task records |
| `ExpenseStore.java` | Expense/income ledger and spending controls |
| `RecurringExpenseStore.java` | Recurring transaction rules |
| `PaymentTransactionParser.java` | Rule-based notification extraction plus legacy parser regression formats; not connected to Android SMS inbox/receiver APIs |
| `PaymentAlertService.java` | Notification preview validation, parsing handoff, deduplication and derived expense insertion |
| `NotificationScheduler.java` and receivers | Class/planner/money reminder scheduling and delivery |
| `NextClassWidgetProvider.java` | Android home-screen widget |
| `LocalDataBackup.java` | JSON export/restore |
| `admin/` | Separate local announcement-draft tool |

## 4. Browser module responsibilities

| File | Responsibility |
|---|---|
| `src/main.jsx` | React application entry |
| `src/App.jsx` | Browser dashboard UI, state, interactions and local persistence |
| `src/data.js` | Sample timetable, subject metadata, theme, categories and campus-guide data |
| `src/backupUtils.js` | Browser JSON backup helper |
| `src/styles.css` | Dashboard styling |
| `index.html` | Vite page shell |
| `public/service-worker.js` | Static shell and asset caching |
| `vite.config.js` | Vite config and GitHub Pages base path |

## 5. Documentation and data folders

- `docs/hackathon/` is the submission-facing project documentation pack.
- `docs/timetables/` contains NMIET official timetable source transcriptions and JSON catalogues used for review/data staging.
- `docs/AI_TIMETABLE_IMPORT.md` remains the focused import-engineering document.
- `docs/index.html` is a static Pages document and is not the React/Vite browser app.
- `public/privacy-policy.html` and `public/delete-account.html` are public policy/help pages copied into the browser build.

## 6. Files that should not be casually moved

- `android/settings.gradle`, module `build.gradle` files and Java package paths are consumed by Gradle/Android Studio.
- Root `index.html`, `src/`, `public/`, `package.json` and `vite.config.js` are consumed by Vite.
- `public/service-worker.js` is registered relative to the browser app deployment scope.
- `docs/index.html`, `docs/.nojekyll` and other `docs/` assets may be consumed by the static Pages configuration.
- `.github/workflows/` files are GitHub Actions entry points.
- `docs/timetables/` paths are linked from the project README and other documentation.

For this hackathon documentation update, the source code has been left in place and the written material has been grouped under `docs/hackathon/`.


## 7. Firebase variant-specific and AI files

- `NextBellApplication.java` initialises Firebase when the local Google Services configuration is present.
- `src/debug/.../AppCheckSetup.java` installs the debug provider.
- `src/release/.../AppCheckSetup.java` installs Play Integrity.
- `StudyCoachActivity.java` owns the AI Study Coach screen/request lifecycle.
- `StudyCoachInputPolicy.java` validates the typed topic and builds mode-specific prompts.
- `StudyCoachUsageStore.java` applies the local daily request courtesy limit.
- `StudyCoachInputPolicyTest.java` verifies the topic guard and prompt modes.

The manifest declares Internet access for the explicit AI request. The timetable importer remains local.
