# 07 — Data Protection and Privacy

## 1. Privacy model

The current NextBell `hackathon` branch is designed around a **local-first, single-device** operating model. It does not have an account service, remote database or automatic cross-device synchronisation path.

This is a description of the current source code, not a substitute for a formal privacy review or legal advice. Before public distribution, permission disclosures, privacy-policy wording and Play Console declarations must be checked against the exact release build and applicable platform policies.

## 2. Android data storage

The Android app uses app-private SharedPreferences stores. Important data classes include:
- selected student profile and college/division/batch;
- custom approved timetable JSON;
- attendance session records and target percentage;
- assignments/exams/tasks;
- expense records and spending controls;
- recurring-expense rules;
- payment-alert processing status and duplicate fingerprints;
- theme and notification preferences.

The application manifest sets `android:allowBackup="false"`. The application also provides a user-directed JSON export/restore flow through `LocalDataBackup`.

## 3. Browser data storage

The React/Vite browser companion stores its own profile, theme, attendance, tasks, expenses, recurring entries and daily limit in browser `localStorage`. Its service worker caches the static application shell and same-origin assets so the interface can reopen offline after a successful first visit.

Browser local storage is not the same store as Android SharedPreferences. A browser user and an Android user do not share records automatically.

## 4. Timetable document handling

The timetable import path:
- reads the selected URI locally;
- rasterises PDF pages through Android `PdfRenderer`;
- invokes bundled ML Kit OCR;
- parses the resulting text and cell geometry locally;
- deletes the temporary PDF cache file in the cleanup path;
- persists only the approved extracted timetable JSON and related profile metadata.

No Gemini API, Firebase AI Logic, remote OCR service, HTTP inference endpoint or document-upload API is used by this importer.

## 5. SMS and notification permissions

The Android manifest declares:
- `POST_NOTIFICATIONS` — for user-visible notifications on supported Android versions;
- `RECEIVE_SMS` and `READ_SMS` — for optional transaction-alert capture and user-initiated recent inbox import;
- `RECEIVE_BOOT_COMPLETED` — for rescheduling supported background work after device restart;
- an optional telephony feature declaration (telephony hardware is not required).

The transaction-notification listener also uses Android's protected notification-listener service permission. The student must explicitly grant notification access in system settings.

### Data-processing behaviour

- SMS tracking is disabled by default in the service preference.
- Incoming SMS is parsed for a completed financial transaction and only derived transaction fields are saved to the ledger.
- User-initiated recent inbox import is bounded to a 30-day window and a maximum scan of 2,000 messages per run.
- Notification processing checks user enablement, notification access, supported source/app context and financial-content cues.
- Duplicate detection uses fingerprints/reference details to reduce repeated imports.
- Raw SMS/notification text is not stored as a transaction ledger field by the current processing service.

### Limitations and user control

- Provider templates change; amount, merchant or direction can be missing or ambiguous.
- Some notification sources hide the full transaction details.
- Permission revocation or Android background restrictions may stop future capture.
- The user must be able to disable tracking and review imported records.
- Notification-listener access is sensitive because Android exposes notification contents to the listener service. The permission should only be enabled for the disclosed transaction-tracking purpose.

Do not describe this as a direct bank integration. NextBell parses supported local message/notification content; it does not connect to bank account APIs.

## 6. Backup and restore

`LocalDataBackup` writes a readable JSON document containing:
- format identifier;
- schema version;
- creation timestamp;
- app version;
- encoded preference values.

The current implementation applies input bounds (including file-size and preference-count limits) and restores values into local preferences.

**Backup sensitivity:** the export is readable JSON, not an encrypted cloud vault. Anyone who obtains the file may be able to read profile, timetable, attendance, tasks and expense values. Store it in a private location and do not share it publicly.

## 7. Network and Firebase status

The Android manifest includes `android.permission.INTERNET` for the optional Study Coach. Core schedule, attendance, planner, spending and timetable OCR workflows remain local. The Android build includes Firebase AI Logic and App Check SDKs; Firebase project configuration is optional for compiling and using the local-first features.

The root `firebase.json` references a Firestore rules path that is not present in this branch and is not used by the current implementation. The Android app uses Firebase AI Logic only for the optional Study Coach and App Check for attestation. It does not implement Firebase Authentication, Firestore sync, cloud timetable storage or Firebase Cloud Messaging. The browser companion has no Firebase integration.

## 8. Privacy threat considerations

| Risk | Current mitigation / design | Remaining consideration |
|---|---|---|
| Uploaded timetable disclosure | Local-only OCR; no remote upload in importer | Validate on-device file lifecycle and logs on physical devices |
| Shared-device access | App-private Android storage | Device unlock and Android account security remain relevant |
| Backup file exposure | User chooses export destination; readable schema | Export is not encrypted; user must protect file |
| Excessive SMS/notification collection | Optional permission and local parser | Permission review, disclosure and source filtering remain critical |
| Incorrect transaction extraction | Rule-based parsing, duplicate checks, manual ledger review | False positives/negatives remain possible |
| Browser profile exposure | Browser localStorage | Anyone with access to the same browser profile may access stored data |
| Cross-device data mismatch | No automatic sync claim | Separate stores require explicit backup/restore |

## 9. Security review checklist before public deployment

- Verify every Android permission against actual user-facing functionality.
- Review the first-run and Settings disclosures for SMS and notification access.
- Confirm that SMS bodies and notification payloads are not logged or persisted.
- Verify local backup contents, size limits and failure behaviour.
- Test revocation of SMS, notification and notification-listener access.
- Review exported backup file sensitivity and user guidance.
- Inspect browser storage and service-worker caches for unintended sensitive content.
- Reconcile the privacy policy and public account/data-deletion pages with the actual feature set.
- Do not add Firebase services or cloud sync without a separate data-flow, rules, consent and security design.


## 10. AI Study Coach data handling

The Study Coach uses Gemini Developer API through Firebase AI Logic. It sends only:
- the topic string entered by the student;
- the selected response mode;
- app-authored prompt instructions.

It does not access the saved profile, timetable, attendance, planner, SMS, notification payloads, expenses or backups. The UI explains the transfer and requires per-request consent. The app's best-effort client-side filter rejects email-like strings, Indian mobile numbers and long digit sequences, but no regex can guarantee that a user never enters sensitive information.

**Free-tier data-use trade-off:** as of 8 December 2026, the Gemini Developer API pricing page lists standard text input/output for Gemini 4 Hydrogen as free of charge on the Free tier, but free-tier content may be used to improve Google's products. The Paid tier lists different data-use terms. Do not submit personal/sensitive content on the free tier. Pricing and model availability can change.

The five-request daily limit is stored locally and can be reset by clearing app data; it is a courtesy control, not an anti-abuse or billing control. App Check provides app/device attestation. The owner must separately monitor provider quotas.

## 11. App Check and environment separation

- Debug variant: App Check debug provider. Obtain the local debug token from Logcat and register it under Firebase Console → Security → App Check → Apps → Manage debug tokens. Never commit or share the token.
- Release variant: Play Integrity provider. Register the Android app and relevant signing certificate in Firebase Console.
- Firebase automatically enforced App Check for Firebase AI Logic from 2 November 2026. Requests without valid attestation may be rejected.
- Replay protection / limited-use tokens are not enabled in this code. Do not enable replay protection until the client implements and tests limited-use token support.
