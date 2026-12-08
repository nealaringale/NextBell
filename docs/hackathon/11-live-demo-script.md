# 11 — Live Demonstration Script

## 1. Demo objective

The demonstration should prove that NextBell is a usable campus tool, not just a collection of screens. The recommended story is:

**A student sets up a schedule → sees the day → records attendance and upcoming work → understands spending → keeps the schedule available through reminders and a widget.**

Use the Android student app for the integrated workflow. Use the browser companion separately to demonstrate the React/Vite dashboard. Do not imply that the two surfaces share live cloud data.

## 2. Recommended duration: 5–6 minutes

| Time | Segment | What the judges should see |
|---|---|---|
| 0:00–0:30 | Opening and problem | The fragmented student workflow and the campus vertical |
| 0:30–1:10 | Product overview | Home, next-class hero and daily schedule |
| 1:10–2:20 | Timetable personalisation | College/batch selection or personal timetable import and review |
| 2:20–3:00 | Attendance and Study | Mark a class and create an assignment/task |
| 3:00–3:45 | Money | Add a manual expense and show budget/daily controls |
| 3:45–4:25 | Reminders and glanceable use | Show reminder settings or the widget |
| 4:25–5:00 | Web companion | Open the React/Vite browser dashboard and show local functionality |
| 5:00–5:40 | Architecture, privacy and limits | Explain local processing, separation of stores and current gaps |
| 5:40–6:00 | Close | Summarise student value and next validation milestone |

## 3. Opening script

“Students manage a connected day using disconnected tools. A timetable tells them where to go, attendance records where they have been, a task list tells them what is due, and payment history tells them what they have spent. NextBell is a student workspace that brings those recurring decisions together around the timetable. We selected the Campus vertical of the Build Smarter Ecosystems challenge.”

Do not state that a survey proved this problem unless a real survey has been conducted and its results are available.

## 4. Android walkthrough

### Step 1 — Home

Show:
- current day/time;
- next-class subject and time range;
- countdown;
- room/wing information when present in the schedule;
- ordered list of today's classes and breaks;
- Today / View Week navigation.

Narrative:
“The timetable is the anchor. The student should not have to search through the whole week to identify the next class.”

### Step 2 — Profile and timetable

Choose one of two flows depending on demo stability:

**Reliable built-in profile flow**
- Open College/Profile.
- Show NMIET or DYPIT.
- Explain NMIET roll-derived batch routing and DYPIT's explicit practical-group selection.
- Open Week and show the selected student's schedule.

**Personal import flow**
- Open custom college timetable import.
- Select a prepared, high-quality PDF or image already on the demo device.
- Enter the exact batch/roll information shown in that document's legend.
- Run local reading.
- Show the extracted preview.
- Point out the overlap/validation or manual-edit controls.
- Leave the verification checkbox unticked once, show that activation is blocked, then compare and confirm before activating.

Do not spend the entire demo waiting for OCR. Have the file, selector values and expected result prepared in advance. Keep a screenshot/video of the same run as a fallback, but clearly label recorded evidence as recorded.

### Step 3 — Attendance and Study

Show:
- subject-level attended/held totals;
- target percentage;
- marking one scheduled meeting as present/absent;
- adding an assignment, exam or task with a due date and priority.

Narrative:
“Attendance is a personal record keyed to the actual class meeting. The planner keeps academic work next to the schedule, but it does not claim to import assignments from an institution's LMS.”

### Step 4 — Money

Show:
- adding a manual expense;
- monthly totals/category view;
- daily limit or weekly allowance control;
- optionally a recurring entry.

Only demonstrate automatic SMS/notification parsing when the demo device has a controlled test alert, explicit consent and permissions configured. Do not display real personal bank messages to judges.

Narrative:
“Money tracking is optional. The app can parse supported local transaction-alert formats after the student grants access, but it is not a bank API integration and recognition is format-dependent.”

### Step 5 — Reminder or widget

Show a class reminder setting, an already-scheduled test notification or the NextBell widget. Do not rely on a new reminder arriving during a short live pitch; show the configured state and a pre-captured notification if timing is uncertain.

### Step 6 — Browser companion

Open the deployed Vite app or local browser demo. Show:
- Today/Week schedule;
- attendance;
- task/expense entry;
- theme or campus-guide interaction;
- private/local status.

Say explicitly:
“The browser companion stores its own data in this browser. It is a separate prototype; it does not sync with the Android app yet.”

## 5. Closing script

“NextBell's current strength is a coherent student-day workflow built around one schedule source. The Android app includes built-in college routing and a local timetable import pipeline, while attendance, study commitments, spending and reminders remain on-device. Our next step is to validate timetable extraction across a labelled set of real college schedules and test reminder reliability with a student pilot.”

## 6. Demo pre-flight checklist

### Device
- Charge the phone and disable disruptive notifications.
- Confirm the exact APK installed is built from the intended commit.
- Set the display brightness and font size for projection/camera visibility.
- Confirm the demo profile and timetable are correct.
- Confirm app notification permission.
- Confirm any notification-listener access only if it is part of the demo.
- Keep private SMS/bank alerts hidden; use test data.

### Timetable import
- Use the original PDF if available, otherwise a clear straight-on image.
- Keep the expected batch/roll mapping beside the demo machine.
- Know the expected days/periods before running the parser.
- Verify each displayed class in advance.
- Keep a manually reviewed timetable as a fallback if the OCR path fails.
- Do not pre-activate an incorrect or unverified timetable.

### Browser
- Verify the public URL on an unauthenticated browser.
- Check the service worker has installed once if offline behaviour will be shown.
- Reset demo state to a clean, non-personal profile.
- Keep a local `npm run dev` fallback in case Pages is unavailable.

### Recovery
- If live OCR fails, show the validation/error path and explain the known layout limitation; switch to the pre-reviewed fixture for the remaining demo.
- If a notification does not fire, show the scheduling state or recorded evidence.
- If Pages is unavailable, use the local Vite server and state that it is the local demo environment.


## Optional AI Study Coach demonstration

Use a non-personal topic such as “Eigenvalues and eigenvectors”. Select Explain concept, show the data-use notice, tick consent and submit. Highlight that only the entered topic is sent to Gemini; timetable, attendance, planner and expense data are not attached. Treat the response as a learning aid and verify formulas against course notes.

Configure Firebase AI Logic and register the debug App Check token before the event. The service requires network access and is subject to provider limits. Keep a screenshot of a successful response as a labelled fallback. Never weaken App Check or remove the consent step if a live request fails.
