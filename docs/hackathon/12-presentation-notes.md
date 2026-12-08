# 12 — Presentation Notes and Pitch Narrative

## Recommended 10-slide narrative

The slide deck should tell one coherent story: **campus problem → student-day insight → working product → technical credibility → honest delivery state.**

### Slide 1 — NextBell

**Headline:** A student workspace for everyday campus life  
**Subtitle:** Campus & Industries | Build Smarter Ecosystems

Speaker note:
“NextBell helps students move from a timetable to a more organised day. We selected the Campus vertical and built a local-first student workspace around a student's schedule.”

### Slide 2 — The problem

**Headline:** A student's day is connected. Their tools are not.

Show four separate information sources:
- timetable;
- attendance record;
- assignments/exams;
- spending/payment history.

Speaker note:
“These sources affect each other, but students often have to reconstruct the full picture manually. Our problem framing is a product hypothesis that we will validate through a campus pilot.”

Avoid unsupported numbers such as “90% of students” or claims of quantified time saved.

### Slide 3 — The product

**Headline:** One student day. One operating view.

Show the workflow:
- schedule;
- attendance;
- study commitments;
- spending;
- reminders.

Speaker note:
“NextBell starts with the timetable because it provides the common context for the student's day. The other workflows sit around that schedule.”

### Slide 4 — Timetable personalisation

**Headline:** From institutional timetable to personal schedule

Show:
- NMIET and DYPIT profiles;
- division/roll/practical-group filtering;
- PDF/image import;
- preview/edit/confirm.

Speaker note:
“The importer uses on-device ML Kit OCR and a deterministic parser. It recognises ruled grid structure where supported, and the student reviews the output before activation. We do not claim universal or 99% accuracy.”

### Slide 5 — A timetable that powers the app

**Headline:** One schedule source, multiple student workflows

Show the shared `TimetableRepository` feeding:
- Home and Week;
- attendance course list;
- class reminders/live status;
- home-screen widget.

Speaker note:
“A personal timetable overrides the bundled schedule only after the student approves it. The same repository is then used by the rest of the app.”

### Slide 6 — Academic and personal planning

**Headline:** Stay aware of attendance and what is due

Show:
- attended/held/target;
- assignment/exam/task;
- due date and priority.

Speaker note:
“Attendance is manually maintained and calculated against the student's target. The planner stores assignments, exams and tasks locally.”

### Slide 7 — Everyday money visibility

**Headline:** Make daily spending visible

Show:
- manual transaction;
- categories and monthly totals;
- daily limit/weekly allowance;
- optional transaction alert capture.

Speaker note:
“The money module is a personal ledger. Optional SMS and notification parsing is local and rule-based. This is not an open-banking or bank API integration.”

### Slide 8 — Technical architecture and privacy

**Headline:** Useful without a cloud dependency

Show:
- Android native Java;
- ML Kit + PdfRenderer;
- local SharedPreferences;
- Android notifications/widget;
- separate React/Vite browser app with localStorage.

Speaker note:
“Core timetable, attendance, planner and money records remain local. Internet access is used only by the optional AI Study Coach, which sends a student-entered topic after consent through Firebase AI Logic. Browser and Android records are separate; there is no account or cross-device sync.”

### Slide 9 — Build evidence and what remains

**Headline:** Working implementation, explicit validation boundaries

Show:
- Android unit tests/lint/debug build;
- React/Vite production build;
- timetable/attendance/expense/parser unit tests;
- gap: image-based parser accuracy and device validation corpus.

Speaker note:
“Our build checks pass for the documented commit. That confirms the code builds and current tests pass; it does not prove every OCR layout or Android device has been validated.”

### Slide 10 — Roadmap and close

**Headline:** Make every campus day easier to navigate

Roadmap:
1. labelled timetable test corpus and OCR metrics;
2. physical-device pilot and reminder reliability;
3. stronger timetable editing/recovery;
4. secure optional sync only after an explicit backend/privacy design;
5. institution-ready deployment and administration, if demand is validated.

Close:
“NextBell turns a student's timetable into a daily operating view—and keeps attendance, study commitments and everyday spending close to that day.”

## Suggested 60-second pitch

“Students use different tools for their timetable, attendance, assignments and spending, even though those decisions all belong to the same day. NextBell is a local-first student workspace for the Campus vertical. It starts with a college-aware timetable, supports a personal PDF or image timetable import using on-device OCR and a review-before-activation flow, and uses that same schedule across Home, Week, attendance, reminders and the Android widget. Students can also maintain assignments and exams, track spending and set daily or weekly controls. The Android app stores data locally; the React/Vite browser companion is a separate local prototype. We are not claiming cloud sync or perfect OCR. Our next milestone is a labelled timetable validation set and a controlled student pilot.”

## Judge questions and suggested answers

### “Is this just another timetable app?”

“No. The timetable is the shared context for the rest of the student workflow: attendance, tasks, reminders and money visibility. The product's proposition is the connected student day rather than a timetable screen alone.”

### “Is the timetable importer really AI?”

“It uses bundled ML Kit text recognition and deterministic Java parsing. That includes image-based OCR, but it is not a generative-AI model or a cloud LLM. We deliberately keep it on-device and require user review.”

### “How accurate is it?”

“We have not established a universal accuracy percentage. We have improved the parser to use table geometry, batch markers and a fail-safe path for unresolved parallel groups. We still need a labelled corpus and physical-device tests before publishing an accuracy metric.”

### “Where is the backend?”

“There is no student-record backend in this branch. Android records are local; the browser app uses localStorage. The only Firebase network feature is the opt-in AI Study Coach, and Admin cloud publishing is not implemented. Cloud sync would require a separate security and data model.”

### “How do attendance records become verified?”

“They do not become institutionally verified. The student manually marks the scheduled class meeting. The app calculates summaries from that personal ledger.”

### “How does transaction tracking work?”

“Students can add records manually. Optional local SMS and notification parsing can extract supported transaction alerts after explicit permission. It is rule-based and not a bank API connection.”

### “What happens if the timetable parser fails?”

“The importer exposes an error or a reviewable preview. If parallel-batch structure cannot be safely reconstructed, it blocks the unsafe fallback. The student can retry with the original PDF/clearer image or correct/add entries manually.”

### “Does the web app sync with Android?”

“No. The React/Vite browser prototype stores data in browser localStorage. Android stores records in app-private preferences. A shared account/sync backend is not implemented.”

## Presentation discipline

- Never claim Firebase Auth, Firestore, FCM, live Admin publishing or cloud sync.
- Never claim 99% OCR accuracy without a measured and documented test set.
- Never claim institutional attendance verification.
- Never present sample timetable data as a live institutional feed.
- Clearly identify the browser application as a prototype with separate storage.
- State the repository one-branch rule and deployment verification status during submission preparation, not as an afterthought.


## Additional judge question: “Is the AI feature free and private?”

“Firebase AI Logic itself is free. Gemini Developer API free-tier access for Gemini 4 Hydrogen currently lists free input/output tokens with limited quotas, but free-tier prompts may be used to improve Google's products. NextBell therefore sends only the topic typed by the student, shows the data-use notice and requires explicit consent. It blocks some obvious identifiers, but students must never enter personal or sensitive information. Paid-tier data-use terms differ; pricing and quotas can change.”

Do not promise that the service is “free forever” or that App Check alone is a complete privacy/cost guarantee.
