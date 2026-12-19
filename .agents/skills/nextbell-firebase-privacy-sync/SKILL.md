---
name: nextbell-firebase-privacy-sync
description: Maintains NextBell Firebase Authentication, Cloud Firestore sync, account isolation, offline merge behaviour, security rules, backups, and privacy-sensitive transaction data. Use for any cloud, authentication, backup, SMS, or user-data changes.
---

# NextBell Firebase, Sync and Privacy

## Existing model

- Cloud Sync is optional; the app is local-first.
- Firebase Authentication uses email/password.
- Android and supported web/desktop clients share the same Firebase project and per-user record model.
- Firestore records are stored under `users/{uid}/records`.
- The root `firestore.rules` must restrict a signed-in user to their own UID path. Never make reads or writes public.
- Android Firebase client configuration is local at `android/app/google-services.json` and must remain ignored. Web config is provided through `VITE_FIREBASE_*` environment variables. Never commit private keys or service-account credentials.

## Data integrity

1. Trace both local persistence and cloud upload/download before changing a field or data type.
2. Keep record IDs stable across clients. Avoid creating duplicate entries during migration or retry.
3. Preserve deletion tombstones so offline clients do not resurrect deleted records.
4. Respect the current conflict model: separate records merge independently; simultaneous edits to the same record currently use Firestore last-write-wins. Do not claim field-level merge.
5. On account switch, verify that prior-account local synced data is cleared before loading the new account. Never display one student's private data to another.
6. Preserve cross-platform attendance meeting keys and backup-schema compatibility.
7. Handle offline queues, retries, partial configuration, sign-out, and permission/rule failures.
8. Avoid silent destructive migrations. Provide a reversible migration or backup path and tests.

## SMS and financial privacy

- Raw SMS text and full notification contents must not be stored, uploaded, or logged.
- Persist only the minimum parsed transaction fields and duplicate fingerprints required for the feature.
- Keep SMS inbox import, ongoing SMS reception, and notification-listener fallback distinct, opt-in capabilities.
- Do not request READ_SMS merely to support ordinary transaction notifications; the 30-day inbox import is a separate user-selected operation.
- Keep prominent disclosures, consent, privacy policy, Play Console declarations, and actual data flows aligned.
- Treat JSON backup files as sensitive: they may contain profile, attendance, planner, and finance information.
- Never expose transaction metadata, attendance, roll numbers, or personal profile data in logs or error telemetry.

## Tests and review

Check `FirebaseSyncManager.java`, `firestore.rules`, `src/cloudSync.js`, `src/backupUtils.js`, and Android backup code as relevant. Test duplicate sync, offline/reconnect, record deletion, same-record conflict, user switching, malformed records, and backup round trips. Keep platform-specific differences explicit.
