# 01 — Executive Summary

## Project

**NextBell — A local-first student workspace for everyday campus life**

**Challenge:** Campus & Industries | Build Smarter Ecosystems  
**Chosen vertical:** Campus  
**Primary user:** A college student managing recurring academic and personal responsibilities  
**Primary deliverable:** Native Android student application, supported by a React/Vite browser companion prototype

## The opportunity

A student's day is a connected sequence of activities, but the tools used to manage that day are often separate. The timetable is checked in one place, attendance in another, assignments in a notebook or messaging group, and spending in a payment history or spreadsheet. The student has to reconstruct the overall picture manually.

NextBell treats these records as parts of one daily workflow. The home screen answers the immediate question—what is happening now and what comes next—while the Week view, attendance ledger, study planner and Money area provide the supporting context.

This is a practical campus-product hypothesis, not a quantified research finding. The current repository does not contain survey results or a measured campus-wide pain-frequency study. A pilot should test the assumption with students from different divisions, branches and institutions.

## The product proposition

NextBell is designed as a personal campus workspace with four connected layers:

1. **Know the day.** A college-specific or student-imported timetable provides the schedule. The Home view surfaces the current/next class and a countdown; Week provides a browsable weekly view.
2. **Stay academically aware.** Attendance records can be marked against scheduled meetings; a target percentage and per-subject statistics help students understand their position. Assignments, exams and tasks can be tracked with due dates and priorities.
3. **Understand everyday spending.** Students can record expenses manually, inspect category/month totals, configure budget controls and optionally process supported SMS/payment-notification alerts after granting access.
4. **Keep the experience available.** Android data is stored locally. Class/planner reminders, a home-screen widget and an offline-capable browser shell support quick access without requiring a NextBell cloud account.

## Why the timetable is a product anchor

The timetable is not merely another page. It is the common context for the student's day. NextBell uses it for:
- the next-class card and time-left countdown;
- the Today and Week schedule;
- the course list shown in attendance;
- class reminder scheduling;
- the live-status view and Android home-screen widget.

A shared `TimetableRepository` keeps these consumers on the same schedule source. An approved personal timetable takes precedence over the bundled college timetable; without a custom import, the selected college's built-in data is used.

## Differentiating implementation choices

### College-aware schedules

The bundled catalogue includes:
- **NMIET:** First Year divisions A–P, with roll-derived practical/tutorial audience handling where the data defines it.
- **DYPIT:** First Year divisions A–T, with explicit practical-group selection because the supplied DYPIT master timetable does not provide roll-number ranges for those groups.
- **Custom college:** a student can import a personal timetable and use a seven-day personal schedule.

### Local document extraction

The personal import path accepts PDF, JPG, PNG and WEBP. It uses Android PDF rendering, bundled ML Kit OCR for Latin and Devanagari text, and Java parsing logic. The parser uses visible table geometry where it can: time headers, weekday labels, cell boundaries and internal batch lanes. It validates the result, exposes an editable preview and requires the student to confirm the timetable before activation.

This is **on-device OCR plus deterministic parsing**, not a cloud LLM or generative timetable model. It does not send the selected document to a remote service.

### Local-first data boundary

The Android manifest requests Internet access for the optional AI Study Coach. The uploaded timetable, attendance, planner and expense ledgers remain local; only the topic explicitly entered by the student is sent to Gemini after consent. The browser companion stores records in browser `localStorage`; the two platforms do not sync automatically. Optional SMS and notification access are permission-gated and used for local transaction parsing.

## Current delivery state

| Component | State | What that means |
|---|---|---|
| Android student application | Implemented; debug CI passes | Main native experience and local data workflows exist in source |
| NMIET/DYPIT timetable routing | Implemented | Built-in data is available for supported divisions/groups |
| Personal timetable import | Implemented with known limits | On-device OCR, grid-aware parsing, review/edit/activate flow |
| Attendance ledger | Implemented | Manual records keyed to a scheduled class meeting |
| Study planner | Implemented | Assignments, exams and tasks are stored locally |
| Money tracker | Implemented | Manual ledger, controls and optional alert ingestion |
| Browser companion | Functional prototype | React dashboard with browser-local persistence; not connected to Android |
| Admin companion | Local draft prototype | Announcement drafts only; cloud publishing is not connected |
| AI Study Coach | Implemented in source; Firebase configuration required | Firebase AI Logic with Gemini 4 Hydrogen; explicit per-request consent and local input guard |
| App Check | Implemented by build variant; Firebase registration required | Debug provider for development; Play Integrity for release |
| Firebase account/sync backend | Not implemented in this branch | No Authentication, Firestore sync or live student account service |
| Production OCR benchmark | Not established | No measured 99% claim or broad device/layout benchmark |

## Expected user value

The current implementation aims to reduce the number of separate places a student must consult for recurring daily planning. Its value should be evaluated through observable pilot outcomes rather than assumed:

- time required to identify the next class and its location;
- proportion of attendance sessions recorded against actual classes;
- number of upcoming tasks with a due date and priority;
- ability to detect daily or weekly spending against a configured limit;
- timetable import correction rate and time-to-activation;
- reminder delivery reliability across supported Android devices.

These are proposed evaluation measures, not reported results.

## The pitch in one sentence

**NextBell turns a student's timetable into a daily operating view—and keeps attendance, study commitments and everyday spending close to that day, with local-first data handling.**


## Optional AI Study Coach

The native Study screen includes three user-invoked modes: explain a concept, build a five-day revision plan and generate a five-question practice quiz. The Android client uses Firebase AI Logic with the Gemini Developer API backend and model `gemini-4-hydrogen`. The screen sends only the topic entered on that screen; it does not attach timetable, profile, attendance, planner, SMS or expense data. It displays a data-use notice and requires an explicit checkbox before sending.

Firebase App Check is configured as a debug provider in debug builds and Play Integrity in release builds. A Firebase project, Google Services configuration, enabled AI Logic provider and valid App Check registration are required for the live request. Without project configuration, local-first features remain usable while the AI feature stays unavailable.

The Gemini Developer API free tier currently offers no-charge input/output for this model with limited quotas, but free-tier prompts may be used to improve Google's products. Paid-tier data-use terms differ. Students must not submit personal or sensitive content. The five-request/day guard is a client-side courtesy limit, not a server-enforced quota or billing safeguard.
