# NextBell Desktop 0.7.2

This is the first desktop client branch for the NextBell 0.7.2 release line. It packages the existing React planner interface in a secured Electron window and produces installable desktop builds for Windows, macOS and Linux.

## What works in this initial desktop port

- Today and Week timetable views (the current React timetable catalogue is NMIET FE Division B).
- Attendance ledger, percentage target and bunk calculations.
- Assignment, exam and task planning.
- Manual expense and income entry, category breakdowns and daily spending limits.
- Themes, profile settings and local persistence.
- JSON export and restore using the typed backup envelope understood by Android `LocalDataBackup.java`.
- Optional Firebase email sign-in and Firestore sync using the same NextBell project and account as Android.

The app starts with an empty attendance, task and expense ledger on a new desktop installation. It does not pre-populate the sample transactions and attendance used by the older browser demo.

## Desktop-only limitations in 0.7.2

This is a desktop client port, not a byte-for-byte execution of the Android APK. Android-specific SMS receivers, notification-listener access, Android alarms, the Android home-screen widget and Android permission screens do not exist on desktop and are not included.

The React client currently carries the NMIET Division B timetable catalogue. Full timetable parity for NMIET divisions A–P and D. Y. Patil divisions A–T is a follow-up porting task; changing the profile to another division does not yet load those Android-only timetable datasets.

## Development

Requirements: Node.js 22 or newer.

From the repository root:

```sh
npm ci
npm --prefix desktop install
npm run desktop:dev
```

The desktop development command starts Vite and Electron together.

## Build installers

```sh
npm ci
npm --prefix desktop install
npm --prefix desktop run dist
```

Output is written to `desktop/release/`: Windows NSIS installer (.exe), macOS disk image (.dmg), Linux AppImage and Debian package (.deb).

The GitHub Actions workflow `.github/workflows/desktop.yml` builds platform-native artifacts from this branch. Firebase sync is enabled in CI when the existing `VITE_FIREBASE_*` repository secrets are configured.

## Data and privacy notes

Local records are stored in the desktop app's private Electron/Chromium profile. Cloud sync is optional. When enabled, use the same Firebase email/password account as on Android.

The desktop backup is a readable JSON file. Treat it as sensitive because it can contain the profile, attendance, planner items, expenses and recurring-expense rules. Keep exported copies private.
