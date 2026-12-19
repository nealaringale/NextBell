---
name: nextbell-testing-regression
description: Plans and executes focused tests, regression checks, Android lint/builds, desktop tests, and browser builds for NextBell. Use after implementation, when debugging failures, or before merging/releasing.
---

# NextBell Testing and Regression

## Testing principles

- Reproduce the issue and identify its root cause before editing.
- Add or update a regression test for every fixed bug where the behaviour can be tested.
- Prefer focused tests during iteration, then run the relevant full suite.
- Do not weaken assertions, delete tests, or skip a failing test merely to get a green build.
- Keep tests deterministic: use fixed dates, injected clocks where possible, and controlled fixtures.
- Cover null/empty/malformed input, boundary values, duplicate operations, account switching, offline conditions, and legacy data.
- Report exact commands and their observed results. A command not run is not a passing test.

## Android

From repository root:

```sh
cd android
gradle --no-daemon :app:testDebugUnitTest :app:lintDebug assembleDebug
```

Existing key suites include:
- `TimetableDataTest`
- `FirstYearTimetableDataTest`
- `CollegeTimetableDataTest`
- `DyPatilTimetableDataTest`
- `AttendanceStoreTest`
- `StudentPlannerStoreTest`
- `ExpenseStoreTest`
- `RecurringExpenseStoreTest`
- `SmsTransactionParserTest`

Use JDK 17, Android SDK platforms 35/36, Build Tools 36.0.0, and Gradle 8.13 as documented by this repository. Check the configured toolchain rather than silently upgrading it.

## Desktop and web

- Desktop backup tests: `npm run desktop:test`
- Desktop development: `npm ci`, `npm --prefix desktop install`, then `npm run desktop:dev`
- Desktop packaging: `npm --prefix desktop run dist` after installing the documented desktop dependencies.
- Legacy browser prototype production build: `npm run build`

Do not treat a successful Vite browser build as proof that the Android app or Electron installer works.

## Final regression report

Summarize behaviour tested, commands run, results, platform/device coverage, and remaining risks. Distinguish unit tests, lint, build, emulator/device tests, and visual/manual verification.
