# 09 — Testing and Validation

## 1. Validation philosophy

NextBell separates automated test coverage, CI build evidence and physical-device/field validation. Passing one layer does not imply that another has passed.

- **Unit tests** validate deterministic domain logic and boundary behaviour.
- **CI** validates the commands actually run for a specific commit.
- **Device testing** validates Android OS behaviour, OEM restrictions, permissions, OCR and real interactions.
- **Web testing** validates browser functionality, storage, accessibility and the public deployment.

## 2. Current Android unit-test inventory

| Test class | Primary coverage |
|---|---|
| AttendanceStoreTest | Attendance persistence, duplicate meeting keys and target calculations |
| CollegeTimetableDataTest | College catalog, profile routing, division/range validation |
| DyPatilTimetableDataTest | DYPIT division/group routing and representative timetable data |
| ExpenseStoreTest | Expense persistence, duplicate detection, category/budget/daily/weekly calculations |
| FirstYearTimetableDataTest | NMIET first-year schedule and batch-related data |
| LocalDataBackupTest | Portable/protected keys, malformed preference keys and backup safety rules |
| PaymentAlertServiceTest | Notification payload bounds and package metadata bounds |
| RecurringExpenseStoreTest | Recurring-rule persistence and monthly generation |
| PaymentTransactionParserTest | Legacy parser formats plus notification parsing, debit/credit, merchant/date/balance handling and rejection rules |
| StudentPlannerStoreTest | Assignment/exam/task storage and item operations |
| StudyCoachInputPolicyTest | Topic length/contact-data screening and prompt-mode construction |
| TimetableDataTest | Timetable data and domain calculations |
| TransactionNotificationAccessTest | Exact source allowlist and financial-content heuristics |

Tests are deterministic JUnit tests under android/app/src/test. This branch does not currently contain a full Android instrumentation/UI test suite.

The legacy name PaymentTransactionParserTest is historical parser coverage. It does not imply that the current Android app reads an SMS inbox or receives SMS broadcasts. The hackathon branch removed the SMS receiver and READ_SMS/RECEIVE_SMS manifest permissions.

## 3. Timetable-import validation gap

There is no dedicated TimetableGridParserTest built around a labelled PDF/image fixture corpus. Existing timetable tests validate domain data and routing; they do not prove visual OCR accuracy.

Not established by automated evidence:
- OCR accuracy on representative real timetables;
- cell-boundary detection under skew/compression;
- exact row/column time attribution for every layout;
- merged cells spanning multiple time slots;
- parallel batch splitting across colleges;
- Devanagari recognition through complete timetable extraction;
- memory/performance on lower-end Android devices;
- full import-preview-edit-activate UI behaviour on multiple Android versions.

No percentage accuracy claim is justified by the present suite.

## 4. Android CI

Workflow: .github/workflows/android.yml.

The debug job:
1. checks out source;
2. configures JDK 17;
3. installs Android SDK Platforms 35/36 and Build Tools 36.0.0;
4. configures Gradle 8.13;
5. runs app unit tests, debug lint and debug APK assembly;
6. uploads Student and Admin debug APK artifacts.

Release AAB production is a separate job for manual/tag/release events and requires persistent upload signing secrets. It is not required for routine hackathon debug validation.

## 5. Browser CI

Workflow: .github/workflows/web-local-check.yml.

The job configures Node.js 22, installs locked dependencies through npm ci and runs npm run build. This validates the React/Vite bundle can be generated from the lockfile. It is not a browser interaction or accessibility test.

## 6. Pages deployment CI

Workflow: .github/workflows/deploy.yml.

The workflow builds the app, uploads the Pages artifact and invokes the Pages deploy action for non-PR runs. A successful build/artifact step is not a successful deployment. The public URL must be opened anonymously and exercised.

## 7. Manual test matrix

| Area | Setup/action | Expected result | Capture |
|---|---|---|---|
| First launch | Fresh install | Profile/setup route works | Device/API and recording |
| NMIET/DYPIT | Select supported profile/batch | Applicable classes only | Profile and timetable |
| PDF/image import | Clear printed source | Local editable preview | Fixture and corrections |
| Parallel batches | Source with multiple batch lanes | Correct lane or safe rejection | Source/warning |
| Activation gate | Do not confirm preview | Schedule cannot be activated | Recording |
| Schedule consumers | Confirm custom schedule | Home, Week, attendance, reminders and widget agree | Screens |
| Attendance | Mark class and reopen | Record persists and totals update | Before/after |
| Planner | Create/complete deadline item | Reminder follows current item state | Screen/notification |
| Manual money | Add income/expense and limit | Ledger and totals update | Screens |
| Notification off | OS access on, app tracking off | No automatic insertion | Ledger comparison |
| Notification on | Exact allowlisted source plus both consents | Supported alert may create one derived record | Synthetic alert |
| Notification reject | Unknown source or non-financial text | Event ignored | Test/log |
| Revoke/disable | Revoke OS permission or app toggle | Processing stops | State and ledger |
| Backup | Export/restore valid and malformed fixtures | Valid portable data imports; unsafe values do not overwrite state | Sanitised JSON |
| Offline Android | Airplane mode | Core local data remains available | Recording |
| Browser storage | Add data and reload | Browser-local persistence works | Screens |
| Browser offline | Load once, then disconnect | Static shell reopens where service worker is supported | Browser/version |
| Accessibility | Keyboard and TalkBack | Controls reachable and named | Capture and checklist |
| AI Study Coach | Consent/no-consent paths | No request before explicit consent | Redacted logs |

For the full repeatable acceptance matrix, see [20 — QA and device test matrix](20-quality-assurance-and-device-test-matrix.md).

## 8. Evidence at a source revision

Do not keep a single old successful SHA in this document as timeless proof. For each candidate:
- record commit SHA;
- open Android run and verify test/lint/build jobs;
- open browser run and verify npm ci/build;
- open Pages run and verify both build and deploy jobs;
- record artifact name/hash;
- list manual tests run, device/API and result.

The final submission must use evidence tied to its exact candidate commit.

## 9. Test fixtures and privacy

Use synthetic student identifiers, synthetic merchant names and generated alert text. Redact screenshots/logs. Do not commit live banking notifications, real student profiles, personal schedules or exported backups.

## 10. Known gaps

- No labelled OCR corpus or accuracy report.
- No full Android instrumentation suite.
- No complete TalkBack/WCAG audit report.
- No repeatable benchmark report for startup, OCR memory, battery or notification queue latency.
- No broad physical-device/OEM matrix.
- No formal penetration test.

These gaps should be addressed with evidence before broad release, rather than represented as completed.
