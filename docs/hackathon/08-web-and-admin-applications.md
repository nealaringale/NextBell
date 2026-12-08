# 08 — Web and Admin Applications

## 1. Why there are three application surfaces

The repository contains:
- the Android student application;
- a React/Vite browser dashboard prototype;
- a separate Android Admin draft tool.

The Android application contains the most complete student workflow. The web companion is useful for browser access and the hackathon website requirement, but it does not share a live backend with Android. The Admin tool is a local draft prototype, not a production announcement service.

## 2. React/Vite browser companion

### Technology

- React 19.3.0
- Vite 8.3.1
- JavaScript ES modules
- Browser `localStorage`
- Same-origin service worker and Cache Storage for the static application shell

The root `index.html` mounts `src/main.jsx`, which mounts `src/App.jsx`. The production Vite base path is `/NextBell/`.

### Current user-facing scope

The browser prototype includes:
- student profile and roll-number/batch handling for the sample timetable;
- a Today view with current/next-class context;
- weekly timetable browsing and batch filtering;
- attendance marking and subject summaries;
- assignment/exam/task creation and completion;
- manual expense entry, category totals and daily spend view;
- recurring expense state and daily spending limit controls;
- campus-guide information;
- theme selection;
- browser-local backup/export/import helpers and demo-data reset.

### Data source

`src/data.js` contains the sample timetable, subject metadata, themes, categories and campus-guide fixture data. The source file identifies its timetable fixture as NMIET FE Division B, effective 16 September 2026, Revision 00.

This browser fixture must not be confused with the complete native Android timetable catalogue. The Android data model supports the NMIET and DYPIT catalogues and custom timetable import; the browser is a separate demonstration dataset.

### Persistence and offline behaviour

The browser stores records under its own `localStorage` keys, including profile, theme, attendance, tasks, expenses, recurring expenses and daily limit.

The service worker:
1. fetches the application shell during installation;
2. parses same-origin asset references from the shell;
3. caches static JS/CSS assets;
4. serves cached assets where possible;
5. falls back to the cached app shell for navigation when offline.

This is static-shell offline support. It does not synchronise records to Android or to a server.

## 3. Browser backup helper

`src/backupUtils.js` writes a JSON document using the shared format identifier `com.nealaringale.nextbell.backup` and schema version 1. It includes a limited set of profile, attendance, task, expense, theme and daily-limit fields.

The helper was designed to resemble the Android backup envelope, but full round-trip compatibility across every data type has not been independently verified by a dedicated interoperability test. Treat browser/Android backup transfer as a manual feature that needs validation with disposable test data before depending on it for important records.

## 4. Deployment workflow

`.github/workflows/deploy.yml`:
- checks out the selected branch;
- installs Node.js 22;
- installs dependencies;
- runs `npm run build`;
- configures GitHub Pages;
- uploads the `dist/` directory;
- deploys the Pages artifact for non-PR runs.

`vite.config.js` sets the production base to `/NextBell/`. The expected project path is therefore the repository's GitHub Pages URL with that path segment. The existence of the workflow does not by itself prove that the live site is currently accessible: confirm the deployment job and open the resulting URL before submission.

The local web build workflow `.github/workflows/web-local-check.yml` runs `npm ci` and `npm run build` on the hackathon branch.

## 5. Android Admin companion

The Admin app has its own Android module under `android/admin/` and its own application ID, `com.nealaringale.nextbelladmin`.

Current capabilities:
- create a draft title and body;
- choose an audience;
- choose announcement type (general update, timetable change, assignment/deadline, exam notice, holiday/cancellation);
- choose priority (normal, important, urgent);
- save and render local drafts.

Its status screen states: “Setup mode · Cloud delivery not connected.” Drafts are saved to the Admin app's own local preferences.

There is no backend API, authentication, FCM token registry, remote database or student-device broadcast implementation in this branch. Do not demo the Admin companion as if a Publish button sends messages to students.

## 6. Recommended hackathon demonstration

For the main judging demonstration:
1. Use the Android student app for timetable, attendance, planner and money functionality.
2. Use the browser companion to demonstrate the React/Vite dashboard and its local browser workflow.
3. Mention the Admin screen only as a local draft prototype if relevant; do not position it as a production admin system.
4. State clearly that Android and browser stores are separate and that cloud sync is not currently implemented.


## 7. AI Study Coach boundary

The optional Firebase AI Logic/Gemini Study Coach is implemented in the Android student app only. The browser companion does not use Firebase or Gemini and does not share the Android prompt, profile or records. The Admin draft tool is also separate and does not publish announcements.
