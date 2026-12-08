# 09 — Testing and Validation

## 1. Validation philosophy

NextBell has automated tests for important data and parsing logic, plus CI workflows for Android compilation/lint and the browser production build. Those checks are necessary but not sufficient for broad release.

This document separates:
- **automated coverage** — tests and CI commands present in the repository;
- **build evidence** — jobs that completed successfully for a specific commit;
- **manual/field validation** — physical-device and user workflow evidence that must be collected separately.

## 2. Android unit-test coverage

Current test classes include:

| Test class | Main area covered |
|---|---|
| `AttendanceStoreTest` | Attendance persistence, duplicate meeting keys and target calculations |
| `CollegeTimetableDataTest` | College catalogue, custom schedule profile, division/range validation and timetable routing |
| `DyPatilTimetableDataTest` | DYPIT division/group routing and representative timetable data |
| `ExpenseStoreTest` | Expense persistence, deduplication, category/budget/daily/weekly calculations |
| `FirstYearTimetableDataTest` | NMIET first-year schedule and batch-related data |
| `RecurringExpenseStoreTest` | Recurring-rule persistence and monthly generation |
| `SmsTransactionParserTest` | Transaction parsing, debit/credit classification, merchant/date/balance handling and rejection of unrelated/pending messages |
| `StudentPlannerStoreTest` | Assignment/exam/task storage and item operations |
| `StudyCoachInputPolicyTest` | AI topic length/contact-data screening and prompt-mode construction |
| `TimetableDataTest` | Timetable data and related domain calculations |

The tests are deterministic JUnit tests under `android/app/src/test/`. The current tree does not include an Android instrumentation/UI test suite.

## 3. Timetable-import test gap

There is no dedicated `TimetableGridParserTest` using a labelled image/PDF fixture corpus in the current repository. Existing college/timetable tests validate schedule data and routing; they do not prove the visual OCR pipeline's accuracy.

The following are still unverified by automated evidence:
- OCR text accuracy on real-world timetables;
- cell-boundary detection under image skew or compression;
- exact row/column time attribution on every layout;
- merged cells that span multiple time slots;
- parallel batch splitting across colleges;
- Devanagari text recognition in full timetable extraction;
- extraction performance/memory on low-end Android devices;
- full import-preview-edit-activate UI behaviour across Android versions.

No percentage accuracy claim is justified by the present test suite.

## 4. Android CI

Workflow: `.github/workflows/android.yml`

The current debug CI job:
1. checks out the code;
2. configures JDK 17;
3. installs Android SDK Platforms 35/36 and Build Tools 36.0.0;
4. configures Gradle 8.13;
5. runs Android unit tests, debug lint and debug assembly;
6. uploads student and Admin debug APK artifacts.

The workflow also has a separate release-AAB job for manually requested/tagged/Play Store release paths. That job requires the configured persistent upload-key secrets. It is not required for the hackathon debug validation.

## 5. Browser CI

Workflow: `.github/workflows/web-local-check.yml`

The web check configures Node.js 22, runs `npm ci` and executes `npm run build`. This validates that the React/Vite prototype can be built from the locked package dependency tree.

The deployment workflow is separate from the local web build check.

## 6. Recorded CI evidence at the documented source revision

At source commit `d950c73df01097b7e2f4a199d7816ad20c968f04` on `hackathon`, GitHub Actions reported:
- Android workflow: completed successfully.
- Browser local build workflow: completed successfully.

This evidence applies to that source revision. After documentation changes, the newly triggered checks must be inspected again before the final submission snapshot is declared green.

## 7. Recommended manual test matrix

| Test area | Test setup | Expected observation | Record as evidence |
|---|---|---|---|
| First launch | Fresh install, no profile | Profile/college setup is reachable | Screenshot/video and device/API |
| NMIET schedule | Choose a representative division and roll number | Only applicable built-in sessions appear | Profile and schedule capture |
| DYPIT schedule | Choose a division and A1/A2 group | Selected group is used; no roll-range inference | Profile and schedule capture |
| Custom timetable PDF | Clear, ruled, single-page PDF | Local extraction preview appears | Original input + preview + corrections |
| Custom timetable image | Clear straight-on JPG/PNG/WEBP | OCR/parser reads supported grid | Original input + preview |
| Parallel batches | Timetable with several group lanes | Correct group selection or safe rejection | Input, selector and result |
| Invalid layout | Skewed/handwritten/borderless table | Error or correction path; no silent false activation | Failure message and recovery |
| Activation gate | Leave verification unchecked | Activation remains disabled | Short screen recording |
| Timetable consumers | Activate approved custom schedule | Home, Week, attendance, reminders and widget use it | Screenshots/alarms |
| Attendance | Mark present/absent and reopen | Ledger persists; stats recalculate | Before/after screen |
| Planner | Create due assignment and complete it | Item persists and reminder path is scheduled | Screenshots |
| Money manual | Add expense, set daily limit/budget | Totals and controls update | Screenshots |
| SMS parsing | Use controlled test alert with consent | Correct derived fields or safe rejection | Sanitised test message and outcome |
| Notification parsing | Grant access and use supported test alert | Filter/parse result shown | Permission state and outcome |
| Backup/restore | Export then restore test data | Values are restored within supported schema | Sanitised backup and result |
| Offline Android | Airplane mode | Core local data screens remain usable | Device/video evidence |
| Browser PWA | Open once, then disable network | Static shell reopens from service worker | Browser/device version and video |
| Browser persistence | Add local data and reload | Browser-local records remain | Before/after screenshots |

## 8. Evidence handling

For a judge-facing submission, capture evidence from the build actually submitted:
- repository commit SHA;
- GitHub Actions run URL and conclusion;
- Android device model and Android version;
- app build/version information;
- original timetable fixture and redacted student details;
- import preview and final approved result;
- browser deployment URL and successful open;
- known failed inputs and how the app handled them.

Do not use fabricated screenshots, invented measurements or unverified success claims.


## 9. AI Study Coach validation

The Android unit-test suite includes `StudyCoachInputPolicyTest`, which checks empty/oversized topic rejection, email/mobile/long-number pattern rejection, ordinary academic-topic acceptance, distinct explanation/plan/quiz prompt modes and the configured local daily usage threshold.

These tests do not validate model quality or Firebase networking. A live request requires a Firebase project, Google Services config, Gemini Developer API provider enabled and a valid App Check token.

Recommended live tests:
- no Firebase config: Study Coach explains setup is missing; local features still work;
- unregistered debug token: request is rejected safely;
- registered debug token: request succeeds and only the entered topic is sent;
- no consent checkbox: request is blocked;
- email/mobile/long number: input is blocked before network use;
- 1,201-character input: rejected;
- repeated requests: the configured local courtesy limit is applied;
- offline/provider error: the app remains usable and does not crash;
- release build: Play Integrity attestation is used and no debug provider is packaged.

A successful Android build is not proof that the Firebase project or Gemini endpoint is live. Record the device, project configuration state and successful response when performing a live test.
