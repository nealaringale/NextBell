# 19 — Developer Onboarding and Local Environment

## 1. Start here

NextBell is a multi-surface project. Identify which surface your change belongs to first.

| Goal | Start here |
|---|---|
| Native student workflow | android/app |
| Admin announcement draft | android/admin |
| Browser dashboard | Root src/ |
| Timetable schedule data | Android timetable classes and docs/timetables/ |
| Data/security contract | [07 — Data Protection](07-data-protection-and-privacy.md), [17 — Security Threat Model](17-security-threat-model.md) |
| Judging/submission | [02 — Challenge Alignment](02-problem-and-challenge-alignment.md), [14 — Submission Checklist](14-submission-checklist.md), [23 — Judging Evidence Map](23-judging-evidence-map.md) |

## 2. Repository layout

- android/: Gradle multi-module project.
- android/app/: Student app.
- android/admin/: Admin companion.
- src/: React/Vite browser companion.
- public/: static web assets and service worker.
- docs/hackathon/: competition documentation.
- docs/timetables/: institution timetable data/transcriptions.
- .github/workflows/: Android CI, browser CI, Pages deployment and manual APK publishing.

See [15 — Project File Structure](15-project-file-structure.md) for the source map.

## 3. Required tools

| Tool | Expected configuration | Purpose |
|---|---|---|
| JDK | 17 | Android Java/Gradle |
| Gradle | 8.13 | Android build |
| Android SDK | Platforms 35 and 36 | Compile/test targets |
| Android Build Tools | 36.0.0 | APK build |
| Node.js | 22 | Browser build |
| npm | Lockfile-compatible | Browser dependencies |
| Android device/emulator | API 26+ for basic checks; current Android release for permission tests | Manual QA |

The project uses AGP 8.13.2, compile/target SDK 36 and min SDK 26. CI provisions Android SDK and Gradle components.

## 4. First checkout

~~~bash
git clone https://github.com/nealaringale/NextBell.git
cd NextBell
git fetch origin hackathon
git switch --track origin/hackathon
~~~

For a fork or working branch, base changes on the current hackathon head. The competition requires one branch in the final repository; do not create long-lived public branches in the submission repository. Preserve development history and resolve submission packaging separately.

## 5. Browser quick start

~~~bash
npm ci
npm run dev
~~~

Vite prints a local URL. For a production build:

~~~bash
npm run build
npm run preview
~~~

The production Pages base path is /NextBell/. Test through the configured server route; opening source index.html with file:// is not equivalent.

## 6. Android quick start

From repository root:

~~~bash
cd android
gradle --no-daemon :app:testDebugUnitTest
gradle --no-daemon :app:lintDebug
gradle --no-daemon :app:assembleDebug
~~~

Student APK: android/app/build/outputs/apk/debug/app-debug.apk

Admin APK: android/admin/build/outputs/apk/debug/admin-debug.apk

Install/update example from repository root:

~~~bash
adb devices -l
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
~~~

An update must use the same package ID and signing certificate as the installed build. Export local data before replacing an install if application identity or signer differs.

## 7. Optional Firebase configuration

Core local-first workflows can compile without Firebase config. The optional Study Coach requires a Firebase project and android/app/google-services.json with package com.nealaringale.nextbell. This file is ignored by Git and must not be committed.

Study Coach uses Firebase AI Logic with the configured Gemini Developer API model and App Check. Debug requires a registered debug token; release uses Play Integrity. See [16 — Google Services and AI Study Coach](16-google-services-and-ai-study-coach.md). Never copy real debug tokens into source control, issues or screenshots.

## 8. Useful code-reading sequence

1. MainActivity.java — native screen host and event wiring.
2. TimetableRepository.java — canonical active schedule routing.
3. CustomTimetableStore.java, TimetableGridParser.java, TimetableAiService.java — custom timetable intake and validation.
4. AttendanceStore.java, StudentPlannerStore.java, ExpenseStore.java — local student data.
5. TransactionNotificationListener.java, TransactionNotificationAccess.java, PaymentAlertService.java — notification-derived payment detection.
6. LocalDataBackup.java — portable JSON backup and restore.
7. StudyCoachActivity.java, StudyCoachInputPolicy.java, StudyCoachUsageStore.java — optional AI flow.

MainActivity is large. Avoid broad extraction without first mapping event listeners, navigation state, lifecycle and persistence calls.

## 9. Change workflow

1. Read the relevant feature specification and source code.
2. State the user problem and acceptance criteria.
3. Make a small, reversible change.
4. Add unit tests for parsing, validation, storage or boundary conditions.
5. Run affected build/test/lint commands.
6. Review permission changes and the merged manifest.
7. Update feature, architecture, privacy, test and file-map documentation as applicable.
8. Verify root README and docs index links.
9. Inspect the final diff and latest CI run for the resulting commit.
10. Record device-specific checks as unverified until actually tested.

## 10. Coding conventions

- Keep domain rules out of UI callbacks where possible.
- Validate external data at the boundary.
- Use exact package identifiers for sensitive notification sources.
- Do not widen notification filters to generic package substring matching.
- Use integer paise for currency storage.
- Use deterministic synthetic tests.
- Never log notification text or secrets.
- Use app-authored fixed diagnostic messages.
- Keep receivers/services non-exported unless Android requires otherwise.
- Treat OCR/AI output as a proposal requiring review.
- Do not add cloud services without a real user journey that requires them.

## 11. Before opening a pull request

- [ ] Explain user impact and intended flow.
- [ ] Identify changed app surfaces.
- [ ] Include tests and exact commands/results.
- [ ] Use synthetic or redacted screenshots.
- [ ] Document new permission/data-transfer details.
- [ ] Link updated documentation pages.
- [ ] Declare device checks still needed.
- [ ] Confirm no secrets, generated APK/AAB, private backups or local config files are included.
