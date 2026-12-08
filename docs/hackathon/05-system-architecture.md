# 05 — System Architecture

## 1. Architecture overview

NextBell is a local-first, multi-surface student application. The current branch contains three separate application surfaces:

1. **Android student app** — the primary native experience and the only surface with the complete current timetable-import/attendance/reminder integration.
2. **React/Vite browser companion** — an interactive browser prototype with browser-local state and static offline-shell caching.
3. **Android Admin companion** — a local announcement-draft tool whose cloud delivery is not connected.

These surfaces do not share student-record storage or automatically synchronise their records. The Android Study Coach is the one optional cloud-backed capability: it sends only the topic the student explicitly enters to Gemini through Firebase AI Logic after consent. Firebase App Check protects that request path.

## 2. System context

```mermaid
flowchart TB
    Student[Student]
    AdminUser[Admin / demo operator]

    subgraph AndroidStudent[Android student application]
      Main[MainActivity and native screens]
      Timetable[TimetableRepository]
      Attendance[AttendanceStore]
      Planner[StudentPlannerStore]
      Money[ExpenseStore and payment-notification service]
      Reminder[NotificationScheduler and receivers]
      Backup[LocalDataBackup]
      Main --> Timetable
      Main --> Attendance
      Main --> Planner
      Main --> Money
      Main --> Reminder
      Main --> Backup
    end

    subgraph AndroidAdmin[Android Admin companion]
      DraftUI[AdminActivity]
      DraftStore[Local SharedPreferences drafts]
      DraftUI --> DraftStore
    end

    subgraph Browser[React / Vite browser companion]
      ReactUI[React dashboard]
      BrowserStorage[Browser localStorage]
      PWA[Service worker / Cache Storage]
      ReactUI --> BrowserStorage
      ReactUI --> PWA
    end

    Student --> AndroidStudent
    Student --> Browser
    AdminUser --> AndroidAdmin
```

There is intentionally no student-record API/database/authentication node in this diagram. Firebase AI Logic is used separately by the optional Android Study Coach; no student-record sync or Admin publishing service is connected.

## 3. Android application architecture

### 3.1 UI and navigation

`MainActivity` is the native host activity. It manages profile setup, the app shell and primary navigation (Home, Week, Money, Study and Settings), and delegates feature operations to specialised classes.

`TimetableImportActivity` is a separate activity for selecting, reading, reviewing and activating a personal timetable.

### 3.2 Timetable domain

The timetable path is structured around one repository abstraction:

```mermaid
flowchart TD
    UI[Home / Week / Attendance / Reminders / Widget]
    Repo[TimetableRepository]
    Custom{Approved custom timetable exists?}
    CustomStore[CustomTimetableStore]
    College[CollegeScheduleData]
    Catalog[CollegeCatalog]
    NMIET[TimetableData / FirstYearTimetableData]
    DYP[DyPatilTimetableData]
    UI --> Repo
    Repo --> Custom
    Custom -->|Yes| CustomStore
    Custom -->|No| College
    College --> Catalog
    College --> NMIET
    College --> DYP
```

The repository applies a clear precedence rule:
- If `CustomTimetableStore.hasSchedule(context)` is true, the approved personal timetable is returned.
- Otherwise, the selected profile is routed to the bundled institution timetable by `CollegeScheduleData`.

This makes the timetable source consistent for screens and Android system integrations that query the repository.

### 3.3 Timetable import pipeline

```mermaid
flowchart TD
    Pick[Android system document picker]
    Bytes[Read selected document bytes]
    Type{PDF or image?}
    Pdf[PdfRenderer page rasterisation]
    Image[Bitmap image decoding]
    OCR[Bundled ML Kit Text Recognition]
    Grid[TimetableGridParser]
    TextParse[TimetableAiService text-position parser]
    Normalize[validateAndNormalize]
    Review[Editable preview / overlap warnings]
    Confirm[Student confirmation]
    Save[CustomTimetableStore]
    Repo[TimetableRepository]
    Pick --> Bytes
    Bytes --> Type
    Type -->|PDF| Pdf
    Type -->|JPG / PNG / WEBP| Image
    Pdf --> OCR
    Image --> OCR
    OCR --> Grid
    Grid -->|Recognised grid| Normalize
    Grid -->|No grid| TextParse
    TextParse --> Normalize
    Normalize --> Review
    Review --> Confirm
    Confirm --> Save
    Save --> Repo
```

The parser may reject an unsafe multi-batch fallback rather than silently turning merged text into one class. A successful parse still requires human comparison and confirmation.

### 3.4 Attendance domain

`AttendanceStore` stores session records in Android app preferences. Its meeting key incorporates the actual class meeting details and college/group context so duplicate taps can be treated consistently. It calculates subject-level attended/held statistics and target-related values.

Attendance is not sourced from institutional systems; the student maintains the ledger.

### 3.5 Study planner domain

`StudentPlannerStore` stores assignment, exam and task items. `StudentPlannerScheduler` schedules reminders and `PlannerReminderReceiver` receives the local reminder event.

### 3.6 Money domain

The current Android source supports only the optional payment-notification path:

```mermaid
flowchart LR
    Android[Android notification stream]
    Consent{System access AND in-app opt-in?}
    Listener[TransactionNotificationListener]
    Filter[TransactionNotificationAccess]
    Service[PaymentAlertService]
    Parser[PaymentTransactionParser.parseNotification]
    Dedup[ExpenseStore duplicate check]
    Store[ExpenseStore]
    Android --> Listener --> Consent
    Consent -->|No| Drop[Ignore]
    Consent -->|Yes| Filter --> Service --> Parser --> Dedup --> Store
```

The listener can see notification previews after the student grants the OS-level notification-listener permission. The app applies a second opt-in, filters candidate events, processes the preview in memory and stores only derived transaction fields plus a duplicate fingerprint. It does not read an SMS inbox, receive SMS broadcasts or connect to bank account APIs. PaymentTransactionParser also retains bank-alert text-format fixtures for regression coverage; the parser has no Android SMS platform integration.

### 3.7 Android platform integrations

- `NotificationScheduler` schedules upcoming class and money-alert notifications.
- `ClassReminderReceiver`, `ExpenseDailyAlertReceiver`, `PlannerReminderReceiver` and `LiveStatusReceiver` receive scheduled events.
- `BootReceiver` responds to boot/package-replacement events to support rescheduling.
- `NextClassWidgetProvider` renders the next timetable class on the Android home screen.
- `LocalDataBackup` exports and restores the app's local preference values through a user-selected JSON file.

## 4. Optional Google AI architecture

The Android Study Coach uses Firebase AI Logic with the Gemini Developer API model `gemini-4-hydrogen`. The student enters an academic topic, chooses explain/plan/quiz mode, reviews the privacy notice and explicitly consents. `StudyCoachInputPolicy` validates the topic and builds the prompt; `StudyCoachUsageStore` applies a five-request-per-India-day local guard; Firebase AI Logic sends the request through Google's proxy. Debug builds use the Firebase App Check debug provider and release builds use Play Integrity. The response is displayed in the activity and is not saved to the student's profile or backup.

This is the only current cloud-backed student feature. Firebase Authentication, Firestore, Cloud Messaging, remote timetable sync and Admin broadcast are not implemented.

## 5. Browser architecture

The browser application is a separate React/Vite single-page app:
- `src/main.jsx` mounts `src/App.jsx`.
- `src/App.jsx` owns the browser prototype's view state and feature interactions.
- `src/data.js` supplies the sample timetable, subjects, campus-guide locations and initial data.
- Browser profile/theme/attendance/tasks/expense settings are read from and written to `localStorage`.
- `public/service-worker.js` caches the app shell and same-origin static assets to support offline reopening after the initial successful visit.
- `vite.config.js` sets the production base path to `/NextBell/`.

No API client or Firebase web SDK is imported by the current browser application.

## 5. Admin companion architecture

The Admin module is a standalone Android application with its own package and preferences. It stores local draft announcement data. The UI explicitly reports that cloud delivery is not connected. There is no message broker, Firebase Cloud Messaging integration or server publishing API in this branch.

## 6. Data boundaries

| Data category | Android storage/processing | Browser storage/processing |
|---|---|---|
| Student profile | App-private SharedPreferences | Browser localStorage |
| Approved timetable | App-private SharedPreferences via CustomTimetableStore | Sample fixture/state in browser prototype |
| Attendance | AttendanceStore preferences | Browser state/localStorage |
| Assignments/tasks | StudentPlannerStore preferences | Browser state/localStorage |
| Expenses | ExpenseStore / RecurringExpenseStore preferences | Browser state/localStorage |
| Uploaded timetable source | Processed locally; temporary PDF cache file removed after use | Not part of browser timetable-import path |
| Static web assets | Not applicable | Service worker / Cache Storage |

The Android and browser records are separate. The current product does not have a central source of truth for multiple devices.

## 7. Key architectural decisions

### Local-first over backend dependency

The current target is a dependable single-device student workspace. Timetable reading and core records do not depend on an Internet connection or cloud service. This avoids requiring institutional API access for the initial product.

### Shared timetable repository

A single routing layer avoids feature-by-feature timetable selection logic. It also allows a user-approved custom schedule to supersede bundled schedules consistently.

### Review gate for document extraction

An OCR result is a proposal, not a verified timetable. The app exposes edits and requires confirmation before saving.

### Separate browser and native stores

The browser app is currently a companion prototype. Keeping its storage boundary explicit prevents a false promise of automatic sync.

## 8. Files that are not evidence of active cloud services

The root `firebase.json` references a Firestore rules path that is not present in this branch and is not used by the current application. The Android app does include Firebase AI Logic and App Check for the optional Study Coach. It does not implement Firebase Authentication, Firestore student-data sync, Cloud Messaging or Admin publishing. The browser app has no Firebase SDK integration.

Historical Firebase-related branches exist in the repository. They are not part of the current `hackathon` branch implementation unless code is merged into this branch and verified.


## 9. Optional Firebase AI Logic path

The AI Study Coach is an isolated network feature; it is not part of the local timetable pipeline.

```mermaid
flowchart LR
    Student[Student]
    Screen[StudyCoachActivity]
    Policy[Input validation and consent]
    AppCheck[Firebase App Check]
    Proxy[Firebase AI Logic proxy]
    Gemini[Gemini Developer API<br/>gemini-4-hydrogen]
    Result[Response displayed in activity]
    Student --> Screen --> Policy
    Policy --> AppCheck --> Proxy --> Gemini
    Gemini --> Proxy --> Result
```

Only the topic the student enters and the selected response mode are included. There is no read path from this feature to profile, timetable, attendance, planner, SMS or expense stores. Firebase AI Logic provides the proxy path; no Gemini API key is embedded in the APK. App Check attests requests. Debug uses a registered debug token; release uses Play Integrity.

The Android manifest's Internet permission exists for this opt-in feature. The timetable importer remains on-device and does not upload documents.

## 10. Google service boundaries

| Google component | Role in the current branch | Important boundary |
|---|---|---|
| ML Kit Text Recognition (bundled) | On-device Latin/Devanagari timetable OCR | Does not upload the timetable |
| Firebase AI Logic | Client SDK/proxy for Study Coach | Sends only user-entered topic after consent |
| Gemini Developer API, Gemini 4 Hydrogen | Generates academic explanations/plans/quizzes | Free tier has limited quotas and prompt-use terms |
| Firebase App Check | Attestation for AI Logic requests | Debug token is private; release uses Play Integrity |

No Firebase Authentication, Firestore sync, Cloud Messaging, Remote Config, Crashlytics or Admin broadcast path is implemented in this release.

## 11. Firebase project configuration

`google-services.json` is intentionally ignored by Git and is not committed. It is needed only when the owner enables the AI feature. The app remains buildable without it. Firebase identifiers are not passwords; service protection relies on App Check, correct provider configuration and quota management. A Gemini API key must never be embedded in the app.
