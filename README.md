# NextBell

**A local-first student workspace for everyday campus life.**

NextBell brings a student's daily academic and personal workflow into one place: timetable, next-class awareness, attendance, assignments and tasks, spending records, and reminders. Its Android application is the primary native experience. A React/Vite browser application provides a separate interactive companion prototype.

**Hackathon vertical:** Campus  
**Challenge theme:** Campus & Industries | Build Smarter Ecosystems  
**Current implementation branch:** `hackathon`  
**Android application ID:** `com.nealaringale.nextbell`

---

## 1. Executive overview

Students routinely move between multiple sources to answer basic questions: Where is the next class? Which practical batch applies? How much attendance has been recorded? What assignment is due next? How much have I spent this week? NextBell is designed around that continuous student-day workflow rather than around a single isolated utility.

The product combines six connected areas in its Android experience:

1. **Timetable and day planning** — college-specific schedules, a next-class view, weekly browsing, and personal timetable import.
2. **Attendance** — manual class-level attendance records, subject summaries, a configurable target, and calculations for attendance position.
3. **Study planning** — assignment, exam and task records with due dates, priority and completion state.
4. **Student money management** — manual transaction entry, categorisation, budgets and spending controls, plus optional best-effort parsing of supported payment notifications after Android notification access and an in-app opt-in.
5. **Reminders and glanceable access** — class reminders, planner reminders, live status updates and a home-screen timetable widget.
6. **Personalisation and data portability** — college/division/batch profile, themes, and user-directed JSON backup and restore.

The central product decision is to keep the core student experience local-first. The Android app requests Internet access only for the optional, student-initiated AI Study Coach; timetable OCR and core schedule, attendance, planner and expense records remain local and are not sent to a NextBell backend. The AI Coach sends only the topic explicitly entered by the student, after consent, through Firebase AI Logic. The browser companion stores its own records in browser localStorage. These stores are separate; there is no account system or automatic cross-device synchronisation.

## 2. Problem and chosen vertical

The official challenge statement is **Campus & Industries | Build Smarter Ecosystems**. It asks teams to identify a real-world problem in a campus or industrial/business environment and build an innovative, functional and deployable software application. NextBell selects the **Campus** vertical and focuses on the recurring administrative and planning work of a student.

The problem framing is a product hypothesis based on the student workflow: timetable information, attendance records, deadlines and everyday spending are often managed in separate places. This fragmentation creates context switching and makes it harder to see the student's day as one connected plan. The repository does not claim to have completed a statistically representative user study; the problem should be validated with students during pilots.

## 3. What the product currently does

### Android application

- Supports built-in First Year schedules for NMIET divisions A–P and D. Y. Patil Institute of Technology, Pimpri divisions A–T.
- Uses roll-based practical batches for the bundled NMIET timetable and explicit practical-group selection for the bundled DYPIT timetable.
- Allows a student to import a personal timetable from PDF, JPG, PNG or WEBP using bundled on-device ML Kit text recognition and a deterministic grid/text-position parser.
- Presents an editable preview, identifies overlaps, supports manual additions and edits, and requires explicit student confirmation before activation.
- Routes Home, Week, attendance subject lists, reminders, live status and the widget through a shared timetable repository.
- Stores attendance, study items, expense records, preferences and approved timetable data in app-private local storage.
- Offers optional payment-notification processing after Android notification access and a separate in-app opt-in.

### React/Vite browser companion

The root-level `src/` directory contains a functional browser dashboard prototype built with React and Vite. It includes a sample NMIET Division B timetable, profile and batch controls, daily/weekly views, attendance, tasks, manual expense entry, themes and campus information. It uses browser `localStorage`, and its service worker caches the static app shell and same-origin assets for offline reopening after a successful first visit.

The browser application is a **separate prototype**, not a web client for the Android data store. Browser records do not automatically sync to the Android app.

### Admin companion

The `android/admin/` module is a separate local draft tool for preparing announcement content and selecting audience/type/priority. Its current status screen explicitly says that cloud delivery is not connected. It must not be presented as a live broadcast or push-notification management system.

## 4. Technology stack

| Area | Current technology |
|---|---|
| Student Android app | Native Android, Java |
| Android build | Android Gradle Plugin 8.13.2, Gradle 8.13, JDK 17 |
| Android SDK | Compile SDK 36, target SDK 36, minimum SDK 26 |
| Google AI | Firebase AI Logic + Gemini Developer API (`gemini-4-hydrogen`) for the optional Study Coach |
| Google security | Firebase App Check: debug provider for development, Play Integrity provider for release |
| Timetable OCR | Bundled ML Kit Text Recognition v2: Latin and Devanagari |
| PDF processing | Android `PdfRenderer` |
| Timetable parsing | Deterministic Java parsing with page geometry, cell OCR, weekday/time recognition and validation |
| Local Android storage | App-private `SharedPreferences`, JSON records |
| Notifications | Android notification channels, alarms/receivers, notification-listener service |
| Browser companion | React 19.3.0, Vite 8.3.1, JavaScript |
| Browser persistence | `localStorage` |
| Browser offline shell | Service worker and Cache Storage |
| Automated checks | JUnit unit tests, Android Lint, Vite production build, GitHub Actions |

The Android app includes Firebase AI Logic for the optional Study Coach and Firebase App Check for request attestation. It does not implement Firebase Authentication, Firestore data sync, Firebase Cloud Messaging or Admin cloud publishing. The timetable importer does not use Gemini or remote OCR.

## 5. Architecture at a glance

The Android application uses a central `TimetableRepository`. An approved personal timetable overrides the built-in college schedule; otherwise, the repository routes to the selected college's timetable data. Home, Week, attendance, reminders, live status and the widget consume that repository rather than maintaining separate timetable copies.

The timetable import path is local: document picker → PDF/image decoding → ML Kit OCR → grid-aware or text-position parsing → field validation → editable preview → explicit approval → local timetable store.

The browser companion is independent: React UI → browser state → `localStorage` and same-origin service-worker cache. It does not call the Android app or a cloud API.

See [the architecture document](docs/hackathon/05-system-architecture.md) for diagrams and module responsibilities.

## 6. Build and run

### Android

Prerequisites: JDK 17, Android SDK Platforms 35 and 36, Android Build Tools 36.0.0, and Gradle 8.13.

From the repository root:

```bash
cd android
gradle --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :admin:assembleDebug
```

Student APK output:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

Admin APK output:

```text
android/admin/build/outputs/apk/debug/admin-debug.apk
```

### Browser companion

Prerequisites: Node.js 22 (the web CI workflow uses Node 22).

```bash
npm ci
npm run dev
```

For a production build:

```bash
npm run build
npm run preview
```

The production Vite base path is configured as `/NextBell/` for GitHub Pages.

Detailed commands, CI behaviour and deployment notes are in [Build, run and CI](docs/hackathon/10-build-run-and-ci.md).

## 7. Testing and current evidence

The repository contains JUnit tests for timetable routing and batch boundaries, attendance storage/calculations, expense storage and recurring rules, student planner storage, payment-notification parsing, backup boundaries and notification-source filtering. The Android GitHub Actions workflow runs Android unit tests, lint and debug APK builds. A separate web workflow runs `npm ci` and `npm run build`.

At source commit `d950c73df01097b7e2f4a199d7816ad20c968f04`, the Android workflow and browser build workflow both completed successfully. This is build/test evidence, not a claim that every feature has been field-tested on physical devices.

**Important validation gap:** the repository does not currently include a dedicated image-fixture test suite for `TimetableGridParser`, nor a measured OCR accuracy benchmark across colleges and image qualities. The exact uploaded timetable still needs controlled on-device validation. See [Testing and validation](docs/hackathon/09-testing-and-validation.md).

## 8. Privacy and operating assumptions

- Android timetable extraction is performed on the phone; the selected document is not uploaded by the importer.
- Android student data is stored in app-private storage. There is no account login or automatic cloud sync. The optional AI Study Coach sends only a user-entered academic topic after explicit consent; the free-tier prompt may be used to improve Google products.
- The browser dashboard stores data in that browser's local storage. Browser and Android storage are separate.
- Automatic transaction detection is notification-only: Android notification access and a separate in-app opt-in are required. NextBell does not request SMS permissions or connect to bank APIs.
- The JSON backup is user-directed and readable. Anyone who obtains an exported backup file may be able to read its contents; users should keep it private.
- The app's local-first behaviour does not remove the need for transparent permission disclosures or a careful security review.

See [Data protection and privacy](docs/hackathon/07-data-protection-and-privacy.md).

## 9. Known limitations

- No user accounts, server-side storage, cross-device sync or institutional portal integration.
- No backend-backed admin announcement publishing.
- Timetable import is not guaranteed to parse every timetable layout; handwriting, skew, low resolution, borderless grids and unusual merged cells may fail or require correction.
- No demonstrated 99% OCR accuracy claim or production-wide timetable benchmark.
- No rotating A/B-week engine, date-specific cancellation feed, exam-calendar synchronisation or automatic timetable-change detection.
- The web companion is a browser-local prototype and does not provide feature parity with the native Android app.
- Payment-notification parsing is rule-based and format-dependent; it cannot guarantee capture of every bank/payment provider notification. The platform integration does not read an SMS inbox or receive SMS broadcasts.

A full status and prioritised roadmap is maintained in [Limitations and roadmap](docs/hackathon/13-limitations-and-roadmap.md).

## 10. Documentation and presentation

Start with the [Hackathon documentation index](docs/hackathon/README.md). The documentation set covers the problem, user journeys, architecture, Android implementation, timetable extraction, privacy, web prototype, testing, build/deployment, demo script, presentation narrative, limitations and submission checklist.

The slide-by-slide pitch narrative is in [Presentation notes](docs/hackathon/12-presentation-notes.md).

## 11. Submission readiness — read before submitting

The GitHub challenge brief requires a public repository smaller than 10 MB with **only one branch**, a public deployed application link, complete source code and a README covering the problem, chosen vertical, solution, approach, technology stack and assumptions.

Current repository audit:

| Requirement | Current observation |
|---|---|
| Public repository | Yes |
| Repository size | GitHub currently reports approximately 1.1 MB |
| Single branch | **Not compliant yet** — the repository currently exposes 23 branches |
| Public deployed app | Deployment workflow exists; the live URL must be opened and verified before submission |
| Source and README | Present; detailed hackathon documentation is linked above |
| Maximum two attempts | Submission attempts are controlled by the team; do not use an attempt for an unverified build |

Do **not** delete the existing development/release branches casually: they contain the project's history and release work. However, the brief's one-branch rule is explicit. Before submitting this exact repository, the team must decide how to satisfy it without losing required work. The submission checklist records the issue and the safe decision point.

---

**Positioning statement:** NextBell turns a student's timetable into a daily operating view—then keeps attendance, study commitments and personal spending close to that day, with local-first data handling.


## Optional Google AI Study Coach

The Android Study screen includes an optional AI Study Coach powered by Firebase AI Logic and the Gemini Developer API model `gemini-4-hydrogen`. It can explain a topic, generate a five-day study plan or create a short practice quiz. It is not required for timetable, attendance, planner or money features.

**Important privacy/cost distinction:** the Gemini Developer API free tier currently lists no token charge for this model, but free-tier prompts may be used to improve Google's products. The app shows this before sending and requires per-request consent. Do not submit personal, financial, health or identifying information. A paid tier has different data-use terms and is not automatically free. Free-tier limits and availability can change.

To enable it, register `com.nealaringale.nextbell` in Firebase, enable AI Logic with the Gemini Developer API, add `android/app/google-services.json` locally, configure App Check and build again. For GitHub Actions, provide `NEXTBELL_GOOGLE_SERVICES_JSON_BASE64` as an optional repository secret. Never commit the config file or an App Check debug token. See [the complete setup guide](docs/hackathon/16-google-services-and-ai-study-coach.md).


---

## Documentation and engineering references

The complete HackerScale submission documentation is maintained in [docs/hackathon](docs/hackathon/README.md). Start with the [challenge alignment](docs/hackathon/02-problem-and-challenge-alignment.md), [system architecture](docs/hackathon/05-system-architecture.md), [privacy and security](docs/hackathon/07-data-protection-and-privacy.md), [test plan](docs/hackathon/09-testing-and-validation.md), [submission checklist](docs/hackathon/14-submission-checklist.md), and [judging evidence map](docs/hackathon/23-judging-evidence-map.md).

- [Security policy](SECURITY.md)
- [Contributor and development guide](CONTRIBUTING.md)
- [Developer onboarding](docs/hackathon/19-developer-onboarding.md)
- [Physical-device QA matrix](docs/hackathon/20-quality-assurance-and-device-test-matrix.md)
- [Release and submission runbook](docs/hackathon/21-release-and-submission-runbook.md)

**Security boundary:** the current Android app does not read the SMS inbox or receive SMS broadcasts. Optional transaction detection uses Android notification-listener access, exact supported source package IDs, a separate in-app opt-in and a bounded background queue. Manual expense entry remains available.
