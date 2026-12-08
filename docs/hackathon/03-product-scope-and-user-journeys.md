# 03 — Product Scope and User Journeys

## 1. Product definition

NextBell is a personal student workspace. It is organised around the student's day, not around an institution's administrative workflow. The product is intended to help an individual student answer five recurring questions:

- What class or activity is happening now, and what is next?
- Which college/division/batch schedule applies to me?
- What attendance record have I kept, and how does it compare with my target?
- What assignments, exams or tasks are approaching?
- What have I spent, and how does that compare with the limits I set?

The current product is a native Android app supported by a separate browser dashboard prototype. It is not a college ERP, a learning-management system, a bank account aggregator or a cloud timetable-management platform.

## 2. User groups

### Primary: student with a known college schedule

A student selects a supported institution and academic division. The profile may include a roll number and practical group. The bundled timetable data is filtered to the student's applicable sessions.

### Primary: student at an institution not in the built-in catalogue

A student can select the custom-college option and import a timetable document. The student provides relevant division/batch information, reviews the extraction and activates it only after confirming the displayed schedule against the source.

### Secondary: student using the browser companion

A student can open the React dashboard in a browser, edit a local profile and interact with the sample timetable, attendance, tasks and expense data. Browser data persists in that browser only.

### Internal/demo operator: Admin draft user

The separate Admin companion allows announcement title/body, audience, type and priority to be drafted locally. The current application labels delivery as not connected; it is not a production administrator console.

## 3. Product navigation and screen map

### Android student app

The main bottom navigation exposes:
- **Home** — today's schedule, current/next-class hero and time-left countdown.
- **Week** — day chips and the selected day's class/break sequence.
- **Money** — monthly ledger and spending controls.
- **Study** — attendance, assignments, exams and tasks.
- **Settings** — on-device storage messaging, profile/college settings, themes, motion, notifications, backup and privacy-related options.

The College/profile detail screen provides the selected institution, timetable coverage and profile-edit entry point. Personal timetable import is opened during custom-college setup and from Settings.

### Browser companion

The browser dashboard has its own navigation and local state. Its sample experience includes Today, schedule/week browsing, attendance, tasks, expenses, campus-guide information, profile, themes and backup/reset controls. It is not a live mirror of an Android installation.

## 4. Core user journeys

### Journey A — First launch with a supported college

1. Launch NextBell.
2. Enter the student's profile.
3. Select NMIET or DYPIT.
4. Select a supported division.
5. For NMIET, provide the roll number so the schedule's published practical/tutorial audience can be derived where available.
6. For DYPIT, select the practical group printed on the student's notice; the supplied master timetable does not publish group roll-number ranges.
7. Open Home and verify the next class, time and location.
8. Open Week to inspect the rest of the week.

**Expected outcome:** the selected profile determines which bundled schedule is displayed to the student.

### Journey B — Import a personal timetable

1. Select “My college / import my timetable”.
2. Choose a PDF, JPG, PNG or WEBP timetable.
3. Enter the relevant division and practical batch/roll information where applicable.
4. Run local reading on the phone.
5. Review each extracted day, start/end time and subject.
6. Inspect low-confidence/unresolved/overlap warnings and compare the preview to the source.
7. Edit incorrect rows, add missing entries or remove false positives.
8. Tick the explicit verification confirmation.
9. Activate the timetable.
10. Return to Home/Week; the approved timetable now overrides the bundled college schedule through `TimetableRepository`.

**Expected outcome:** the approved custom timetable becomes the common schedule source for the application.

**Important limitation:** unsupported layouts may be rejected or misread. The user must verify the preview; activation is not proof that OCR is correct.

### Journey C — Mark attendance

1. Open Study.
2. Inspect the subject/course list derived from the selected timetable.
3. Choose the date and mark the relevant class as present or absent.
4. Review the subject's attended/held totals and target percentage.
5. Use the attendance history/date controls to correct or review past records.

Attendance is a user-maintained ledger. The app does not receive verified attendance data from a college ERP.

### Journey D — Create an academic task

1. Open Study.
2. Add an assignment, exam or task.
3. Enter title, course, details, due date and priority.
4. Save it locally.
5. Mark it complete when finished or edit/delete it later.
6. Planner reminders are scheduled through Android's reminder classes.

The planner does not import assignments from a learning-management system.

### Journey E — Track spending manually

1. Open Money.
2. Add an expense or income/refund record.
3. Enter amount, date, category, payment mode and note/merchant details.
4. Review the monthly totals and category breakdown.
5. Set a monthly budget, daily limit or weekly allowance.
6. Optionally configure daily spend alerts and recurring entries.

The ledger is user data. It is not a bank statement synchronisation service.

### Journey F — Enable automatic transaction-alert processing

1. Open Settings → payment/alert tracking controls.
2. Read the in-app explanation.
3. Explicitly enable SMS tracking and grant the requested Android permissions, or separately grant notification-listener access.
4. The local parser evaluates supported alerts and saves matching transaction fields to the expense ledger.
5. Review the imported record and correct/delete it if needed.

The parser is deterministic and format-dependent. It does not guarantee that every bank, payment app or notification format will be recognised. SMS and notification access must remain optional and transparently disclosed.

### Journey G — Back up data

1. Open Settings → Backup & Restore.
2. Choose export and save the readable JSON file to a location selected by the user.
3. To restore, choose an existing NextBell backup file and confirm the import.
4. Keep the exported file private.

The current backup is a local file transfer mechanism, not account-based sync.

## 5. Key product principles

### The timetable is shared context

One approved schedule is read by the daily view, week view, attendance course list, class reminder scheduler, live-status logic and widget. This avoids maintaining unrelated schedule copies in each feature.

### Local-first by default

The app does not require a student account or NextBell backend for the current supported workflows. Students control optional SMS/notification access and choose when to export a backup.

### Review before activation

Imported timetable data is not treated as authoritative until the student compares it against the source. The importer exposes editing controls and a confirmation gate.

### No hidden cross-platform sync

Android and browser records are separate. The browser backup helper uses a related JSON format, but users should validate any transfer with test data before treating the two clients as a complete bidirectional sync system.

## 6. Out of scope for this release

- Faculty/administrator publishing to student devices.
- Attendance capture from institutional systems.
- Cloud accounts, authentication and cross-device sync.
- Live integration with payment providers or bank APIs.
- Rotating timetable weeks, exam-only calendars or automatic cancellations.
- Institutional timetable publishing/approval workflow.
- Verified campus-wide impact metrics.


## Journey H — Use the optional AI Study Coach

1. Open Study.
2. Choose AI Study Coach.
3. Enter an academic topic only (for example, “Eigenvalues and eigenvectors”).
4. Choose Explain concept, Build a study plan or Practice quiz.
5. Read the data-use notice: the topic is sent to Google Gemini; the free tier may use prompts to improve Google products.
6. Tick the consent checkbox and submit.
7. Review the generated explanation, plan or questions and verify technical details against lecture notes or faculty material.

The client blocks obvious identifying patterns such as email addresses, Indian mobile numbers and long numeric identifiers. This is a best-effort filter, not a privacy guarantee; users must not enter personal or sensitive data. Requests are capped at five per India-local calendar day on the device as a courtesy limit; clearing app data can reset it. App Check and provider quotas are the service-protection layers.

This feature requires the Firebase project setup described in [16 — Google services and AI Study Coach](16-google-services-and-ai-study-coach.md). It is not required for the rest of the app.
