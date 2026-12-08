# Contributing to NextBell

Thanks for helping improve NextBell. The goal is a dependable student workspace, with a source tree and documentation that judges and future maintainers can verify.

## Project surfaces

- `android/app` — native Android Student application (Java).
- `android/admin` — separate local announcement-draft companion (Java).
- repository root `src/` — React/Vite browser-local companion.
- `docs/hackathon/` — submission-facing product, architecture, security, test and release documentation.

These surfaces do not share a cloud student database. Keep that boundary explicit in code, UI copy and documentation.

## Working branch

The current competition work is maintained on `hackathon`. Do not push competition changes to `main` or `playstore` without explicit maintainer direction. Do not create long-lived repository branches casually: the supplied competition brief includes a one-branch repository condition that must be handled deliberately before submission.

For a contribution, use a fork or a short-lived working branch based on the latest `hackathon` head, then submit a reviewable change. Keep each pull request focused and describe which user journey it changes.

## Local prerequisites

- JDK 17.
- Android SDK Platform 36 and Build Tools 36.0.0.
- Gradle 8.13 available on PATH (the Android workflow provisions this version).
- Node.js 22 and npm for the browser companion.
- Android Studio and an Android device/emulator for UI and permission testing.

## Verification commands

From the repository root:

```bash
npm ci
npm run build
```

From the `android/` directory:

```bash
gradle --no-daemon :app:testDebugUnitTest
gradle --no-daemon :app:lintDebug
gradle --no-daemon :app:assembleDebug
```

The Android CI workflow runs unit tests, lint and debug builds and uploads debug APK artifacts. It does not replace real-device tests for notification access, alarms, OCR, widgets, screen readers or Play Integrity.

## Engineering standards

- Prefer small, reversible changes over broad rewrites of the large `MainActivity`.
- Keep UI code separate from persistence, parsing and scheduling logic when adding new features.
- Use integer paise for monetary values; avoid floating-point currency arithmetic.
- Validate external input at boundaries: document URIs, backup JSON, notification previews and AI prompts.
- Never log raw notification content, credentials, private student records or full backup documents.
- Make sensitive features opt-in, explain the capability before opening Android settings, and provide a clear off path.
- Avoid adding a permission or cloud service merely to increase the technology count.
- Keep the timetable activation review gate intact; OCR output is a proposal, not ground truth.
- Add deterministic unit tests for parsing, validation, storage and boundary conditions.
- Update the affected documentation page and the documentation index in the same change.

## Pull request checklist

- [ ] The change has a clear student/user problem and a defined scope.
- [ ] Android unit tests and lint pass when Android code changes.
- [ ] `npm run build` passes when browser code changes.
- [ ] New parsing/restore/permission logic has positive and negative tests.
- [ ] No secrets, personal data or raw notification previews are committed.
- [ ] Permissions and cloud-transfer behaviour are documented.
- [ ] Screenshots and demo data are synthetic or redacted.
- [ ] Limitations and manual-validation needs are stated.
- [ ] README and relevant `docs/hackathon/` pages agree with implementation.

## Documentation rule

Code is authoritative for implemented behaviour. When implementation changes, update:
1. feature specification;
2. system architecture and data lifecycle;
3. privacy/security threat model;
4. test matrix;
5. project file structure and release/submission notes when relevant.

Do not claim a feature is deployed, tested on devices, accurate or production-ready unless there is evidence for that exact claim.
