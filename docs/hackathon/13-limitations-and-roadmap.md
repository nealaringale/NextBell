# 13 — Limitations and Roadmap

## 1. Current product boundaries

The current `hackathon` branch is a working local-first student workspace prototype. It is not a finished institutional platform. The following boundaries should be made clear to users, judges and future contributors.

## 2. Known limitations

### Timetable import

- OCR quality depends on the selected document's resolution, orientation, contrast and layout.
- Grid detection is designed for clear printed tables with visible rules; borderless and unusual structures may not be reconstructed.
- Handwritten, rotated, skewed or low-resolution timetable images may fail or produce incorrect text.
- Parallel batch handling is conservative but not proven against a broad corpus.
- There is no dedicated image-fixture test suite or measured accuracy benchmark in this branch.
- Manual review and student confirmation remain necessary.

### Timetable domain

- Weekly repeating schedules are supported; rotating A/B cycles are not.
- Date-specific cancellations and substitutions are not integrated from a college service.
- Exam-only timetables and term-transition imports are not a separate first-class calendar engine.
- Built-in timetables are bundled data and can become outdated when an institution changes its schedule.

### Attendance

- The student enters attendance manually.
- No institution or faculty verification source exists.
- Incorrect, missing or duplicate entries require user correction.

### Study planner

- Assignments, exams and tasks are entered by the student.
- No LMS, email or college portal integration exists.
- There is no shared team/class workspace.

### Money

- Transactions can be entered manually or derived from supported local payment notifications after Android notification access and the in-app opt-in. The current Android app does not read the SMS inbox or receive SMS broadcasts; legacy SMS-format parser fixtures are retained for parser regression coverage only.
- The app does not use bank APIs or open-banking connectivity.
- Parser output can be incomplete or wrong when message templates change or notification details are hidden.
- The student should review imported records and correct them where necessary.

### Platform and data

- No account system, cloud backup or automatic cross-device sync exists.
- Android and browser records are separate.
- Browser localStorage is tied to a browser profile and can be cleared by browser/storage settings.
- JSON backups are readable files and are not encrypted by this application.
- Android notification delivery depends on user permission, Android alarm behaviour and device-specific power management.

### Admin companion

- Admin drafts are local.
- Cloud delivery and student-device publishing are not connected.
- There is no backend audience management or delivery receipt service.

## 3. Prioritised roadmap

### P0 — Submission reliability

**Goal:** ensure the actual judging build and public demo behave predictably.

- Satisfy the challenge's single-branch repository rule without losing needed source history.
- Verify the public GitHub Pages URL from an unauthenticated browser.
- Freeze a commit SHA and link the exact CI run.
- Add a device-specific demo checklist and fallback recording.
- Confirm permission disclosures and privacy-policy consistency.
- Keep the APK and browser build from the same documented source revision.

**Acceptance evidence:** one approved submission branch, public app opens, matching code/CI commit, successful Android and browser build.

### P1 — Timetable-import validation

**Goal:** quantify and improve parser reliability.

- Create a labelled dataset of timetables from multiple colleges and layouts.
- Store ground-truth structured schedule JSON for every fixture.
- Add instrumentation/unit tests for page geometry, time-range parsing, merged cells, row/column layouts and batch lanes.
- Report field-level precision/recall for day, start, end, subject, room and audience.
- Test Android memory/performance on low-, mid- and high-end devices.
- Add a structured correction log so common errors guide parser improvements.

**Acceptance evidence:** reproducible test corpus, per-field metrics, regression suite and device test report.

### P2 — Timetable lifecycle

**Goal:** support academic schedule changes safely.

- Timetable version labels and effective dates.
- Duplicate/overlap review for schedule replacement.
- Rotating A/B week support.
- Manual cancellation/substitution entries.
- Export/import of timetable-specific data independent of all profile preferences.

**Acceptance evidence:** migration tests, schedule replacement tests and visible effective-date handling.

### P3 — Student workflow quality

**Goal:** improve repeat use and trust.

- Faster attendance marking and correction history.
- Better planner recurrence and calendar export.
- Transaction review/confirmation queue and richer parser diagnostics.
- Reminder delivery diagnostics and device-specific background guidance.
- Accessibility and text-size validation across Android screen sizes.

**Acceptance evidence:** task-completion tests and controlled student pilot.

### P4 — Optional backend and institution integrations

**Goal:** add multi-device and institutional capabilities only when there is a validated need.

Potential scope:
- authentication and account recovery;
- encrypted sync with explicit consent;
- Firestore or another backend with least-privilege rules;
- FCM-based Admin announcements with authenticated audience controls;
- institution-supplied timetable feed and academic-calendar integration.

These features are **not implemented** in the current branch. They require a separate threat model, data retention policy, security rules, abuse controls and operational ownership. The existing `firebase.json` alone is not sufficient.

## 4. Release gates

Do not promote the current prototype to a broad student release until:
- timetable extraction is tested against a representative labelled corpus;
- transaction parser errors and permission behaviour are tested on physical devices;
- backup/restore is validated across supported app versions;
- notification scheduling is validated across Android versions and common OEM power policies;
- privacy and permission disclosures receive a dedicated review;
- the public deployment and repository submission requirements are satisfied.


### P1 — AI quality and service controls

- Evaluate explanation correctness against faculty-reviewed questions.
- Add response-quality ratings and a human-reviewed evaluation set.
- Add model configuration / remote prompt versioning after compatibility testing.
- Replace the local courtesy request counter with a server-enforced policy if a backend is introduced.
- Consider opt-in diagnostic reporting (such as Crashlytics) only after reviewing its data collection and adding an appropriate user disclosure.
- Monitor provider quotas and free-tier changes before public rollout.
