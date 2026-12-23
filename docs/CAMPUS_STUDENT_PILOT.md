# NextBell Campus — student pilot implementation

This document defines the student-first institutional attendance and lecture-feedback contract on the
`college-feedback` branch. The original `gemini-api` branch is the untouched source/reference branch.

## Student experience

- The former Study tab is replaced with Campus.
- Campus shows today's scheduled academic sessions, self-reported attendance, subject-wise records,
  feedback availability, submitted feedback history and college-account connection status.
- Ten minutes before each lecture's scheduled end, an Android alarm posts an attendance notification
  with a one-tap **Mark present** action.
- At the scheduled lecture end, a feedback reminder opens the Campus screen.
- Students can record Present from the session card during the 10-minute attendance window. An Absent self-report only becomes available after the scheduled lecture has ended.
- Feedback contains five required 1–5 questions and an optional constructive comment. One local response
  is stored per lecture session.

## Local-first behaviour

Attendance and feedback are saved in the app's private SharedPreferences first. They remain available
without an internet connection. Local campus records are bound to the first Firebase UID that claims them;
if the signed-in account changes, the previous account's local campus records are cleared rather than
transferred. After a student signs in and the institution has provisioned that student's membership,
pending records are replayed to Firestore.

A personal timetable (`college_id=CUSTOM`) remains usable for the student's own schedule but is not
treated as an institution and cannot request college membership through this flow.

## Shared session identity

A session ID is derived from institution, local date, official timetable entry ID, division and the
lecture audience. It deliberately excludes the student's roll number. Consequently, all students
attending the same common lecture share one session ID, while parallel batch lectures have distinct IDs.
Attendance and feedback document IDs append the authenticated student's UID.

## Firestore contract

- `institutions/{institutionId}/members/{uid}`: provisioned by the college; immutable to client apps.
  Expected fields include `role` (`student`, `teacher`, `hod`, `management`), `departmentId`, and the official `rollNumber`, `divisionId` and `batchId`. Student writes are checked against these membership fields.
- `institutions/{institutionId}/enrollmentRequests/{uid}`: student-submitted request awaiting approval.
- `institutions/{institutionId}/attendance/{sessionId_uid}`: student attendance and lecture metadata.
- `institutions/{institutionId}/feedbackResponses/{sessionId_uid}`: identity-protected raw feedback.
- `institutions/{institutionId}/feedbackSummaries/{sessionId}`: trusted-server aggregates for staff clients.
- `institutions/{institutionId}/sessions/{sessionId}`: future official session catalogue.

Raw feedback responses are not readable by teacher, HOD or management client roles. A trusted Cloud
Function must aggregate responses and publish only thresholds-protected summaries. Student-created
attendance and feedback records leave `teacherUid` blank; only a trusted institutional process may map
a session to a faculty account. This branch does not yet include that function or a staff dashboard; the
student app is the first delivery slice.

## Access provisioning required before college-wide sync

A student signs in with the existing NextBell Firebase email/password account, then submits an access
request from Campus. An authorised college administrator must verify the student's identity and create
the `members/{uid}` record with role `student`, department, division and any other official mapping.
The client cannot grant itself a role. Until this membership exists, attendance and feedback stay local.

The institution IDs currently map to the app's supported catalogue IDs (`NMIET`, `DYPIT`). Personal
custom timetables are intentionally excluded from institution-wide attendance.

## Feedback scale interpretation

Question 4 measures pace fit rather than a positive quality score: 1 means much too slow,
3 means just right, and 5 means much too fast. A future teacher/HOD dashboard must show its
distribution or a derived pace-fit metric; it must not interpret a higher Question 4 score as better.
The first student screen shows the student's own submission history rather than ranking faculty.

The new Campus screen also retains a compact **Personal reminders** section for existing assignments,
exams and tasks. These remain private student-planner records and are not mixed into institutional
attendance or teacher reporting.

## Pilot limitations

- Attendance is self-reported. No QR, location, device, classroom or proxy verification is implemented.
- A missing student response is not automatically converted into an official absence.
- College membership and Firebase rules must be provisioned/published before institutional cloud sync works.
- The existing student app has no HOD/management provisioning interface yet.
- Staff attendance reads require provisioned role records and teacher UID mapping.
- Feedback analytics require the trusted aggregation function; client-side feedback is not exposed to staff.
- Timetable-derived alarms are local Android alarms. Notification permission and device battery settings
  affect delivery. Reboot and app-update flows rebuild the schedule.


## Branch verification

Pushes to `college-feedback` are included in the Android debug CI workflow. The intended checks are
`:app:testDebugUnitTest`, `:app:lintDebug` and `:app:assembleDebug`. This branch does not publish
a signed Play release automatically.
