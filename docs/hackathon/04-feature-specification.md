# 04 — Feature Specification

This document describes the behaviour visible in the current `hackathon` branch. It is not a statement that every feature has completed production field validation.

## 1. Home and daily timetable

**Purpose:** present a student's current and next scheduled activity without requiring a manual search through the weekly timetable.

**Current behaviour**
- Displays the current date/day and local time.
- Shows the next-class hero with subject, time range and countdown.
- Displays timetable details such as teacher, room and wing when present in the selected data.
- Lists the day's classes and breaks in chronological order.
- Provides navigation to the Week view.

**Data source:** `TimetableRepository`, which chooses an approved custom schedule if one exists; otherwise it delegates to the selected college's bundled timetable provider.

**Known constraints:** correctness depends on the underlying timetable data and student profile. The app does not receive real-time room changes or cancellations from a college system.

## 2. Week view

**Purpose:** allow a student to browse the schedule by weekday.

**Current behaviour**
- Shows weekday selection and the selected day's schedule.
- Orders classes and breaks by their start time.
- Displays available room/teacher/batch information.

**Known constraints:** the bundled college providers currently define Monday–Friday schedules. The custom-timetable store supports a seven-day profile. There is no rotating A/B week or calendar-event override engine.

## 3. College profile and timetable catalogue

**Supported profiles**
- NMIET — First Year divisions A–P.
- DYPIT — First Year divisions A–T.
- Custom — student-imported timetable, with a general division label and seven-day support.

**Batch rules**
- NMIET: the app derives practical/tutorial audience from division and roll-number data where defined in the bundled timetable.
- DYPIT: practical groups are selected explicitly (for example, A1/A2). The supplied master timetable does not publish roll-number ranges for those groups.
- Custom: the student's selected batch/roll context is stored with the imported schedule; interpretation depends on what the document actually prints.

The college catalogue, routing and timetable data are implemented in `CollegeCatalog`, `CollegeScheduleData`, `TimetableData`, `FirstYearTimetableData` and `DyPatilTimetableData`.

## 4. Personal timetable import

**Purpose:** let a student use their own timetable document instead of relying only on the bundled NMIET/DYPIT data.

**Supported document types:** PDF, JPG, PNG and WEBP.

**Current processing path**
- Up to 12 MB per selected document.
- Up to 12 PDF pages.
- Image decoding is bounded by the parser's 2,600-pixel maximum image side.
- PDF pages are rasterised using Android `PdfRenderer`.
- Bundled ML Kit Text Recognition v2 performs local OCR, using Latin and a Devanagari fallback when the Latin pass finds very little text.
- `TimetableGridParser` attempts to identify printed table rules and constrain OCR to header/day/cell regions.
- `TimetableAiService` contains the text-position fallback and field normalization/validation logic.
- The import screen provides edit, remove, manual-add, overlap warning and explicit confirmation controls.
- The original selected document is not retained by the importer after processing; the approved schedule is stored in app-private preferences.

**Important naming clarification:** `TimetableAiService` is a legacy class name. The current implementation does not call a generative-AI API. The capability is bundled ML Kit OCR plus deterministic Java parsing.

## 5. Attendance

**Purpose:** keep a personal record of the student's attendance against scheduled class meetings.

**Current behaviour**
- Mark a class meeting as present or absent.
- Store records using a meeting key that includes the class/date/time and college/group context.
- Calculate attended and held totals and a percentage per subject.
- Configure an attendance target percentage.
- Calculate how many additional classes would be needed to reach the target under the ledger's model.
- Inspect records by date/history.

**Data source:** `AttendanceStore`, using app-private preferences.

**Known constraints:** records are entered by the student and are not institutionally verified. A missed or incorrectly marked class must be corrected by the student.

## 6. Study planner

**Purpose:** store academic and personal commitments close to the student's timetable.

**Current item types**
- Assignment
- Exam
- Task

Each item can contain a title, course, details, due date, completion state and priority. Items are stored locally by `StudentPlannerStore`; `StudentPlannerScheduler` and `PlannerReminderReceiver` support scheduled reminders.

**Known constraints:** there is no LMS integration, faculty assignment feed or shared class task list.

## 7. Money and expense ledger

**Purpose:** give the student a simple personal view of income/spending and user-defined spending controls.

**Current behaviour**
- Add, edit and delete a transaction.
- Store amount in paise, date, category, note, payment mode, merchant/source and direction.
- Show month-filtered records and category totals.
- Maintain monthly budgets.
- Maintain daily spending limits and weekly allowances.
- Configure daily alert thresholds and enable/disable daily alerts.
- Calculate spend by date/range, daily totals, category totals and a spending streak.
- Store recurring expense rules and generate due monthly entries.
- Prevent duplicate automatic imports using fingerprints/reference information.

**Categories** include food/drinks, tea/coffee, travel, transport/fuel, college, rent/accommodation, groceries, bills/recharge, subscriptions, personal, social, shopping, health, transfers/ATM, income/refunds and other.

**Known constraints:** the app is not a bank API client or regulated financial service. Automatic ingestion depends on supported alert templates and permissions; manual correction remains necessary.

## 8. Optional payment-notification ingestion

The Android app can derive a ledger entry from a supported payment notification. It does **not** read the SMS inbox, receive SMS broadcasts, or connect to a bank API.

### User-control sequence

1. The student opens Money or Settings and chooses to configure automatic payment detection.
2. NextBell explains that Android notification access can expose notification previews to the app process.
3. The student explicitly opens Android's Notification Access settings and grants access to NextBell.
4. The student returns to NextBell and separately turns automatic tracking on in the app.
5. The listener filters candidate notifications, runs the local rule-based parser, checks for duplicates and adds a derived record to `ExpenseStore`.
6. The student reviews and corrects the ledger. Manual entry remains available at all times.

### Processing path

`TransactionNotificationListener` → `TransactionNotificationAccess` filter → `PaymentAlertService` → `PaymentTransactionParser.parseNotification` → duplicate check → `ExpenseStore`.

The parser can extract amount, direction, merchant/counterparty, date, available balance, reference information and payment mode when the notification preview includes enough evidence. The app stores derived fields and a duplicate fingerprint; it does not intentionally persist the raw notification title/body.

### Consent and privacy boundary

- Android notification access is a sensitive, system-level grant; it is not equivalent to a narrow permission for one bank app.
- NextBell requires a second in-app opt-in before processing candidate payment alerts.
- The listener excludes NextBell's own notifications and applies content/package heuristics before parsing.
- The listener receives candidate text in memory. Do not claim that the operating system prevents all notification contents from reaching the listener.
- Notification source package metadata and operational status are retained for diagnostics; raw title/body content is not a ledger field.
- Disabling tracking stops NextBell's processing path. Revoking the system-level notification access in Android settings is the stronger platform-level control.

### Deliberate scope reduction

Direct SMS inbox import, SMS receive permissions and the SMS broadcast receiver were removed from the hackathon branch. This avoids requesting restricted SMS permissions for an app whose primary role is not SMS handling. The payment parser retains bank-alert text-format fixtures for regression coverage; the Android app has no SMS inbox, receiver or permission integration.

**Caution:** parser recognition is format-dependent. Notification previews may hide or truncate details, provider templates change, and amount/direction extraction can fail. The feature is a convenience, not a bank integration, statement reconciliation system or guaranteed record of every payment.

## 9. Class reminders, live status and widget

- `NotificationScheduler` schedules upcoming class reminders and live-status alarms from the timetable repository.
- The configured pre-class reminder interval in the current implementation is 15 minutes.
- `ClassReminderReceiver`, `LiveStatusReceiver` and `BootReceiver` support reminder/live-status events and rescheduling paths.
- `NextClassWidgetProvider` renders timetable information on the Android home screen.

Actual delivery is subject to Android notification permission, alarm behaviour, device power-management policy and user settings.

## 10. Settings, themes and backup

Settings include on-device storage messaging, profile/college editing, themes, reduced-motion preference, notification controls, payment-alert settings and backup/restore.

`LocalDataBackup` writes a readable JSON document with a format identifier, schema version, timestamp, app version and encoded SharedPreferences values. It validates input bounds before restoration.

## 11. AI Study Coach

The Android Study area includes an optional Google Gemini-powered study helper through Firebase AI Logic. The student may request a first-principles concept explanation, a five-day study plan or a five-question practice quiz. It sends only the text deliberately entered into the topic field, after explicit consent. The screen warns that Free-tier prompts may be used to improve Google's products and that personal or sensitive information must not be entered. A local five-request/day guard is a convenience limit, not server-enforced abuse protection. Firebase/App Check configuration is required; no request is sent when consent is absent or the Firebase app is not configured.

## 12. Admin companion

The Admin companion is a separate Android module for drafting announcements. It saves drafts in its own app-private preferences. The current screen says “Setup mode · Cloud delivery not connected.” It is not part of the live student timetable or a remote publishing pipeline.


## 12. Optional AI Study Coach

**Purpose:** provide bounded academic assistance that directly supports the Campus/academic-assistance vertical.

**Modes**
- Explain concept — first-principles explanation, analogy, worked example, key terms and revision questions.
- Build a study plan — five days of small study sessions, active recall, practice and a self-check.
- Practice quiz — five progressive questions and a separate answer key with explanations.

**Runtime:** Firebase AI Logic Android SDK, Gemini Developer API backend, model `gemini-4-hydrogen`.

**Input boundary:** only the topic typed into the Study Coach screen and a selected response mode are sent. The app does not automatically attach profile, roll number, college, timetable, attendance, assignments, SMS, notifications, merchant names or expense details.

**Consent and privacy:** each request requires an explicit checkbox after a notice explains that the topic is sent to Google. The Gemini Developer API free tier currently offers no-charge input/output for this model with limited quotas, but free-tier prompts may be used to improve Google's products. Paid-tier data-use terms differ. Do not submit personal/sensitive content.

**Client safeguards:** topic length is capped at 1,200 characters; obvious email/mobile/long-number patterns are rejected; a five-requests-per-day on-device courtesy limit is applied; only one request is active per activity; responses are displayed but not stored. The local limit is not a server-side security boundary and can be reset by clearing app data.

**App Check:** debug builds use the Firebase App Check debug provider; release builds use Play Integrity. Firebase project setup and a registered/valid App Check token are required. The live model call remains unverified until a project is configured and an on-device request succeeds.

**Known limitations:** no persistent chat history, no syllabus ingestion, no institution-approved retrieval, no official answer verification and no server-enforced per-user quota. AI output can be incorrect; students must verify formulas and claims against course material.

The class name `TimetableAiService` is legacy terminology; it remains the local timetable OCR/parser and is separate from this Firebase-backed Study Coach feature.
