# 07 — Data Protection, Privacy and Security

## 1. Executive privacy model

NextBell is **local-first, single-device software** for its core student workflows. It does not provide student accounts, a remote student-record database, institutional LMS access or automatic cross-device synchronisation.

There are two important exceptions to a strict offline model:

1. The optional Study Coach sends the academic topic and selected response mode that the student submits to Google through Firebase AI Logic.
2. The optional payment-notification feature receives Android notification previews after the student grants notification-listener access and separately enables the feature in NextBell.

This document describes the current `hackathon` source. It is not a security certification, legal opinion or guarantee that a platform review will approve a release. Always review the exact release artifact and current platform policies before distribution.

## 2. Data inventory and storage locations

| Data category | Primary source | Current storage / processing | Cloud transfer |
|---|---|---|---|
| Student profile | Student setup | App-private Android preferences | None by core profile flow |
| Built-in timetable | Bundled institution data | App resources / local repository | None |
| Imported timetable | User-selected PDF/image | Local file read, local ML Kit OCR, local parser; approved schedule saved locally | None by importer |
| Attendance | Student input | App-private local preferences | None |
| Assignments, exams and tasks | Student input | App-private local preferences | None |
| Expenses and budgets | Student input or parsed notification | App-private local preferences | None |
| Payment notification preview | Android notification-listener API | In-memory filtering/parsing; derived fields and operational metadata stored locally | No NextBell backend upload |
| Study Coach prompt | Student-entered topic + response mode | Sent to Google through Firebase AI Logic after consent; local daily usage counter | Google AI service |
| Browser companion records | Browser user input | Browser `localStorage` | None by current browser code |
| Admin announcement drafts | Admin operator | Admin app's local preferences | No broadcast backend |

The browser companion, Android Student app and Android Admin app do not share a cloud datastore. A browser-local record is not automatically visible in the Android app.

## 3. Android manifest permissions and sensitive access

The current Student manifest declares:
- `POST_NOTIFICATIONS` — allows user-visible app notifications on Android versions that require runtime permission.
- `INTERNET` — required for the optional Firebase AI Logic Study Coach request.
- `RECEIVE_BOOT_COMPLETED` — supports rescheduling relevant local reminders after device restart.

The manifest does **not** declare `READ_SMS` or `RECEIVE_SMS`, and the SMS broadcast receiver has been removed from this branch.

The payment-notification listener is protected by Android's `BIND_NOTIFICATION_LISTENER_SERVICE` service permission. The user must explicitly enable NextBell in Android's Notification Access settings. This is a broad, sensitive operating-system capability: the listener may receive notification previews beyond the subset NextBell ultimately recognises as payment events.

### Two independent controls

- **System-level control:** the user grants or revokes notification access in Android settings.
- **Application-level control:** the user separately enables or disables automatic payment tracking in NextBell.

The service re-checks both controls while handling a candidate event. A backup restore does not regrant notification access or re-enable application consent. A user must deliberately opt in again after restoring data.

## 4. Payment-notification data lifecycle

1. Android dispatches a notification callback to `TransactionNotificationListener`.
2. The listener ignores NextBell's own package and checks the app-level tracking flag and Android notification access.
3. It reads notification preview fields in memory and applies package/content heuristics.
4. A candidate is handed to `PaymentAlertService`, which validates payload length, calls the notification parser and performs duplicate detection.
5. Only derived transaction details, a duplicate fingerprint, source package metadata and operational status are retained.
6. The transaction is visible in the local Money ledger for student review.

The system-level listener is inherently capable of receiving sensitive previews. NextBell's filtering reduces what it processes; it does not make the OS permission narrow or guarantee that unrelated notification data never enters the process. The app should not log raw notification payloads or introduce analytics that capture them.

The feature is best-effort and rule-based. Notifications may be hidden, truncated, duplicated or formatted differently across app versions. Students should review the resulting record and must retain manual expense entry as a reliable fallback.

## 5. Timetable-import data lifecycle

- The app uses Android's document picker so the student selects the PDF or image.
- PDF pages are rendered locally with Android `PdfRenderer`.
- Image/PDF page bitmaps are passed to bundled ML Kit text recognition.
- The timetable parser uses text and spatial/cell geometry to infer sessions.
- Validation warnings and an editable preview appear before activation.
- The student explicitly confirms the schedule; only the approved timetable representation is persisted.

The current importer does not call Gemini, Firebase AI Logic, a remote OCR service or an external document-upload API. OCR output is not equivalent to a verified schedule: the student review/activation gate is essential.

## 6. Optional Study Coach data lifecycle

The Study Coach is not part of the default offline path.

- The student types a topic and chooses a response mode.
- An in-app notice explains that this request is sent to Google; the student must affirm consent for the request.
- `StudyCoachInputPolicy` screens for empty/oversized topics and some common personal identifiers.
- The app sends only the entered topic and selected mode; it does not automatically attach profile, roll number, college, timetable, attendance, assignments, notification contents, merchant names or expense records.
- Firebase AI Logic routes the request through Firebase's proxy to the configured Gemini model.
- App Check is configured with a debug provider for development and Play Integrity for release builds. Firebase Console enforcement and a real release-like request must be verified for the target project before public demonstration.
- A local daily request counter is a courtesy guard, not a server-enforced quota or a security boundary. Clearing app data can reset it.

A client-side text filter cannot guarantee that users never enter personal information. Students should only submit non-sensitive academic topics. Review Google's current AI service terms and data-use terms for the selected billing tier before enabling the feature for real users.

## 7. Backup and restore contract

`LocalDataBackup` uses a versioned JSON format with:
- a fixed format identifier;
- schema version;
- creation timestamp;
- app version;
- encoded preference values and explicit value types.

Safety controls in the current implementation include:
- bounded input size and maximum preference count;
- validation of the format identifier and schema version;
- validation of preference keys and value types;
- rejection of malformed values and oversized files;
- exclusion of permission, consent, diagnostic and cloud-runtime preferences from portable exports;
- restoration as an overlay rather than clearing the entire preference store;
- a forced-off payment-notification tracking state after restore.

This is a data portability feature, not an encrypted vault. The exported JSON is human-readable and can contain student profile, attendance, timetable, planner and expense data. Anyone who can read the file can inspect its contents. Store it privately and do not upload real student backups to public issues, pull requests or demo repositories.

## 8. Browser and Admin data boundaries

The browser companion uses browser `localStorage` and a service worker for static app-shell caching. Local storage is scoped to the browser profile/origin and is not an encrypted database. Anyone using the same unlocked browser profile may access that local data.

The Admin companion is currently a local announcement-draft utility. It does not have a connected server, role management, multi-admin collaboration, push-notification publishing or student broadcast service. Do not present the Admin companion as an operational campus broadcast system.

## 9. Threat model and residual risks

| Threat | Mitigation present in source | Residual risk / required validation |
|---|---|---|
| Untrusted backup JSON | Input bounds, schema/type/key validation, protected-key exclusion, overlay restore | Fuzz parser and test round trips across old schema-v1 backups |
| Restore re-enables sensitive features | Consent/runtime keys excluded; tracking forced off | Test on an upgraded install with prior notification consent |
| Excessive notification access | Explicit Android settings grant plus in-app opt-in and package/content heuristics | OS permission remains broad; test revocation and listener disconnect behaviour |
| Incorrect transaction extraction | Rule-based parser, duplicate checks, local review and manual correction | False positives/negatives remain; validate multiple real app templates with redacted fixtures |
| Timetable OCR misclassification | Local parsing, warnings, editable preview and confirmation gate | Requires labelled image/PDF corpus and device performance testing |
| Study Coach input disclosure | Per-request consent, limited payload, identifier heuristics, App Check integration | Users can type sensitive data; verify project enforcement, retention terms and quota policy |
| Browser-local data exposure | Same-origin browser storage, local-only implementation | Shared browser profiles and XSS remain relevant |
| Secret leakage | Git ignore patterns and CI secrets for private signing/Firebase config | Review repository history, Actions logs and all release artifacts |
| Supply-chain compromise | Locked npm dependencies and Gradle/Actions automation | Add dependency review, keep actions/dependencies updated and inspect update PRs |

## 10. Security verification checklist

Before each public build:
- [ ] Confirm the merged manifest contains no SMS read/receive permission or SMS broadcast receiver.
- [ ] Verify the notification-listener and in-app opt-in are both required for automatic transaction processing.
- [ ] Revoke notification access and confirm processing stops.
- [ ] Disable tracking in-app and confirm queued notification work re-checks the flag.
- [ ] Confirm no raw notification title/body text appears in preferences, logs, crash reports or exported backups.
- [ ] Import malformed, oversized and older schema-v1 backup files; verify invalid input leaves current data unchanged.
- [ ] Confirm backup restore does not re-enable notification tracking.
- [ ] Confirm the timetable import does not upload the selected PDF/image.
- [ ] Confirm no Gemini request occurs before the explicit consent action.
- [ ] Verify App Check enforcement and Play Integrity on the configured release project.
- [ ] Confirm no Google/Firebase config, API key, upload keystore or password is committed.
- [ ] Reconcile privacy policy, data safety form, permission declarations and release manifest with the actual artifact.

## 11. Incident handling

If a suspected secret, personal-data leak or exploitable vulnerability is discovered:
1. Stop distributing affected artifacts and preserve the relevant commit/run identifiers.
2. Revoke or rotate exposed credentials in the issuing console; do not merely delete the secret from the latest commit.
3. Assess whether student data or notification content was exposed and preserve only the minimum evidence necessary.
4. Patch the issue, add a regression test and inspect repository history and CI logs.
5. Update this document and the public privacy notice when the actual data practice changes.

Use the repository's [Security Policy](../../SECURITY.md) for vulnerability reporting and disclosure expectations.